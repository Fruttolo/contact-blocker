package com.example.contactblocker.data

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface BlockedCallDao {
    @Query("SELECT * FROM blocked_calls ORDER BY timestamp DESC")
    fun getAllBlockedCalls(): LiveData<List<BlockedCall>>

    @Insert
    suspend fun insert(blockedCall: BlockedCall)

    @Query("DELETE FROM blocked_calls")
    suspend fun deleteAll()
}
