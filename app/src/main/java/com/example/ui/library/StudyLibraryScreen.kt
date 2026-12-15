package com.example.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.NavigateBefore
import androidx.compose.material.icons.outlined.NavigateNext
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.document.PdfDocumentProcessor
import com.example.model.NeetSubject
import com.example.model.ResourceChunk
import com.example.model.ResourceType
import com.example.model.SharedResource
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineNoticeBanner
import com.example.ui.components.NeetSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectChipBadge
import com.example.viewmodel.StudentViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyLibraryScreen(
    viewModel: StudentViewModel,
    pdfProcessor: PdfDocumentProcessor,
    onNavigateBack: () -> Unit,
    onPracticeFromResource: (SharedResource) -> Unit
) {
    val resources by viewModel.sharedResources.collectAsStateWithLifecycle()
    val recentIds by viewModel.recentResourceIds.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var subjectFilter by remember { mutableStateOf("All") }
    var typeFilter by remember { mutableStateOf<String?>(null) }
    var activeResource by remember { mutableStateOf<SharedResource?>(null) }

    val publishedResources = remember(resources) {
        resources.filter { it.publicationStatus == "PUBLISHED" }
    }

    val filteredResources = remember(publishedResources, searchQuery, subjectFilter, typeFilter) {
        publishedResources.filter { res ->
            val subjectOk = subjectFilter == "All" || res.subject.equals(subjectFilter, ignoreCase = true)
            val typeOk = typeFilter == null || res.resourceType == typeFilter
            val queryOk = searchQuery.isBlank() ||
                res.title.contains(searchQuery, ignoreCase = true) ||
                res.chapter.contains(searchQuery, ignoreCase = true) ||
                res.topic.contains(searchQuery, ignoreCase = true) ||
                res.description.contains(searchQuery, ignoreCase = true)
            subjectOk && typeOk && queryOk
        }
    }

    val recentResources = remember(publishedResources, recentIds) {
        recentIds.mapNotNull { id -> publishedResources.firstOrNull { it.id == id } }
    }

    if (activeResource != null) {
        val currentRes = activeResource!!
        ResourceReaderScreen(
            resource = currentRes,
            viewModel = viewModel,
            pdfProcessor = pdfProcessor,
            onClose = { activeResource = null },
            onPracticeFromLibrary = { onPracticeFromResource(currentRes) }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shared Study Library", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("library_back_button")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                InlineNoticeBanner(
                    icon = Icons.Outlined.Info,
                    message = "Admin-curated NEET study notes, books & question banks. Kept strictly separate from the Official Syllabus."
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by title, chapter, or topic...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All") + NeetSubject.allDisplayNames) { subj ->
                        FilterChip(
                            selected = subjectFilter == subj,
                            onClick = { subjectFilter = subj },
                            label = { Text(subj) }
                        )
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = typeFilter == null,
                            onClick = { typeFilter = null },
                            label = { Text("All Types") }
                        )
                    }
                    items(ResourceType.entries) { rt ->
                        FilterChip(
                            selected = typeFilter == rt.name,
                            onClick = { typeFilter = if (typeFilter == rt.name) null else rt.name },
                            label = { Text(rt.label) }
                        )
                    }
                }
            }

            if (recentResources.isNotEmpty() && searchQuery.isBlank()) {
                item {
                    NeetSectionHeader(title = "Recently Accessed")
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recentResources, key = { it.id }) { res ->
                            Card(
                                shape = MaterialTheme.shapes.small,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(200.dp)
                                    .clickable {
                                        viewModel.recordResourceOpened(res.id)
                                        activeResource = res
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    SubjectChipBadge(res.subject)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = res.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = res.chapter.ifBlank { "${res.pageCount} pages" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                NeetSectionHeader(title = "Resources (${filteredResources.size})")
            }

            if (filteredResources.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.LibraryBooks,
                        title = "No matching study resources",
                        message = if (publishedResources.isEmpty())
                            "Admin has not published shared NEET PDFs or study notes yet. Once published, they will appear here with indexed search and AI practice support."
                        else "Try clearing your subject, type, or search filter."
                    )
                }
            } else {
                items(filteredResources, key = { it.id }) { res ->
                    ResourceListCard(
                        resource = res,
                        onOpen = {
                            viewModel.recordResourceOpened(res.id)
                            activeResource = res
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ResourceListCard(
    resource: SharedResource,
    onOpen: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("resource_card_${resource.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SubjectChipBadge(resource.subject)
                    StatusPill(ResourceType.safeValueOf(resource.resourceType).label)
                }
                Icon(
                    imageVector = if (resource.fileType == "application/pdf") Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                    contentDescription = "Document",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = resource.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (resource.description.isNotBlank()) {
                Text(
                    text = resource.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (resource.chapter.isNotBlank()) {
                    Text(
                        text = "Chapter: ${resource.chapter}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${resource.pageCount} pages • ${resource.chunkCount} indexed sections",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResourceReaderScreen(
    resource: SharedResource,
    viewModel: StudentViewModel,
    pdfProcessor: PdfDocumentProcessor,
    onClose: () -> Unit,
    onPracticeFromLibrary: () -> Unit
) {
    val localPdfExists = remember(resource.storageLocation) {
        resource.storageLocation.isNotBlank() &&
            resource.fileType == "application/pdf" &&
            File(resource.storageLocation).exists()
    }

    var viewMode by remember { mutableStateOf(if (localPdfExists) "PDF" else "TEXT") }
    var currentPage by remember { mutableIntStateOf(0) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var chunks by remember { mutableStateOf<List<ResourceChunk>>(emptyList()) }
    var loadingChunks by remember { mutableStateOf(true) }
    var inDocQuery by remember { mutableStateOf("") }

    LaunchedEffect(resource.id) {
        loadingChunks = true
        chunks = viewModel.loadResourceChunks(resource.id)
        loadingChunks = false
    }

    LaunchedEffect(resource.storageLocation, currentPage, viewMode) {
        if (viewMode == "PDF" && localPdfExists) {
            renderedBitmap = pdfProcessor.renderPdfPageBitmap(resource.storageLocation, currentPage)
        }
    }

    val filteredChunks = remember(chunks, inDocQuery) {
        if (inDocQuery.isBlank()) chunks
        else chunks.filter { it.content.contains(inDocQuery, ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = resource.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("reader_close_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close reader")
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
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (localPdfExists) {
                        FilterChip(
                            selected = viewMode == "PDF",
                            onClick = { viewMode = "PDF" },
                            label = { Text("PDF Pages") }
                        )
                    }
                    FilterChip(
                        selected = viewMode == "TEXT",
                        onClick = { viewMode = "TEXT" },
                        label = { Text("Indexed Text (${chunks.size})") }
                    )
                }
                OutlinedButton(onClick = onPracticeFromLibrary) {
                    Text("Practice MCQs")
                }
            }

            if (viewMode == "PDF" && localPdfExists) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (currentPage > 0) currentPage-- },
                            enabled = currentPage > 0
                        ) {
                            Icon(Icons.Outlined.NavigateBefore, contentDescription = "Previous page")
                        }
                        Text(
                            text = "Page ${currentPage + 1} / ${resource.pageCount.coerceAtLeast(1)}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        IconButton(
                            onClick = { if (currentPage + 1 < resource.pageCount) currentPage++ },
                            enabled = currentPage + 1 < resource.pageCount
                        ) {
                            Icon(Icons.Outlined.NavigateNext, contentDescription = "Next page")
                        }
                    }
                    Row {
                        IconButton(onClick = { zoomScale = (zoomScale - 0.25f).coerceAtLeast(1f) }) {
                            Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out")
                        }
                        IconButton(onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(2.5f) }) {
                            Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in")
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = renderedBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF page ${currentPage + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale)
                        )
                    } else {
                        CircularProgressIndicator()
                    }
                }
            } else {
                OutlinedTextField(
                    value = inDocQuery,
                    onValueChange = { inDocQuery = it },
                    placeholder = { Text("Search inside extracted text...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search inside document") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                )

                if (loadingChunks) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (filteredChunks.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Outlined.Description,
                        title = "No matching indexed text",
                        message = if (chunks.isEmpty())
                            "This resource has no extracted text sections (it may be a scanned PDF)."
                        else "No indexed passage matched \"$inDocQuery\"."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredChunks, key = { it.id.ifBlank { "${it.pageNumber}_${it.chunkIndex}" } }) { chunk ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill("Page ${chunk.pageNumber} • Section ${chunk.chunkIndex + 1}")
                                    Text(
                                        text = chunk.content,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
