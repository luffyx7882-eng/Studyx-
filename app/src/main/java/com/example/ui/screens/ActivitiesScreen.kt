package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SessionStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTileCard
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ActivityCategory(val label: String) {
    ALL("All"),
    FOCUS("Focus"),
    TESTS("Mock Tests"),
    SESSIONS("Planner"),
    HABITS("Habits"),
    NOTES("Notes & Files")
}

private data class StudentActivityItem(
    val id: String,
    val category: ActivityCategory,
    val title: String,
    val subtitle: String,
    val badge: String,
    val sortMillis: Long,
    val icon: ImageVector,
    val tint: Color
)

@Composable
fun ActivitiesScreen(
    viewModel: StudyViewModel,
    onOpenFocus: () -> Unit,
    onOpenTests: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenNotesFiles: () -> Unit
) {
    val pomodoros by viewModel.pomodoroSessions.collectAsStateWithLifecycle()
    val attempts by viewModel.testAttempts.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val habitLogs by viewModel.habitLogs.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val pdfDocs by viewModel.pdfDocs.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf(ActivityCategory.ALL) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    val allActivities = remember(
        pomodoros,
        attempts,
        sessions,
        habits,
        habitLogs,
        notes,
        pdfDocs,
        primaryColor,
        secondaryColor,
        tertiaryColor
    ) {
        val list = mutableListOf<StudentActivityItem>()
        val habitsById = habits.associateBy { it.id }
        val isoParser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val displayDateFmt = SimpleDateFormat("dd MMM", Locale.getDefault())

        fun parseDateMillis(dateIso: String, fallback: Long): Long {
            if (fallback > 0L) return fallback
            return runCatching { isoParser.parse(dateIso)?.time ?: 0L }.getOrDefault(0L)
        }

        pomodoros.forEach { p ->
            list += StudentActivityItem(
                id = "pomo_${p.id}",
                category = ActivityCategory.FOCUS,
                title = "Focus Session • ${p.subject}",
                subtitle = "${p.dateIso}${if (p.chapterName.isNotBlank()) " • ${p.chapterName}" else ""}",
                badge = "${p.durationMinutes} min",
                sortMillis = parseDateMillis(p.dateIso, p.createdAt?.toDate()?.time ?: 0L),
                icon = Icons.Filled.Timer,
                tint = WarningAmber
            )
        }

        attempts.forEach { t ->
            val ts = t.createdAt?.toDate()?.time ?: 0L
            val whenLabel = if (ts > 0L) "${displayDateFmt.format(Date(ts))} • " else ""
            list += StudentActivityItem(
                id = "test_${t.id}",
                category = ActivityCategory.TESTS,
                title = t.title,
                subtitle = "$whenLabel${t.subjectFilter} • ${t.correctCount}✓ ${t.incorrectCount}✗",
                badge = "${t.accuracyPercent}%",
                sortMillis = ts,
                icon = Icons.Filled.Quiz,
                tint = secondaryColor
            )
        }

        sessions.forEach { s ->
            val done = s.status == SessionStatus.COMPLETED.name
            list += StudentActivityItem(
                id = "sess_${s.id}",
                category = ActivityCategory.SESSIONS,
                title = "${s.subject} • ${s.chapterName}",
                subtitle = "${s.dateIso} at ${s.timeLabel} • ${s.durationMinutes} min",
                badge = if (done) "Completed" else "Planned",
                sortMillis = parseDateMillis(s.dateIso, s.updatedAt?.toDate()?.time ?: s.createdAt?.toDate()?.time ?: 0L),
                icon = if (done) Icons.Filled.CheckCircle else Icons.Filled.CalendarMonth,
                tint = if (done) SuccessGreen else primaryColor
            )
        }

        habitLogs.filter { it.loggedValue > 0L }.forEach { log ->
            val h = habitsById[log.habitId]
            if (h != null) {
                list += StudentActivityItem(
                    id = "hab_${log.id}",
                    category = ActivityCategory.HABITS,
                    title = "Habit: ${h.name}",
                    subtitle = "${log.dateIso} • ${log.loggedValue}/${h.targetValue} ${h.unit}",
                    badge = if (log.completed) "Done" else "Logged",
                    sortMillis = parseDateMillis(log.dateIso, log.updatedAt?.toDate()?.time ?: 0L),
                    icon = Icons.Filled.SelfImprovement,
                    tint = SuccessGreen
                )
            }
        }

        pdfDocs.forEach { d ->
            val ts = d.createdAt?.toDate()?.time ?: 0L
            val whenLabel = if (ts > 0L) "${displayDateFmt.format(Date(ts))} • " else ""
            list += StudentActivityItem(
                id = "file_${d.id}",
                category = ActivityCategory.NOTES,
                title = "Uploaded File: ${d.title}",
                subtitle = "$whenLabel${d.subject} • ${d.chapterName}",
                badge = "Offline",
                sortMillis = ts,
                icon = Icons.Filled.UploadFile,
                tint = tertiaryColor
            )
        }

        notes.forEach { n ->
            val ts = n.updatedAt?.toDate()?.time ?: n.createdAt?.toDate()?.time ?: 0L
            val whenLabel = if (ts > 0L) "${displayDateFmt.format(Date(ts))} • " else ""
            list += StudentActivityItem(
                id = "note_${n.id}",
                category = ActivityCategory.NOTES,
                title = "Note: ${n.title}",
                subtitle = "$whenLabel${n.subject} • ${n.chapterName}",
                badge = if (n.pinned) "Pinned" else "Saved",
                sortMillis = ts,
                icon = Icons.AutoMirrored.Filled.NoteAdd,
                tint = primaryColor
            )
        }

        list.sortedByDescending { it.sortMillis }
    }

    val filtered = remember(allActivities, selectedCategory) {
        if (selectedCategory == ActivityCategory.ALL) allActivities
        else allActivities.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Student Activities",
                subtitle = "Your focus sessions, mock tests, planner logs, habits, and notes"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTileCard(
                    label = "Total Study",
                    value = "${metrics.totalStudyMinutes}m",
                    helper = "${pomodoros.size} focus blocks",
                    icon = Icons.Filled.Timer,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatTileCard(
                    label = "Logged Items",
                    value = "${allActivities.size}",
                    helper = "${attempts.size} tests • ${notes.size + pdfDocs.size} notes",
                    icon = Icons.Filled.History,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ActivityCategory.entries) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.label) },
                        modifier = Modifier.testTag("activity_filter_${category.name.lowercase()}")
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "No Recorded Activities Yet",
                    message = "Complete a Pomodoro focus session, take a mock test, log a habit, or upload notes to see your study history here."
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            when (item.category) {
                                ActivityCategory.FOCUS -> onOpenFocus()
                                ActivityCategory.TESTS -> onOpenTests()
                                ActivityCategory.SESSIONS -> onOpenPlanner()
                                ActivityCategory.HABITS -> onOpenHabits()
                                ActivityCategory.NOTES -> onOpenNotesFiles()
                                ActivityCategory.ALL -> Unit
                            }
                        },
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                item.icon,
                                contentDescription = item.category.label,
                                tint = item.tint,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            color = item.tint.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = item.badge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = item.tint,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
