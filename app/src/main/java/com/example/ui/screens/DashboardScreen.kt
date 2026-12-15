package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.SessionStatus
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTileCard
import com.example.ui.components.SubjectProgressRow
import com.example.ui.components.WeeklyStudyBarChart
import com.example.ui.state.StudyDomainLogic
import com.example.ui.state.StudyViewModel
import com.example.ui.state.UiState
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: StudyViewModel,
    pendingAlertCount: Int,
    onOpenMenu: () -> Unit,
    onNavigateToActivities: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToQuestions: () -> Unit,
    onNavigateToChapters: () -> Unit = onNavigateToQuestions,
    onNavigateToMockTest: () -> Unit,
    onNavigateToMistakes: () -> Unit,
    onNavigateToPlanner: (initialSubTab: Int) -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToChatbot: () -> Unit,
    onNavigateToFormulas: () -> Unit,
    onNavigateToNotesFiles: () -> Unit
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val attempts by viewModel.testAttempts.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val pdfDocs by viewModel.pdfDocs.collectAsStateWithLifecycle()

    val profile: UserProfile? = (profileState as? UiState.Success)?.data
    val todayIso = StudyDomainLogic.todayIso()
    val todayLabel = remember(todayIso) {
        SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
    }
    val todaySessions = sessions.filter { it.dateIso == todayIso }
    val upcomingSessions = sessions.filter { it.dateIso >= todayIso && it.status == SessionStatus.PLANNED.name }
        .sortedBy { it.dateIso }
        .take(3)

    val subjectColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        SuccessGreen,
        WarningAmber
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (profileState is UiState.Error) {
            item {
                ErrorBannerCard((profileState as UiState.Error).message)
            }
        }

        // Personalized Hero Banner with Exam Countdown & Daily Target
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 196.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studyx_hero),
                        contentDescription = "StudyX dashboard header",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xCC1E1B4B),
                                        Color(0xE80F172A)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (!profile?.photoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = profile?.photoUrl,
                                        contentDescription = "Student avatar",
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.School,
                                            contentDescription = "Student avatar",
                                            tint = Color.White
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Hi, ${profile?.fullName?.substringBefore(" ") ?: "Scholar"}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$todayLabel • ${profile?.board ?: "CBSE"} Class ${profile?.academicClass ?: "12"} (${profile?.stream ?: "Science PCM"})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.82f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                color = WarningAmber,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${metrics.daysUntilExam}d",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E1B4B)
                                    )
                                    Text(
                                        text = "to Boards",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF1E1B4B)
                                    )
                                }
                            }
                        }

                        val targetProgress = if (metrics.dailyTargetMinutes > 0) {
                            (metrics.todayStudyMinutes.toFloat() / metrics.dailyTargetMinutes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Today's Study Target",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Text(
                                    "${metrics.todayStudyMinutes} / ${metrics.dailyTargetMinutes} min",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF38BDF8)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { targetProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = Color(0xFF38BDF8),
                                trackColor = Color.White.copy(alpha = 0.22f)
                            )
                        }
                    }
                }
            }
        }

        // Core Real-Time KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTileCard(
                    label = "Total Focus",
                    value = String.format(Locale.US, "%.1fh", metrics.totalStudyMinutes / 60f),
                    helper = "${metrics.totalStudyMinutes} min logged",
                    icon = Icons.Filled.Schedule,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatTileCard(
                    label = "Syllabus",
                    value = "${metrics.overallSyllabusPercent}%",
                    helper = "Across ${metrics.subjectProgress.size} subjects",
                    icon = Icons.Filled.MenuBook,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTileCard(
                    label = "Study Streak",
                    value = "${metrics.studyStreakDays}d",
                    helper = "Consecutive study days",
                    icon = Icons.Filled.LocalFireDepartment,
                    accentColor = WarningAmber,
                    modifier = Modifier.weight(1f)
                )
                StatTileCard(
                    label = "Habits Today",
                    value = "${metrics.todayHabitsCompleted}/${metrics.todayHabitsTotal}",
                    helper = "Daily targets hit",
                    icon = Icons.Filled.CheckCircle,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Reformed Study Hub Grid (Activities, Notifications, Notes, Questions, Mock Test, Chatbot)
        item {
            SectionHeader(
                title = "Study Hub",
                subtitle = "Jump to any workspace or open full Menu",
                actionLabel = "All Menu",
                onActionClick = onOpenMenu
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HubActionCard(
                        title = "My Activities",
                        subtitle = "Sessions & history",
                        icon = Icons.Filled.History,
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "hub_activities",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToActivities
                    )
                    HubActionCard(
                        title = "Notifications",
                        subtitle = if (pendingAlertCount > 0) "$pendingAlertCount alert(s) active" else "All caught up",
                        icon = Icons.Filled.Notifications,
                        accent = if (pendingAlertCount > 0) WarningAmber else SuccessGreen,
                        tag = "hub_notifications",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToNotifications
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HubActionCard(
                        title = "Question Bank",
                        subtitle = "PYQs & solutions",
                        icon = Icons.AutoMirrored.Filled.LibraryBooks,
                        accent = MaterialTheme.colorScheme.tertiary,
                        tag = "hub_question_bank",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToQuestions
                    )
                    HubActionCard(
                        title = "Mock Tests",
                        subtitle = "${attempts.size} test(s) saved",
                        icon = Icons.Filled.Quiz,
                        accent = MaterialTheme.colorScheme.secondary,
                        tag = "hub_mock_test",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToMockTest
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HubActionCard(
                        title = "Notes & Files",
                        subtitle = "${notes.size + pdfDocs.size} offline ready",
                        icon = Icons.AutoMirrored.Filled.NoteAdd,
                        accent = SuccessGreen,
                        tag = "hub_notes_files",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToNotesFiles
                    )
                    HubActionCard(
                        title = "StudyX Chatbot",
                        subtitle = "Ask study doubts",
                        icon = Icons.Filled.SmartToy,
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "hub_chatbot",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToChatbot
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = onOpenMenu,
                        leadingIcon = { Icon(Icons.Filled.Menu, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Menu") }
                    )
                }
                item {
                    AssistChip(
                        onClick = { onNavigateToPlanner(0) },
                        leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Timetable") }
                    )
                }
                item {
                    AssistChip(
                        onClick = { onNavigateToPlanner(1) },
                        leadingIcon = { Icon(Icons.Filled.SelfImprovement, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Habits") }
                    )
                }
                item {
                    AssistChip(
                        onClick = { onNavigateToPlanner(2) },
                        leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Pomodoro") }
                    )
                }
                item {
                    AssistChip(
                        onClick = onNavigateToFormulas,
                        leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Formulas") }
                    )
                }
                item {
                    AssistChip(
                        onClick = onNavigateToMistakes,
                        leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Mistakes") }
                    )
                }
                item {
                    AssistChip(
                        onClick = onNavigateToAnalytics,
                        leadingIcon = { Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Analytics") }
                    )
                }
            }
        }

        // Offline Notes & Uploaded Files Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToNotesFiles() }
                    .testTag("dashboard_offline_notes_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "Offline Notes & Files",
                        subtitle = "${pdfDocs.size} file(s) & ${notes.size} note(s) available offline",
                        actionLabel = "Open Library",
                        onActionClick = onNavigateToNotesFiles
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = SuccessGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.OfflinePin,
                                    contentDescription = "Offline ready",
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Offline Ready",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SuccessGreen
                                )
                            }
                        }
                        AssistChip(
                            onClick = onNavigateToNotesFiles,
                            leadingIcon = { Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Upload from Files") }
                        )
                    }
                }
            }
        }

        // Weekly Study Chart
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Weekly Study Activity",
                        subtitle = "Pomodoro & completed planner sessions (last 7 days)",
                        actionLabel = "Analytics",
                        onActionClick = onNavigateToAnalytics
                    )
                    Spacer(Modifier.height(12.dp))
                    WeeklyStudyBarChart(
                        data = metrics.weeklyStudyMinutes,
                        barColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Subject-wise Progress
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(
                        title = "Subject-Wise Syllabus Progress",
                        actionLabel = "Chapters",
                        onActionClick = onNavigateToChapters
                    )
                    metrics.subjectProgress.forEachIndexed { idx, (subject, pct) ->
                        SubjectProgressRow(
                            subject = subject,
                            percent = pct,
                            accentColor = subjectColors[idx % subjectColors.size]
                        )
                    }
                }
            }
        }

        // Today's Schedule & Upcoming Sessions
        item {
            SectionHeader(
                title = "Today's Schedule",
                subtitle = "${todaySessions.size} session(s) scheduled today",
                actionLabel = "Open Planner",
                onActionClick = { onNavigateToPlanner(0) }
            )
            Spacer(Modifier.height(8.dp))
            if (upcomingSessions.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.CalendarMonth,
                    title = "No Upcoming Study Sessions",
                    message = "Create a session or generate a personalized CBSE revision plan in the Planner.",
                    actionLabel = "Plan Study Session",
                    onAction = { onNavigateToPlanner(0) }
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    upcomingSessions.forEach { session ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                    Text(
                                        "${session.subject} • ${session.chapterName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${session.dateIso} at ${session.timeLabel} • ${session.durationMinutes} min",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AssistChip(
                                    onClick = { viewModel.toggleSessionCompleted(session) },
                                    label = { Text(session.priority) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Mock Test Scores
        item {
            SectionHeader(
                title = "Recent Mock Tests",
                actionLabel = "Take Test",
                onActionClick = onNavigateToMockTest
            )
            Spacer(Modifier.height(8.dp))
            if (attempts.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Quiz,
                    title = "No Mock Tests Taken Yet",
                    message = "Test your Class 12 readiness with timed MCQs & rubrics. Mistakes automatically save to your Mistake Notebook.",
                    actionLabel = "Start Mock Test",
                    onAction = onNavigateToMockTest
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    attempts.take(3).forEach { attempt ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                        "${attempt.subjectFilter} • ${attempt.correctCount} correct, ${attempt.incorrectCount} wrong",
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
        }

        // Recommended Revision Tasks
        if (metrics.recommendedRevisions.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recommended Revision",
                    subtitle = "Prioritized by syllabus status and difficulty"
                )
                Spacer(Modifier.height(8.dp))
            }
            items(metrics.recommendedRevisions, key = { it.id }) { chapter ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                            Text("${chapter.subject} • ${chapter.name}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${chapter.status.label} • ${chapter.completionPercent}% complete • ${chapter.difficulty.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AssistChip(
                            onClick = onNavigateToQuestions,
                            label = { Text("Practice") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
