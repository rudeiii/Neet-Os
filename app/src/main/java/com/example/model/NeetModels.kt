package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class NeetSubject(val displayName: String) {
    PHYSICS("Physics"),
    CHEMISTRY("Chemistry"),
    BIOLOGY("Biology");

    companion object {
        fun fromName(raw: String?): NeetSubject =
            entries.firstOrNull {
                it.displayName.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: BIOLOGY

        val allDisplayNames: List<String> = entries.map { it.displayName }
    }
}

enum class PublicationStatus {
    DRAFT, PUBLISHED, ARCHIVED;

    companion object {
        fun safeValueOf(raw: String?): PublicationStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class ProcessingStatus {
    PENDING, PROCESSING, COMPLETED, FAILED;

    companion object {
        fun safeValueOf(raw: String?): ProcessingStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ExtractedTextStatus {
    NONE, LOCAL_TEXT, OCR, PARTIAL, FAILED;

    companion object {
        fun safeValueOf(raw: String?): ExtractedTextStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class ResourceType(val label: String) {
    QUESTION_BANK("Question Bank"),
    REFERENCE_BOOK("Reference Book"),
    STUDY_NOTES("Study Notes"),
    PRACTICE_SHEET("Practice Sheet"),
    PYQ_COLLECTION("PYQ Collection"),
    REVISION_MATERIAL("Revision Material"),
    TOPIC_PDF("Topic-wise PDF"),
    OTHER("Other NEET Resource");

    companion object {
        fun safeValueOf(raw: String?): ResourceType =
            entries.firstOrNull { it.name == raw } ?: STUDY_NOTES
    }
}

enum class ScheduleMode(val label: String, val aiFeatureName: String) {
    DAILY("Daily", "DAILY_SCHEDULE"),
    WEEKLY("Weekly", "WEEKLY_SCHEDULE"),
    MONTHLY("Monthly", "MONTHLY_SCHEDULE"),
    ROADMAP("Full Roadmap", "FULL_ROADMAP");

    companion object {
        fun safeValueOf(raw: String?): ScheduleMode =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class DifficultyLevel(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    companion object {
        fun safeValueOf(raw: String?): DifficultyLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class ChapterPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun safeValueOf(raw: String?): ChapterPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class ConfidenceLevel(val label: String) {
    WEAK("Weak"),
    MODERATE("Moderate"),
    STRONG("Strong");

    companion object {
        fun safeValueOf(raw: String?): ConfidenceLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MODERATE
    }
}

enum class TimerMode(val label: String) {
    POMODORO("Pomodoro"),
    CUSTOM("Custom"),
    STOPWATCH("Stopwatch");

    companion object {
        fun safeValueOf(raw: String?): TimerMode =
            entries.firstOrNull { it.name == raw } ?: POMODORO
    }
}

enum class NeetTestType(val label: String, val defaultQuestions: Int, val defaultMinutes: Int) {
    CHAPTER("Chapter Test", 15, 20),
    TOPIC("Topic Test", 10, 15),
    SUBJECT("Subject Test", 30, 45),
    WEEKLY("Weekly Test", 30, 45),
    MIXED("Mixed Practice Test", 20, 30),
    FULL_MOCK("Full NEET Mock", 45, 60);

    companion object {
        fun safeValueOf(raw: String?): NeetTestType =
            entries.firstOrNull { it.name == raw } ?: CHAPTER
    }
}

// --- Structured Domain Models ---

@Keep
@IgnoreExtraProperties
data class SyllabusChapter(
    val id: String = "",
    val subject: String = "Biology",
    val chapterName: String = "",
    val topics: List<String> = emptyList(),
    val subtopics: List<String> = emptyList(),
    val priority: String = "MEDIUM",
    val difficulty: String = "MEDIUM",
    val estimatedHours: Int = 6,
    val recommendedRevisions: Int = 3
)

@Keep
@IgnoreExtraProperties
data class OfficialSyllabus(
    @DocumentId val id: String = "",
    val title: String = "",
    val academicYear: String = "2026-27",
    val version: String = "v1.0",
    val publicationStatus: String = "DRAFT",
    val sourceDocumentName: String = "",
    val chapters: List<SyllabusChapter> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalSyllabus(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val academicYear: String = "2026-27",
    val chapters: List<SyllabusChapter> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedResource(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val subject: String = "Biology",
    val chapter: String = "",
    val topic: String = "",
    val resourceType: String = "STUDY_NOTES",
    val academicYear: String = "2026-27",
    val originalFileName: String = "",
    val storageLocation: String = "",
    val fileSize: Long = 0L,
    val fileType: String = "application/pdf",
    val version: String = "1.0",
    val adminId: String = "",
    val publicationStatus: String = "DRAFT",
    val processingStatus: String = "PENDING",
    val contentHash: String = "",
    val extractedTextStatus: String = "NONE",
    val pageCount: Int = 0,
    val chunkCount: Int = 0,
    val downloadAllowed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResourceChunk(
    @DocumentId val id: String = "",
    val resourceId: String = "",
    val resourceTitle: String = "",
    val subject: String = "Biology",
    val chapter: String = "",
    val topic: String = "",
    val pageNumber: Int = 1,
    val chunkIndex: Int = 0,
    val content: String = "",
    val publicationStatus: String = "DRAFT",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val priority: String = "NORMAL",
    val publicationStatus: String = "PUBLISHED",
    val adminId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiUsageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val feature: String = "DAILY_SCHEDULE",
    val modelId: String = "",
    val estimatedInputTokens: Int = 0,
    val estimatedOutputTokens: Int = 0,
    val latencyMs: Long = 0L,
    val status: String = "SUCCESS",
    val errorCategory: String = "",
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val targetExamDate: String = "2027-05-02",
    val dailyStudyHours: Int = 8,
    val sleepTime: String = "23:00",
    val wakeUpTime: String = "06:00",
    val coachingHours: Int = 4,
    val breakMinutes: Int = 15,
    val preferredSubject: String = "Balanced",
    val selectedSyllabusId: String = "",
    val selectedSyllabusType: String = "OFFICIAL",
    val accountStatus: String = "ACTIVE",
    val onboardingCompleted: Boolean = false,
    val totalStudyMinutes: Int = 0,
    val completedChaptersCount: Int = 0,
    val totalTestsTaken: Int = 0,
    val averageAccuracy: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChapterProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val syllabusId: String = "",
    val subject: String = "Biology",
    val chapterName: String = "",
    val completed: Boolean = false,
    val revisionCount: Int = 0,
    val confidenceLevel: String = "MODERATE",
    val accuracyPercent: Double = 0.0,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScheduleTaskItem(
    val id: String = "",
    val timeSlot: String = "",
    val periodLabel: String = "",
    val subject: String = "Biology",
    val chapter: String = "",
    val topic: String = "",
    val activityType: String = "LEARNING", // LEARNING, PRACTICE, REVISION, TEST, BREAK, BUFFER
    val description: String = "",
    val targetQuestions: Int = 0,
    val priority: String = "MEDIUM",
    val durationMinutes: Int = 45,
    val status: String = "PENDING", // PENDING, COMPLETED, SKIPPED, RESCHEDULED
    val personalTask: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class StudySchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = "DAILY",
    val title: String = "",
    val summary: String = "",
    val syllabusId: String = "",
    val syllabusVersion: String = "",
    val items: List<ScheduleTaskItem> = emptyList(),
    val milestones: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = "POMODORO",
    val subject: String = "Biology",
    val chapter: String = "",
    val durationMinutes: Int = 25,
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PracticeQuestion(
    val id: String = "",
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int = 0,
    val explanation: String = "",
    val subject: String = "Biology",
    val chapter: String = "",
    val topic: String = "",
    val difficulty: String = "MEDIUM",
    val sourceResourceTitle: String = "",
    val sourcePageNumber: Int? = null,
    val sourceExcerpt: String = ""
)

@Keep
@IgnoreExtraProperties
data class PracticeAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Biology",
    val chapter: String = "",
    val topic: String = "",
    val difficulty: String = "MEDIUM",
    val sourceResourceId: String = "",
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val accuracyPercent: Double = 0.0,
    val durationSeconds: Int = 0,
    val weakTopics: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val testType: String = "CHAPTER",
    val title: String = "",
    val subject: String = "",
    val chapter: String = "",
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unattemptedCount: Int = 0,
    val marksObtained: Double = 0.0,
    val maxMarks: Double = 0.0,
    val positiveMarks: Double = 4.0,
    val negativeMarks: Double = 1.0,
    val accuracyPercent: Double = 0.0,
    val durationSeconds: Int = 0,
    val configuredMinutes: Int = 30,
    val subjectBreakdown: Map<String, Double> = emptyMap(),
    val weakTopics: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
