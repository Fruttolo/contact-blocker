package com.example.contactblocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Required for default SMS app eligibility. MMS handling is out of scope
 * for this blocker, so incoming WAP push messages are simply ignored.
 */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // No-op: MMS is not processed.
    }
}
