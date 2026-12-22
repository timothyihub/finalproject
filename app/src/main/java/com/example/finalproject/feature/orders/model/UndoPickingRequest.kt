package com.example.finalproject.feature.orders.model

data class UndoPickingRequest(
    val requestId: String,
    val orderId: String,
    val orderLineId: String,
)