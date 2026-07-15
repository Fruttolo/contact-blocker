package com.example.contactblocker

import android.content.Context
import android.telephony.PhoneNumberUtils

/**
 * Stores the SMS blacklist as a set of strings in SharedPreferences.
 * Each entry is either a phone number or a name (a contact name, or an
 * alphanumeric sender id such as a bank/company SMS sender, which arrives
 * as the message address with no matching contact to resolve).
 * An incoming SMS is blocked if its number matches a number entry
 * (loose comparison), or its resolved contact name or raw address
 * matches a name entry.
 */
object BlacklistManager {

    private const val PREFS_NAME = "com.example.contactblocker.prefs"
    private const val KEY_SMS_BLACKLIST = "sms_blacklist"

    fun getEntries(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return (prefs.getStringSet(KEY_SMS_BLACKLIST, emptySet()) ?: emptySet())
            .sorted()
    }

    fun addEntry(context: Context, entry: String) {
        val value = entry.trim()
        if (value.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_SMS_BLACKLIST, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(value)
        prefs.edit().putStringSet(KEY_SMS_BLACKLIST, current).apply()
    }

    fun removeEntry(context: Context, entry: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_SMS_BLACKLIST, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.remove(entry)
        prefs.edit().putStringSet(KEY_SMS_BLACKLIST, current).apply()
    }

    fun isBlocked(context: Context, address: String?, senderName: String?): Boolean {
        val entries = getEntries(context)
        for (entry in entries) {
            if (isNumberLike(entry)) {
                if (!address.isNullOrEmpty() && PhoneNumberUtils.compare(address, entry)) {
                    return true
                }
            } else {
                if (!senderName.isNullOrEmpty() && senderName.equals(entry, ignoreCase = true)) {
                    return true
                }
                if (!address.isNullOrEmpty() && address.equals(entry, ignoreCase = true)) {
                    return true
                }
            }
        }
        return false
    }

    private fun isNumberLike(entry: String): Boolean {
        val hasDigit = entry.any { it.isDigit() }
        val onlyNumberChars = entry.all { it.isDigit() || it in " +-()" }
        return hasDigit && onlyNumberChars
    }
}
