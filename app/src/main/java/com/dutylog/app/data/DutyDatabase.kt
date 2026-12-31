package com.dutylog.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DutyEntry::class], version = 1, exportSchema = false)
abstract class DutyDatabase : RoomDatabase() {
    abstract fun dutyDao(): DutyDao

    companion object {
        @Volatile private var INSTANCE: DutyDatabase? = null

        fun getInstance(context: Context): DutyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DutyDatabase::class.java,
                    "duty_log.db"
                ).build().also { INSTANCE = it }
            }
    }
}
