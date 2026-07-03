package com.example.contactblocker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "received_sms")
data class ReceivedSms(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val address: String,
    val senderName: String? = null,
    val body: String,
    val timestamp: Long,
    val wasBlocked: Boolean,
    val isOutgoing: Boolean = false
)
