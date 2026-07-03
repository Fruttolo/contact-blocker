package com.example.contactblocker.data

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ReceivedSmsDao {
    @Query("SELECT * FROM received_sms ORDER BY timestamp DESC")
    fun getAllReceivedSms(): LiveData<List<ReceivedSms>>

    @Query("SELECT * FROM received_sms WHERE address = :address ORDER BY timestamp ASC")
    fun getMessagesForAddress(address: String): LiveData<List<ReceivedSms>>

    @Insert
    suspend fun insert(sms: ReceivedSms)

    @Query("DELETE FROM received_sms")
    suspend fun deleteAll()
}
