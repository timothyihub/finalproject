package com.example.finalproject.data.model

import java.util.Date


enum class OrderStatus(val displayName: String) {
    PENDING("Pending"),
    PICKING("Picking"),
    COMPLETED("Completed")
}

data class Order(
    val id: String,
    val deliveryDate: Date,
    val creationDate: Date,
    val items: List<Item>,
    val status: OrderStatus = OrderStatus.PENDING,
) {
    val totalPrice: Float get() = items.sumOf { (it.price * it.quantity).toDouble() }.toFloat()
}
