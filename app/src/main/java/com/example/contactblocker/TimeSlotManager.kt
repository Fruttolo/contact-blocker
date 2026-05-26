package com.example.contactblocker

import android.content.Context

object TimeSlotManager {

    private const val PREFS_NAME = "com.example.contactblocker.prefs"
    private const val KEY_TIME_SLOTS = "time_slots"

    fun getTimeSlots(context: Context): List<TimeSlot> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getStringSet(KEY_TIME_SLOTS, emptySet()) ?: emptySet()
        return raw.mapNotNull { TimeSlot.fromString(it) }
    }

    fun addTimeSlot(context: Context, slot: TimeSlot) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_TIME_SLOTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(slot.toString())
        prefs.edit().putStringSet(KEY_TIME_SLOTS, current).apply()
    }

    fun removeTimeSlot(context: Context, slot: TimeSlot) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_TIME_SLOTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.remove(slot.toString())
        prefs.edit().putStringSet(KEY_TIME_SLOTS, current).apply()
    }

    fun isBlockingDisabledNow(context: Context): Boolean {
        return getTimeSlots(context).any { it.isActiveNow() }
    }
}
