package com.example.finalproject.feature.orders.data.dto

import com.example.finalproject.feature.orders.model.Order
import com.example.finalproject.feature.orders.model.OrderStatus
import kotlinx.serialization.Serializable
import java.util.Date

@Serializable
data class OrderDto(
    val id: String,
    val status: String,
    val creationDate: Long,
    val deliveryDate: Long,
    val lines: List<OrderLineDto> = emptyList()
)