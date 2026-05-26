package com.example.contactblocker

import java.util.Calendar

data class TimeSlot(val startHour: Int, val startMinute: Int, val endHour: Int, val endMinute: Int) {

    fun isActiveNow(): Boolean {
        val cal = Calendar.getInstance()
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = startHour * 60 + startMinute
        val end = endHour * 60 + endMinute
        return if (start <= end) now in start..end else now >= start || now <= end
    }

    override fun toString() = String.format("%02d:%02d-%02d:%02d", startHour, startMinute, endHour, endMinute)

    companion object {
        fun fromString(s: String): TimeSlot? {
            val parts = s.split("-")
            if (parts.size != 2) return null
            val start = parts[0].split(":")
            val end = parts[1].split(":")
            if (start.size != 2 || end.size != 2) return null
            return runCatching {
                TimeSlot(start[0].toInt(), start[1].toInt(), end[0].toInt(), end[1].toInt())
            }.getOrNull()
        }
    }
}
