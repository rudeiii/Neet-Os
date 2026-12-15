package com.example.ui.admin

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ChapterPriority
import com.example.model.DifficultyLevel
import com.example.model.NeetStandardSyllabusPreset
import com.example.model.NeetSubject
import com.example.model.ResourceType
import com.example.model.SyllabusChapter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineNoticeBanner
import com.example.ui.components.NeetSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectChipBadge
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminSyllabiTab(adminViewModel: AdminViewModel) {
    val syllabi by adminViewModel.officialSyllabi.collectAsStateWithLifecycle()

    var editingSyllabusId by remember { mutableStateOf<String?>(null) }
    var editingStatus by remember { mutableStateOf("DRAFT") }
    var title by remember { mutableStateOf("NEET UG Official Syllabus") }
    var academicYear by remember { mutableStateOf("2026-27") }
    var version by remember { mutableStateOf("v1.0") }
    var sourceDocName by remember { mutableStateOf("Manual Entry") }
    val draftChapters = remember { mutableStateListOf<SyllabusChapter>() }

    var newChapterSubject by remember { mutableStateOf(NeetSubject.BIOLOGY) }
    var newChapterName by remember { mutableStateOf("") }
    var newChapterTopics by remember { mutableStateOf("") }
    var newChapterPriority by remember { mutableStateOf(ChapterPriority.HIGH) }
    var newChapterDifficulty by remember { mutableStateOf(DifficultyLevel.MEDIUM) }

    val syllabusFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            adminViewModel.parseOfficialSyllabusFromUri(uri) { fileName, parsed ->
                sourceDocName = fileName
                draftChapters.clear()
                draftChapters.addAll(parsed)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Create Official NEET UG Syllabus Version",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Authoritative repository used by AI schedules. Strictly separate from Shared Study Resources.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Syllabus Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = academicYear,
                            onValueChange = { academicYear = it },
                            label = { Text("Academic Year") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = version,
                            onValueChange = { version = it },
                            label = { Text("Version") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedButton(
                        onClick = { syllabusFileLauncher.launch(arrayOf("application/pdf", "text/plain")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_import_syllabus_file_button")
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload Official Syllabus PDF / TXT")
                    }

                    OutlinedButton(
                        onClick = {
                            val presetChapters = NeetStandardSyllabusPreset.buildChapters()
                            title = NeetStandardSyllabusPreset.DEFAULT_TITLE
                            academicYear = NeetStandardSyllabusPreset.DEFAULT_ACADEMIC_YEAR
                            sourceDocName = "Standard NTA/NMC NEET UG Preset"
                            draftChapters.clear()
                            draftChapters.addAll(presetChapters)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_load_standard_neet_syllabus_button")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Load Standard NTA NEET UG Syllabus (72 Chapters)")
                    }

                    Text("Add Chapter Manually", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeetSubject.entries.forEach { subj ->
                            FilterChip(
                                selected = newChapterSubject == subj,
                                onClick = { newChapterSubject = subj },
                                label = { Text(subj.displayName) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newChapterName,
                        onValueChange = { newChapterName = it },
                        label = { Text("Chapter Name") },
                        placeholder = { Text("e.g., Principles of Inheritance and Variation") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_chapter_name_input")
                    )

                    OutlinedTextField(
                        value = newChapterTopics,
                        onValueChange = { newChapterTopics = it },
                        label = { Text("Topics (comma separated)") },
                        placeholder = { Text("Mendel's Laws, Linkage, Pedigree Analysis") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChapterPriority.entries.forEach { p ->
                            FilterChip(
                                selected = newChapterPriority == p,
                                onClick = { newChapterPriority = p },
                                label = { Text("${p.label} Prio") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DifficultyLevel.entries.forEach { d ->
                            FilterChip(
                                selected = newChapterDifficulty == d,
                                onClick = { newChapterDifficulty = d },
                                label = { Text(d.label) }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (newChapterName.isNotBlank()) {
                                draftChapters.add(
                                    SyllabusChapter(
                                        id = "${newChapterSubject.name.take(3).lowercase()}_${draftChapters.size + 1}",
                                        subject = newChapterSubject.displayName,
                                        chapterName = newChapterName.trim(),
                                        topics = newChapterTopics.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                        priority = newChapterPriority.name,
                                        difficulty = newChapterDifficulty.name,
                                        estimatedHours = 6,
                                        recommendedRevisions = 3
                                    )
                                )
                                newChapterName = ""
                                newChapterTopics = ""
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_add_chapter_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Chapter to Draft (${draftChapters.size})")
                    }

                    if (draftChapters.isNotEmpty()) {
                        val phyCount = draftChapters.count { it.subject.equals("Physics", ignoreCase = true) }
                        val chemCount = draftChapters.count { it.subject.equals("Chemistry", ignoreCase = true) }
                        val bioCount = draftChapters.count { it.subject.equals("Biology", ignoreCase = true) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Draft (${draftChapters.size}): Phy $phyCount • Chem $chemCount • Bio $bioCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = { draftChapters.clear() }) {
                                Text("Clear All")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(draftChapters.take(25), key = { "${it.id}_${it.chapterName}" }) { ch ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${ch.subject.take(3)}: ${ch.chapterName}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        IconButton(
                                            onClick = { draftChapters.remove(ch) }
                                        ) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Remove ${ch.chapterName}"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (draftChapters.size > 25) {
                            Text(
                                text = "+ ${draftChapters.size - 25} more chapters ready to save/publish.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (editingSyllabusId != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    editingSyllabusId = null
                                    draftChapters.clear()
                                    title = "NEET UG Official Syllabus"
                                    version = "v1.0"
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel Edit")
                            }
                            Button(
                                onClick = {
                                    adminViewModel.updateOfficialSyllabus(
                                        syllabusId = editingSyllabusId!!,
                                        title = title.trim(),
                                        academicYear = academicYear.trim(),
                                        version = version.trim(),
                                        chapters = draftChapters.toList(),
                                        publicationStatus = editingStatus
                                    )
                                    editingSyllabusId = null
                                    draftChapters.clear()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_save_edited_syllabus_button")
                            ) {
                                Text("Save Changes")
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    adminViewModel.createOfficialSyllabus(
                                        title = title.trim(),
                                        academicYear = academicYear.trim(),
                                        version = version.trim(),
                                        sourceDocName = sourceDocName,
                                        chapters = draftChapters.toList(),
                                        publishImmediately = false
                                    )
                                    draftChapters.clear()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save Draft")
                            }
                            Button(
                                onClick = {
                                    adminViewModel.createOfficialSyllabus(
                                        title = title.trim(),
                                        academicYear = academicYear.trim(),
                                        version = version.trim(),
                                        sourceDocName = sourceDocName,
                                        chapters = draftChapters.toList(),
                                        publishImmediately = true
                                    )
                                    draftChapters.clear()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_publish_syllabus_button")
                            ) {
                                Icon(Icons.Outlined.Publish, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Publish Live")
                            }
                        }
                    }
                }
            }
        }

        item {
            NeetSectionHeader(title = "Official Syllabus Versions (${syllabi.size})")
        }

        if (syllabi.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.MenuBook,
                    title = "No official syllabi published yet",
                    message = "Upload an NTA NEET UG syllabus PDF/TXT or add Physics, Chemistry & Biology chapters above to publish the official baseline."
                )
            }
        } else {
            items(syllabi, key = { it.id }) { syl ->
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
                                Text(syl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${syl.academicYear} • ${syl.version} • ${syl.chapters.size} chapters",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(syl.publicationStatus)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    editingSyllabusId = syl.id
                                    editingStatus = syl.publicationStatus
                                    title = syl.title
                                    academicYear = syl.academicYear
                                    version = syl.version
                                    draftChapters.clear()
                                    draftChapters.addAll(syl.chapters)
                                }
                            ) {
                                Text("Edit")
                            }
                            if (syl.publicationStatus != "PUBLISHED") {
                                Button(onClick = { adminViewModel.setOfficialSyllabusStatus(syl.id, "PUBLISHED") }) {
                                    Text("Publish")
                                }
                            }
                            if (syl.publicationStatus != "ARCHIVED") {
                                OutlinedButton(onClick = { adminViewModel.setOfficialSyllabusStatus(syl.id, "ARCHIVED") }) {
                                    Icon(Icons.Outlined.Archive, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Archive")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminResourcesTab(adminViewModel: AdminViewModel) {
    val resources by adminViewModel.sharedResources.collectAsStateWithLifecycle()
    val uploadState by adminViewModel.pdfUploadState.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf(NeetSubject.BIOLOGY) }
    var chapter by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(ResourceType.STUDY_NOTES) }
    var academicYear by remember { mutableStateOf("2026-27") }
    var version by remember { mutableStateOf("1.0") }
    var downloadAllowed by remember { mutableStateOf(true) }

    val resourcePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            adminViewModel.processResourceFileForReview(uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Upload Shared NEET Study Resource",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "PDF/TXT files are hashed, extracted, and chunked on-device so students get indexed search and page-cited AI MCQs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { resourcePicker.launch(arrayOf("application/pdf", "text/plain")) },
                        enabled = !uploadState.processing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_pick_resource_file_button")
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Select PDF / Study Notes File")
                    }

                    if (uploadState.processing) {
                        val progress = if (uploadState.totalPages > 0) {
                            uploadState.processedPages.toFloat() / uploadState.totalPages.toFloat()
                        } else 0f
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(uploadState.stage, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { adminViewModel.cancelPdfProcessing() }) {
                                Icon(Icons.Outlined.Cancel, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cancel")
                            }
                        }
                    }

                    if (!uploadState.error.isNullOrBlank()) {
                        InlineNoticeBanner(
                            icon = Icons.Outlined.ErrorOutline,
                            message = uploadState.error!!,
                            isError = true
                        )
                    }

                    if (!uploadState.duplicateWarning.isNullOrBlank()) {
                        InlineNoticeBanner(
                            icon = Icons.Outlined.WarningAmber,
                            message = uploadState.duplicateWarning!!,
                            isError = true
                        )
                    }

                    val extracted = uploadState.result
                    LaunchedEffect(extracted?.contentHash) {
                        if (extracted != null) {
                            title = extracted.originalFileName.substringBeforeLast(".")
                        }
                    }
                    if (extracted != null) {
                        InlineNoticeBanner(
                            icon = Icons.Outlined.LibraryBooks,
                            message = "Extracted \"${extracted.originalFileName}\": ${extracted.pageCount} pages, ${extracted.chunks.size} indexed chunks (${extracted.extractedTextStatus})."
                        )

                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Resource Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Description") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeetSubject.entries.forEach { subj ->
                                FilterChip(
                                    selected = selectedSubject == subj,
                                    onClick = { selectedSubject = subj },
                                    label = { Text(subj.displayName) }
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ResourceType.entries) { rt ->
                                FilterChip(
                                    selected = selectedType == rt,
                                    onClick = { selectedType = rt },
                                    label = { Text(rt.label) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = chapter,
                                onValueChange = { chapter = it },
                                label = { Text("Chapter") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = topic,
                                onValueChange = { topic = it },
                                label = { Text("Topic") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = academicYear,
                                onValueChange = { academicYear = it },
                                label = { Text("Academic Year") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = version,
                                onValueChange = { version = it },
                                label = { Text("Version") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Allow Student Offline Viewing", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = downloadAllowed, onCheckedChange = { downloadAllowed = it })
                        }

                        Text("Extracted Preview", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = extracted.previewText.take(400),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    adminViewModel.saveReviewedSharedResource(
                                        title = title.ifBlank { extracted.originalFileName.substringBeforeLast(".") },
                                        description = description,
                                        subject = selectedSubject.displayName,
                                        chapter = chapter,
                                        topic = topic,
                                        resourceType = selectedType.name,
                                        academicYear = academicYear,
                                        version = version,
                                        downloadAllowed = downloadAllowed,
                                        publishImmediately = false
                                    )
                                    title = ""; description = ""; chapter = ""; topic = ""
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save Draft")
                            }
                            Button(
                                onClick = {
                                    adminViewModel.saveReviewedSharedResource(
                                        title = title.ifBlank { extracted.originalFileName.substringBeforeLast(".") },
                                        description = description,
                                        subject = selectedSubject.displayName,
                                        chapter = chapter,
                                        topic = topic,
                                        resourceType = selectedType.name,
                                        academicYear = academicYear,
                                        version = version,
                                        downloadAllowed = downloadAllowed,
                                        publishImmediately = true
                                    )
                                    title = ""; description = ""; chapter = ""; topic = ""
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_publish_resource_button")
                            ) {
                                Text("Publish Live")
                            }
                        }
                    }
                }
            }
        }

        item {
            NeetSectionHeader(title = "Shared Resources Library (${resources.size})")
        }

        if (resources.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.LibraryBooks,
                    title = "No shared resources uploaded yet",
                    message = "Upload NEET study notes, NCERT summaries, or question bank PDFs above."
                )
            }
        } else {
            items(resources, key = { it.id }) { res ->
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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SubjectChipBadge(res.subject)
                                StatusPill(res.publicationStatus)
                            }
                            IconButton(onClick = { adminViewModel.deleteSharedResource(res.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete resource", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Text(res.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${res.pageCount} pages • ${res.chunkCount} chunks • Text: ${res.extractedTextStatus}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (res.publicationStatus != "PUBLISHED") {
                                Button(onClick = { adminViewModel.setSharedResourceStatus(res.id, "PUBLISHED") }) {
                                    Text("Publish")
                                }
                            }
                            if (res.publicationStatus != "ARCHIVED") {
                                OutlinedButton(onClick = { adminViewModel.setSharedResourceStatus(res.id, "ARCHIVED") }) {
                                    Text("Archive")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
