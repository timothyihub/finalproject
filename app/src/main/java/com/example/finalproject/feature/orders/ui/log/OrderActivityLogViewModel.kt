package com.example.finalproject.feature.orders.ui.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.finalproject.feature.orders.data.repository.OrderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OrderActivityLogViewModel(
    private val orderId: String,
    private val orderRepository: OrderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrderActivityLogUiState(orderId = orderId))
    val uiState: StateFlow<OrderActivityLogUiState> = _uiState.asStateFlow()

    fun onActionFilterSelected(filter: ActivityActionFilter) {
        _uiState.update { it.copy(selectedAction = filter) }
    }
    fun loadOrderActivityLogs(isRefresh: Boolean = false) {
        if (_uiState.value.isRefreshing || _uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    orderId = orderId,
                    isLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }

            orderRepository.getOrderActivityLog(orderId)
                .onSuccess { logs ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            orderActivityLog = logs
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = error.message ?: "Failed to load order activity log"
                        )
                    }
                }
        }
    }
}

class OrderActivityLogViewModelFactory(
    private val orderId: String,
    private val orderRepository: OrderRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(OrderActivityLogViewModel::class.java)) {
            return OrderActivityLogViewModel(orderId, orderRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}