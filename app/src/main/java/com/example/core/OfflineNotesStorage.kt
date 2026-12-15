package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.data.model.PdfDocument
import com.example.data.model.StudyNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

private const val MAX_INLINE_PDF_BYTES = 12L * 1024L * 1024L
private const val MAX_RENDERED_PDF_PAGES = 6

enum class OfflineFileKind(val label: String) {
    PDF("PDF"),
    TEXT("Text Note"),
    IMAGE("Image Note"),
    DOCUMENT("Document")
}

sealed interface UploadedSourcePayload {
    val title: String
    val subject: String
    val kindLabel: String

    data class TextContent(
        override val title: String,
        override val subject: String,
        override val kindLabel: String,
        val text: String
    ) : UploadedSourcePayload

    data class ImagesContent(
        override val title: String,
        override val subject: String,
        override val kindLabel: String,
        val images: List<Bitmap>,
        val noteHint: String = ""
    ) : UploadedSourcePayload

    data class PdfInlineContent(
        override val title: String,
        override val subject: String,
        override val kindLabel: String = "PDF",
        val bytes: ByteArray,
        val pageCount: Long
    ) : UploadedSourcePayload
}

data class PickedFileInspection(
    val sourceUri: Uri,
    val displayTitle: String,
    val extension: String,
    val mimeType: String,
    val fileKind: OfflineFileKind,
    val sizeBytes: Long,
    val pageCount: Long,
    val textPreview: String
)

data class ImportedOfflineFileResult(
    val pdfDocument: PdfDocument,
    val extractedText: String
)

class OfflineNotesStorage(private val context: Context) {

    private val appContext = context.applicationContext
    private val _localDocs = MutableStateFlow<List<PdfDocument>>(emptyList())
    val localDocs: StateFlow<List<PdfDocument>> = _localDocs.asStateFlow()

    private val _localNotes = MutableStateFlow<List<StudyNote>>(emptyList())
    val localNotes: StateFlow<List<StudyNote>> = _localNotes.asStateFlow()

    private fun userDir(uid: String): File {
        val safeUid = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default" }
        return File(File(appContext.filesDir, "offline_notes"), safeUid).apply { mkdirs() }
    }

    private fun docsManifestFile(uid: String): File = File(userDir(uid), "manifest.json")
    private fun notesCacheFile(uid: String): File = File(userDir(uid), "notes_cache.json")

    private fun cameraCacheDir(): File = File(appContext.cacheDir, "camera_captures").apply { mkdirs() }

    fun createTempCameraCaptureUri(): Uri {
        val photoFile = File(cameraCacheDir(), "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", photoFile)
    }

    suspend fun loadForUser(uid: String) = withContext(Dispatchers.IO) {
        _localDocs.value = readDocsManifest(uid)
        _localNotes.value = readNotesCache(uid)
    }

