package com.example.contactblocker

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.contactblocker.data.ReceivedSms
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class MessageThreadItem {
    data class DateHeader(val dateLabel: String) : MessageThreadItem()
    data class Message(val sms: ReceivedSms) : MessageThreadItem()
}

class MessageThreadAdapter :
    ListAdapter<MessageThreadItem, RecyclerView.ViewHolder>(DiffCallback()) {

    companion object {
        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_IN = 1
        private const val VIEW_TYPE_OUT = 2
    }

    override fun getItemViewType(position: Int): Int = when (val item = getItem(position)) {
        is MessageThreadItem.DateHeader -> VIEW_TYPE_HEADER
        is MessageThreadItem.Message -> if (item.sms.isOutgoing) VIEW_TYPE_OUT else VIEW_TYPE_IN
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_HEADER -> HeaderViewHolder(
                inflater.inflate(R.layout.item_date_header, parent, false)
            )
            VIEW_TYPE_OUT -> BubbleViewHolder(
                inflater.inflate(R.layout.item_message_out, parent, false)
            )
            else -> BubbleViewHolder(
                inflater.inflate(R.layout.item_message_in, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is MessageThreadItem.DateHeader -> (holder as HeaderViewHolder).bind(item)
            is MessageThreadItem.Message -> (holder as BubbleViewHolder).bind(item.sms)
        }
    }

    class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvDateHeader: TextView = itemView.findViewById(R.id.tv_date_header)
        fun bind(header: MessageThreadItem.DateHeader) {
            tvDateHeader.text = header.dateLabel
        }
    }

    class BubbleViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvBody: TextView = itemView.findViewById(R.id.tv_bubble_body)
        private val tvTime: TextView = itemView.findViewById(R.id.tv_bubble_time)
        private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        fun bind(sms: ReceivedSms) {
            tvBody.text = sms.body
            val time = timeFormat.format(Date(sms.timestamp))
            tvTime.text = if (!sms.isOutgoing && sms.wasBlocked) "$time · 🚫 Bloccato" else time
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<MessageThreadItem>() {
        override fun areItemsTheSame(oldItem: MessageThreadItem, newItem: MessageThreadItem): Boolean {
            return when {
                oldItem is MessageThreadItem.DateHeader && newItem is MessageThreadItem.DateHeader ->
                    oldItem.dateLabel == newItem.dateLabel
                oldItem is MessageThreadItem.Message && newItem is MessageThreadItem.Message ->
                    oldItem.sms.id == newItem.sms.id
                else -> false
            }
        }

        override fun areContentsTheSame(oldItem: MessageThreadItem, newItem: MessageThreadItem): Boolean =
            oldItem == newItem
    }
}
