package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.NotificationHelper
import com.example.core.NotificationPreferences
import com.example.data.model.AcademicCatalog
import com.example.data.model.UserProfile
import com.example.ui.auth.signOutUser
import com.example.ui.components.SectionHeader
import com.example.ui.state.StudyViewModel
import com.example.ui.state.UiState
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.ThemePreference
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: StudyViewModel,
    onOpenNotifications: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()
    val savedNotifPrefs by viewModel.notificationPreferences.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data

    var fullName by remember { mutableStateOf("") }
    var board by remember { mutableStateOf("CBSE") }
    var academicClass by remember { mutableStateOf("12") }
    var academicYear by remember { mutableStateOf("2026-27") }
    var stream by remember { mutableStateOf("Science PCM") }
    var selectedSubjects by remember { mutableStateOf(listOf("Physics", "Chemistry", "Mathematics", "English Core")) }
    var examDateMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 75L * 86_400_000L) }
    var dailyTargetMinutes by remember { mutableLongStateOf(240L) }
    var preferredStudyHours by remember { mutableStateOf("") }

    var showExamDatePicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var accountActionMessage by remember { mutableStateOf<String?>(null) }

    var studyReminders by remember { mutableStateOf(savedNotifPrefs.studyRemindersEnabled) }
    var habitReminders by remember { mutableStateOf(savedNotifPrefs.habitRemindersEnabled) }
    var revisionReminders by remember { mutableStateOf(savedNotifPrefs.revisionRemindersEnabled) }
    var examCountdownReminders by remember { mutableStateOf(savedNotifPrefs.examCountdownEnabled) }
    var reminderHour by remember { mutableStateOf(savedNotifPrefs.reminderHour) }
    var reminderMinute by remember { mutableStateOf(savedNotifPrefs.reminderMinute) }

    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingNotificationAction?.invoke()
            pendingNotificationAction = null
        } else {
            accountActionMessage = "Notification permission denied. You can enable it in Android Settings."
            pendingNotificationAction = null
        }
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            pendingNotificationAction = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    LaunchedEffect(profile) {
        if (profile != null) {
            fullName = profile.fullName
            board = profile.board
            academicClass = profile.academicClass
            academicYear = profile.academicYear
            stream = profile.stream
            selectedSubjects = profile.selectedSubjects.ifEmpty {
                AcademicCatalog.streams[profile.stream] ?: listOf("Physics", "Chemistry", "Mathematics")
            }
            examDateMillis = profile.examDateMillis
            dailyTargetMinutes = profile.dailyStudyTargetMinutes
            preferredStudyHours = profile.preferredStudyHours.orEmpty()
        }
    }

    LaunchedEffect(savedNotifPrefs) {
        studyReminders = savedNotifPrefs.studyRemindersEnabled
        habitReminders = savedNotifPrefs.habitRemindersEnabled
        revisionReminders = savedNotifPrefs.revisionRemindersEnabled
        examCountdownReminders = savedNotifPrefs.examCountdownEnabled
        reminderHour = savedNotifPrefs.reminderHour
        reminderMinute = savedNotifPrefs.reminderMinute
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Student Summary Header
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(22.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!profile?.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = profile?.photoUrl,
                            contentDescription = "Student profile photo",
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.School,
                                contentDescription = "Student profile icon",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.fullName?.ifBlank { "CBSE Scholar" } ?: "CBSE Scholar",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = profile?.email ?: Firebase.auth.currentUser?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$board Class $academicClass • $stream • Session $academicYear",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (accountActionMessage != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = accountActionMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Editable Profile Card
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
                        title = "Academic Profile",
                        subtitle = "Configure stream, subjects, board exam date, and daily study target"
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = board,
                            onValueChange = { board = it },
                            label = { Text("Board") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = academicClass,
                            onValueChange = { academicClass = it },
                            label = { Text("Class") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                        OutlinedTextField(
                            value = academicYear,
                            onValueChange = { academicYear = it },
                            label = { Text("Session") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Academic Stream", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AcademicCatalog.streams.keys.forEach { streamKey ->
                            FilterChip(
                                selected = stream == streamKey,
                                onClick = {
                                    stream = streamKey
                                    selectedSubjects = AcademicCatalog.streams[streamKey] ?: selectedSubjects
                                },
                                label = { Text(streamKey) }
                            )
                        }
                    }

                    Text("Selected Subjects (${selectedSubjects.size})", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AcademicCatalog.allSubjects.forEach { subj ->
                            val isSelected = subj in selectedSubjects
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedSubjects = if (isSelected && selectedSubjects.size > 1) {
                                        selectedSubjects - subj
                                    } else if (!isSelected) {
                                        selectedSubjects + subj
                                    } else {
                                        selectedSubjects
                                    }
                                },
                                label = { Text(subj) }
                            )
                        }
                    }

                    // Board Exam Date Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Board Exam Target Date", style = MaterialTheme.typography.labelLarge)
                            Text(
                                dateFormatter.format(Date(examDateMillis)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = { showExamDatePicker = true },
                            modifier = Modifier.testTag("pick_exam_date_button")
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Change Date")
                        }
                    }

                    // Daily Study Target
                    Text(
                        "Daily Study Target: $dailyTargetMinutes min (${String.format(Locale.US, "%.1f", dailyTargetMinutes / 60f)} hrs)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = dailyTargetMinutes.toFloat().coerceIn(60f, 480f),
                        onValueChange = { dailyTargetMinutes = ((it / 15f).roundToInt() * 15).toLong() },
                        valueRange = 60f..480f
                    )

                    OutlinedTextField(
                        value = preferredStudyHours,
                        onValueChange = { preferredStudyHours = it },
                        label = { Text("Preferred Study Hours (e.g., 6–8 AM, 6–9 PM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val current = profile ?: UserProfile(userId = viewModel.currentUserId)
                            viewModel.updateProfile(
                                current.copy(
                                    userId = viewModel.currentUserId,
                                    fullName = fullName.trim().ifBlank { "CBSE Student" },
                                    board = board.trim().ifBlank { "CBSE" },
                                    academicClass = academicClass.trim().ifBlank { "12" },
                                    academicYear = academicYear.trim().ifBlank { "2026-27" },
                                    stream = stream,
                                    selectedSubjects = selectedSubjects,
                                    examDateMillis = examDateMillis,
                                    dailyStudyTargetMinutes = dailyTargetMinutes,
                                    preferredStudyHours = preferredStudyHours.trim().ifBlank { null }
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_profile_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Profile")
                    }
                }
            }
        }

        // Theme Settings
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
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = themePreference == pref,
                                onClick = { viewModel.setThemePreference(pref) },
                                label = { Text(pref.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                modifier = Modifier.testTag("theme_${pref.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Reminders & Notifications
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Study Reminders", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = onOpenNotifications) {
                            Text("View Alerts")
                        }
                    }

                    ReminderToggleRow("Daily Study Reminders", studyReminders) { studyReminders = it }
                    ReminderToggleRow("Habit Check-in Reminders", habitReminders) { habitReminders = it }
                    ReminderToggleRow("Revision Alerts", revisionReminders) { revisionReminders = it }
                    ReminderToggleRow("Exam Countdown Updates", examCountdownReminders) { examCountdownReminders = it }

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
                                    runWithNotificationPermission {
                                        NotificationHelper.scheduleDailyReminder(
                                            context = context,
                                            hour = reminderHour,
                                            minute = reminderMinute,
                                            title = "StudyX Daily Reminder",
                                            body = "Stay on track with today's CBSE Class 12 study plan and habits."
                                        )
                                        accountActionMessage = "Daily reminder scheduled for ${String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute)}."
                                    }
                                } else {
                                    NotificationHelper.cancelReminder(context)
                                    accountActionMessage = "Daily reminders disabled."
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
                                runWithNotificationPermission {
                                    val sent = NotificationHelper.showReminderNotification(
                                        context = context,
                                        title = "StudyX Reminder Ready",
                                        body = "Your CBSE Class 12 study notifications are active."
                                    )
                                    accountActionMessage = if (sent) "Test notification sent." else "Unable to display notification."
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

        // Data Export & Account Controls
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
                    SectionHeader(title = "Data & Account")

                    OutlinedButton(
                        onClick = {
                            val json = viewModel.buildExportJson()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, "StudyX Academic Export")
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export StudyX Data (JSON)"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_json_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Study Data (JSON)")
                    }

                    OutlinedButton(
                        onClick = {
                            signOutUser(
                                credentialManager = credentialManager,
                                scope = scope
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }

                    Button(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ErrorRose,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Delete Account & Data")
                    }
                }
            }
        }
    }

    if (showExamDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = examDateMillis)
        DatePickerDialog(
            onDismissRequest = { showExamDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { examDateMillis = it }
                        showExamDatePicker = false
                    }
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showExamDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteDialog = false },
            title = { Text("Delete Account & Study Data?") },
            text = {
                Text("This permanently deletes your StudyX notes, mock test records, mistake notebook, and profile from the cloud. This cannot be undone.")
            },
            confirmButton = {
                Button(
                    enabled = !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ErrorRose,
                        contentColor = Color.White
                    ),
                    onClick = {
                        isDeletingAccount = true
                        scope.launch {
                            val dataResult = viewModel.deleteAccountData()
                            if (dataResult.isFailure) {
                                isDeletingAccount = false
                                showDeleteDialog = false
                                accountActionMessage = dataResult.exceptionOrNull()?.localizedMessage
                                    ?: "Failed to remove cloud study records."
                                return@launch
                            }
                            try {
                                Firebase.auth.currentUser?.delete()?.await()
                                try {
                                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                                } catch (_: Exception) {
                                }
                                isDeletingAccount = false
                                showDeleteDialog = false
                            } catch (_: FirebaseAuthRecentLoginRequiredException) {
                                isDeletingAccount = false
                                showDeleteDialog = false
                                accountActionMessage = "For security, please sign out and sign in with Google again before deleting your account."
                            } catch (e: Exception) {
                                isDeletingAccount = false
                                showDeleteDialog = false
                                accountActionMessage = e.localizedMessage ?: "Account deletion failed."
                            }
                        }
                    }
                ) {
                    Text(if (isDeletingAccount) "Deleting..." else "Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingAccount,
                    onClick = { showDeleteDialog = false }
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ReminderToggleRow(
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
