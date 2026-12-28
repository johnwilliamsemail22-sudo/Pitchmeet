package com.example

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.LiveCallListener
import com.example.data.AppScreen
import com.example.data.CallRole
import com.example.data.ChatMessage
import com.example.data.ChatRole
import com.example.data.CopilotSize
import com.example.data.MeetingUiState
import com.example.data.PitchContext
import com.example.data.PitchContextStore
import com.example.data.SalesCoachAiService
import com.example.data.Speaker
import com.example.data.TranscriptTurn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val TAG = "CallViewModel"

class CallViewModel(application: Application) : AndroidViewModel(application) {

    private val contextStore = PitchContextStore(application.applicationContext)
    private val aiService = SalesCoachAiService()

    private val _uiState = MutableStateFlow(MeetingUiState())
    val uiState: StateFlow<MeetingUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var aiStreamJob: Job? = null
    private var nextTurnId = 1L
    private var nextMsgId = 1L
    private var wasHoldingDuringUtterance = false
    private var holdReleasedGraceUntilMs = 0L

    private val liveListener = LiveCallListener(
        context = application.applicationContext,
        onPartialResult = { partial ->
            _uiState.update { it.copy(partialTranscript = partial) }
        },
        onFinalResult = { text ->
            val current = _uiState.value
            when (current.screen) {
                AppScreen.Chat -> {
                    // Voice-to-chat inside standalone ChatGPT mode
                    _uiState.update { it.copy(partialTranscript = "") }
                    sendUserMessage(text)
                }
                is AppScreen.Call -> {
                    if (current.screen.role == CallRole.HOST) {
                        val now = System.currentTimeMillis()
                        val spokenByMe = current.isHoldingMe ||
                            wasHoldingDuringUtterance ||
                            now <= holdReleasedGraceUntilMs
                        wasHoldingDuringUtterance = current.isHoldingMe
                        if (spokenByMe && !current.isHoldingMe) {
                            holdReleasedGraceUntilMs = 0L
                        }
                        val speaker = if (spokenByMe) Speaker.ME else Speaker.CLIENT
                        handleLiveCallUtterance(text, speaker, logToChatAsMe = spokenByMe)
                    }
                }
                AppScreen.Lobby, is AppScreen.GuestLeft -> Unit
            }
        },
        onAudioLevelChanged = { level ->
            _uiState.update { it.copy(audioLevel = level) }
        },
        onListeningStateChanged = { listening, status ->
            _uiState.update {
                it.copy(
                    isListening = listening,
                    speechStatusMessage = status,
                )
            }
        }
    )

    init {
        viewModelScope.launch {
            contextStore.pitchContextFlow.collect { savedContext ->
                _uiState.update { it.copy(pitchContext = savedContext) }
            }
        }
    }

    fun updateJoinCodeInput(value: String) {
        _uiState.update { it.copy(joinCodeInput = value) }
    }

    fun openStandaloneChat() {
        stopCallJobs()
        _uiState.update {
            it.copy(
                screen = AppScreen.Chat,
                partialTranscript = "",
                isChatVoiceListening = false,
                aiErrorMessage = null,
            )
        }
        liveListener.stop()
    }

    fun returnToLobby() {
        stopCallJobs()
        liveListener.stop()
        _uiState.update {
            it.copy(
                screen = AppScreen.Lobby,
                isScreenSharing = false,
                isListening = false,
                isHoldingMe = false,
                isChatVoiceListening = false,
                partialTranscript = "",
                audioLevel = 0f,
                callDurationSeconds = 0L,
                isContextSheetOpen = false,
            )
        }
    }

    fun toggleChatVoiceInput() {
        val state = _uiState.value
        if (state.screen != AppScreen.Chat) return
        if (!state.hasAudioPermission) {
            _uiState.update { it.copy(snackbarMessage = "Allow microphone access to talk.") }
            return
        }
        val next = !state.isChatVoiceListening
        _uiState.update { it.copy(isChatVoiceListening = next, partialTranscript = "") }
        if (next) {
            liveListener.start()
        } else {
            liveListener.stop()
        }
    }

