package com.example.contactblocker

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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

class BlockedCallsAdapter : ListAdapter<BlockedCallListItem, RecyclerView.ViewHolder>(DiffCallback()) {

    companion object {
        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_CALL = 1
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is BlockedCallListItem.DateHeader -> VIEW_TYPE_HEADER
        is BlockedCallListItem.CallItem -> VIEW_TYPE_CALL
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_HEADER -> HeaderViewHolder(
                inflater.inflate(R.layout.item_date_header, parent, false)
            )
            else -> CallViewHolder(
                inflater.inflate(R.layout.item_blocked_call, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is BlockedCallListItem.DateHeader -> (holder as HeaderViewHolder).bind(item)
            is BlockedCallListItem.CallItem -> (holder as CallViewHolder).bind(item.call)
        }
    }

    class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvDateHeader: TextView = itemView.findViewById(R.id.tv_date_header)

        fun bind(header: BlockedCallListItem.DateHeader) {
            tvDateHeader.text = header.dateLabel
        }
    }

    class CallViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvPhoneNumber: TextView = itemView.findViewById(R.id.tv_phone_number)
        private val tvTimestamp: TextView = itemView.findViewById(R.id.tv_timestamp)
        private val btnCopy: ImageButton = itemView.findViewById(R.id.btn_copy)
        private val btnTruecaller: ImageButton = itemView.findViewById(R.id.btn_truecaller)
        private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        fun bind(blockedCall: BlockedCall) {
            tvPhoneNumber.text = blockedCall.phoneNumber
            tvTimestamp.text = timeFormat.format(Date(blockedCall.timestamp))
            btnCopy.setOnClickListener {
                val clipboard = itemView.context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("phone_number", blockedCall.phoneNumber))
                Toast.makeText(itemView.context, "Numero copiato", Toast.LENGTH_SHORT).show()
            }
            btnTruecaller.setOnClickListener {
                val number = blockedCall.phoneNumber.let {
                    if (it.startsWith("+39")) it.substring(3) else it
                }
                val url = "https://www.truecaller.com/search/it/${Uri.encode(number)}"
                itemView.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<BlockedCallListItem>() {
        override fun areItemsTheSame(oldItem: BlockedCallListItem, newItem: BlockedCallListItem): Boolean {
            return when {
                oldItem is BlockedCallListItem.DateHeader && newItem is BlockedCallListItem.DateHeader ->
                    oldItem.dateLabel == newItem.dateLabel
                oldItem is BlockedCallListItem.CallItem && newItem is BlockedCallListItem.CallItem ->
                    oldItem.call.id == newItem.call.id
                else -> false
            }
        }

        override fun areContentsTheSame(oldItem: BlockedCallListItem, newItem: BlockedCallListItem): Boolean {
            return oldItem == newItem
        }
    }
}
