package com.example.repository

import com.example.data.local.CachedResourceChunkEntity
import com.example.data.local.CachedSharedResourceEntity
import com.example.data.local.NeetOsDao
import com.example.document.DocumentProcessingResult
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ResourceChunk
import com.example.model.SharedResource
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
 * Dedicated Shared Study Resources Repository.
 * Completely separate from OfficialSyllabusRepository in Firestore collections,
 * local cache tables, security rules, and AI usage (exclusively for resource-grounded MCQs).
 */
class SharedResourcesRepository(
    private val db: FirebaseFirestore,
    private val dao: NeetOsDao
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeCachedResources(): Flow<List<SharedResource>> =
        dao.observeSharedResources().map { entities ->
            entities.map { e ->
                SharedResource(
                    id = e.id,
                    title = e.title,
                    description = e.description,
                    subject = e.subject,
                    chapter = e.chapter,
                    topic = e.topic,
                    resourceType = e.resourceType,
                    academicYear = e.academicYear,
                    originalFileName = e.originalFileName,
                    storageLocation = e.localPdfPath,
                    fileSize = e.fileSize,
                    fileType = e.fileType,
                    version = e.version,
                    publicationStatus = e.publicationStatus,
                    processingStatus = e.processingStatus,
                    contentHash = e.contentHash,
                    extractedTextStatus = e.extractedTextStatus,
                    pageCount = e.pageCount,
                    chunkCount = e.chunkCount,
                    downloadAllowed = e.downloadAllowed
                )
            }
        }

    fun syncPublishedResources(): Flow<List<SharedResource>> = flow {
        val uid = requireUserId()
        val path = "sharedResources"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicationStatus", "PUBLISHED")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SharedResource::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    if (list.isEmpty()) {
                        dao.clearSharedResources()
                    } else {
                        dao.upsertSharedResources(list.map { it.toCacheEntity() })
                        dao.deleteSharedResourcesNotIn(list.map { it.id })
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

    fun syncAllResourcesForAdmin(): Flow<List<SharedResource>> = flow {
        val uid = requireUserId()
        val path = "sharedResources"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SharedResource::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { list ->
                    if (list.isEmpty()) {
                        dao.clearSharedResources()
                    } else {
                        dao.upsertSharedResources(list.map { it.toCacheEntity() })
                        dao.deleteSharedResourcesNotIn(list.map { it.id })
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

    suspend fun findDuplicateByHash(contentHash: String): SharedResource? {
        return try {
            requireUserId()
            val snap = db.collection("sharedResources")
                .whereEqualTo("contentHash", contentHash)
                .limit(1)
                .get()
                .await()
            snap.toObjects(SharedResource::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).firstOrNull()
        } catch (_: Exception) {
            null
        }
    }

    suspend fun createSharedResourceWithChunks(
        title: String,
        description: String,
        subject: String,
        chapter: String,
        topic: String,
        resourceType: String,
        academicYear: String,
        version: String,
        downloadAllowed: Boolean,
        processed: DocumentProcessingResult,
        publishImmediately: Boolean = false
    ): Result<String> {
        var docPath = "sharedResources"
        return try {
            val uid = requireUserId()
            require(title.trim().length in 2..200) { "Resource title must be 2-200 characters." }

            val resourceId = "res_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val pubStatus = if (publishImmediately) "PUBLISHED" else "DRAFT"
            val docRef = db.collection("sharedResources").document(resourceId)
            docPath = docRef.path

            val metadata = mutableMapOf<String, Any?>(
                "title" to title.trim().take(200),
                "description" to description.trim().take(1000).ifBlank { null },
                "subject" to subject,
                "chapter" to chapter.trim().take(200).ifBlank { null },
                "topic" to topic.trim().take(200).ifBlank { null },
                "resourceType" to resourceType,
                "academicYear" to academicYear.trim().take(20).ifBlank { null },
                "originalFileName" to processed.originalFileName.take(260),
                "storageLocation" to processed.localCachedPath.take(500),
                "fileSize" to processed.fileSize,
                "fileType" to processed.fileType.take(100),
                "version" to version.trim().take(40).ifBlank { "1.0" },
                "adminId" to uid,
                "publicationStatus" to pubStatus,
                "processingStatus" to "COMPLETED",
                "contentHash" to processed.contentHash.take(128),
                "extractedTextStatus" to processed.extractedTextStatus,
                "pageCount" to processed.pageCount,
                "chunkCount" to processed.chunks.size,
                "downloadAllowed" to downloadAllowed,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(metadata).await()

            // Save indexed chunks in bounded batches (max 250 per Firestore batch)
            val cacheChunks = mutableListOf<CachedResourceChunkEntity>()
            val boundedChunks = processed.chunks.take(120)
            boundedChunks.chunked(200).forEach { batchSlice ->
                val batch = db.batch()
                batchSlice.forEach { draft ->
                    val chunkId = "${resourceId}_c_${draft.chunkIndex}"
                    val chunkRef = db.collection("resourceChunks").document(chunkId)
                    val chunkPayload = mutableMapOf<String, Any?>(
                        "resourceId" to resourceId,
                        "resourceTitle" to title.trim().take(200),
                        "subject" to subject,
                        "chapter" to chapter.trim().take(200).ifBlank { null },
                        "topic" to topic.trim().take(200).ifBlank { null },
                        "pageNumber" to draft.pageNumber.coerceAtLeast(1),
                        "chunkIndex" to draft.chunkIndex,
                        "content" to draft.content.take(11500),
                        "publicationStatus" to pubStatus,
                        "createdAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(chunkRef, chunkPayload)
                    cacheChunks.add(
                        CachedResourceChunkEntity(
                            id = chunkId,
                            resourceId = resourceId,
                            resourceTitle = title.trim().take(200),
                            subject = subject,
                            chapter = chapter.trim(),
                            topic = topic.trim(),
                            pageNumber = draft.pageNumber.coerceAtLeast(1),
                            chunkIndex = draft.chunkIndex,
                            content = draft.content.take(11500),
                            publicationStatus = pubStatus
                        )
                    )
                }
                batch.commit().await()
            }

            if (cacheChunks.isNotEmpty()) {
                dao.upsertResourceChunks(cacheChunks)
            }
            Result.success(resourceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setResourcePublicationStatus(resourceId: String, status: String): Result<Unit> {
        val docPath = "sharedResources/$resourceId"
        return try {
            requireUserId()
            db.collection("sharedResources").document(resourceId).update(
                mapOf(
                    "publicationStatus" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Sync publicationStatus onto indexed chunks so students only see PUBLISHED chunks
            val chunks = db.collection("resourceChunks")
                .whereEqualTo("resourceId", resourceId)
                .get()
                .await()
            chunks.documents.chunked(200).forEach { slice ->
                val batch = db.batch()
                slice.forEach { doc ->
                    batch.update(doc.reference, mapOf("publicationStatus" to status))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedResource(resourceId: String): Result<Unit> {
        val docPath = "sharedResources/$resourceId"
        return try {
            requireUserId()
            val chunks = db.collection("resourceChunks")
                .whereEqualTo("resourceId", resourceId)
                .get()
                .await()
            chunks.documents.chunked(200).forEach { slice ->
                val batch = db.batch()
                slice.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            db.collection("sharedResources").document(resourceId).delete().await()
            dao.deleteChunksForResource(resourceId)
            dao.deleteSharedResourceById(resourceId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Fetches chunks for a specific resource (checks Room cache first to save Firestore reads).
     */
    suspend fun getChunksForResource(resourceId: String, forAdmin: Boolean = false): List<ResourceChunk> {
        val cached = dao.getChunksForResource(resourceId)
        if (cached.isNotEmpty() && (forAdmin || cached.all { it.publicationStatus == "PUBLISHED" })) {
            return cached.map { c ->
                ResourceChunk(
                    id = c.id,
                    resourceId = c.resourceId,
                    resourceTitle = c.resourceTitle,
                    subject = c.subject,
                    chapter = c.chapter,
                    topic = c.topic,
                    pageNumber = c.pageNumber,
                    chunkIndex = c.chunkIndex,
                    content = c.content,
                    publicationStatus = c.publicationStatus
                )
            }
        }
        return try {
            requireUserId()
            val baseQuery = db.collection("resourceChunks").whereEqualTo("resourceId", resourceId)
            val query = if (forAdmin) baseQuery else baseQuery.whereEqualTo("publicationStatus", "PUBLISHED")
            val snap = query.get().await()
            val list = snap.toObjects(ResourceChunk::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedWith(compareBy({ it.pageNumber }, { it.chunkIndex }))
            dao.upsertResourceChunks(list.map { c ->
                CachedResourceChunkEntity(
                    id = c.id,
                    resourceId = c.resourceId,
                    resourceTitle = c.resourceTitle,
                    subject = c.subject,
                    chapter = c.chapter,
                    topic = c.topic,
                    pageNumber = c.pageNumber,
                    chunkIndex = c.chunkIndex,
                    content = c.content,
                    publicationStatus = c.publicationStatus
                )
            })
            list
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "resourceChunks")
            emptyList()
        }
    }

    /**
     * Retrieves ONLY the top relevant chunks for resource-grounded AI MCQ generation
     * (never sending entire PDFs to Gemini).
     */
    suspend fun retrieveRelevantChunks(
        resourceIds: List<String>,
        chapter: String,
        topic: String,
        maxChunks: Int = 5
    ): List<ResourceChunk> {
        val allChunks = mutableListOf<ResourceChunk>()
        for (resId in resourceIds.take(3)) {
            allChunks.addAll(getChunksForResource(resId, forAdmin = false))
        }
        if (allChunks.isEmpty()) return emptyList()

        val keywords = (chapter.split(" ", ":", "-", ",") + topic.split(" ", ":", "-", ","))
            .map { it.trim().lowercase() }
            .filter { it.length >= 3 }
            .distinct()

        return allChunks
            .sortedByDescending { chunk ->
                val text = "${chunk.chapter} ${chunk.topic} ${chunk.content}".lowercase()
                keywords.sumOf { kw -> if (kw in text) 1 else 0 }
            }
            .take(maxChunks)
    }

    private fun SharedResource.toCacheEntity() = CachedSharedResourceEntity(
        id = id,
        title = title,
        description = description,
        subject = subject,
        chapter = chapter,
        topic = topic,
        resourceType = resourceType,
        academicYear = academicYear,
        originalFileName = originalFileName,
        localPdfPath = storageLocation,
        fileSize = fileSize,
        fileType = fileType,
        version = version,
        publicationStatus = publicationStatus,
        processingStatus = processingStatus,
        contentHash = contentHash,
        extractedTextStatus = extractedTextStatus,
        pageCount = pageCount,
        chunkCount = chunkCount,
        downloadAllowed = downloadAllowed,
        updatedAtMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}
