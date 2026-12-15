package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ScoreTrendChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTileCard
import com.example.ui.components.SubjectProgressRow
import com.example.ui.state.StudyViewModel
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun AnalyticsScreen(
    viewModel: StudyViewModel,
    onScheduleWeakChapter: (subject: String, chapterName: String) -> Unit
) {
    val summary by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val attempts by viewModel.testAttempts.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Academic Performance",
                subtitle = "Computed directly from your sessions, mock tests, and habits"
            )
        }

        // Daily / Weekly / Monthly study time
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTileCard(
                    label = "Daily",
                    value = "${summary.dailyMinutes}m",
                    helper = "Today",
                    icon = Icons.Filled.Schedule,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatTileCard(
                    label = "Weekly",
                    value = "${summary.weeklyMinutes}m",
                    helper = "Last 7 days",
                    icon = Icons.Filled.TrendingUp,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                StatTileCard(
                    label = "Monthly",
                    value = "${summary.monthlyMinutes}m",
                    helper = "Last 30 days",
                    icon = Icons.Filled.Analytics,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTileCard(
                    label = "Test Accuracy",
                    value = "${summary.overallAccuracyPercent}%",
                    helper = "Avg score ${summary.averageTestPercent}%",
                    icon = Icons.Filled.CheckCircle,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
                StatTileCard(
                    label = "Habit Consistency",
                    value = "${summary.habitConsistencyPercent}%",
                    helper = "${summary.totalRevisions} revisions logged",
                    icon = Icons.Filled.Repeat,
                    accentColor = WarningAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Test Score History Chart
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(title = "Test Score History", subtitle = "Accuracy trend across recent mock tests")
                    Spacer(Modifier.height(10.dp))
                    if (attempts.isEmpty()) {
                        Text(
                            "Complete at least one mock test to view your score trend.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val trend = attempts.take(5).reversed().mapIndexed { idx, t ->
                            "T${idx + 1}" to t.accuracyPercent.toInt()
                        }
                        ScoreTrendChart(scores = trend)
                    }
                }
            }
        }

        // Subject-Wise Completion
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Subject Completion")
                    metrics.subjectProgress.forEach { (subj, pct) ->
                        SubjectProgressRow(subj, pct, MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Weak vs Strong Chapters
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Weak Chapters", style = MaterialTheme.typography.titleSmall, color = ErrorRose)
                        if (summary.weakChapters.isEmpty()) {
                            Text("None detected yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            summary.weakChapters.forEach { ch ->
                                Text("• $ch", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Strong Chapters", style = MaterialTheme.typography.titleSmall, color = SuccessGreen)
                        if (summary.strongChapters.isEmpty()) {
                            Text("Mark chapters ≥80%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            summary.strongChapters.forEach { ch ->
                                Text("• $ch", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // Actionable Recommendations (data-gated)
        item {
            SectionHeader(
                title = "Actionable Insights",
                subtitle = "Generated only when sufficient performance data is recorded"
            )
            Spacer(Modifier.height(8.dp))
            if (summary.recommendations.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Analytics,
                    title = "Gather More Performance Data",
                    message = "Take mock tests or mark chapters needing revision to unlock targeted study recommendations."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.recommendations.forEach { rec ->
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
                                    Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                    Text(rec.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                AssistChip(
                                    onClick = { onScheduleWeakChapter(rec.subject, rec.chapterName) },
                                    label = { Text("Schedule") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
