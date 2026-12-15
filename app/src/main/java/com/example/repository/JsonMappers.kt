package com.example.repository

import com.example.model.PracticeQuestion
import com.example.model.ScheduleTaskItem
import com.example.model.SyllabusChapter
import org.json.JSONArray
import org.json.JSONObject

object JsonMappers {

    fun chaptersToJson(chapters: List<SyllabusChapter>): String {
        val arr = JSONArray()
        chapters.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("subject", c.subject)
                put("chapterName", c.chapterName)
                put("topics", JSONArray(c.topics))
                put("subtopics", JSONArray(c.subtopics))
                put("priority", c.priority)
                put("difficulty", c.difficulty)
                put("estimatedHours", c.estimatedHours)
                put("recommendedRevisions", c.recommendedRevisions)
            })
        }
        return arr.toString()
    }

    fun chaptersFromJson(json: String): List<SyllabusChapter> {
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                SyllabusChapter(
                    id = obj.optString("id", "ch_$idx"),
                    subject = obj.optString("subject", "Biology"),
                    chapterName = obj.optString("chapterName", ""),
                    topics = jsonArrayToStrings(obj.optJSONArray("topics")),
                    subtopics = jsonArrayToStrings(obj.optJSONArray("subtopics")),
                    priority = obj.optString("priority", "MEDIUM"),
                    difficulty = obj.optString("difficulty", "MEDIUM"),
                    estimatedHours = obj.optInt("estimatedHours", 6),
                    recommendedRevisions = obj.optInt("recommendedRevisions", 3)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun chaptersToFirestoreList(chapters: List<SyllabusChapter>): List<Map<String, Any>> {
        return chapters.map { c ->
            mapOf(
                "id" to c.id,
                "subject" to c.subject,
                "chapterName" to c.chapterName,
                "topics" to c.topics,
                "subtopics" to c.subtopics,
                "priority" to c.priority,
                "difficulty" to c.difficulty,
                "estimatedHours" to c.estimatedHours,
                "recommendedRevisions" to c.recommendedRevisions
            )
        }
    }

    fun scheduleItemsToJson(items: List<ScheduleTaskItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("timeSlot", item.timeSlot)
                put("periodLabel", item.periodLabel)
                put("subject", item.subject)
                put("chapter", item.chapter)
                put("topic", item.topic)
                put("activityType", item.activityType)
                put("description", item.description)
                put("targetQuestions", item.targetQuestions)
                put("priority", item.priority)
                put("durationMinutes", item.durationMinutes)
                put("status", item.status)
                put("personalTask", item.personalTask)
            })
        }
        return arr.toString()
    }

    fun scheduleItemsFromJson(json: String): List<ScheduleTaskItem> {
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                ScheduleTaskItem(
                    id = obj.optString("id", "task_$idx"),
                    timeSlot = obj.optString("timeSlot", ""),
                    periodLabel = obj.optString("periodLabel", ""),
                    subject = obj.optString("subject", "Biology"),
                    chapter = obj.optString("chapter", ""),
                    topic = obj.optString("topic", ""),
                    activityType = obj.optString("activityType", "LEARNING"),
                    description = obj.optString("description", ""),
                    targetQuestions = obj.optInt("targetQuestions", 0),
                    priority = obj.optString("priority", "MEDIUM"),
                    durationMinutes = obj.optInt("durationMinutes", 45),
                    status = obj.optString("status", "PENDING"),
                    personalTask = obj.optBoolean("personalTask", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun scheduleItemsToFirestoreList(items: List<ScheduleTaskItem>): List<Map<String, Any>> {
        return items.map { item ->
            mapOf(
                "id" to item.id,
                "timeSlot" to item.timeSlot,
                "periodLabel" to item.periodLabel,
                "subject" to item.subject,
                "chapter" to item.chapter,
                "topic" to item.topic,
                "activityType" to item.activityType,
                "description" to item.description,
                "targetQuestions" to item.targetQuestions,
                "priority" to item.priority,
                "durationMinutes" to item.durationMinutes,
                "status" to item.status,
                "personalTask" to item.personalTask
            )
        }
    }

    fun questionsToJson(questions: List<PracticeQuestion>): String {
        val arr = JSONArray()
        questions.forEach { q ->
            arr.put(JSONObject().apply {
                put("id", q.id)
                put("questionText", q.questionText)
                put("options", JSONArray(q.options))
                put("correctOptionIndex", q.correctOptionIndex)
                put("explanation", q.explanation)
                put("subject", q.subject)
                put("chapter", q.chapter)
                put("topic", q.topic)
                put("difficulty", q.difficulty)
                put("sourceResourceTitle", q.sourceResourceTitle)
                if (q.sourcePageNumber != null) put("sourcePageNumber", q.sourcePageNumber)
                put("sourceExcerpt", q.sourceExcerpt)
            })
        }
        return arr.toString()
    }

    fun questionsFromJson(json: String): List<PracticeQuestion> {
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                PracticeQuestion(
                    id = obj.optString("id", "q_$idx"),
                    questionText = obj.optString("questionText", ""),
                    options = jsonArrayToStrings(obj.optJSONArray("options")),
                    correctOptionIndex = obj.optInt("correctOptionIndex", 0),
                    explanation = obj.optString("explanation", ""),
                    subject = obj.optString("subject", "Biology"),
                    chapter = obj.optString("chapter", ""),
                    topic = obj.optString("topic", ""),
                    difficulty = obj.optString("difficulty", "MEDIUM"),
                    sourceResourceTitle = obj.optString("sourceResourceTitle", ""),
                    sourcePageNumber = if (obj.has("sourcePageNumber")) obj.optInt("sourcePageNumber") else null,
                    sourceExcerpt = obj.optString("sourceExcerpt", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun stringListToJson(list: List<String>): String = JSONArray(list).toString()

    fun stringListFromJson(json: String): List<String> {
        return try {
            jsonArrayToStrings(JSONArray(json))
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun doubleMapToJson(map: Map<String, Double>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    fun doubleMapFromJson(json: String): Map<String, Double> {
        return try {
            val obj = JSONObject(json)
            val result = mutableMapOf<String, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                result[key] = obj.optDouble(key, 0.0)
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun jsonArrayToStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.optString(it, "") }.filter { it.isNotBlank() }
    }
}
