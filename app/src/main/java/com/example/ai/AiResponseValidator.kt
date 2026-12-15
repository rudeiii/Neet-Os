package com.example.ai

import com.example.model.DifficultyLevel
import com.example.model.NeetSubject
import com.example.model.PracticeQuestion
import com.example.model.ScheduleTaskItem
import org.json.JSONObject
import java.util.UUID

data class ValidatedScheduleResult(
    val title: String,
    val summary: String,
    val items: List<ScheduleTaskItem>,
    val milestones: List<String>
)

data class ValidatedQuestionBatch(
    val insufficientSourceInfo: Boolean,
    val notice: String,
    val questions: List<PracticeQuestion>
)

object AiResponseValidator {

    private val allowedActivities = setOf("LEARNING", "PRACTICE", "REVISION", "TEST", "BREAK", "BUFFER")
    private val allowedPriorities = setOf("HIGH", "MEDIUM", "LOW")

    fun parseAndValidateSchedule(
        rawJson: String,
        preservedCompletedTasks: List<ScheduleTaskItem> = emptyList()
    ): Result<ValidatedScheduleResult> {
        return try {
            val root = JSONObject(rawJson)
            val title = root.optString("title", "").trim()
            val summary = root.optString("summary", "").trim()
            if (title.length < 2) {
                return Result.failure(IllegalArgumentException("AI schedule response missing valid title."))
            }

            val itemsArr = root.optJSONArray("items")
                ?: return Result.failure(IllegalArgumentException("AI schedule response missing items array."))

            val parsedItems = mutableListOf<ScheduleTaskItem>()
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                val chapter = obj.optString("chapter", "").trim()
                val description = obj.optString("description", "").trim()
                if (chapter.isBlank() && description.isBlank()) continue

                val rawSubject = obj.optString("subject", "Biology").trim()
                val subject = when {
                    rawSubject.equals("Break", ignoreCase = true) || rawSubject.equals("Buffer", ignoreCase = true) -> rawSubject
                    rawSubject.equals("All", ignoreCase = true) || rawSubject.equals("Mixed", ignoreCase = true) -> "Mixed"
                    else -> NeetSubject.fromName(rawSubject).displayName
                }

                val activity = obj.optString("activityType", "LEARNING").uppercase().let {
                    if (it in allowedActivities) it else "LEARNING"
                }
                val priority = obj.optString("priority", "MEDIUM").uppercase().let {
                    if (it in allowedPriorities) it else "MEDIUM"
                }
                val duration = obj.optInt("durationMinutes", 45).coerceIn(5, 480)
                val targetQuestions = obj.optInt("targetQuestions", 0).coerceIn(0, 200)

                parsedItems.add(
                    ScheduleTaskItem(
                        id = "task_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                        timeSlot = obj.optString("timeSlot", "").trim().take(40),
                        periodLabel = obj.optString("periodLabel", "").trim().take(60),
                        subject = subject,
                        chapter = chapter.ifBlank { description.take(60) }.take(150),
                        topic = obj.optString("topic", "").trim().take(150),
                        activityType = activity,
                        description = description.take(300),
                        targetQuestions = targetQuestions,
                        priority = priority,
                        durationMinutes = duration,
                        status = "PENDING",
                        personalTask = false
                    )
                )
            }

            if (parsedItems.isEmpty()) {
                return Result.failure(IllegalArgumentException("AI returned zero valid schedule tasks."))
            }

            // Preserve completed student tasks without duplicating
            val merged = (preservedCompletedTasks + parsedItems).distinctBy {
                if (it.status == "COMPLETED") it.id else "${it.periodLabel}_${it.timeSlot}_${it.chapter}_${it.activityType}"
            }

            val milestonesArr = root.optJSONArray("milestones")
            val milestones = mutableListOf<String>()
            if (milestonesArr != null) {
                for (i in 0 until milestonesArr.length()) {
                    val m = milestonesArr.optString(i, "").trim()
                    if (m.isNotBlank()) milestones.add(m.take(180))
                }
            }

            Result.success(
                ValidatedScheduleResult(
                    title = title.take(180),
                    summary = summary.take(1500),
                    items = merged,
                    milestones = milestones
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Malformed AI schedule JSON: ${e.message}"))
        }
    }

    fun parseAndValidateQuestions(
        rawJson: String,
        requestedSubject: String,
        requestedChapter: String,
        requestedTopic: String,
        requestedDifficulty: String,
        sourceGrounded: Boolean
    ): Result<ValidatedQuestionBatch> {
        return try {
            val root = JSONObject(rawJson)
            val insufficient = root.optBoolean("insufficientSourceInfo", false)
            val notice = root.optString("notice", "").trim()
            val qArr = root.optJSONArray("questions")

            if (insufficient && (qArr == null || qArr.length() == 0)) {
                return Result.success(
                    ValidatedQuestionBatch(
                        insufficientSourceInfo = true,
                        notice = notice.ifBlank {
                            "The selected study resource does not contain enough information for this topic. Please select another resource or switch to syllabus mode."
                        },
                        questions = emptyList()
                    )
                )
            }

            if (qArr == null || qArr.length() == 0) {
                return Result.failure(IllegalArgumentException("AI returned no questions."))
            }

            val validated = mutableListOf<PracticeQuestion>()
            val seenQuestions = mutableSetOf<String>()

            for (i in 0 until qArr.length()) {
                val obj = qArr.optJSONObject(i) ?: continue
                val qText = obj.optString("questionText", "").trim()
                if (qText.length < 10) continue

                // Deduplicate identical questions
                val normKey = qText.lowercase().take(90)
                if (!seenQuestions.add(normKey)) continue

                val optsArr = obj.optJSONArray("options") ?: continue
                val options = (0 until optsArr.length())
                    .map { optsArr.optString(it, "").trim() }
                    .filter { it.isNotBlank() }

                // Must have 4 distinct options
                if (options.size != 4 || options.map { it.lowercase() }.distinct().size != 4) continue

                val correctIdx = obj.optInt("correctOptionIndex", -1)
                if (correctIdx !in 0..3) continue

                val explanation = obj.optString("explanation", "").trim()
                if (explanation.length < 8) continue

                // Never fabricate official NEET PYQ labels
                val cleanText = qText.replace(Regex("\\[?NEET\\s*(20\\d\\d|PYQ)]?", RegexOption.IGNORE_CASE), "").trim()

                val subject = NeetSubject.fromName(obj.optString("subject", requestedSubject)).displayName
                val difficulty = DifficultyLevel.safeValueOf(obj.optString("difficulty", requestedDifficulty)).name
                val pageNum = if (obj.has("sourcePageNumber") && !obj.isNull("sourcePageNumber")) {
                    obj.optInt("sourcePageNumber", 0).takeIf { it > 0 }
                } else null

                validated.add(
                    PracticeQuestion(
                        id = "q_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        questionText = cleanText,
                        options = options,
                        correctOptionIndex = correctIdx,
                        explanation = explanation,
                        subject = subject,
                        chapter = obj.optString("chapter", requestedChapter).ifBlank { requestedChapter },
                        topic = obj.optString("topic", requestedTopic).ifBlank { requestedTopic },
                        difficulty = difficulty,
                        sourceResourceTitle = if (sourceGrounded) obj.optString("sourceResourceTitle", "").trim() else "",
                        sourcePageNumber = if (sourceGrounded) pageNum else null,
                        sourceExcerpt = if (sourceGrounded) obj.optString("sourceExcerpt", "").trim().take(240) else ""
                    )
                )
            }

            if (validated.isEmpty()) {
                return Result.failure(IllegalArgumentException("None of the generated questions passed scientific structure validation."))
            }

            Result.success(
                ValidatedQuestionBatch(
                    insufficientSourceInfo = insufficient,
                    notice = notice,
                    questions = validated
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Malformed AI question JSON: ${e.message}"))
        }
    }
}
