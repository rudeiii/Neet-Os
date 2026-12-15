package com.example.ai

import com.example.model.ChapterProgress
import com.example.model.ScheduleMode
import com.example.model.ScheduleTaskItem
import com.example.model.StudentProfile
import com.example.model.SyllabusChapter
import com.example.repository.StudentDataRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException

/**
 * Dedicated AI Planning Engine supporting ALL FOUR NEET UG schedule modes:
 * 1. Daily Schedule
 * 2. Weekly Schedule
 * 3. Monthly Schedule
 * 4. Full Syllabus Roadmap
 *
 * Strictly grounded in the selected Official or Personal Syllabus (never Shared Study Resources).
 */
class ScheduleAiService(
    private val studentDataRepository: StudentDataRepository
) {
    private val scheduleSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Short clear title of the NEET UG study plan"),
            "summary" to Schema.string("Concise strategy overview respecting exam date and available hours"),
            "milestones" to Schema.array(
                items = Schema.string(),
                description = "Key milestones, test checkpoints, or revision phases"
            ),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timeSlot" to Schema.string("Time window e.g. 06:30-08:00 or Day/Week/Phase label"),
                        "periodLabel" to Schema.string("Grouping label e.g. Morning, Monday, Week 1, Phase 1: Learning"),
                        "subject" to Schema.enumeration(listOf("Physics", "Chemistry", "Biology", "Mixed", "Break", "Buffer")),
                        "chapter" to Schema.string("Exact chapter name from provided syllabus or Break/Buffer/Mock Test"),
                        "topic" to Schema.string("Specific topic from provided syllabus"),
                        "activityType" to Schema.enumeration(listOf("LEARNING", "PRACTICE", "REVISION", "TEST", "BREAK", "BUFFER")),
                        "description" to Schema.string("Actionable study instruction"),
                        "targetQuestions" to Schema.integer("Target MCQ count (0 if learning/break)"),
                        "priority" to Schema.enumeration(listOf("HIGH", "MEDIUM", "LOW")),
                        "durationMinutes" to Schema.integer("Estimated duration in minutes")
                    ),
                    optionalProperties = listOf("topic", "targetQuestions")
                ),
                description = "Ordered study tasks, breaks, practice, revisions, and tests"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scheduleSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            "You are NEET OS, an expert NEET UG study planner exclusively for Physics, Chemistry, and Biology. " +
                "Strict rules: 1) Only reference chapters and topics from the provided authoritative syllabus. " +
                "Never invent missing chapters or include JEE/Board-only content. " +
                "2) Respect sleep time, wake-up time, coaching hours, breaks, and daily available study hours. " +
                "3) Prioritize weak chapters and pending revisions while preserving completed chapters. " +
                "4) Return strictly valid JSON matching the schema."
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelConfig.PRIMARY_MODEL_ID,
            generationConfig = buildConfig(AiModelConfig.PRIMARY_THINKING_LEVEL),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelConfig.FALLBACK_MODEL_ID,
            generationConfig = buildConfig(AiModelConfig.FALLBACK_THINKING_LEVEL),
            systemInstruction = systemPrompt
        )
    }

    suspend fun generateSchedule(
        mode: ScheduleMode,
        profile: StudentProfile,
        syllabusTitle: String,
        syllabusVersion: String,
        syllabusChapters: List<SyllabusChapter>,
        progressList: List<ChapterProgress>,
        recentAccuracyPercent: Double,
        missedTasksCount: Int,
        preservedCompletedTasks: List<ScheduleTaskItem> = emptyList(),
        onStreamProgress: (String) -> Unit = {}
    ): Result<ValidatedScheduleResult> {
        if (syllabusChapters.isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "No published official syllabus or personal syllabus is selected. Please select or create a NEET UG syllabus first."
                )
            )
        }

        val prompt = buildCompactPrompt(
            mode = mode,
            profile = profile,
            syllabusTitle = syllabusTitle,
            syllabusVersion = syllabusVersion,
            syllabusChapters = syllabusChapters,
            progressList = progressList,
            recentAccuracyPercent = recentAccuracyPercent,
            missedTasksCount = missedTasksCount
        )

        val estInputTokens = AiModelConfig.estimateTokens(prompt)
        val startedAt = System.currentTimeMillis()

        return try {
            onStreamProgress("Connecting to NEET OS AI Planning Engine...")
            val outcome = AiModelConfig.runWithFallback(primaryModel, fallbackModel) { model ->
                val buffer = StringBuilder()
                var chunksReceived = 0
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        chunksReceived++
                        if (chunksReceived == 1) {
                            onStreamProgress("Generating structured ${mode.label} NEET UG plan...")
                        } else if (chunksReceived % 6 == 0) {
                            onStreamProgress("Building ${mode.label} blocks (${buffer.length} chars received)...")
                        }
                    }
                }
                buffer.toString()
            }

            if (outcome.data.isBlank()) {
                studentDataRepository.logAiUsage(
                    feature = mode.aiFeatureName,
                    modelId = outcome.modelUsed,
                    estimatedInputTokens = estInputTokens,
                    estimatedOutputTokens = 0,
                    latencyMs = outcome.latencyMs,
                    status = "FAILED",
                    errorCategory = "EMPTY_RESPONSE"
                )
                return Result.failure(IllegalStateException("AI returned an empty schedule response."))
            }

            onStreamProgress("Validating schedule structure...")
            val validated = AiResponseValidator.parseAndValidateSchedule(
                rawJson = outcome.data,
                preservedCompletedTasks = preservedCompletedTasks
            )

            val estOutputTokens = AiModelConfig.estimateTokens(outcome.data)
            studentDataRepository.logAiUsage(
                feature = mode.aiFeatureName,
                modelId = outcome.modelUsed,
                estimatedInputTokens = estInputTokens,
                estimatedOutputTokens = estOutputTokens,
                latencyMs = outcome.latencyMs,
                status = if (validated.isSuccess) "SUCCESS" else "FAILED",
                errorCategory = if (validated.isSuccess) "" else "VALIDATION_ERROR"
            )
            validated
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val status = if (AiModelConfig.isQuotaError(e)) "QUOTA_EXCEEDED" else "FAILED"
            studentDataRepository.logAiUsage(
                feature = mode.aiFeatureName,
                modelId = AiModelConfig.PRIMARY_MODEL_ID,
                estimatedInputTokens = estInputTokens,
                estimatedOutputTokens = 0,
                latencyMs = System.currentTimeMillis() - startedAt,
                status = status,
                errorCategory = e.javaClass.simpleName
            )
            Result.failure(IllegalStateException(AiModelConfig.userFriendlyAiError(e), e))
        }
    }

    private fun buildCompactPrompt(
        mode: ScheduleMode,
        profile: StudentProfile,
        syllabusTitle: String,
        syllabusVersion: String,
        syllabusChapters: List<SyllabusChapter>,
        progressList: List<ChapterProgress>,
        recentAccuracyPercent: Double,
        missedTasksCount: Int
    ): String {
        val progressByChapter = progressList.associateBy { "${it.subject}:${it.chapterName}".lowercase() }

        val completed = mutableListOf<String>()
        val weak = mutableListOf<String>()
        val pending = mutableListOf<String>()

        syllabusChapters.forEach { ch ->
            val p = progressByChapter["${ch.subject}:${ch.chapterName}".lowercase()]
            val label = "${ch.subject} - ${ch.chapterName} [P:${ch.priority}, D:${ch.difficulty}, ${ch.estimatedHours}h]"
            when {
                p?.completed == true -> {
                    completed.add("${ch.subject}: ${ch.chapterName} (rev:${p.revisionCount})")
                    if (p.confidenceLevel == "WEAK") weak.add(label)
                }
                p?.confidenceLevel == "WEAK" -> {
                    weak.add(label)
                    pending.add(label)
                }
                else -> pending.add(label)
            }
        }

        val modeDirective = when (mode) {
            ScheduleMode.DAILY ->
                "Generate a realistic DAILY NEET UG schedule with exact time slots between wake-up (${profile.wakeUpTime}) and sleep (${profile.sleepTime}), respecting ${profile.coachingHours}h coaching, ${profile.dailyStudyHours}h self-study, and ${profile.breakMinutes}m breaks. Include learning, MCQ practice with targetQuestions, revision, and short breaks."
            ScheduleMode.WEEKLY ->
                "Generate a 7-day WEEKLY NEET UG schedule (Monday to Sunday) with subject-wise distribution across Physics, Chemistry, and Biology, chapter targets, practice sessions, revision blocks, one Weekly Test, and buffer time."
            ScheduleMode.MONTHLY ->
                "Generate a 4-week MONTHLY NEET UG schedule (Week 1 to Week 4) with monthly chapter targets, subject strategy, completion timeline, MCQ practice targets, revision cycles, test milestones, weak-topic improvement blocks, and buffer days."
            ScheduleMode.ROADMAP ->
                "Generate a COMPLETE FULL SYLLABUS ROADMAP from today to NEET exam date (${profile.targetExamDate}). Include ALL pending and revision chapters across distinct phases: Learning Phase, Practice Phase, Revision Phase, Mock-Test Phase, Final Revision, Weak-Topic Improvement, Buffer Time, and Milestones. Do NOT omit chapters."
        }

        val chapterBudget = if (mode == ScheduleMode.ROADMAP) 120 else 35
        val pendingSummary = pending.take(chapterBudget).joinToString("; ")
        val weakSummary = weak.take(15).joinToString("; ").ifBlank { "None flagged yet" }
        val completedSummary = completed.take(20).joinToString("; ").ifBlank { "None yet" }

        return buildString {
            appendLine("MODE: ${mode.name}")
            appendLine(modeDirective)
            appendLine("STUDENT PROFILE: ExamDate=${profile.targetExamDate}, SelfStudy=${profile.dailyStudyHours}h/day, Wake=${profile.wakeUpTime}, Sleep=${profile.sleepTime}, Coaching=${profile.coachingHours}h, Break=${profile.breakMinutes}m, Preference=${profile.preferredSubject}, RecentAccuracy=${"%.1f".format(recentAccuracyPercent)}%, MissedTasks=$missedTasksCount")
            appendLine("AUTHORITATIVE SYLLABUS: $syllabusTitle ($syllabusVersion) | TotalChapters=${syllabusChapters.size}")
            appendLine("PENDING CHAPTERS: $pendingSummary")
            appendLine("WEAK CHAPTERS: $weakSummary")
            appendLine("COMPLETED CHAPTERS (do not restart from scratch; schedule revision only): $completedSummary")
        }
    }
}