    suspend fun inspectPickedFile(uri: Uri): PickedFileInspection = withContext(Dispatchers.IO) {
        var displayName = "Study_Note"
        var sizeBytes = 0L
        try {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        } catch (_: Exception) {
        }

        val rawMime = appContext.contentResolver.getType(uri).orEmpty()
        val extFromName = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        val extFromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(rawMime).orEmpty().lowercase(Locale.US)
        val ext = extFromName.ifBlank { extFromMime }.ifBlank { "bin" }
        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { displayName }

        val kind = classifyKind(ext, rawMime)
        var pageCount = 0L
        if (kind == OfflineFileKind.PDF) {
            try {
                appContext.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageCount = renderer.pageCount.toLong()
                    }
                }
            } catch (_: Exception) {
            }
        }

        var textPreview = ""
        if (kind == OfflineFileKind.TEXT) {
            try {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                    val buf = CharArray(8000)
                    val read = reader.read(buf)
                    if (read > 0) textPreview = String(buf, 0, read)
                }
            } catch (_: Exception) {
            }
        }

        PickedFileInspection(
            sourceUri = uri,
            displayTitle = cleanTitle,
            extension = ext,
            mimeType = rawMime,
            fileKind = kind,
            sizeBytes = sizeBytes,
            pageCount = pageCount,
            textPreview = textPreview
        )
    }

    suspend fun copyPickedFileOffline(
        uid: String,
        inspection: PickedFileInspection,
        finalTitle: String,
        subject: String,
        chapterName: String
    ): Result<ImportedOfflineFileResult> = withContext(Dispatchers.IO) {
        try {
            val docId = "pdf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ext = inspection.extension.replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { "bin" }
            val destFile = File(userDir(uid), "$docId.$ext")

            val input = appContext.contentResolver.openInputStream(inspection.sourceUri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to read the selected file from device."))

            input.use { stream ->
                FileOutputStream(destFile).use { out ->
                    stream.copyTo(out, bufferSize = 16 * 1024)
                    out.flush()
                }
            }

            val finalSize = destFile.length().coerceAtLeast(inspection.sizeBytes)
            var finalPages = inspection.pageCount
            if (inspection.fileKind == OfflineFileKind.PDF && finalPages <= 0L) {
                try {
                    ParcelFileDescriptor.open(destFile, ParcelFileDescriptor.MODE_READ_ONLY)?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            finalPages = renderer.pageCount.toLong()
                        }
                    }
                } catch (_: Exception) {
                }
            }

            val extractedText = if (inspection.fileKind == OfflineFileKind.TEXT) {
                readTextSafely(destFile)
            } else {
                ""
            }

            val safeTitle = finalTitle.trim().ifBlank { inspection.displayTitle }.take(200)
            val safeFileTitle = if (safeTitle.endsWith(".$ext", ignoreCase = true)) safeTitle else "$safeTitle.$ext"

            val doc = PdfDocument(
                id = docId,
                userId = uid,
                title = safeFileTitle.take(200),
                subject = subject.ifBlank { "Physics" }.take(60),
                chapterName = chapterName.ifBlank { "General Reference" }.take(160),
                uriString = Uri.fromFile(destFile).toString(),
                pageCount = finalPages.coerceIn(0L, 5000L),
                sizeBytes = finalSize.coerceIn(0L, 500_000_000L)
            )

            val updated = listOf(doc) + readDocsManifest(uid).filterNot { it.id == doc.id }
            writeDocsManifest(uid, updated)
            _localDocs.value = updated

            Result.success(ImportedOfflineFileResult(pdfDocument = doc, extractedText = extractedText))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeLocalDoc(uid: String, docId: String) = withContext(Dispatchers.IO) {
        val dir = userDir(uid)
        dir.listFiles()?.forEach { file ->
            if (file.nameWithoutExtension == docId) {
                file.delete()
            }
        }
        val updated = readDocsManifest(uid).filterNot { it.id == docId }
        writeDocsManifest(uid, updated)
        _localDocs.value = updated
    }

    suspend fun cacheRemoteDocsMetadata(uid: String, remoteDocs: List<PdfDocument>) = withContext(Dispatchers.IO) {
        val currentLocal = readDocsManifest(uid)
        val localById = currentLocal.associateBy { it.id }
        val merged = (remoteDocs.map { remote ->
            val local = localById[remote.id]
            val localFile = resolveLocalFile(uid, remote)
            if (localFile != null && localFile.exists()) {
                remote.copy(uriString = Uri.fromFile(localFile).toString())
            } else if (local != null) {
                remote.copy(uriString = local.uriString)
            } else {
                remote
            }
        } + currentLocal.filter { l -> remoteDocs.none { it.id == l.id } })
        writeDocsManifest(uid, merged)
        _localDocs.value = merged
    }

    suspend fun cacheNotesOffline(uid: String, notesList: List<StudyNote>) = withContext(Dispatchers.IO) {
        writeNotesCache(uid, notesList)
        _localNotes.value = notesList
    }

    suspend fun upsertOfflineNote(uid: String, note: StudyNote): StudyNote = withContext(Dispatchers.IO) {
        val id = note.id.ifBlank { "note_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val saved = note.copy(id = id, userId = uid)
        val updated = listOf(saved) + readNotesCache(uid).filterNot { it.id == id }
        writeNotesCache(uid, updated)
        _localNotes.value = updated
        saved
    }

    suspend fun deleteOfflineNote(uid: String, noteId: String) = withContext(Dispatchers.IO) {
        val updated = readNotesCache(uid).filterNot { it.id == noteId }
        writeNotesCache(uid, updated)
        _localNotes.value = updated
    }

    suspend fun clearUserFiles(uid: String) = withContext(Dispatchers.IO) {
        userDir(uid).deleteRecursively()
        _localDocs.value = emptyList()
        _localNotes.value = emptyList()
    }

    fun resolveLocalFile(uid: String, doc: PdfDocument): File? {
        if (doc.uriString.startsWith("file://")) {
            val path = Uri.parse(doc.uriString).path
            if (!path.isNullOrBlank()) {
                val f = File(path)
                if (f.exists()) return f
            }
        }
        val dir = userDir(uid)
        return dir.listFiles()?.firstOrNull {
            it.name != "manifest.json" && it.name != "notes_cache.json" && it.nameWithoutExtension == doc.id
        }
    }

    fun isAvailableOffline(uid: String, doc: PdfDocument): Boolean {
        val local = resolveLocalFile(uid, doc)
        if (local != null && local.exists()) return true
        return false
    }

    fun detectFileKind(uid: String, doc: PdfDocument): OfflineFileKind {
        val local = resolveLocalFile(uid, doc)
        val extFromFile = local?.extension?.lowercase(Locale.US).orEmpty()
        val extFromTitle = doc.title.substringAfterLast('.', "").lowercase(Locale.US)
        val ext = extFromFile.ifBlank { extFromTitle }
        return classifyKind(ext, "")
    }

    fun readTextSafely(file: File): String {
        return try {
            file.bufferedReader(Charsets.UTF_8).use { reader ->
                val maxChars = 60_000
                val buf = CharArray(maxChars)
                val read = reader.read(buf)
                if (read > 0) String(buf, 0, read) else ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun prepareSourcePayload(uid: String, doc: PdfDocument): Result<UploadedSourcePayload> =
        withContext(Dispatchers.IO) {
            try {
                val localFile = resolveLocalFile(uid, doc)
                val kind = detectFileKind(uid, doc)
                val ext = localFile?.extension?.lowercase(Locale.US)
                    ?.ifBlank { doc.title.substringAfterLast('.', "").lowercase(Locale.US) }
                    .orEmpty()

                when (kind) {
                    OfflineFileKind.TEXT -> {
                        val txt = when {
                            localFile != null && localFile.exists() -> readTextSafely(localFile)
                            doc.uriString.isNotBlank() -> readTextFromUri(Uri.parse(doc.uriString))
                            else -> ""
                        }.trim()
                        if (txt.isBlank()) {
                            Result.failure(IllegalStateException("This text file appears empty or unavailable on this device."))
                        } else {
                            Result.success(
                                UploadedSourcePayload.TextContent(
                                    title = doc.title,
                                    subject = doc.subject,
                                    kindLabel = "Text Note",
                                    text = txt.take(45_000)
                                )
                            )
                        }
                    }

                    OfflineFileKind.IMAGE -> {
                        val bmp = when {
                            localFile != null && localFile.exists() -> decodeSampledBitmapFromFile(localFile, 1500)
                            doc.uriString.isNotBlank() -> decodeSampledBitmapFromUri(Uri.parse(doc.uriString), 1500)
                            else -> null
                        }
                        if (bmp == null) {
                            Result.failure(IllegalStateException("Unable to read image '${doc.title}' on this device."))
                        } else {
                            Result.success(
                                UploadedSourcePayload.ImagesContent(
                                    title = doc.title,
                                    subject = doc.subject,
                                    kindLabel = "Image Note",
                                    images = listOf(bmp)
                                )
                            )
                        }
                    }

                    OfflineFileKind.PDF -> {
                        val bytes = when {
                            localFile != null && localFile.exists() && localFile.length() in 1L..MAX_INLINE_PDF_BYTES ->
                                localFile.readBytes()
                            doc.uriString.isNotBlank() && doc.sizeBytes <= MAX_INLINE_PDF_BYTES ->
                                readBytesFromUriLimited(Uri.parse(doc.uriString), MAX_INLINE_PDF_BYTES)
                            else -> null
                        }
                        if (bytes != null && bytes.isNotEmpty()) {
                            Result.success(
                                UploadedSourcePayload.PdfInlineContent(
                                    title = doc.title,
                                    subject = doc.subject,
                                    bytes = bytes,
                                    pageCount = doc.pageCount
                                )
                            )
                        } else {
                            val rendered = renderPdfPages(
                                pfd = when {
                                    localFile != null && localFile.exists() ->
                                        ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY)
                                    doc.uriString.isNotBlank() ->
                                        appContext.contentResolver.openFileDescriptor(Uri.parse(doc.uriString), "r")
                                    else -> null
                                }
                            )
                            if (rendered.isEmpty()) {
                                Result.failure(IllegalStateException("Unable to read PDF '${doc.title}'. Please ensure it is saved offline or under 12 MB."))
                            } else {
                                Result.success(
                                    UploadedSourcePayload.ImagesContent(
                                        title = doc.title,
                                        subject = doc.subject,
                                        kindLabel = "PDF Pages",
                                        images = rendered,
                                        noteHint = "Rendered first ${rendered.size} pages of ${doc.title}."
                                    )
                                )
                            }
                        }
                    }

                    OfflineFileKind.DOCUMENT -> {
                        val docBytes = when {
                            localFile != null && localFile.exists() && localFile.length() <= MAX_INLINE_PDF_BYTES ->
                                localFile.readBytes()
                            doc.uriString.isNotBlank() ->
                                readBytesFromUriLimited(Uri.parse(doc.uriString), MAX_INLINE_PDF_BYTES)
                            else -> null
                        }
                        val extracted = if (docBytes != null) {
                            extractReadableTextFromDocumentBytes(docBytes, ext)
                        } else ""
                        if (extracted.isBlank()) {
                            Result.failure(
                                IllegalStateException(
                                    "Could not read text from '${doc.title}'. Please upload a PDF, TXT/MD, DOCX, or Image file."
                                )
                            )
                        } else {
                            Result.success(
                                UploadedSourcePayload.TextContent(
                                    title = doc.title,
                                    subject = doc.subject,
                                    kindLabel = "Document",
                                    text = extracted.take(45_000)
                                )
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun prepareUriSourcePayload(
        uri: Uri,
        subjectHint: String
    ): Result<UploadedSourcePayload> = withContext(Dispatchers.IO) {
        try {
            val inspection = inspectPickedFile(uri)
            val safeSubject = subjectHint.ifBlank { "General CBSE" }
            when (inspection.fileKind) {
                OfflineFileKind.TEXT -> {
                    val txt = readTextFromUri(uri).trim()
                    if (txt.isBlank()) {
                        Result.failure(IllegalStateException("The selected text file is empty or unreadable."))
                    } else {
                        Result.success(
                            UploadedSourcePayload.TextContent(
                                title = inspection.displayTitle,
                                subject = safeSubject,
                                kindLabel = "Text File",
                                text = txt.take(45_000)
                            )
                        )
                    }
                }

                OfflineFileKind.IMAGE -> {
                    val bmp = decodeSampledBitmapFromUri(uri, 1500)
                    if (bmp == null) {
                        Result.failure(IllegalStateException("Could not decode the selected image."))
                    } else {
                        Result.success(
                            UploadedSourcePayload.ImagesContent(
                                title = inspection.displayTitle,
                                subject = safeSubject,
                                kindLabel = "Image",
                                images = listOf(bmp)
                            )
                        )
                    }
                }

                OfflineFileKind.PDF -> {
                    val bytes = readBytesFromUriLimited(uri, MAX_INLINE_PDF_BYTES)
                    if (bytes != null && bytes.isNotEmpty()) {
                        Result.success(
                            UploadedSourcePayload.PdfInlineContent(
                                title = inspection.displayTitle,
                                subject = safeSubject,
                                bytes = bytes,
                                pageCount = inspection.pageCount
                            )
                        )
                    } else {
                        val rendered = renderPdfPages(appContext.contentResolver.openFileDescriptor(uri, "r"))
                        if (rendered.isEmpty()) {
                            Result.failure(IllegalStateException("Could not read the selected PDF (ensure it is under 12 MB)."))
                        } else {
                            Result.success(
                                UploadedSourcePayload.ImagesContent(
                                    title = inspection.displayTitle,
                                    subject = safeSubject,
                                    kindLabel = "PDF Pages",
                                    images = rendered,
                                    noteHint = "Rendered first ${rendered.size} pages of ${inspection.displayTitle}."
                                )
                            )
                        }
                    }
                }

                OfflineFileKind.DOCUMENT -> {
                    val bytes = readBytesFromUriLimited(uri, MAX_INLINE_PDF_BYTES)
                    val extracted = if (bytes != null) {
                        extractReadableTextFromDocumentBytes(bytes, inspection.extension)
                    } else ""
                    if (extracted.isBlank()) {
                        Result.failure(
                            IllegalStateException("Unsupported document format (.${inspection.extension}). Please pick a PDF, TXT/MD, DOCX, or Image.")
                        )
                    } else {
                        Result.success(
                            UploadedSourcePayload.TextContent(
                                title = inspection.displayTitle,
                                subject = safeSubject,
                                kindLabel = "Document",
                                text = extracted.take(45_000)
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun readTextFromUri(uri: Uri): String {
        return try {
            appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val buf = CharArray(50_000)
                val read = reader.read(buf)
                if (read > 0) String(buf, 0, read) else ""
            } ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun readBytesFromUriLimited(uri: Uri, maxBytes: Long): ByteArray? {
        return try {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) return null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun renderPdfPages(pfd: ParcelFileDescriptor?): List<Bitmap> {
        if (pfd == null) return emptyList()
        val pages = mutableListOf<Bitmap>()
        try {
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(MAX_RENDERED_PDF_PAGES)
                    for (idx in 0 until count) {
                        renderer.openPage(idx).use { page ->
                            val w = page.width.coerceIn(480, 1100)
                            val h = page.height.coerceIn(600, 1500)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pages += bmp
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return pages
    }

    private fun extractReadableTextFromDocumentBytes(bytes: ByteArray, ext: String): String {
        if (ext == "docx" || (bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte())) {
            try {
                ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                            val xml = zis.bufferedReader(Charsets.UTF_8).readText()
                            return xml
                                .replace(Regex("</w:p>"), "\n")
                                .replace(Regex("<[^>]+>"), " ")
                                .replace("&amp;", "&")
                                .replace("&lt;", "<")
                                .replace("&gt;", ">")
                                .replace(Regex("[ \\t]+"), " ")
                                .replace(Regex("\\n{3,}"), "\n\n")
                                .trim()
                        }
                        entry = zis.nextEntry
                    }
                }
            } catch (_: Exception) {
            }
        }
        val rawText = String(bytes, Charsets.UTF_8)
        val printableRatio = rawText.take(500).count { !it.isISOControl() || it == '\n' || it == '\t' }
            .toFloat() / rawText.take(500).length.coerceAtLeast(1)
        return if (printableRatio > 0.85f) rawText.trim() else ""
    }

    private fun decodeSampledBitmapFromFile(file: File, maxDim: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            opts.inSampleSize = computeSampleSize(opts.outWidth, opts.outHeight, maxDim)
            opts.inJustDecodeBounds = false
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledBitmapFromUri(uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            opts.inSampleSize = computeSampleSize(opts.outWidth, opts.outHeight, maxDim)
            opts.inJustDecodeBounds = false
            appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Exception) {
            null
        }
    }

    private fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while (width / sample > maxDim || height / sample > maxDim) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    fun getShareableUri(uid: String, doc: PdfDocument): Uri? {
        val local = resolveLocalFile(uid, doc)
        if (local != null && local.exists()) {
            return FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", local)
        }
        return if (doc.uriString.isNotBlank()) Uri.parse(doc.uriString) else null
    }

    fun guessMimeType(uid: String, doc: PdfDocument): String {
        val local = resolveLocalFile(uid, doc)
        val ext = local?.extension?.lowercase(Locale.US)
            ?.ifBlank { doc.title.substringAfterLast('.', "").lowercase(Locale.US) }
            ?: "pdf"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: when (detectFileKind(uid, doc)) {
                OfflineFileKind.PDF -> "application/pdf"
                OfflineFileKind.TEXT -> "text/plain"
                OfflineFileKind.IMAGE -> "image/*"
                OfflineFileKind.DOCUMENT -> "*/*"
            }
    }

    private fun classifyKind(ext: String, mimeType: String): OfflineFileKind {
        val lowerMime = mimeType.lowercase(Locale.US)
        return when {
            ext == "pdf" || lowerMime == "application/pdf" -> OfflineFileKind.PDF
            ext in setOf("txt", "md", "markdown", "csv", "json", "log") || lowerMime.startsWith("text/") -> OfflineFileKind.TEXT
            ext in setOf("jpg", "jpeg", "png", "webp", "bmp", "gif") || lowerMime.startsWith("image/") -> OfflineFileKind.IMAGE
            else -> OfflineFileKind.DOCUMENT
        }
    }

    private fun readDocsManifest(uid: String): List<PdfDocument> {
        val file = docsManifestFile(uid)
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PdfDocument(
                    id = o.optString("id"),
                    userId = o.optString("userId", uid),
                    title = o.optString("title"),
                    subject = o.optString("subject", "Physics"),
                    chapterName = o.optString("chapterName", "General"),
                    uriString = o.optString("uriString"),
                    pageCount = o.optLong("pageCount", 0L),
                    sizeBytes = o.optLong("sizeBytes", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeDocsManifest(uid: String, docs: List<PdfDocument>) {
        try {
            val arr = JSONArray()
            docs.forEach { d ->
                arr.put(
                    JSONObject().apply {
                        put("id", d.id)
                        put("userId", d.userId.ifBlank { uid })
                        put("title", d.title)
                        put("subject", d.subject)
                        put("chapterName", d.chapterName)
                        put("uriString", d.uriString)
                        put("pageCount", d.pageCount)
                        put("sizeBytes", d.sizeBytes)
                    }
                )
            }
            docsManifestFile(uid).writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun readNotesCache(uid: String): List<StudyNote> {
        val file = notesCacheFile(uid)
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StudyNote(
                    id = o.optString("id"),
                    userId = o.optString("userId", uid),
                    title = o.optString("title"),
                    content = o.optString("content"),
                    subject = o.optString("subject", "Physics"),
                    chapterName = o.optString("chapterName", "General"),
                    pinned = o.optBoolean("pinned", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeNotesCache(uid: String, notesList: List<StudyNote>) {
        try {
            val arr = JSONArray()
            notesList.forEach { n ->
                arr.put(
                    JSONObject().apply {
                        put("id", n.id)
                        put("userId", n.userId.ifBlank { uid })
                        put("title", n.title)
                        put("content", n.content)
                        put("subject", n.subject)
                        put("chapterName", n.chapterName)
                        put("pinned", n.pinned)
                    }
                )
            }
            notesCacheFile(uid).writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
