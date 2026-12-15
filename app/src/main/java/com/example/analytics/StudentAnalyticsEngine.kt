package com.example.analytics

import com.example.model.ChapterProgress
import com.example.model.NeetSubject
import com.example.model.PracticeAttempt
import com.example.model.StudySchedule
import com.example.model.StudySession
import com.example.model.SyllabusChapter
import com.example.model.TestAttempt
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SubjectProgressSummary(
    val subject: String,
    val totalChapters: Int,
    val completedChapters: Int,
    val completionPercent: Double,
    val averageAccuracy: Double,
    val studyMinutes: Int
)

data class StudentAnalyticsSnapshot(
    val totalStudyMinutes: Int,
    val todayStudyMinutes: Int,
    val weekStudyMinutes: Int,
    val monthStudyMinutes: Int,
    val overallSyllabusPercent: Double,
    val completedChaptersCount: Int,
    val totalChaptersCount: Int,
    val subjectBreakdown: List<SubjectProgressSummary>,
    val testAccuracyPercent: Double,
    val questionAccuracyPercent: Double,
    val weakSubjects: List<String>,
    val weakChapters: List<String>,
    val revisionCompletionPercent: Double,
    val studyConsistencyDays: Int,
    val scheduleCompletionPercent: Double,
    val pendingRevisionChapters: List<String>
)

/**
 * Pure local analytics engine computing real student metrics without any Gemini calls
 * and without fabricating statistics.
 */
object StudentAnalyticsEngine {

    fun compute(
        syllabusChapters: List<SyllabusChapter>,
        progressList: List<ChapterProgress>,
        sessions: List<StudySession>,
        practiceAttempts: List<PracticeAttempt>,
        testAttempts: List<TestAttempt>,
        schedules: List<StudySchedule>
    ): StudentAnalyticsSnapshot {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStr = dateFmt.format(Date())

        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        val weekCutoff = dateFmt.format(cal.time)

        val calMonth = Calendar.getInstance()
        calMonth.add(Calendar.DAY_OF_YEAR, -29)
        val monthCutoff = dateFmt.format(calMonth.time)

        val totalMinutes = sessions.sumOf { it.durationMinutes }
        val todayMinutes = sessions.filter { it.dayKey == todayStr }.sumOf { it.durationMinutes }
        val weekMinutes = sessions.filter { it.dayKey >= weekCutoff }.sumOf { it.durationMinutes }
        val monthMinutes = sessions.filter { it.dayKey >= monthCutoff }.sumOf { it.durationMinutes }
        val consistencyDays = sessions.filter { it.dayKey >= monthCutoff }.map { it.dayKey }.distinct().size

        val progressMap = progressList.associateBy { "${it.subject}:${it.chapterName}".lowercase() }
        val totalChapters = syllabusChapters.size
        val completedChapters = syllabusChapters.count { ch ->
            progressMap["${ch.subject}:${ch.chapterName}".lowercase()]?.completed == true
        }
        val overallSyllabusPercent = if (totalChapters > 0) (completedChapters * 100.0 / totalChapters) else 0.0

        val totalRecommendedRevisions = syllabusChapters.sumOf { it.recommendedRevisions.coerceAtLeast(1) }
        val completedRevisions = syllabusChapters.sumOf { ch ->
            val actual = progressMap["${ch.subject}:${ch.chapterName}".lowercase()]?.revisionCount ?: 0
            actual.coerceAtMost(ch.recommendedRevisions.coerceAtLeast(1))
        }
        val revisionPercent = if (totalRecommendedRevisions > 0) {
            (completedRevisions * 100.0 / totalRecommendedRevisions)
        } else 0.0

        val pendingRevisions = syllabusChapters.filter { ch ->
            val p = progressMap["${ch.subject}:${ch.chapterName}".lowercase()]
            p != null && p.completed && p.revisionCount < ch.recommendedRevisions
        }.map { "${it.subject}: ${it.chapterName}" }

        val subjectSummaries = NeetSubject.entries.map { subj ->
            val subjChapters = syllabusChapters.filter { it.subject.equals(subj.displayName, ignoreCase = true) }
            val subjCompleted = subjChapters.count { ch ->
                progressMap["${ch.subject}:${ch.chapterName}".lowercase()]?.completed == true
            }
            val subjCompPct = if (subjChapters.isNotEmpty()) subjCompleted * 100.0 / subjChapters.size else 0.0
            val subjPractice = practiceAttempts.filter { it.subject.equals(subj.displayName, ignoreCase = true) }
            val avgAcc = if (subjPractice.isNotEmpty()) subjPractice.map { it.accuracyPercent }.average() else 0.0
            val subjMins = sessions.filter { it.subject.equals(subj.displayName, ignoreCase = true) }.sumOf { it.durationMinutes }
            SubjectProgressSummary(
                subject = subj.displayName,
                totalChapters = subjChapters.size,
                completedChapters = subjCompleted,
                completionPercent = subjCompPct,
                averageAccuracy = avgAcc,
                studyMinutes = subjMins
            )
        }

        val testAccuracy = if (testAttempts.isNotEmpty()) testAttempts.map { it.accuracyPercent }.average() else 0.0
        val questionAccuracy = if (practiceAttempts.isNotEmpty()) {
            val totalQ = practiceAttempts.sumOf { it.totalQuestions }
            val totalCorrect = practiceAttempts.sumOf { it.correctCount }
            if (totalQ > 0) (totalCorrect * 100.0 / totalQ) else 0.0
        } else 0.0

        val weakSubjects = subjectSummaries
            .filter { (it.averageAccuracy > 0.0 && it.averageAccuracy < 65.0) || (it.totalChapters > 0 && it.completionPercent < 30.0) }
            .map { it.subject }

        val weakFromProgress = progressList
            .filter { it.confidenceLevel == "WEAK" || (it.accuracyPercent > 0.0 && it.accuracyPercent < 60.0) }
            .map { "${it.subject}: ${it.chapterName}" }
        val weakFromPractice = practiceAttempts
            .filter { it.accuracyPercent < 60.0 }
            .map { "${it.subject}: ${it.chapter}" }
        val weakChapters = (weakFromProgress + weakFromPractice).distinct().take(12)

        val activeScheduleItems = schedules.flatMap { it.items }.filter { it.activityType != "BREAK" }
        val scheduleCompPct = if (activeScheduleItems.isNotEmpty()) {
            val done = activeScheduleItems.count { it.status == "COMPLETED" }
            done * 100.0 / activeScheduleItems.size
        } else 0.0

        return StudentAnalyticsSnapshot(
            totalStudyMinutes = totalMinutes,
            todayStudyMinutes = todayMinutes,
            weekStudyMinutes = weekMinutes,
            monthStudyMinutes = monthMinutes,
            overallSyllabusPercent = overallSyllabusPercent,
            completedChaptersCount = completedChapters,
            totalChaptersCount = totalChapters,
            subjectBreakdown = subjectSummaries,
            testAccuracyPercent = testAccuracy,
            questionAccuracyPercent = questionAccuracy,
            weakSubjects = weakSubjects,
            weakChapters = weakChapters,
            revisionCompletionPercent = revisionPercent,
            studyConsistencyDays = consistencyDays,
            scheduleCompletionPercent = scheduleCompPct,
            pendingRevisionChapters = pendingRevisions
        )
    }

