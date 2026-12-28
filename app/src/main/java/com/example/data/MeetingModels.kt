package com.example.data

enum class CallRole {
    HOST,
    GUEST,
}

enum class Speaker {
    CLIENT,
    ME,
}

enum class ChatRole {
    USER,
    CLIENT,
    ASSISTANT,
}

enum class CopilotSize {
    COLLAPSED,
    COMPACT,
    EXPANDED,
}

data class TranscriptTurn(
    val id: Long,
    val speaker: Speaker,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class ChatMessage(
    val id: Long,
    val role: ChatRole,
    val text: String,
    val isStreaming: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class PitchContext(
    val goal: String = "",
    val behavior: String = "",
    val offerSummary: String = "",
    val focusNotes: String = "",
    val inviteBaseDomain: String = "",
)

sealed interface AppScreen {
    data object Lobby : AppScreen
    data object Chat : AppScreen
    data class Call(
        val roomCode: String,
        val role: CallRole,
    ) : AppScreen
    data class GuestLeft(
        val roomCode: String,
    ) : AppScreen
}

data class MeetingUiState(
    val screen: AppScreen = AppScreen.Lobby,
    val joinCodeInput: String = "",
    val pitchContext: PitchContext = PitchContext(),
    val isMicMuted: Boolean = false,
    val isCameraOn: Boolean = true,
    val useFrontCamera: Boolean = true,
    val isScreenSharing: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val isListening: Boolean = false,
    val isHoldingMe: Boolean = false,
    val isChatVoiceListening: Boolean = false,
    val audioLevel: Float = 0f,
    val partialTranscript: String = "",
    val activeSpeaker: Speaker = Speaker.CLIENT,
    val transcript: List<TranscriptTurn> = emptyList(),
    val chatMessages: List<ChatMessage> = emptyList(),
    val isAiStreaming: Boolean = false,
    val aiErrorMessage: String? = null,
    val copilotSize: CopilotSize = CopilotSize.COMPACT,
    val isContextSheetOpen: Boolean = false,
    val callDurationSeconds: Long = 0L,
    val speechStatusMessage: String? = null,
    val snackbarMessage: String? = null,
    val inviteUrl: String = "",
)