    fun startNewMeetingAsHost(): String {
        val code = generateRoomCode()
        val inviteLink = buildInviteLink(code, _uiState.value.pitchContext.inviteBaseDomain)
        enterCall(roomCode = code, role = CallRole.HOST, inviteUrl = inviteLink)
        return inviteLink
    }

    fun joinMeetingAsGuest(rawInput: String) {
        val code = extractRoomCode(rawInput) ?: run {
            _uiState.update { it.copy(snackbarMessage = "Enter a valid meeting code or link.") }
            return
        }
        val inviteLink = buildInviteLink(code, _uiState.value.pitchContext.inviteBaseDomain)
        enterCall(roomCode = code, role = CallRole.GUEST, inviteUrl = inviteLink)
    }

    fun rejoinAsGuest(roomCode: String) {
        val clean = sanitizeRoomCode(roomCode)
        val inviteLink = buildInviteLink(clean, _uiState.value.pitchContext.inviteBaseDomain)
        enterCall(roomCode = clean, role = CallRole.GUEST, inviteUrl = inviteLink)
    }

    fun handleIncomingDeepLink(uri: Uri?) {
        if (uri == null) return
        val code = when {
            uri.scheme.equals("pitchmeet", ignoreCase = true) && uri.host.equals("join", ignoreCase = true) -> {
                uri.lastPathSegment?.takeIf { it.isNotBlank() }
            }
            uri.pathSegments.contains("m") -> {
                uri.pathSegments.dropWhile { it != "m" }.drop(1).firstOrNull()?.takeIf { it.isNotBlank() }
            }
            uri.pathSegments.contains("join") -> {
                uri.pathSegments.dropWhile { it != "join" }.drop(1).firstOrNull()?.takeIf { it.isNotBlank() }
            }
            !uri.getQueryParameter("m").isNullOrBlank() -> uri.getQueryParameter("m")
            !uri.getQueryParameter("join").isNullOrBlank() -> uri.getQueryParameter("join")
            else -> null
        } ?: return

        val clean = sanitizeRoomCode(code)
        enterCall(
            roomCode = clean,
            role = CallRole.GUEST,
            inviteUrl = clean,
        )
    }

    private fun enterCall(roomCode: String, role: CallRole, inviteUrl: String) {
        stopCallJobs()
        wasHoldingDuringUtterance = false
        holdReleasedGraceUntilMs = 0L

        _uiState.update {
            it.copy(
                screen = AppScreen.Call(roomCode = roomCode, role = role),
                inviteUrl = inviteUrl,
                joinCodeInput = "",
                isMicMuted = false,
                isCameraOn = true,
                isScreenSharing = false,
                isHoldingMe = false,
                isChatVoiceListening = false,
                copilotSize = CopilotSize.COMPACT,
                isContextSheetOpen = false,
                callDurationSeconds = 0L,
                transcript = emptyList(),
                partialTranscript = "",
                aiErrorMessage = null,
                speechStatusMessage = null,
                snackbarMessage = if (role == CallRole.HOST) {
                    if (inviteUrl.startsWith("https://")) "Invite link copied" else "Meeting code copied: $roomCode"
                } else {
                    null
                },
            )
        }

        startCallTimer()

        if (role == CallRole.HOST) {
            if (_uiState.value.hasAudioPermission && !_uiState.value.isMicMuted) {
                liveListener.start()
            }
        } else {
            liveListener.stop()
        }
    }

    fun endCall() {
        val activeCall = _uiState.value.screen as? AppScreen.Call
        if (activeCall?.role == CallRole.GUEST) {
            stopCallJobs()
            liveListener.stop()
            _uiState.update {
                it.copy(
                    screen = AppScreen.GuestLeft(roomCode = activeCall.roomCode),
                    isScreenSharing = false,
                    isListening = false,
                    isHoldingMe = false,
                    partialTranscript = "",
                    audioLevel = 0f,
                    callDurationSeconds = 0L,
                    isContextSheetOpen = false,
                )
            }
        } else {
            returnToLobby()
        }
    }

    fun onPermissionsUpdated(cameraGranted: Boolean, audioGranted: Boolean) {
        _uiState.update {
            it.copy(
                hasCameraPermission = cameraGranted,
                hasAudioPermission = audioGranted,
            )
        }
        val state = _uiState.value
        val inHostCall = (state.screen as? AppScreen.Call)?.role == CallRole.HOST
        if (inHostCall && audioGranted && !state.isMicMuted) {
            liveListener.start()
        } else if (!audioGranted) {
            liveListener.stop()
        }
    }

