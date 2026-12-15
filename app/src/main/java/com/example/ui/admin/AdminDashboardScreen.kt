package com.example.ui.admin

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineNoticeBanner
import com.example.ui.components.MetricTile
import com.example.ui.components.NeetSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.AdminViewModel

private enum class AdminSectionTab(val label: String) {
    SYLLABI("Syllabi"),
    RESOURCES("Resources"),
    STUDENTS("Students"),
    AI_MONITOR("AI Monitor"),
    NOTICES("Notices")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminViewModel: AdminViewModel,
    onExitAdmin: () -> Unit
) {
    var activeTab by remember { mutableStateOf(AdminSectionTab.SYLLABI) }
    val adminMessage by adminViewModel.adminMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(adminMessage) {
        val msg = adminMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg.message)
        adminViewModel.clearMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("NEET OS Admin Console", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onExitAdmin,
                        modifier = Modifier.testTag("admin_exit_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to Student App")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { adminViewModel.refreshStudentsAndTelemetry() },
                        modifier = Modifier.testTag("admin_refresh_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh admin telemetry")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AdminSectionTab.entries) { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (activeTab) {
                AdminSectionTab.SYLLABI -> AdminSyllabiTab(adminViewModel)
                AdminSectionTab.RESOURCES -> AdminResourcesTab(adminViewModel)
                AdminSectionTab.STUDENTS -> AdminStudentsTab(adminViewModel)
                AdminSectionTab.AI_MONITOR -> AdminAiMonitorTab(adminViewModel)
                AdminSectionTab.NOTICES -> AdminNoticesTab(adminViewModel)
            }
        }
    }
}

@Composable
private fun AdminStudentsTab(adminViewModel: AdminViewModel) {
    val students by adminViewModel.students.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Total Students", "${students.size}", modifier = Modifier.weight(1f))
                MetricTile(
                    "Active",
                    "${students.count { it.accountStatus == "ACTIVE" }}",
                    subtitle = "${students.count { it.accountStatus == "SUSPENDED" }} suspended",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            NeetSectionHeader(title = "Registered NEET Aspirants")
        }

        if (students.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Group,
                    title = "No student records loaded",
                    message = "Tap refresh in the top bar to fetch registered student profiles."
                )
            }
        } else {
            items(students, key = { it.userId.ifBlank { it.id } }) { student ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(student.displayName.ifBlank { "Student" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(student.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(
                                text = student.accountStatus,
                                containerColor = if (student.accountStatus == "ACTIVE") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                contentColor = if (student.accountStatus == "ACTIVE") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Text(
                            text = "Exam: ${student.targetExamDate} • Study: ${student.totalStudyMinutes / 60}h • Tests: ${student.totalTestsTaken} • Acc: ${"%.0f".format(student.averageAccuracy)}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { adminViewModel.toggleStudentStatus(student) },
                            modifier = Modifier.testTag("toggle_student_${student.userId}")
                        ) {
                            Text(if (student.accountStatus == "ACTIVE") "Suspend Account" else "Reactivate Account")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAiMonitorTab(adminViewModel: AdminViewModel) {
    val logs by adminViewModel.aiUsageLogs.collectAsStateWithLifecycle()

    val total = logs.size
    val succeeded = logs.count { it.status == "SUCCESS" }
    val cacheHits = logs.count { it.status == "CACHE_HIT" }
    val failed = logs.count { it.status == "FAILED" }
    val quotaErrors = logs.count { it.errorCategory == "QUOTA_EXCEEDED" || it.errorCategory == "RATE_LIMITED" }
    val avgLatency = if (logs.isNotEmpty()) logs.map { it.latencyMs }.average().toLong() else 0L
    val estInputTokens = logs.sumOf { it.estimatedInputTokens }
    val estOutputTokens = logs.sumOf { it.estimatedOutputTokens }
    val byFeature = logs.groupBy { it.feature }.mapValues { it.value.size }
    val byModel = logs.groupBy { it.modelId.ifBlank { "unknown" } }.mapValues { it.value.size }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InlineNoticeBanner(
                icon = Icons.Outlined.Info,
                message = "Measured telemetry (request counts, latency, errors, cache hits, model IDs) is strictly separated from character-based estimated tokens."
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Total AI Calls", "$total", "OK: $succeeded • Cache: $cacheHits", modifier = Modifier.weight(1f))
                MetricTile("Avg Latency", "${avgLatency}ms", "Failed: $failed • Quota: $quotaErrors", modifier = Modifier.weight(1f))
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Est. Input Tokens", "$estInputTokens", "Estimated (~4 chars/tok)", modifier = Modifier.weight(1f))
                MetricTile("Est. Output Tokens", "$estOutputTokens", "Estimated (~4 chars/tok)", modifier = Modifier.weight(1f))
            }
        }

        if (byFeature.isNotEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Measured Calls by Feature & Model", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        byFeature.forEach { (feature, count) ->
                            Text("• $feature: $count requests", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        byModel.forEach { (model, count) ->
                            Text("• Model $model: $count", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        item {
            NeetSectionHeader(title = "Recent AI Events (${logs.size})")
        }

        if (logs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.MonitorHeart,
                    title = "No AI usage telemetry yet",
                    message = "AI schedule and question generation calls will be logged here with measured latency and status."
                )
            }
        } else {
            items(logs.take(25), key = { it.id.ifBlank { "${it.dayKey}_${it.latencyMs}_${it.feature}" } }) { log ->
                Card(
                    shape = MaterialTheme.shapes.small,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${log.feature} • ${log.studentName.ifBlank { log.userId.take(8) }}", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${log.dayKey} • ${log.modelId} • ${log.latencyMs}ms${if (log.errorCategory.isNotBlank()) " • ${log.errorCategory}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(log.status)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminNoticesTab(adminViewModel: AdminViewModel) {
    val announcements by adminViewModel.announcements.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("NORMAL") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Broadcast Announcement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Announcement Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_notice_title_input")
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message for NEET Aspirants") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_notice_message_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("NORMAL", "IMPORTANT", "URGENT").forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (title.isNotBlank() && message.isNotBlank()) {
                                adminViewModel.publishAnnouncement(title.trim(), message.trim(), priority)
                                title = ""
                                message = ""
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_publish_notice_button")
                    ) {
                        Icon(Icons.Outlined.Campaign, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Publish Announcement")
                    }
                }
            }
        }

        item {
            NeetSectionHeader(title = "Published Announcements (${announcements.size})")
        }

        items(announcements, key = { it.id }) { notice ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(notice.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            StatusPill(notice.priority)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(notice.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { adminViewModel.deleteAnnouncement(notice.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete notice", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
