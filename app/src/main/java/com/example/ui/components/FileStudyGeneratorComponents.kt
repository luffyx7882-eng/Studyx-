package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.OfflineFileKind
import com.example.data.model.DisplayQuestion
import com.example.data.model.PdfDocument
import com.example.data.repository.GeneratedDifficultyChoice
import com.example.data.repository.GeneratedQuestionStyle
import com.example.ui.state.FileGenerationUiState
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessGreen

@Composable
fun FileGenerationResultDialogHost(
    viewModel: StudyViewModel,
    onOpenMockTests: () -> Unit
) {
    val genState by viewModel.fileGenerationState.collectAsStateWithLifecycle()

    when (val state = genState) {
        FileGenerationUiState.Idle -> Unit

        is FileGenerationUiState.Extracting -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissFileGeneration() },
                title = { Text("Reading Study File") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Extracting content from ${state.sourceTitle}...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Preparing ${state.modeLabel} directly from your uploaded content.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissFileGeneration() }) { Text("Cancel") }
                }
            )
        }

        is FileGenerationUiState.Generating -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissFileGeneration() },
                title = { Text("Creating ${state.modeLabel}") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Analyzing ${state.sourceTitle}...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Building original questions directly from your uploaded file or image.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissFileGeneration() }) { Text("Cancel") }
                }
            )
        }

        is FileGenerationUiState.Error -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissFileGeneration() },
                title = { Text("Could Not Generate") },
                text = {
                    Text(state.message, color = ErrorRose, style = MaterialTheme.typography.bodyMedium)
                },
                confirmButton = {
                    Button(onClick = { viewModel.dismissFileGeneration() }) { Text("OK") }
                }
            )
        }

        is FileGenerationUiState.ImportantQuestionsReady -> {
            var selectedIds by remember(state.questions) {
                mutableStateOf(state.questions.map { it.id }.toSet())
            }
            val allSelected = selectedIds.size == state.questions.size && state.questions.isNotEmpty()

            AlertDialog(
                onDismissRequest = { viewModel.dismissFileGeneration() },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Choose Questions (${state.questions.size})")
                        Text(
                            "From: ${state.sourceTitle} • ${state.subject}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${selectedIds.size} of ${state.questions.size} selected",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = {
                                    selectedIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        state.questions.map { it.id }.toSet()
                                    }
                                },
                                modifier = Modifier.testTag("toggle_select_all_generated_button")
                            ) {
                                Text(if (allSelected) "Clear All" else "Select All")
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.questions, key = { it.id }) { q ->
                                val isSelected = q.id in selectedIds
                                GeneratedQuestionPreviewCard(
                                    question = q,
                                    selected = isSelected,
                                    onToggleSelect = {
                                        selectedIds = if (isSelected) selectedIds - q.id else selectedIds + q.id
                                    }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { viewModel.saveGeneratedImportantQuestionsToBank(selectedIds) },
                            enabled = !state.savedToBank && selectedIds.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_generated_questions_button")
                        ) {
                            Icon(
                                if (state.savedToBank) Icons.Filled.CheckCircle else Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (state.savedToBank) {
                                    "Saved to Question Bank"
                                } else {
                                    "Save Selected (${selectedIds.size})"
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.launchImportantQuestionsAsMockTest(selectedIds, onOpenMockTests)
                                },
                                enabled = selectedIds.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("start_mock_from_important_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Test (${selectedIds.size})")
                            }
                            TextButton(onClick = { viewModel.dismissFileGeneration() }) {
                                Text("Close")
                            }
                        }
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneratedQuestionPreviewCard(
    question: DisplayQuestion,
    selected: Boolean,
    onToggleSelect: () -> Unit
) {
    var showAnswer by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleSelect),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onToggleSelect() }
                )
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            "${question.questionType.label} • ${question.marks}M",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            question.difficulty.label,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (question.topic.isNotBlank()) {
                Text(
                    question.topic,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(question.prompt, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (question.options.isNotEmpty()) {
                question.options.forEachIndexed { idx, opt ->
                    Text(
                        "${'A' + idx}. $opt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(
                onClick = { showAnswer = !showAnswer },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(if (showAnswer) "Hide Answer" else "Show Answer")
                Icon(
                    if (showAnswer) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (showAnswer) {
                Text(
                    "Answer: ${question.correctAnswer}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = SuccessGreen
                )
                if (question.explanation.isNotBlank()) {
                    Text(question.explanation, style = MaterialTheme.typography.bodySmall)
                }
                question.rubricSteps.forEach { step ->
                    Text("• $step", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun GenerateFromUploadedFileCard(
    title: String,
    subtitle: String,
    docs: List<PdfDocument>,
    viewModel: StudyViewModel,
    defaultSubjectHint: String = "General CBSE",
    isMockTestMode: Boolean,
    onOpenMockTests: () -> Unit = {}
) {
    var selectedDoc by remember(docs) { mutableStateOf(docs.firstOrNull()) }
    var count by remember(isMockTestMode) { mutableIntStateOf(if (isMockTestMode) 8 else 6) }
    var durationMinutes by remember { mutableIntStateOf(15) }
    var styleChoice by remember { mutableStateOf(GeneratedQuestionStyle.MIXED) }
    var difficultyChoice by remember { mutableStateOf(GeneratedDifficultyChoice.MIXED) }
    var showOptions by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (isMockTestMode) {
                viewModel.generateMockTestFromUri(
                    uri = uri,
                    subjectHint = defaultSubjectHint,
                    count = count,
                    durationMinutes = durationMinutes,
                    difficultyChoice = difficultyChoice,
                    onReadyToLaunch = onOpenMockTests
                )
            } else {
                viewModel.generateImportantQuestionsFromUri(
                    uri = uri,
                    subjectHint = defaultSubjectHint,
                    count = count,
                    styleChoice = styleChoice,
                    difficultyChoice = difficultyChoice
                )
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            if (isMockTestMode) {
                viewModel.generateMockTestFromUri(
                    uri = uri,
                    subjectHint = defaultSubjectHint,
                    count = count,
                    durationMinutes = durationMinutes,
                    difficultyChoice = difficultyChoice,
                    onReadyToLaunch = onOpenMockTests
                )
            } else {
                viewModel.generateImportantQuestionsFromUri(
                    uri = uri,
                    subjectHint = defaultSubjectHint,
                    count = count,
                    styleChoice = styleChoice,
                    difficultyChoice = difficultyChoice
                )
            }
        }
    }

    var cameraDenied by remember { mutableStateOf(false) }
    val cameraLauncher = rememberCameraCaptureLauncher(
        viewModel = viewModel,
        onCaptured = { uri ->
            cameraDenied = false
            if (isMockTestMode) {
                viewModel.generateMockTestFromUri(
                    uri = uri,
                    subjectHint = defaultSubjectHint,
                    count = count,
                    durationMinutes = durationMinutes,
                    difficultyChoice = difficultyChoice,
                    onReadyToLaunch = onOpenMockTests
                )
            } else {
                viewModel.generateImportantQuestionsFromUri(
                    uri = uri,
                    subjectHint = defaultSubjectHint,
                    count = count,
                    styleChoice = styleChoice,
                    difficultyChoice = difficultyChoice
                )
            }
        },
        onPermissionDenied = {
            cameraDenied = true
        }
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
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
                        if (isMockTestMode) Icons.Filled.Quiz else Icons.Filled.AutoAwesome,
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

            if (docs.isNotEmpty()) {
                Text("Select from Saved Files, PDFs & Images", style = MaterialTheme.typography.labelLarge)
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
                                Text(
                                    doc.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            val optionsSummary = if (isMockTestMode) {
                "${difficultyChoice.label} • $count Qs • ${durationMinutes}m"
            } else {
                "${styleChoice.label} • ${difficultyChoice.label} • $count Qs"
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showOptions = !showOptions }
                    .testTag(if (isMockTestMode) "toggle_mock_gen_options" else "toggle_iq_gen_options")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            optionsSummary,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Icon(
                        if (showOptions) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showOptions) "Hide options" else "Customize options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = showOptions) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isMockTestMode) {
                        Text("Question Format", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GeneratedQuestionStyle.entries) { style ->
                                FilterChip(
                                    selected = styleChoice == style,
                                    onClick = { styleChoice = style },
                                    label = { Text(style.label) }
                                )
                            }
                        }
                    }

                    Text("Difficulty Level", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GeneratedDifficultyChoice.entries) { diff ->
                            FilterChip(
                                selected = difficultyChoice == diff,
                                onClick = { difficultyChoice = diff },
                                label = { Text(diff.label) }
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(5, 8, 12)) { c ->
                            FilterChip(
                                selected = count == c,
                                onClick = { count = c },
                                label = { Text("$c Qs") }
                            )
                        }
                        if (isMockTestMode) {
                            items(listOf(10, 15, 25)) { mins ->
                                FilterChip(
                                    selected = durationMinutes == mins,
                                    onClick = { durationMinutes = mins },
                                    label = { Text("${mins}m") }
                                )
                            }
                        }
                    }
                }
            }

            if (selectedDoc != null) {
                Button(
                    onClick = {
                        val doc = selectedDoc ?: return@Button
                        if (isMockTestMode) {
                            viewModel.generateMockTestFromDoc(
                                doc = doc,
                                count = count,
                                durationMinutes = durationMinutes,
                                difficultyChoice = difficultyChoice,
                                onReadyToLaunch = onOpenMockTests
                            )
                        } else {
                            viewModel.generateImportantQuestionsFromDoc(
                                doc = doc,
                                count = count,
                                styleChoice = styleChoice,
                                difficultyChoice = difficultyChoice
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(if (isMockTestMode) "generate_mock_from_saved_button" else "generate_iq_from_saved_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        if (isMockTestMode) Icons.Filled.PlayArrow else Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isMockTestMode) {
                            "Create & Start Mock Test from File"
                        } else {
                            "Make Important Questions from File"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(if (isMockTestMode) "pick_file_for_mock_button" else "pick_file_for_iq_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF / File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(if (isMockTestMode) "pick_image_for_mock_button" else "pick_image_for_iq_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Photo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = cameraLauncher,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(if (isMockTestMode) "camera_for_mock_button" else "camera_for_iq_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Camera", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (cameraDenied) {
                Text(
                    "Camera permission denied. Allow Camera in app settings or use Photo / File.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRose
                )
            }
        }
    }
}
