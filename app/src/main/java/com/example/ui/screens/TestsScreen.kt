package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DisplayQuestion
import com.example.data.model.MistakeEntry
import com.example.data.model.TestAttempt
import com.example.ui.components.DirectQuestionUploadCard
import com.example.ui.components.DirectQuestionUploadDialog
import com.example.ui.components.DirectUploadMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FileGenerationResultDialogHost
import com.example.ui.components.GenerateFromUploadedFileCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.rememberCameraCaptureLauncher
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun TestsScreen(
    viewModel: StudyViewModel,
    initialSubTab: Int = 0,
    onScheduleWeakChapter: (String, String) -> Unit
) {
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 2)) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Mock Tests") }, modifier = Modifier.testTag("tab_mock_tests"))
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Mistakes") }, modifier = Modifier.testTag("tab_mistakes"))
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Analytics") }, modifier = Modifier.testTag("tab_analytics"))
        }

        when (selectedTab) {
            0 -> MockExamTab(viewModel)
            1 -> MistakeNotebookTab(viewModel)
            2 -> AnalyticsScreen(viewModel, onScheduleWeakChapter)
        }
    }
}

private data class ActiveTestSession(
    val title: String,
    val subjectFilter: String,
    val chapterFilter: String,
    val questions: List<DisplayQuestion>,
    val totalDurationSeconds: Int
)

