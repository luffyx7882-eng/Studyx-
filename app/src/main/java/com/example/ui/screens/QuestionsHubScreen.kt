package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OutlinedFlag
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AcademicCatalog
import com.example.data.model.ChapterDifficulty
import com.example.data.model.ChapterStatus
import com.example.data.model.CustomQuestion
import com.example.data.model.DisplayFormula
import com.example.data.model.DisplayQuestion
import com.example.data.model.QuestionSourceCategory
import com.example.data.model.QuestionType
import com.example.ui.components.DirectQuestionUploadCard
import com.example.ui.components.DirectQuestionUploadDialog
import com.example.ui.components.DirectUploadMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FileGenerationResultDialogHost
import com.example.ui.components.GenerateFromUploadedFileCard
import com.example.ui.components.rememberCameraCaptureLauncher
import com.example.ui.state.MergedChapter
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun QuestionsHubScreen(
    viewModel: StudyViewModel,
    initialSubTab: Int = 0,
    onOpenNotesFiles: () -> Unit = {},
    onOpenMockTests: () -> Unit = {}
) {
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 2)) }
    var showAddQuestionDialog by remember { mutableStateOf(false) }
    var directUploadMode by remember { mutableStateOf<DirectUploadMode?>(null) }
    var showAddChapterDialog by remember { mutableStateOf(false) }
    var showAddFormulaDialog by remember { mutableStateOf(false) }
    val uploadedDocs by viewModel.pdfDocs.collectAsStateWithLifecycle()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> directUploadMode = DirectUploadMode.TEXT
                        1 -> showAddChapterDialog = true
                        else -> showAddFormulaDialog = true
                    }
                },
                modifier = Modifier.testTag("questions_hub_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add item")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Questions") },
                    modifier = Modifier.testTag("tab_question_bank")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Chapters") },
                    modifier = Modifier.testTag("tab_chapters")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Formulas") },
                    modifier = Modifier.testTag("tab_formulas")
                )
            }

            when (selectedTab) {
                0 -> QuestionBankTab(
                    viewModel = viewModel,
                    onOpenMockTests = onOpenMockTests,
                    onOpenDirectUpload = { mode -> directUploadMode = mode },
                    onOpenManualSingle = { showAddQuestionDialog = true }
                )
                1 -> ChaptersSyllabusTab(viewModel, onOpenNotesFiles)
                2 -> FormulaSheetTab(viewModel)
            }
        }
    }

    FileGenerationResultDialogHost(
        viewModel = viewModel,
        onOpenMockTests = onOpenMockTests
    )

    directUploadMode?.let { mode ->
        DirectQuestionUploadDialog(
            viewModel = viewModel,
            docs = uploadedDocs,
            initialMode = mode,
            onDismiss = { directUploadMode = null }
        )
    }

    if (showAddQuestionDialog) {
        AddCustomQuestionDialog(
            onDismiss = { showAddQuestionDialog = false },
            onSave = { q ->
                viewModel.addCustomQuestion(q)
                showAddQuestionDialog = false
            }
        )
    }

    if (showAddChapterDialog) {
        AddCustomChapterDialog(
            onDismiss = { showAddChapterDialog = false },
            onSave = { subj, name, diff, year ->
                viewModel.addCustomChapter(subj, name, diff, year)
                showAddChapterDialog = false
            }
        )
    }

    if (showAddFormulaDialog) {
        AddFormulaDialog(
            onDismiss = { showAddFormulaDialog = false },
            onSave = { subj, chap, topic, title, expr, note ->
                viewModel.addPersonalFormula(subj, chap, topic, title, expr, note)
                showAddFormulaDialog = false
            }
        )
    }
}

