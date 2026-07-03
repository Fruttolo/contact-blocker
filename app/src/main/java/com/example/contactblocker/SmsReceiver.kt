package com.example.contactblocker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import com.example.contactblocker.data.AppDatabase
import com.example.contactblocker.data.ReceivedSms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives incoming SMS as the default SMS app (SMS_DELIVER).
 * Blacklisted senders are dropped silently (no storage, no notification).
 * Allowed messages are written to the system SMS provider and notified,
 * since the default SMS app is responsible for persisting them.
 * Every message (blocked or not) is logged in our own DB for the UI list.
 */
class SmsReceiver : BroadcastReceiver() {

    companion object {
        private const val PREFS_NAME = "com.example.contactblocker.prefs"
        private const val KEY_SMS_BLOCK_ENABLED = "sms_block_enabled"
        private const val NOTIFICATION_CHANNEL_ID = "received_sms_channel"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val address = messages[0].displayOriginatingAddress ?: messages[0].originatingAddress ?: ""
        val body = messages.joinToString("") { it.displayMessageBody ?: it.messageBody ?: "" }
        val timestamp = System.currentTimeMillis()

        val appContext = context.applicationContext
        val senderName = resolveContactName(appContext, address)

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val blockEnabled = prefs.getBoolean(KEY_SMS_BLOCK_ENABLED, true)
        val blocked = blockEnabled && BlacklistManager.isBlocked(appContext, address, senderName)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!blocked) {
                    writeToSmsProvider(appContext, address, body, timestamp)
                    sendSmsNotification(appContext, senderName ?: address, body)
                }
                AppDatabase.getDatabase(appContext).receivedSmsDao().insert(
                    ReceivedSms(
                        address = address,
                        senderName = senderName,
                        body = body,
                        timestamp = timestamp,
                        wasBlocked = blocked
                    )
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun resolveContactName(context: Context, phoneNumber: String): String? {
        if (phoneNumber.isEmpty()) return null
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        val projection = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)
        return try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: SecurityException) {
            null
        }
    }

    private fun writeToSmsProvider(context: Context, address: String, body: String, timestamp: Long) {
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, timestamp)
            put(Telephony.Sms.READ, 0)
            put(Telephony.Sms.SEEN, 0)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
        }
        try {
            context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
        } catch (e: Exception) {
            // Provider write is best-effort; ignore failures.
        }
    }

    private fun sendSmsNotification(context: Context, title: String, body: String) {
        createNotificationChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_MESSAGES)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun createNotificationChannel(context: Context) {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Messaggi ricevuti",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifiche per gli SMS consentiti"
        }
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}
