package com.example.ui.profile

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.auth.signOutUser
import com.example.model.StudentProfile
import com.example.timer.FocusTimerService
import com.example.ui.components.InlineNoticeBanner
import com.example.ui.components.NeetSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ThemePreference
import com.example.viewmodel.StudentViewModel

@Composable
fun ProfileSettingsScreen(
    viewModel: StudentViewModel,
    onOpenInsights: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()
    val activeSyllabusInfo by viewModel.activeSyllabusInfo.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val testAttempts by viewModel.testAttempts.collectAsStateWithLifecycle()
    val resources by viewModel.sharedResources.collectAsStateWithLifecycle()
    val firebaseConnection by viewModel.firebaseConnectionState.collectAsStateWithLifecycle()
    val databaseId = remember(context) { context.getString(R.string.firestore_database_id) }

    val current = profile ?: StudentProfile()

    var displayName by remember(current.displayName) { mutableStateOf(current.displayName) }
    var targetExamDate by remember(current.targetExamDate) { mutableStateOf(current.targetExamDate) }
    var dailyStudyHours by remember(current.dailyStudyHours) { mutableStateOf(current.dailyStudyHours.toString()) }
    var wakeUpTime by remember(current.wakeUpTime) { mutableStateOf(current.wakeUpTime) }
    var sleepTime by remember(current.sleepTime) { mutableStateOf(current.sleepTime) }
    var coachingHours by remember(current.coachingHours) { mutableStateOf(current.coachingHours.toString()) }
    var breakMinutes by remember(current.breakMinutes) { mutableStateOf(current.breakMinutes.toString()) }
    var preferredSubject by remember(current.preferredSubject) { mutableStateOf(current.preferredSubject) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = current.displayName.ifBlank { "NEET UG Aspirant" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            text = if (isAdmin) "Verified Admin" else current.accountStatus,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = current.email.ifBlank { "Signed in via Google" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        if (isAdmin) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Admin Console Access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = "Manage Official NEET Syllabi, Shared Study Resources, Registered Students, AI Usage Telemetry, and Announcements.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenAdminDashboard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_admin_dashboard_button")
                        ) {
                            Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Admin Dashboard")
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenInsights,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_open_insights_button")
                ) {
                    Icon(Icons.Outlined.BarChart, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Analytics")
                }
                OutlinedButton(
                    onClick = onOpenTimer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_open_timer_button")
                ) {
                    Icon(Icons.Outlined.Timer, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Focus Timer")
                }
            }
        }

        item {
            NeetSectionHeader(title = "Settings • Appearance")
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Theme Preference", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "Light Green is default for new accounts. Dark Green uses calm deep forest surfaces with zero neon glare.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = themePreference == ThemePreference.LIGHT,
                            onClick = { viewModel.setThemePreference(ThemePreference.LIGHT) },
                            label = { Text("Light") },
                            leadingIcon = { Icon(Icons.Outlined.LightMode, contentDescription = null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_light_chip")
                        )
                        FilterChip(
                            selected = themePreference == ThemePreference.DARK,
                            onClick = { viewModel.setThemePreference(ThemePreference.DARK) },
                            label = { Text("Dark") },
                            leadingIcon = { Icon(Icons.Outlined.DarkMode, contentDescription = null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_dark_chip")
                        )
                        FilterChip(
                            selected = themePreference == ThemePreference.SYSTEM,
                            onClick = { viewModel.setThemePreference(ThemePreference.SYSTEM) },
                            label = { Text("System") },
                            leadingIcon = { Icon(Icons.Outlined.SettingsBrightness, contentDescription = null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_system_chip")
                        )
                    }
                }
            }
        }

        item {
            NeetSectionHeader(title = "NEET Study Profile & Schedule Preferences")
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Student Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetExamDate,
                        onValueChange = { targetExamDate = it },
                        label = { Text("Target NEET Exam Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_exam_date_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = dailyStudyHours,
                            onValueChange = { dailyStudyHours = it.filter(Char::isDigit).take(2) },
                            label = { Text("Daily Hours") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = coachingHours,
                            onValueChange = { coachingHours = it.filter(Char::isDigit).take(2) },
                            label = { Text("Coaching Hrs") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = wakeUpTime,
                            onValueChange = { wakeUpTime = it },
                            label = { Text("Wake-Up") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sleepTime,
                            onValueChange = { sleepTime = it },
                            label = { Text("Sleep Time") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = breakMinutes,
                            onValueChange = { breakMinutes = it.filter(Char::isDigit).take(2) },
                            label = { Text("Break (m)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Preferred Focus Subject", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Balanced", "Physics", "Chemistry", "Biology").forEach { pref ->
                            FilterChip(
                                selected = preferredSubject == pref,
                                onClick = { preferredSubject = pref },
                                label = { Text(pref) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.saveStudentProfile(
                                current.copy(
                                    displayName = displayName.trim().ifBlank { "NEET Aspirant" },
                                    targetExamDate = targetExamDate.trim().ifBlank { "2027-05-02" },
                                    dailyStudyHours = dailyStudyHours.toIntOrNull()?.coerceIn(1, 18) ?: 8,
                                    coachingHours = coachingHours.toIntOrNull()?.coerceIn(0, 12) ?: 4,
                                    wakeUpTime = wakeUpTime.trim().ifBlank { "06:00" },
                                    sleepTime = sleepTime.trim().ifBlank { "23:00" },
                                    breakMinutes = breakMinutes.toIntOrNull()?.coerceIn(5, 60) ?: 15,
                                    preferredSubject = preferredSubject
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_profile_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Study Preferences")
                    }
                }
            }
        }

        item {
            NeetSectionHeader(title = "Firebase Connection & Offline Cache")
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (firebaseConnection.lastSyncError != null) Icons.Outlined.CloudOff else Icons.Outlined.Info,
                                contentDescription = null,
                                tint = if (firebaseConnection.lastSyncError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            Text("Build & Sync Diagnostics", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        StatusPill(
                            text = when {
                                firebaseConnection.testing -> "Testing..."
                                firebaseConnection.lastSyncError != null -> "Sync Error"
                                firebaseConnection.connected -> "Connected"
                                else -> "Connecting"
                            },
                            containerColor = when {
                                firebaseConnection.lastSyncError != null -> MaterialTheme.colorScheme.errorContainer
                                firebaseConnection.connected -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = when {
                                firebaseConnection.lastSyncError != null -> MaterialTheme.colorScheme.onErrorContainer
                                firebaseConnection.connected -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Text(
                        text = "Build: ${BuildConfig.BUILD_TYPE.uppercase()} v${BuildConfig.VERSION_NAME} • App Check: ${if (BuildConfig.DEBUG) "Debug Provider" else "reCAPTCHA Enterprise"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Firestore DB: $databaseId",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Offline Cache: ${activeSyllabusInfo.third.size} syllabus chapters • ${schedules.size} schedules • ${sessions.size} focus sessions • ${testAttempts.size} tests • ${resources.size} shared resources",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!firebaseConnection.lastSyncError.isNullOrBlank()) {
                        InlineNoticeBanner(
                            icon = Icons.Outlined.CloudOff,
                            message = firebaseConnection.lastSyncError!!,
                            isError = true
                        )
                    } else if (!firebaseConnection.diagnosticSummary.isNullOrBlank()) {
                        InlineNoticeBanner(
                            icon = Icons.Outlined.CloudDone,
                            message = firebaseConnection.diagnosticSummary!!,
                            isError = false
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.testFirebaseConnection() },
                            enabled = !firebaseConnection.testing,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_firebase_connection_button")
                        ) {
                            if (firebaseConnection.testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Testing...")
                            } else {
                                Icon(Icons.Outlined.CloudDone, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Read/Write")
                            }
                        }
                        if (firebaseConnection.lastSyncError != null) {
                            OutlinedButton(
                                onClick = { viewModel.retryFirebaseSync() },
                                modifier = Modifier.testTag("retry_firebase_sync_button")
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry Sync")
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    FocusTimerService.stopService(context)
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = onSignedOut
                    )
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
