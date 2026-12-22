package com.example.finalproject.feature.orders.ui.picking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.finalproject.core.helper.AppException
import com.example.finalproject.feature.orders.data.repository.OrderRepository
import com.example.finalproject.feature.orders.model.OrderLine
import com.example.finalproject.feature.orders.model.PickingRequest
import com.example.finalproject.feature.orders.model.UndoPickingRequest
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

    private val pendingPickRequestIds = mutableMapOf<String, String>()
    private val pendingUndoRequestIds = mutableMapOf<String, String>()

    init {
        loadOrder()
    }

    fun onMenuToggle() {
        _uiState.update { it.copy(isMenuExpanded = !it.isMenuExpanded) }
    }

    fun onMenuDismiss() {
        _uiState.update { it.copy(isMenuExpanded = false) }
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
        pendingPickRequestIds.remove(lineId)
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
        pendingPickRequestIds.remove(lineId)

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
        val current = _uiState.value
        if (line.id in current.submittingLineIds || line.id in current.undoingLineIds) return

        val rawInput = current.quantityInputs[line.id].orEmpty().trim()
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

        val activeRequestId = pendingPickRequestIds.getOrPut(line.id) {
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
                    pendingPickRequestIds.remove(line.id)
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
                        pendingPickRequestIds.remove(line.id)
                    }

                    _uiState.update { state ->
                        state.copy(
                            submittingLineIds = state.submittingLineIds - line.id,
                            errorMessage = error.message ?: "Failed to confirm pick"
                        )
                    }

                    refreshOrderSilently()
                }
        }
    }

    fun onUndoLinePick(line: OrderLine) {
        val current = _uiState.value
        if (line.pickedQuantity <= 0) return
        if (line.id in current.submittingLineIds || line.id in current.undoingLineIds) return

        val activeRequestId = pendingUndoRequestIds.getOrPut(line.id) {
            UUID.randomUUID().toString()
        }

        val request = UndoPickingRequest(
            requestId = activeRequestId,
            orderId = orderId,
            orderLineId = line.id
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    undoingLineIds = it.undoingLineIds + line.id,
                    errorMessage = null,
                    successMessage = null
                )
            }

            orderRepository.undoPicking(request)
                .onSuccess { updatedOrder ->
                    pendingUndoRequestIds.remove(line.id)
                    _uiState.update { state ->
                        state.copy(
                            undoingLineIds = state.undoingLineIds - line.id,
                            order = updatedOrder,
                            lineErrors = state.lineErrors - line.id,
                            successMessage = "Undid pick for ${line.itemName}"
                        )
                    }
                }
                .onFailure { error ->
                    if (error is AppException.HttpError) {
                        pendingUndoRequestIds.remove(line.id)
                    }

                    _uiState.update { state ->
                        state.copy(
                            undoingLineIds = state.undoingLineIds - line.id,
                            errorMessage = error.message ?: "Failed to undo pick"
                        )
                    }

                    refreshOrderSilently()
                }
        }
    }

    private suspend fun refreshOrderSilently() {
        orderRepository.getOrder(orderId)
            .onSuccess { freshOrder ->
                _uiState.update { state -> state.copy(order = freshOrder) }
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