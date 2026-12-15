package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ChapterDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    companion object {
        fun fromRaw(raw: String): ChapterDifficulty =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class ChapterStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    NEEDS_REVISION("Needs Revision");

    companion object {
        fun fromRaw(raw: String): ChapterStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

enum class QuestionType(val label: String) {
    MCQ("MCQ"),
    SHORT_ANSWER("Short Answer"),
    LONG_ANSWER("Long Answer"),
    NUMERICAL("Numerical"),
    CASE_BASED("Case-Based"),
    ASSERTION_REASONING("Assertion & Reasoning");

    companion object {
        fun fromRaw(raw: String): QuestionType =
            entries.firstOrNull { it.name == raw } ?: MCQ
    }
}

enum class QuestionSourceCategory(val label: String) {
    USER_CUSTOM("Personal"),
    SAMPLE_PRACTICE("Sample Practice"),
    IMPORTANT_CONCEPT("Important Concept"),
    OFFICIAL_PYQ("Official PYQ");

    companion object {
        fun fromRaw(raw: String): QuestionSourceCategory =
            entries.firstOrNull { it.name == raw } ?: SAMPLE_PRACTICE
    }
}

enum class SessionPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    companion object {
        fun fromRaw(raw: String): SessionPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class SessionStatus(val label: String) {
    PLANNED("Planned"),
    COMPLETED("Completed"),
    MISSED("Missed");

    companion object {
        fun fromRaw(raw: String): SessionStatus =
            entries.firstOrNull { it.name == raw } ?: PLANNED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val board: String = "CBSE",
    val academicClass: String = "12",
    val academicYear: String = "2026-27",
    val stream: String = "Science PCM",
    val selectedSubjects: List<String> = listOf("Physics", "Chemistry", "Mathematics", "English Core"),
    val examDateMillis: Long = System.currentTimeMillis() + 75L * 86_400_000L,
    val dailyStudyTargetMinutes: Long = 240L,
    val preferredStudyHours: String? = "06:00 AM - 08:30 AM, 05:30 PM - 08:30 PM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChapterProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val name: String = "",
    val difficulty: String = ChapterDifficulty.MEDIUM.name,
    val status: String = ChapterStatus.NOT_STARTED.name,
    val completionPercent: Long = 0L,
    val revisionCount: Long = 0L,
    val academicYear: String = "2026-27",
    val customChapter: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomQuestion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val board: String = "CBSE",
    val academicYear: String = "2026-27",
    val academicClass: String = "12",
    val subject: String = "Physics",
    val chapterId: String = "",
    val chapterName: String = "",
    val topic: String = "",
    val questionType: String = QuestionType.MCQ.name,
    val sourceCategory: String = QuestionSourceCategory.USER_CUSTOM.name,
    val marks: Long = 1L,
    val difficulty: String = ChapterDifficulty.MEDIUM.name,
    val sourceLabel: String = "Student Note",
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val explanation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuestionState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookmarked: Boolean = false,
    val difficult: Boolean = false,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subjectFilter: String = "All",
    val chapterFilter: String = "All",
    val totalMarks: Long = 0L,
    val obtainedMarks: Long = 0L,
    val correctCount: Long = 0L,
    val incorrectCount: Long = 0L,
    val unansweredCount: Long = 0L,
    val accuracyPercent: Long = 0L,
    val durationSeconds: Long = 0L,
    val weakChapters: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MistakeEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val questionId: String = "",
    val subject: String = "",
    val chapterName: String = "",
    val questionPrompt: String = "",
    val selectedAnswer: String = "",
    val correctAnswer: String = "",
    val explanation: String = "",
    val revised: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val chapterName: String = "",
    val dateIso: String = "",
    val timeLabel: String = "05:00 PM",
    val durationMinutes: Long = 45L,
    val priority: String = SessionPriority.MEDIUM.name,
    val description: String = "",
    val status: String = SessionStatus.PLANNED.name,
    val autoGenerated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HabitDefinition(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val targetValue: Long = 1L,
    val unit: String = "hrs",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HabitLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val habitId: String = "",
    val loggedValue: Long = 0L,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PomodoroSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Physics",
    val chapterName: String = "",
    val durationMinutes: Long = 25L,
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FormulaItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Physics",
    val chapterName: String = "",
    val topic: String = "",
    val title: String = "",
    val expression: String = "",
    val personalNote: String = "",
    val bookmarked: Boolean = false,
    val userCreated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val subject: String = "Physics",
    val chapterName: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PdfDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "Physics",
    val chapterName: String = "",
    val uriString: String = "",
    val pageCount: Long = 0L,
    val sizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// Unified display models combining built-in CBSE reference catalog + user Firestore data
data class DisplayQuestion(
    val id: String,
    val board: String,
    val academicYear: String,
    val academicClass: String,
    val subject: String,
    val chapterId: String,
    val chapterName: String,
    val topic: String,
    val questionType: QuestionType,
    val sourceCategory: QuestionSourceCategory,
    val marks: Int,
    val difficulty: ChapterDifficulty,
    val sourceLabel: String,
    val prompt: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String,
    val rubricSteps: List<String> = emptyList(),
    val userCreated: Boolean = false,
    val bookmarked: Boolean = false,
    val markedDifficult: Boolean = false,
    val completed: Boolean = false
)

data class DisplayFormula(
    val id: String,
    val subject: String,
    val chapterName: String,
    val topic: String,
    val title: String,
    val expression: String,
    val personalNote: String,
    val bookmarked: Boolean,
    val userCreated: Boolean
)
