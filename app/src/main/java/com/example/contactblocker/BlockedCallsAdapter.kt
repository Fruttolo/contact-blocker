package com.example.contactblocker

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.contactblocker.data.BlockedCall
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BlockedCallsAdapter : ListAdapter<BlockedCall, BlockedCallsAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_blocked_call, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvPhoneNumber: TextView = itemView.findViewById(R.id.tv_phone_number)
        private val tvTimestamp: TextView = itemView.findViewById(R.id.tv_timestamp)
        private val btnCopy: ImageButton = itemView.findViewById(R.id.btn_copy)
        private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())

        fun bind(blockedCall: BlockedCall) {
            tvPhoneNumber.text = blockedCall.phoneNumber
            tvTimestamp.text = dateFormat.format(Date(blockedCall.timestamp))
            btnCopy.setOnClickListener {
                val clipboard = itemView.context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("phone_number", blockedCall.phoneNumber))
                Toast.makeText(itemView.context, "Numero copiato", Toast.LENGTH_SHORT).show()
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<BlockedCall>() {
        override fun areItemsTheSame(oldItem: BlockedCall, newItem: BlockedCall): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: BlockedCall, newItem: BlockedCall): Boolean {
            return oldItem == newItem
        }
    }
}
