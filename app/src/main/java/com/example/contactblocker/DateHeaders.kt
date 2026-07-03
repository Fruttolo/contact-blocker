package com.example.contactblocker

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Shared helpers for "Oggi / Ieri / dd MMMM yyyy" date headers. */
object DateHeaders {

    private val dateFormat = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())

    fun dayStart(timestamp: Long): Long = Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun label(timestamp: Long): String {
        val today = dayStart(System.currentTimeMillis())
        val yesterday = today - 86_400_000L
        return when (dayStart(timestamp)) {
            today -> "Oggi"
            yesterday -> "Ieri"
            else -> dateFormat.format(Date(timestamp))
        }
    }
}
