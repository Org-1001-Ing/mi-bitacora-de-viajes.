package com.example.multistoreapp1001.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

fun today(): String = dayOf(System.currentTimeMillis())

fun dayOf(timestamp: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(timestamp))

fun daysBetween(start: String, end: String): Long {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return (requireNotNull(formatter.parse(end)).time - requireNotNull(formatter.parse(start)).time) / 86_400_000
}

fun String.toCalendar(): Calendar = Calendar.getInstance().apply {
    if (this@toCalendar.isNotEmpty()) {
        val (year, month, day) = this@toCalendar.split("-").map(String::toInt)
        clear()
        set(year, month - 1, day)
    }
}
