package com.example.finalproject.feature.orders.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class OrderActivityLogDto(
    val id: Long,
    val action: String,
    val orderId: String,
    val orderLineId: String,
    val itemName: String,
    val quantity: Int,
    val pickedBefore: Int,
    val pickedAfter: Int,
    val username: String,
    val createdAt: Long
)