    fun daysUntilExam(targetExamDate: String): Long? {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val target = fmt.parse(targetExamDate) ?: return null
            val diffMs = target.time - System.currentTimeMillis()
            (diffMs / (1000L * 60 * 60 * 24)).coerceAtLeast(0L)
        } catch (_: Exception) {
            null
        }
    }

    fun toPromptSummary(snapshot: StudentAnalyticsSnapshot, examDate: String): String = buildString {
        appendLine("ExamDate: $examDate | DaysLeft: ${daysUntilExam(examDate) ?: "Unknown"}")
        appendLine("StudyHours: Total=${"%.1f".format(snapshot.totalStudyMinutes / 60.0)}h, Week=${"%.1f".format(snapshot.weekStudyMinutes / 60.0)}h, Consistency=${snapshot.studyConsistencyDays} active days in last 30d")
        appendLine("Syllabus: ${snapshot.completedChaptersCount}/${snapshot.totalChaptersCount} (${"%.1f".format(snapshot.overallSyllabusPercent)}%), Revisions=${"%.1f".format(snapshot.revisionCompletionPercent)}%")
        snapshot.subjectBreakdown.forEach { s ->
            appendLine("- ${s.subject}: ${s.completedChapters}/${s.totalChapters} chapters, PracticeAcc=${"%.1f".format(s.averageAccuracy)}%, Study=${"%.1f".format(s.studyMinutes / 60.0)}h")
        }
        appendLine("Overall Practice Accuracy: ${"%.1f".format(snapshot.questionAccuracyPercent)}% | Test Accuracy: ${"%.1f".format(snapshot.testAccuracyPercent)}%")
        appendLine("Weak Chapters: ${snapshot.weakChapters.joinToString(", ").ifBlank { "None recorded yet" }}")
        appendLine("Schedule Completion Rate: ${"%.1f".format(snapshot.scheduleCompletionPercent)}%")
    }
}
