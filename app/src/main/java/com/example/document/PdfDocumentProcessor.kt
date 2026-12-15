package com.example.document

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.model.SyllabusChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.Inflater
import kotlin.coroutines.coroutineContext

data class ExtractedPage(
    val pageNumber: Int,
    val text: String,
    val isScannedLikely: Boolean = false
)

data class IndexedChunkDraft(
    val pageNumber: Int,
    val chunkIndex: Int,
    val content: String
)

data class DocumentProcessingResult(
    val originalFileName: String,
    val fileType: String,
    val fileSize: Long,
    val contentHash: String,
    val localCachedPath: String,
    val pageCount: Int,
    val failedPages: List<Int>,
    val scannedPagesCount: Int,
    val extractedTextStatus: String, // LOCAL_TEXT, PARTIAL, NONE, FAILED
    val chunks: List<IndexedChunkDraft>,
    val previewText: String
)

sealed interface DocumentError {
    data class UnsupportedFile(val detail: String) : DocumentError
    data class FileTooLarge(val sizeMb: Long) : DocumentError
    data class CorruptedOrEncrypted(val detail: String) : DocumentError
    data class EmptyDocument(val detail: String) : DocumentError
}

class DocumentProcessingException(val error: DocumentError, message: String) : Exception(message)

class PdfDocumentProcessor(private val context: Context) {

    companion object {
        private const val MAX_FILE_SIZE_BYTES = 40L * 1024L * 1024L // 40 MB bounded safety limit
        private const val CHUNK_TARGET_CHARS = 2200
        private const val CHUNK_OVERLAP_CHARS = 200
        private const val MAX_EXTRACTION_PAGES = 200
    }

