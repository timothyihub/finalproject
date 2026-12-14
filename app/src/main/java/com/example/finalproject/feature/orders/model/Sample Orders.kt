package com.example.finalproject.data.model

import com.example.finalproject.feature.orders.model.Order
import com.example.finalproject.feature.orders.model.OrderLine
import com.example.finalproject.feature.orders.model.OrderStatus
import com.example.finalproject.feature.orders.model.PickingRequest
import java.util.Date

object SampleOrders {

    val sampleOrderLinesOrder1 = listOf(
        OrderLine(
            id = "LINE-101",
            itemName = "Wireless Barcode Scanner",
            location = "Aisle 1 - Shelf B2",
            requiredQuantity = 5,
            pickedQuantity = 0,
            price = 85.00
        ),
        OrderLine(
            id = "LINE-102",
            itemName = "Thermal Shipping Labels (Roll)",
            location = "Aisle 2 - Bin A4",
            requiredQuantity = 12,
            pickedQuantity = 0,
            price = 14.50
        ),
        OrderLine(
            id = "LINE-103",
            itemName = "Heavy-Duty Packing Tape",
            location = "Aisle 3 - Rack C1",
            requiredQuantity = 8,
            pickedQuantity = 0,
            price = 4.25
        )
    )

    val sampleOrderLinesOrder2 = listOf(
        OrderLine(
            id = "LINE-201",
            itemName = "Industrial Safety Gloves",
            location = "Aisle 4 - Bin D2",
            requiredQuantity = 10,
            pickedQuantity = 6,
            price = 12.00
        ),
        OrderLine(
            id = "LINE-202",
            itemName = "Cardboard Box (Medium)",
            location = "Aisle 5 - Pallet A1",
            requiredQuantity = 20,
            pickedQuantity = 20,
            price = 1.80
        )
    )

    val sampleOrderLinesOrder3 = listOf(
        OrderLine(
            id = "LINE-301",
            itemName = "Bubble Wrap Roll (50m)",
            location = "Aisle 6 - Rack B3",
            requiredQuantity = 4,
            pickedQuantity = 4,
            price = 22.00
        )
    )

    val sampleList = listOf(
        Order(
            id = "ORD-1001",
            status = OrderStatus.PENDING,
            creationDate = Date(1734076800000L),
            deliveryDate = Date(1734249600000L),
            lines = sampleOrderLinesOrder1
        ),
        Order(
            id = "ORD-1002",
            status = OrderStatus.PICKING,
            creationDate = Date(1733990400000L),
            deliveryDate = Date(1734163200000L),
            lines = sampleOrderLinesOrder2
        ),
        Order(
            id = "ORD-1003",
            status = OrderStatus.COMPLETED,
            creationDate = Date(1733904000000L),
            deliveryDate = Date(1734076800000L),
            lines = sampleOrderLinesOrder3
        )
    )

    val samplePickingRequests = listOf(
        PickingRequest(
            requestId = "req-550e8400-e29b-41d4-a716-446655440001",
            orderId = "ORD-1002",
            orderLineId = "LINE-201",
            pickedQuantity = 4
        ),
        PickingRequest(
            requestId = "req-550e8400-e29b-41d4-a716-446655440002",
            orderId = "ORD-1001",
            orderLineId = "LINE-101",
            pickedQuantity = 2
        )
    )
}
