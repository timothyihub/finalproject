package com.example.finalproject.core.helper

import java.text.SimpleDateFormat
import java.util.*

fun dateFormatter(date: Date): String {
    return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
}

fun dateTimeFormatter(date: Date): String {
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
}