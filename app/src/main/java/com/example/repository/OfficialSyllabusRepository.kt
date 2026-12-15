package com.example.repository

import com.example.data.local.CachedChapterProgressEntity
import com.example.data.local.CachedSyllabusEntity
import com.example.data.local.NeetOsDao
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ChapterProgress
import com.example.model.ConfidenceLevel
import com.example.model.NeetSubject
import com.example.model.OfficialSyllabus
import com.example.model.PersonalSyllabus
import com.example.model.SyllabusChapter
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Dedicated Official Syllabus Repository + private student Personal Syllabus & Chapter Progress.
 * Completely separate from SharedResourcesRepository.
 */
class OfficialSyllabusRepository(
    private val db: FirebaseFirestore,
    private val dao: NeetOsDao
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")

    // --- Offline-First Local Flows ---

    fun observeCachedOfficialSyllabi(): Flow<List<OfficialSyllabus>> =
        dao.observeOfficialSyllabi().map { entities ->
            entities.map { e ->
                OfficialSyllabus(
                    id = e.id,
                    title = e.title,
                    academicYear = e.academicYear,
                    version = e.version,
                    publicationStatus = e.publicationStatus,
                    sourceDocumentName = e.sourceDocumentName,
                    chapters = JsonMappers.chaptersFromJson(e.chaptersJson),
                    createdBy = e.ownerUid
                )
            }
        }

    fun observeCachedPersonalSyllabi(uid: String): Flow<List<PersonalSyllabus>> =
        dao.observePersonalSyllabi(uid).map { entities ->
            entities.map { e ->
                PersonalSyllabus(
                    id = e.id,
                    userId = e.ownerUid,
                    title = e.title,
                    academicYear = e.academicYear,
                    chapters = JsonMappers.chaptersFromJson(e.chaptersJson)
                )
            }
        }

    fun observeCachedChapterProgress(uid: String): Flow<List<ChapterProgress>> =
        dao.observeChapterProgress(uid).map { entities ->
            entities.map { e ->
                ChapterProgress(
                    id = e.id,
                    userId = e.userId,
                    syllabusId = e.syllabusId,
                    subject = e.subject,
                    chapterName = e.chapterName,
                    completed = e.completed,
                    revisionCount = e.revisionCount,
                    confidenceLevel = e.confidenceLevel,
                    accuracyPercent = e.accuracyPercent
                )
            }
        }

    // --- Firestore Real-Time Streams (Aligned with firestore.rules) ---

    fun syncPublishedOfficialSyllabi(): Flow<List<OfficialSyllabus>> = flow {
        val uid = requireUserId()
        val path = "officialSyllabi"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicationStatus", "PUBLISHED")
                .snapshots()
                .map { snap ->
                    snap.toObjects(OfficialSyllabus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    if (list.isEmpty()) {
                        dao.clearOfficialSyllabi()
                    } else {
                        dao.upsertSyllabi(list.map { it.toCacheEntity() })
                        dao.deleteOfficialSyllabiNotIn(list.map { it.id })
                    }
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

    fun syncAllOfficialSyllabiForAdmin(): Flow<List<OfficialSyllabus>> = flow {
        val uid = requireUserId()
        val path = "officialSyllabi"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OfficialSyllabus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    if (list.isEmpty()) {
                        dao.clearOfficialSyllabi()
                    } else {
                        dao.upsertSyllabi(list.map { it.toCacheEntity() })
                        dao.deleteOfficialSyllabiNotIn(list.map { it.id })
                    }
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

    fun syncPersonalSyllabi(): Flow<List<PersonalSyllabus>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/personalSyllabi"
        emitAll(
            db.collection("users").document(uid).collection("personalSyllabi")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PersonalSyllabus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    dao.upsertSyllabi(list.map { s ->
                        CachedSyllabusEntity(
                            id = s.id,
                            isOfficial = false,
                            ownerUid = uid,
                            title = s.title,
                            academicYear = s.academicYear,
                            version = "Personal",
                            publicationStatus = "PRIVATE",
                            sourceDocumentName = "",
                            chaptersJson = JsonMappers.chaptersToJson(s.chapters),
                            updatedAtMs = s.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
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

    fun syncChapterProgress(): Flow<List<ChapterProgress>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chapterProgress"
        emitAll(
            db.collection("users").document(uid).collection("chapterProgress")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChapterProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    dao.upsertChapterProgress(list.map { p ->
                        CachedChapterProgressEntity(
                            id = p.id,
                            userId = uid,
                            syllabusId = p.syllabusId,
                            subject = p.subject,
                            chapterName = p.chapterName,
                            completed = p.completed,
                            revisionCount = p.revisionCount,
                            confidenceLevel = p.confidenceLevel,
                            accuracyPercent = p.accuracyPercent,
                            updatedAtMs = p.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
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

    // --- Admin Official Syllabus Mutations (Enforced by firestore.rules) ---

    suspend fun createOfficialSyllabus(
        title: String,
        academicYear: String,
        version: String,
        sourceDocumentName: String,
        chapters: List<SyllabusChapter>,
        publishImmediately: Boolean = false
    ): Result<String> {
        var docPath = "officialSyllabi"
        return try {
            val uid = requireUserId()
            require(title.trim().length in 2..200) { "Syllabus title must be 2-200 characters." }
            require(academicYear.trim().length in 4..20) { "Academic year must be 4-20 characters." }
            require(version.trim().length in 1..40) { "Version label is required." }

            val docId = "syl_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("officialSyllabi").document(docId)
            docPath = docRef.path
            val status = if (publishImmediately) "PUBLISHED" else "DRAFT"

            val payload = mutableMapOf<String, Any?>(
                "title" to title.trim(),
                "academicYear" to academicYear.trim(),
                "version" to version.trim(),
                "publicationStatus" to status,
                "sourceDocumentName" to sourceDocumentName.trim().take(260).ifBlank { null },
                "chapters" to JsonMappers.chaptersToFirestoreList(chapters.take(250)),
                "createdBy" to uid,
                "publishedAt" to if (publishImmediately) FieldValue.serverTimestamp() else null,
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

    suspend fun updateOfficialSyllabus(
        syllabusId: String,
        title: String,
        academicYear: String,
        version: String,
        chapters: List<SyllabusChapter>,
        publicationStatus: String
    ): Result<Unit> {
        val docPath = "officialSyllabi/$syllabusId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any?>(
                "title" to title.trim().take(200),
                "academicYear" to academicYear.trim().take(20),
                "version" to version.trim().take(40),
                "chapters" to JsonMappers.chaptersToFirestoreList(chapters.take(250)),
                "publicationStatus" to publicationStatus,
                "publishedAt" to if (publicationStatus == "PUBLISHED") FieldValue.serverTimestamp() else null,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.collection("officialSyllabi").document(syllabusId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setOfficialSyllabusStatus(syllabusId: String, status: String): Result<Unit> {
        val docPath = "officialSyllabi/$syllabusId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any?>(
                "publicationStatus" to status,
                "publishedAt" to if (status == "PUBLISHED") FieldValue.serverTimestamp() else null,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("officialSyllabi").document(syllabusId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Student Private Personal Syllabus & Progress ---

    suspend fun createPersonalSyllabus(
        title: String,
        academicYear: String,
        chapters: List<SyllabusChapter>
    ): Result<String> {
        var docPath = "users/unauthenticated/personalSyllabi"
        return try {
            val uid = requireUserId()
            require(title.trim().length in 2..200) { "Title must be 2-200 characters." }
            val docId = "psyl_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid).collection("personalSyllabi").document(docId)
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim(),
                "academicYear" to academicYear.trim().take(20).ifBlank { "2026-27" },
                "chapters" to JsonMappers.chaptersToFirestoreList(chapters.take(250)),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertChapterProgress(
        syllabusId: String,
        chapterId: String,
        subject: String,
        chapterName: String,
        completed: Boolean,
        revisionCount: Int,
        confidenceLevel: String,
        accuracyPercent: Double = 0.0
    ): Result<Unit> {
        val safeSyllabusId = syllabusId.trim().ifBlank { "default" }.take(128)
        val safeSubject = NeetSubject.fromName(subject).displayName
        val safeChapterName = chapterName.trim().ifBlank { "Untitled Chapter" }.take(200)
        val safeConfidence = ConfidenceLevel.safeValueOf(confidenceLevel).name
        val safeDocId = "${safeSyllabusId}_${chapterId.ifBlank { safeChapterName }}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .trim('_')
            .ifBlank { "chap_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
            .take(120)
        var docPath = "users/unauthenticated/chapterProgress/$safeDocId"
        return try {
            val uid = requireUserId()
            // Write locally immediately so offline progress tracking never loses student effort
            dao.upsertSingleChapterProgress(
                CachedChapterProgressEntity(
                    id = safeDocId,
                    userId = uid,
                    syllabusId = safeSyllabusId,
                    subject = safeSubject,
                    chapterName = safeChapterName,
                    completed = completed,
                    revisionCount = revisionCount.coerceIn(0, 500),
                    confidenceLevel = safeConfidence,
                    accuracyPercent = accuracyPercent.coerceIn(0.0, 100.0),
                    updatedAtMs = System.currentTimeMillis()
                )
            )

            val docRef = db.collection("users").document(uid).collection("chapterProgress").document(safeDocId)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "syllabusId" to safeSyllabusId,
                "subject" to safeSubject,
                "chapterName" to safeChapterName,
                "completed" to completed,
                "revisionCount" to revisionCount.coerceIn(0, 500),
                "confidenceLevel" to safeConfidence,
                "accuracyPercent" to accuracyPercent.coerceIn(0.0, 100.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun OfficialSyllabus.toCacheEntity() = CachedSyllabusEntity(
        id = id,
        isOfficial = true,
        ownerUid = createdBy,
        title = title,
        academicYear = academicYear,
        version = version,
        publicationStatus = publicationStatus,
        sourceDocumentName = sourceDocumentName,
        chaptersJson = JsonMappers.chaptersToJson(chapters),
        updatedAtMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}
