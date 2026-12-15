package com.example.ui.schedule

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.NeetSubject
import com.example.model.ScheduleMode
import com.example.model.ScheduleTaskItem
import com.example.model.StudySchedule
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineNoticeBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectChipBadge
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.StudentViewModel

@Composable
fun ScheduleScreen(
    viewModel: StudentViewModel,
    onStartFocusForTask: (NeetSubject, String) -> Unit,
    onPracticeForTask: (NeetSubject, String) -> Unit
) {
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val isGenerating by viewModel.scheduleGenerating.collectAsStateWithLifecycle()
    val progressMsg by viewModel.scheduleProgressMsg.collectAsStateWithLifecycle()
    val errorMsg by viewModel.scheduleError.collectAsStateWithLifecycle()
    val syllabusInfo by viewModel.activeSyllabusInfo.collectAsStateWithLifecycle()

    var selectedMode by remember { mutableStateOf(ScheduleMode.DAILY) }
    var selectedHistoryIndex by remember { mutableStateOf(0) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var rescheduleTarget by remember { mutableStateOf<Pair<StudySchedule, ScheduleTaskItem>?>(null) }

    val schedulesForMode = schedules.filter { it.mode == selectedMode.name }
    val activeSchedule = schedulesForMode.getOrNull(selectedHistoryIndex.coerceIn(0, (schedulesForMode.size - 1).coerceAtLeast(0)))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "AI Study Planner",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Grounded in: ${syllabusInfo.second} (${syllabusInfo.third.size} chapters)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // All 4 AI Planning Modes Selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ScheduleMode.entries) { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = {
                            selectedMode = mode
                            selectedHistoryIndex = 0
                        },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("schedule_mode_${mode.name.lowercase()}")
                    )
                }
            }
        }

        // Action Bar: Generate / Regenerate (Preserves Completed Progress) & Add Local Personal Task
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { viewModel.generateAiSchedule(selectedMode) },
                    enabled = !isGenerating,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("generate_ai_schedule_button")
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (activeSchedule == null) "Generate ${selectedMode.label}" else "Regenerate (Keep Progress)")
                }
                OutlinedButton(
                    onClick = { showAddTaskDialog = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_personal_task_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add personal task", modifier = Modifier.size(18.dp))
                }
            }
        }

        // Streaming Generation Progress
        if (isGenerating) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = progressMsg.ifBlank { "Generating ${selectedMode.label} AI plan..." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        IconButton(onClick = { viewModel.cancelScheduleGeneration() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cancel generation")
                        }
                    }
                }
            }
        }

        if (!errorMsg.isNullOrBlank()) {
            item {
                InlineNoticeBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    message = errorMsg!!,
                    isError = true
                )
            }
        }

        // Previous Schedules Selector if > 1 saved
        if (schedulesForMode.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(schedulesForMode.indices.toList()) { idx ->
                        FilterChip(
                            selected = selectedHistoryIndex == idx,
                            onClick = { selectedHistoryIndex = idx },
                            label = { Text(if (idx == 0) "Latest Plan" else "Previous #${idx + 1}") }
                        )
                    }
                }
            }
        }

        if (activeSchedule == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "No Saved ${selectedMode.label} Plan Yet",
                    message = "Tap \"Generate ${selectedMode.label}\" to create a personalized NEET UG plan using Firebase AI Logic. Saved plans open instantly offline."
                )
            }
        } else {
            // Summary & Milestones Card
            item {
                val doneCount = activeSchedule.items.count { it.status == "COMPLETED" }
                val totalCount = activeSchedule.items.count { it.activityType != "BREAK" }.coerceAtLeast(1)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeSchedule.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(text = "$doneCount/$totalCount done")
                        }
                        if (activeSchedule.summary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = activeSchedule.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activeSchedule.milestones.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            activeSchedule.milestones.take(5).forEach { m ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Flag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = m,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Task Cards
            items(activeSchedule.items, key = { it.id }) { task ->
                ScheduleTaskCard(
                    task = task,
                    onToggleComplete = {
                        val next = if (task.status == "COMPLETED") "PENDING" else "COMPLETED"
                        viewModel.updateScheduleTaskStatus(activeSchedule, task.id, next)
                    },
                    onSkip = {
                        viewModel.updateScheduleTaskStatus(activeSchedule, task.id, "SKIPPED")
                    },
                    onReschedule = {
                        rescheduleTarget = activeSchedule to task
                    },
                    onDelete = if (task.personalTask) {
                        { viewModel.deleteTaskFromSchedule(activeSchedule, task.id) }
                    } else null,
                    onStartFocus = if (task.activityType != "BREAK") {
                        { onStartFocusForTask(NeetSubject.fromName(task.subject), task.chapter) }
                    } else null,
                    onPractice = if (task.activityType != "BREAK") {
                        { onPracticeForTask(NeetSubject.fromName(task.subject), task.chapter) }
                    } else null
                )
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }

    if (showAddTaskDialog) {
        AddPersonalTaskDialog(
            onDismiss = { showAddTaskDialog = false },
            onAdd = { subj, chap, slot, mins, desc ->
                viewModel.addPersonalTaskToSchedule(selectedMode, activeSchedule, subj, chap, slot, mins, desc)
                showAddTaskDialog = false
            }
        )
    }

    rescheduleTarget?.let { (sched, task) ->
        var newSlot by remember(task.id) { mutableStateOf(task.timeSlot) }
        AlertDialog(
            onDismissRequest = { rescheduleTarget = null },
            title = { Text("Reschedule Task") },
            text = {
                OutlinedTextField(
                    value = newSlot,
                    onValueChange = { newSlot = it },
                    label = { Text("New time slot or day") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newSlot.isNotBlank()) {
                        viewModel.rescheduleTaskSlot(sched, task.id, newSlot.trim())
                    }
                    rescheduleTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { rescheduleTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ScheduleTaskCard(
    task: ScheduleTaskItem,
    onToggleComplete: () -> Unit,
    onSkip: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onStartFocus: (() -> Unit)? = null,
    onPractice: (() -> Unit)? = null
) {
    val isDone = task.status == "COMPLETED"
    val isSkipped = task.status == "SKIPPED"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isDone) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubjectChipBadge(subject = task.subject)
                    if (task.periodLabel.isNotBlank()) {
                        Text(
                            text = task.periodLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = task.timeSlot.ifBlank { "${task.durationMinutes}m" },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.Top) {
                IconButton(
                    onClick = onToggleComplete,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (isDone) "Mark incomplete" else "Mark complete",
                        tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.chapter,
                        style = MaterialTheme.typography.titleSmall,
                        textDecoration = if (isDone || isSkipped) TextDecoration.LineThrough else TextDecoration.None,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (task.topic.isNotBlank()) {
                        Text(
                            text = task.topic,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (task.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(text = task.activityType)
                    StatusPill(text = "${task.durationMinutes}m")
                    if (task.targetQuestions > 0) {
                        StatusPill(text = "${task.targetQuestions} Qs")
                    }
                    if (isSkipped) {
                        StatusPill(
                            text = "SKIPPED",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                Row {
                    if (onStartFocus != null && !isDone) {
                        IconButton(onClick = onStartFocus, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Outlined.Timer,
                                contentDescription = "Start focus timer for task",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (onPractice != null && !isDone) {
                        IconButton(onClick = onPractice, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Outlined.Quiz,
                                contentDescription = "Practice MCQs for task",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onReschedule, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.EditCalendar,
                            contentDescription = "Reschedule task",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (!isDone && !isSkipped) {
                        IconButton(onClick = onSkip, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Outlined.SkipNext,
                                contentDescription = "Skip task",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete personal task",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddPersonalTaskDialog(
    onDismiss: () -> Unit,
    onAdd: (subject: String, chapter: String, slot: String, mins: Int, desc: String) -> Unit
) {
    var subject by remember { mutableStateOf(NeetSubject.BIOLOGY.displayName) }
    var chapter by remember { mutableStateOf("") }
    var slot by remember { mutableStateOf("18:00 - 19:00") }
    var mins by remember { mutableStateOf("60") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Personal Study Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NeetSubject.allDisplayNames.forEach { s ->
                        FilterChip(
                            selected = subject == s,
                            onClick = { subject = s },
                            label = { Text(s) }
                        )
                    }
                }
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text("Chapter or Task Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = slot,
                    onValueChange = { slot = it },
                    label = { Text("Time Slot") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mins,
                    onValueChange = { mins = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Duration (minutes)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = chapter.trim().length >= 2,
                onClick = {
                    onAdd(subject, chapter, slot, mins.toIntOrNull() ?: 45, desc)
                }
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
