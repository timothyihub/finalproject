package com.example.finalproject.feature.orders.model

data class OrderLine(
    val id: String,
    val itemName: String,
    val location: String,
    val requiredQuantity: Int,
    val pickedQuantity: Int,
    val price: Double
) {
    val remainingQuantity: Int
        get() = (requiredQuantity - pickedQuantity).coerceAtLeast(0)

    val isCompleted: Boolean
        get() = remainingQuantity == 0
}