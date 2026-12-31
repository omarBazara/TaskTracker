package com.dutylog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DutyDao {

    @Query("SELECT * FROM duty_entries WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): DutyEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DutyEntry): Long

    @Update
    suspend fun update(entry: DutyEntry)

    @Query("DELETE FROM duty_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM duty_entries ORDER BY date DESC")
    fun observeAll(): Flow<List<DutyEntry>>

    @Query("SELECT * FROM duty_entries WHERE date BETWEEN :from AND :to ORDER BY date ASC")
    suspend fun getRange(from: String, to: String): List<DutyEntry>

    @Query("SELECT * FROM duty_entries ORDER BY date DESC LIMIT 1")
    suspend fun getLatest(): DutyEntry?
}
