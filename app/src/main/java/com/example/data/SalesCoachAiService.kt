package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "SalesCoachAiService"
private const val PRIMARY_TIMEOUT_MS = 12_000L
private const val FALLBACK_TIMEOUT_MS = 28_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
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
)

class SalesCoachAiService {

    private fun buildSystemPrompt(pitchContext: PitchContext, isInCall: Boolean): String {
        val goal = pitchContext.goal.ifBlank {
            "Help the user win conversations, answer questions clearly, handle objections, and close smoothly."
        }
        val behavior = pitchContext.behavior.ifBlank {
            "Be warm, sharp, natural, and direct. Keep answers short and ready to say out loud. Only ask a question when you truly need info—never spam questions."
        }
        val offer = pitchContext.offerSummary.trim()
        val notes = pitchContext.focusNotes.trim()

        return buildString {
            appendLine("You are the user's fast, personal AI copilot and chat assistant (just like talking to a sharp friend / ChatGPT).")
            appendLine()
            appendLine("USER'S GOAL:")
            appendLine(goal)
            appendLine()
            appendLine("HOW YOU MUST BEHAVE:")
            appendLine(behavior)
            if (offer.isNotEmpty()) {
                appendLine()
                appendLine("USER'S OFFER / CONTEXT:")
                appendLine(offer)
            }
            if (notes.isNotEmpty()) {
                appendLine()
                appendLine("EXTRA NOTES / OBJECTIONS:")
                appendLine(notes)
            }
            appendLine()
            appendLine("CRITICAL RULES:")
            appendLine("- Listen carefully to what was ACTUALLY said.")
            appendLine("- If a client asks a question, raised a doubt, or says they're busy/hesitating: ANSWER IT DIRECTLY right away with exact natural words the user can say (e.g., start with \"Say: ...\").")
            appendLine("- If the client sounds interested, agrees, or asks next steps: help CLOSE naturally (propose a simple next step or confirm the deal). Do NOT keep asking discovery questions.")
            appendLine("- NEVER default to endless lists of questions. Only suggest a single question if it genuinely unlocks the answer.")
            appendLine("- If the user chats with you directly about ANY topic (strategy, rewriting, roleplay, changing how you behave, general questions), respond freely and helpfully like ChatGPT.")
            if (isInCall) {
                appendLine("- You are inside a LIVE call right now: keep replies ultra-fast and compact (usually 1–4 short lines, max ~55 words unless the user asks for more).")
            } else {
                appendLine("- Keep replies clear, concise, and natural—no corporate fluff or robotic bullet walls.")
            }
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.7f
            maxOutputTokens = 2048
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt) },
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary flash-lite model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary flash-lite model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildHistory(messages: List<ChatMessage>): List<Content> {
        // Keep the last 14 completed messages for fast prefill and rich memory
        val recent = messages
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .takeLast(14)

        val result = mutableListOf<Content>()
        for (msg in recent) {
            when (msg.role) {
                ChatRole.ASSISTANT -> {
                    // Gemini requires alternating turns starting with user
                    if (result.isNotEmpty() && result.last().role == "user") {
                        result.add(content("model") { text(msg.text) })
                    }
                }
                ChatRole.CLIENT -> {
                    val labeled = "[Client said]: ${msg.text}"
                    if (result.isNotEmpty() && result.last().role == "user") {
                        // Merge consecutive user/client turns by replacing last
                        val prevText = result.removeAt(result.lastIndex).parts
                            .joinToString(" ") { part -> (part as? com.google.firebase.ai.type.TextPart)?.text.orEmpty() }
                        result.add(content("user") { text("$prevText\n$labeled") })
                    } else {
                        result.add(content("user") { text(labeled) })
                    }
                }
                ChatRole.USER -> {
                    if (result.isNotEmpty() && result.last().role == "user") {
                        val prevText = result.removeAt(result.lastIndex).parts
                            .joinToString(" ") { part -> (part as? com.google.firebase.ai.type.TextPart)?.text.orEmpty() }
                        result.add(content("user") { text("$prevText\n${msg.text}") })
                    } else {
                        result.add(content("user") { text(msg.text) })
                    }
                }
            }
        }
        // Ensure history ends on model turn before sendMessageStream adds the new user message
        if (result.isNotEmpty() && result.last().role == "user") {
            result.removeAt(result.lastIndex)
        }
        return result
    }

    suspend fun streamReply(
        pitchContext: PitchContext,
        historyMessages: List<ChatMessage>,
        incomingPrompt: String,
        isInCall: Boolean,
        onPartialText: (String) -> Unit,
    ): String {
        val systemPrompt = buildSystemPrompt(pitchContext, isInCall)
        // Ultra-fast flash-lite PRIMARY for low-latency live chat & live call copilot
        val primary = createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = systemPrompt,
        )
        val fallback = createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = systemPrompt,
        )
        val history = buildHistory(historyMessages)

        val fullText = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(incomingPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString().trim()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("AI returned an empty response.")
        }
        return fullText
    }
}
