package com.example.repository

import com.example.auth.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.local.CachedPracticeAttemptEntity
import com.example.data.local.CachedQuestionSetEntity
import com.example.data.local.CachedScheduleEntity
import com.example.data.local.CachedStudentProfileEntity
import com.example.data.local.CachedStudySessionEntity
import com.example.data.local.CachedTestAttemptEntity
import com.example.data.local.NeetOsDao
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AiUsageLog
import com.example.model.Announcement
import com.example.model.DifficultyLevel
import com.example.model.NeetSubject
import com.example.model.NeetTestType
import com.example.model.PracticeAttempt
import com.example.model.PracticeQuestion
import com.example.model.ScheduleMode
import com.example.model.ScheduleTaskItem
import com.example.model.StudentProfile
import com.example.model.StudySchedule
import com.example.model.StudySession
import com.example.model.TestAttempt
import com.example.model.TimerMode
import com.google.firebase.Firebase
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class FirebaseDiagnosticReport(
    val authenticatedUid: String,
    val readSucceeded: Boolean,
    val writeSucceeded: Boolean,
    val latencyMs: Long,
    val summary: String
)

class StudentDataRepository(
    private val db: FirebaseFirestore,
    private val dao: NeetOsDao
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")

    fun todayDayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // --- Admin Verification (Backend-enforced via custom claim, admins/{uid}, or verified bootstrap email) ---

    suspend fun verifyIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        // 1. Check Firebase Auth custom claim `admin == true`
        val hasCustomClaim = try {
            val tokenResult = user.getIdToken(false).await()
            tokenResult.claims["admin"] == true
        } catch (_: Exception) {
            false
        }
        if (hasCustomClaim) return true

        // 2. Check server-side trusted UID allowlist (`admins/{uid}`)
        val inAllowlist = try {
            val doc = db.collection("admins").document(user.uid).get().await()
            doc.exists()
        } catch (_: Exception) {
            false
        }
        if (inAllowlist) return true

        // 3. Verified Google-token bootstrap fallback (matched server-side in firestore.rules)
        return user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    /**
     * Performs a real 3-layer diagnostic check:
     * 1) Firebase Auth ID token check
     * 2) Firebase App Check token acquisition check
     * 3) Source.SERVER Firestore read + non-destructive write + confirmation read against `users/{uid}`
     */
    suspend fun verifyFirestoreConnection(): Result<FirebaseDiagnosticReport> {
        var docPath = "users/unauthenticated"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("Auth failed: no signed-in Firebase user.")
            val uid = user.uid
            val startMs = System.currentTimeMillis()

            // Layer 1: Verify Firebase Auth ID token is active
            user.getIdToken(false).await()

            // Layer 2: Probe Firebase App Check (non-fatal for Firestore if unenforced, reported explicitly)
            val appCheckStatus = try {
                FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
                "App Check: OK"
            } catch (acErr: Exception) {
                if (acErr is CancellationException) throw acErr
                val detail = acErr.localizedMessage?.take(100) ?: acErr.javaClass.simpleName
                "App Check: FAILED ($detail)"
            }

            // Layer 3: Verify live Source.SERVER Firestore read + write round-trip
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val serverSnap = docRef.get(Source.SERVER).await()
            if (!serverSnap.exists()) {
                ensureOrUpdateProfile(
                    StudentProfile(
                        userId = uid,
                        displayName = user.displayName?.ifBlank { "NEET Aspirant" } ?: "NEET Aspirant",
                        email = user.email.orEmpty(),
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
                ).getOrThrow()
            } else {
                docRef.update(mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            }

            // Confirm write persisted on server
            docRef.get(Source.SERVER).await()
            val latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            Result.success(
                FirebaseDiagnosticReport(
                    authenticatedUid = uid,
                    readSucceeded = true,
                    writeSucceeded = true,
                    latencyMs = latencyMs,
                    summary = "Auth: OK • Firestore read/write: OK (${latencyMs}ms) • $appCheckStatus"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Offline-First Local Flows ---

    fun observeCachedProfile(uid: String): Flow<StudentProfile?> =
        dao.observeProfile(uid).map { e ->
            e?.let {
                StudentProfile(
                    id = it.userId,
                    userId = it.userId,
                    displayName = it.displayName,
                    email = it.email,
                    targetExamDate = it.targetExamDate,
                    dailyStudyHours = it.dailyStudyHours,
                    sleepTime = it.sleepTime,
                    wakeUpTime = it.wakeUpTime,
                    coachingHours = it.coachingHours,
                    breakMinutes = it.breakMinutes,
                    preferredSubject = it.preferredSubject,
                    selectedSyllabusId = it.selectedSyllabusId,
                    selectedSyllabusType = it.selectedSyllabusType,
                    accountStatus = it.accountStatus,
                    onboardingCompleted = it.onboardingCompleted
                )
            }
        }

    fun observeCachedSchedules(uid: String): Flow<List<StudySchedule>> =
        dao.observeSchedules(uid).map { list ->
            list.map { e ->
                StudySchedule(
                    id = e.id,
                    userId = e.userId,
                    mode = e.mode,
                    title = e.title,
                    summary = e.summary,
                    syllabusId = e.syllabusId,
                    syllabusVersion = e.syllabusVersion,
                    items = JsonMappers.scheduleItemsFromJson(e.itemsJson),
                    milestones = JsonMappers.stringListFromJson(e.milestonesJson),
                    active = e.active
                )
            }
        }

    fun observeCachedStudySessions(uid: String): Flow<List<StudySession>> =
        dao.observeStudySessions(uid).map { list ->
            list.map { e ->
                StudySession(
                    id = e.id,
                    userId = e.userId,
                    mode = e.mode,
                    subject = e.subject,
                    chapter = e.chapter,
                    durationMinutes = e.durationMinutes,
                    dayKey = e.dayKey
                )
            }
        }

    fun observeCachedPracticeAttempts(uid: String): Flow<List<PracticeAttempt>> =
        dao.observePracticeAttempts(uid).map { list ->
            list.map { e ->
                PracticeAttempt(
                    id = e.id,
                    userId = e.userId,
                    subject = e.subject,
                    chapter = e.chapter,
                    topic = e.topic,
                    difficulty = e.difficulty,
                    sourceResourceId = e.sourceResourceId,
                    totalQuestions = e.totalQuestions,
                    correctCount = e.correctCount,
                    incorrectCount = e.incorrectCount,
                    accuracyPercent = e.accuracyPercent,
                    durationSeconds = e.durationSeconds,
                    weakTopics = JsonMappers.stringListFromJson(e.weakTopicsJson)
                )
            }
        }

    fun observeCachedTestAttempts(uid: String): Flow<List<TestAttempt>> =
        dao.observeTestAttempts(uid).map { list ->
            list.map { e ->
                TestAttempt(
                    id = e.id,
                    userId = e.userId,
                    testType = e.testType,
                    title = e.title,
                    subject = e.subject,
                    chapter = e.chapter,
                    totalQuestions = e.totalQuestions,
                    correctCount = e.correctCount,
                    incorrectCount = e.incorrectCount,
                    unattemptedCount = e.unattemptedCount,
                    marksObtained = e.marksObtained,
                    maxMarks = e.maxMarks,
                    accuracyPercent = e.accuracyPercent,
                    durationSeconds = e.durationSeconds,
                    subjectBreakdown = JsonMappers.doubleMapFromJson(e.subjectBreakdownJson),
                    weakTopics = JsonMappers.stringListFromJson(e.weakTopicsJson)
                )
            }
        }

    // --- Firestore Sync Streams ---

    fun syncProfile(): Flow<StudentProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(StudentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { profile ->
                    if (profile != null) {
                        dao.upsertProfile(profile.toCacheEntity())
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun syncSchedules(): Flow<List<StudySchedule>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/schedules"
        emitAll(
            db.collection("users").document(uid).collection("schedules")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudySchedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    dao.upsertSchedules(list.map { it.toCacheEntity() })
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun syncStudySessions(): Flow<List<StudySession>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/studySessions"
        emitAll(
            db.collection("users").document(uid).collection("studySessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudySession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    dao.upsertStudySessions(list.map { s ->
                        CachedStudySessionEntity(
                            id = s.id,
                            userId = uid,
                            mode = s.mode,
                            subject = s.subject,
                            chapter = s.chapter,
                            durationMinutes = s.durationMinutes,
                            dayKey = s.dayKey,
                            createdAtMs = s.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    })
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun syncPracticeAttempts(): Flow<List<PracticeAttempt>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/practiceAttempts"
        emitAll(
            db.collection("users").document(uid).collection("practiceAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PracticeAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    dao.upsertPracticeAttempts(list.map { a ->
                        CachedPracticeAttemptEntity(
                            id = a.id,
                            userId = uid,
                            subject = a.subject,
                            chapter = a.chapter,
                            topic = a.topic,
                            difficulty = a.difficulty,
                            sourceResourceId = a.sourceResourceId,
                            totalQuestions = a.totalQuestions,
                            correctCount = a.correctCount,
                            incorrectCount = a.incorrectCount,
                            accuracyPercent = a.accuracyPercent,
                            durationSeconds = a.durationSeconds,
                            weakTopicsJson = JsonMappers.stringListToJson(a.weakTopics),
                            createdAtMs = a.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    })
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun syncTestAttempts(): Flow<List<TestAttempt>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/testAttempts"
        emitAll(
            db.collection("users").document(uid).collection("testAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TestAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    dao.upsertTestAttempts(list.map { t ->
                        CachedTestAttemptEntity(
                            id = t.id,
                            userId = uid,
                            testType = t.testType,
                            title = t.title,
                            subject = t.subject,
                            chapter = t.chapter,
                            totalQuestions = t.totalQuestions,
                            correctCount = t.correctCount,
                            incorrectCount = t.incorrectCount,
                            unattemptedCount = t.unattemptedCount,
                            marksObtained = t.marksObtained,
                            maxMarks = t.maxMarks,
                            accuracyPercent = t.accuracyPercent,
                            durationSeconds = t.durationSeconds,
                            subjectBreakdownJson = JsonMappers.doubleMapToJson(t.subjectBreakdown),
                            weakTopicsJson = JsonMappers.stringListToJson(t.weakTopics),
                            createdAtMs = t.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    })
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun syncPublishedAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = requireUserId()
        val path = "announcements"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicationStatus", "PUBLISHED")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- Profile Mutations ---

    suspend fun ensureOrUpdateProfile(profile: StudentProfile): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val safeName = profile.displayName.trim().ifBlank {
                auth.currentUser?.displayName ?: "NEET Aspirant"
            }.take(120)
            val safeExamDate = profile.targetExamDate.trim().take(20).let {
                if (it.length >= 8) it else "2027-05-02"
            }
            val safeSleepTime = profile.sleepTime.trim().take(10).let {
                if (it.length >= 4) it else "23:00"
            }
            val safeWakeUpTime = profile.wakeUpTime.trim().take(10).let {
                if (it.length >= 4) it else "06:00"
            }
            val safePreferredSubject = profile.preferredSubject.trim()
                .takeIf { it in setOf("Physics", "Chemistry", "Biology", "Balanced") }
                ?: "Balanced"
            val safeSyllabusType = profile.selectedSyllabusType.trim()
                .takeIf { it in setOf("OFFICIAL", "PERSONAL") }
                ?: "OFFICIAL"

            val updatedProfile = profile.copy(
                id = uid,
                userId = uid,
                displayName = safeName,
                email = profile.email.ifBlank { auth.currentUser?.email.orEmpty() },
                targetExamDate = safeExamDate,
                dailyStudyHours = profile.dailyStudyHours.coerceIn(1, 18),
                sleepTime = safeSleepTime,
                wakeUpTime = safeWakeUpTime,
                coachingHours = profile.coachingHours.coerceIn(0, 14),
                breakMinutes = profile.breakMinutes.coerceIn(5, 120),
                preferredSubject = safePreferredSubject,
                selectedSyllabusType = safeSyllabusType
            )
            // Always persist locally to Room first so offline edits never get lost.
            dao.upsertProfile(updatedProfile.toCacheEntity())

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()

            if (!existingSnap.exists()) {
                val createPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to updatedProfile.email.take(200).ifBlank { null },
                    "targetExamDate" to safeExamDate,
                    "dailyStudyHours" to updatedProfile.dailyStudyHours,
                    "sleepTime" to safeSleepTime,
                    "wakeUpTime" to safeWakeUpTime,
                    "coachingHours" to updatedProfile.coachingHours,
                    "breakMinutes" to updatedProfile.breakMinutes,
                    "preferredSubject" to safePreferredSubject,
                    "selectedSyllabusId" to updatedProfile.selectedSyllabusId.take(128).ifBlank { null },
                    "selectedSyllabusType" to safeSyllabusType,
                    "accountStatus" to "ACTIVE",
                    "onboardingCompleted" to updatedProfile.onboardingCompleted,
                    "totalStudyMinutes" to updatedProfile.totalStudyMinutes.coerceAtLeast(0),
                    "completedChaptersCount" to updatedProfile.completedChaptersCount.coerceAtLeast(0),
                    "totalTestsTaken" to updatedProfile.totalTestsTaken.coerceAtLeast(0),
                    "averageAccuracy" to updatedProfile.averageAccuracy.coerceIn(0.0, 100.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any?>(
                    "displayName" to safeName,
                    "email" to updatedProfile.email.take(200).ifBlank { null },
                    "targetExamDate" to safeExamDate,
                    "dailyStudyHours" to updatedProfile.dailyStudyHours,
                    "sleepTime" to safeSleepTime,
                    "wakeUpTime" to safeWakeUpTime,
                    "coachingHours" to updatedProfile.coachingHours,
                    "breakMinutes" to updatedProfile.breakMinutes,
                    "preferredSubject" to safePreferredSubject,
                    "selectedSyllabusId" to updatedProfile.selectedSyllabusId.take(128).ifBlank { null },
                    "selectedSyllabusType" to safeSyllabusType,
                    "onboardingCompleted" to updatedProfile.onboardingCompleted,
                    "totalStudyMinutes" to updatedProfile.totalStudyMinutes.coerceAtLeast(0),
                    "completedChaptersCount" to updatedProfile.completedChaptersCount.coerceAtLeast(0),
                    "totalTestsTaken" to updatedProfile.totalTestsTaken.coerceAtLeast(0),
                    "averageAccuracy" to updatedProfile.averageAccuracy.coerceIn(0.0, 100.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Schedule Persistence (Room + Firestore) ---

    suspend fun saveNewSchedule(schedule: StudySchedule): Result<String> {
        var docPath = "users/unauthenticated/schedules"
        return try {
            val uid = requireUserId()
            val docId = "sched_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val safeMode = ScheduleMode.safeValueOf(schedule.mode).name
            val safeTitle = schedule.title.trim().take(200).let {
                if (it.length >= 2) it else "NEET Study Plan"
            }
            val safeSyllabusId = schedule.syllabusId.trim().take(128).ifBlank { "default" }
            val withId = schedule.copy(
                id = docId,
                userId = uid,
                mode = safeMode,
                title = safeTitle,
                syllabusId = safeSyllabusId
            )
            dao.upsertSchedule(withId.toCacheEntity())

            val docRef = db.collection("users").document(uid).collection("schedules").document(docId)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "mode" to safeMode,
                "title" to safeTitle,
                "summary" to schedule.summary.trim().take(2000).ifBlank { null },
                "syllabusId" to safeSyllabusId,
                "syllabusVersion" to schedule.syllabusVersion.trim().take(60).ifBlank { null },
                "items" to JsonMappers.scheduleItemsToFirestoreList(schedule.items.take(300)),
                "milestones" to schedule.milestones.take(60),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateScheduleItemsLocallyAndCloud(
        schedule: StudySchedule,
        updatedItems: List<ScheduleTaskItem>
    ): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/schedules/${schedule.id}"
        return try {
            val uid = requireUserId()
            val updated = schedule.copy(items = updatedItems)
            dao.upsertSchedule(updated.toCacheEntity())

            db.collection("users").document(uid).collection("schedules").document(schedule.id)
                .update(
                    mapOf(
                        "items" to JsonMappers.scheduleItemsToFirestoreList(updatedItems.take(300)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Focus Timer Study Sessions ---

    suspend fun recordStudySession(
        mode: String,
        subject: String,
        chapter: String,
        durationMinutes: Int
    ): Result<String> {
        var docPath = "users/unauthenticated/studySessions"
        return try {
            val uid = requireUserId()
            val safeMode = TimerMode.safeValueOf(mode).name
            val safeSubject = NeetSubject.fromName(subject).displayName
            val safeDuration = durationMinutes.coerceIn(1, 720)
            val dayKey = todayDayKey()
            val docId = "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}"

            dao.upsertStudySession(
                CachedStudySessionEntity(
                    id = docId,
                    userId = uid,
                    mode = safeMode,
                    subject = safeSubject,
                    chapter = chapter.trim().take(200),
                    durationMinutes = safeDuration,
                    dayKey = dayKey,
                    createdAtMs = System.currentTimeMillis()
                )
            )

            val docRef = db.collection("users").document(uid).collection("studySessions").document(docId)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "mode" to safeMode,
                "subject" to safeSubject,
                "chapter" to chapter.trim().take(200).ifBlank { null },
                "durationMinutes" to safeDuration,
                "dayKey" to dayKey,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Cached Questions & Practice Attempts ---

    suspend fun getCachedQuestionSet(cacheKey: String): List<PracticeQuestion>? {
        val uid = auth.currentUser?.uid ?: return null
        val scopedKey = "${uid}_$cacheKey"
        val entity = dao.getCachedQuestionSet(uid, scopedKey) ?: return null
        val questions = JsonMappers.questionsFromJson(entity.questionsJson)
        return questions.ifEmpty { null }
    }

    suspend fun cacheQuestionSet(
        cacheKey: String,
        subject: String,
        chapter: String,
        topic: String,
        difficulty: String,
        sourceResourceId: String,
        questions: List<PracticeQuestion>
    ) {
        val uid = auth.currentUser?.uid ?: return
        val scopedKey = "${uid}_$cacheKey"
        dao.upsertQuestionSet(
            CachedQuestionSetEntity(
                cacheKey = scopedKey,
                userId = uid,
                subject = subject,
                chapter = chapter,
                topic = topic,
                difficulty = difficulty,
                sourceResourceId = sourceResourceId,
                questionsJson = JsonMappers.questionsToJson(questions),
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun syncProfileActivityCounters(
        totalStudyMinutes: Int,
        completedChaptersCount: Int,
        totalTestsTaken: Int,
        averageAccuracy: Double
    ) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid"
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "totalStudyMinutes" to totalStudyMinutes.coerceAtLeast(0),
                    "completedChaptersCount" to completedChaptersCount.coerceAtLeast(0),
                    "totalTestsTaken" to totalTestsTaken.coerceAtLeast(0),
                    "averageAccuracy" to averageAccuracy.coerceIn(0.0, 100.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun recordPracticeAttempt(attempt: PracticeAttempt): Result<String> {
        var docPath = "users/unauthenticated/practiceAttempts"
        return try {
            val uid = requireUserId()
            val docId = "prac_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val safeSubject = NeetSubject.fromName(attempt.subject).displayName
            val safeChapter = attempt.chapter.trim().take(200).ifBlank { "$safeSubject Practice" }
            val safeDifficulty = DifficultyLevel.safeValueOf(attempt.difficulty).name
            val safeTotal = attempt.totalQuestions.coerceIn(1, 200)

            dao.upsertPracticeAttempt(
                CachedPracticeAttemptEntity(
                    id = docId,
                    userId = uid,
                    subject = safeSubject,
                    chapter = safeChapter,
                    topic = attempt.topic.trim().take(200),
                    difficulty = safeDifficulty,
                    sourceResourceId = attempt.sourceResourceId,
                    totalQuestions = safeTotal,
                    correctCount = attempt.correctCount.coerceIn(0, safeTotal),
                    incorrectCount = attempt.incorrectCount.coerceIn(0, safeTotal),
                    accuracyPercent = attempt.accuracyPercent.coerceIn(0.0, 100.0),
                    durationSeconds = attempt.durationSeconds.coerceIn(0, 86400),
                    weakTopicsJson = JsonMappers.stringListToJson(attempt.weakTopics),
                    createdAtMs = System.currentTimeMillis()
                )
            )

            val docRef = db.collection("users").document(uid).collection("practiceAttempts").document(docId)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "subject" to safeSubject,
                "chapter" to safeChapter,
                "topic" to attempt.topic.trim().take(200).ifBlank { null },
                "difficulty" to safeDifficulty,
                "sourceResourceId" to attempt.sourceResourceId.trim().take(128).ifBlank { null },
                "totalQuestions" to safeTotal,
                "correctCount" to attempt.correctCount.coerceIn(0, safeTotal),
                "incorrectCount" to attempt.incorrectCount.coerceIn(0, safeTotal),
                "accuracyPercent" to attempt.accuracyPercent.coerceIn(0.0, 100.0),
                "durationSeconds" to attempt.durationSeconds.coerceIn(0, 86400),
                "weakTopics" to attempt.weakTopics.take(30),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Mock & Chapter Test Attempts ---

    suspend fun recordTestAttempt(attempt: TestAttempt): Result<String> {
        var docPath = "users/unauthenticated/testAttempts"
        return try {
            val uid = requireUserId()
            val docId = "test_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val safeTestType = NeetTestType.safeValueOf(attempt.testType).name
            val safeTitle = attempt.title.trim().take(200).let {
                if (it.length >= 2) it else "NEET Mock Test"
            }
            val safeTotal = attempt.totalQuestions.coerceIn(1, 200)
            val safeMaxMarks = attempt.maxMarks.coerceIn(1.0, 1000.0)
            val safeMarksObtained = attempt.marksObtained.coerceIn(-200.0, 1000.0)

            dao.upsertTestAttempt(
                CachedTestAttemptEntity(
                    id = docId,
                    userId = uid,
                    testType = safeTestType,
                    title = safeTitle,
                    subject = attempt.subject,
                    chapter = attempt.chapter,
                    totalQuestions = safeTotal,
                    correctCount = attempt.correctCount.coerceIn(0, safeTotal),
                    incorrectCount = attempt.incorrectCount.coerceIn(0, safeTotal),
                    unattemptedCount = attempt.unattemptedCount.coerceIn(0, safeTotal),
                    marksObtained = safeMarksObtained,
                    maxMarks = safeMaxMarks,
                    accuracyPercent = attempt.accuracyPercent.coerceIn(0.0, 100.0),
                    durationSeconds = attempt.durationSeconds.coerceIn(0, 86400),
                    subjectBreakdownJson = JsonMappers.doubleMapToJson(attempt.subjectBreakdown),
                    weakTopicsJson = JsonMappers.stringListToJson(attempt.weakTopics),
                    createdAtMs = System.currentTimeMillis()
                )
            )

            val docRef = db.collection("users").document(uid).collection("testAttempts").document(docId)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "testType" to safeTestType,
                "title" to safeTitle,
                "subject" to attempt.subject.trim().take(60).ifBlank { null },
                "chapter" to attempt.chapter.trim().take(200).ifBlank { null },
                "totalQuestions" to safeTotal,
                "correctCount" to attempt.correctCount.coerceIn(0, safeTotal),
                "incorrectCount" to attempt.incorrectCount.coerceIn(0, safeTotal),
                "unattemptedCount" to attempt.unattemptedCount.coerceIn(0, safeTotal),
                "marksObtained" to safeMarksObtained,
                "maxMarks" to safeMaxMarks,
                "positiveMarks" to attempt.positiveMarks.coerceIn(0.0, 10.0),
                "negativeMarks" to attempt.negativeMarks.coerceIn(0.0, 5.0),
                "accuracyPercent" to attempt.accuracyPercent.coerceIn(0.0, 100.0),
                "durationSeconds" to attempt.durationSeconds.coerceIn(0, 86400),
                "configuredMinutes" to attempt.configuredMinutes.coerceIn(1, 360),
                "subjectBreakdown" to attempt.subjectBreakdown,
                "weakTopics" to attempt.weakTopics.take(30),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- AI Telemetry Logging ---

    suspend fun logAiUsage(
        feature: String,
        modelId: String,
        estimatedInputTokens: Int,
        estimatedOutputTokens: Int,
        latencyMs: Long,
        status: String,
        errorCategory: String = ""
    ) {
        val user = auth.currentUser ?: return
        val docId = "ai_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "aiUsageLogs/$docId"
        try {
            val payload = mutableMapOf<String, Any?>(
                "userId" to user.uid,
                "studentName" to (user.displayName?.take(120)?.ifBlank { "NEET Aspirant" } ?: "NEET Aspirant"),
                "feature" to feature,
                "modelId" to modelId.take(80),
                "estimatedInputTokens" to estimatedInputTokens.coerceIn(0, 2_000_000),
                "estimatedOutputTokens" to estimatedOutputTokens.coerceIn(0, 2_000_000),
                "latencyMs" to latencyMs.coerceIn(0L, 600_000L),
                "status" to status,
                "errorCategory" to errorCategory.take(160).ifBlank { null },
                "dayKey" to todayDayKey(),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("aiUsageLogs").document(docId).set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    // --- Admin Queries & Actions ---

    suspend fun fetchAllStudentsForAdmin(): Result<List<StudentProfile>> {
        val path = "users"
        return try {
            requireUserId()
            val snap = db.collection(path).get().await()
            val students = snap.toObjects(StudentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(students)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentAccountStatus(studentUid: String, status: String): Result<Unit> {
        val path = "users/$studentUid"
        return try {
            requireUserId()
            db.collection("users").document(studentUid).update(
                mapOf(
                    "accountStatus" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAiUsageLogsForAdmin(): Result<List<AiUsageLog>> {
        val path = "aiUsageLogs"
        return try {
            requireUserId()
            val snap = db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .get()
                .await()
            val logs = snap.toObjects(AiUsageLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(logs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun publishAnnouncement(title: String, message: String, priority: String): Result<String> {
        var path = "announcements"
        return try {
            val uid = requireUserId()
            require(title.trim().length in 2..200) { "Announcement title must be 2-200 characters." }
            require(message.trim().length in 2..2000) { "Announcement message must be 2-2000 characters." }
            val docId = "ann_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("announcements").document(docId)
            path = docRef.path
            val safePriority = if (priority in setOf("NORMAL", "IMPORTANT", "URGENT")) priority else "NORMAL"
            val payload = mapOf(
                "title" to title.trim(),
                "message" to message.trim(),
                "priority" to safePriority,
                "publicationStatus" to "PUBLISHED",
                "adminId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun StudentProfile.toCacheEntity() = CachedStudentProfileEntity(
        userId = userId,
        displayName = displayName,
        email = email,
        targetExamDate = targetExamDate,
        dailyStudyHours = dailyStudyHours,
        sleepTime = sleepTime,
        wakeUpTime = wakeUpTime,
        coachingHours = coachingHours,
        breakMinutes = breakMinutes,
        preferredSubject = preferredSubject,
        selectedSyllabusId = selectedSyllabusId,
        selectedSyllabusType = selectedSyllabusType,
        accountStatus = accountStatus,
        onboardingCompleted = onboardingCompleted,
        updatedAtMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun StudySchedule.toCacheEntity() = CachedScheduleEntity(
        id = id,
        userId = userId,
        mode = mode,
        title = title,
        summary = summary,
        syllabusId = syllabusId,
        syllabusVersion = syllabusVersion,
        itemsJson = JsonMappers.scheduleItemsToJson(items),
        milestonesJson = JsonMappers.stringListToJson(milestones),
        active = active,
        updatedAtMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}
