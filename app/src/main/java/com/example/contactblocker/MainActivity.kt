package com.example.contactblocker

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TimePicker
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.contactblocker.data.AppDatabase
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val REQUEST_ID_CALL_SCREENING = 1
    private val REQUEST_ID_SMS_ROLE = 2
    private val PERMISSIONS_REQUEST_CODE = 100
    private val PREFS_NAME = "com.example.contactblocker.prefs"
    private val KEY_BLOCK_ENABLED = "block_enabled"
    private val KEY_SMS_BLOCK_ENABLED = "sms_block_enabled"

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val TAB_MESSAGES = 1
    }

    private lateinit var chipGroupTimeSlots: ChipGroup
    private lateinit var chipGroupBlacklist: ChipGroup
    private lateinit var conversationsAdapter: ConversationsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        setupTabs()
        setupCallsTab()
        setupMessagesTab()

        checkAndRequestPermissions()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val tabIndex = intent?.getIntExtra(EXTRA_OPEN_TAB, -1) ?: -1
        if (tabIndex >= 0) {
            findViewById<TabLayout>(R.id.tab_layout).getTabAt(tabIndex)?.select()
        }
    }

    private fun setupTabs() {
        val tabLayout = findViewById<TabLayout>(R.id.tab_layout)
        val callsContainer = findViewById<View>(R.id.calls_container)
        val messagesContainer = findViewById<View>(R.id.messages_container)

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                val callsSelected = tab.position == 0
                callsContainer.visibility = if (callsSelected) View.VISIBLE else View.GONE
                messagesContainer.visibility = if (callsSelected) View.GONE else View.VISIBLE
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    // ---------------- Calls tab ----------------

    private fun setupCallsTab() {
        val sharedPreferences = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val switchBlock = findViewById<SwitchCompat>(R.id.switch_block_calls)

        switchBlock.isChecked = sharedPreferences.getBoolean(KEY_BLOCK_ENABLED, true)
        switchBlock.setOnCheckedChangeListener { _, isChecked ->
            sharedPreferences.edit().putBoolean(KEY_BLOCK_ENABLED, isChecked).apply()
        }

        chipGroupTimeSlots = findViewById(R.id.chip_group_time_slots)
        refreshTimeSlots()

        findViewById<MaterialButton>(R.id.btn_add_time_slot).setOnClickListener {
            showAddTimeSlotDialog()
        }

        val rvBlockedCalls = findViewById<RecyclerView>(R.id.rv_blocked_calls)
        val adapter = BlockedCallsAdapter()
        rvBlockedCalls.layoutManager = LinearLayoutManager(this)
        rvBlockedCalls.adapter = adapter

        val database = AppDatabase.getDatabase(this)
        database.blockedCallDao().getAllBlockedCalls().observe(this) { calls ->
            adapter.submitList(groupCallsByDay(calls))
        }
    }

    private fun refreshTimeSlots() {
        chipGroupTimeSlots.removeAllViews()
        val slots = TimeSlotManager.getTimeSlots(this)
        if (slots.isEmpty()) {
            val chip = Chip(this).apply {
                text = "Nessuna fascia configurata"
                isEnabled = false
                isCheckable = false
            }
            chipGroupTimeSlots.addView(chip)
            return
        }
        for (slot in slots) {
            val chip = Chip(this).apply {
                text = slot.toString().replace("-", " → ")
                isCloseIconVisible = true
                isCheckable = false
                setOnCloseIconClickListener {
                    TimeSlotManager.removeTimeSlot(this@MainActivity, slot)
                    refreshTimeSlots()
                }
            }
            chipGroupTimeSlots.addView(chip)
        }
    }

    private fun showAddTimeSlotDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_time_slot, null)
        val tpStart = dialogView.findViewById<TimePicker>(R.id.tp_start)
        val tpEnd = dialogView.findViewById<TimePicker>(R.id.tp_end)
        tpStart.setIs24HourView(true)
        tpEnd.setIs24HourView(true)

        MaterialAlertDialogBuilder(this)
            .setTitle("Aggiungi fascia oraria")
            .setView(dialogView)
            .setPositiveButton("Aggiungi") { _, _ ->
                val slot = TimeSlot(
                    startHour = tpStart.hour,
                    startMinute = tpStart.minute,
                    endHour = tpEnd.hour,
                    endMinute = tpEnd.minute
                )
                TimeSlotManager.addTimeSlot(this, slot)
                refreshTimeSlots()
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    // ---------------- Messages tab ----------------

    private fun setupMessagesTab() {
        val sharedPreferences = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val switchBlockSms = findViewById<SwitchCompat>(R.id.switch_block_sms)

        switchBlockSms.isChecked = sharedPreferences.getBoolean(KEY_SMS_BLOCK_ENABLED, true)
        switchBlockSms.setOnCheckedChangeListener { _, isChecked ->
            sharedPreferences.edit().putBoolean(KEY_SMS_BLOCK_ENABLED, isChecked).apply()
        }

        chipGroupBlacklist = findViewById(R.id.chip_group_blacklist)
        refreshBlacklist()

        findViewById<MaterialButton>(R.id.btn_add_blacklist).setOnClickListener {
            showAddBlacklistDialog()
        }

        val rvReceivedSms = findViewById<RecyclerView>(R.id.rv_received_sms)
        conversationsAdapter = ConversationsAdapter(
            isInBlacklist = { conv ->
                BlacklistManager.isBlocked(this, conv.address, conv.senderName)
            },
            onAddToBlacklist = { conv ->
                val entry = conv.senderName?.takeIf { it.isNotBlank() } ?: conv.address
                BlacklistManager.addEntry(this, entry)
                Toast.makeText(this, "Aggiunto alla blacklist: $entry", Toast.LENGTH_SHORT).show()
                refreshBlacklist()
                notifyReceivedSmsChanged()
            },
            onOpenConversation = { conv ->
                val intent = Intent(this, ConversationActivity::class.java).apply {
                    putExtra(ConversationActivity.EXTRA_ADDRESS, conv.address)
                    putExtra(ConversationActivity.EXTRA_SENDER_NAME, conv.senderName)
                }
                startActivity(intent)
            }
        )
        rvReceivedSms.layoutManager = LinearLayoutManager(this)
        rvReceivedSms.adapter = conversationsAdapter

        val database = AppDatabase.getDatabase(this)
        database.receivedSmsDao().getAllReceivedSms().observe(this) { list ->
            conversationsAdapter.submitList(groupConversations(list))
        }
    }

    private fun groupConversations(
        messages: List<com.example.contactblocker.data.ReceivedSms>
    ): List<ConversationListItem> {
        val conversations = messages
            .filter { it.address.isNotEmpty() }
            .groupBy { it.address }
            .map { (address, msgs) ->
                val last = msgs.maxByOrNull { it.timestamp }!!
                val name = msgs.firstOrNull { !it.senderName.isNullOrBlank() }?.senderName
                Conversation(
                    address = address,
                    senderName = name,
                    lastBody = last.body,
                    lastTimestamp = last.timestamp,
                    lastWasBlocked = last.wasBlocked,
                    lastIsOutgoing = last.isOutgoing
                )
            }
            .sortedByDescending { it.lastTimestamp }

        val result = mutableListOf<ConversationListItem>()
        var lastDay = Long.MIN_VALUE
        for (conv in conversations) {
            val day = DateHeaders.dayStart(conv.lastTimestamp)
            if (day != lastDay) {
                result.add(ConversationListItem.DateHeader(DateHeaders.label(conv.lastTimestamp)))
                lastDay = day
            }
            result.add(ConversationListItem.Item(conv))
        }
        return result
    }

    private fun refreshBlacklist() {
        chipGroupBlacklist.removeAllViews()
        val entries = BlacklistManager.getEntries(this)
        if (entries.isEmpty()) {
            val chip = Chip(this).apply {
                text = "Blacklist vuota"
                isEnabled = false
                isCheckable = false
            }
            chipGroupBlacklist.addView(chip)
            return
        }
        for (entry in entries) {
            val chip = Chip(this).apply {
                text = entry
                isCloseIconVisible = true
                isCheckable = false
                setOnCloseIconClickListener {
                    BlacklistManager.removeEntry(this@MainActivity, entry)
                    refreshBlacklist()
                    notifyReceivedSmsChanged()
                }
            }
            chipGroupBlacklist.addView(chip)
        }
    }

    private fun notifyReceivedSmsChanged() {
        if (::conversationsAdapter.isInitialized) {
            conversationsAdapter.notifyItemRangeChanged(0, conversationsAdapter.itemCount)
        }
    }

    private fun showAddBlacklistDialog() {
        val input = EditText(this).apply {
            hint = "Numero o nome"
        }
        val container = LinearLayout(this).apply {
            setPadding(48, 16, 48, 0)
            addView(input)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Aggiungi alla blacklist")
            .setView(container)
            .setPositiveButton("Aggiungi") { _, _ ->
                val entry = input.text.toString().trim()
                if (entry.isNotEmpty()) {
                    BlacklistManager.addEntry(this, entry)
                    refreshBlacklist()
                    notifyReceivedSmsChanged()
                }
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    // ---------------- Permissions & roles ----------------

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS,
            Manifest.permission.SEND_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), PERMISSIONS_REQUEST_CODE)
        } else {
            requestCallScreeningRoleIfNeeded()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            val denied = permissions.filterIndexed { index, _ ->
                grantResults.getOrNull(index) != PackageManager.PERMISSION_GRANTED
            }
            // Core call-blocking permissions are mandatory; SMS ones are optional.
            val mandatoryDenied = denied.any {
                it == Manifest.permission.READ_CONTACTS || it == Manifest.permission.READ_PHONE_STATE
            }
            if (mandatoryDenied) {
                Toast.makeText(this, "Permessi necessari non concessi. L'app verrà chiusa.", Toast.LENGTH_LONG).show()
                finish()
            } else {
                requestCallScreeningRoleIfNeeded()
            }
        }
    }

    private fun requestCallScreeningRoleIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(Context.ROLE_SERVICE) as RoleManager
            if (roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                startActivityForResult(intent, REQUEST_ID_CALL_SCREENING)
                return
            }
        }
        requestSmsRoleIfNeeded()
    }

    private fun requestSmsRoleIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(Context.ROLE_SERVICE) as RoleManager
            if (roleManager.isRoleAvailable(RoleManager.ROLE_SMS) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_SMS)) {
                val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
                startActivityForResult(intent, REQUEST_ID_SMS_ROLE)
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQUEST_ID_CALL_SCREENING -> {
                if (resultCode != RESULT_OK) {
                    Toast.makeText(this, "Permesso filtro chiamate negato. L'app verrà chiusa.", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    requestSmsRoleIfNeeded()
                }
            }
            REQUEST_ID_SMS_ROLE -> {
                if (resultCode != RESULT_OK) {
                    Toast.makeText(
                        this,
                        "App SMS predefinita non impostata: il blocco SMS non funzionerà.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun groupCallsByDay(calls: List<com.example.contactblocker.data.BlockedCall>): List<BlockedCallListItem> {
        val result = mutableListOf<BlockedCallListItem>()
        val dateFormat = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val yesterday = today - 86_400_000L

        var lastKey = ""
        for (call in calls) {
            val dayStart = Calendar.getInstance().apply {
                timeInMillis = call.timestamp
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val key = dayStart.toString()
            if (key != lastKey) {
                val label = when (dayStart) {
                    today -> "Oggi"
                    yesterday -> "Ieri"
                    else -> dateFormat.format(Date(call.timestamp))
                }
                result.add(BlockedCallListItem.DateHeader(label))
                lastKey = key
            }
            result.add(BlockedCallListItem.CallItem(call))
        }
        return result
    }
}
