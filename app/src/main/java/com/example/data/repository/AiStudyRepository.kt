package com.example.data.repository

import android.util.Log
import com.example.core.UploadedSourcePayload
import com.example.data.model.ChapterDifficulty
import com.example.data.model.DisplayQuestion
import com.example.data.model.QuestionSourceCategory
import com.example.data.model.QuestionType
import com.example.ui.state.ChatMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID

private const val TAG = "AiStudyRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_CHAT_HISTORY_TURNS = 16
private const val MAX_INPUT_CHARS = 8_000

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "internal",
    "temporarily"
)

private class EmptyAiResponseException(message: String = "AI returned an empty response.") : IllegalStateException(message)

sealed interface ChatStreamChunk {
    data class Delta(val accumulatedText: String) : ChatStreamChunk
    data class Completed(val fullText: String) : ChatStreamChunk
}

enum class GeneratedQuestionStyle(val label: String, val promptGuidance: String) {
    MIXED(
        label = "Mixed",
        promptGuidance = "Include a balanced mix of MCQ (1 mark), SHORT_ANSWER (2 or 3 marks), and LONG_ANSWER / NUMERICAL (3 or 5 marks)."
    ),
    MCQ_ONLY(
        label = "MCQs Only",
        promptGuidance = "Generate ONLY multiple-choice questions (questionType = MCQ, 1 or 2 marks each) with exactly 4 distinct options and correctAnswer matching one option word-for-word."
    ),
    SUBJECTIVE(
        label = "Short / Long",
        promptGuidance = "Generate ONLY subjective questions (SHORT_ANSWER, LONG_ANSWER, NUMERICAL, or CASE_BASED) worth 2, 3, or 5 marks each, with empty options array and detailed rubricSteps."
    )
}

enum class GeneratedDifficultyChoice(val label: String, val promptGuidance: String) {
    MIXED(
        label = "Mixed",
        promptGuidance = "Use a balanced spread of EASY, MEDIUM, and HARD difficulties."
    ),
    EASY(
        label = "Easy",
        promptGuidance = "Make ALL questions EASY difficulty, focusing on core definitions, direct facts, and foundational formulas from the file."
    ),
    MEDIUM(
        label = "Medium",
        promptGuidance = "Make ALL questions MEDIUM difficulty, focusing on standard CBSE application, reasoning, and direct numericals from the file."
    ),
    HARD(
        label = "Hard",
        promptGuidance = "Make ALL questions HARD difficulty, focusing on higher-order thinking, multi-step numericals, derivations, and tricky distinctions from the file."
    )
}

class AiStudyRepository {

    private val chatbotSystemInstruction = content {
        text(
            "You are StudyX Chatbot, a helpful, friendly study companion for CBSE Class 12 students. " +
                "Hold natural multi-turn conversations, remember earlier turns, answer syllabus doubts, solve numericals step by step, " +
                "and answer questions about any uploaded notes, PDFs, or images attached by the student.\n\n" +
                "STRICT READABLE FORMAT RULES (CRITICAL):\n" +
                "1. NEVER write Markdown code formatting: no triple backticks (```), no inline backticks (`), no # or ## headings, no ** or __ bold markers, and no * bullet asterisks.\n" +
                "2. NEVER write raw LaTeX syntax such as \\frac, \\times, \\rightarrow, \\Delta, \\sqrt, $...$, or $$...$$.\n" +
                "3. Instead, write clean, well-spaced human-readable study notes:\n" +
                "   - Use plain short section titles (for example: Formula, Step-by-Step Solution, Key Tip).\n" +
                "   - Use numbered steps (1., 2., 3.) and clean bullet points (• ).\n" +
                "   - Write math with clean readable symbols such as ×, ÷, ±, √, ², ³, π, θ, Δ, →, ≈, ≤, ≥ and clear parentheses like E = kq/r²."
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = chatbotSystemInstruction
        )

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val importantQuestionItemSchema = Schema.obj(
        properties = mapOf(
            "questionType" to Schema.enumeration(
                values = listOf("MCQ", "SHORT_ANSWER", "LONG_ANSWER", "NUMERICAL", "CASE_BASED"),
                description = "Question format"
            ),
            "marks" to Schema.integer(description = "CBSE marks value (1, 2, 3, or 5)"),
            "difficulty" to Schema.enumeration(
                values = listOf("EASY", "MEDIUM", "HARD"),
                description = "Difficulty level"
            ),
            "topic" to Schema.string(description = "Specific topic from the uploaded file"),
            "prompt" to Schema.string(description = "Complete question prompt in plain readable text without Markdown or LaTeX"),
            "options" to Schema.array(
                items = Schema.string(),
                description = "Exactly 4 options if MCQ, otherwise empty array"
            ),
            "correctAnswer" to Schema.string(description = "Exact correct option text (if MCQ) or crisp final model answer"),
            "explanation" to Schema.string(description = "Clear step-by-step readable solution without Markdown or LaTeX"),
            "rubricSteps" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 key marking points in plain text"
            )
        ),
        optionalProperties = listOf("options", "rubricSteps")
    )

