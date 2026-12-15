package com.example.ui.insights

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.InlineNoticeBanner
import com.example.ui.components.MetricTile
import com.example.ui.components.NeetSectionHeader
import com.example.ui.components.SubjectChipBadge
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.StudentViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    viewModel: StudentViewModel,
    onNavigateBack: () -> Unit
) {
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val aiLoading by viewModel.aiInsightsLoading.collectAsStateWithLifecycle()
    val aiText by viewModel.aiInsightsText.collectAsStateWithLifecycle()
    val aiError by viewModel.aiInsightsError.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Performance Analytics", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("insights_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Total Study",
                        value = "${"%.1f".format(analytics.totalStudyMinutes / 60.0)}h",
                        subtitle = "Today: ${analytics.todayStudyMinutes}m",
                        icon = Icons.Outlined.Timer,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Syllabus",
                        value = "${"%.0f".format(analytics.overallSyllabusPercent)}%",
                        subtitle = "${analytics.completedChaptersCount}/${analytics.totalChaptersCount} chapters",
                        icon = Icons.Outlined.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "MCQ Accuracy",
                        value = "${"%.0f".format(analytics.questionAccuracyPercent)}%",
                        subtitle = "Test avg: ${"%.0f".format(analytics.testAccuracyPercent)}%",
                        icon = Icons.Outlined.TrendingUp,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Revisions",
                        value = "${"%.0f".format(analytics.revisionCompletionPercent)}%",
                        subtitle = "${analytics.studyConsistencyDays} active days (30d)",
                        icon = Icons.Outlined.Replay,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Weekly Study",
                        value = "${"%.1f".format(analytics.weekStudyMinutes / 60.0)}h",
                        subtitle = "Month: ${"%.1f".format(analytics.monthStudyMinutes / 60.0)}h",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Schedule Rate",
                        value = "${"%.0f".format(analytics.scheduleCompletionPercent)}%",
                        subtitle = "Tasks completed",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                NeetSectionHeader(title = "Subject Breakdown (PCB)")
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        analytics.subjectBreakdown.forEach { subj ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SubjectChipBadge(subj.subject)
                                    Text(
                                        text = "${subj.completedChapters}/${subj.totalChapters} ch • ${"%.0f".format(subj.averageAccuracy)}% acc • ${"%.1f".format(subj.studyMinutes / 60.0)}h",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (subj.completionPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (analytics.weakChapters.isNotEmpty() || analytics.weakSubjects.isNotEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text("Areas Needing Attention", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            if (analytics.weakSubjects.isNotEmpty()) {
                                Text(
                                    text = "Priority Subjects: ${analytics.weakSubjects.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (analytics.weakChapters.isNotEmpty()) {
                                Text(
                                    text = analytics.weakChapters.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                NeetSectionHeader(title = "AI Study Mentor (On-Demand)")
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "All analytics above are calculated locally from your real records. Tap below only when you want concise AI study recommendations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = { viewModel.generateOptionalAiInsights() },
                            enabled = !aiLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_ai_insights_button")
                        ) {
                            if (aiLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Analyzing NEET Metrics...")
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate AI Study Recommendations")
                            }
                        }

                        if (!aiError.isNullOrBlank()) {
                            InlineNoticeBanner(
                                icon = Icons.Outlined.ErrorOutline,
                                message = aiError!!,
                                isError = true
                            )
                        }

                        if (!aiText.isNullOrBlank()) {
                            Text(
                                text = aiText!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
