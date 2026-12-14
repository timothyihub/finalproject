package com.example.finalproject.feature.orders.model

data class PickingRequest(
    val requestId: String,
    val orderId: String,
    val orderLineId: String,
    val pickedQuantity: Int
)