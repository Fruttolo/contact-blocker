package com.example.contactblocker

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.contactblocker.data.AppDatabase
import com.example.contactblocker.data.ReceivedSms
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText

class ConversationActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_SENDER_NAME = "extra_sender_name"
    }

    private lateinit var address: String
    private var senderName: String? = null
    private lateinit var adapter: MessageThreadAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_conversation)

        address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        senderName = intent.getStringExtra(EXTRA_SENDER_NAME)

        if (address.isEmpty()) {
            finish()
            return
        }

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.title = senderName?.takeIf { it.isNotBlank() } ?: address
        toolbar.setNavigationOnClickListener { finish() }

        val rv = findViewById<RecyclerView>(R.id.rv_messages)
        adapter = MessageThreadAdapter()
        val layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        rv.layoutManager = layoutManager
        rv.adapter = adapter

        val database = AppDatabase.getDatabase(this)
        database.receivedSmsDao().getMessagesForAddress(address).observe(this) { messages ->
            adapter.submitList(buildThread(messages)) {
                if (adapter.itemCount > 0) rv.scrollToPosition(adapter.itemCount - 1)
            }
        }

        val etMessage = findViewById<TextInputEditText>(R.id.et_message)
        val btnSend = findViewById<MaterialButton>(R.id.btn_send)
        btnSend.isEnabled = false
        etMessage.addTextChangedListener {
            btnSend.isEnabled = !it.isNullOrBlank()
        }
        btnSend.setOnClickListener {
            val body = etMessage.text?.toString()?.trim().orEmpty()
            if (body.isEmpty()) return@setOnClickListener
            try {
                SmsSender.send(this, address, body, senderName)
                etMessage.setText("")
            } catch (e: Exception) {
                Toast.makeText(this, "Invio non riuscito", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun buildThread(messages: List<ReceivedSms>): List<MessageThreadItem> {
        val result = mutableListOf<MessageThreadItem>()
        var lastDay = Long.MIN_VALUE
        for (sms in messages) {
            val day = DateHeaders.dayStart(sms.timestamp)
            if (day != lastDay) {
                result.add(MessageThreadItem.DateHeader(DateHeaders.label(sms.timestamp)))
                lastDay = day
            }
            result.add(MessageThreadItem.Message(sms))
        }
        return result
    }
}
