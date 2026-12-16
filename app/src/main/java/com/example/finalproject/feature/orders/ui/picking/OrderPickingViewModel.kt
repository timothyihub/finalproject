package com.example.finalproject.feature.orders.ui.picking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.finalproject.core.helper.AppException
import com.example.finalproject.feature.orders.data.repository.OrderRepository
import com.example.finalproject.feature.orders.model.OrderLine
import com.example.finalproject.feature.orders.model.PickingRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class OrderPickingViewModel(
    private val orderId: String,
    private val orderRepository: OrderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrderPickingUiState(orderId = orderId))
    val uiState: StateFlow<OrderPickingUiState> = _uiState.asStateFlow()

    private val pendingRequestIds = mutableMapOf<String, String>()

    init {
        loadOrder()
    }

    fun loadOrder() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            orderRepository.getOrder(orderId)
                .onSuccess { order ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            order = order
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to load order for picking"
                        )
                    }
                }
        }
    }

    fun onQuantityChange(lineId: String, input: String) {
        pendingRequestIds.remove(lineId)
        _uiState.update { state ->
            state.copy(
                quantityInputs = state.quantityInputs + (lineId to input),
                lineErrors = state.lineErrors - lineId,
                successMessage = null,
                errorMessage = null
            )
        }
    }

    fun onPickMax(lineId: String) {
        val line = _uiState.value.order?.lines?.find { it.id == lineId } ?: return
        if (line.remainingQuantity <= 0) return
        pendingRequestIds.remove(lineId)

        _uiState.update { state ->
            state.copy(
                quantityInputs = state.quantityInputs + (lineId to line.remainingQuantity.toString()),
                lineErrors = state.lineErrors - lineId,
                successMessage = null,
                errorMessage = null
            )
        }
    }

    fun onConfirmLinePick(line: OrderLine) {
        if (line.id in _uiState.value.submittingLineIds) return

        val rawInput = _uiState.value.quantityInputs[line.id].orEmpty().trim()
        val parsedQty = rawInput.toIntOrNull()

        val validationError = when {
            rawInput.isEmpty() -> "Enter a quantity"
            parsedQty == null -> "Must be a valid whole number"
            parsedQty <= 0 -> "Quantity must be greater than 0"
            parsedQty > line.remainingQuantity -> "Cannot exceed remaining (${line.remainingQuantity})"
            else -> null
        }

        if (validationError != null) {
            _uiState.update { state ->
                state.copy(lineErrors = state.lineErrors + (line.id to validationError))
            }
            return
        }

        val activeRequestId = pendingRequestIds.getOrPut(line.id) {
            UUID.randomUUID().toString()
        }

        val request = PickingRequest(
            requestId = activeRequestId,
            orderId = orderId,
            orderLineId = line.id,
            pickedQuantity = parsedQty!!
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    submittingLineIds = it.submittingLineIds + line.id,
                    errorMessage = null,
                    successMessage = null
                )
            }

            orderRepository.confirmPicking(request)
                .onSuccess { updatedOrder ->
                    pendingRequestIds.remove(line.id)
                    _uiState.update { state ->
                        state.copy(
                            submittingLineIds = state.submittingLineIds - line.id,
                            order = updatedOrder,
                            quantityInputs = state.quantityInputs - line.id,
                            lineErrors = state.lineErrors - line.id,
                            successMessage = "Confirmed $parsedQty × ${line.itemName}"
                        )
                    }
                }
                .onFailure { error ->
                    if (error is AppException.HttpError) {
                        pendingRequestIds.remove(line.id)
                    }

                    _uiState.update { state ->
                        state.copy(
                            submittingLineIds = state.submittingLineIds - line.id,
                            errorMessage = error.message ?: "Failed to confirm pick"
                        )
                    }

                    orderRepository.getOrder(orderId)
                        .onSuccess { freshOrder ->
                            _uiState.update { state ->
                                state.copy(order = freshOrder)
                            }
                        }
                }
        }
    }
}

class OrderPickingViewModelFactory(
    private val orderId: String,
    private val orderRepository: OrderRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(OrderPickingViewModel::class.java)) {
            return OrderPickingViewModel(orderId, orderRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

