package com.example.ui.syllabus

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ChapterProgress
import com.example.model.NeetSubject
import com.example.model.SyllabusChapter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectChipBadge
import com.example.viewmodel.StudentViewModel

@Composable
fun SyllabusScreen(
    viewModel: StudentViewModel
) {
    val officialSyllabi by viewModel.officialSyllabi.collectAsStateWithLifecycle()
    val personalSyllabi by viewModel.personalSyllabi.collectAsStateWithLifecycle()
    val progressList by viewModel.chapterProgress.collectAsStateWithLifecycle()
    val activeInfo by viewModel.activeSyllabusInfo.collectAsStateWithLifecycle()

    var selectedSubject by remember { mutableStateOf("All") }
    var showCreatePersonalDialog by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPersonalSyllabusFromUri(uri, "Personal NEET Syllabus")
        }
    }

    val publishedOfficials = officialSyllabi.filter { it.publicationStatus == "PUBLISHED" }
    val progressMap = remember(progressList) {
        progressList.associateBy { "${it.subject}:${it.chapterName}".lowercase() }
    }

    val activeChapters = activeInfo.third
    val filteredChapters = if (selectedSubject == "All") activeChapters
    else activeChapters.filter { it.subject.equals(selectedSubject, ignoreCase = true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "NEET UG Syllabus",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Official syllabus is managed by administrators. Personal syllabi remain strictly private to you.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Syllabus Version Switcher (Published Official + Private Personal)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(publishedOfficials) { syl ->
                    FilterChip(
                        selected = activeInfo.first == syl.id,
                        onClick = { viewModel.selectSyllabus(syl.id, "OFFICIAL") },
                        label = { Text("${syl.title} (${syl.version})") }
                    )
                }
                items(personalSyllabi) { psyl ->
                    FilterChip(
                        selected = activeInfo.first == psyl.id,
                        onClick = { viewModel.selectSyllabus(psyl.id, "PERSONAL") },
                        label = { Text("${psyl.title} • Private") }
                    )
                }
            }
        }

        // Personal Syllabus Creation / Import Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showCreatePersonalDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_personal_syllabus_btn")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Personal Syllabus")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/pdf", "text/plain")) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_personal_syllabus_btn")
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import PDF/TXT")
                }
            }
        }

        // Subject Filter (Physics, Chemistry, Biology)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All") + NeetSubject.allDisplayNames) { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = subj },
                        label = { Text(subj) }
                    )
                }
            }
        }

        if (filteredChapters.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    title = "No Syllabus Chapters Loaded",
                    message = "Wait for your administrator to publish the Official NEET UG Syllabus, or create/import your own private Personal Syllabus above."
                )
            }
        } else {
            items(filteredChapters, key = { "${it.subject}_${it.id}_${it.chapterName}" }) { chapter ->
                val prog = progressMap["${chapter.subject}:${chapter.chapterName}".lowercase()]
                SyllabusChapterRowCard(
                    chapter = chapter,
                    progress = prog,
                    onToggleComplete = { viewModel.toggleChapterCompleted(activeInfo.first, chapter, prog) },
                    onAddRevision = { viewModel.incrementChapterRevision(activeInfo.first, chapter, prog) },
                    onSetConfidence = { conf -> viewModel.updateChapterConfidence(activeInfo.first, chapter, prog, conf) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }

    if (showCreatePersonalDialog) {
        CreatePersonalSyllabusDialog(
            onDismiss = { showCreatePersonalDialog = false },
            onSave = { title, year, chapters ->
                viewModel.createPersonalSyllabus(title, year, chapters)
                showCreatePersonalDialog = false
            }
        )
    }
}

@Composable
private fun SyllabusChapterRowCard(
    chapter: SyllabusChapter,
    progress: ChapterProgress?,
    onToggleComplete: () -> Unit,
    onAddRevision: () -> Unit,
    onSetConfidence: (String) -> Unit
) {
    val completed = progress?.completed ?: false
    val revCount = progress?.revisionCount ?: 0
    val confidence = progress?.confidenceLevel ?: "MODERATE"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleComplete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (completed) "Mark chapter incomplete" else "Mark chapter complete",
                        tint = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SubjectChipBadge(subject = chapter.subject)
                        StatusPill(text = "${chapter.priority} Priority")
                        StatusPill(text = "${chapter.estimatedHours}h")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = chapter.chapterName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (chapter.topics.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Topics: ${chapter.topics.joinToString(" • ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("WEAK", "MODERATE", "STRONG").forEach { level ->
                        FilterChip(
                            selected = confidence == level,
                            onClick = { onSetConfidence(level) },
                            label = { Text(level.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                TextButton(onClick = onAddRevision) {
                    Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Rev $revCount/${chapter.recommendedRevisions}")
                }
            }
        }
    }
}

@Composable
private fun CreatePersonalSyllabusDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, academicYear: String, chapters: List<SyllabusChapter>) -> Unit
) {
    var title by remember { mutableStateOf("My NEET UG Personal Plan") }
    var academicYear by remember { mutableStateOf("2026-27") }
    var subject by remember { mutableStateOf("Biology") }
    var chapterInput by remember { mutableStateOf("") }
    var topicsInput by remember { mutableStateOf("") }
    var addedChapters by remember { mutableStateOf<List<SyllabusChapter>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Personal Syllabus") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Syllabus Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NeetSubject.allDisplayNames.forEach { s ->
                        FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(
                    value = chapterInput,
                    onValueChange = { chapterInput = it },
                    label = { Text("Chapter Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = topicsInput,
                    onValueChange = { topicsInput = it },
                    label = { Text("Topics (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        if (chapterInput.isNotBlank()) {
                            val topics = topicsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            addedChapters = addedChapters + SyllabusChapter(
                                id = "${subject.take(3).lowercase()}_${addedChapters.size + 1}",
                                subject = subject,
                                chapterName = chapterInput.trim(),
                                topics = topics
                            )
                            chapterInput = ""
                            topicsInput = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Add Chapter (${addedChapters.size} added)")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().length >= 2 && addedChapters.isNotEmpty(),
                onClick = { onSave(title.trim(), academicYear, addedChapters) }
            ) { Text("Save Private") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
