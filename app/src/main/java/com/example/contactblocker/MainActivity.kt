package com.example.contactblocker

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {

    private val REQUEST_ID_CALL_SCREENING = 1
    private val PERMISSIONS_REQUEST_CODE = 100
    private val PREFS_NAME = "com.example.contactblocker.prefs"
    private val KEY_BLOCK_ENABLED = "block_enabled"

    private lateinit var chipGroupTimeSlots: ChipGroup

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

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

        checkAndRequestPermissions()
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

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE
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
            if (grantResults.any { it != PackageManager.PERMISSION_GRANTED }) {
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
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_ID_CALL_SCREENING) {
            if (resultCode != RESULT_OK) {
                Toast.makeText(this, "Permesso filtro chiamate negato. L'app verrà chiusa.", Toast.LENGTH_LONG).show()
                finish()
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
