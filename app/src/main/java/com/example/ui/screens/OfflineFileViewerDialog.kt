package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.OfflineFileKind
import com.example.data.model.PdfDocument
import com.example.data.model.StudyNote
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun UploadedFileViewerDialog(
    doc: PdfDocument,
    viewModel: StudyViewModel,
    onSavedAsNote: () -> Unit,
    onGenerateImportantQuestions: (PdfDocument) -> Unit = {},
    onGenerateMockTest: (PdfDocument) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val fileKind = remember(doc.id, doc.uriString) { viewModel.getFileKind(doc) }
    val localFile = remember(doc.id, doc.uriString) { viewModel.resolveLocalFile(doc) }
    val isOffline = localFile != null && localFile.exists()

    var copied by remember { mutableStateOf(false) }
    var textContent by remember { mutableStateOf("") }
    var imageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(doc.id, fileKind, localFile?.absolutePath) {
        loadError = null
        when (fileKind) {
            OfflineFileKind.TEXT -> {
                textContent = withContext(Dispatchers.IO) {
                    if (localFile != null && localFile.exists()) {
                        viewModel.readOfflineTextFile(doc)
                    } else {
                        readTextFromContentUri(context, doc.uriString)
                    }
                }
                if (textContent.isBlank()) {
                    loadError = "This text file is empty or unreadable."
                }
            }
            OfflineFileKind.IMAGE -> {
                imageBitmap = withContext(Dispatchers.IO) {
                    if (localFile != null && localFile.exists()) {
                        decodeSampledBitmapFromFile(localFile, maxDim = 1600)
                    } else {
                        decodeSampledBitmapFromUri(context, doc.uriString, maxDim = 1600)
                    }
                }
                if (imageBitmap == null) {
                    loadError = "Unable to decode this image offline."
                }
            }
            else -> Unit
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(doc.title, maxLines = 2)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (isOffline) SuccessGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isOffline) {
                                Icon(
                                    Icons.Filled.OfflinePin,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = if (isOffline) "Saved Offline" else "Device URI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOffline) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        "${doc.subject} • ${doc.chapterName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (fileKind) {
                    OfflineFileKind.PDF -> {
                        PdfPagesSection(doc = doc, localFile = localFile)
                    }
                    OfflineFileKind.TEXT -> {
                        if (loadError != null) {
                            Text(loadError!!, color = ErrorRose, style = MaterialTheme.typography.bodySmall)
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 140.dp, max = 320.dp)
                            ) {
                                Text(
                                    text = textContent,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(textContent))
                                        copied = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (copied) "Copied" else "Copy")
                                }
                                Button(
                                    onClick = {
                                        viewModel.saveNote(
                                            StudyNote(
                                                title = doc.title.substringBeforeLast('.'),
                                                content = textContent.take(20_000),
                                                subject = doc.subject,
                                                chapterName = doc.chapterName
                                            )
                                        )
                                        onSavedAsNote()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("To Note")
                                }
                            }
                        }
                    }
                    OfflineFileKind.IMAGE -> {
                        if (loadError != null) {
                            Text(loadError!!, color = ErrorRose, style = MaterialTheme.typography.bodySmall)
                        } else if (imageBitmap != null) {
                            Image(
                                bitmap = imageBitmap!!.asImageBitmap(),
                                contentDescription = "Uploaded handwritten or photo note",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 340.dp)
                            )
                        } else {
                            Text("Loading image offline...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OfflineFileKind.DOCUMENT -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(doc.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Size: ${formatReadableSize(doc.sizeBytes)} • Saved on device for offline access",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Generate Study Material Directly from This File/Image
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onGenerateImportantQuestions(doc)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Imp. Questions", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onGenerateMockTest(doc)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mock Test", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Open Externally & Share Offline Copy Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { openOfflineFileExternally(context, doc, viewModel) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open App", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { shareOfflineFile(context, doc, viewModel) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun PdfPagesSection(doc: PdfDocument, localFile: File?) {
    val context = LocalContext.current
    var pageIndex by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(0) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var renderError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(doc.uriString, localFile?.absolutePath, pageIndex) {
        val pfd: ParcelFileDescriptor? = try {
            if (localFile != null && localFile.exists()) {
                ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                context.contentResolver.openFileDescriptor(Uri.parse(doc.uriString), "r")
            }
        } catch (e: Exception) {
            renderError = "Unable to open PDF (${e.localizedMessage ?: "file unavailable"})."
            null
        }
        var renderer: PdfRenderer? = null
        try {
            if (pfd != null) {
                renderer = PdfRenderer(pfd)
                totalPages = renderer.pageCount
                if (totalPages > 0) {
                    val safeIdx = pageIndex.coerceIn(0, totalPages - 1)
                    renderer.openPage(safeIdx).use { page ->
                        val bmp = Bitmap.createBitmap(
                            (page.width * 2).coerceIn(320, 1400),
                            (page.height * 2).coerceIn(420, 1900),
                            Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        renderedBitmap = bmp
                        renderError = null
                    }
                }
            }
        } catch (e: Exception) {
            renderError = "Failed to render PDF page: ${e.localizedMessage ?: "Unsupported file"}"
        }
        onDispose {
            try {
                renderer?.close()
            } catch (_: Exception) {
            }
            try {
                pfd?.close()
            } catch (_: Exception) {
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (renderError != null) {
            Text(renderError!!, style = MaterialTheme.typography.bodySmall, color = ErrorRose)
        } else if (renderedBitmap != null) {
            Image(
                bitmap = renderedBitmap!!.asImageBitmap(),
                contentDescription = "PDF page preview",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
            )
        } else {
            Text("Loading PDF page...", style = MaterialTheme.typography.bodySmall)
        }
        if (totalPages > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous page")
                }
                Text("Page ${pageIndex + 1} / $totalPages", fontWeight = FontWeight.Medium)
                IconButton(onClick = { if (pageIndex < totalPages - 1) pageIndex++ }, enabled = pageIndex < totalPages - 1) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Next page")
                }
            }
        }
    }
}

private fun openOfflineFileExternally(context: Context, doc: PdfDocument, viewModel: StudyViewModel) {
    val shareUri = viewModel.getShareableFileUri(doc) ?: return
    val mime = viewModel.guessMimeType(doc)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(shareUri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Open ${doc.title}"))
    }
}

private fun shareOfflineFile(context: Context, doc: PdfDocument, viewModel: StudyViewModel) {
    val shareUri = viewModel.getShareableFileUri(doc) ?: return
    val mime = viewModel.guessMimeType(doc)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, shareUri)
        putExtra(Intent.EXTRA_SUBJECT, doc.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share ${doc.title}"))
    }
}

private fun readTextFromContentUri(context: Context, uriString: String): String {
    if (uriString.isBlank()) return ""
    return try {
        context.contentResolver.openInputStream(Uri.parse(uriString))?.bufferedReader(Charsets.UTF_8)?.use { reader ->
            val buf = CharArray(50_000)
            val read = reader.read(buf)
            if (read > 0) String(buf, 0, read) else ""
        } ?: ""
    } catch (_: Exception) {
        ""
    }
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

private fun decodeSampledBitmapFromUri(context: Context, uriString: String, maxDim: Int): Bitmap? {
    if (uriString.isBlank()) return null
    return try {
        val uri = Uri.parse(uriString)
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        opts.inSampleSize = computeSampleSize(opts.outWidth, opts.outHeight, maxDim)
        opts.inJustDecodeBounds = false
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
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

fun formatReadableSize(bytes: Long): String {
    if (bytes <= 0L) return "Saved"
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) {
        String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
    } else {
        "${kb.toLong().coerceAtLeast(1)} KB"
    }
}
