package com.anydl.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.anydl.app.core.database.dao.DownloadDao
import com.anydl.app.core.database.dao.SearchHistoryDao
import com.anydl.app.core.database.entity.DownloadEntity
import com.anydl.app.core.database.entity.SearchHistoryEntity

@Database(
    entities = [DownloadEntity::class, SearchHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AnyDlDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: AnyDlDatabase? = null

        fun getInstance(context: Context): AnyDlDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AnyDlDatabase::class.java,
                    "anydl_database.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}

