package com.example.contactblocker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.core.app.NotificationCompat
import com.example.contactblocker.data.AppDatabase
import com.example.contactblocker.data.BlockedCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CallBlockerService : CallScreeningService() {

    private val PREFS_NAME = "com.example.contactblocker.prefs"
    private val KEY_BLOCK_ENABLED = "block_enabled"
    private val NOTIFICATION_CHANNEL_ID = "blocked_calls_channel"
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onScreenCall(callDetails: Call.Details) {
        val sharedPreferences = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isBlockEnabled = sharedPreferences.getBoolean(KEY_BLOCK_ENABLED, true)

        if (!isBlockEnabled || TimeSlotManager.isBlockingDisabledNow(this)) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        if (callDetails.callDirection == Call.Details.DIRECTION_OUTGOING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val phoneNumber = callDetails.handle?.schemeSpecificPart ?: return

        if (!isContact(phoneNumber)) {
            val response = CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)
                .setSkipNotification(false)
                .build()

            saveBlockedCall(phoneNumber)
            sendBlockedCallNotification(phoneNumber)
            respondToCall(callDetails, response)
        } else {
            respondToCall(callDetails, CallResponse.Builder().build())
        }
    }

    private fun isContact(phoneNumber: String): Boolean {
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        val projection = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)
        val cursor = contentResolver.query(uri, projection, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                return true
            }
        }
        return false
    }

    private fun saveBlockedCall(phoneNumber: String) {
        serviceScope.launch {
            val database = AppDatabase.getDatabase(applicationContext)
            database.blockedCallDao().insert(
                BlockedCall(
                    phoneNumber = phoneNumber,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    private fun sendBlockedCallNotification(phoneNumber: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentTitle("Chiamata bloccata")
            .setContentText("Numero sconosciuto: $phoneNumber")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Chiamate bloccate",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifiche per le chiamate bloccate"
        }
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}
