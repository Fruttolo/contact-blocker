package com.example.contactblocker

import android.Manifest
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.contactblocker.data.AppDatabase
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val REQUEST_ID_CALL_SCREENING = 1
    private val PERMISSIONS_REQUEST_CODE = 100
    private val PREFS_NAME = "com.example.contactblocker.prefs"
    private val KEY_BLOCK_ENABLED = "block_enabled"

    private lateinit var llTimeSlots: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val sharedPreferences = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val switchBlock = findViewById<SwitchCompat>(R.id.switch_block_calls)

        switchBlock.isChecked = sharedPreferences.getBoolean(KEY_BLOCK_ENABLED, true)
        switchBlock.setOnCheckedChangeListener { _, isChecked ->
            sharedPreferences.edit().putBoolean(KEY_BLOCK_ENABLED, isChecked).apply()
        }

        findViewById<Button>(R.id.btn_request_role).setOnClickListener {
            requestCallScreeningRole()
        }

        llTimeSlots = findViewById(R.id.ll_time_slots)
        refreshTimeSlots()

        findViewById<Button>(R.id.btn_add_time_slot).setOnClickListener {
            showAddTimeSlotDialog()
        }

        val rvBlockedCalls = findViewById<RecyclerView>(R.id.rv_blocked_calls)
        val adapter = BlockedCallsAdapter()
        rvBlockedCalls.layoutManager = LinearLayoutManager(this)
        rvBlockedCalls.adapter = adapter

        val database = AppDatabase.getDatabase(this)
        database.blockedCallDao().getAllBlockedCalls().observe(this) { calls ->
            adapter.submitList(calls)
        }

        checkPermissions()
    }

    private fun refreshTimeSlots() {
        llTimeSlots.removeAllViews()
        val slots = TimeSlotManager.getTimeSlots(this)
        if (slots.isEmpty()) {
            val tv = TextView(this).apply {
                text = "Nessuna fascia oraria configurata"
                setTextColor(0xFF888888.toInt())
                setPadding(0, 4, 0, 4)
            }
            llTimeSlots.addView(tv)
            return
        }
        for (slot in slots) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, 4, 0, 4)
            }
            val tv = TextView(this).apply {
                text = slot.toString().replace("-", "  →  ")
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btnRemove = Button(this).apply {
                text = "Rimuovi"
                setOnClickListener {
                    TimeSlotManager.removeTimeSlot(this@MainActivity, slot)
                    refreshTimeSlots()
                }
            }
            row.addView(tv)
            row.addView(btnRemove)
            llTimeSlots.addView(row)
        }
    }

    private fun showAddTimeSlotDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_time_slot, null)
        val tpStart = dialogView.findViewById<TimePicker>(R.id.tp_start)
        val tpEnd = dialogView.findViewById<TimePicker>(R.id.tp_end)
        tpStart.setIs24HourView(true)
        tpEnd.setIs24HourView(true)

        AlertDialog.Builder(this)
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

    private fun checkPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val listPermissionsNeeded = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (listPermissionsNeeded.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, listPermissionsNeeded.toTypedArray(), PERMISSIONS_REQUEST_CODE)
        }
    }

    private fun requestCallScreeningRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(Context.ROLE_SERVICE) as RoleManager
            if (roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                if (!roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                    val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                    startActivityForResult(intent, REQUEST_ID_CALL_SCREENING)
                } else {
                    Toast.makeText(this, "Il ruolo di blocco chiamate è già attivo", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_ID_CALL_SCREENING) {
            if (resultCode == RESULT_OK) {
                Toast.makeText(this, "App impostata come filtro chiamate", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Permesso negato", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
