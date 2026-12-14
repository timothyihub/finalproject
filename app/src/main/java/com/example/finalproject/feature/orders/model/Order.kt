package com.example.finalproject.feature.orders.model

import java.util.Date

data class Order(
    val id: String,
    val status: OrderStatus,
    val creationDate: Date,
    val deliveryDate: Date,
    val lines: List<OrderLine>
) {
    val totalPrice: Double
        get() = lines.sumOf { it.price * it.requiredQuantity }
    val totalUnits: Int
        get() = lines.sumOf { it.requiredQuantity }
}

enum class OrderStatus(val displayName: String) {
    PENDING("Pending"),
    PICKING("Picking"),
    COMPLETED("Completed")
}


