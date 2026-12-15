package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedSyllabusEntity::class,
        CachedChapterProgressEntity::class,
        CachedScheduleEntity::class,
        CachedStudySessionEntity::class,
        CachedQuestionSetEntity::class,
        CachedPracticeAttemptEntity::class,
        CachedTestAttemptEntity::class,
        CachedSharedResourceEntity::class,
        CachedResourceChunkEntity::class,
        CachedStudentProfileEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NeetOsDatabase : RoomDatabase() {
    abstract fun neetOsDao(): NeetOsDao

    companion object {
        @Volatile
        private var INSTANCE: NeetOsDatabase? = null

        fun getInstance(context: Context): NeetOsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NeetOsDatabase::class.java,
                    "neet_os_offline_cache.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
