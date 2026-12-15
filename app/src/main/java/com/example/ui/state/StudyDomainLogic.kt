package com.example.ui.state

import com.example.data.model.AcademicCatalog
import com.example.data.model.ChapterDifficulty
import com.example.data.model.ChapterProgress
import com.example.data.model.ChapterStatus
import com.example.data.model.CustomQuestion
import com.example.data.model.DisplayFormula
import com.example.data.model.DisplayQuestion
import com.example.data.model.FormulaItem
import com.example.data.model.HabitDefinition
import com.example.data.model.HabitLog
import com.example.data.model.MistakeEntry
import com.example.data.model.PomodoroSession
import com.example.data.model.QuestionSourceCategory
import com.example.data.model.QuestionState
import com.example.data.model.QuestionType
import com.example.data.model.SessionPriority
import com.example.data.model.SessionStatus
import com.example.data.model.StudySession
import com.example.data.model.TestAttempt
import com.example.data.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class MergedChapter(
    val id: String,
    val subject: String,
    val name: String,
    val difficulty: ChapterDifficulty,
    val status: ChapterStatus,
    val completionPercent: Int,
    val revisionCount: Int,
    val academicYear: String,
    val customChapter: Boolean,
    val topics: List<String>
)

data class DashboardMetrics(
    val daysUntilExam: Int,
    val todayStudyMinutes: Int,
    val totalStudyMinutes: Int,
    val dailyTargetMinutes: Int,
    val overallSyllabusPercent: Int,
    val subjectProgress: List<Pair<String, Int>>,
    val studyStreakDays: Int,
    val todayHabitsCompleted: Int,
    val todayHabitsTotal: Int,
    val weeklyStudyMinutes: List<Pair<String, Int>>,
    val recommendedRevisions: List<MergedChapter>
)

data class ActionableRecommendation(
    val title: String,
    val message: String,
    val subject: String,
    val chapterName: String
)

data class AnalyticsSummary(
    val dailyMinutes: Int,
    val weeklyMinutes: Int,
    val monthlyMinutes: Int,
    val overallAccuracyPercent: Int,
    val averageTestPercent: Int,
    val weakChapters: List<String>,
    val strongChapters: List<String>,
    val totalRevisions: Int,
    val habitConsistencyPercent: Int,
    val recommendations: List<ActionableRecommendation>
)

object StudyDomainLogic {

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val dayLabelFormat = SimpleDateFormat("EEE", Locale.US)

    fun todayIso(): String = isoFormat.format(Date())

    fun offsetDateIso(daysOffset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return isoFormat.format(cal.time)
    }

    fun mergeChapters(
        profile: UserProfile?,
        savedChapters: List<ChapterProgress>
    ): List<MergedChapter> {
        val activeSubjects = profile?.selectedSubjects?.ifEmpty {
            listOf("Physics", "Chemistry", "Mathematics", "English Core")
        } ?: listOf("Physics", "Chemistry", "Mathematics", "English Core")
        val academicYear = profile?.academicYear ?: "2026-27"
        val savedById = savedChapters.associateBy { it.id }

        val catalogMerged = AcademicCatalog.chapters
            .filter { it.subject in activeSubjects }
            .map { cat ->
                val saved = savedById[cat.id]
                MergedChapter(
                    id = cat.id,
                    subject = cat.subject,
                    name = cat.name,
                    difficulty = saved?.let { ChapterDifficulty.fromRaw(it.difficulty) } ?: cat.defaultDifficulty,
                    status = saved?.let { ChapterStatus.fromRaw(it.status) } ?: ChapterStatus.NOT_STARTED,
                    completionPercent = saved?.completionPercent?.toInt() ?: 0,
                    revisionCount = saved?.revisionCount?.toInt() ?: 0,
                    academicYear = saved?.academicYear ?: academicYear,
                    customChapter = false,
                    topics = cat.topics
                )
            }

        val catalogIds = AcademicCatalog.chapters.map { it.id }.toSet()
        val customSaved = savedChapters
            .filter { it.id !in catalogIds }
            .map { saved ->
                MergedChapter(
                    id = saved.id,
                    subject = saved.subject,
                    name = saved.name,
                    difficulty = ChapterDifficulty.fromRaw(saved.difficulty),
                    status = ChapterStatus.fromRaw(saved.status),
                    completionPercent = saved.completionPercent.toInt(),
                    revisionCount = saved.revisionCount.toInt(),
                    academicYear = saved.academicYear,
                    customChapter = true,
                    topics = emptyList()
                )
            }

        return catalogMerged + customSaved
    }

