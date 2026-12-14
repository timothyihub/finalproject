package com.example.finalproject.data.model

import java.util.Date

object SampleOrders {
    private const val ONE_DAY_MS = 24 * 60 * 60 * 1000L
    private val now = System.currentTimeMillis()

    val sampleList = listOf(
        Order(
            id = "ORD-101",
            creationDate = Date(now - ONE_DAY_MS),        // Created yesterday
            deliveryDate = Date(now + ONE_DAY_MS),        // Due tomorrow
            items = listOf(SampleItems.item1, SampleItems.item2),
            status = OrderStatus.PENDING                  // Uses default or explicit PENDING
        ),
        Order(
            id = "ORD-102",
            creationDate = Date(now - (2 * ONE_DAY_MS)),  // Created 2 days ago
            deliveryDate = Date(now),                     // Due today
            items = listOf(SampleItems.item3, SampleItems.item4, SampleItems.item5),
            status = OrderStatus.PICKING
        ),
        Order(
            id = "ORD-103",
            creationDate = Date(now - (3 * ONE_DAY_MS)),  // Created 3 days ago
            deliveryDate = Date(now - ONE_DAY_MS),        // Delivered yesterday
            items = listOf(SampleItems.item2),
            status = OrderStatus.COMPLETED
        ),
        Order(
            id = "ORD-104",
            creationDate = Date(now),                     // Created today
            deliveryDate = Date(now + (2 * ONE_DAY_MS)),  // Due in 2 days
            items = listOf(SampleItems.item1, SampleItems.item4)
            // status omitted -> defaults to OrderStatus.PENDING
        )
    )
}
