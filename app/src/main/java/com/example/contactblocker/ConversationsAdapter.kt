package com.example.contactblocker

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ConversationsAdapter(
    private val isInBlacklist: (Conversation) -> Boolean,
    private val onAddToBlacklist: (Conversation) -> Unit,
    private val onOpenConversation: (Conversation) -> Unit
) : ListAdapter<ConversationListItem, RecyclerView.ViewHolder>(DiffCallback()) {

    companion object {
        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_ITEM = 1
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is ConversationListItem.DateHeader -> VIEW_TYPE_HEADER
        is ConversationListItem.Item -> VIEW_TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_HEADER -> HeaderViewHolder(
                inflater.inflate(R.layout.item_date_header, parent, false)
            )
            else -> ConversationViewHolder(
                inflater.inflate(R.layout.item_conversation, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is ConversationListItem.DateHeader -> (holder as HeaderViewHolder).bind(item)
            is ConversationListItem.Item -> (holder as ConversationViewHolder).bind(item.conversation)
        }
    }

    class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvDateHeader: TextView = itemView.findViewById(R.id.tv_date_header)
        fun bind(header: ConversationListItem.DateHeader) {
            tvDateHeader.text = header.dateLabel
        }
    }

    inner class ConversationViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvSender: TextView = itemView.findViewById(R.id.tv_conv_sender)
        private val tvPreview: TextView = itemView.findViewById(R.id.tv_conv_preview)
        private val tvStatus: TextView = itemView.findViewById(R.id.tv_conv_status)
        private val tvBlacklist: TextView = itemView.findViewById(R.id.tv_conv_blacklist)
        private val tvTime: TextView = itemView.findViewById(R.id.tv_conv_time)
        private val btnAdd: ImageButton = itemView.findViewById(R.id.btn_add_to_blacklist)
        private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        fun bind(conv: Conversation) {
            tvSender.text = conv.displayName
            val prefix = if (conv.lastIsOutgoing) "Tu: " else ""
            tvPreview.text = prefix + conv.lastBody
            tvTime.text = timeFormat.format(Date(conv.lastTimestamp))

            when {
                conv.lastIsOutgoing -> {
                    tvStatus.text = "↗ Inviato"
                    tvStatus.setTextColor(Color.parseColor("#1565C0"))
                }
                conv.lastWasBlocked -> {
                    tvStatus.text = "🚫 Bloccato"
                    tvStatus.setTextColor(Color.parseColor("#C62828"))
                }
                else -> {
                    tvStatus.text = "✓ Consentito"
                    tvStatus.setTextColor(Color.parseColor("#2E7D32"))
                }
            }

            val inList = isInBlacklist(conv)
            tvBlacklist.text = if (inList) "· In blacklist" else "· Non in blacklist"
            btnAdd.visibility = if (inList) View.GONE else View.VISIBLE
            btnAdd.setOnClickListener { onAddToBlacklist(conv) }
            itemView.setOnClickListener { onOpenConversation(conv) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<ConversationListItem>() {
        override fun areItemsTheSame(oldItem: ConversationListItem, newItem: ConversationListItem): Boolean {
            return when {
                oldItem is ConversationListItem.DateHeader && newItem is ConversationListItem.DateHeader ->
                    oldItem.dateLabel == newItem.dateLabel
                oldItem is ConversationListItem.Item && newItem is ConversationListItem.Item ->
                    oldItem.conversation.address == newItem.conversation.address
                else -> false
            }
        }

        override fun areContentsTheSame(oldItem: ConversationListItem, newItem: ConversationListItem): Boolean =
            oldItem == newItem
    }
}
