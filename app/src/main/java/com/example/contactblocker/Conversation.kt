package com.example.contactblocker

/** One thread in the messages list, keyed by sender address. */
data class Conversation(
    val address: String,
    val senderName: String?,
    val lastBody: String,
    val lastTimestamp: Long,
    val lastWasBlocked: Boolean,
    val lastIsOutgoing: Boolean
) {
    val displayName: String
        get() = senderName?.takeIf { it.isNotBlank() } ?: address
}

sealed class ConversationListItem {
    data class DateHeader(val dateLabel: String) : ConversationListItem()
    data class Item(val conversation: Conversation) : ConversationListItem()
}
