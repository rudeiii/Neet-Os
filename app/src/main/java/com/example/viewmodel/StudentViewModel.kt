package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.StudentAnalyticsEngine
import com.example.analytics.StudentAnalyticsSnapshot
import com.example.data.local.PersistedTimerState
import com.example.firebase.friendlyErrorMessage
import com.example.model.Announcement
import com.example.model.ChapterProgress
import com.example.model.DifficultyLevel
import com.example.model.NeetStandardSyllabusPreset
import com.example.model.NeetSubject
import com.example.model.NeetTestType
import com.example.model.OfficialSyllabus
import com.example.model.PersonalSyllabus
import com.example.model.PracticeAttempt
import com.example.model.PracticeQuestion
import com.example.model.ResourceChunk
import com.example.model.ScheduleMode
import com.example.model.ScheduleTaskItem
import com.example.model.SharedResource
import com.example.model.StudentProfile
import com.example.model.StudySchedule
import com.example.model.StudySession
import com.example.model.SyllabusChapter
import com.example.model.TestAttempt
import com.example.model.TimerMode
import com.example.timer.FocusTimerService
import com.example.ui.theme.ThemePreference
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class PracticeSessionState(
    val isLoading: Boolean = false,
    val statusText: String = "",
    val error: String? = null,
    val notice: String? = null,
    val questions: List<PracticeQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val submittedIndices: Set<Int> = emptySet(),
    val deepExplanations: Map<String, String> = emptyMap(),
    val loadingExplanationForId: String? = null,
    val sessionCompleted: Boolean = false,
    val startedAtMs: Long = 0L,
    val subject: NeetSubject = NeetSubject.BIOLOGY,
    val chapter: String = "",
    val topic: String = "",
    val difficulty: DifficultyLevel = DifficultyLevel.MEDIUM,
    val sourceResourceId: String = ""
)

data class ActiveMockTestState(
    val isGenerating: Boolean = false,
    val statusText: String = "",
    val error: String? = null,
    val inProgress: Boolean = false,
    val finished: Boolean = false,
    val testType: NeetTestType = NeetTestType.CHAPTER,
    val title: String = "",
    val subject: String = "Biology",
    val chapter: String = "",
    val positiveMarks: Double = 4.0,
    val negativeMarks: Double = 1.0,
    val configuredMinutes: Int = 20,
    val remainingSeconds: Int = 20 * 60,
    val questions: List<PracticeQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val answers: Map<Int, Int> = emptyMap(),
    val markedForReview: Set<Int> = emptySet(),
    val lastResult: TestAttempt? = null
)

data class FocusTimerDisplayState(
    val mode: TimerMode = TimerMode.POMODORO,
    val subject: NeetSubject = NeetSubject.BIOLOGY,
    val chapter: String = "",
    val targetDurationSeconds: Int = 25 * 60,
    val displaySeconds: Int = 25 * 60,
    val elapsedSeconds: Int = 0,
    val running: Boolean = false,
    val paused: Boolean = false
)

data class StudentUiMessage(
    val message: String,
    val isError: Boolean = false
)

data class PracticePrefill(
    val subject: NeetSubject,
    val chapter: String = "",
    val topic: String = "",
    val resourceId: String? = null
)

data class FirebaseConnectionUiState(
    val connected: Boolean = false,
    val testing: Boolean = false,
    val lastSyncError: String? = null,
    val diagnosticSummary: String? = null
)

