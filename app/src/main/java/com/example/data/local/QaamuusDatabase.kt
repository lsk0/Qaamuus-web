package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WordEntity::class,
        WordHistoryEntity::class,
        SearchHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class QaamuusDatabase : RoomDatabase() {
    abstract fun qaamuusDao(): QaamuusDao

    companion object {
        @Volatile
        private var INSTANCE: QaamuusDatabase? = null

        fun getInstance(context: Context): QaamuusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QaamuusDatabase::class.java,
                    "qaamuus_offline.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
