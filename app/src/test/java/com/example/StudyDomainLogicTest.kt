package com.example

import com.example.data.model.AcademicCatalog
import com.example.data.model.CustomQuestion
import com.example.data.model.QuestionState
import com.example.data.model.QuestionType
import com.example.ui.state.StudyDomainLogic
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class StudyDomainLogicTest {

    @Test
    fun mergeQuestions_containsNoPredefinedQuestionsWhenCustomIsEmpty() {
        assertTrue(AcademicCatalog.questions.isEmpty())
        val merged = StudyDomainLogic.mergeQuestions(
            customQuestions = emptyList(),
            questionStates = emptyList()
        )
        assertTrue(merged.isEmpty())
    }

    @Test
    fun mergeQuestions_preservesFileGeneratedQuestionsAndStates() {
        val custom = CustomQuestion(
            id = "gen_q1",
            subject = "Physics",
            chapterId = "uploaded_file",
            chapterName = "Gauss Law Notes",
            topic = "Electric Flux",
            questionType = QuestionType.MCQ.name,
            marks = 1L,
            difficulty = "MEDIUM",
            sourceLabel = "From Gauss_Notes",
            prompt = "What is total flux through a closed surface enclosing charge q?",
            options = listOf("q / ε₀", "q × ε₀", "Zero", "2q / ε₀"),
            correctAnswer = "q / ε₀",
            explanation = "By Gauss law, Φ = q / ε₀."
        )
        val state = QuestionState(
            id = "gen_q1",
            bookmarked = true,
            difficult = false,
            completed = true
        )

        val merged = StudyDomainLogic.mergeQuestions(listOf(custom), listOf(state))
        assertEquals(1, merged.size)
        val q = merged.first()
        assertEquals("From Gauss_Notes", q.sourceLabel)
        assertEquals(QuestionType.MCQ, q.questionType)
        assertTrue(q.bookmarked)
        assertTrue(q.completed)
    }

    @Test
    fun mergeQuestions_ordersNewestFirst() {
        val older = CustomQuestion(
            id = "q_old",
            prompt = "Older question",
            correctAnswer = "A",
            createdAt = Timestamp(Date(1_000_000L))
        )
        val newer = CustomQuestion(
            id = "q_new",
            prompt = "Newer question",
            correctAnswer = "B",
            createdAt = Timestamp(Date(2_000_000L))
        )
        val merged = StudyDomainLogic.mergeQuestions(listOf(older, newer), emptyList())
        assertEquals(listOf("q_new", "q_old"), merged.map { it.id })
    }
}
