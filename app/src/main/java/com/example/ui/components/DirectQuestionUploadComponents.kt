package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.OfflineFileKind
import com.example.data.model.AcademicCatalog
import com.example.data.model.PdfDocument
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.ErrorRose

enum class DirectUploadMode(val label: String) {
    TEXT("Text"),
    CAMERA("Camera"),
    FILE("File")
}

@Composable
fun rememberCameraCaptureLauncher(
    viewModel: StudyViewModel,
    onCaptured: (Uri) -> Unit,
    onPermissionDenied: () -> Unit = {}
): () -> Unit {
    val context = LocalContext.current
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            onCaptured(uri)
        }
        pendingCaptureUri = null
    }

    val launchCameraNow = {
        val uri = viewModel.createCameraCaptureUri()
        pendingCaptureUri = uri
        takePictureLauncher.launch(uri)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraNow()
        } else {
            onPermissionDenied()
        }
    }

    return {
        val hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPermission) {
            launchCameraNow()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
}

@Composable
fun DirectQuestionUploadCard(
    title: String = "Upload Direct Questions",
    subtitle: String = "Add your own questions directly using pasted text, camera capture, or the files section.",
    onOpenMode: (DirectUploadMode) -> Unit,
    onQuickCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.PostAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenMode(DirectUploadMode.TEXT) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("direct_upload_text_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Text", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onQuickCamera,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("direct_upload_camera_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Camera", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { onOpenMode(DirectUploadMode.FILE) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("direct_upload_file_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun DirectQuestionUploadDialog(
    viewModel: StudyViewModel,
    docs: List<PdfDocument>,
    initialMode: DirectUploadMode = DirectUploadMode.TEXT,
    initialSubject: String = "Physics",
    onDismiss: () -> Unit
) {
    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var subject by remember(initialSubject) {
        mutableStateOf(
            if (initialSubject == "All" || initialSubject == "General CBSE") "Physics" else initialSubject
        )
    }
    var topicHint by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }
    var selectedDoc by remember(docs) { mutableStateOf(docs.firstOrNull()) }
    var cameraDenied by remember { mutableStateOf(false) }

    val launchCamera = rememberCameraCaptureLauncher(
        viewModel = viewModel,
        onCaptured = { uri ->
            cameraDenied = false
            onDismiss()
            viewModel.extractDirectQuestionsFromUri(
                uri = uri,
                subjectHint = subject,
                isCameraCapture = true
            )
        },
        onPermissionDenied = {
            cameraDenied = true
        }
    )

    val pickFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onDismiss()
            viewModel.extractDirectQuestionsFromUri(
                uri = uri,
                subjectHint = subject,
                isCameraCapture = false
            )
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onDismiss()
            viewModel.extractDirectQuestionsFromUri(
                uri = uri,
                subjectHint = subject,
                isCameraCapture = false
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Upload Direct Questions")
                Text(
                    "Extract & select exact questions from text, camera, or files",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DirectUploadMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            leadingIcon = {
                                Icon(
                                    when (m) {
                                        DirectUploadMode.TEXT -> Icons.Filled.EditNote
                                        DirectUploadMode.CAMERA -> Icons.Filled.CameraAlt
                                        DirectUploadMode.FILE -> Icons.Filled.FolderOpen
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(m.label) },
                            modifier = Modifier.testTag("direct_mode_${m.name.lowercase()}_chip")
                        )
                    }
                }

                Text("Subject", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AcademicCatalog.allSubjects.take(6)) { s ->
                        FilterChip(
                            selected = subject == s,
                            onClick = { subject = s },
                            label = { Text(s) }
                        )
                    }
                }

                when (mode) {
                    DirectUploadMode.TEXT -> {
                        OutlinedTextField(
                            value = topicHint,
                            onValueChange = { topicHint = it },
                            label = { Text("Chapter / Worksheet Name (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = rawText,
                            onValueChange = { rawText = it },
                            label = { Text("Paste or type questions here") },
                            placeholder = {
                                Text("Example:\nQ1. State Gauss's law.\nAns: Total flux = q / ε₀\n\nQ2. SI unit of electric flux?\nA) N·m²/C  B) V/m\nAns: A")
                            },
                            minLines = 5,
                            maxLines = 8,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("direct_text_questions_input")
                        )
                        Text(
                            "Paste a single question or an entire question list. Separate multiple questions with blank lines or numbers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    DirectUploadMode.CAMERA -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Snap a Question Paper, Textbook Page, or Worksheet",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "StudyX reads the photo, extracts every visible question with its options/answers, and lets you select which ones to save or test.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (cameraDenied) {
                                    Text(
                                        "Camera permission was denied. Enable Camera access in Settings or pick an existing photo below.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorRose
                                    )
                                }
                                Button(
                                    onClick = launchCamera,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("launch_camera_direct_upload_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Camera & Capture")
                                }
                                OutlinedButton(
                                    onClick = {
                                        pickPhotoLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pick Existing Photo")
                                }
                            }
                        }
                    }

                    DirectUploadMode.FILE -> {
                        if (docs.isNotEmpty()) {
                            Text("Select from Your Files Section", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(docs, key = { it.id }) { doc ->
                                    val kind = viewModel.getFileKind(doc)
                                    FilterChip(
                                        selected = selectedDoc?.id == doc.id,
                                        onClick = { selectedDoc = doc },
                                        leadingIcon = {
                                            Icon(
                                                when (kind) {
                                                    OfflineFileKind.PDF -> Icons.Filled.PictureAsPdf
                                                    OfflineFileKind.IMAGE -> Icons.Filled.Image
                                                    else -> Icons.Filled.Description
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(doc.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    )
                                }
                            }
                            selectedDoc?.let { doc ->
                                Button(
                                    onClick = {
                                        onDismiss()
                                        viewModel.extractDirectQuestionsFromDoc(doc)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("extract_direct_from_saved_file_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Extract Questions from File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Text(
                                "No files saved in your Files section yet. Pick a PDF, document, or text file from your device below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedButton(
                            onClick = { pickFileLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_device_file_direct_upload_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick PDF / Document / Text File")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (mode == DirectUploadMode.TEXT) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            onDismiss()
                            viewModel.extractDirectQuestionsFromText(
                                rawText = rawText,
                                subjectHint = subject,
                                topicHint = topicHint
                            )
                        },
                        enabled = rawText.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extract_direct_text_ai_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Extract & Solve with AI")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val parsedOk = viewModel.parseDirectQuestionsTextOffline(
                                    rawText = rawText,
                                    subjectHint = subject,
                                    topicHint = topicHint
                                )
                                if (parsedOk) onDismiss()
                            },
                            enabled = rawText.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("parse_direct_text_offline_button")
                        ) {
                            Text("Parse Offline")
                        }
                        TextButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                    }
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