    private val importantQuestionsSchema = Schema.obj(
        properties = mapOf(
            "detectedSubject" to Schema.string(description = "Subject inferred from the uploaded file/image"),
            "detectedTopic" to Schema.string(description = "Main chapter or topic covered in the uploaded file/image"),
            "questions" to Schema.array(
                items = importantQuestionItemSchema,
                description = "Important questions derived strictly from the uploaded file or image"
            )
        )
    )

    private val mockTestMcqSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string(description = "Topic covered by this MCQ from the uploaded file"),
            "difficulty" to Schema.enumeration(
                values = listOf("EASY", "MEDIUM", "HARD"),
                description = "Difficulty level"
            ),
            "marks" to Schema.integer(description = "Marks (1 or 2)"),
            "prompt" to Schema.string(description = "Clear exam MCQ stem grounded in the uploaded file, plain readable text"),
            "options" to Schema.array(
                items = Schema.string(),
                description = "Exactly 4 distinct plausible options in plain readable text"
            ),
            "correctAnswer" to Schema.string(description = "Must match one of the 4 options word-for-word"),
            "explanation" to Schema.string(description = "Brief readable explanation referencing the file concept")
        )
    )

    private val mockTestSchema = Schema.obj(
        properties = mapOf(
            "detectedSubject" to Schema.string(description = "Subject inferred from the uploaded file/image"),
            "detectedTopic" to Schema.string(description = "Main topic of the uploaded file/image"),
            "questions" to Schema.array(
                items = mockTestMcqSchema,
                description = "Original multiple-choice test questions strictly derived from the uploaded file or image"
            )
        )
    )

    private fun structuredConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryImportantQuestionsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(importantQuestionsSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackImportantQuestionsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(importantQuestionsSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryMockTestModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(mockTestSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackMockTestModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(mockTestSchema, ThinkingLevel.MINIMAL)
        )
    }

    private fun isNonTransientPolicyOrAuthFailure(e: Throwable): Boolean {
        if (e is ContentBlockedException || e is PromptBlockedException) return true
        val message = e.message.orEmpty().lowercase()
        return "app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (isNonTransientPolicyOrAuthFailure(e)) return false
        if (e is EmptyAiResponseException ||
            e is RequestTimeoutException ||
            e is QuotaExceededException ||
            e is ResponseStoppedException ||
            e is SerializationException
        ) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error (${e::class.simpleName}); falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildSdkHistory(priorMessages: List<ChatMessage>): List<Content> {
        return priorMessages
            .filter { it.text.isNotBlank() }
            .takeLast(MAX_CHAT_HISTORY_TURNS)
            .map { msg ->
                val role = if (msg.isUser) "user" else "model"
                content(role) { text(msg.text) }
            }
    }

    private fun buildSourceContent(
        instructionText: String,
        payload: UploadedSourcePayload
    ): Content = content {
        text(instructionText)
        when (payload) {
            is UploadedSourcePayload.TextContent -> {
                text(
                    "--- UPLOADED FILE: ${payload.title} (${payload.kindLabel}) ---\n" +
                        payload.text +
                        "\n--- END OF FILE ---"
                )
            }
            is UploadedSourcePayload.ImagesContent -> {
                if (payload.noteHint.isNotBlank()) {
                    text("Attached source: ${payload.title} (${payload.noteHint})")
                } else {
                    text("Attached image file: ${payload.title}")
                }
                payload.images.forEach { bmp ->
                    image(bmp)
                }
            }
            is UploadedSourcePayload.PdfInlineContent -> {
                text("Attached PDF study document: ${payload.title}")
                inlineData(bytes = payload.bytes, mimeType = "application/pdf")
            }
        }
    }

    fun streamChatReply(
        priorMessages: List<ChatMessage>,
        subjectContext: String,
        userMessage: String,
        attachment: UploadedSourcePayload? = null
    ): Flow<ChatStreamChunk> = flow {
        val trimmed = userMessage.trim()
        require(trimmed.isNotEmpty()) { "Please enter a message." }
        val safeMessage = trimmed.take(MAX_INPUT_CHARS)
        val contextualMessage = if (subjectContext.isNotBlank() && subjectContext != "General CBSE") {
            "[Subject focus: $subjectContext]\n$safeMessage"
        } else {
            safeMessage
        }
        val history = buildSdkHistory(priorMessages)

        val turnContent = if (attachment != null) {
            buildSourceContent(
                instructionText = "Student message regarding attached file '${attachment.title}':\n$contextualMessage",
                payload = attachment
            )
        } else {
            content("user") { text(contextualMessage) }
        }

        val finalReply = try {
            runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val chat = model.startChat(history = history)
                val buffer = StringBuilder()
                chat.sendMessageStream(turnContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(
                            ChatStreamChunk.Delta(
                                ReadableStudyFormatter.formatReadableStudyText(buffer.toString())
                            )
                        )
                    }
                }
                val formatted = ReadableStudyFormatter.formatReadableStudyText(buffer.toString())
                if (formatted.isBlank()) {
                    throw EmptyAiResponseException("Chatbot returned an empty response.")
                }
                formatted
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isNonTransientPolicyOrAuthFailure(e) || isNetworkOfflineError(e)) {
                throw e
            }
            Log.w(TAG, "Chat streaming failed (${e::class.simpleName}), trying unary fallback", e)
            val unaryReply = withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackChatModel.startChat(history = history)
                ReadableStudyFormatter.formatReadableStudyText(
                    chat.sendMessage(turnContent).text.orEmpty()
                )
            }
            if (unaryReply.isBlank()) {
                throw e
            }
            unaryReply
        }

        emit(ChatStreamChunk.Completed(finalReply))
    }

    suspend fun generateImportantQuestionsFromSource(
        payload: UploadedSourcePayload,
        subjectHint: String,
        count: Int = 8,
        styleChoice: GeneratedQuestionStyle = GeneratedQuestionStyle.MIXED,
        difficultyChoice: GeneratedDifficultyChoice = GeneratedDifficultyChoice.MIXED
    ): Pair<String, List<DisplayQuestion>> {
        val safeCount = count.coerceIn(4, 15)
        val prompt = buildSourceContent(
            instructionText = """
                Analyze ONLY the attached uploaded study file or image ("${payload.title}").
                Subject hint: ${subjectHint.ifBlank { "CBSE Class 12" }}.
                Create $safeCount high-yield CBSE-style Important Questions derived STRICTLY from the facts, formulas, definitions, diagrams, or text present inside this uploaded material.
                Do NOT use generic external or predefined syllabus questions that are not supported by this file.
                Format requirement: ${styleChoice.promptGuidance}
                Difficulty requirement: ${difficultyChoice.promptGuidance}
                For MCQ questions, include exactly 4 options and set correctAnswer to match one of those options word-for-word.
                For non-MCQ questions, leave options empty and provide a crisp correctAnswer, step-by-step explanation, and rubricSteps.
                Write every prompt, option, answer, explanation, and rubric step in clean plain readable text (NO Markdown asterisks, NO # headings, NO backticks, NO LaTeX code like \frac or $).
            """.trimIndent(),
            payload = payload
        )

        val jsonText = runWithFallback(primaryImportantQuestionsModel, fallbackImportantQuestionsModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val raw = buffer.toString()
            if (raw.isBlank()) {
                throw EmptyAiResponseException("Could not generate questions from '${payload.title}'.")
            }
            raw
        }

        return parseQuestionsResponse(
            jsonText = jsonText,
            payloadTitle = payload.title,
            subjectHint = subjectHint,
            sourceLabel = "From ${payload.title.substringBeforeLast('.').take(32)}",
            chapterId = "uploaded_file",
            sourceCategory = QuestionSourceCategory.IMPORTANT_CONCEPT
        )
    }

    suspend fun extractDirectQuestionsFromSource(
        payload: UploadedSourcePayload,
        subjectHint: String,
        sourceLabelOverride: String? = null
    ): Pair<String, List<DisplayQuestion>> {
        val prompt = buildSourceContent(
            instructionText = """
                The student is directly uploading questions from ${payload.kindLabel} ("${payload.title}").
                Subject hint: ${subjectHint.ifBlank { "CBSE Class 12" }}.
                Extract EVERY question present in the uploaded text, camera photo, or file faithfully, keeping the original question wording, values, and MCQ options where present.
                Do NOT invent unrelated questions that are not in the uploaded material.
                For each extracted question:
                - Set questionType accurately (MCQ if options exist, otherwise SHORT_ANSWER, LONG_ANSWER, NUMERICAL, or CASE_BASED).
                - If an answer or solution is already shown in the uploaded material, preserve it accurately; if only the question is shown, solve it accurately and provide correctAnswer, step-by-step explanation, and rubricSteps.
                - Write every prompt, option, answer, explanation, and rubric step in clean plain readable text (NO Markdown asterisks, NO # headings, NO backticks, NO LaTeX code like \frac or $).
            """.trimIndent(),
            payload = payload
        )

        val jsonText = runWithFallback(primaryImportantQuestionsModel, fallbackImportantQuestionsModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val raw = buffer.toString()
            if (raw.isBlank()) {
                throw EmptyAiResponseException("Could not read any questions from '${payload.title}'.")
            }
            raw
        }

        val resolvedSource = sourceLabelOverride
            ?: "Uploaded: ${payload.title.substringBeforeLast('.').take(28)}"
        return parseQuestionsResponse(
            jsonText = jsonText,
            payloadTitle = payload.title,
            subjectHint = subjectHint,
            sourceLabel = resolvedSource,
            chapterId = "direct_upload",
            sourceCategory = QuestionSourceCategory.USER_CUSTOM
        )
    }

    private fun parseQuestionsResponse(
        jsonText: String,
        payloadTitle: String,
        subjectHint: String,
        sourceLabel: String,
        chapterId: String,
        sourceCategory: QuestionSourceCategory
    ): Pair<String, List<DisplayQuestion>> {
        val root = JSONObject(jsonText)
        val detectedSubject = ReadableStudyFormatter.formatReadableStudyText(
            root.optString("detectedSubject").ifBlank { subjectHint.ifBlank { "Physics" } }
        )
        val detectedTopic = ReadableStudyFormatter.formatReadableStudyText(
            root.optString("detectedTopic").ifBlank { payloadTitle.substringBeforeLast('.') }
        )
        val arr = root.optJSONArray("questions")
            ?: throw IllegalStateException("No questions were extracted from '$payloadTitle'.")

        val list = mutableListOf<DisplayQuestion>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val rawPrompt = ReadableStudyFormatter.formatReadableStudyText(item.optString("prompt"))
            val rawAnswer = ReadableStudyFormatter.formatReadableStudyText(item.optString("correctAnswer"))
            if (rawPrompt.isBlank() || rawAnswer.isBlank()) continue

            val type = QuestionType.fromRaw(item.optString("questionType", "SHORT_ANSWER"))
            val optionsJson = item.optJSONArray("options")
            val parsedOptions = if (optionsJson != null) {
                (0 until optionsJson.length())
                    .mapNotNull { idx ->
                        ReadableStudyFormatter.formatReadableStudyText(optionsJson.optString(idx))
                            .takeIf { it.isNotBlank() }
                    }
                    .distinct()
                    .take(4)
            } else {
                emptyList()
            }

            val finalType = if (type == QuestionType.MCQ && parsedOptions.size < 2) {
                QuestionType.SHORT_ANSWER
            } else {
                type
            }
            val finalOptions = if (finalType == QuestionType.MCQ) parsedOptions else emptyList()
            val finalAnswer = if (finalOptions.isNotEmpty() && finalOptions.none { it.equals(rawAnswer, ignoreCase = true) }) {
                finalOptions.first()
            } else {
                finalOptions.firstOrNull { it.equals(rawAnswer, ignoreCase = true) } ?: rawAnswer
            }

            val rubricJson = item.optJSONArray("rubricSteps")
            val rubricSteps = if (rubricJson != null) {
                (0 until rubricJson.length())
                    .mapNotNull { idx ->
                        ReadableStudyFormatter.formatReadableStudyText(rubricJson.optString(idx))
                            .takeIf { it.isNotBlank() }
                    }
            } else {
                emptyList()
            }

            list += DisplayQuestion(
                id = "gen_iq_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                board = "CBSE",
                academicYear = "2026-27",
                academicClass = "12",
                subject = detectedSubject,
                chapterId = chapterId,
                chapterName = detectedTopic.ifBlank { payloadTitle.substringBeforeLast('.') },
                topic = ReadableStudyFormatter.formatReadableStudyText(item.optString("topic")).ifBlank { detectedTopic },
                questionType = finalType,
                sourceCategory = sourceCategory,
                marks = item.optInt("marks", if (finalType == QuestionType.MCQ) 1 else 3).coerceIn(1, 10),
                difficulty = ChapterDifficulty.fromRaw(item.optString("difficulty", "MEDIUM")),
                sourceLabel = sourceLabel,
                prompt = rawPrompt,
                options = finalOptions,
                correctAnswer = finalAnswer,
                explanation = ReadableStudyFormatter.formatReadableStudyText(item.optString("explanation")),
                rubricSteps = rubricSteps,
                userCreated = true
            )
        }

        if (list.isEmpty()) {
            throw IllegalStateException("Could not build valid questions from '$payloadTitle'. Try clearer text, file, or photo.")
        }
        return detectedSubject to list
    }

    suspend fun generateMockTestFromSource(
        payload: UploadedSourcePayload,
        subjectHint: String,
        count: Int = 10,
        difficultyChoice: GeneratedDifficultyChoice = GeneratedDifficultyChoice.MIXED
    ): Pair<String, List<DisplayQuestion>> {
        val safeCount = count.coerceIn(3, 20)
        val prompt = buildSourceContent(
            instructionText = """
                Analyze ONLY the attached uploaded study file or image ("${payload.title}").
                Subject hint: ${subjectHint.ifBlank { "CBSE Class 12" }}.
                Create a timed Mock Test containing $safeCount original multiple-choice questions (MCQs) derived STRICTLY from the material in this uploaded file or image.
                Do NOT pull generic or predefined questions unrelated to this file.
                Difficulty requirement: ${difficultyChoice.promptGuidance}
                Every question MUST have:
                - A clear, unambiguous stem grounded in the uploaded file/image.
                - Exactly 4 distinct options.
                - correctAnswer matching one of the 4 options word-for-word.
                - A concise explanation referencing the concept from the file.
                All strings MUST be clean plain readable text (NO Markdown asterisks, NO # headings, NO backticks, NO LaTeX code like \frac or $).
            """.trimIndent(),
            payload = payload
        )

        val jsonText = runWithFallback(primaryMockTestModel, fallbackMockTestModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val raw = buffer.toString()
            if (raw.isBlank()) {
                throw EmptyAiResponseException("Could not generate mock test from '${payload.title}'.")
            }
            raw
        }

        val root = JSONObject(jsonText)
        val detectedSubject = ReadableStudyFormatter.formatReadableStudyText(
            root.optString("detectedSubject").ifBlank { subjectHint.ifBlank { "Physics" } }
        )
        val detectedTopic = ReadableStudyFormatter.formatReadableStudyText(
            root.optString("detectedTopic").ifBlank { payload.title.substringBeforeLast('.') }
        )
        val arr = root.optJSONArray("questions")
            ?: throw IllegalStateException("No mock test questions could be generated from '${payload.title}'.")

        val sourceLabel = "Mock from ${payload.title.substringBeforeLast('.').take(28)}"
        val list = mutableListOf<DisplayQuestion>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val rawPrompt = ReadableStudyFormatter.formatReadableStudyText(item.optString("prompt"))
            val rawAnswer = ReadableStudyFormatter.formatReadableStudyText(item.optString("correctAnswer"))
            val optionsJson = item.optJSONArray("options") ?: continue
            val options = (0 until optionsJson.length())
                .mapNotNull { idx ->
                    ReadableStudyFormatter.formatReadableStudyText(optionsJson.optString(idx))
                        .takeIf { it.isNotBlank() }
                }
                .distinct()
                .take(4)
                .toMutableList()

            if (rawPrompt.isBlank() || options.size < 2) continue

            val matchedOption = options.firstOrNull { it.equals(rawAnswer, ignoreCase = true) }
            val finalCorrect = if (matchedOption != null) {
                matchedOption
            } else if (rawAnswer.isNotBlank() && options.size < 4) {
                options.add(rawAnswer)
                rawAnswer
            } else {
                options.first()
            }

            list += DisplayQuestion(
                id = "gen_mt_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                board = "CBSE",
                academicYear = "2026-27",
                academicClass = "12",
                subject = detectedSubject,
                chapterId = "uploaded_file_mock",
                chapterName = detectedTopic.ifBlank { payload.title.substringBeforeLast('.') },
                topic = ReadableStudyFormatter.formatReadableStudyText(item.optString("topic")).ifBlank { detectedTopic },
                questionType = QuestionType.MCQ,
                sourceCategory = QuestionSourceCategory.IMPORTANT_CONCEPT,
                marks = item.optInt("marks", 1).coerceIn(1, 4),
                difficulty = ChapterDifficulty.fromRaw(item.optString("difficulty", "MEDIUM")),
                sourceLabel = sourceLabel,
                prompt = rawPrompt,
                options = options,
                correctAnswer = finalCorrect,
                explanation = ReadableStudyFormatter.formatReadableStudyText(item.optString("explanation")),
                rubricSteps = emptyList(),
                userCreated = true
            )
        }

        if (list.isEmpty()) {
            throw IllegalStateException("Could not create valid MCQs from '${payload.title}'. Try a clearer file or image.")
        }
        return detectedSubject to list
    }

    fun formatReadableError(e: Throwable): String {
        if (isNetworkOfflineError(e)) {
            return "You appear to be offline. Connect to the internet to generate with AI — your notes and uploaded files remain accessible offline."
        }
        val msg = e.message.orEmpty()
        val lower = msg.lowercase()
        if ("app check" in lower || "403" in lower) {
            return "App verification failed ($msg). Ensure Google Play services is up to date and relaunch StudyX."
        }
        if (e is ContentBlockedException || e is PromptBlockedException) {
            return "This content was blocked by safety filters. Please try a different study file or prompt."
        }
        return e.localizedMessage ?: "AI request couldn't complete right now. Please try again."
    }

    private fun isNetworkOfflineError(e: Throwable): Boolean {
        val chain = generateSequence(e) { it.cause }
        return chain.any { t ->
            t is UnknownHostException ||
                t is ConnectException ||
                t is SocketTimeoutException ||
                t.message.orEmpty().lowercase().let { m ->
                    "unable to resolve host" in m || "failed to connect" in m || "network is unreachable" in m
                }
        }
    }
}