    fun mergeQuestions(
        customQuestions: List<CustomQuestion>,
        questionStates: List<QuestionState>
    ): List<DisplayQuestion> {
        val statesById = questionStates.associateBy { it.id }
        return customQuestions
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            .map { uq ->
                val st = statesById[uq.id]
                DisplayQuestion(
                    id = uq.id,
                    board = uq.board,
                    academicYear = uq.academicYear,
                    academicClass = uq.academicClass,
                    subject = uq.subject,
                    chapterId = uq.chapterId,
                    chapterName = uq.chapterName,
                    topic = uq.topic,
                    questionType = QuestionType.fromRaw(uq.questionType),
                    sourceCategory = QuestionSourceCategory.fromRaw(uq.sourceCategory),
                    marks = uq.marks.toInt(),
                    difficulty = ChapterDifficulty.fromRaw(uq.difficulty),
                    sourceLabel = uq.sourceLabel,
                    prompt = uq.prompt,
                    options = uq.options,
                    correctAnswer = uq.correctAnswer,
                    explanation = uq.explanation,
                    rubricSteps = emptyList(),
                    userCreated = true,
                    bookmarked = st?.bookmarked ?: false,
                    markedDifficult = st?.difficult ?: false,
                    completed = st?.completed ?: false
                )
            }
    }

    fun mergeFormulas(userFormulas: List<FormulaItem>): List<DisplayFormula> {
        val savedById = userFormulas.associateBy { it.id }
        val catalogFormulas = AcademicCatalog.formulas.map { cf ->
            val override = savedById[cf.id]
            DisplayFormula(
                id = cf.id,
                subject = cf.subject,
                chapterName = cf.chapterName,
                topic = cf.topic,
                title = cf.title,
                expression = cf.expression,
                personalNote = override?.personalNote?.ifBlank { cf.referenceNote } ?: cf.referenceNote,
                bookmarked = override?.bookmarked ?: false,
                userCreated = false
            )
        }
        val catalogIds = AcademicCatalog.formulas.map { it.id }.toSet()
        val customFormulas = userFormulas
            .filter { it.id !in catalogIds }
            .map { uf ->
                DisplayFormula(
                    id = uf.id,
                    subject = uf.subject,
                    chapterName = uf.chapterName,
                    topic = uf.topic,
                    title = uf.title,
                    expression = uf.expression,
                    personalNote = uf.personalNote,
                    bookmarked = uf.bookmarked,
                    userCreated = true
                )
            }
        return customFormulas + catalogFormulas
    }

    fun computeDashboardMetrics(
        profile: UserProfile?,
        chapters: List<MergedChapter>,
        studySessions: List<StudySession>,
        pomodoroSessions: List<PomodoroSession>,
        habits: List<HabitDefinition>,
        habitLogs: List<HabitLog>
    ): DashboardMetrics {
        val today = todayIso()
        val examMillis = profile?.examDateMillis ?: (System.currentTimeMillis() + 75L * 86_400_000L)
        val diffDays = ((examMillis - System.currentTimeMillis()) / 86_400_000L).toInt().coerceAtLeast(0)

        val minutesByDate = mutableMapOf<String, Int>()
        pomodoroSessions.forEach { p ->
            minutesByDate[p.dateIso] = (minutesByDate[p.dateIso] ?: 0) + p.durationMinutes.toInt()
        }
        studySessions.filter { it.status == SessionStatus.COMPLETED.name }.forEach { s ->
            minutesByDate[s.dateIso] = (minutesByDate[s.dateIso] ?: 0) + s.durationMinutes.toInt()
        }

        val todayMinutes = minutesByDate[today] ?: 0
        val totalMinutes = minutesByDate.values.sum()
        val dailyTarget = profile?.dailyStudyTargetMinutes?.toInt() ?: 240

        val overallPercent = if (chapters.isEmpty()) 0 else {
            chapters.sumOf { it.completionPercent } / chapters.size
        }

        val activeSubjects = profile?.selectedSubjects ?: listOf("Physics", "Chemistry", "Mathematics", "English Core")
        val subjectProgress = activeSubjects.map { subj ->
            val subCh = chapters.filter { it.subject == subj }
            val pct = if (subCh.isEmpty()) 0 else subCh.sumOf { it.completionPercent } / subCh.size
            subj to pct
        }

        var streak = 0
        for (offset in 0 downTo -30) {
            val d = offsetDateIso(offset)
            val mins = minutesByDate[d] ?: 0
            if (mins > 0) {
                streak++
            } else if (offset < 0) {
                break
            }
        }

        val activeHabits = habits.filter { it.active }
        val todayCompletedHabits = activeHabits.count { habit ->
            habitLogs.any { it.dateIso == today && it.habitId == habit.id && it.completed }
        }

        val weekly = (-6..0).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            val iso = isoFormat.format(cal.time)
            val label = dayLabelFormat.format(cal.time)
            label to (minutesByDate[iso] ?: 0)
        }

