package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NeetOsDao {

    // --- Profile ---
    @Query("SELECT * FROM cached_student_profile WHERE userId = :uid LIMIT 1")
    fun observeProfile(uid: String): Flow<CachedStudentProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: CachedStudentProfileEntity)

    // --- Syllabi ---
    @Query("SELECT * FROM cached_syllabi WHERE isOfficial = 1 ORDER BY updatedAtMs DESC")
    fun observeOfficialSyllabi(): Flow<List<CachedSyllabusEntity>>

    @Query("SELECT * FROM cached_syllabi WHERE isOfficial = 0 AND ownerUid = :uid ORDER BY updatedAtMs DESC")
    fun observePersonalSyllabi(uid: String): Flow<List<CachedSyllabusEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyllabi(items: List<CachedSyllabusEntity>)

    @Query("DELETE FROM cached_syllabi WHERE isOfficial = 1")
    suspend fun clearOfficialSyllabi()

    @Query("DELETE FROM cached_syllabi WHERE isOfficial = 1 AND id NOT IN (:activeIds)")
    suspend fun deleteOfficialSyllabiNotIn(activeIds: List<String>)

    @Query("DELETE FROM cached_syllabi WHERE id = :id")
    suspend fun deleteSyllabusById(id: String)

    // --- Chapter Progress ---
    @Query("SELECT * FROM cached_chapter_progress WHERE userId = :uid ORDER BY subject, chapterName")
    fun observeChapterProgress(uid: String): Flow<List<CachedChapterProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapterProgress(items: List<CachedChapterProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSingleChapterProgress(item: CachedChapterProgressEntity)

    // --- Schedules ---
    @Query("SELECT * FROM cached_schedules WHERE userId = :uid ORDER BY updatedAtMs DESC")
    fun observeSchedules(uid: String): Flow<List<CachedScheduleEntity>>

    @Query("SELECT * FROM cached_schedules WHERE userId = :uid AND mode = :mode ORDER BY updatedAtMs DESC LIMIT 1")
    suspend fun getLatestScheduleForMode(uid: String, mode: String): CachedScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedules(items: List<CachedScheduleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(item: CachedScheduleEntity)

    // --- Study Sessions ---
    @Query("SELECT * FROM cached_study_sessions WHERE userId = :uid ORDER BY createdAtMs DESC")
    fun observeStudySessions(uid: String): Flow<List<CachedStudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudySessions(items: List<CachedStudySessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudySession(item: CachedStudySessionEntity)

    // --- Cached Question Sets (Strictly Scoped per User UID) ---
    @Query("SELECT * FROM cached_question_sets WHERE userId = :uid ORDER BY createdAtMs DESC")
    fun observeCachedQuestionSets(uid: String): Flow<List<CachedQuestionSetEntity>>

    @Query("SELECT * FROM cached_question_sets WHERE userId = :uid AND cacheKey = :cacheKey LIMIT 1")
    suspend fun getCachedQuestionSet(uid: String, cacheKey: String): CachedQuestionSetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuestionSet(item: CachedQuestionSetEntity)

    // --- Practice Attempts ---
    @Query("SELECT * FROM cached_practice_attempts WHERE userId = :uid ORDER BY createdAtMs DESC")
    fun observePracticeAttempts(uid: String): Flow<List<CachedPracticeAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPracticeAttempts(items: List<CachedPracticeAttemptEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPracticeAttempt(item: CachedPracticeAttemptEntity)

    // --- Test Attempts ---
    @Query("SELECT * FROM cached_test_attempts WHERE userId = :uid ORDER BY createdAtMs DESC")
    fun observeTestAttempts(uid: String): Flow<List<CachedTestAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTestAttempts(items: List<CachedTestAttemptEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTestAttempt(item: CachedTestAttemptEntity)

    // --- Shared Resources & Chunks ---
    @Query("SELECT * FROM cached_shared_resources ORDER BY updatedAtMs DESC")
    fun observeSharedResources(): Flow<List<CachedSharedResourceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSharedResources(items: List<CachedSharedResourceEntity>)

    @Query("DELETE FROM cached_shared_resources")
    suspend fun clearSharedResources()

    @Query("DELETE FROM cached_shared_resources WHERE id NOT IN (:activeIds)")
    suspend fun deleteSharedResourcesNotIn(activeIds: List<String>)

    @Query("DELETE FROM cached_shared_resources WHERE id = :resourceId")
    suspend fun deleteSharedResourceById(resourceId: String)

    @Query("SELECT * FROM cached_resource_chunks WHERE resourceId = :resourceId ORDER BY pageNumber ASC, chunkIndex ASC")
    suspend fun getChunksForResource(resourceId: String): List<CachedResourceChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResourceChunks(items: List<CachedResourceChunkEntity>)

    @Query("DELETE FROM cached_resource_chunks WHERE resourceId = :resourceId")
    suspend fun deleteChunksForResource(resourceId: String)
}
