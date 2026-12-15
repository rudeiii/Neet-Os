package com.example.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.DifficultyLevel
import com.example.model.NeetSubject
import com.example.ui.components.InlineNoticeBanner
import com.example.ui.components.NeetSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectChipBadge
import com.example.viewmodel.StudentViewModel

@Composable
fun PracticeScreen(
    viewModel: StudentViewModel,
    onOpenTests: () -> Unit,
    onOpenLibrary: () -> Unit
) {
    val state by viewModel.practiceState.collectAsStateWithLifecycle()
    val prefill by viewModel.practicePrefill.collectAsStateWithLifecycle()
    val resources by viewModel.sharedResources.collectAsStateWithLifecycle()
    val syllabusInfo by viewModel.activeSyllabusInfo.collectAsStateWithLifecycle()
    val attempts by viewModel.practiceAttempts.collectAsStateWithLifecycle()

    var selectedSubject by remember { mutableStateOf(NeetSubject.BIOLOGY) }
    var chapterText by remember { mutableStateOf("") }
    var topicText by remember { mutableStateOf("") }
    var selectedDifficulty by remember { mutableStateOf(DifficultyLevel.MEDIUM) }
    var questionCount by remember { mutableIntStateOf(5) }
    var selectedResourceId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefill) {
        val p = prefill ?: return@LaunchedEffect
        selectedSubject = p.subject
        chapterText = p.chapter
        topicText = p.topic
        selectedResourceId = p.resourceId
        viewModel.consumePracticePrefill()
    }

    val publishedResources = resources.filter {
        it.publicationStatus == "PUBLISHED" &&
            (it.subject == "All" || it.subject.equals(selectedSubject.displayName, ignoreCase = true))
    }
    val subjectChapters = syllabusInfo.third.filter { it.subject.equals(selectedSubject.displayName, ignoreCase = true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Practice Engine",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "NEET UG MCQs • Syllabus & Resource-Grounded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenTests,
                    modifier = Modifier.weight(1f).testTag("open_mock_tests_button")
                ) {
                    Text("Mock & Chapter Tests")
                }
                OutlinedButton(
                    onClick = onOpenLibrary,
                    modifier = Modifier.weight(1f).testTag("open_study_library_button")
                ) {
                    Icon(Icons.Outlined.LibraryBooks, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Study Library")
                }
            }
        }

        // If active quiz is running or completed
        if (state.questions.isNotEmpty() && state.sessionCompleted) {
            val total = state.questions.size
            val correctCount = state.questions.indices.count { i ->
                state.selectedAnswers[i] == state.questions[i].correctOptionIndex
            }
            val accuracy = if (total > 0) (correctCount * 100.0 / total) else 0.0
            val weakTopics = state.questions.mapIndexedNotNull { i, q ->
                if (state.selectedAnswers[i] != q.correctOptionIndex) q.topic.ifBlank { q.chapter } else null
            }.distinct().take(6)

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Practice Session Saved",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "$correctCount / $total Correct • ${"%.0f".format(accuracy)}% Accuracy",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (weakTopics.isNotEmpty()) {
                            Text(
                                text = "Revise: ${weakTopics.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { viewModel.resetPracticeSession() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_new_practice_set_button")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start New Practice Set")
                        }
                    }
                }
            }
        } else if (state.questions.isNotEmpty()) {
            val currentQ = state.questions.getOrNull(state.currentIndex)
            if (currentQ != null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(text = "Question ${state.currentIndex + 1} / ${state.questions.size}")
                        OutlinedButton(onClick = { viewModel.resetPracticeSession() }) {
                            Text("New Set")
                        }
                    }
                }

                if (!state.notice.isNullOrBlank()) {
                    item {
                        InlineNoticeBanner(icon = Icons.Outlined.Info, message = state.notice!!)
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SubjectChipBadge(subject = currentQ.subject)
                                StatusPill(text = currentQ.difficulty)
                                if (currentQ.sourceResourceTitle.isNotBlank()) {
                                    StatusPill(
                                        text = if (currentQ.sourcePageNumber != null)
                                            "${currentQ.sourceResourceTitle} • p.${currentQ.sourcePageNumber}"
                                        else currentQ.sourceResourceTitle
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = currentQ.questionText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            val chosen = state.selectedAnswers[state.currentIndex]
                            val submitted = state.currentIndex in state.submittedIndices

                            currentQ.options.forEachIndexed { optIdx, optText ->
                                val isSelected = chosen == optIdx
                                val isCorrect = optIdx == currentQ.correctOptionIndex
                                val borderColor = when {
                                    submitted && isCorrect -> MaterialTheme.colorScheme.primary
                                    submitted && isSelected && !isCorrect -> MaterialTheme.colorScheme.error
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                                val bgColor = when {
                                    submitted && isCorrect -> MaterialTheme.colorScheme.primaryContainer
                                    submitted && isSelected && !isCorrect -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.surface
                                }

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clickable(enabled = !submitted) {
                                            viewModel.selectPracticeAnswer(state.currentIndex, optIdx)
                                        },
                                    shape = MaterialTheme.shapes.small,
                                    color = bgColor,
                                    border = BorderStroke(1.dp, borderColor)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${'A' + optIdx}.",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = optText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            if (submitted) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Explanation (Answer: ${'A' + currentQ.correctOptionIndex})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = currentQ.explanation,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (currentQ.sourceExcerpt.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Source Reference: ${currentQ.sourceResourceTitle} ${currentQ.sourcePageNumber?.let { "(Page $it)" }.orEmpty()} — \"${currentQ.sourceExcerpt}\"",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        val deep = state.deepExplanations[currentQ.id]
                                        if (deep != null) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "Deep Conceptual Breakdown:\n$deep",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            OutlinedButton(
                                                onClick = { viewModel.requestDeepExplanation(currentQ) },
                                                enabled = state.loadingExplanationForId != currentQ.id
                                            ) {
                                                Text(
                                                    if (state.loadingExplanationForId == currentQ.id) "Loading..."
                                                    else "Explain Deeper with AI"
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.movePracticeQuestion(state.currentIndex - 1) },
                            enabled = state.currentIndex > 0
                        ) { Text("Previous") }

                        if (state.currentIndex < state.questions.lastIndex) {
                            Button(onClick = { viewModel.movePracticeQuestion(state.currentIndex + 1) }) {
                                Text("Next Question")
                            }
                        } else if (!state.sessionCompleted) {
                            Button(onClick = { viewModel.completePracticeSession() }) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Finish & Save Attempt")
                            }
                        }
                    }
                }
            }
        } else {
            // Generator Configuration Form
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("1. Subject", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeetSubject.entries.forEach { subj ->
                                FilterChip(
                                    selected = selectedSubject == subj,
                                    onClick = {
                                        selectedSubject = subj
                                        selectedResourceId = null
                                    },
                                    label = { Text(subj.displayName) }
                                )
                            }
                        }

                        if (subjectChapters.isNotEmpty()) {
                            Text("Quick Pick from Syllabus", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(subjectChapters.take(12)) { ch ->
                                    FilterChip(
                                        selected = chapterText == ch.chapterName,
                                        onClick = { chapterText = ch.chapterName },
                                        label = { Text(ch.chapterName) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = chapterText,
                            onValueChange = { chapterText = it },
                            label = { Text("Chapter Name") },
                            placeholder = { Text("e.g. Human Reproduction / Laws of Motion") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("practice_chapter_input")
                        )

                        OutlinedTextField(
                            value = topicText,
                            onValueChange = { topicText = it },
                            label = { Text("Specific Topic (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Difficulty & Batch Size", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DifficultyLevel.entries.forEach { diff ->
                                FilterChip(
                                    selected = selectedDifficulty == diff,
                                    onClick = { selectedDifficulty = diff },
                                    label = { Text(diff.label) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15).forEach { cnt ->
                                FilterChip(
                                    selected = questionCount == cnt,
                                    onClick = { questionCount = cnt },
                                    label = { Text("$cnt MCQs") }
                                )
                            }
                        }

                        // Resource-Grounded Selector (Shared Study Resources ONLY)
                        Text("Source Grounding (Shared Study Resources)", style = MaterialTheme.typography.labelLarge)
                        if (publishedResources.isEmpty()) {
                            Text(
                                text = "No published ${selectedSubject.displayName} study resources yet. Generating syllabus-aligned NEET MCQs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedResourceId == null,
                                        onClick = { selectedResourceId = null },
                                        label = { Text("Syllabus Mode") }
                                    )
                                }
                                items(publishedResources) { res ->
                                    FilterChip(
                                        selected = selectedResourceId == res.id,
                                        onClick = { selectedResourceId = res.id },
                                        label = { Text("${res.title} (${res.chunkCount} chunks)") }
                                    )
                                }
                            }
                        }

                        if (state.isLoading) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text(state.statusText.ifBlank { "Generating MCQs..." }, style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(
                                    onClick = { viewModel.cancelPracticeGeneration() },
                                    modifier = Modifier.testTag("cancel_practice_generation_button")
                                ) {
                                    Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Cancel")
                                }
                            }
                        }

                        if (!state.error.isNullOrBlank()) {
                            InlineNoticeBanner(
                                icon = Icons.Outlined.ErrorOutline,
                                message = state.error!!,
                                isError = true
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    viewModel.startPracticeGeneration(
                                        subject = selectedSubject,
                                        chapter = chapterText.trim(),
                                        topic = topicText.trim(),
                                        difficulty = selectedDifficulty,
                                        count = questionCount,
                                        selectedResourceIds = listOfNotNull(selectedResourceId),
                                        forceRefresh = false
                                    )
                                },
                                enabled = !state.isLoading,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("generate_mcqs_button")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start Practice")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.startPracticeGeneration(
                                        subject = selectedSubject,
                                        chapter = chapterText.trim(),
                                        topic = topicText.trim(),
                                        difficulty = selectedDifficulty,
                                        count = questionCount,
                                        selectedResourceIds = listOfNotNull(selectedResourceId),
                                        forceRefresh = true
                                    )
                                },
                                enabled = !state.isLoading,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Fresh batch")
                            }
                        }
                    }
                }
            }

            // Recent Practice History
            if (attempts.isNotEmpty()) {
                item {
                    NeetSectionHeader(title = "Recent Practice History")
                }
                items(attempts.take(6), key = { it.id }) { att ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SubjectChipBadge(subject = att.subject)
                                    StatusPill(text = att.difficulty)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(att.chapter, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${att.correctCount}/${att.totalQuestions} correct",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(text = "${"%.0f".format(att.accuracyPercent)}%")
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}
