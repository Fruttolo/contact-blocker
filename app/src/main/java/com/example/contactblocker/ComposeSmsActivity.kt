package com.example.contactblocker

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Required for default SMS app eligibility (handles sms:/smsto: compose
 * intents). Composing messages is out of scope for this blocker, so it
 * informs the user and closes.
 */
class ComposeSmsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Toast.makeText(
            this,
            "Contact Blocker non supporta l'invio di messaggi.",
            Toast.LENGTH_LONG
        ).show()
        finish()
    }
}
