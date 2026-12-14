package com.example.finalproject.data.model

object SampleItems {
    val item1 = Item(id = "ITM-01", name = "Wireless Mouse", price = 25.50f, quantity = 2)
    val item2 = Item(id = "ITM-02", name = "Mechanical Keyboard", price = 89.00f, quantity = 1)
    val item3 = Item(id = "ITM-03", name = "USB-C Hub", price = 34.90f, quantity = 3)
    val item4 = Item(id = "ITM-04", name = "Laptop Stand", price = 45.00f, quantity = 1)
    val item5 = Item(id = "ITM-05", name = "27-inch Monitor", price = 299.00f, quantity = 2)

    val allItems = listOf(item1, item2, item3, item4, item5)
}
