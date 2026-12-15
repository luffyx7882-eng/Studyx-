package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.NotificationHelper
import com.example.core.NotificationPreferences
import com.example.data.model.ChapterStatus
import com.example.data.model.SessionStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.state.StudyDomainLogic
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.util.Locale

private data class StudyAlertItem(
    val id: String,
    val title: String,
    val message: String,
    val actionLabel: String,
    val icon: ImageVector,
    val tint: Color,
    val onAction: () -> Unit
)

@Composable
fun NotificationsScreen(
    viewModel: StudyViewModel,
    onOpenPlanner: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenMistakes: () -> Unit
) {
    val context = LocalContext.current
    val savedPrefs by viewModel.notificationPreferences.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val chapters by viewModel.mergedChapters.collectAsStateWithLifecycle()
    val mistakes by viewModel.mistakes.collectAsStateWithLifecycle()

    var studyReminders by remember { mutableStateOf(savedPrefs.studyRemindersEnabled) }
    var habitReminders by remember { mutableStateOf(savedPrefs.habitRemindersEnabled) }
    var revisionReminders by remember { mutableStateOf(savedPrefs.revisionRemindersEnabled) }
    var examCountdownReminders by remember { mutableStateOf(savedPrefs.examCountdownEnabled) }
    var reminderHour by remember { mutableIntStateOf(savedPrefs.reminderHour) }
    var reminderMinute by remember { mutableIntStateOf(savedPrefs.reminderMinute) }
    var actionNotice by remember { mutableStateOf<String?>(null) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(savedPrefs) {
        studyReminders = savedPrefs.studyRemindersEnabled
        habitReminders = savedPrefs.habitRemindersEnabled
        revisionReminders = savedPrefs.revisionRemindersEnabled
        examCountdownReminders = savedPrefs.examCountdownEnabled
        reminderHour = savedPrefs.reminderHour
        reminderMinute = savedPrefs.reminderMinute
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingAction?.invoke()
            pendingAction = null
        } else {
            actionNotice = "Notification permission denied. Enable notifications in Android Settings."
            pendingAction = null
        }
    }

    fun runWithPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            pendingAction = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    val todayIso = StudyDomainLogic.todayIso()
    val todayPendingSessions = sessions.count { it.dateIso == todayIso && it.status != SessionStatus.COMPLETED.name }
    val pendingHabits = (metrics.todayHabitsTotal - metrics.todayHabitsCompleted).coerceAtLeast(0)
    val needsRevisionCount = chapters.count { it.status == ChapterStatus.NEEDS_REVISION }
    val pendingMistakesCount = mistakes.count { !it.revised }

    val primaryColor = MaterialTheme.colorScheme.primary
    val alerts = buildList {
        if (savedPrefs.examCountdownEnabled) {
            add(
                StudyAlertItem(
                    id = "exam_countdown",
                    title = "${metrics.daysUntilExam} Days to CBSE Board Exams",
                    message = "Overall syllabus progress is ${metrics.overallSyllabusPercent}%. Keep your daily ${metrics.dailyTargetMinutes} min target steady.",
                    actionLabel = "Planner",
                    icon = Icons.Filled.EventAvailable,
                    tint = primaryColor,
                    onAction = onOpenPlanner
                )
            )
        }
        if (savedPrefs.studyRemindersEnabled && todayPendingSessions > 0) {
            add(
                StudyAlertItem(
                    id = "today_sessions",
                    title = "$todayPendingSessions Study Session(s) Pending Today",
                    message = "Review your scheduled chapters in the Study Timetable to hit today's target.",
                    actionLabel = "Open",
                    icon = Icons.Filled.CalendarMonth,
                    tint = WarningAmber,
                    onAction = onOpenPlanner
                )
            )
        }
        if (savedPrefs.habitRemindersEnabled && pendingHabits > 0) {
            add(
                StudyAlertItem(
                    id = "habits_pending",
                    title = "$pendingHabits Daily Habit(s) Remaining",
                    message = "${metrics.todayHabitsCompleted}/${metrics.todayHabitsTotal} habits checked off today.",
                    actionLabel = "Check In",
                    icon = Icons.Filled.SelfImprovement,
                    tint = SuccessGreen,
                    onAction = onOpenHabits
                )
            )
        }
        if (savedPrefs.revisionRemindersEnabled && needsRevisionCount > 0) {
            add(
                StudyAlertItem(
                    id = "revision_needed",
                    title = "$needsRevisionCount Chapter(s) Marked Needs Revision",
                    message = "Prioritize these weak or flagged chapters before your next mock test.",
                    actionLabel = "Chapters",
                    icon = Icons.Filled.AutoAwesome,
                    tint = WarningAmber,
                    onAction = onOpenChapters
                )
            )
        }
        if (savedPrefs.revisionRemindersEnabled && pendingMistakesCount > 0) {
            add(
                StudyAlertItem(
                    id = "pending_mistakes",
                    title = "$pendingMistakesCount Unrevised Mock Test Mistake(s)",
                    message = "Retry incorrect questions from your Mistake Notebook to boost accuracy.",
                    actionLabel = "Review",
                    icon = Icons.Filled.Warning,
                    tint = ErrorRose,
                    onAction = onOpenMistakes
                )
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Notifications & Reminders",
                subtitle = "Live study alerts and daily reminder schedule"
            )
        }

        if (actionNotice != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = actionNotice!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        if (alerts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.CheckCircle,
                    title = "All Caught Up!",
                    message = "You have no pending revision, habit, or study alerts right now."
                )
            }
        } else {
            items(alerts, key = { it.id }) { alert ->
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
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                alert.icon,
                                contentDescription = alert.title,
                                tint = alert.tint,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(alert.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    alert.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        AssistChip(onClick = alert.onAction, label = { Text(alert.actionLabel) })
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Reminder Settings", style = MaterialTheme.typography.titleMedium)
                    }

                    NotificationSwitchRow("Daily Study Reminders", studyReminders) { studyReminders = it }
                    NotificationSwitchRow("Habit Check-in Reminders", habitReminders) { habitReminders = it }
                    NotificationSwitchRow("Revision Alerts", revisionReminders) { revisionReminders = it }
                    NotificationSwitchRow("Exam Countdown Updates", examCountdownReminders) { examCountdownReminders = it }

                    Text(
                        "Daily Reminder Time: ${String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7 to 0, 17 to 0, 19 to 0, 21 to 0).forEach { (h, m) ->
                            FilterChip(
                                selected = reminderHour == h && reminderMinute == m,
                                onClick = {
                                    reminderHour = h
                                    reminderMinute = m
                                },
                                label = { Text(String.format(Locale.US, "%02d:%02d", h, m)) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val updated = NotificationPreferences(
                                    studyRemindersEnabled = studyReminders,
                                    habitRemindersEnabled = habitReminders,
                                    revisionRemindersEnabled = revisionReminders,
                                    examCountdownEnabled = examCountdownReminders,
                                    reminderHour = reminderHour,
                                    reminderMinute = reminderMinute
                                )
                                viewModel.saveNotificationPreferences(updated)
                                if (studyReminders || habitReminders || revisionReminders || examCountdownReminders) {
                                    runWithPermission {
                                        NotificationHelper.scheduleDailyReminder(
                                            context = context,
                                            hour = reminderHour,
                                            minute = reminderMinute,
                                            title = "StudyX Daily Reminder",
                                            body = "Stay on track with today's CBSE Class 12 study plan and habits."
                                        )
                                        actionNotice = "Daily reminder scheduled for ${String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute)}."
                                    }
                                } else {
                                    NotificationHelper.cancelReminder(context)
                                    actionNotice = "Daily reminders disabled."
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_reminders_button")
                        ) {
                            Text("Save Reminders")
                        }
                        OutlinedButton(
                            onClick = {
                                runWithPermission {
                                    val sent = NotificationHelper.showReminderNotification(
                                        context = context,
                                        title = "StudyX Reminder Ready",
                                        body = "Your CBSE Class 12 study notifications are active."
                                    )
                                    actionNotice = if (sent) "Test notification sent." else "Unable to display notification."
                                }
                            },
                            modifier = Modifier.testTag("test_notification_button")
                        ) {
                            Text("Test")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
