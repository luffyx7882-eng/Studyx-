package com.example.ui.state

import com.example.core.UploadedSourcePayload
import com.example.data.model.DisplayQuestion

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val subjectContext: String = "General CBSE",
    val attachmentTitle: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface ChatbotUiState {
    data object Idle : ChatbotUiState
    data object Thinking : ChatbotUiState
    data class Streaming(val text: String) : ChatbotUiState
    data class Error(val message: String) : ChatbotUiState
}

data class ChatAttachment(
    val title: String,
    val kindLabel: String,
    val payload: UploadedSourcePayload
)

sealed interface FileGenerationUiState {
    data object Idle : FileGenerationUiState
    data class Extracting(val sourceTitle: String, val modeLabel: String) : FileGenerationUiState
    data class Generating(val sourceTitle: String, val modeLabel: String) : FileGenerationUiState
    data class ImportantQuestionsReady(
        val sourceTitle: String,
        val subject: String,
        val questions: List<DisplayQuestion>,
        val savedToBank: Boolean = false
    ) : FileGenerationUiState
    data class Error(val message: String) : FileGenerationUiState
}

data class PendingGeneratedMockTest(
    val title: String,
    val subject: String,
    val sourceTitle: String,
    val questions: List<DisplayQuestion>,
    val durationMinutes: Int
)
