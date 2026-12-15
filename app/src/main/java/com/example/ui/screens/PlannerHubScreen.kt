package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AcademicCatalog
import com.example.data.model.SessionPriority
import com.example.data.model.SessionStatus
import com.example.data.model.StudySession
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.state.StudyDomainLogic
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.util.Locale

@Composable
fun PlannerHubScreen(
    viewModel: StudyViewModel,
    initialSubTab: Int = 0
) {
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 3)) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Schedule") }, modifier = Modifier.testTag("tab_schedule"))
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Habits") }, modifier = Modifier.testTag("tab_habits"))
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Focus") }, modifier = Modifier.testTag("tab_focus"))
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Notes & Files") }, modifier = Modifier.testTag("tab_notes_pdf"))
        }

        when (selectedTab) {
            0 -> SmartPlannerTab(viewModel)
            1 -> HabitTrackerTab(viewModel)
            2 -> PomodoroTab(viewModel)
            3 -> NotesAndPdfTab(viewModel)
        }
    }
}

@Composable
private fun SmartPlannerTab(viewModel: StudyViewModel) {
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val todayIso = StudyDomainLogic.todayIso()
    var selectedDate by remember { mutableStateOf("All") }
    var editingSession by remember { mutableStateOf<StudySession?>(null) }
    var generatedPreview by remember { mutableStateOf<List<StudySession>?>(null) }

    val weekDates = listOf("All") + (0..6).map { StudyDomainLogic.offsetDateIso(it) }
    val visibleSessions = remember(sessions, selectedDate) {
        sessions.filter { selectedDate == "All" || it.dateIso == selectedDate }
            .sortedWith(compareBy<StudySession> { it.dateIso }.thenBy { it.timeLabel })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        editingSession = StudySession(
                            subject = "Physics",
                            chapterName = "Electric Charges and Fields",
                            dateIso = todayIso,
                            timeLabel = "05:30 PM",
                            durationMinutes = 45L,
                            priority = SessionPriority.MEDIUM.name
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("new_session_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Session", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { generatedPreview = viewModel.generateRevisionPlanPreview() },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("auto_revision_plan_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Revision Plan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(weekDates) { d ->
                    FilterChip(
                        selected = selectedDate == d,
                        onClick = { selectedDate = d },
                        label = { Text(if (d == todayIso) "Today ($d)" else d) }
                    )
                }
            }
        }

        if (visibleSessions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.CalendarMonth,
                    title = "No Study Sessions Scheduled",
                    message = "Add a study block or tap Revision Plan to auto-prioritize weak & incomplete CBSE chapters."
                )
            }
        } else {
            items(visibleSessions, key = { it.id }) { session ->
                val isDone = session.status == SessionStatus.COMPLETED.name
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
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isDone,
                            onCheckedChange = { viewModel.toggleSessionCompleted(session) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${session.subject} • ${session.chapterName}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "${session.dateIso} • ${session.timeLabel} • ${session.durationMinutes} min • ${session.priority}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (session.description.isNotBlank()) {
                                Text(session.description, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        IconButton(onClick = { editingSession = session }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit or reschedule")
                        }
                        IconButton(onClick = { viewModel.deleteStudySession(session.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete session", tint = ErrorRose)
                        }
                    }
                }
            }
        }
    }

    editingSession?.let { sess ->
        var subject by remember(sess) { mutableStateOf(sess.subject) }
        var chapter by remember(sess) { mutableStateOf(sess.chapterName) }
        var dateIso by remember(sess) { mutableStateOf(sess.dateIso.ifBlank { todayIso }) }
        var timeLabel by remember(sess) { mutableStateOf(sess.timeLabel) }
        var duration by remember(sess) { mutableStateOf(sess.durationMinutes.toString()) }
        var priority by remember(sess) { mutableStateOf(SessionPriority.fromRaw(sess.priority)) }
        var desc by remember(sess) { mutableStateOf(sess.description) }

        AlertDialog(
            onDismissRequest = { editingSession = null },
            title = { Text(if (sess.id.isBlank()) "Schedule Study Session" else "Edit / Reschedule Session") },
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
                    OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = timeLabel, onValueChange = { timeLabel = it }, label = { Text("Time (e.g. 05:30 PM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = duration, onValueChange = { duration = it.filter { c -> c.isDigit() } }, label = { Text("Duration (mins)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SessionPriority.entries.forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                        }
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Goal / Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveStudySession(
                        sess.copy(
                            subject = subject,
                            chapterName = chapter.ifBlank { "General Revision" },
                            dateIso = dateIso.ifBlank { todayIso },
                            timeLabel = timeLabel.ifBlank { "05:00 PM" },
                            durationMinutes = duration.toLongOrNull()?.coerceIn(10L, 480L) ?: 45L,
                            priority = priority.name,
                            description = desc
                        )
                    )
                    editingSession = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingSession = null }) { Text("Cancel") } }
        )
    }

    generatedPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { generatedPreview = null },
            title = { Text("Suggested Revision Schedule (${preview.size} slots)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Prioritizes weak & incomplete chapters and reserves the final 2 days for mock tests. Existing sessions are preserved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    preview.take(6).forEach { s ->
                        Text("• ${s.dateIso} ${s.timeLabel}: ${s.subject} — ${s.chapterName} (${s.durationMinutes}m)", style = MaterialTheme.typography.bodySmall)
                    }
                    if (preview.size > 6) {
                        Text("+ ${preview.size - 6} more sessions", style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.applyRevisionPlan(preview)
                    generatedPreview = null
                }) { Text("Add to Planner") }
            },
            dismissButton = { TextButton(onClick = { generatedPreview = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HabitTrackerTab(viewModel: StudyViewModel) {
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val logs by viewModel.habitLogs.collectAsStateWithLifecycle()
    var selectedDateIso by remember { mutableStateOf(StudyDomainLogic.todayIso()) }
    var showAddHabit by remember { mutableStateOf(false) }

    val dates = (0 downTo -6).map { StudyDomainLogic.offsetDateIso(it) }
    val logsForDate = logs.filter { it.dateIso == selectedDateIso }.associateBy { it.habitId }
    val activeHabits = habits.filter { it.active }
    val completedCount = activeHabits.count { h -> logsForDate[h.id]?.completed == true }
    val completionPct = if (activeHabits.isEmpty()) 0 else (completedCount * 100) / activeHabits.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Daily Habit Check-In",
                        subtitle = "$selectedDateIso • $completedCount / ${activeHabits.size} completed ($completionPct%)",
                        actionLabel = "+ Custom",
                        onActionClick = { showAddHabit = true }
                    )
                    LinearProgressIndicator(
                        progress = { (completionPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = SuccessGreen
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dates) { d ->
                    FilterChip(
                        selected = selectedDateIso == d,
                        onClick = { selectedDateIso = d },
                        label = { Text(if (d == StudyDomainLogic.todayIso()) "Today" else d.takeLast(5)) }
                    )
                }
            }
        }

        if (activeHabits.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.SelfImprovement,
                    title = "No Habits Configured",
                    message = "Tap + Custom to track study hours, sleep, water, exercise, or reading."
                )
            }
        } else {
            items(activeHabits, key = { it.id }) { habit ->
                val log = logsForDate[habit.id]
                val currentVal = log?.loggedValue ?: 0L
                val isDone = log?.completed == true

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
                            Text(habit.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "$currentVal / ${habit.targetValue} ${habit.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDone) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.logHabit(selectedDateIso, habit, (currentVal - 1L).coerceAtLeast(0L))
                                }
                            ) { Text("-") }
                            Button(
                                onClick = {
                                    viewModel.logHabit(selectedDateIso, habit, currentVal + 1L)
                                }
                            ) { Text("+1") }
                        }
                    }
                }
            }
        }
    }

    if (showAddHabit) {
        var name by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("1") }
        var unit by remember { mutableStateOf("hrs") }

        AlertDialog(
            onDismissRequest = { showAddHabit = false },
            title = { Text("Add Custom Habit") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Habit Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = target, onValueChange = { target = it.filter { c -> c.isDigit() } }, label = { Text("Daily Target") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit (e.g. hrs, mins, pages)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.addHabit(name, target.toLongOrNull()?.coerceAtLeast(1L) ?: 1L, unit)
                        showAddHabit = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddHabit = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PomodoroTab(viewModel: StudyViewModel) {
    val state by viewModel.pomodoroState.collectAsStateWithLifecycle()
    val sessions by viewModel.pomodoroSessions.collectAsStateWithLifecycle()
    var showConfig by remember { mutableStateOf(false) }

    val totalSec = when (state.phase) {
        "STUDY" -> state.studyMinutes * 60
        "SHORT_BREAK" -> state.shortBreakMinutes * 60
        else -> state.longBreakMinutes * 60
    }.coerceAtLeast(1)
    val progress = (state.remainingSeconds.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)
    val mins = state.remainingSeconds / 60
    val secs = state.remainingSeconds % 60
    val timeString = String.format(Locale.US, "%02d:%02d", mins, secs)
    val ringColor = when (state.phase) {
        "STUDY" -> MaterialTheme.colorScheme.primary
        "SHORT_BREAK" -> SuccessGreen
        else -> MaterialTheme.colorScheme.secondary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = ringColor.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = when (state.phase) {
                                    "STUDY" -> "Focus Session"
                                    "SHORT_BREAK" -> "Short Break"
                                    else -> "Long Break"
                                },
                                color = ringColor,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        IconButton(onClick = { showConfig = true }) {
                            Icon(Icons.Filled.Tune, contentDescription = "Configure timer durations")
                        }
                    }

                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
                        Canvas(modifier = Modifier.size(190.dp)) {
                            val stroke = 14.dp.toPx()
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = timeString,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Completed: ${state.completedStudyCount} • ${state.subject}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Physics", "Chemistry", "Mathematics", "English Core")) { subj ->
                            FilterChip(
                                selected = state.subject == subj,
                                onClick = { viewModel.setPomodoroTarget(subj, state.chapterName) },
                                label = { Text(subj) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (state.running) viewModel.pausePomodoro()
                                else viewModel.startOrResumePomodoro()
                            },
                            modifier = Modifier.testTag("pomodoro_toggle_button")
                        ) {
                            Icon(
                                if (state.running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.running) "Pause" else "Start")
                        }
                        OutlinedButton(onClick = { viewModel.resetPomodoro() }) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                        if (state.phase != "STUDY") {
                            AssistChip(
                                onClick = { viewModel.skipPomodoroBreak() },
                                label = { Text("Skip Break") },
                                leadingIcon = { Icon(Icons.Filled.SkipNext, contentDescription = null) }
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Focus Session History",
                subtitle = "${sessions.size} recorded session(s) • ${sessions.sumOf { it.durationMinutes }} min total"
            )
        }

        items(sessions.take(15), key = { it.id }) { s ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${s.subject}${if (s.chapterName.isNotBlank()) " • ${s.chapterName}" else ""}", style = MaterialTheme.typography.titleSmall)
                        Text(s.dateIso, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${s.durationMinutes} min", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showConfig) {
        var studyM by remember(state) { mutableStateOf(state.studyMinutes.toFloat()) }
        var shortM by remember(state) { mutableStateOf(state.shortBreakMinutes.toFloat()) }
        var longM by remember(state) { mutableStateOf(state.longBreakMinutes.toFloat()) }

        AlertDialog(
            onDismissRequest = { showConfig = false },
            title = { Text("Pomodoro Durations") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Focus: ${studyM.toInt()} min")
                    Slider(value = studyM, onValueChange = { studyM = it }, valueRange = 10f..90f)
                    Text("Short Break: ${shortM.toInt()} min")
                    Slider(value = shortM, onValueChange = { shortM = it }, valueRange = 2f..20f)
                    Text("Long Break (every 4 sessions): ${longM.toInt()} min")
                    Slider(value = longM, onValueChange = { longM = it }, valueRange = 10f..45f)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updatePomodoroDurations(studyM.toInt(), shortM.toInt(), longM.toInt())
                    showConfig = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showConfig = false }) { Text("Cancel") } }
        )
    }
}
