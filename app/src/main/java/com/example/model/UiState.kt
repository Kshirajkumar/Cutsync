package com.example.model

import com.example.core.NetworkCondition

enum class StepStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    FAILED,
}

data class PipelineStepItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val avgEstimatedSec: Int,
    val progressPercent: Int = 0,
    val remainingSec: Int = avgEstimatedSec,
    val status: StepStatus = StepStatus.PENDING,
)

data class PipelineProgressState(
    val activeEngineLabel: String = "Built-in Gemini",
    val steps: List<PipelineStepItem> = emptyList(),
    val networkCondition: NetworkCondition = NetworkCondition.NORMAL,
    val elapsedSec: Int = 0,
    val streamedBytes: Int = 0,
) {
    val overallPercent: Int
        get() = if (steps.isEmpty()) 0 else (steps.sumOf { it.progressPercent } / steps.size).coerceIn(0, 100)
}

enum class ErrorKind {
    NETWORK_OFFLINE,
    SLOW_TIMEOUT,
    AUTH_OR_CREDITS,
    YOUTUBE_OPENROUTER_UNSUPPORTED,
    INSTAGRAM_BLOCKED,
    VALIDATION,
    GENERAL,
}

data class RichErrorInfo(
    val message: String,
    val kind: ErrorKind = ErrorKind.GENERAL,
    val canSwitchFastModel: Boolean = false,
    val canUseGeminiFallback: Boolean = false,
    val canOpenKinSettings: Boolean = false,
    val canPickLocalClip: Boolean = false,
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Streaming(val statusMessage: String, val partialChars: Int = 0) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(
        val message: String,
        val richError: RichErrorInfo = RichErrorInfo(message),
    ) : UiState<Nothing>
}

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val progressPercent: Int) : ExportState
    data class Completed(val contentUri: String, val displayName: String) : ExportState
    data class Failed(val message: String) : ExportState
}
