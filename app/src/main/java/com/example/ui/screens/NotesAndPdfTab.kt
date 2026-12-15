package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.OfflineFileKind
import com.example.core.PickedFileInspection
import com.example.data.model.AcademicCatalog
import com.example.data.model.PdfDocument
import com.example.data.model.StudyNote
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.PostAdd
import com.example.ui.components.DirectQuestionUploadCard
import com.example.ui.components.DirectQuestionUploadDialog
import com.example.ui.components.DirectUploadMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FileGenerationResultDialogHost
import com.example.ui.components.rememberCameraCaptureLauncher
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay

@Composable
fun NotesAndPdfTab(
    viewModel: StudyViewModel,
    onOpenMockTests: () -> Unit = {}
) {
    val context = LocalContext.current
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val pdfDocs by viewModel.pdfDocs.collectAsStateWithLifecycle()

    // 0 = All, 1 = Personal Notes, 2 = Uploaded Files
    var viewMode by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var subjectFilter by remember { mutableStateOf("All") }
    var editingNote by remember { mutableStateOf<StudyNote?>(null) }
    var viewingFile by remember { mutableStateOf<PdfDocument?>(null) }
    var pendingPickedFile by remember { mutableStateOf<PickedFileInspection?>(null) }
    var directUploadInitialMode by remember { mutableStateOf<DirectUploadMode?>(null) }
    var showDirectImport by remember { mutableStateOf(false) }
    var cameraPermissionDenied by remember { mutableStateOf(false) }

    val quickCameraLauncher = rememberCameraCaptureLauncher(
        viewModel = viewModel,
        onCaptured = { uri ->
            cameraPermissionDenied = false
            viewModel.extractDirectQuestionsFromUri(
                uri = uri,
                subjectHint = if (subjectFilter == "All") "Physics" else subjectFilter,
                isCameraCapture = true
            )
        },
        onPermissionDenied = {
            cameraPermissionDenied = true
        }
    )

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.inspectPickedNoteFile(uri) { inspected ->
                pendingPickedFile = inspected
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectPickedNoteFile(uri) { inspected ->
                pendingPickedFile = inspected
            }
        }
    }

    val subjects = listOf("All") + AcademicCatalog.allSubjects.take(6)

    val filteredNotes = remember(notes, searchQuery, subjectFilter) {
        notes.filter { n ->
            (subjectFilter == "All" || n.subject == subjectFilter) &&
                (searchQuery.isBlank() ||
                    n.title.contains(searchQuery, ignoreCase = true) ||
                    n.content.contains(searchQuery, ignoreCase = true) ||
                    n.chapterName.contains(searchQuery, ignoreCase = true))
        }.sortedByDescending { it.pinned }
    }

    val filteredDocs = remember(pdfDocs, searchQuery, subjectFilter) {
        pdfDocs.filter { d ->
            (subjectFilter == "All" || d.subject == subjectFilter) &&
                (searchQuery.isBlank() ||
                    d.title.contains(searchQuery, ignoreCase = true) ||
                    d.chapterName.contains(searchQuery, ignoreCase = true) ||
                    d.subject.contains(searchQuery, ignoreCase = true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Offline Banner + Primary Upload/New Note Controls
        item {
            Surface(
                color = SuccessGreen.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.OfflinePin,
                        contentDescription = "Offline ready",
                        tint = SuccessGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Notes & uploaded files (PDF, TXT, MD, Images, Docs) stay copied safely in StudyX for offline access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upload_note_file_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upload_note_image_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Photo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { editingNote = StudyNote(subject = "Physics", chapterName = "General") },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_note_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Note", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDirectImport = !showDirectImport }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Filled.PostAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    "Import Questions Directly",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "From Text, Camera, or Uploaded Files",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = { showDirectImport = !showDirectImport }) {
                            Text(if (showDirectImport) "Hide" else "Open")
                        }
                    }
                    AnimatedVisibility(visible = showDirectImport) {
                        Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                            DirectQuestionUploadCard(
                                title = "Direct Question Studio",
                                subtitle = "Pick questions from pasted text, camera capture, or your files.",
                                onOpenMode = { mode -> directUploadInitialMode = mode },
                                onQuickCamera = quickCameraLauncher
                            )
                        }
                    }
                }
            }
            if (cameraPermissionDenied) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Camera permission denied. Enable Camera access in Settings or use Text / File upload.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRose
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search notes & uploaded files...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notes_files_search_input"),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = viewMode == 0,
                        onClick = { viewMode = 0 },
                        label = { Text("All (${notes.size + pdfDocs.size})") },
                        modifier = Modifier.testTag("all_notes_files_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = viewMode == 1,
                        onClick = { viewMode = 1 },
                        label = { Text("Notes (${notes.size})") },
                        modifier = Modifier.testTag("notes_mode_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = viewMode == 2,
                        onClick = { viewMode = 2 },
                        label = { Text("Uploaded Files (${pdfDocs.size})") },
                        modifier = Modifier.testTag("pdf_mode_chip")
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(subjects) { s ->
                    FilterChip(
                        selected = subjectFilter == s,
                        onClick = { subjectFilter = s },
                        label = { Text(s) }
                    )
                }
            }
        }

        val showFiles = viewMode == 0 || viewMode == 2
        val showNotes = viewMode == 0 || viewMode == 1

        if ((showFiles && filteredDocs.isEmpty()) && (showNotes && filteredNotes.isEmpty())) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.FolderOpen,
                    title = "No Notes or Files Yet",
                    message = "Upload PDFs, text notes, or photos from your phone's Files section, or write a new study note — everything stays accessible offline.",
                    actionLabel = "Upload from Files",
                    onAction = { filePicker.launch(arrayOf("*/*")) }
                )
            }
        } else {
            if (showFiles && filteredDocs.isNotEmpty()) {
                item {
                    Text(
                        "Uploaded Files (${filteredDocs.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(filteredDocs, key = { "file_${it.id}" }) { doc ->
                    UploadedFileCard(
                        doc = doc,
                        fileKind = viewModel.getFileKind(doc),
                        isOffline = viewModel.isFileAvailableOffline(doc),
                        onClick = { viewingFile = doc },
                        onExtractDirectQuestions = { viewModel.extractDirectQuestionsFromDoc(doc) },
                        onGenerateQuestions = { viewModel.generateImportantQuestionsFromDoc(doc) },
                        onGenerateMockTest = {
                            viewModel.generateMockTestFromDoc(
                                doc = doc,
                                onReadyToLaunch = onOpenMockTests
                            )
                        },
                        onDelete = { viewModel.deletePdfDocument(doc.id) }
                    )
                }
            }

            if (showNotes && filteredNotes.isNotEmpty()) {
                item {
                    Text(
                        "Personal Study Notes (${filteredNotes.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(filteredNotes, key = { "note_${it.id}" }) { note ->
                    PersonalNoteCard(
                        note = note,
                        onClick = { editingNote = note },
                        onPinToggle = { viewModel.saveNote(note.copy(pinned = !note.pinned)) },
                        onDelete = { viewModel.deleteNote(note.id) }
                    )
                }
            }
        }
    }

    // Note Editor Dialog with Offline-Safe Auto-Save & AI Explain
    editingNote?.let { initialNote ->
        var noteId by remember(initialNote) { mutableStateOf(initialNote.id) }
        var title by remember(initialNote) { mutableStateOf(initialNote.title) }
        var content by remember(initialNote) { mutableStateOf(initialNote.content) }
        var subject by remember(initialNote) { mutableStateOf(initialNote.subject) }
        var chapter by remember(initialNote) { mutableStateOf(initialNote.chapterName) }
        var pinned by remember(initialNote) { mutableStateOf(initialNote.pinned) }
        var autoSaveStatus by remember { mutableStateOf("") }

        LaunchedEffect(title, content, subject, chapter, pinned) {
            if (title.isBlank()) return@LaunchedEffect
            delay(1200L)
            autoSaveStatus = "Saving..."
            viewModel.saveNote(
                StudyNote(
                    id = noteId,
                    title = title,
                    content = content,
                    subject = subject,
                    chapterName = chapter,
                    pinned = pinned
                )
            ) { savedId ->
                noteId = savedId
                autoSaveStatus = "Saved Offline & Cloud"
            }
        }

        AlertDialog(
            onDismissRequest = { editingNote = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (noteId.isBlank()) "New Note" else "Edit Note")
                    if (autoSaveStatus.isNotBlank()) {
                        Text(
                            autoSaveStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AcademicCatalog.allSubjects.take(6)) { s ->
                            FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                        }
                    }
                    OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Note Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    FilterChip(selected = pinned, onClick = { pinned = !pinned }, label = { Text("Pin Important Note") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        viewModel.saveNote(
                            StudyNote(
                                id = noteId,
                                title = title,
                                content = content,
                                subject = subject,
                                chapterName = chapter,
                                pinned = pinned
                            )
                        )
                    }
                    editingNote = null
                }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { editingNote = null }) { Text("Close") } }
        )
    }

    // Organize Uploaded File Dialog (copies to internal offline storage)
    pendingPickedFile?.let { inspection ->
        var title by remember(inspection) { mutableStateOf(inspection.displayTitle) }
        var subject by remember { mutableStateOf("Physics") }
        var chapter by remember { mutableStateOf("General Reference") }
        var alsoSaveTextNote by remember(inspection) {
            mutableStateOf(inspection.fileKind == OfflineFileKind.TEXT && inspection.textPreview.isNotBlank())
        }

        AlertDialog(
            onDismissRequest = { pendingPickedFile = null },
            title = { Text("Save Uploaded Note Offline") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AcademicCatalog.allSubjects.take(6)) { s ->
                            FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                        }
                    }
                    OutlinedTextField(
                        value = chapter,
                        onValueChange = { chapter = it },
                        label = { Text("Chapter") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Type: ${inspection.fileKind.label} (.${inspection.extension}) • Size: ${formatReadableSize(inspection.sizeBytes)}" +
                            if (inspection.pageCount > 0) " • ${inspection.pageCount} pages" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (inspection.fileKind == OfflineFileKind.TEXT && inspection.textPreview.isNotBlank()) {
                        FilterChip(
                            selected = alsoSaveTextNote,
                            onClick = { alsoSaveTextNote = !alsoSaveTextNote },
                            label = { Text("Also add editable Study Note") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importNoteFileOffline(
                        inspection = inspection,
                        title = title.ifBlank { inspection.displayTitle },
                        subject = subject,
                        chapterName = chapter,
                        alsoCreateEditableNote = alsoSaveTextNote
                    )
                    pendingPickedFile = null
                }) { Text("Save Offline") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingPickedFile = null }) { Text("Cancel") }
            }
        )
    }

    viewingFile?.let { doc ->
        UploadedFileViewerDialog(
            doc = doc,
            viewModel = viewModel,
            onSavedAsNote = { viewMode = 1 },
            onGenerateImportantQuestions = { selected -> viewModel.generateImportantQuestionsFromDoc(selected) },
            onGenerateMockTest = { selected ->
                viewModel.generateMockTestFromDoc(
                    doc = selected,
                    onReadyToLaunch = onOpenMockTests
                )
            },
            onDismiss = { viewingFile = null }
        )
    }

    directUploadInitialMode?.let { initial ->
        DirectQuestionUploadDialog(
            viewModel = viewModel,
            docs = pdfDocs,
            initialMode = initial,
            initialSubject = subjectFilter,
            onDismiss = { directUploadInitialMode = null }
        )
    }

    FileGenerationResultDialogHost(
        viewModel = viewModel,
        onOpenMockTests = onOpenMockTests
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UploadedFileCard(
    doc: PdfDocument,
    fileKind: OfflineFileKind,
    isOffline: Boolean,
    onClick: () -> Unit,
    onExtractDirectQuestions: () -> Unit,
    onGenerateQuestions: () -> Unit,
    onGenerateMockTest: () -> Unit,
    onDelete: () -> Unit
) {
    val (icon, tint) = when (fileKind) {
        OfflineFileKind.PDF -> Icons.Filled.PictureAsPdf to ErrorRose
        OfflineFileKind.TEXT -> Icons.Filled.Description to MaterialTheme.colorScheme.primary
        OfflineFileKind.IMAGE -> Icons.Filled.Image to MaterialTheme.colorScheme.secondary
        OfflineFileKind.DOCUMENT -> Icons.Filled.InsertDriveFile to MaterialTheme.colorScheme.tertiary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(icon, contentDescription = fileKind.label, tint = tint, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            doc.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${doc.subject} • ${doc.chapterName} • ${formatReadableSize(doc.sizeBytes)}" +
                                if (doc.pageCount > 0) " • ${doc.pageCount}p" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isOffline) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.OfflinePin,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Available Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessGreen
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete file", tint = ErrorRose)
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AssistChip(
                    onClick = onExtractDirectQuestions,
                    leadingIcon = { Icon(Icons.Filled.PostAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Direct Qs") }
                )
                AssistChip(
                    onClick = onGenerateQuestions,
                    leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Imp. Questions") }
                )
                AssistChip(
                    onClick = onGenerateMockTest,
                    leadingIcon = { Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Mock Test") }
                )
            }
        }
    }
}

@Composable
private fun PersonalNoteCard(
    note: StudyNote,
    onClick: () -> Unit,
    onPinToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${note.subject} • ${note.chapterName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row {
                    IconButton(onClick = onPinToggle) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = "Pin note",
                            tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete note", tint = ErrorRose)
                    }
                }
            }
            if (note.content.isNotBlank()) {
                Text(
                    note.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3
                )
            }
        }
    }
}