private data class CompletedTestResult(
    val attempt: TestAttempt,
    val subjectBreakdown: Map<String, Pair<Int, Int>>,
    val chapterBreakdown: Map<String, Pair<Int, Int>>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MockExamTab(viewModel: StudyViewModel) {
    val allQuestions by viewModel.displayQuestions.collectAsStateWithLifecycle()
    val uploadedDocs by viewModel.pdfDocs.collectAsStateWithLifecycle()
    val attempts by viewModel.testAttempts.collectAsStateWithLifecycle()
    val pendingGeneratedTest by viewModel.pendingGeneratedMockTest.collectAsStateWithLifecycle()

    var activeSession by remember { mutableStateOf<ActiveTestSession?>(null) }
    var lastResult by remember { mutableStateOf<CompletedTestResult?>(null) }

    // Test configuration state
    var selectedSubject by remember { mutableStateOf("All") }
    var selectedSource by remember { mutableStateOf("All") }
    var selectedChapter by remember { mutableStateOf("All") }
    var selectedDifficulty by remember { mutableStateOf("All") }
    var questionCount by remember { mutableIntStateOf(5) }
    var durationMinutes by remember { mutableIntStateOf(10) }
    var directUploadMode by remember { mutableStateOf<DirectUploadMode?>(null) }
    var studioMode by remember { mutableIntStateOf(0) } // 0 = Make from File, 1 = Upload Direct
    var cameraDenied by remember { mutableStateOf(false) }

    val quickCameraLauncher = rememberCameraCaptureLauncher(
        viewModel = viewModel,
        onCaptured = { uri ->
            cameraDenied = false
            viewModel.extractDirectQuestionsFromUri(
                uri = uri,
                subjectHint = if (selectedSubject == "All") "Physics" else selectedSubject,
                isCameraCapture = true
            )
        },
        onPermissionDenied = {
            cameraDenied = true
        }
    )

    // Live exam state
    var currentIndex by remember { mutableIntStateOf(0) }
    val selectedAnswers = remember { mutableStateMapOf<String, String>() }
    val subjectiveRubricScore = remember { mutableStateMapOf<String, Int>() }
    val markedForReview = remember { mutableStateMapOf<String, Boolean>() }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var showPalette by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = activeSession != null) {
        showExitConfirm = true
    }

    fun submitExam(session: ActiveTestSession) {
        var obtainedMarks = 0
        var totalMarks = 0
        var correctCount = 0
        var incorrectCount = 0
        var unansweredCount = 0
        val newMistakes = mutableListOf<MistakeEntry>()
        val subjBreakdown = mutableMapOf<String, Pair<Int, Int>>()
        val chapBreakdown = mutableMapOf<String, Pair<Int, Int>>()

        session.questions.forEach { q ->
            totalMarks += q.marks
            val prevSubj = subjBreakdown[q.subject] ?: (0 to 0)
            val prevChap = chapBreakdown[q.chapterName] ?: (0 to 0)

            val isCorrect: Boolean
            val studentResp: String
            if (q.options.isNotEmpty()) {
                val chosen = selectedAnswers[q.id]
                studentResp = chosen.orEmpty()
                when {
                    chosen == null -> {
                        unansweredCount++
                        isCorrect = false
                    }
                    chosen == q.correctAnswer -> {
                        correctCount++
                        obtainedMarks += q.marks
                        isCorrect = true
                    }
                    else -> {
                        incorrectCount++
                        isCorrect = false
                    }
                }
            } else {
                // Subjective rubric-based self-assessment
                val rubricMarks = subjectiveRubricScore[q.id]
                studentResp = selectedAnswers[q.id]?.ifBlank { "(Self-evaluated)" } ?: ""
                if (rubricMarks == null && studentResp.isBlank()) {
                    unansweredCount++
                    isCorrect = false
                } else {
                    val awarded = (rubricMarks ?: 0).coerceIn(0, q.marks)
                    obtainedMarks += awarded
                    if (awarded >= (q.marks + 1) / 2) {
                        correctCount++
                        isCorrect = true
                    } else {
                        incorrectCount++
                        isCorrect = false
                    }
                }
            }

            subjBreakdown[q.subject] = (prevSubj.first + if (isCorrect) 1 else 0) to (prevSubj.second + 1)
            chapBreakdown[q.chapterName] = (prevChap.first + if (isCorrect) 1 else 0) to (prevChap.second + 1)

            if (!isCorrect) {
                newMistakes += MistakeEntry(
                    userId = viewModel.currentUserId,
                    questionId = q.id,
                    subject = q.subject,
                    chapterName = q.chapterName,
                    questionPrompt = q.prompt,
                    selectedAnswer = studentResp.ifBlank { "Unanswered" },
                    correctAnswer = q.correctAnswer,
                    explanation = q.explanation,
                    revised = false
                )
            }
        }

        val accuracy = if (session.questions.isNotEmpty()) (correctCount * 100) / session.questions.size else 0
        val weakChaps = chapBreakdown.filter { (_, pair) -> pair.second > 0 && (pair.first * 2 < pair.second) }.keys.toList()
        val elapsed = (session.totalDurationSeconds - secondsLeft).coerceAtLeast(1)

        val attempt = TestAttempt(
            userId = viewModel.currentUserId,
            title = session.title,
            subjectFilter = session.subjectFilter,
            chapterFilter = session.chapterFilter,
            totalMarks = totalMarks.coerceAtLeast(1).toLong(),
            obtainedMarks = obtainedMarks.toLong(),
            correctCount = correctCount.toLong(),
            incorrectCount = incorrectCount.toLong(),
            unansweredCount = unansweredCount.toLong(),
            accuracyPercent = accuracy.toLong(),
            durationSeconds = elapsed.toLong(),
            weakChapters = weakChaps
        )
        viewModel.saveMockTestResult(attempt, newMistakes)
        lastResult = CompletedTestResult(attempt, subjBreakdown, chapBreakdown)
        activeSession = null
    }

    LaunchedEffect(pendingGeneratedTest) {
        val pending = pendingGeneratedTest ?: return@LaunchedEffect
        val consumed = viewModel.consumePendingGeneratedMockTest() ?: return@LaunchedEffect
        if (consumed.questions.isNotEmpty()) {
            selectedAnswers.clear()
            subjectiveRubricScore.clear()
            markedForReview.clear()
            currentIndex = 0
            lastResult = null
            activeSession = ActiveTestSession(
                title = consumed.title,
                subjectFilter = consumed.subject,
                chapterFilter = consumed.sourceTitle,
                questions = consumed.questions,
                totalDurationSeconds = consumed.durationMinutes * 60
            )
        }
    }

    // Countdown timer loop
    LaunchedEffect(activeSession) {
        val session = activeSession ?: return@LaunchedEffect
        secondsLeft = session.totalDurationSeconds
        while (secondsLeft > 0 && activeSession != null) {
            delay(1000L)
            secondsLeft--
        }
        if (secondsLeft <= 0 && activeSession != null) {
            submitExam(session)
        }
    }

    val running = activeSession
    if (running != null) {
        val currentQ = running.questions[currentIndex]
        val mins = secondsLeft / 60
        val secs = secondsLeft % 60
        val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Exam Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { showExitConfirm = true }) {
                        Icon(Icons.Filled.Close, contentDescription = "Exit mock test")
                    }
                    Surface(
                        color = if (secondsLeft <= 60) ErrorRose.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = "Time left", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(timerText, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("Q ${currentIndex + 1}/${running.questions.size}", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showPalette = true }) {
                        Icon(Icons.Filled.GridView, contentDescription = "Question palette")
                    }
                    Button(onClick = { showSubmitConfirm = true }, modifier = Modifier.testTag("submit_test_button")) {
                        Text("Submit")
                    }
                }
            }

            // Question Body
            Card(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "${currentQ.subject} • ${currentQ.chapterName} • ${currentQ.marks} Mark(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(currentQ.prompt, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)

                    if (currentQ.options.isNotEmpty()) {
                        currentQ.options.forEach { option ->
                            val isSelected = selectedAnswers[currentQ.id] == option
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedAnswers[currentQ.id] = option },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.5.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = isSelected, onClick = { selectedAnswers[currentQ.id] = option })
                                    Spacer(Modifier.width(8.dp))
                                    Text(option, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    } else {
                        // Honest rubric-based assessment for subjective CBSE questions
                        OutlinedTextField(
                            value = selectedAnswers[currentQ.id] ?: "",
                            onValueChange = { selectedAnswers[currentQ.id] = it },
                            label = { Text("Draft your response points") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Rubric Self-Evaluation (Subjective Marking)", style = MaterialTheme.typography.labelLarge)
                                Text("Reference Key: ${currentQ.correctAnswer}", style = MaterialTheme.typography.bodySmall)
                                currentQ.rubricSteps.forEach { step ->
                                    Text("• $step", style = MaterialTheme.typography.bodySmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    (0..currentQ.marks).forEach { m ->
                                        FilterChip(
                                            selected = subjectiveRubricScore[currentQ.id] == m,
                                            onClick = { subjectiveRubricScore[currentQ.id] = m },
                                            label = { Text("$m/${currentQ.marks}M") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Navigation Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (currentIndex > 0) currentIndex-- },
                    enabled = currentIndex > 0
                ) { Text("Previous") }

                val isFlagged = markedForReview[currentQ.id] == true
                FilterChip(
                    selected = isFlagged,
                    onClick = { markedForReview[currentQ.id] = !isFlagged },
                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (isFlagged) "Marked" else "Review") }
                )

                Button(
                    onClick = {
                        if (currentIndex < running.questions.lastIndex) currentIndex++
                        else showSubmitConfirm = true
                    }
                ) {
                    Text(if (currentIndex < running.questions.lastIndex) "Next" else "Finish")
                }
            }
        }

        if (showPalette) {
            AlertDialog(
                onDismissRequest = { showPalette = false },
                title = { Text("Question Palette") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            running.questions.forEachIndexed { idx, q ->
                                val answered = selectedAnswers[q.id]?.isNotBlank() == true || subjectiveRubricScore[q.id] != null
                                val review = markedForReview[q.id] == true
                                Surface(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable {
                                            currentIndex = idx
                                            showPalette = false
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        review -> WarningAmber.copy(alpha = 0.25f)
                                        answered -> SuccessGreen.copy(alpha = 0.25f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text("${idx + 1}", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showPalette = false }) { Text("Close") } }
            )
        }

        if (showSubmitConfirm) {
            AlertDialog(
                onDismissRequest = { showSubmitConfirm = false },
                title = { Text("Submit Mock Test?") },
                text = {
                    val answeredCount = running.questions.count { q ->
                        selectedAnswers[q.id]?.isNotBlank() == true || subjectiveRubricScore[q.id] != null
                    }
                    Text("You have answered $answeredCount of ${running.questions.size} questions. Incorrect or unanswered items will be saved to your Mistake Notebook.")
                },
                confirmButton = {
                    Button(onClick = {
                        showSubmitConfirm = false
                        submitExam(running)
                    }) { Text("Submit Now") }
                },
                dismissButton = { TextButton(onClick = { showSubmitConfirm = false }) { Text("Continue Test") } }
            )
        }

        if (showExitConfirm) {
            AlertDialog(
                onDismissRequest = { showExitConfirm = false },
                title = { Text("Exit Mock Test?") },
                text = {
                    Text("Your current timer and answers will be lost if you exit without submitting.")
                },
                confirmButton = {
                    Button(onClick = {
                        showExitConfirm = false
                        submitExam(running)
                    }) { Text("Submit & Finish") }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            showExitConfirm = false
                            activeSession = null
                        }) { Text("Discard", color = ErrorRose) }
                        TextButton(onClick = { showExitConfirm = false }) { Text("Resume") }
                    }
                }
            )
        }
        return
    }

    // Builder + Results + Past Attempts
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        lastResult?.let { res ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Latest Test Result: ${res.attempt.title}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Score: ${res.attempt.obtainedMarks} / ${res.attempt.totalMarks} • Accuracy: ${res.attempt.accuracyPercent}%",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Correct: ${res.attempt.correctCount} • Wrong: ${res.attempt.incorrectCount} • Skipped: ${res.attempt.unansweredCount} • Time: ${res.attempt.durationSeconds}s",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (res.subjectBreakdown.isNotEmpty()) {
                            Text("Subject Breakdown:", style = MaterialTheme.typography.labelLarge)
                            res.subjectBreakdown.forEach { (subj, pair) ->
                                Text("• $subj: ${pair.first}/${pair.second} correct", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (res.chapterBreakdown.isNotEmpty()) {
                            Text("Chapter Breakdown:", style = MaterialTheme.typography.labelLarge)
                            res.chapterBreakdown.forEach { (chap, pair) ->
                                Text("• $chap: ${pair.first}/${pair.second} correct", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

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
                    title = "Create Mock Test from File / Camera",
                    subtitle = "Generate a fresh timed exam directly from any saved PDF, note, photo, or camera capture.",
                    docs = uploadedDocs,
                    viewModel = viewModel,
                    defaultSubjectHint = if (selectedSubject == "All") "General CBSE" else selectedSubject,
                    isMockTestMode = true
                )
            } else {
                DirectQuestionUploadCard(
                    title = "Upload Direct Questions for Test",
                    subtitle = "Paste text questions, capture with camera, or pick from Files, then choose which ones to test.",
                    onOpenMode = { mode -> directUploadMode = mode },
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

        if (allQuestions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Quiz,
                    title = "Saved File Question Pool is Empty",
                    message = "All mock tests come from your uploaded PDFs, files, or photos. Pick one above to create & start an instant Mock Test, or save selected questions in Question Bank."
                )
            }
        } else {
            item {
                val subjects = listOf("All") + allQuestions.map { it.subject }.distinct()
                val sources = listOf("All") + allQuestions.map { it.sourceLabel }.filter { it.isNotBlank() }.distinct()
                val chaptersForSubject = listOf("All") + allQuestions
                    .filter { selectedSubject == "All" || it.subject == selectedSubject }
                    .map { it.chapterName }
                    .distinct()

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader(
                            title = "Practice Saved Questions from Your Files",
                            subtitle = "Choose from questions you saved from PDFs, files, or photos"
                        )

                        Text("Subject", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(subjects) { s ->
                                FilterChip(
                                    selected = selectedSubject == s,
                                    onClick = {
                                        selectedSubject = s
                                        selectedChapter = "All"
                                    },
                                    label = { Text(s) }
                                )
                            }
                        }

                        if (sources.size > 1) {
                            Text("Uploaded Source", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(sources) { src ->
                                    FilterChip(
                                        selected = selectedSource == src,
                                        onClick = { selectedSource = src },
                                        label = { Text(if (src == "All") "All Files" else src) }
                                    )
                                }
                            }
                        }

                        Text("Chapter / Topic", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(chaptersForSubject) { c ->
                                FilterChip(
                                    selected = selectedChapter == c,
                                    onClick = { selectedChapter = c },
                                    label = { Text(c) }
                                )
                            }
                        }

                        Text("Difficulty & Length", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("All", "Easy", "Medium", "Hard")) { d ->
                                FilterChip(selected = selectedDifficulty == d, onClick = { selectedDifficulty = d }, label = { Text(d) })
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15).forEach { count ->
                                FilterChip(selected = questionCount == count, onClick = { questionCount = count }, label = { Text("$count Qs") })
                            }
                            listOf(10, 20, 30).forEach { min ->
                                FilterChip(selected = durationMinutes == min, onClick = { durationMinutes = min }, label = { Text("${min}m") })
                            }
                        }

                        val matchingPool = allQuestions.filter { q ->
                            (selectedSubject == "All" || q.subject == selectedSubject) &&
                                (selectedSource == "All" || q.sourceLabel == selectedSource) &&
                                (selectedChapter == "All" || q.chapterName == selectedChapter) &&
                                (selectedDifficulty == "All" || q.difficulty.label == selectedDifficulty)
                        }

                        Button(
                            onClick = {
                                val chosen = matchingPool.shuffled().take(questionCount)
                                if (chosen.isNotEmpty()) {
                                    selectedAnswers.clear()
                                    subjectiveRubricScore.clear()
                                    markedForReview.clear()
                                    currentIndex = 0
                                    lastResult = null
                                    activeSession = ActiveTestSession(
                                        title = if (selectedSource != "All") "$selectedSource (${chosen.size} Qs)" else "$selectedSubject Mock (${chosen.size} Qs)",
                                        subjectFilter = selectedSubject,
                                        chapterFilter = selectedChapter,
                                        questions = chosen,
                                        totalDurationSeconds = durationMinutes * 60
                                    )
                                }
                            },
                            enabled = matchingPool.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("start_mock_test_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start Mock Exam (${matchingPool.size} available)")
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Attempt History", subtitle = "${attempts.size} saved attempt(s)")
        }

        if (attempts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Quiz,
                    title = "No Completed Mock Tests",
                    message = "Start a custom mock exam above to benchmark your accuracy and build your Mistake Notebook."
                )
            }
        } else {
            items(attempts, key = { it.id }) { attempt ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(attempt.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${attempt.subjectFilter} • ${attempt.correctCount}✓ ${attempt.incorrectCount}✗ ${attempt.unansweredCount}–",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "${attempt.obtainedMarks}/${attempt.totalMarks} (${attempt.accuracyPercent}%)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    directUploadMode?.let { mode ->
        DirectQuestionUploadDialog(
            viewModel = viewModel,
            docs = uploadedDocs,
            initialMode = mode,
            initialSubject = selectedSubject,
            onDismiss = { directUploadMode = null }
        )
    }

    FileGenerationResultDialogHost(
        viewModel = viewModel,
        onOpenMockTests = {}
    )
}

@Composable
private fun MistakeNotebookTab(
    viewModel: StudyViewModel
) {
    val mistakes by viewModel.mistakes.collectAsStateWithLifecycle()
    val allQuestions by viewModel.displayQuestions.collectAsStateWithLifecycle()
    var filterPendingOnly by remember { mutableStateOf(false) }
    var retryingMistake by remember { mutableStateOf<MistakeEntry?>(null) }

    val filtered = if (filterPendingOnly) mistakes.filter { !it.revised } else mistakes

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${mistakes.size} Recorded Mistakes", style = MaterialTheme.typography.titleMedium)
                FilterChip(
                    selected = filterPendingOnly,
                    onClick = { filterPendingOnly = !filterPendingOnly },
                    label = { Text("Needs Revision Only") }
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.CheckCircle,
                    title = "Mistake Notebook is Clear",
                    message = "Incorrect and unanswered questions from your mock tests appear here automatically for targeted revision."
                )
            }
        } else {
            items(filtered, key = { it.id }) { mistake ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${mistake.subject} • ${mistake.chapterName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            AssistChip(
                                onClick = { viewModel.markMistakeRevised(mistake.id, !mistake.revised) },
                                label = { Text(if (mistake.revised) "Revised ✓" else "Mark Revised") }
                            )
                        }

                        Text(mistake.questionPrompt, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Your answer: ${mistake.selectedAnswer}", style = MaterialTheme.typography.bodySmall, color = ErrorRose)
                        Text("Correct answer: ${mistake.correctAnswer}", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)

                        if (mistake.explanation.isNotBlank()) {
                            Text(
                                mistake.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = { retryingMistake = mistake }) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                            IconButton(onClick = { viewModel.deleteMistake(mistake.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete mistake", tint = ErrorRose)
                            }
                        }
                    }
                }
            }
        }
    }

    retryingMistake?.let { mistake ->
        val orig = allQuestions.firstOrNull { it.id == mistake.questionId }
        var picked by remember(mistake) { mutableStateOf("") }
        var checked by remember(mistake) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { retryingMistake = null },
            title = { Text("Retry Mistake") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(mistake.questionPrompt, style = MaterialTheme.typography.bodyMedium)
                    if (orig != null && orig.options.isNotEmpty()) {
                        orig.options.forEach { opt ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { picked = opt; checked = false }
                            ) {
                                RadioButton(selected = picked == opt, onClick = { picked = opt; checked = false })
                                Text(opt, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = picked,
                            onValueChange = { picked = it; checked = false },
                            label = { Text("Your retry answer") }
                        )
                    }
                    if (checked) {
                        val isRight = picked.trim().equals(mistake.correctAnswer.trim(), ignoreCase = true)
                        Text(
                            if (isRight) "Correct! Marked as revised." else "Correct Answer: ${mistake.correctAnswer}",
                            color = if (isRight) SuccessGreen else ErrorRose,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    checked = true
                    if (picked.trim().equals(mistake.correctAnswer.trim(), ignoreCase = true)) {
                        viewModel.markMistakeRevised(mistake.id, true)
                    }
                }) { Text("Check Answer") }
            },
            dismissButton = { TextButton(onClick = { retryingMistake = null }) { Text("Close") } }
        )
    }
}