@Composable
private fun QuestionBankTab(
    viewModel: StudyViewModel,
    onOpenMockTests: () -> Unit,
    onOpenDirectUpload: (DirectUploadMode) -> Unit,
    onOpenManualSingle: () -> Unit
) {
    val questions by viewModel.displayQuestions.collectAsStateWithLifecycle()
    val uploadedDocs by viewModel.pdfDocs.collectAsStateWithLifecycle()
    var studioMode by remember { mutableIntStateOf(0) } // 0 = Make from File, 1 = Upload Direct
    var search by remember { mutableStateOf("") }
    var subjectFilter by remember { mutableStateOf("All") }
    var sourceFilter by remember { mutableStateOf("All") }
    var difficultyFilter by remember { mutableStateOf("All") }
    var bookmarkedOnly by remember { mutableStateOf(false) }
    var cameraDenied by remember { mutableStateOf(false) }

    val quickCameraLauncher = rememberCameraCaptureLauncher(
        viewModel = viewModel,
        onCaptured = { uri ->
            cameraDenied = false
            viewModel.extractDirectQuestionsFromUri(
                uri = uri,
                subjectHint = if (subjectFilter == "All") "Physics" else subjectFilter,
                isCameraCapture = true
            )
        },
        onPermissionDenied = {
            cameraDenied = true
        }
    )

    val subjects = listOf("All") + questions.map { it.subject }.distinct()
    val sources = listOf("All") + questions.map { it.sourceLabel }.filter { it.isNotBlank() }.distinct()
    val filtered = remember(questions, search, subjectFilter, sourceFilter, difficultyFilter, bookmarkedOnly) {
        questions.filter { q ->
            val matchSearch = search.isBlank() ||
                q.prompt.contains(search, ignoreCase = true) ||
                q.chapterName.contains(search, ignoreCase = true) ||
                q.topic.contains(search, ignoreCase = true) ||
                q.sourceLabel.contains(search, ignoreCase = true)
            val matchSubj = subjectFilter == "All" || q.subject == subjectFilter
            val matchSource = sourceFilter == "All" || q.sourceLabel == sourceFilter
            val matchDiff = difficultyFilter == "All" || q.difficulty.label == difficultyFilter
            val matchBm = !bookmarkedOnly || q.bookmarked
            matchSearch && matchSubj && matchSource && matchDiff && matchBm
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = studioMode == 0,
                    onClick = { studioMode = 0 },
                    label = { Text("Make from PDF / File") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = studioMode == 1,
                    onClick = { studioMode = 1 },
                    label = { Text("Upload Direct Qs") },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            if (studioMode == 0) {
                GenerateFromUploadedFileCard(
                    title = "Make & Choose Questions from File",
                    subtitle = "Pick a saved file or capture a page, customize style & difficulty, and choose which questions to save.",
                    docs = uploadedDocs,
                    viewModel = viewModel,
                    defaultSubjectHint = if (subjectFilter == "All") "General CBSE" else subjectFilter,
                    isMockTestMode = false,
                    onOpenMockTests = onOpenMockTests
                )
            } else {
                DirectQuestionUploadCard(
                    title = "Upload Direct Questions",
                    subtitle = "Import questions directly from pasted text, camera capture, or your files section.",
                    onOpenMode = onOpenDirectUpload,
                    onQuickCamera = quickCameraLauncher
                )
                if (cameraDenied) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Camera permission denied. Allow Camera access in Settings or use Text / File.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRose
                    )
                }
            }
        }

        if (questions.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search your saved file questions...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("question_search_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subjects) { subj ->
                        FilterChip(
                            selected = subjectFilter == subj,
                            onClick = { subjectFilter = subj },
                            label = { Text(subj) }
                        )
                    }
                }
                if (sources.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sources) { src ->
                            FilterChip(
                                selected = sourceFilter == src,
                                onClick = { sourceFilter = src },
                                label = { Text(if (src == "All") "All Files" else src) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = bookmarkedOnly,
                            onClick = { bookmarkedOnly = !bookmarkedOnly },
                            label = { Text("Bookmarked") }
                        )
                    }
                    items(listOf("All", "Easy", "Medium", "Hard")) { diff ->
                        FilterChip(
                            selected = difficultyFilter == diff,
                            onClick = { difficultyFilter = diff },
                            label = { Text("Diff: $diff") }
                        )
                    }
                }
            }
        }

        if (questions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.NoteAdd,
                    title = "Your Question Bank is Empty",
                    message = "Predefined questions are disabled. Upload direct questions from Text, Camera, or File above, or enter one manually.",
                    actionLabel = "Manual Single Q",
                    onAction = onOpenManualSingle
                )
            }
        } else if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Search,
                    title = "No Matching Questions",
                    message = "Try adjusting your search or file/difficulty filters."
                )
            }
        } else {
            items(filtered, key = { it.id }) { q ->
                QuestionCard(
                    question = q,
                    onToggleBookmark = { viewModel.toggleQuestionBookmark(q) },
                    onToggleDifficult = { viewModel.toggleQuestionDifficult(q) },
                    onToggleCompleted = { viewModel.toggleQuestionCompleted(q) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionCard(
    question: DisplayQuestion,
    onToggleBookmark: () -> Unit,
    onToggleDifficult: () -> Unit,
    onToggleCompleted: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        "${question.subject} • ${question.marks}M",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        question.sourceLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        "${question.questionType.label} • ${question.difficulty.label}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${question.chapterName} • ${question.topic}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(text = question.prompt, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)

            if (question.options.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    question.options.forEachIndexed { idx, opt ->
                        Text(
                            text = "${('A' + idx)}. $opt",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            imageVector = if (question.bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = "Bookmark question",
                            tint = if (question.bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onToggleDifficult) {
                        Icon(
                            imageVector = if (question.markedDifficult) Icons.Filled.Flag else Icons.Filled.OutlinedFlag,
                            contentDescription = "Mark difficult",
                            tint = if (question.markedDifficult) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onToggleCompleted) {
                        Icon(
                            imageVector = if (question.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = "Mark completed",
                            tint = if (question.completed) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide Answer" else "View Answer")
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            if (expanded) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Answer: ${question.correctAnswer}",
                            style = MaterialTheme.typography.titleSmall,
                            color = SuccessGreen
                        )
                        if (question.explanation.isNotBlank()) {
                            Text(question.explanation, style = MaterialTheme.typography.bodySmall)
                        }
                        if (question.rubricSteps.isNotEmpty()) {
                            Text("CBSE Marking Rubric:", style = MaterialTheme.typography.labelLarge)
                            question.rubricSteps.forEach { step ->
                                Text("• $step", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChaptersSyllabusTab(
    viewModel: StudyViewModel,
    onOpenNotesFiles: () -> Unit
) {
    val chapters by viewModel.mergedChapters.collectAsStateWithLifecycle()
    var subjectFilter by remember { mutableStateOf("All") }
    var editingChapter by remember { mutableStateOf<MergedChapter?>(null) }

    val subjects = listOf("All") + chapters.map { it.subject }.distinct()
    val filtered = if (subjectFilter == "All") chapters else chapters.filter { it.subject == subjectFilter }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Chapter Progress", style = MaterialTheme.typography.titleMedium)
                AssistChip(
                    onClick = onOpenNotesFiles,
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("My Notes & Files") }
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(subjects) { subj ->
                    FilterChip(
                        selected = subjectFilter == subj,
                        onClick = { subjectFilter = subj },
                        label = { Text(subj) }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { chapter ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${chapter.subject} • ${chapter.name}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${chapter.status.label} • ${chapter.difficulty.label} • Revised ${chapter.revisionCount}x",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AssistChip(
                            onClick = { editingChapter = chapter },
                            label = { Text("${chapter.completionPercent}%") }
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (chapter.completionPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                }
            }
        }
    }

    editingChapter?.let { ch ->
        var status by remember(ch) { mutableStateOf(ch.status) }
        var pct by remember(ch) { mutableStateOf(ch.completionPercent.toFloat()) }
        var diff by remember(ch) { mutableStateOf(ch.difficulty) }
        var addRev by remember(ch) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { editingChapter = null },
            title = { Text(ch.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Status", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChapterStatus.entries.take(2).forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = {
                                    status = st
                                    if (st == ChapterStatus.NOT_STARTED) pct = 0f
                                },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChapterStatus.entries.drop(2).forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = {
                                    status = st
                                    if (st == ChapterStatus.COMPLETED) pct = 100f
                                },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    Text("Completion: ${pct.toInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = pct, onValueChange = { pct = it }, valueRange = 0f..100f)
                    Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChapterDifficulty.entries.forEach { d ->
                            FilterChip(selected = diff == d, onClick = { diff = d }, label = { Text(d.label) })
                        }
                    }
                    FilterChip(
                        selected = addRev,
                        onClick = { addRev = !addRev },
                        label = { Text("Log +1 Revision (+1 to ${ch.revisionCount})") }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateChapter(ch, status, pct.toInt(), diff, addRev)
                    editingChapter = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingChapter = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FormulaSheetTab(viewModel: StudyViewModel) {
    val formulas by viewModel.displayFormulas.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var search by remember { mutableStateOf("") }
    var subjectFilter by remember { mutableStateOf("All") }
    var bookmarkedOnly by remember { mutableStateOf(false) }
    var copiedFormulaId by remember { mutableStateOf<String?>(null) }

    val subjects = listOf("All") + formulas.map { it.subject }.distinct()
    val filtered = remember(formulas, search, subjectFilter, bookmarkedOnly) {
        formulas.filter { f ->
            val matchSearch = search.isBlank() ||
                f.title.contains(search, ignoreCase = true) ||
                f.expression.contains(search, ignoreCase = true) ||
                f.chapterName.contains(search, ignoreCase = true)
            val matchSubj = subjectFilter == "All" || f.subject == subjectFilter
            val matchBm = !bookmarkedOnly || f.bookmarked
            matchSearch && matchSubj && matchBm
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search formulas, reactions, theorems...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(subjects) { subj ->
                    FilterChip(
                        selected = subjectFilter == subj,
                        onClick = { subjectFilter = subj },
                        label = { Text(subj) }
                    )
                }
                item {
                    FilterChip(
                        selected = bookmarkedOnly,
                        onClick = { bookmarkedOnly = !bookmarkedOnly },
                        label = { Text("Bookmarked") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.MenuBook,
                    title = "No Matching Formulas",
                    message = "Tap + to save a personal formula, reaction, or theorem."
                )
            }
        } else {
            items(filtered, key = { it.id }) { formula ->
                val isCopied = copiedFormulaId == formula.id
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(formula.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${formula.subject} • ${formula.chapterName} • ${if (formula.userCreated) "My Formula" else "CBSE Reference"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString("${formula.title}: ${formula.expression}"))
                                    copiedFormulaId = formula.id
                                }) {
                                    Icon(
                                        if (isCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                        contentDescription = if (isCopied) "Copied formula" else "Copy formula",
                                        tint = if (isCopied) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { viewModel.toggleFormulaBookmark(formula) }) {
                                    Icon(
                                        if (formula.bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                        contentDescription = "Bookmark formula",
                                        tint = if (formula.bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = formula.expression,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        if (formula.personalNote.isNotBlank()) {
                            Text(
                                text = formula.personalNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCustomQuestionDialog(
    onDismiss: () -> Unit,
    onSave: (CustomQuestion) -> Unit
) {
    var subject by remember { mutableStateOf("Physics") }
    var chapter by remember { mutableStateOf("Electric Charges and Fields") }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var explanation by remember { mutableStateOf("") }
    var sourceLabel by remember { mutableStateOf("Personal Practice") }
    var isOfficialPyq by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Question") },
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
                OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter") }, singleLine = true)
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Question Prompt") }, minLines = 2)
                OutlinedTextField(value = answer, onValueChange = { answer = it }, label = { Text("Correct Answer") }, singleLine = true)
                OutlinedTextField(value = explanation, onValueChange = { explanation = it }, label = { Text("Explanation (optional)") }, minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = isOfficialPyq,
                        onClick = {
                            isOfficialPyq = !isOfficialPyq
                            sourceLabel = if (isOfficialPyq) "CBSE Board PYQ (User Verified)" else "Personal Practice"
                        },
                        label = { Text("Official Board PYQ") }
                    )
                }
                OutlinedTextField(value = sourceLabel, onValueChange = { sourceLabel = it }, label = { Text("Source / Year Label") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (prompt.isNotBlank() && answer.isNotBlank()) {
                        onSave(
                            CustomQuestion(
                                subject = subject,
                                chapterId = "custom",
                                chapterName = chapter,
                                topic = "Student Entry",
                                questionType = QuestionType.SHORT_ANSWER.name,
                                sourceCategory = if (isOfficialPyq) QuestionSourceCategory.OFFICIAL_PYQ.name else QuestionSourceCategory.USER_CUSTOM.name,
                                marks = 2L,
                                difficulty = ChapterDifficulty.MEDIUM.name,
                                sourceLabel = sourceLabel,
                                prompt = prompt,
                                correctAnswer = answer,
                                explanation = explanation
                            )
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddCustomChapterDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, ChapterDifficulty, String) -> Unit
) {
    var subject by remember { mutableStateOf("Physics") }
    var name by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf(ChapterDifficulty.MEDIUM) }
    var year by remember { mutableStateOf("2026-27") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Chapter") },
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
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Chapter Name") }, singleLine = true)
                OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Academic Session") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChapterDifficulty.entries.forEach { d ->
                        FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) onSave(subject, name.trim(), difficulty, year.trim())
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddFormulaDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit
) {
    var subject by remember { mutableStateOf("Physics") }
    var chapter by remember { mutableStateOf("Current Electricity") }
    var topic by remember { mutableStateOf("Core Formula") }
    var title by remember { mutableStateOf("") }
    var expr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Personal Formula") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Physics", "Chemistry", "Mathematics")) { s ->
                        FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter") }, singleLine = true)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Formula Title") }, singleLine = true)
                OutlinedTextField(value = expr, onValueChange = { expr = it }, label = { Text("Expression / Reaction") }, minLines = 2)
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Personal Note") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank() && expr.isNotBlank()) {
                    onSave(subject, chapter, topic, title, expr, note)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