        val recommended = chapters
            .filter { it.status == ChapterStatus.NEEDS_REVISION || it.completionPercent < 60 }
            .sortedWith(
                compareBy<MergedChapter> { if (it.status == ChapterStatus.NEEDS_REVISION) 0 else 1 }
                    .thenBy { it.completionPercent }
                    .thenByDescending { it.difficulty.ordinal }
            )
            .take(4)

        return DashboardMetrics(
            daysUntilExam = diffDays,
            todayStudyMinutes = todayMinutes,
            totalStudyMinutes = totalMinutes,
            dailyTargetMinutes = dailyTarget,
            overallSyllabusPercent = overallPercent,
            subjectProgress = subjectProgress,
            studyStreakDays = streak,
            todayHabitsCompleted = todayCompletedHabits,
            todayHabitsTotal = activeHabits.size,
            weeklyStudyMinutes = weekly,
            recommendedRevisions = recommended
        )
    }

    fun computeAnalytics(
        chapters: List<MergedChapter>,
        studySessions: List<StudySession>,
        pomodoroSessions: List<PomodoroSession>,
        testAttempts: List<TestAttempt>,
        mistakes: List<MistakeEntry>,
        habits: List<HabitDefinition>,
        habitLogs: List<HabitLog>
    ): AnalyticsSummary {
        val today = todayIso()
        val last7Days = (-6..0).map { offsetDateIso(it) }.toSet()
        val last30Days = (-29..0).map { offsetDateIso(it) }.toSet()

        val minutesByDate = mutableMapOf<String, Int>()
        pomodoroSessions.forEach { p ->
            minutesByDate[p.dateIso] = (minutesByDate[p.dateIso] ?: 0) + p.durationMinutes.toInt()
        }
        studySessions.filter { it.status == SessionStatus.COMPLETED.name }.forEach { s ->
            minutesByDate[s.dateIso] = (minutesByDate[s.dateIso] ?: 0) + s.durationMinutes.toInt()
        }

        val dailyMin = minutesByDate[today] ?: 0
        val weeklyMin = minutesByDate.filterKeys { it in last7Days }.values.sum()
        val monthlyMin = minutesByDate.filterKeys { it in last30Days }.values.sum()

        val avgAccuracy = if (testAttempts.isEmpty()) 0 else {
            testAttempts.sumOf { it.accuracyPercent.toInt() } / testAttempts.size
        }
        val avgTestPct = if (testAttempts.isEmpty()) 0 else {
            testAttempts.sumOf {
                if (it.totalMarks > 0L) ((it.obtainedMarks * 100L) / it.totalMarks).toInt() else 0
            } / testAttempts.size
        }

        val mistakeCountsByChapter = mistakes.groupingBy { it.chapterName }.eachCount()
        val weakFromTests = testAttempts.flatMap { it.weakChapters }.groupingBy { it }.eachCount()
        val weakChapters = (mistakeCountsByChapter.keys + weakFromTests.keys +
            chapters.filter { it.status == ChapterStatus.NEEDS_REVISION }.map { it.name })
            .distinct()
            .sortedByDescending { (mistakeCountsByChapter[it] ?: 0) + (weakFromTests[it] ?: 0) }
            .take(5)

        val strongChapters = chapters
            .filter { it.completionPercent >= 80 && it.name !in weakChapters }
            .map { it.name }
            .take(5)

        val totalRevisions = chapters.sumOf { it.revisionCount }

        val activeHabitCount = habits.count { it.active }.coerceAtLeast(1)
        val completedLogsLast7 = habitLogs.count { it.dateIso in last7Days && it.completed }
        val habitConsistency = ((completedLogsLast7 * 100) / (activeHabitCount * 7)).coerceIn(0, 100)

        val recs = mutableListOf<ActionableRecommendation>()
        mistakeCountsByChapter.entries
            .filter { it.value >= 2 }
            .sortedByDescending { it.value }
            .take(3)
            .forEach { (chapterName, count) ->
                val subj = mistakes.firstOrNull { it.chapterName == chapterName }?.subject ?: "Physics"
                recs += ActionableRecommendation(
                    title = "Strengthen $chapterName",
                    message = "You logged $count mistakes in $chapterName across recent tests. Schedule a focused revision session.",
                    subject = subj,
                    chapterName = chapterName
                )
            }

        chapters.filter { it.status == ChapterStatus.NEEDS_REVISION }.take(2).forEach { ch ->
            if (recs.none { it.chapterName == ch.name }) {
                recs += ActionableRecommendation(
                    title = "Revision Due: ${ch.name}",
                    message = "${ch.subject} chapter '${ch.name}' is marked Needs Revision (${ch.completionPercent}% done).",
                    subject = ch.subject,
                    chapterName = ch.name
                )
            }
        }

        return AnalyticsSummary(
            dailyMinutes = dailyMin,
            weeklyMinutes = weeklyMin,
            monthlyMinutes = monthlyMin,
            overallAccuracyPercent = avgAccuracy,
            averageTestPercent = avgTestPct,
            weakChapters = weakChapters,
            strongChapters = strongChapters,
            totalRevisions = totalRevisions,
            habitConsistencyPercent = habitConsistency,
            recommendations = recs
        )
    }

    fun generateRevisionPlan(
        userId: String,
        examDateMillis: Long,
        dailyAvailableMinutes: Int,
        chapters: List<MergedChapter>,
        weakChapterNames: Set<String>,
        existingSessions: List<StudySession>
    ): List<StudySession> {
        val daysRemaining = ((examDateMillis - System.currentTimeMillis()) / 86_400_000L).toInt().coerceIn(3, 14)
        val reserveMockDays = if (daysRemaining >= 4) 2 else 0
        val studyDays = (daysRemaining - reserveMockDays).coerceAtLeast(1)

        val prioritized = chapters
            .filter { it.status != ChapterStatus.COMPLETED || it.name in weakChapterNames }
            .sortedWith(
                compareBy<MergedChapter> { if (it.name in weakChapterNames) 0 else 1 }
                    .thenBy {
                        when (it.status) {
                            ChapterStatus.NEEDS_REVISION -> 0
                            ChapterStatus.IN_PROGRESS -> 1
                            ChapterStatus.NOT_STARTED -> 2
                            ChapterStatus.COMPLETED -> 3
                        }
                    }
                    .thenBy { it.completionPercent }
                    .thenByDescending { it.difficulty.ordinal }
            )
            .ifEmpty { chapters.take(6) }

        val existingKeys = existingSessions.map { "${it.dateIso}_${it.timeLabel}" }.toSet()
        val proposed = mutableListOf<StudySession>()
        val slotMinutes = (dailyAvailableMinutes / 2).coerceIn(30, 120)
        var chapterIdx = 0

        for (dayOffset in 1..studyDays) {
            val dateIso = offsetDateIso(dayOffset)
            listOf("06:30 AM", "05:30 PM").forEach { slot ->
                if ("${dateIso}_${slot}" !in existingKeys && prioritized.isNotEmpty()) {
                    val ch = prioritized[chapterIdx % prioritized.size]
                    chapterIdx++
                    val isWeak = ch.name in weakChapterNames || ch.status == ChapterStatus.NEEDS_REVISION
                    proposed += StudySession(
                        userId = userId,
                        subject = ch.subject,
                        chapterName = ch.name,
                        dateIso = dateIso,
                        timeLabel = slot,
                        durationMinutes = slotMinutes.toLong(),
                        priority = if (isWeak) SessionPriority.HIGH.name else SessionPriority.MEDIUM.name,
                        description = if (isWeak) {
                            "Priority weak-chapter revision & targeted practice"
                        } else {
                            "NCERT review & question practice (${ch.completionPercent}% complete)"
                        },
                        status = SessionStatus.PLANNED.name,
                        autoGenerated = true
                    )
                }
            }
        }

        // Reserve final 2 days for full mock examinations when sufficient time remains
        for (mockOffset in (studyDays + 1)..daysRemaining) {
            val dateIso = offsetDateIso(mockOffset)
            if ("${dateIso}_10:00 AM" !in existingKeys) {
                proposed += StudySession(
                    userId = userId,
                    subject = "All Subjects",
                    chapterName = "Full Syllabus Mock Exam & Mistake Review",
                    dateIso = dateIso,
                    timeLabel = "10:00 AM",
                    durationMinutes = 120L,
                    priority = SessionPriority.HIGH.name,
                    description = "Timed mock exam + review of mistake notebook before boards",
                    status = SessionStatus.PLANNED.name,
                    autoGenerated = true
                )
            }
        }

        return proposed
    }
}
