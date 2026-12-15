package com.example

import com.example.analytics.StudentAnalyticsEngine
import com.example.model.ChapterProgress
import com.example.model.NeetSubject
import com.example.model.PracticeAttempt
import com.example.model.ScheduleMode
import com.example.model.ScheduleTaskItem
import com.example.model.StudySchedule
import com.example.model.StudySession
import com.example.model.SyllabusChapter
import com.example.model.TestAttempt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NeetOsUnitTests {

    @Test
    fun localAnalyticsEngineComputesRealMetricsWithoutFabrication() {
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val chapters = listOf(
            SyllabusChapter(id = "bio_1", subject = "Biology", chapterName = "Genetics", recommendedRevisions = 2),
            SyllabusChapter(id = "phy_1", subject = "Physics", chapterName = "Kinematics", recommendedRevisions = 2)
        )
        val progress = listOf(
            ChapterProgress(id = "p1", subject = "Biology", chapterName = "Genetics", completed = true, revisionCount = 1, confidenceLevel = "STRONG"),
            ChapterProgress(id = "p2", subject = "Physics", chapterName = "Kinematics", completed = false, revisionCount = 0, confidenceLevel = "WEAK")
        )
        val sessions = listOf(
            StudySession(id = "s1", mode = "POMODORO", subject = "Biology", durationMinutes = 50, dayKey = todayKey),
            StudySession(id = "s2", mode = "CUSTOM", subject = "Physics", durationMinutes = 40, dayKey = todayKey)
        )
        val practice = listOf(
            PracticeAttempt(id = "pr1", subject = "Biology", chapter = "Genetics", totalQuestions = 10, correctCount = 8, incorrectCount = 2, accuracyPercent = 80.0),
            PracticeAttempt(id = "pr2", subject = "Physics", chapter = "Kinematics", totalQuestions = 10, correctCount = 4, incorrectCount = 6, accuracyPercent = 40.0)
        )
        val tests = listOf(
            TestAttempt(id = "t1", title = "Mock 1", accuracyPercent = 70.0)
        )
        val schedules = listOf(
            StudySchedule(
                id = "sch1",
                items = listOf(
                    ScheduleTaskItem(id = "1", activityType = "LEARNING", status = "COMPLETED"),
                    ScheduleTaskItem(id = "2", activityType = "REVISION", status = "PENDING"),
                    ScheduleTaskItem(id = "3", activityType = "BREAK", status = "PENDING")
                )
            )
        )

        val snap = StudentAnalyticsEngine.compute(chapters, progress, sessions, practice, tests, schedules)
        assertEquals(90, snap.totalStudyMinutes)
        assertEquals(90, snap.todayStudyMinutes)
        assertEquals(50.0, snap.overallSyllabusPercent, 0.1)
        assertEquals(60.0, snap.questionAccuracyPercent, 0.1)
        assertEquals(70.0, snap.testAccuracyPercent, 0.1)
        assertEquals(50.0, snap.scheduleCompletionPercent, 0.1)
        assertEquals(1, snap.studyConsistencyDays)
        assertTrue(snap.weakChapters.any { it.contains("Kinematics") })
    }

    @Test
    fun neetDomainEnumsStrictlySupportPcbAndAllFourScheduleModes() {
        assertEquals(listOf("Physics", "Chemistry", "Biology"), NeetSubject.allDisplayNames)
        assertEquals(4, ScheduleMode.entries.size)
        assertEquals(NeetSubject.PHYSICS, NeetSubject.fromName("physics"))
        assertEquals(ScheduleMode.ROADMAP, ScheduleMode.safeValueOf("ROADMAP"))
    }
}
