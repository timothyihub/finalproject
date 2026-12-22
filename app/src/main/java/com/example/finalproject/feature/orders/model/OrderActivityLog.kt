package com.example.finalproject.feature.orders.model

import java.util.Date

data class OrderActivityLog(
    val id: Long,
    val action: ActivityAction,
    val orderId: String,
    val orderLineId: String,
    val itemName: String,
    val quantity: Int,
    val pickedBefore: Int,
    val pickedAfter: Int,
    val username: String,
    val createdAt: Date
)

enum class ActivityAction(val displayName: String) {
    PICK("Pick"),
    UNDO("Undo"),
}