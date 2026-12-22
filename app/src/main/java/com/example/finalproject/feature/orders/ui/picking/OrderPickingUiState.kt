package com.example.finalproject.feature.orders.ui.picking

import com.example.finalproject.feature.orders.model.Order

data class OrderPickingUiState(
    val orderId: String = "",
    val isLoading: Boolean = true,
    val submittingLineIds: Set<String> = emptySet(),
    val undoingLineIds: Set<String> = emptySet(),
    val isSubmitting: Boolean = false,
    val order: Order? = null,
    val quantityInputs: Map<String, String> = emptyMap(),
    val lineErrors: Map<String, String> = emptyMap(),
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isMenuExpanded: Boolean = false
)