package com.glasstube.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class DownloadConverters {
    @TypeConverter
    fun fromStatus(status: DownloadStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): DownloadStatus =
        DownloadStatus.entries.firstOrNull { it.name == value } ?: DownloadStatus.FAILED
}

@Database(
    entities = [
        SubscriptionEntity::class,
        WatchHistoryEntity::class,
        DownloadEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(DownloadConverters::class)
abstract class GlassTubeDatabase : RoomDatabase() {
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var instance: GlassTubeDatabase? = null

        fun getInstance(context: Context): GlassTubeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GlassTubeDatabase::class.java,
                    "glasstube.db"
                ).build().also { instance = it }
            }
        }
    }
}