    suspend fun processDocumentUri(
        uri: Uri,
        onProgress: (processedPages: Int, totalPages: Int, stage: String) -> Unit = { _, _, _ -> }
    ): DocumentProcessingResult = withContext(Dispatchers.IO) {
        onProgress(0, 1, "Validating file metadata...")
        val (fileName, mimeType, reportedSize) = queryFileMetadata(uri)

        val lowerName = fileName.lowercase()
        val isPdf = mimeType == "application/pdf" || lowerName.endsWith(".pdf")
        val isText = mimeType.startsWith("text/") || lowerName.endsWith(".txt") || lowerName.endsWith(".md")

        if (!isPdf && !isText) {
            throw DocumentProcessingException(
                DocumentError.UnsupportedFile("Only PDF and plain text (.txt/.md) files are supported."),
                "Unsupported file type: $fileName"
            )
        }

        if (reportedSize > MAX_FILE_SIZE_BYTES) {
            throw DocumentProcessingException(
                DocumentError.FileTooLarge(reportedSize / (1024 * 1024)),
                "File exceeds 40 MB safety limit."
            )
        }

        onProgress(0, 1, "Hashing and caching file locally...")
        val cacheDir = File(context.filesDir, "shared_resources").apply { mkdirs() }
        val tempFile = File(cacheDir, "tmp_${UUID.randomUUID()}")

        val digest = MessageDigest.getInstance("SHA-256")
        var actualSize = 0L

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    actualSize += read
                    if (actualSize > MAX_FILE_SIZE_BYTES) {
                        tempFile.delete()
                        throw DocumentProcessingException(
                            DocumentError.FileTooLarge(actualSize / (1024 * 1024)),
                            "File exceeds 40 MB safety limit."
                        )
                    }
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                }
            }
        } ?: throw DocumentProcessingException(
            DocumentError.CorruptedOrEncrypted("Unable to open selected document."),
            "Cannot open URI stream"
        )

        if (actualSize == 0L) {
            tempFile.delete()
            throw DocumentProcessingException(
                DocumentError.EmptyDocument("The selected file is empty (0 bytes)."),
                "Document is empty"
            )
        }

        val hashHex = digest.digest().joinToString("") { "%02x".format(it) }
        val extension = if (isPdf) "pdf" else "txt"
        val finalFile = File(cacheDir, "$hashHex.$extension")
        if (finalFile.exists()) {
            tempFile.delete()
        } else {
            tempFile.renameTo(finalFile)
        }

        if (isText) {
            onProgress(1, 1, "Reading plain text document...")
            val text = finalFile.readText(Charsets.UTF_8).trim()
            if (text.isBlank()) {
                throw DocumentProcessingException(
                    DocumentError.EmptyDocument("Text document contains no readable text."),
                    "Empty text document"
                )
            }
            val chunks = chunkPages(listOf(ExtractedPage(1, text)))
            return@withContext DocumentProcessingResult(
                originalFileName = fileName,
                fileType = "text/plain",
                fileSize = actualSize,
                contentHash = hashHex,
                localCachedPath = finalFile.absolutePath,
                pageCount = 1,
                failedPages = emptyList(),
                scannedPagesCount = 0,
                extractedTextStatus = "LOCAL_TEXT",
                chunks = chunks,
                previewText = text.take(1500)
            )
        }

        // PDF validation via header + PdfRenderer
        val header = ByteArray(8)
        finalFile.inputStream().use { it.read(header) }
        val headerStr = String(header, Charsets.ISO_8859_1)
        if (!headerStr.startsWith("%PDF")) {
            throw DocumentProcessingException(
                DocumentError.CorruptedOrEncrypted("File is not a valid PDF document."),
                "Invalid PDF header"
            )
        }

        val rawBytes = finalFile.readBytes()
        val rawLatin = String(rawBytes, Charsets.ISO_8859_1)
        if (rawLatin.contains("/Encrypt ")) {
            throw DocumentProcessingException(
                DocumentError.CorruptedOrEncrypted("This PDF is password-protected or encrypted. Please upload an unlocked PDF."),
                "Encrypted PDF"
            )
        }

        val pageCount = try {
            ParcelFileDescriptor.open(finalFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        } catch (e: SecurityException) {
            throw DocumentProcessingException(
                DocumentError.CorruptedOrEncrypted("Encrypted PDF requires a password."),
                "Encrypted PDF: ${e.message}"
            )
        } catch (e: Exception) {
            throw DocumentProcessingException(
                DocumentError.CorruptedOrEncrypted("Corrupted or unreadable PDF structure."),
                "Corrupted PDF: ${e.message}"
            )
        }

        if (pageCount <= 0) {
            throw DocumentProcessingException(
                DocumentError.EmptyDocument("PDF contains zero pages."),
                "Zero page PDF"
            )
        }

        val boundedPages = minOf(pageCount, MAX_EXTRACTION_PAGES)
        onProgress(0, boundedPages, "Extracting text streams locally...")

        val extractedPages = extractPdfPagesLocally(rawBytes, boundedPages) { pageIdx ->
            onProgress(pageIdx, boundedPages, "Extracting page $pageIdx of $boundedPages...")
        }

        val failedPages = mutableListOf<Int>()
        var scannedCount = 0
        extractedPages.forEach { page ->
            if (page.isScannedLikely) scannedCount++
            if (page.text.isBlank()) failedPages.add(page.pageNumber)
        }

        val chunks = chunkPages(extractedPages)
        val extractedStatus = when {
            chunks.isNotEmpty() && scannedCount == 0 -> "LOCAL_TEXT"
            chunks.isNotEmpty() && scannedCount > 0 -> "PARTIAL"
            else -> "NONE"
        }

        val preview = extractedPages
            .filter { it.text.isNotBlank() }
            .take(3)
            .joinToString("\n\n") { "--- Page ${it.pageNumber} ---\n${it.text.take(500)}" }
            .ifBlank { "Scanned/image-based PDF detected ($pageCount pages). Students can still read the PDF visually in the built-in PDF viewer." }

        DocumentProcessingResult(
            originalFileName = fileName,
            fileType = "application/pdf",
            fileSize = actualSize,
            contentHash = hashHex,
            localCachedPath = finalFile.absolutePath,
            pageCount = pageCount,
            failedPages = failedPages,
            scannedPagesCount = scannedCount,
            extractedTextStatus = extractedStatus,
            chunks = chunks,
            previewText = preview
        )
    }

    private suspend fun extractPdfPagesLocally(
        pdfBytes: ByteArray,
        pageCount: Int,
        onPageProgress: (Int) -> Unit
    ): List<ExtractedPage> {
        val streamTexts = mutableListOf<String>()
        val raw = String(pdfBytes, Charsets.ISO_8859_1)

        var searchIndex = 0
        var streamCounter = 0
        while (searchIndex < raw.length) {
            coroutineContext.ensureActive()
            val streamStart = raw.indexOf("stream", searchIndex)
            if (streamStart == -1) break

            val dictStart = maxOf(0, streamStart - 400)
            val dictWindow = raw.substring(dictStart, streamStart)
            val isFlate = dictWindow.contains("/FlateDecode")
            val isImage = dictWindow.contains("/Subtype /Image") || dictWindow.contains("/Subtype/Image")

            var dataStart = streamStart + 6
            if (dataStart < raw.length && raw[dataStart] == '\r') dataStart++
            if (dataStart < raw.length && raw[dataStart] == '\n') dataStart++

            val streamEnd = raw.indexOf("endstream", dataStart)
            if (streamEnd == -1) break

            if (!isImage && streamEnd > dataStart) {
                val slice = pdfBytes.copyOfRange(dataStart, streamEnd)
                val decoded = if (isFlate) inflateSafely(slice) else slice
                if (decoded != null) {
                    val contentStr = String(decoded, Charsets.ISO_8859_1)
                    if (contentStr.contains("BT") && (contentStr.contains("Tj") || contentStr.contains("TJ"))) {
                        val text = parsePdfTextOperators(contentStr)
                        if (text.length >= 12) {
                            streamTexts.add(text)
                        }
                    }
                }
            }
            streamCounter++
            if (streamCounter % 5 == 0) {
                onPageProgress(minOf(streamTexts.size.coerceAtLeast(1), pageCount))
            }
            searchIndex = streamEnd + 9
        }

        if (streamTexts.isEmpty()) {
            return (1..pageCount).map { pageNum ->
                ExtractedPage(pageNumber = pageNum, text = "", isScannedLikely = true)
            }
        }

        // Map extracted content streams back to 1..pageCount preserving page order
        val pages = mutableListOf<ExtractedPage>()
        if (streamTexts.size >= pageCount) {
            val perPage = streamTexts.size.toDouble() / pageCount.toDouble()
            for (p in 0 until pageCount) {
                val from = (p * perPage).toInt()
                val to = if (p == pageCount - 1) streamTexts.size else ((p + 1) * perPage).toInt().coerceAtLeast(from + 1)
                val combined = streamTexts.subList(from.coerceAtMost(streamTexts.size), to.coerceAtMost(streamTexts.size))
                    .joinToString("\n").trim()
                pages.add(ExtractedPage(p + 1, combined, combined.length < 15))
                onPageProgress(p + 1)
            }
        } else {
            for (p in 0 until pageCount) {
                val txt = streamTexts.getOrNull(p).orEmpty()
                pages.add(ExtractedPage(p + 1, txt, txt.length < 15))
                onPageProgress(p + 1)
            }
        }
        return pages
    }

    private fun inflateSafely(data: ByteArray): ByteArray? {
        return try {
            val inflater = Inflater()
            inflater.setInput(data)
            val output = ByteArrayOutputStream(data.size * 2)
            val buf = ByteArray(4096)
            var guard = 0
            while (!inflater.finished() && guard < 2000) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                output.write(buf, 0, count)
                guard++
            }
            inflater.end()
            output.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    private fun parsePdfTextOperators(stream: String): String {
        val sb = StringBuilder()
        var i = 0
        val len = stream.length
        while (i < len) {
            val c = stream[i]
            if (c == '(') {
                var depth = 1
                i++
                val token = StringBuilder()
                while (i < len && depth > 0) {
                    val ch = stream[i]
                    if (ch == '\\' && i + 1 < len) {
                        val next = stream[i + 1]
                        when (next) {
                            'n' -> token.append('\n')
                            'r' -> token.append(' ')
                            't' -> token.append(' ')
                            '(', ')', '\\' -> token.append(next)
                            else -> token.append(next)
                        }
                        i += 2
                        continue
                    } else if (ch == '(') {
                        depth++
                    } else if (ch == ')') {
                        depth--
                        if (depth == 0) {
                            i++
                            break
                        }
                    }
                    if (ch.code in 32..126 || ch == '\n') {
                        token.append(ch)
                    }
                    i++
                }
                val str = token.toString()
                if (str.isNotEmpty()) {
                    sb.append(str)
                    if (!str.endsWith(" ") && !str.endsWith("\n")) sb.append(' ')
                }
            } else {
                if (i + 2 < len && stream[i] == 'T' && (stream[i + 1] == 'd' || stream[i + 1] == 'D' || stream[i + 1] == '*')) {
                    if (sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                }
                i++
            }
        }
        return sb.toString()
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun chunkPages(pages: List<ExtractedPage>): List<IndexedChunkDraft> {
        val result = mutableListOf<IndexedChunkDraft>()
        var globalIndex = 0
        for (page in pages) {
            val clean = page.text.trim()
            if (clean.isBlank()) continue
            if (clean.length <= CHUNK_TARGET_CHARS) {
                result.add(IndexedChunkDraft(page.pageNumber, globalIndex++, clean))
            } else {
                var start = 0
                while (start < clean.length) {
                    val end = minOf(start + CHUNK_TARGET_CHARS, clean.length)
                    val piece = clean.substring(start, end).trim()
                    if (piece.isNotBlank()) {
                        result.add(IndexedChunkDraft(page.pageNumber, globalIndex++, piece))
                    }
                    if (end >= clean.length) break
                    start = (end - CHUNK_OVERLAP_CHARS).coerceAtLeast(start + 1)
                }
            }
        }
        return result
    }

    suspend fun renderPdfPageBitmap(
        filePath: String,
        pageIndex: Int,
        targetWidthPx: Int = 1080
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext null
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                        val width = (page.width * scale).toInt().coerceIn(320, 1800)
                        val height = (page.height * scale).toInt().coerceIn(320, 2600)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun parseSyllabusTextToChapters(rawText: String): List<SyllabusChapter> {
        val chapters = mutableListOf<SyllabusChapter>()
        var currentSubject = "Biology"
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

        for (line in lines) {
            val lower = line.lowercase()
            when {
                lower == "physics" || lower.startsWith("subject: physics") || lower.startsWith("section: physics") -> {
                    currentSubject = "Physics"
                    continue
                }
                lower == "chemistry" || lower.startsWith("subject: chemistry") || lower.startsWith("section: chemistry") -> {
                    currentSubject = "Chemistry"
                    continue
                }
                lower == "biology" || lower.startsWith("subject: biology") || lower.startsWith("botany") || lower.startsWith("zoology") -> {
                    currentSubject = "Biology"
                    continue
                }
            }

            // Format supported: "Chapter Name: topic1, topic2" or "1. Chapter Name - topic1, topic2"
            val cleaned = line.replace(Regex("^(\\d+[.)]|unit\\s*\\d+[:.-]?|chapter\\s*\\d+[:.-]?|[•\\-*])\\s*", RegexOption.IGNORE_CASE), "").trim()
            if (cleaned.length < 3 || cleaned.length > 180) continue

            val parts = cleaned.split(":", " - ", limit = 2)
            val chapterName = parts[0].trim().take(120)
            val topics = if (parts.size > 1) {
                parts[1].split(",", ";").map { it.trim() }.filter { it.length >= 2 }.take(12)
            } else {
                emptyList()
            }

            if (chapterName.length >= 3 && chapters.none { it.chapterName.equals(chapterName, ignoreCase = true) && it.subject == currentSubject }) {
                chapters.add(
                    SyllabusChapter(
                        id = "${currentSubject.take(3).lowercase()}_${chapters.size + 1}",
                        subject = currentSubject,
                        chapterName = chapterName,
                        topics = topics,
                        priority = "MEDIUM",
                        difficulty = "MEDIUM",
                        estimatedHours = 6,
                        recommendedRevisions = 3
                    )
                )
            }
            if (chapters.size >= 150) break
        }
        return chapters
    }

    private fun queryFileMetadata(uri: Uri): Triple<String, String, Long> {
        var name = "document.pdf"
        var size = 0L
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        return Triple(name, mime, size)
    }
}
