package com.example.ui.home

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.analytics.StudentAnalyticsEngine
import com.example.model.NeetSubject
import com.example.model.ScheduleMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricTile
import com.example.ui.components.NeetSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectChipBadge
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.StudentViewModel
import java.util.Calendar

@Composable
fun HomeDashboardScreen(
    viewModel: StudentViewModel,
    onOpenTimer: () -> Unit,
    onStartTimerForTask: (NeetSubject, String) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenPractice: () -> Unit,
    onOpenTests: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSyllabus: () -> Unit,
    onOpenInsights: () -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val announcements by viewModel.announcements.collectAsStateWithLifecycle()
    val syllabusInfo by viewModel.activeSyllabusInfo.collectAsStateWithLifecycle()

    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 4..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    val studentName = profile?.displayName?.ifBlank { "NEET Aspirant" } ?: "NEET Aspirant"
    val examDate = profile?.targetExamDate ?: "2027-05-02"
    val daysLeft = StudentAnalyticsEngine.daysUntilExam(examDate)

    val dailySchedule = schedules.firstOrNull { it.mode == ScheduleMode.DAILY.name } ?: schedules.firstOrNull()
    val nextTask = dailySchedule?.items?.firstOrNull { it.status == "PENDING" && it.activityType != "BREAK" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Greeting & NEET Exam Countdown Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_countdown_card"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$greeting,",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                            Text(
                                text = studentName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = syllabusInfo.second,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = daysLeft?.toString() ?: "--",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "DAYS TO NEET",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Overall Syllabus Progress",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                        )
                        Text(
                            text = "${analytics.completedChaptersCount}/${analytics.totalChaptersCount} chapters (${"%.0f".format(analytics.overallSyllabusPercent)}%)",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (analytics.overallSyllabusPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.onPrimary,
                        trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                    )
                }
            }
        }

        // 1b. Quick First-Time Setup Card (when onboarding not completed or no syllabus loaded)
        val needsSetup = (profile != null && !profile!!.onboardingCompleted) || syllabusInfo.third.isEmpty()
        if (needsSetup) {
            item {
                QuickOnboardingCard(
                    hasSyllabus = syllabusInfo.third.isNotEmpty(),
                    initialExamDate = profile?.targetExamDate ?: "2027-05-02",
                    initialHours = profile?.dailyStudyHours ?: 8,
                    initialSubject = profile?.preferredSubject ?: "Balanced",
                    onComplete = { date, hours, subj ->
                        viewModel.completeQuickOnboarding(
                            targetExamDate = date,
                            dailyStudyHours = hours,
                            coachingHours = profile?.coachingHours ?: 4,
                            preferredSubject = subj,
                            loadStandardSyllabusIfEmpty = syllabusInfo.third.isEmpty()
                        )
                    }
                )
            }
        }

        // 2. Study-Time & Accuracy Summary Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "Today's Study",
                    value = "${analytics.todayStudyMinutes}m",
                    subtitle = "Week: ${"%.1f".format(analytics.weekStudyMinutes / 60.0)}h",
                    icon = Icons.Outlined.Timer,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "MCQ Accuracy",
                    value = "${"%.0f".format(analytics.questionAccuracyPercent)}%",
                    subtitle = "Tests: ${"%.0f".format(analytics.testAccuracyPercent)}%",
                    icon = Icons.Outlined.BarChart,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenInsights() }
                )
            }
        }

        // 3. Next Task / Today's Schedule Snapshot
        item {
            NeetSectionHeader(
                title = "Next Up Today",
                actionLabel = "Full Schedule",
                onActionClick = onOpenSchedule
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (nextTask != null && dailySchedule != null) {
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
                            SubjectChipBadge(subject = nextTask.subject)
                            Text(
                                text = nextTask.timeSlot.ifBlank { "${nextTask.durationMinutes} min" },
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = nextTask.chapter,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (nextTask.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = nextTask.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(text = nextTask.activityType)
                            if (nextTask.targetQuestions > 0) {
                                StatusPill(text = "${nextTask.targetQuestions} MCQs")
                            }
                            StatusPill(text = "${nextTask.durationMinutes}m")
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    onStartTimerForTask(NeetSubject.fromName(nextTask.subject), nextTask.chapter)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_next_task_timer_button")
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Start Focus")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.updateScheduleTaskStatus(dailySchedule, nextTask.id, "COMPLETED")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_next_task_done_button")
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Mark Done")
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmptyStateCard(
                        icon = Icons.Outlined.CalendarMonth,
                        title = "No Active Daily Plan",
                        message = "Generate an AI-powered NEET Daily, Weekly, Monthly, or Full Roadmap schedule grounded in your syllabus."
                    )
                    Button(
                        onClick = onOpenSchedule,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_open_planner_cta")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create Study Schedule")
                    }
                }
            }
        }

        // 4. Quick Actions Grid (6 Essential Student Actions)
        item {
            NeetSectionHeader(
                title = "Quick Actions",
                actionLabel = "Insights",
                onActionClick = onOpenInsights
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile("Focus Timer", Icons.Outlined.Timer, Modifier.weight(1f).testTag("qa_focus_timer"), onOpenTimer)
                    QuickActionTile("AI Schedule", Icons.Outlined.CalendarMonth, Modifier.weight(1f).testTag("qa_schedule"), onOpenSchedule)
                    QuickActionTile("Practice MCQs", Icons.Outlined.Quiz, Modifier.weight(1f).testTag("qa_practice"), onOpenPractice)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile("Mock Tests", Icons.Outlined.Assignment, Modifier.weight(1f).testTag("qa_tests"), onOpenTests)
                    QuickActionTile("Study Library", Icons.Outlined.LibraryBooks, Modifier.weight(1f).testTag("qa_library"), onOpenLibrary)
                    QuickActionTile("Syllabus", Icons.AutoMirrored.Outlined.MenuBook, Modifier.weight(1f).testTag("qa_syllabus"), onOpenSyllabus)
                }
            }
        }

        // 5. Pending Revisions
        if (analytics.pendingRevisionChapters.isNotEmpty()) {
            item {
                NeetSectionHeader(
                    title = "Pending Revisions",
                    actionLabel = "Track",
                    onActionClick = onOpenSyllabus
                )
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        analytics.pendingRevisionChapters.take(4).forEach { chap ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Replay,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = chap,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Admin Announcements
        if (announcements.isNotEmpty()) {
            item {
                NeetSectionHeader(title = "Announcements")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    announcements.take(3).forEach { notice ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Campaign,
                                    contentDescription = "Announcement",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = notice.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = notice.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(84.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickOnboardingCard(
    hasSyllabus: Boolean,
    initialExamDate: String,
    initialHours: Int,
    initialSubject: String,
    onComplete: (examDate: String, dailyHours: Int, preferredSubject: String) -> Unit
) {
    var selectedExamDate by remember(initialExamDate) { mutableStateOf(initialExamDate) }
    var selectedHours by remember(initialHours) { mutableIntStateOf(initialHours) }
    var selectedSubject by remember(initialSubject) { mutableStateOf(initialSubject) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_onboarding_card"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Outlined.RocketLaunch,
                    contentDescription = "Quick Setup",
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (hasSyllabus) "Finish Your NEET Study Setup" else "Quick Start NEET UG Setup",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = if (hasSyllabus)
                    "Pick your target exam date and daily self-study hours so AI schedules match your routine."
                else
                    "Set your target exam and load the 72-chapter NTA NEET UG syllabus in one tap to unlock AI Planner & progress tracking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Text("Target Exam", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("NEET 2026" to "2026-05-03", "NEET 2027" to "2027-05-02", "NEET 2028" to "2028-05-07").forEach { (label, date) ->
                    FilterChip(
                        selected = selectedExamDate == date,
                        onClick = { selectedExamDate = date },
                        label = { Text(label) }
                    )
                }
            }

            Text("Daily Study Hours", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(6, 8, 10, 12).forEach { hrs ->
                    FilterChip(
                        selected = selectedHours == hrs,
                        onClick = { selectedHours = hrs },
                        label = { Text("${hrs}h") }
                    )
                }
            }

            Text("Focus Priority", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Balanced", "Physics", "Chemistry", "Biology").forEach { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = subj },
                        label = { Text(subj) }
                    )
                }
            }

            Button(
                onClick = { onComplete(selectedExamDate, selectedHours, selectedSubject) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("complete_quick_onboarding_button")
            ) {
                Text(if (hasSyllabus) "Save Setup" else "Complete Setup & Load 72 NEET Chapters")
            }
        }
    }
}