class StudentViewModel(
    private val uid: String,
    private val deps: AppDependencies
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _uiMessage = MutableStateFlow<StudentUiMessage?>(null)
    val uiMessage: StateFlow<StudentUiMessage?> = _uiMessage.asStateFlow()

    private val _firebaseConnectionState = MutableStateFlow(FirebaseConnectionUiState())
    val firebaseConnectionState: StateFlow<FirebaseConnectionUiState> = _firebaseConnectionState.asStateFlow()

    private val syncJobs = mutableListOf<Job>()

    val themePreference: StateFlow<ThemePreference> = deps.preferencesRepository
        .observeThemePreference(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemePreference.LIGHT)

    val recentResourceIds: StateFlow<List<String>> = deps.preferencesRepository
        .observeRecentResourceIds(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Instant offline-first Room streams
    val profile: StateFlow<StudentProfile?> = deps.studentDataRepository
        .observeCachedProfile(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val officialSyllabi: StateFlow<List<OfficialSyllabus>> = deps.officialSyllabusRepository
        .observeCachedOfficialSyllabi()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val personalSyllabi: StateFlow<List<PersonalSyllabus>> = deps.officialSyllabusRepository
        .observeCachedPersonalSyllabi(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chapterProgress: StateFlow<List<ChapterProgress>> = deps.officialSyllabusRepository
        .observeCachedChapterProgress(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val schedules: StateFlow<List<StudySchedule>> = deps.studentDataRepository
        .observeCachedSchedules(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studySessions: StateFlow<List<StudySession>> = deps.studentDataRepository
        .observeCachedStudySessions(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val practiceAttempts: StateFlow<List<PracticeAttempt>> = deps.studentDataRepository
        .observeCachedPracticeAttempts(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val testAttempts: StateFlow<List<TestAttempt>> = deps.studentDataRepository
        .observeCachedTestAttempts(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sharedResources: StateFlow<List<SharedResource>> = deps.sharedResourcesRepository
        .observeCachedResources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _announcements = MutableStateFlow<List<Announcement>>(emptyList())
    val announcements: StateFlow<List<Announcement>> = _announcements.asStateFlow()

    // Active syllabus chapters derived from selected official or personal syllabus
    val activeSyllabusInfo: StateFlow<Triple<String, String, List<SyllabusChapter>>> = combine(
        profile,
        officialSyllabi,
        personalSyllabi
    ) { prof, officials, personals ->
        val publishedOfficials = officials.filter { it.publicationStatus == "PUBLISHED" }
        val selectedType = prof?.selectedSyllabusType ?: "OFFICIAL"
        val selectedId = prof?.selectedSyllabusId.orEmpty()

        if (selectedType == "PERSONAL" && selectedId.isNotBlank()) {
            val found = personals.firstOrNull { it.id == selectedId }
            if (found != null) {
                return@combine Triple(found.id, "${found.title} (Personal)", found.chapters)
            }
        }
        val official = publishedOfficials.firstOrNull { it.id == selectedId }
            ?: publishedOfficials.firstOrNull()
        if (official != null) {
            Triple(official.id, "${official.title} • ${official.version}", official.chapters)
        } else {
            val fallbackPersonal = personals.firstOrNull()
            if (fallbackPersonal != null) {
                Triple(fallbackPersonal.id, "${fallbackPersonal.title} (Personal)", fallbackPersonal.chapters)
            } else {
                Triple("", "No Syllabus Selected", emptyList())
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), Triple("", "No Syllabus Selected", emptyList()))

    // Real-time local analytics (zero Gemini calls)
    val analytics: StateFlow<StudentAnalyticsSnapshot> = combine(
        activeSyllabusInfo,
        chapterProgress,
        studySessions,
        practiceAttempts,
        testAttempts,
        schedules
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val sylInfo = args[0] as Triple<String, String, List<SyllabusChapter>>
        @Suppress("UNCHECKED_CAST")
        val prog = args[1] as List<ChapterProgress>
        @Suppress("UNCHECKED_CAST")
        val sess = args[2] as List<StudySession>
        @Suppress("UNCHECKED_CAST")
        val prac = args[3] as List<PracticeAttempt>
        @Suppress("UNCHECKED_CAST")
        val tests = args[4] as List<TestAttempt>
        @Suppress("UNCHECKED_CAST")
        val scheds = args[5] as List<StudySchedule>
        StudentAnalyticsEngine.compute(sylInfo.third, prog, sess, prac, tests, scheds)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        StudentAnalyticsEngine.compute(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    )

    // AI Schedule Generation state
    private val _scheduleGenerating = MutableStateFlow(false)
    val scheduleGenerating: StateFlow<Boolean> = _scheduleGenerating.asStateFlow()

    private val _scheduleProgressMsg = MutableStateFlow("")
    val scheduleProgressMsg: StateFlow<String> = _scheduleProgressMsg.asStateFlow()

    private val _scheduleError = MutableStateFlow<String?>(null)
    val scheduleError: StateFlow<String?> = _scheduleError.asStateFlow()

    private var scheduleJob: Job? = null

    // Practice state
    private val _practiceState = MutableStateFlow(PracticeSessionState())
    val practiceState: StateFlow<PracticeSessionState> = _practiceState.asStateFlow()
    private var practiceJob: Job? = null

    private val _practicePrefill = MutableStateFlow<PracticePrefill?>(null)
    val practicePrefill: StateFlow<PracticePrefill?> = _practicePrefill.asStateFlow()

    // Mock Test state
    private val _mockTestState = MutableStateFlow(ActiveMockTestState())
    val mockTestState: StateFlow<ActiveMockTestState> = _mockTestState.asStateFlow()
    private var mockTestTimerJob: Job? = null

    // AI Insights state (optional on-demand)
    private val _aiInsightsLoading = MutableStateFlow(false)
    val aiInsightsLoading: StateFlow<Boolean> = _aiInsightsLoading.asStateFlow()
    private val _aiInsightsText = MutableStateFlow<String?>(null)
    val aiInsightsText: StateFlow<String?> = _aiInsightsText.asStateFlow()
    private val _aiInsightsError = MutableStateFlow<String?>(null)
    val aiInsightsError: StateFlow<String?> = _aiInsightsError.asStateFlow()

    // Focus Timer state
    private val _timerState = MutableStateFlow(FocusTimerDisplayState())
    val timerState: StateFlow<FocusTimerDisplayState> = _timerState.asStateFlow()
    private var focusTickerJob: Job? = null

    init {
        startBackgroundSync()
        restorePersistedTimer()
    }

    private fun markSyncConnected() {
        _firebaseConnectionState.update { st ->
            if (st.connected && st.lastSyncError == null) st
            else st.copy(connected = true, lastSyncError = null)
        }
    }

    private fun recordSyncError(streamLabel: String, error: Throwable) {
        val msg = friendlyErrorMessage(error, "Firestore sync failed ($streamLabel).")
        _firebaseConnectionState.update {
            it.copy(connected = false, lastSyncError = "$streamLabel: $msg")
        }
    }

    fun retryFirebaseSync() {
        _firebaseConnectionState.update {
            it.copy(lastSyncError = null, diagnosticSummary = "Reconnecting Firestore listeners...")
        }
        startBackgroundSync()
    }

    fun testFirebaseConnection() {
        viewModelScope.launch {
            _firebaseConnectionState.update {
                it.copy(testing = true, lastSyncError = null, diagnosticSummary = "Running live Firestore server read/write test...")
            }
            val result = deps.studentDataRepository.verifyFirestoreConnection()
            result.fold(
                onSuccess = { report ->
                    _firebaseConnectionState.update {
                        it.copy(
                            connected = true,
                            testing = false,
                            lastSyncError = null,
                            diagnosticSummary = report.summary
                        )
                    }
                    _uiMessage.value = StudentUiMessage(report.summary)
                },
                onFailure = { err ->
                    val friendly = friendlyErrorMessage(err, "Firestore connection test failed.")
                    _firebaseConnectionState.update {
                        it.copy(
                            connected = false,
                            testing = false,
                            lastSyncError = friendly,
                            diagnosticSummary = null
                        )
                    }
                    _uiMessage.value = StudentUiMessage(friendly, isError = true)
                }
            )
        }
    }

    private fun startBackgroundSync() {
        syncJobs.forEach { it.cancel() }
        syncJobs.clear()

        syncJobs += viewModelScope.launch {
            deps.preferencesRepository.setLastActiveUid(uid)
            _isAdmin.value = deps.studentDataRepository.verifyIsAdmin()
        }

        // Ensure a default student profile record exists on first login
        syncJobs += viewModelScope.launch {
            deps.studentDataRepository.syncProfile()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Profile", e)
                }
                .collect { synced ->
                    markSyncConnected()
                    if (synced == null) {
                        val user = Firebase.auth.currentUser
                        val createRes = deps.studentDataRepository.ensureOrUpdateProfile(
                            StudentProfile(
                                userId = uid,
                                displayName = user?.displayName?.ifBlank { "NEET Aspirant" } ?: "NEET Aspirant",
                                email = user?.email.orEmpty(),
                                targetExamDate = "2027-05-02",
                                dailyStudyHours = 8,
                                sleepTime = "23:00",
                                wakeUpTime = "06:00",
                                coachingHours = 4,
                                breakMinutes = 15,
                                preferredSubject = "Balanced",
                                selectedSyllabusType = "OFFICIAL",
                                accountStatus = "ACTIVE",
                                onboardingCompleted = false
                            )
                        )
                        createRes.onFailure { recordSyncError("Profile Setup", it) }
                    }
                }
        }

        syncJobs += viewModelScope.launch {
            deps.officialSyllabusRepository.syncPublishedOfficialSyllabi()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Official Syllabus", e)
                }
                .collect { markSyncConnected() }
        }
        syncJobs += viewModelScope.launch {
            deps.officialSyllabusRepository.syncPersonalSyllabi()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Personal Syllabus", e)
                }
                .collect { markSyncConnected() }
        }
        syncJobs += viewModelScope.launch {
            deps.officialSyllabusRepository.syncChapterProgress()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Chapter Progress", e)
                }
                .collect { markSyncConnected() }
        }
        syncJobs += viewModelScope.launch {
            deps.studentDataRepository.syncSchedules()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Schedules", e)
                }
                .collect { markSyncConnected() }
        }
        syncJobs += viewModelScope.launch {
            deps.studentDataRepository.syncStudySessions()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Focus Sessions", e)
                }
                .collect { markSyncConnected() }
        }
        syncJobs += viewModelScope.launch {
            deps.studentDataRepository.syncPracticeAttempts()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Practice Attempts", e)
                }
                .collect { markSyncConnected() }
        }
        syncJobs += viewModelScope.launch {
            deps.studentDataRepository.syncTestAttempts()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Test Attempts", e)
                }
                .collect { markSyncConnected() }
        }
        syncJobs += viewModelScope.launch {
            deps.sharedResourcesRepository.syncPublishedResources()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Study Resources", e)
                }
                .collect { markSyncConnected() }
        }
        syncJobs += viewModelScope.launch {
            deps.studentDataRepository.syncPublishedAnnouncements()
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    recordSyncError("Announcements", e)
                }
                .collect {
                    markSyncConnected()
                    _announcements.value = it
                }
        }
    }

    fun clearMessage() {
        _uiMessage.value = null
    }

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            deps.preferencesRepository.setThemePreference(uid, preference)
        }
    }

    // --- Profile & Onboarding ---

    fun saveStudentProfile(updated: StudentProfile) {
        viewModelScope.launch {
            val res = deps.studentDataRepository.ensureOrUpdateProfile(updated.copy(onboardingCompleted = true))
            if (res.isSuccess) {
                _uiMessage.value = StudentUiMessage("Profile & study preferences saved.")
            } else {
                _uiMessage.value = StudentUiMessage(
                    friendlyErrorMessage(res.exceptionOrNull()!!, "Could not sync profile right now. Saved locally."),
                    isError = true
                )
            }
        }
    }

    fun completeQuickOnboarding(
        targetExamDate: String,
        dailyStudyHours: Int,
        coachingHours: Int,
        preferredSubject: String,
        loadStandardSyllabusIfEmpty: Boolean
    ) {
        viewModelScope.launch {
            val current = profile.value ?: StudentProfile(userId = uid)
            val updated = current.copy(
                targetExamDate = targetExamDate.trim().ifBlank { "2027-05-02" },
                dailyStudyHours = dailyStudyHours.coerceIn(1, 18),
                coachingHours = coachingHours.coerceIn(0, 14),
                preferredSubject = preferredSubject,
                onboardingCompleted = true
            )
            val res = deps.studentDataRepository.ensureOrUpdateProfile(updated)
            if (loadStandardSyllabusIfEmpty && activeSyllabusInfo.value.third.isEmpty()) {
                val sylRes = deps.officialSyllabusRepository.createPersonalSyllabus(
                    title = "My NEET UG Standard Syllabus",
                    academicYear = NeetStandardSyllabusPreset.DEFAULT_ACADEMIC_YEAR,
                    chapters = NeetStandardSyllabusPreset.buildChapters()
                )
                if (sylRes.isSuccess) {
                    val newId = sylRes.getOrThrow()
                    deps.studentDataRepository.ensureOrUpdateProfile(
                        updated.copy(selectedSyllabusId = newId, selectedSyllabusType = "PERSONAL")
                    )
                    _uiMessage.value = StudentUiMessage("Setup complete! Standard 72-chapter NEET UG syllabus loaded.")
                    return@launch
                }
            }
            if (res.isSuccess) {
                _uiMessage.value = StudentUiMessage("NEET study setup complete!")
            } else {
                _uiMessage.value = StudentUiMessage("Setup saved locally. Will sync when online.")
            }
        }
    }

    fun loadStandardNeetPersonalSyllabus() {
        viewModelScope.launch {
            val chapters = NeetStandardSyllabusPreset.buildChapters()
            val res = deps.officialSyllabusRepository.createPersonalSyllabus(
                title = "NEET UG Complete Syllabus (Personal)",
                academicYear = NeetStandardSyllabusPreset.DEFAULT_ACADEMIC_YEAR,
                chapters = chapters
            )
            if (res.isSuccess) {
                val newId = res.getOrThrow()
                selectSyllabus(newId, "PERSONAL")
                _uiMessage.value = StudentUiMessage("Loaded ${chapters.size} standard NTA NEET UG chapters into your personal syllabus.")
            } else {
                _uiMessage.value = StudentUiMessage(
                    friendlyErrorMessage(res.exceptionOrNull()!!, "Failed to load standard NEET syllabus."),
                    true
                )
            }
        }
    }

    // --- Syllabus & Progress ---

    fun selectSyllabus(syllabusId: String, type: String) {
        val current = profile.value ?: StudentProfile(userId = uid)
        saveStudentProfile(current.copy(selectedSyllabusId = syllabusId, selectedSyllabusType = type))
    }

    fun toggleChapterCompleted(syllabusId: String, chapter: SyllabusChapter, current: ChapterProgress?) {
        val nextCompleted = !(current?.completed ?: false)
        viewModelScope.launch {
            deps.officialSyllabusRepository.upsertChapterProgress(
                syllabusId = syllabusId.ifBlank { "default" },
                chapterId = chapter.id.ifBlank { chapter.chapterName },
                subject = chapter.subject,
                chapterName = chapter.chapterName,
                completed = nextCompleted,
                revisionCount = current?.revisionCount ?: 0,
                confidenceLevel = current?.confidenceLevel ?: "MODERATE",
                accuracyPercent = current?.accuracyPercent ?: 0.0
            )
            syncSummaryCountersAsync()
        }
    }

    fun incrementChapterRevision(syllabusId: String, chapter: SyllabusChapter, current: ChapterProgress?) {
        viewModelScope.launch {
            deps.officialSyllabusRepository.upsertChapterProgress(
                syllabusId = syllabusId.ifBlank { "default" },
                chapterId = chapter.id.ifBlank { chapter.chapterName },
                subject = chapter.subject,
                chapterName = chapter.chapterName,
                completed = current?.completed ?: true,
                revisionCount = (current?.revisionCount ?: 0) + 1,
                confidenceLevel = current?.confidenceLevel ?: "MODERATE",
                accuracyPercent = current?.accuracyPercent ?: 0.0
            )
        }
    }

    fun updateChapterConfidence(syllabusId: String, chapter: SyllabusChapter, current: ChapterProgress?, confidence: String) {
        viewModelScope.launch {
            deps.officialSyllabusRepository.upsertChapterProgress(
                syllabusId = syllabusId.ifBlank { "default" },
                chapterId = chapter.id.ifBlank { chapter.chapterName },
                subject = chapter.subject,
                chapterName = chapter.chapterName,
                completed = current?.completed ?: false,
                revisionCount = current?.revisionCount ?: 0,
                confidenceLevel = confidence,
                accuracyPercent = current?.accuracyPercent ?: 0.0
            )
        }
    }

    fun createPersonalSyllabus(title: String, academicYear: String, chapters: List<SyllabusChapter>) {
        viewModelScope.launch {
            if (chapters.isEmpty()) {
                _uiMessage.value = StudentUiMessage("Add at least one chapter to create a personal syllabus.", true)
                return@launch
            }
            val res = deps.officialSyllabusRepository.createPersonalSyllabus(title, academicYear, chapters)
            if (res.isSuccess) {
                val newId = res.getOrThrow()
                selectSyllabus(newId, "PERSONAL")
                _uiMessage.value = StudentUiMessage("Personal syllabus created and selected.")
            } else {
                _uiMessage.value = StudentUiMessage(
                    friendlyErrorMessage(res.exceptionOrNull()!!, "Failed to create personal syllabus."),
                    true
                )
            }
        }
    }

    fun importPersonalSyllabusFromUri(uri: Uri, title: String) {
        viewModelScope.launch {
            try {
                val processed = deps.pdfProcessor.processDocumentUri(uri)
                val fullText = processed.chunks.joinToString("\n") { it.content }
                val chapters = deps.pdfProcessor.parseSyllabusTextToChapters(fullText)
                if (chapters.isEmpty()) {
                    _uiMessage.value = StudentUiMessage(
                        "No chapters could be parsed from this document. Try adding chapters manually or uploading a text-based PDF/TXT.",
                        true
                    )
                    return@launch
                }
                createPersonalSyllabus(title.ifBlank { processed.originalFileName.substringBeforeLast(".") }, "2026-27", chapters)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiMessage.value = StudentUiMessage(e.message ?: "Failed to import syllabus file.", true)
            }
        }
    }

    // --- AI Planning Engine (All 4 Modes, Preserving Completed Progress) ---

    private fun isSuspendedAccount(): Boolean =
        profile.value?.accountStatus == "SUSPENDED" && !_isAdmin.value

    private fun syncSummaryCountersAsync() {
        viewModelScope.launch {
            val snap = analytics.value
            val avgAcc = if (snap.questionAccuracyPercent > 0.0 && snap.testAccuracyPercent > 0.0) {
                (snap.questionAccuracyPercent + snap.testAccuracyPercent) / 2.0
            } else {
                maxOf(snap.questionAccuracyPercent, snap.testAccuracyPercent)
            }
            deps.studentDataRepository.syncProfileActivityCounters(
                totalStudyMinutes = snap.totalStudyMinutes,
                completedChaptersCount = snap.completedChaptersCount,
                totalTestsTaken = testAttempts.value.size,
                averageAccuracy = avgAcc
            )
        }
    }

    fun generateAiSchedule(mode: ScheduleMode) {
        if (isSuspendedAccount()) {
            _scheduleError.value = "Your account is currently suspended. AI schedule generation is disabled."
            return
        }
        scheduleJob?.cancel()
        scheduleJob = viewModelScope.launch {
            _scheduleGenerating.value = true
            _scheduleError.value = null
            _scheduleProgressMsg.value = "Preparing compact NEET UG context..."

            val currentProfile = profile.value ?: StudentProfile(userId = uid)
            val (sylId, sylLabel, chapters) = activeSyllabusInfo.value

            if (chapters.isEmpty()) {
                _scheduleGenerating.value = false
                _scheduleError.value = "No published Official Syllabus or Personal Syllabus is available yet. Open the Syllabus tab to select or create your NEET UG syllabus first."
                return@launch
            }

            // Preserve already completed tasks from the active schedule of the same mode
            val previousSameMode = schedules.value.firstOrNull { it.mode == mode.name }
            val completedTasks = previousSameMode?.items?.filter { it.status == "COMPLETED" }.orEmpty()
            val missedCount = previousSameMode?.items?.count { it.status == "SKIPPED" } ?: 0

            val result = deps.scheduleAiService.generateSchedule(
                mode = mode,
                profile = currentProfile,
                syllabusTitle = sylLabel,
                syllabusVersion = sylLabel.substringAfter("• ", "v1"),
                syllabusChapters = chapters,
                progressList = chapterProgress.value,
                recentAccuracyPercent = analytics.value.questionAccuracyPercent,
                missedTasksCount = missedCount,
                preservedCompletedTasks = completedTasks,
                onStreamProgress = { msg -> _scheduleProgressMsg.value = msg }
            )

            result.fold(
                onSuccess = { validated ->
                    val newSchedule = StudySchedule(
                        userId = uid,
                        mode = mode.name,
                        title = validated.title,
                        summary = validated.summary,
                        syllabusId = sylId.ifBlank { "active_syllabus" },
                        syllabusVersion = sylLabel,
                        items = validated.items,
                        milestones = validated.milestones,
                        active = true
                    )
                    deps.studentDataRepository.saveNewSchedule(newSchedule)
                    _scheduleGenerating.value = false
                    _scheduleProgressMsg.value = ""
                    _uiMessage.value = StudentUiMessage("${mode.label} AI schedule generated and saved.")
                },
                onFailure = { err ->
                    _scheduleGenerating.value = false
                    _scheduleProgressMsg.value = ""
                    _scheduleError.value = err.message ?: "Failed to generate schedule."
                }
            )
        }
    }

    fun cancelScheduleGeneration() {
        scheduleJob?.cancel()
        _scheduleGenerating.value = false
        _scheduleProgressMsg.value = ""
    }

    fun updateScheduleTaskStatus(schedule: StudySchedule, taskId: String, newStatus: String) {
        val updatedItems = schedule.items.map { item ->
            if (item.id == taskId) item.copy(status = newStatus) else item
        }
        viewModelScope.launch {
            deps.studentDataRepository.updateScheduleItemsLocallyAndCloud(schedule, updatedItems)
        }
    }

    fun rescheduleTaskSlot(schedule: StudySchedule, taskId: String, newTimeSlot: String) {
        val updatedItems = schedule.items.map { item ->
            if (item.id == taskId) item.copy(timeSlot = newTimeSlot, status = "RESCHEDULED") else item
        }
        viewModelScope.launch {
            deps.studentDataRepository.updateScheduleItemsLocallyAndCloud(schedule, updatedItems)
        }
    }

    fun addPersonalTaskToSchedule(
        mode: ScheduleMode,
        schedule: StudySchedule?,
        subject: String,
        chapter: String,
        timeSlot: String,
        durationMinutes: Int,
        description: String
    ) {
        val newTask = ScheduleTaskItem(
            id = "ptask_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            timeSlot = timeSlot.ifBlank { "Flexible" },
            periodLabel = if (mode == ScheduleMode.DAILY) "Personal Task" else mode.label,
            subject = subject,
            chapter = chapter.trim(),
            activityType = "LEARNING",
            description = description.trim(),
            durationMinutes = durationMinutes.coerceIn(10, 240),
            priority = "MEDIUM",
            status = "PENDING",
            personalTask = true
        )
        viewModelScope.launch {
            if (schedule != null) {
                deps.studentDataRepository.updateScheduleItemsLocallyAndCloud(schedule, schedule.items + newTask)
                _uiMessage.value = StudentUiMessage("Personal task added locally without extra AI call.")
            } else {
                val (sylId, sylLabel, _) = activeSyllabusInfo.value
                val manualSchedule = StudySchedule(
                    userId = uid,
                    mode = mode.name,
                    title = "My ${mode.label} Study Plan",
                    summary = "Manual study plan created locally. You can add more tasks or generate an AI plan anytime.",
                    syllabusId = sylId.ifBlank { "manual_plan" },
                    syllabusVersion = sylLabel.ifBlank { "Manual" },
                    items = listOf(newTask),
                    milestones = emptyList(),
                    active = true
                )
                deps.studentDataRepository.saveNewSchedule(manualSchedule)
                _uiMessage.value = StudentUiMessage("Created manual ${mode.label} plan with your task.")
            }
        }
    }

    fun deleteTaskFromSchedule(schedule: StudySchedule, taskId: String) {
        val updatedItems = schedule.items.filterNot { it.id == taskId }
        viewModelScope.launch {
            deps.studentDataRepository.updateScheduleItemsLocallyAndCloud(schedule, updatedItems)
            _uiMessage.value = StudentUiMessage("Task removed from schedule.")
        }
    }

    fun preselectPractice(
        subject: NeetSubject,
        chapter: String = "",
        topic: String = "",
        resourceId: String? = null
    ) {
        if (_practiceState.value.questions.isNotEmpty() && _practiceState.value.sessionCompleted) {
            _practiceState.value = PracticeSessionState()
        }
        _practicePrefill.value = PracticePrefill(subject, chapter, topic, resourceId)
    }

    fun consumePracticePrefill() {
        _practicePrefill.value = null
    }

    fun cancelPracticeGeneration() {
        practiceJob?.cancel()
        _practiceState.update { it.copy(isLoading = false, statusText = "") }
    }

    // --- AI Practice Question Generation (Syllabus & Resource-Grounded) ---

    fun startPracticeGeneration(
        subject: NeetSubject,
        chapter: String,
        topic: String,
        difficulty: DifficultyLevel,
        count: Int,
        selectedResourceIds: List<String>,
        forceRefresh: Boolean = false
    ) {
        if (isSuspendedAccount()) {
            _practiceState.update { it.copy(error = "Your account is currently suspended. AI practice generation is disabled.") }
            return
        }
        practiceJob?.cancel()
        practiceJob = viewModelScope.launch {
            _practiceState.value = PracticeSessionState(
                isLoading = true,
                statusText = if (selectedResourceIds.isNotEmpty()) "Retrieving relevant resource chunks..." else "Generating NEET UG questions...",
                subject = subject,
                chapter = chapter,
                topic = topic,
                difficulty = difficulty,
                sourceResourceId = selectedResourceIds.firstOrNull().orEmpty()
            )

            val chunks = if (selectedResourceIds.isNotEmpty()) {
                deps.sharedResourcesRepository.retrieveRelevantChunks(
                    resourceIds = selectedResourceIds,
                    chapter = chapter,
                    topic = topic,
                    maxChunks = 5
                )
            } else emptyList()

            val result = deps.questionAiService.generateQuestions(
                subject = subject,
                chapter = chapter.ifBlank { "${subject.displayName} Core Concepts" },
                topic = topic,
                difficulty = difficulty,
                count = count,
                sourceResourceId = selectedResourceIds.firstOrNull().orEmpty(),
                retrievedChunks = chunks,
                forceRefresh = forceRefresh,
                onProgress = { msg -> _practiceState.update { it.copy(statusText = msg) } }
            )

            result.fold(
                onSuccess = { batch ->
                    if (batch.insufficientSourceInfo && batch.questions.isEmpty()) {
                        _practiceState.update {
                            it.copy(isLoading = false, error = batch.notice, statusText = "")
                        }
                    } else {
                        _practiceState.update {
                            it.copy(
                                isLoading = false,
                                statusText = "",
                                notice = batch.notice.ifBlank { null },
                                questions = batch.questions,
                                currentIndex = 0,
                                selectedAnswers = emptyMap(),
                                submittedIndices = emptySet(),
                                sessionCompleted = false,
                                startedAtMs = System.currentTimeMillis()
                            )
                        }
                    }
                },
                onFailure = { err ->
                    _practiceState.update {
                        it.copy(isLoading = false, statusText = "", error = err.message ?: "Failed to generate questions.")
                    }
                }
            )
        }
    }

    fun selectPracticeAnswer(questionIndex: Int, optionIndex: Int) {
        _practiceState.update { st ->
            if (questionIndex in st.submittedIndices) st
            else st.copy(
                selectedAnswers = st.selectedAnswers + (questionIndex to optionIndex),
                submittedIndices = st.submittedIndices + questionIndex
            )
        }
    }

    fun movePracticeQuestion(index: Int) {
        _practiceState.update { st ->
            if (index in st.questions.indices) st.copy(currentIndex = index) else st
        }
    }

    fun requestDeepExplanation(question: PracticeQuestion) {
        viewModelScope.launch {
            _practiceState.update { it.copy(loadingExplanationForId = question.id) }
            val res = deps.questionAiService.generateDeepExplanation(question)
            res.fold(
                onSuccess = { text ->
                    _practiceState.update { st ->
                        st.copy(
                            loadingExplanationForId = null,
                            deepExplanations = st.deepExplanations + (question.id to text)
                        )
                    }
                },
                onFailure = { err ->
                    _practiceState.update { it.copy(loadingExplanationForId = null) }
                    _uiMessage.value = StudentUiMessage(err.message ?: "Could not load deeper explanation.", true)
                }
            )
        }
    }

    fun completePracticeSession() {
        val st = _practiceState.value
        if (st.questions.isEmpty() || st.sessionCompleted) return
        val total = st.questions.size
        var correct = 0
        var incorrect = 0
        val weakTopics = mutableListOf<String>()

        st.questions.forEachIndexed { idx, q ->
            val ans = st.selectedAnswers[idx]
            if (ans == q.correctOptionIndex) {
                correct++
            } else {
                incorrect++
                weakTopics.add(q.topic.ifBlank { q.chapter })
            }
        }
        val accuracy = if (total > 0) (correct * 100.0 / total) else 0.0
        val durationSec = ((System.currentTimeMillis() - st.startedAtMs) / 1000L).toInt().coerceAtLeast(1)

        _practiceState.update { it.copy(sessionCompleted = true) }

        viewModelScope.launch {
            deps.studentDataRepository.recordPracticeAttempt(
                PracticeAttempt(
                    userId = uid,
                    subject = st.subject.displayName,
                    chapter = st.chapter.ifBlank { "${st.subject.displayName} Practice" },
                    topic = st.topic,
                    difficulty = st.difficulty.name,
                    sourceResourceId = st.sourceResourceId,
                    totalQuestions = total,
                    correctCount = correct,
                    incorrectCount = incorrect,
                    accuracyPercent = accuracy,
                    durationSeconds = durationSec,
                    weakTopics = weakTopics.distinct().take(10)
                )
            )
            syncSummaryCountersAsync()
            _uiMessage.value = StudentUiMessage("Practice session saved (${"%.0f".format(accuracy)}% accuracy).")
        }
    }

    fun resetPracticeSession() {
        _practiceState.value = PracticeSessionState()
    }

    // --- Test & Mock Test System ---

    fun startMockTest(
        testType: NeetTestType,
        subject: NeetSubject?,
        chapter: String,
        questionCount: Int,
        durationMinutes: Int,
        positiveMarks: Double,
        negativeMarks: Double
    ) {
        if (isSuspendedAccount()) {
            _mockTestState.update { it.copy(error = "Your account is currently suspended. Test generation is disabled.") }
            return
        }
        viewModelScope.launch {
            val boundedCount = questionCount.coerceIn(5, 15)
            val title = when (testType) {
                NeetTestType.FULL_MOCK -> "Full NEET UG Mock Test"
                NeetTestType.MIXED -> "NEET Mixed PCB Test"
                NeetTestType.WEEKLY -> "Weekly NEET Evaluation"
                NeetTestType.SUBJECT -> "${subject?.displayName ?: "Biology"} Subject Test"
                NeetTestType.CHAPTER -> "${chapter.ifBlank { subject?.displayName ?: "NEET" }} Chapter Test"
                NeetTestType.TOPIC -> "${chapter.ifBlank { "Topic" }} Focused Test"
            }

            _mockTestState.value = ActiveMockTestState(
                isGenerating = true,
                statusText = "Preparing $boundedCount NEET UG test questions...",
                testType = testType,
                title = title,
                subject = subject?.displayName ?: "Mixed",
                chapter = chapter,
                positiveMarks = positiveMarks,
                negativeMarks = negativeMarks,
                configuredMinutes = durationMinutes,
                remainingSeconds = durationMinutes * 60
            )

            val isMultiSubject = testType == NeetTestType.FULL_MOCK || testType == NeetTestType.MIXED
            val targetSubject = if (isMultiSubject) null else (subject ?: NeetSubject.BIOLOGY)
            val res = deps.questionAiService.generateQuestions(
                subject = targetSubject,
                chapter = chapter.ifBlank {
                    if (isMultiSubject)
                        "Mixed NEET UG High-Yield Chapters (Physics, Chemistry, Biology)"
                    else "${targetSubject!!.displayName} High-Yield NEET Chapters"
                },
                topic = if (testType == NeetTestType.FULL_MOCK) "Balanced NEET UG Exam Pattern" else "",
                difficulty = DifficultyLevel.MEDIUM,
                count = boundedCount,
                forceRefresh = true,
                onProgress = { msg -> _mockTestState.update { it.copy(statusText = msg) } }
            )

            res.fold(
                onSuccess = { batch ->
                    _mockTestState.update {
                        it.copy(
                            isGenerating = false,
                            statusText = "",
                            inProgress = true,
                            finished = false,
                            questions = batch.questions,
                            currentIndex = 0,
                            answers = emptyMap(),
                            markedForReview = emptySet(),
                            remainingSeconds = durationMinutes * 60
                        )
                    }
                    startMockTestCountdown()
                },
                onFailure = { err ->
                    _mockTestState.update {
                        it.copy(isGenerating = false, statusText = "", error = err.message ?: "Failed to create test.")
                    }
                }
            )
        }
    }

    private fun startMockTestCountdown() {
        mockTestTimerJob?.cancel()
        mockTestTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val st = _mockTestState.value
                if (!st.inProgress || st.finished) break
                if (st.remainingSeconds <= 1) {
                    submitMockTest()
                    break
                } else {
                    _mockTestState.update { it.copy(remainingSeconds = it.remainingSeconds - 1) }
                }
            }
        }
    }

    fun selectMockTestAnswer(index: Int, option: Int) {
        _mockTestState.update { it.copy(answers = it.answers + (index to option)) }
    }

    fun clearMockTestAnswer(index: Int) {
        _mockTestState.update { it.copy(answers = it.answers - index) }
    }

    fun toggleMarkForReview(index: Int) {
        _mockTestState.update { st ->
            val updated = if (index in st.markedForReview) st.markedForReview - index else st.markedForReview + index
            st.copy(markedForReview = updated)
        }
    }

    fun jumpMockTestQuestion(index: Int) {
        _mockTestState.update { st ->
            if (index in st.questions.indices) st.copy(currentIndex = index) else st
        }
    }

    fun submitMockTest() {
        mockTestTimerJob?.cancel()
        val st = _mockTestState.value
        if (!st.inProgress || st.finished) return

        var correct = 0
        var incorrect = 0
        var unattempted = 0
        val subjectScore = mutableMapOf<String, Double>()
        val weakTopics = mutableListOf<String>()

        st.questions.forEachIndexed { idx, q ->
            val chosen = st.answers[idx]
            when {
                chosen == null -> unattempted++
                chosen == q.correctOptionIndex -> {
                    correct++
                    subjectScore[q.subject] = (subjectScore[q.subject] ?: 0.0) + st.positiveMarks
                }
                else -> {
                    incorrect++
                    subjectScore[q.subject] = (subjectScore[q.subject] ?: 0.0) - st.negativeMarks
                    weakTopics.add(q.topic.ifBlank { q.chapter })
                }
            }
        }

        val marks = (correct * st.positiveMarks) - (incorrect * st.negativeMarks)
        val maxMarks = st.questions.size * st.positiveMarks
        val attempted = correct + incorrect
        val accuracy = if (attempted > 0) (correct * 100.0 / attempted) else 0.0
        val spentSec = (st.configuredMinutes * 60 - st.remainingSeconds).coerceAtLeast(1)

        val attempt = TestAttempt(
            userId = uid,
            testType = st.testType.name,
            title = st.title,
            subject = st.subject,
            chapter = st.chapter,
            totalQuestions = st.questions.size,
            correctCount = correct,
            incorrectCount = incorrect,
            unattemptedCount = unattempted,
            marksObtained = marks,
            maxMarks = maxMarks,
            positiveMarks = st.positiveMarks,
            negativeMarks = st.negativeMarks,
            accuracyPercent = accuracy,
            durationSeconds = spentSec,
            configuredMinutes = st.configuredMinutes,
            subjectBreakdown = subjectScore,
            weakTopics = weakTopics.distinct().take(12)
        )

        _mockTestState.update { it.copy(inProgress = false, finished = true, lastResult = attempt) }

        viewModelScope.launch {
            deps.studentDataRepository.recordTestAttempt(attempt)
            syncSummaryCountersAsync()
        }
    }

    fun resetMockTest() {
        mockTestTimerJob?.cancel()
        _mockTestState.value = ActiveMockTestState()
    }

    // --- Study Library Helpers ---

    fun recordResourceOpened(resourceId: String) {
        viewModelScope.launch {
            deps.preferencesRepository.recordRecentResource(uid, resourceId)
        }
    }

    suspend fun loadResourceChunks(resourceId: String): List<ResourceChunk> =
        deps.sharedResourcesRepository.getChunksForResource(resourceId, forAdmin = false)

    // --- Optional AI Insights ---

    fun generateOptionalAiInsights() {
        if (isSuspendedAccount()) {
            _aiInsightsError.value = "Your account is currently suspended. AI insights are disabled."
            return
        }
        viewModelScope.launch {
            _aiInsightsLoading.value = true
            _aiInsightsError.value = null
            val summary = StudentAnalyticsEngine.toPromptSummary(
                analytics.value,
                profile.value?.targetExamDate ?: "2027-05-02"
            )
            val res = deps.questionAiService.generatePerformanceInsights(summary)
            res.fold(
                onSuccess = {
                    _aiInsightsText.value = it
                    _aiInsightsLoading.value = false
                },
                onFailure = {
                    _aiInsightsError.value = it.message ?: "Unable to generate AI insights right now."
                    _aiInsightsLoading.value = false
                }
            )
        }
    }

    // --- Focus Timer (Background-safe via DataStore + Foreground Service) ---

    private fun restorePersistedTimer() {
        viewModelScope.launch {
            val saved = deps.preferencesRepository.observeTimerState(uid).first()
            val mode = TimerMode.safeValueOf(saved.mode)
            val subject = NeetSubject.fromName(saved.subject)
            if (saved.running && saved.startedAtEpochMs > 0L) {
                val now = System.currentTimeMillis()
                val totalElapsed = saved.accumulatedSeconds + ((now - saved.startedAtEpochMs) / 1000L).toInt().coerceAtLeast(0)
                if (mode != TimerMode.STOPWATCH && totalElapsed >= saved.targetDurationSeconds) {
                    // Finished while app was closed -> log session!
                    val mins = (saved.targetDurationSeconds / 60).coerceAtLeast(1)
                    deps.studentDataRepository.recordStudySession(mode.name, subject.displayName, saved.chapter, mins)
                    syncSummaryCountersAsync()
                    deps.preferencesRepository.saveTimerState(uid, PersistedTimerState(mode = mode.name, subject = subject.displayName, chapter = saved.chapter, targetDurationSeconds = saved.targetDurationSeconds))
                    _timerState.value = FocusTimerDisplayState(mode = mode, subject = subject, chapter = saved.chapter, targetDurationSeconds = saved.targetDurationSeconds, displaySeconds = saved.targetDurationSeconds)
                } else {
                    val display = if (mode == TimerMode.STOPWATCH) totalElapsed else (saved.targetDurationSeconds - totalElapsed).coerceAtLeast(0)
                    _timerState.value = FocusTimerDisplayState(
                        mode = mode,
                        subject = subject,
                        chapter = saved.chapter,
                        targetDurationSeconds = saved.targetDurationSeconds,
                        displaySeconds = display,
                        elapsedSeconds = totalElapsed,
                        running = true,
                        paused = false
                    )
                    launchTimerTicker(saved)
                }
            } else {
                val display = if (mode == TimerMode.STOPWATCH) saved.accumulatedSeconds else (saved.targetDurationSeconds - saved.accumulatedSeconds).coerceAtLeast(0)
                _timerState.value = FocusTimerDisplayState(
                    mode = mode,
                    subject = subject,
                    chapter = saved.chapter,
                    targetDurationSeconds = saved.targetDurationSeconds,
                    displaySeconds = display,
                    elapsedSeconds = saved.accumulatedSeconds,
                    running = false,
                    paused = saved.accumulatedSeconds > 0
                )
            }
        }
    }

    fun configureTimer(mode: TimerMode, subject: NeetSubject, chapter: String, customMinutes: Int) {
        if (_timerState.value.running) return
        val targetSec = when (mode) {
            TimerMode.POMODORO -> 25 * 60
            TimerMode.CUSTOM -> customMinutes.coerceIn(5, 180) * 60
            TimerMode.STOPWATCH -> 0
        }
        _timerState.value = FocusTimerDisplayState(
            mode = mode,
            subject = subject,
            chapter = chapter,
            targetDurationSeconds = targetSec,
            displaySeconds = if (mode == TimerMode.STOPWATCH) 0 else targetSec,
            elapsedSeconds = 0,
            running = false,
            paused = false
        )
        viewModelScope.launch {
            deps.preferencesRepository.saveTimerState(
                uid,
                PersistedTimerState(
                    running = false,
                    mode = mode.name,
                    subject = subject.displayName,
                    chapter = chapter,
                    targetDurationSeconds = targetSec,
                    accumulatedSeconds = 0,
                    startedAtEpochMs = 0L
                )
            )
        }
    }

    fun updateTimerChapterTag(chapter: String) {
        if (_timerState.value.running) return
        _timerState.update { it.copy(chapter = chapter) }
    }

    fun prepareTimerForTask(subject: NeetSubject, chapter: String) {
        if (_timerState.value.running) return
        val st = _timerState.value
        val mins = (st.targetDurationSeconds / 60).coerceIn(5, 180)
        configureTimer(st.mode, subject, chapter, mins)
    }

    fun startOrResumeTimer(context: Context) {
        val st = _timerState.value
        if (st.running) return
        val now = System.currentTimeMillis()
        val persisted = PersistedTimerState(
            running = true,
            mode = st.mode.name,
            subject = st.subject.displayName,
            chapter = st.chapter,
            targetDurationSeconds = st.targetDurationSeconds,
            accumulatedSeconds = st.elapsedSeconds,
            startedAtEpochMs = now
        )
        _timerState.update { it.copy(running = true, paused = false) }
        viewModelScope.launch {
            deps.preferencesRepository.saveTimerState(uid, persisted)
        }
        val remainingMs = ((st.targetDurationSeconds - st.elapsedSeconds).coerceAtLeast(0)) * 1000L
        FocusTimerService.startService(
            context = context,
            subject = st.subject.displayName,
            mode = st.mode.label,
            isStopwatch = st.mode == TimerMode.STOPWATCH,
            startEpochMs = now - (st.elapsedSeconds * 1000L),
            endEpochMs = now + remainingMs
        )
        launchTimerTicker(persisted, context)
    }

    fun pauseTimer(context: Context) {
        focusTickerJob?.cancel()
        FocusTimerService.stopService(context)
        val st = _timerState.value
        _timerState.update { it.copy(running = false, paused = true) }
        viewModelScope.launch {
            deps.preferencesRepository.saveTimerState(
                uid,
                PersistedTimerState(
                    running = false,
                    mode = st.mode.name,
                    subject = st.subject.displayName,
                    chapter = st.chapter,
                    targetDurationSeconds = st.targetDurationSeconds,
                    accumulatedSeconds = st.elapsedSeconds,
                    startedAtEpochMs = 0L
                )
            )
        }
    }

    fun finishAndSaveTimerSession(context: Context) {
        val st = _timerState.value
        focusTickerJob?.cancel()
        FocusTimerService.stopService(context)
        val loggedMinutes = (st.elapsedSeconds / 60).coerceAtLeast(if (st.elapsedSeconds >= 30) 1 else 0)
        resetTimer(context)
        if (loggedMinutes > 0) {
            viewModelScope.launch {
                deps.studentDataRepository.recordStudySession(
                    mode = st.mode.name,
                    subject = st.subject.displayName,
                    chapter = st.chapter,
                    durationMinutes = loggedMinutes
                )
                syncSummaryCountersAsync()
                _uiMessage.value = StudentUiMessage("Saved ${loggedMinutes}m ${st.subject.displayName} focus session.")
            }
        }
    }

    fun resetTimer(context: Context) {
        focusTickerJob?.cancel()
        FocusTimerService.stopService(context)
        val st = _timerState.value
        val display = if (st.mode == TimerMode.STOPWATCH) 0 else st.targetDurationSeconds
        _timerState.value = st.copy(displaySeconds = display, elapsedSeconds = 0, running = false, paused = false)
        viewModelScope.launch {
            deps.preferencesRepository.saveTimerState(
                uid,
                PersistedTimerState(
                    running = false,
                    mode = st.mode.name,
                    subject = st.subject.displayName,
                    chapter = st.chapter,
                    targetDurationSeconds = st.targetDurationSeconds,
                    accumulatedSeconds = 0,
                    startedAtEpochMs = 0L
                )
            )
        }
    }

    private fun launchTimerTicker(persisted: PersistedTimerState, context: Context? = null) {
        focusTickerJob?.cancel()
        focusTickerJob = viewModelScope.launch {
            val mode = TimerMode.safeValueOf(persisted.mode)
            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val elapsed = persisted.accumulatedSeconds + ((now - persisted.startedAtEpochMs) / 1000L).toInt().coerceAtLeast(0)
                if (mode != TimerMode.STOPWATCH && elapsed >= persisted.targetDurationSeconds) {
                    val mins = (persisted.targetDurationSeconds / 60).coerceAtLeast(1)
                    if (context != null) FocusTimerService.stopService(context)
                    deps.studentDataRepository.recordStudySession(
                        mode = persisted.mode,
                        subject = persisted.subject,
                        chapter = persisted.chapter,
                        durationMinutes = mins
                    )
                    syncSummaryCountersAsync()
                    deps.preferencesRepository.saveTimerState(
                        uid,
                        persisted.copy(running = false, accumulatedSeconds = 0, startedAtEpochMs = 0L)
                    )
                    _timerState.update {
                        it.copy(
                            running = false,
                            paused = false,
                            elapsedSeconds = 0,
                            displaySeconds = persisted.targetDurationSeconds
                        )
                    }
                    _uiMessage.value = StudentUiMessage("Focus session complete! Logged ${mins}m for ${persisted.subject}.")
                    break
                } else {
                    val display = if (mode == TimerMode.STOPWATCH) elapsed else (persisted.targetDurationSeconds - elapsed).coerceAtLeast(0)
                    _timerState.update { it.copy(elapsedSeconds = elapsed, displaySeconds = display, running = true) }
                }
            }
        }
    }
}
