package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

private const val TAG = "LiveCallListener"
private const val RESTART_DELAY_MS = 180L
private const val ERROR_RESTART_DELAY_MS = 650L
private const val RECREATE_RESTART_DELAY_MS = 900L

class LiveCallListener(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onAudioLevelChanged: (Float) -> Unit,
    private val onListeningStateChanged: (Boolean, String?) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var shouldListen = false
    private var isDestroyed = false
    private var consecutiveHardErrors = 0
    private var lastPartialText = ""

    private val restartRunnable = Runnable {
        if (shouldListen && !isDestroyed) {
            beginRecognitionSession()
        }
    }

    fun start() {
        mainHandler.post {
            if (isDestroyed) return@post
            shouldListen = true
            consecutiveHardErrors = 0
            val available = try {
                SpeechRecognizer.isRecognitionAvailable(context)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to query speech recognition availability", e)
                false
            }
            if (!available) {
                shouldListen = false
                onListeningStateChanged(
                    false,
                    "Speech recognition unavailable on this phone — type below."
                )
                return@post
            }
            if (!ensureRecognizer()) {
                shouldListen = false
                onListeningStateChanged(
                    false,
                    "Mic listener couldn't start — tap Ready to retry."
                )
                return@post
            }
            beginRecognitionSession()
        }
    }

    fun stop() {
        mainHandler.post {
            shouldListen = false
            lastPartialText = ""
            mainHandler.removeCallbacks(restartRunnable)
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping SpeechRecognizer", e)
            }
            onAudioLevelChanged(0f)
            onListeningStateChanged(false, null)
        }
    }

    fun destroy() {
        mainHandler.post {
            isDestroyed = true
            shouldListen = false
            lastPartialText = ""
            mainHandler.removeCallbacks(restartRunnable)
            destroyRecognizerQuietly()
        }
    }

    private fun destroyRecognizerQuietly() {
        try {
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
        try {
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying SpeechRecognizer", e)
        }
        speechRecognizer = null
    }

    private fun recreateAndRestart() {
        destroyRecognizerQuietly()
        if (!shouldListen || isDestroyed) return
        if (!ensureRecognizer()) {
            onListeningStateChanged(false, "Mic listener paused — tap to retry.")
            return
        }
        scheduleRestart(RECREATE_RESTART_DELAY_MS)
    }

    private fun ensureRecognizer(): Boolean {
        if (speechRecognizer != null) return true
        return try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    consecutiveHardErrors = 0
                    onListeningStateChanged(true, null)
                }

                override fun onBeginningOfSpeech() {
                    consecutiveHardErrors = 0
                    onListeningStateChanged(true, null)
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    this@LiveCallListener.onAudioLevelChanged(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    this@LiveCallListener.onAudioLevelChanged(0f)
                }

                override fun onError(error: Int) {
                    this@LiveCallListener.onAudioLevelChanged(0f)
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        shouldListen = false
                        onListeningStateChanged(false, "Allow mic permission to listen.")
                        return
                    }
                    if (!shouldListen || isDestroyed) {
                        onListeningStateChanged(false, null)
                        return
                    }

                    // Quiet normal pauses — keep dot green and restart right away
                    if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    ) {
                        val salvaged = lastPartialText.trim()
                        lastPartialText = ""
                        if (salvaged.isNotEmpty()) {
                            onFinalResult(salvaged)
                            onPartialResult("")
                        }
                        onListeningStateChanged(true, null)
                        scheduleRestart(RESTART_DELAY_MS)
                        return
                    }

                    // Recoverable transient errors — recreate recognizer cleanly instead of dying
                    consecutiveHardErrors++
                    val shouldRecreate = error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_AUDIO

                    val statusMsg = when (error) {
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Reconnecting speech listener…"
                        SpeechRecognizer.ERROR_AUDIO -> "Audio busy — retrying mic…"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Restarting listener…"
                        SpeechRecognizer.ERROR_CLIENT -> "Re-syncing listener…"
                        else -> null
                    }
                    onListeningStateChanged(true, statusMsg)

                    if (consecutiveHardErrors >= 8) {
                        // Back off gracefully so we never spin in a tight error loop
                        shouldListen = false
                        onListeningStateChanged(false, "Listener paused — tap status pill to resume.")
                        return
                    }

                    if (shouldRecreate) {
                        recreateAndRestart()
                    } else {
                        scheduleRestart(ERROR_RESTART_DELAY_MS)
                    }
                }

                override fun onResults(results: Bundle?) {
                    consecutiveHardErrors = 0
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty().ifEmpty { lastPartialText.trim() }
                    lastPartialText = ""
                    if (text.isNotEmpty()) {
                        onFinalResult(text)
                    }
                    onPartialResult("")
                    scheduleRestart(RESTART_DELAY_MS)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        lastPartialText = text
                        onPartialResult(text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            speechRecognizer = recognizer
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize SpeechRecognizer", e)
            speechRecognizer = null
            false
        }
    }

    private fun beginRecognitionSession() {
        val recognizer = speechRecognizer ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 950L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 700L)
        }
        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start listening", e)
            consecutiveHardErrors++
            if (consecutiveHardErrors >= 6) {
                shouldListen = false
                onListeningStateChanged(false, "Listener paused — tap status pill to resume.")
            } else {
                recreateAndRestart()
            }
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (shouldListen && !isDestroyed) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }
}
