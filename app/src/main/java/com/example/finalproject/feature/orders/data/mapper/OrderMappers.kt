package com.example.finalproject.feature.orders.data.mapper

import com.example.finalproject.feature.orders.data.dto.OrderDto
import com.example.finalproject.feature.orders.data.dto.OrderLineDto
import com.example.finalproject.feature.orders.model.Order
import com.example.finalproject.feature.orders.model.OrderLine
import com.example.finalproject.feature.orders.model.OrderStatus
import java.util.Date

fun OrderDto.toDomain(): Order {
    return Order(
        id = id,
        status = OrderStatus.entries.find { it.name.equals(status, ignoreCase = true) }
            ?: OrderStatus.PENDING,
        creationDate = Date(creationDate),
        deliveryDate = Date(deliveryDate),
        lines = lines.map { it.toDomain() }
    )
}

fun OrderLineDto.toDomain(): OrderLine {
    return OrderLine(
        id = id,
        itemName = itemName,
        location = location,
        requiredQuantity = requiredQuantity,
        pickedQuantity = pickedQuantity,
        price = price
    )
}

