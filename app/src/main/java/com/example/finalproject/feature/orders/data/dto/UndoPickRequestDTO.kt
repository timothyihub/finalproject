package com.example.finalproject.feature.orders.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class UndoPickRequestDto(
    val requestId: String,
    val orderId: String,
    val orderLineId: String,
)