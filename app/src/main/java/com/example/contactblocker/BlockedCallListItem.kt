package com.example.contactblocker

import com.example.contactblocker.data.BlockedCall

sealed class BlockedCallListItem {
    data class DateHeader(val dateLabel: String) : BlockedCallListItem()
    data class CallItem(val call: BlockedCall) : BlockedCallListItem()
}