    fun toggleMic() {
        val nextMuted = !_uiState.value.isMicMuted
        _uiState.update { it.copy(isMicMuted = nextMuted) }
        val inHostCall = (_uiState.value.screen as? AppScreen.Call)?.role == CallRole.HOST
        if (inHostCall) {
            if (nextMuted) {
                liveListener.stop()
            } else if (_uiState.value.hasAudioPermission) {
                liveListener.start()
            }
        }
    }

    fun toggleCamera() {
        _uiState.update { it.copy(isCameraOn = !it.isCameraOn) }
    }

    fun flipCamera() {
        _uiState.update { it.copy(useFrontCamera = !it.useFrontCamera) }
    }

    fun setScreenSharing(active: Boolean) {
        _uiState.update { it.copy(isScreenSharing = active) }
    }

    fun setCopilotSize(size: CopilotSize) {
        _uiState.update { it.copy(copilotSize = size) }
    }

    fun cycleCopilotSize() {
        _uiState.update { state ->
            val next = when (state.copilotSize) {
                CopilotSize.COLLAPSED -> CopilotSize.COMPACT
                CopilotSize.COMPACT -> CopilotSize.EXPANDED
                CopilotSize.EXPANDED -> CopilotSize.COLLAPSED
            }
            state.copy(copilotSize = next)
        }
    }

    fun toggleCollapseCopilot() {
        _uiState.update { state ->
            val next = if (state.copilotSize == CopilotSize.COLLAPSED) {
                CopilotSize.COMPACT
            } else {
                CopilotSize.COLLAPSED
            }
            state.copy(copilotSize = next)
        }
    }

