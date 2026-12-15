package com.example

import com.example.data.model.QuestionType
import com.example.data.repository.DirectQuestionTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectQuestionTextParserTest {

    @Test
    fun parse_mcqWithLetterAnswerResolvesExactOption() {
        val raw = """
            Q1. What is the SI unit of electric flux?
            A) V/m
            B) N*m^2/C
            C) C/m^2
            D) J/C
            Ans: B
            Explanation: Flux equals E * A, so N/C * m^2.
        """.trimIndent()

        val result = DirectQuestionTextParser.parse(raw, subject = "Physics")
        assertEquals(1, result.size)
        val q = result.first()
        assertEquals(QuestionType.MCQ, q.questionType)
        assertEquals(4, q.options.size)
        assertEquals("N*m²/C", q.correctAnswer)
        assertEquals("Direct Text", q.sourceLabel)
        assertTrue(q.explanation.contains("Flux equals"))
    }

    @Test
    fun parse_multipleSubjectiveQuestionsSplitsCleanly() {
        val raw = """
            1. State Gauss's law in electrostatics.
            Ans: Total electric flux equals q / epsilon_0.

            2. Define electric dipole moment. [3M]
            Ans: Product of either charge and dipole length.
        """.trimIndent()

        val result = DirectQuestionTextParser.parse(raw, subject = "Physics", chapterName = "Electrostatics")
        assertEquals(2, result.size)
        assertEquals(QuestionType.SHORT_ANSWER, result[0].questionType)
        assertEquals(3, result[1].marks)
        assertEquals("Electrostatics", result[1].chapterName)
    }

    @Test
    fun parse_blankTextReturnsEmpty() {
        assertTrue(DirectQuestionTextParser.parse("   \n  ", "Physics").isEmpty())
    }
}
