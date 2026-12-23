package com.example.finalproject.feature.orders.ui.log

import com.example.finalproject.feature.orders.model.ActivityAction
import com.example.finalproject.feature.orders.model.OrderActivityLog
import kotlin.collections.filter

enum class ActivityActionFilter(val label: String) {
    ALL("All"),
    PICK("Pick"),
    UNDO("Undo")
}

data class OrderActivityLogUiState(
    val orderId: String = "",
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val orderActivityLog: List<OrderActivityLog> = emptyList(),
    val selectedAction: ActivityActionFilter = ActivityActionFilter.ALL,
    val errorMessage: String? = null
) {
    val filteredLogs: List<OrderActivityLog>
        get() = when (selectedAction) {
            ActivityActionFilter.ALL -> orderActivityLog
            ActivityActionFilter.PICK -> orderActivityLog.filter {
                it.action == ActivityAction.PICK
            }

            ActivityActionFilter.UNDO -> orderActivityLog.filter {
                it.action == ActivityAction.UNDO
            }
        }
}