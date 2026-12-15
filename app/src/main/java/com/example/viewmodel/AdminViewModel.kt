package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.document.DocumentProcessingResult
import com.example.firebase.friendlyErrorMessage
import com.example.model.AiUsageLog
import com.example.model.Announcement
import com.example.model.OfficialSyllabus
import com.example.model.SharedResource
import com.example.model.StudentProfile
import com.example.model.SyllabusChapter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class PdfUploadProgressState(
    val processing: Boolean = false,
    val stage: String = "",
    val processedPages: Int = 0,
    val totalPages: Int = 0,
    val result: DocumentProcessingResult? = null,
    val duplicateWarning: String? = null,
    val error: String? = null
)

class AdminViewModel(
    private val deps: AppDependencies
) : ViewModel() {

    private val _officialSyllabi = MutableStateFlow<List<OfficialSyllabus>>(emptyList())
    val officialSyllabi: StateFlow<List<OfficialSyllabus>> = _officialSyllabi.asStateFlow()

    private val _sharedResources = MutableStateFlow<List<SharedResource>>(emptyList())
    val sharedResources: StateFlow<List<SharedResource>> = _sharedResources.asStateFlow()

    private val _students = MutableStateFlow<List<StudentProfile>>(emptyList())
    val students: StateFlow<List<StudentProfile>> = _students.asStateFlow()

    private val _aiUsageLogs = MutableStateFlow<List<AiUsageLog>>(emptyList())
    val aiUsageLogs: StateFlow<List<AiUsageLog>> = _aiUsageLogs.asStateFlow()

    private val _announcements = MutableStateFlow<List<Announcement>>(emptyList())
    val announcements: StateFlow<List<Announcement>> = _announcements.asStateFlow()

    private val _pdfUploadState = MutableStateFlow(PdfUploadProgressState())
    val pdfUploadState: StateFlow<PdfUploadProgressState> = _pdfUploadState.asStateFlow()

    private val _adminMessage = MutableStateFlow<StudentUiMessage?>(null)
    val adminMessage: StateFlow<StudentUiMessage?> = _adminMessage.asStateFlow()

    private val _loadingOverview = MutableStateFlow(false)
    val loadingOverview: StateFlow<Boolean> = _loadingOverview.asStateFlow()

    private var pdfProcessingJob: Job? = null

    init {
        observeAdminStreams()
        refreshStudentsAndTelemetry()
    }

    private fun observeAdminStreams() {
        viewModelScope.launch {
            deps.officialSyllabusRepository.syncAllOfficialSyllabiForAdmin()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    _adminMessage.value = StudentUiMessage(
                        friendlyErrorMessage(e, "Failed to sync official syllabi from Firestore."),
                        isError = true
                    )
                }
                .collect { _officialSyllabi.value = it }
        }
        viewModelScope.launch {
            deps.sharedResourcesRepository.syncAllResourcesForAdmin()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    _adminMessage.value = StudentUiMessage(
                        friendlyErrorMessage(e, "Failed to sync shared resources from Firestore."),
                        isError = true
                    )
                }
                .collect { _sharedResources.value = it }
        }
        viewModelScope.launch {
            deps.studentDataRepository.syncPublishedAnnouncements()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    _adminMessage.value = StudentUiMessage(
                        friendlyErrorMessage(e, "Failed to sync announcements from Firestore."),
                        isError = true
                    )
                }
                .collect { _announcements.value = it }
        }
    }

    fun clearMessage() {
        _adminMessage.value = null
    }

    fun refreshStudentsAndTelemetry() {
        viewModelScope.launch {
            _loadingOverview.value = true
            val studentsRes = deps.studentDataRepository.fetchAllStudentsForAdmin()
            studentsRes
                .onSuccess { _students.value = it }
                .onFailure {
                    _adminMessage.value = StudentUiMessage(
                        friendlyErrorMessage(it, "Could not load registered students."),
                        isError = true
                    )
                }
            val logsRes = deps.studentDataRepository.fetchAiUsageLogsForAdmin()
            logsRes
                .onSuccess { _aiUsageLogs.value = it }
                .onFailure {
                    if (studentsRes.isSuccess) {
                        _adminMessage.value = StudentUiMessage(
                            friendlyErrorMessage(it, "Could not load AI usage logs."),
                            isError = true
                        )
                    }
                }
            _loadingOverview.value = false
        }
    }

    // --- A. Official Syllabus Manager ---

    fun createOfficialSyllabus(
        title: String,
        academicYear: String,
        version: String,
        sourceDocName: String,
        chapters: List<SyllabusChapter>,
        publishImmediately: Boolean
    ) {
        viewModelScope.launch {
            if (chapters.isEmpty()) {
                _adminMessage.value = StudentUiMessage("Add at least one NEET chapter before saving.", true)
                return@launch
            }
            val res = deps.officialSyllabusRepository.createOfficialSyllabus(
                title = title,
                academicYear = academicYear,
                version = version,
                sourceDocumentName = sourceDocName,
                chapters = chapters,
                publishImmediately = publishImmediately
            )
            res.fold(
                onSuccess = {
                    _adminMessage.value = StudentUiMessage(
                        if (publishImmediately) "Official syllabus published ($version)." else "Official syllabus draft saved ($version)."
                    )
                },
                onFailure = {
                    _adminMessage.value = StudentUiMessage(friendlyErrorMessage(it, "Failed to save official syllabus."), true)
                }
            )
        }
    }

    fun parseOfficialSyllabusFromUri(
        uri: Uri,
        onChaptersParsed: (fileName: String, chapters: List<SyllabusChapter>) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val processed = deps.pdfProcessor.processDocumentUri(uri)
                val fullText = processed.chunks.joinToString("\n") { it.content }
                val chapters = deps.pdfProcessor.parseSyllabusTextToChapters(fullText)
                onChaptersParsed(processed.originalFileName, chapters)
                if (chapters.isEmpty()) {
                    _adminMessage.value = StudentUiMessage(
                        "File read (${processed.pageCount} pages), but no chapter headings were auto-detected. You can add chapters manually.",
                        true
                    )
                } else {
                    _adminMessage.value = StudentUiMessage("Parsed ${chapters.size} NEET chapters from ${processed.originalFileName}. Review before publishing.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _adminMessage.value = StudentUiMessage(e.message ?: "Failed to read syllabus file.", true)
            }
        }
    }

    fun updateOfficialSyllabus(
        syllabusId: String,
        title: String,
        academicYear: String,
        version: String,
        chapters: List<SyllabusChapter>,
        publicationStatus: String
    ) {
        viewModelScope.launch {
            if (chapters.isEmpty()) {
                _adminMessage.value = StudentUiMessage("Syllabus must contain at least one chapter.", true)
                return@launch
            }
            val res = deps.officialSyllabusRepository.updateOfficialSyllabus(
                syllabusId = syllabusId,
                title = title,
                academicYear = academicYear,
                version = version,
                chapters = chapters,
                publicationStatus = publicationStatus
            )
            res.fold(
                onSuccess = { _adminMessage.value = StudentUiMessage("Official syllabus updated ($version).") },
                onFailure = { _adminMessage.value = StudentUiMessage(friendlyErrorMessage(it, "Failed to update official syllabus."), true) }
            )
        }
    }

    fun setOfficialSyllabusStatus(syllabusId: String, status: String) {
        viewModelScope.launch {
            val res = deps.officialSyllabusRepository.setOfficialSyllabusStatus(syllabusId, status)
            res.fold(
                onSuccess = { _adminMessage.value = StudentUiMessage("Syllabus status updated to $status.") },
                onFailure = { _adminMessage.value = StudentUiMessage(friendlyErrorMessage(it, "Status update failed."), true) }
            )
        }
    }

    // --- B. Shared Study Resources Manager ---

    fun processResourceFileForReview(uri: Uri) {
        pdfProcessingJob?.cancel()
        pdfProcessingJob = viewModelScope.launch {
            _pdfUploadState.value = PdfUploadProgressState(
                processing = true,
                stage = "Starting local PDF processing..."
            )
            try {
                val processed = deps.pdfProcessor.processDocumentUri(uri) { done, total, stage ->
                    _pdfUploadState.value = _pdfUploadState.value.copy(
                        processing = true,
                        processedPages = done,
                        totalPages = total,
                        stage = stage
                    )
                }
                val duplicate = deps.sharedResourcesRepository.findDuplicateByHash(processed.contentHash)
                _pdfUploadState.value = PdfUploadProgressState(
                    processing = false,
                    stage = "Extraction complete — review before publishing",
                    processedPages = processed.pageCount,
                    totalPages = processed.pageCount,
                    result = processed,
                    duplicateWarning = duplicate?.let { "Duplicate file detected: already uploaded as \"${it.title}\" (v${it.version})." }
                )
            } catch (e: CancellationException) {
                _pdfUploadState.value = PdfUploadProgressState(error = "PDF processing cancelled.")
                throw e
            } catch (e: Exception) {
                _pdfUploadState.value = PdfUploadProgressState(
                    processing = false,
                    error = e.message ?: "PDF extraction failed."
                )
            }
        }
    }

    fun cancelPdfProcessing() {
        pdfProcessingJob?.cancel()
        _pdfUploadState.value = PdfUploadProgressState()
    }

    fun saveReviewedSharedResource(
        title: String,
        description: String,
        subject: String,
        chapter: String,
        topic: String,
        resourceType: String,
        academicYear: String,
        version: String,
        downloadAllowed: Boolean,
        publishImmediately: Boolean
    ) {
        val processed = _pdfUploadState.value.result ?: run {
            _adminMessage.value = StudentUiMessage("Please select and extract a PDF or text file first.", true)
            return
        }
        viewModelScope.launch {
            val res = deps.sharedResourcesRepository.createSharedResourceWithChunks(
                title = title,
                description = description,
                subject = subject,
                chapter = chapter,
                topic = topic,
                resourceType = resourceType,
                academicYear = academicYear,
                version = version,
                downloadAllowed = downloadAllowed,
                processed = processed,
                publishImmediately = publishImmediately
            )
            res.fold(
                onSuccess = {
                    _pdfUploadState.value = PdfUploadProgressState()
                    _adminMessage.value = StudentUiMessage(
                        "Resource saved with ${processed.chunks.size} indexed chunks (${if (publishImmediately) "PUBLISHED" else "DRAFT"})."
                    )
                },
                onFailure = {
                    _adminMessage.value = StudentUiMessage(friendlyErrorMessage(it, "Failed to save shared resource."), true)
                }
            )
        }
    }

    fun setSharedResourceStatus(resourceId: String, status: String) {
        viewModelScope.launch {
            val res = deps.sharedResourcesRepository.setResourcePublicationStatus(resourceId, status)
            res.fold(
                onSuccess = { _adminMessage.value = StudentUiMessage("Resource marked as $status.") },
                onFailure = { _adminMessage.value = StudentUiMessage(friendlyErrorMessage(it, "Failed to update status."), true) }
            )
        }
    }

    fun deleteSharedResource(resourceId: String) {
        viewModelScope.launch {
            val res = deps.sharedResourcesRepository.deleteSharedResource(resourceId)
            res.fold(
                onSuccess = { _adminMessage.value = StudentUiMessage("Shared resource and its indexed chunks deleted.") },
                onFailure = { _adminMessage.value = StudentUiMessage(friendlyErrorMessage(it, "Delete failed."), true) }
            )
        }
    }

    // --- C. Student Management ---

    fun toggleStudentStatus(student: StudentProfile) {
        val next = if (student.accountStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
        viewModelScope.launch {
            val res = deps.studentDataRepository.updateStudentAccountStatus(student.userId, next)
            res.fold(
                onSuccess = {
                    _adminMessage.value = StudentUiMessage("${student.displayName} is now $next.")
                    refreshStudentsAndTelemetry()
                },
                onFailure = { _adminMessage.value = StudentUiMessage(friendlyErrorMessage(it, "Could not update student status."), true) }
            )
        }
    }

    // --- E. Announcements ---

    fun publishAnnouncement(title: String, message: String, priority: String) {
        viewModelScope.launch {
            val res = deps.studentDataRepository.publishAnnouncement(title, message, priority)
            res.fold(
                onSuccess = { _adminMessage.value = StudentUiMessage("Announcement published to all students.") },
                onFailure = { _adminMessage.value = StudentUiMessage(friendlyErrorMessage(it, "Failed to publish announcement."), true) }
            )
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            deps.studentDataRepository.deleteAnnouncement(id)
        }
    }
}
