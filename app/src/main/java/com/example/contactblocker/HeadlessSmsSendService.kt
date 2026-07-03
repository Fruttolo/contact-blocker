package com.example.contactblocker

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Required for default SMS app eligibility (quick "respond via message").
 * Sending is out of scope for this blocker, so this service does nothing.
 */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        stopSelf(startId)
        return START_NOT_STICKY
    }
}
