package com.example.data.repository

import com.example.data.model.ChapterDifficulty
import com.example.data.model.DisplayQuestion
import com.example.data.model.QuestionSourceCategory
import com.example.data.model.QuestionType
import java.util.UUID

object DirectQuestionTextParser {

    private val QUESTION_PREFIX = Regex("^(?:Q(?:uestion)?\\s*\\d*[:.)\\-]?|\\d+[:.)])\\s+", RegexOption.IGNORE_CASE)
    private val OPTION_LINE = Regex("^\\(?([A-Da-d])\\)?[.):\\-]\\s+(.+)$")
    private val ANSWER_LINE = Regex("^(?:Ans(?:wer)?|Correct\\s*Answer|Key)\\s*[:.\\-]\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val EXPLANATION_LINE = Regex("^(?:Exp(?:lanation)?|Sol(?:ution)?|Hint)\\s*[:.\\-]\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val MARKS_TAG = Regex("\\[(\\d+)\\s*[Mm](?:arks?)?\\]")

    fun parse(
        rawText: String,
        subject: String,
        chapterName: String = "Direct Text Upload",
        sourceLabel: String = "Direct Text"
    ): List<DisplayQuestion> {
        val cleaned = rawText.replace("\r\n", "\n").trim()
        if (cleaned.isBlank()) return emptyList()

        val blocks = splitIntoQuestionBlocks(cleaned)
        val safeSubject = subject.trim().ifBlank { "Physics" }
        val safeChapter = chapterName.trim().ifBlank { "Direct Text Upload" }

        return blocks.mapNotNull { blockLines ->
            parseBlock(
                lines = blockLines,
                subject = safeSubject,
                chapterName = safeChapter,
                sourceLabel = sourceLabel
            )
        }
    }

    private fun splitIntoQuestionBlocks(text: String): List<List<String>> {
        val allLines = text.lines().map { it.trimEnd() }
        val blocks = mutableListOf<MutableList<String>>()
        var current = mutableListOf<String>()

        fun flush() {
            val trimmed = current.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
            if (trimmed.isNotEmpty()) {
                blocks += trimmed.toMutableList()
            }
            current = mutableListOf()
        }

        for (line in allLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                // Only flush on blank line if current already has substantial content and isn't mid-options
                val hasQuestionAlready = current.any { it.isNotBlank() }
                if (hasQuestionAlready) {
                    flush()
                }
                continue
            }
            val startsNewQuestion = QUESTION_PREFIX.containsMatchIn(trimmed) &&
                current.any { !OPTION_LINE.matches(it.trim()) }
            if (startsNewQuestion) {
                flush()
            }
            current += trimmed
        }
        flush()
        return blocks
    }

    private fun parseBlock(
        lines: List<String>,
        subject: String,
        chapterName: String,
        sourceLabel: String
    ): DisplayQuestion? {
        val promptParts = mutableListOf<String>()
        val options = mutableListOf<String>()
        val optionLetters = mutableListOf<Char>()
        var rawAnswer = ""
        val explanationParts = mutableListOf<String>()
        var inExplanation = false

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isBlank()) continue

            val expMatch = EXPLANATION_LINE.matchEntire(line)
            if (expMatch != null) {
                inExplanation = true
                explanationParts += expMatch.groupValues[1].trim()
                continue
            }

            val ansMatch = ANSWER_LINE.matchEntire(line)
            if (ansMatch != null) {
                inExplanation = false
                rawAnswer = ansMatch.groupValues[1].trim()
                continue
            }

            val optMatch = OPTION_LINE.matchEntire(line)
            if (optMatch != null && !inExplanation && options.size < 4) {
                optionLetters += optMatch.groupValues[1].uppercase().first()
                options += ReadableStudyFormatter.formatReadableStudyText(optMatch.groupValues[2].trim())
                continue
            }

            if (inExplanation) {
                explanationParts += line
            } else {
                val stripped = if (promptParts.isEmpty()) {
                    line.replaceFirst(QUESTION_PREFIX, "").trim()
                } else {
                    line
                }
                if (stripped.isNotBlank()) {
                    promptParts += stripped
                }
            }
        }

        var prompt = ReadableStudyFormatter.formatReadableStudyText(promptParts.joinToString(" ").trim())
        if (prompt.isBlank()) return null

        var marks = if (options.size >= 2) 1 else 2
        MARKS_TAG.find(prompt)?.let { match ->
            marks = match.groupValues[1].toIntOrNull()?.coerceIn(1, 10) ?: marks
            prompt = prompt.removeRange(match.range).trim()
        }

        val resolvedType = if (options.size >= 2) QuestionType.MCQ else QuestionType.SHORT_ANSWER
        val resolvedAnswer = if (resolvedType == QuestionType.MCQ) {
            val singleLetter = rawAnswer.trim().removePrefix("(").removeSuffix(")").removeSuffix(".")
            val byLetterIdx = if (singleLetter.length == 1) {
                optionLetters.indexOf(singleLetter.uppercase().first())
            } else {
                -1
            }
            when {
                byLetterIdx in options.indices -> options[byLetterIdx]
                rawAnswer.isNotBlank() -> {
                    val formatted = ReadableStudyFormatter.formatReadableStudyText(rawAnswer)
                    options.firstOrNull { it.equals(formatted, ignoreCase = true) } ?: formatted
                }
                else -> options.first()
            }
        } else {
            ReadableStudyFormatter.formatReadableStudyText(rawAnswer)
                .ifBlank { "Self-check answer from your uploaded study notes." }
        }

        val explanation = ReadableStudyFormatter.formatReadableStudyText(explanationParts.joinToString("\n").trim())

        return DisplayQuestion(
            id = "dir_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            board = "CBSE",
            academicYear = "2026-27",
            academicClass = "12",
            subject = subject,
            chapterId = "direct_upload",
            chapterName = chapterName,
            topic = chapterName,
            questionType = resolvedType,
            sourceCategory = QuestionSourceCategory.USER_CUSTOM,
            marks = marks,
            difficulty = ChapterDifficulty.MEDIUM,
            sourceLabel = sourceLabel,
            prompt = prompt,
            options = options,
            correctAnswer = resolvedAnswer,
            explanation = explanation,
            rubricSteps = emptyList(),
            userCreated = true
        )
    }
}
