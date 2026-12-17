package com.example.finalproject.feature.orders.data.dto

import com.example.finalproject.feature.orders.model.OrderLine
import kotlinx.serialization.Serializable

@Serializable
data class OrderLineDto(
    val id: String,
    val itemName: String,
    val location: String,
    val requiredQuantity: Int,
    val pickedQuantity: Int,
    val price: Double
)