    fun setContextSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isContextSheetOpen = open) }
    }

    fun setActiveSpeaker(speaker: Speaker) {
        _uiState.update { it.copy(activeSpeaker = speaker) }
    }

    fun setHoldingMe(holding: Boolean) {
        val current = _uiState.value
        if (current.isHoldingMe == holding) return
        if (holding) {
            wasHoldingDuringUtterance = true
            holdReleasedGraceUntilMs = 0L
            _uiState.update { it.copy(isHoldingMe = true) }
            val inHostCall = (current.screen as? AppScreen.Call)?.role == CallRole.HOST
            if (inHostCall && current.hasAudioPermission && !current.isMicMuted && !current.isListening) {
                liveListener.start()
            }
        } else {
            holdReleasedGraceUntilMs = System.currentTimeMillis() + 2_200L
            _uiState.update { it.copy(isHoldingMe = false) }
        }
    }

    fun restartLiveListening() {
        val current = _uiState.value
        val inHostCall = (current.screen as? AppScreen.Call)?.role == CallRole.HOST
        if (!inHostCall) return
        if (!current.hasAudioPermission) {
            _uiState.update { it.copy(snackbarMessage = "Allow microphone access to listen to the call.") }
            return
        }
        if (current.isMicMuted) {
            _uiState.update { it.copy(isMicMuted = false) }
        }
        liveListener.start()
    }

    fun savePitchContext(
        goal: String,
        behavior: String,
        offerSummary: String,
        focusNotes: String,
        inviteBaseDomain: String,
    ) {
        val cleanDomain = normalizeDomain(inviteBaseDomain)
        val newContext = PitchContext(
            goal = goal.trim(),
            behavior = behavior.trim(),
            offerSummary = offerSummary.trim(),
            focusNotes = focusNotes.trim(),
            inviteBaseDomain = cleanDomain,
        )
        _uiState.update { state ->
            val currentCall = state.screen as? AppScreen.Call
            val refreshedInvite = if (currentCall != null) {
                buildInviteLink(currentCall.roomCode, cleanDomain)
            } else {
                state.inviteUrl
            }
            state.copy(
                pitchContext = newContext,
                inviteUrl = refreshedInvite,
                isContextSheetOpen = false,
                snackbarMessage = "Settings saved",
            )
        }
        viewModelScope.launch {
            contextStore.saveContext(newContext)
        }
    }

    fun clearChat() {
        aiStreamJob?.cancel()
        _uiState.update {
            it.copy(
                chatMessages = emptyList(),
                isAiStreaming = false,
                aiErrorMessage = null,
                transcript = emptyList(),
                partialTranscript = "",
            )
        }
    }

    fun sendUserMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val inCall = _uiState.value.screen is AppScreen.Call
        val userMsg = ChatMessage(id = nextMsgId++, role = ChatRole.USER, text = text)
        val historySnapshot = _uiState.value.chatMessages
        _uiState.update { state ->
            state.copy(
                chatMessages = (state.chatMessages + userMsg).takeLast(40),
                aiErrorMessage = null,
                partialTranscript = "",
            )
        }
        streamAiResponse(
            historyBeforeNewTurn = historySnapshot,
            promptForAi = text,
            isInCall = inCall,
        )
    }

    fun submitLiveCallInput(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val speaker = _uiState.value.activeSpeaker
        if (speaker == Speaker.CLIENT) {
            handleLiveCallUtterance(text, Speaker.CLIENT)
        } else {
            // When toggled to "Me", treat typed text as a direct chat question to your AI assistant
            sendUserMessage(text)
        }
    }

    fun sendQuickAction(actionPrompt: String, userLabel: String) {
        val lastClient = _uiState.value.transcript.lastOrNull { it.speaker == Speaker.CLIENT }?.text
        val fullPrompt = if (!lastClient.isNullOrBlank()) {
            "$actionPrompt\nLast thing the client said: \"$lastClient\""
        } else {
            actionPrompt
        }
        val userMsg = ChatMessage(id = nextMsgId++, role = ChatRole.USER, text = userLabel)
        val historySnapshot = _uiState.value.chatMessages
        _uiState.update { state ->
            state.copy(
                chatMessages = (state.chatMessages + userMsg).takeLast(40),
                aiErrorMessage = null,
            )
        }
        streamAiResponse(
            historyBeforeNewTurn = historySnapshot,
            promptForAi = fullPrompt,
            isInCall = _uiState.value.screen is AppScreen.Call,
        )
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun notifyInviteCopied() {
        _uiState.update { it.copy(snackbarMessage = "Client invite link copied") }
    }

    private fun handleLiveCallUtterance(
        text: String,
        speaker: Speaker,
        logToChatAsMe: Boolean = false,
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val turn = TranscriptTurn(id = nextTurnId++, speaker = speaker, text = clean)
        _uiState.update { state ->
            state.copy(
                transcript = (state.transcript + turn).takeLast(40),
                partialTranscript = "",
            )
        }

        if (speaker == Speaker.CLIENT) {
            val clientMsg = ChatMessage(id = nextMsgId++, role = ChatRole.CLIENT, text = clean)
            val historySnapshot = _uiState.value.chatMessages
            _uiState.update { state ->
                state.copy(
                    chatMessages = (state.chatMessages + clientMsg).takeLast(40),
                    aiErrorMessage = null,
                )
            }
            val prompt = """
                [Client just said]: "$clean"
                Respond fast to what they ACTUALLY said: answer their question directly with natural words I can say right now, handle their objection, or suggest a smooth close if they seem ready. Do NOT keep spamming questions.
            """.trimIndent()
            streamAiResponse(
                historyBeforeNewTurn = historySnapshot,
                promptForAi = prompt,
                isInCall = true,
            )
        } else if (logToChatAsMe) {
            // Log your spoken words clearly as YOU so AI remembers what you said without interrupting you
            val myMsg = ChatMessage(id = nextMsgId++, role = ChatRole.USER, text = "Me: $clean")
            _uiState.update { state ->
                state.copy(
                    chatMessages = (state.chatMessages + myMsg).takeLast(40),
                    aiErrorMessage = null,
                )
            }
        }
    }

    private fun streamAiResponse(
        historyBeforeNewTurn: List<ChatMessage>,
        promptForAi: String,
        isInCall: Boolean,
    ) {
        aiStreamJob?.cancel()
        val assistantMsgId = nextMsgId++
        val placeholder = ChatMessage(
            id = assistantMsgId,
            role = ChatRole.ASSISTANT,
            text = "",
            isStreaming = true,
        )
        val contextSnapshot = _uiState.value.pitchContext

        _uiState.update { state ->
            state.copy(
                chatMessages = (state.chatMessages + placeholder).takeLast(40),
                isAiStreaming = true,
                aiErrorMessage = null,
            )
        }

        aiStreamJob = viewModelScope.launch {
            try {
                val finalText = aiService.streamReply(
                    pitchContext = contextSnapshot,
                    historyMessages = historyBeforeNewTurn,
                    incomingPrompt = promptForAi,
                    isInCall = isInCall,
                    onPartialText = { partial ->
                        _uiState.update { state ->
                            state.copy(
                                chatMessages = state.chatMessages.map { msg ->
                                    if (msg.id == assistantMsgId) {
                                        msg.copy(text = partial, isStreaming = true)
                                    } else {
                                        msg
                                    }
                                }
                            )
                        }
                    },
                )
                _uiState.update { state ->
                    state.copy(
                        chatMessages = state.chatMessages.map { msg ->
                            if (msg.id == assistantMsgId) {
                                msg.copy(text = finalText, isStreaming = false)
                            } else {
                                msg
                            }
                        },
                        isAiStreaming = false,
                        aiErrorMessage = null,
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI reply timed out", e)
                failStreamingMessage(assistantMsgId, "Reply timed out — tap Send to try again.")
            } catch (e: CancellationException) {
                // Remove empty streaming placeholder if cancelled cleanly
                _uiState.update { state ->
                    state.copy(
                        chatMessages = state.chatMessages.filterNot {
                            it.id == assistantMsgId && it.text.isBlank()
                        },
                        isAiStreaming = false,
                    )
                }
                throw e
            } catch (e: Throwable) {
                Log.e(TAG, "AI reply failed", e)
                failStreamingMessage(
                    assistantMsgId,
                    e.localizedMessage ?: "Couldn't reach AI right now.",
                )
            }
        }
    }

    private fun failStreamingMessage(msgId: Long, error: String) {
        _uiState.update { state ->
            state.copy(
                chatMessages = state.chatMessages.filterNot {
                    it.id == msgId && it.text.isBlank()
                }.map { msg ->
                    if (msg.id == msgId) msg.copy(isStreaming = false) else msg
                },
                isAiStreaming = false,
                aiErrorMessage = error,
            )
        }
    }

    private fun startCallTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                _uiState.update { it.copy(callDurationSeconds = it.callDurationSeconds + 1L) }
            }
        }
    }

    private fun stopCallJobs() {
        timerJob?.cancel()
        timerJob = null
        aiStreamJob?.cancel()
        aiStreamJob = null
    }

    override fun onCleared() {
        stopCallJobs()
        liveListener.destroy()
        super.onCleared()
    }

    companion object {
        private val CODE_CHARS = "abcdefghjkmnpqrstuvwxyz23456789"

        private fun generateRoomCode(): String {
            fun block(length: Int): String =
                (1..length).map { CODE_CHARS[Random.nextInt(CODE_CHARS.length)] }.joinToString("")
            return "${block(3)}-${block(3)}"
        }

        private fun normalizeDomain(raw: String): String =
            raw.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .trimEnd('/')
                .substringBefore('?')
                .substringBefore('#')

        private fun buildInviteLink(code: String, rawDomain: String): String {
            val domain = normalizeDomain(rawDomain)
            return if (domain.contains('.')) {
                "https://$domain/m/$code"
            } else {
                code
            }
        }

        private fun extractRoomCode(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val candidate = when {
                trimmed.contains("/m/") -> trimmed.substringAfterLast("/m/").substringBefore("?")
                trimmed.contains("/join/") -> trimmed.substringAfterLast("/join/").substringBefore("?")
                trimmed.contains("pitchmeet://join/") -> trimmed.substringAfterLast("join/").substringBefore("?")
                else -> trimmed
            }
            val cleaned = sanitizeRoomCode(candidate)
            return cleaned.takeIf { it.length >= 3 }
        }

        private fun sanitizeRoomCode(value: String): String =
            value.lowercase().filter { it.isLetterOrDigit() || it == '-' }.take(20)
    }
}
