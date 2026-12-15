package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_syllabi")
data class CachedSyllabusEntity(
    @PrimaryKey val id: String,
    val isOfficial: Boolean,
    val ownerUid: String,
    val title: String,
    val academicYear: String,
    val version: String,
    val publicationStatus: String,
    val sourceDocumentName: String,
    val chaptersJson: String,
    val updatedAtMs: Long
)

@Entity(tableName = "cached_chapter_progress")
data class CachedChapterProgressEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val syllabusId: String,
    val subject: String,
    val chapterName: String,
    val completed: Boolean,
    val revisionCount: Int,
    val confidenceLevel: String,
    val accuracyPercent: Double,
    val updatedAtMs: Long
)

@Entity(tableName = "cached_schedules")
data class CachedScheduleEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val mode: String,
    val title: String,
    val summary: String,
    val syllabusId: String,
    val syllabusVersion: String,
    val itemsJson: String,
    val milestonesJson: String,
    val active: Boolean,
    val updatedAtMs: Long
)

@Entity(tableName = "cached_study_sessions")
data class CachedStudySessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val mode: String,
    val subject: String,
    val chapter: String,
    val durationMinutes: Int,
    val dayKey: String,
    val createdAtMs: Long
)

@Entity(tableName = "cached_question_sets")
data class CachedQuestionSetEntity(
    @PrimaryKey val cacheKey: String,
    val userId: String,
    val subject: String,
    val chapter: String,
    val topic: String,
    val difficulty: String,
    val sourceResourceId: String,
    val questionsJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "cached_practice_attempts")
data class CachedPracticeAttemptEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val subject: String,
    val chapter: String,
    val topic: String,
    val difficulty: String,
    val sourceResourceId: String,
    val totalQuestions: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val accuracyPercent: Double,
    val durationSeconds: Int,
    val weakTopicsJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "cached_test_attempts")
data class CachedTestAttemptEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val testType: String,
    val title: String,
    val subject: String,
    val chapter: String,
    val totalQuestions: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val unattemptedCount: Int,
    val marksObtained: Double,
    val maxMarks: Double,
    val accuracyPercent: Double,
    val durationSeconds: Int,
    val subjectBreakdownJson: String,
    val weakTopicsJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "cached_shared_resources")
data class CachedSharedResourceEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val subject: String,
    val chapter: String,
    val topic: String,
    val resourceType: String,
    val academicYear: String,
    val originalFileName: String,
    val localPdfPath: String,
    val fileSize: Long,
    val fileType: String,
    val version: String,
    val publicationStatus: String,
    val processingStatus: String,
    val contentHash: String,
    val extractedTextStatus: String,
    val pageCount: Int,
    val chunkCount: Int,
    val downloadAllowed: Boolean,
    val updatedAtMs: Long
)

@Entity(tableName = "cached_resource_chunks")
data class CachedResourceChunkEntity(
    @PrimaryKey val id: String,
    val resourceId: String,
    val resourceTitle: String,
    val subject: String,
    val chapter: String,
    val topic: String,
    val pageNumber: Int,
    val chunkIndex: Int,
    val content: String,
    val publicationStatus: String
)

@Entity(tableName = "cached_student_profile")
data class CachedStudentProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val email: String,
    val targetExamDate: String,
    val dailyStudyHours: Int,
    val sleepTime: String,
    val wakeUpTime: String,
    val coachingHours: Int,
    val breakMinutes: Int,
    val preferredSubject: String,
    val selectedSyllabusId: String,
    val selectedSyllabusType: String,
    val accountStatus: String,
    val onboardingCompleted: Boolean,
    val updatedAtMs: Long
)
