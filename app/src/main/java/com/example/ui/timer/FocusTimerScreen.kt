package com.example.ui.timer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Timer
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.NeetSubject
import com.example.model.TimerMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricTile
import com.example.ui.components.NeetSectionHeader
import com.example.ui.components.SubjectChipBadge
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.StudentViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerScreen(
    viewModel: StudentViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()

    var customMinutes by remember { mutableIntStateOf(45) }
    var chapterInput by remember { mutableStateOf(timerState.chapter) }

    LaunchedEffect(timerState.chapter) {
        if (timerState.chapter != chapterInput) {
            chapterInput = timerState.chapter
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Timer runs gracefully whether or not notification permission is granted
        viewModel.startOrResumeTimer(context)
    }

    fun startTimerWithPermissionCheck() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.startOrResumeTimer(context)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("NEET Focus Timer", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("timer_back_button")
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
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TimerMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = timerState.mode == mode,
                                    enabled = !timerState.running,
                                    onClick = {
                                        viewModel.configureTimer(mode, timerState.subject, chapterInput, customMinutes)
                                    },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("timer_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        val hrs = timerState.displaySeconds / 3600
                        val mins = (timerState.displaySeconds % 3600) / 60
                        val secs = timerState.displaySeconds % 60
                        val formatted = if (hrs > 0) "%02d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)

                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = JetBrainsMono,
                                fontSize = 54.sp
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("timer_readout")
                        )

                        Text(
                            text = "${timerState.subject.displayName}${if (chapterInput.isNotBlank()) " • $chapterInput" else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!timerState.running) {
                                Button(
                                    onClick = { startTimerWithPermissionCheck() },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("timer_start_button")
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (timerState.paused) "Resume" else "Start Focus")
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.pauseTimer(context) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("timer_pause_button")
                                ) {
                                    Icon(Icons.Outlined.Pause, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pause")
                                }
                            }

                            if (timerState.elapsedSeconds >= 30 || timerState.running || timerState.paused) {
                                OutlinedButton(
                                    onClick = { viewModel.finishAndSaveTimerSession(context) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("timer_finish_button")
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Save")
                                }
                            }

                            IconButton(
                                onClick = { viewModel.resetTimer(context) },
                                modifier = Modifier.testTag("timer_reset_button")
                            ) {
                                Icon(
                                    Icons.Outlined.RestartAlt,
                                    contentDescription = "Reset timer",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (!timerState.running) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Session Setup", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NeetSubject.entries.forEach { subj ->
                                    FilterChip(
                                        selected = timerState.subject == subj,
                                        onClick = {
                                            viewModel.configureTimer(timerState.mode, subj, chapterInput, customMinutes)
                                        },
                                        label = { Text(subj.displayName) }
                                    )
                                }
                            }
                            if (timerState.mode == TimerMode.CUSTOM) {
                                Text("Custom Duration", style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(15, 30, 45, 60, 90).forEach { mins ->
                                        FilterChip(
                                            selected = customMinutes == mins,
                                            onClick = {
                                                customMinutes = mins
                                                viewModel.configureTimer(TimerMode.CUSTOM, timerState.subject, chapterInput, mins)
                                            },
                                            label = { Text("${mins}m") }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = chapterInput,
                                onValueChange = {
                                    chapterInput = it
                                    viewModel.updateTimerChapterTag(it)
                                },
                                label = { Text("Chapter Tag (Optional)") },
                                placeholder = { Text("e.g., Chemical Bonding") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Today",
                        value = "${"%.1f".format(analytics.todayStudyMinutes / 60.0)}h",
                        subtitle = "${analytics.todayStudyMinutes}m",
                        icon = Icons.Outlined.Timer,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "7 Days",
                        value = "${"%.1f".format(analytics.weekStudyMinutes / 60.0)}h",
                        subtitle = "${analytics.studyConsistencyDays}d streak",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "30 Days",
                        value = "${"%.1f".format(analytics.monthStudyMinutes / 60.0)}h",
                        subtitle = "Logged",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                NeetSectionHeader(title = "Recent Study Sessions (${sessions.size})")
            }

            if (sessions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.History,
                        title = "No sessions logged yet",
                        message = "Complete a Pomodoro, Custom, or Stopwatch session to build your real study time history."
                    )
                }
            } else {
                items(sessions.take(20), key = { it.id.ifBlank { "${it.dayKey}_${it.subject}_${it.durationMinutes}" } }) { session ->
                    Card(
                        shape = MaterialTheme.shapes.small,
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
                                    SubjectChipBadge(session.subject)
                                    Text(
                                        text = session.chapter.ifBlank { session.mode },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${session.dayKey} • ${session.mode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${session.durationMinutes} min",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
