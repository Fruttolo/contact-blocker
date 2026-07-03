package com.example.contactblocker

import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import android.telephony.SmsManager
import com.example.contactblocker.data.AppDatabase
import com.example.contactblocker.data.ReceivedSms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Sends an SMS as the default SMS app: dispatches through SmsManager,
 * records the message in the system SMS provider (sent box) and in our
 * own DB so it shows up in the conversation thread.
 */
object SmsSender {

    fun send(context: Context, address: String, body: String, senderName: String?) {
        if (address.isEmpty() || body.isEmpty()) return
        val appContext = context.applicationContext
        val timestamp = System.currentTimeMillis()

        val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            appContext.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        val parts = smsManager.divideMessage(body)
        if (parts.size > 1) {
            smsManager.sendMultipartTextMessage(address, null, parts, null, null)
        } else {
            smsManager.sendTextMessage(address, null, body, null, null)
        }

        CoroutineScope(Dispatchers.IO).launch {
            writeToSmsProvider(appContext, address, body, timestamp)
            AppDatabase.getDatabase(appContext).receivedSmsDao().insert(
                ReceivedSms(
                    address = address,
                    senderName = senderName,
                    body = body,
                    timestamp = timestamp,
                    wasBlocked = false,
                    isOutgoing = true
                )
            )
        }
    }

    private fun writeToSmsProvider(context: Context, address: String, body: String, timestamp: Long) {
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, timestamp)
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
        }
        try {
            context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
        } catch (e: Exception) {
            // Best-effort provider write.
        }
    }
}
