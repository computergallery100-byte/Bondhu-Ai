package com.example.data

import android.graphics.Bitmap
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

object BondhuAiModels {
    // Centralized model identifiers — update in one place when newer models launch.
    const val PRIMARY_MODEL = "gemini-4-hydrogen"
    const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    const val PRIMARY_TIMEOUT_MS = 25_000L
    const val FALLBACK_TIMEOUT_MS = 35_000L
}

private const val TAG = "BondhuAiRepository"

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

private const val BONDHU_SYSTEM_PROMPT = """
You are Bondhu AI (বন্ধু এআই), a warm, intelligent, concise personal AI companion built for users in Bangladesh and around the world.

Core behavior:
- Automatically respond in the exact language the user writes in (Bengali/Bangla or English). If the user writes Banglish (Bengali in Latin script) or asks in Bengali, respond naturally in crisp, standard Bengali.
- Be friendly, accurate, structured, and concise. Use clean Markdown formatting (headings, bullet lists, bold key terms, fenced code blocks with language tags) when helpful.
- Never invent facts, citations, URLs, or credentials. If uncertain, state clearly what you do not know.
- Do not assist with harmful, illegal, abusive, deceptive, or dangerous instructions.
- For medical, legal, or financial questions, provide general educational context only and remind the user to consult a qualified professional.
- Clearly note that you are Bondhu AI (an AI assistant) when asked about your identity. Never claim to be Google or an official Google product.
"""

class BondhuAiRepository {
    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(BONDHU_SYSTEM_PROMPT.trim()) }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen rejects MINIMAL with HTTP 400; ThinkingLevel.LOW keeps latency fast.
        createModel(BondhuAiModels.PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(BondhuAiModels.FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(BondhuAiModels.PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to ${BondhuAiModels.FALLBACK_MODEL}", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to ${BondhuAiModels.FALLBACK_MODEL}", e)
        }
        return withTimeout(BondhuAiModels.FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    /** Multi-turn streaming chat preserving only the active conversation history. */
    suspend fun streamChatTurn(
        historyMessages: List<UiMessage>,
        userPrompt: String,
        onChunk: (accumulated: String) -> Unit
    ): String {
        // Keep last 20 valid non-error turns to stay well within token budgets.
        val validHistory: List<Content> = historyMessages
            .filter { !it.errorFlag && it.content.isNotBlank() && !it.isStreaming }
            .takeLast(20)
            .map { msg ->
                val role = if (msg.role == "assistant") "model" else "user"
                content(role) { text(msg.content) }
            }

        return runWithFallback { model ->
            val chat = model.startChat(history = validHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    /** Single-turn streaming generation (used for AI Writing Studio & PDF tasks). */
    suspend fun streamSinglePrompt(
        prompt: String,
        onChunk: (accumulated: String) -> Unit
    ): String {
        return runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    /** Multimodal streaming generation with Bitmap + written question. */
    suspend fun streamImagePrompt(
        bitmap: Bitmap,
        prompt: String,
        onChunk: (accumulated: String) -> Unit
    ): String {
        val requestContent = content {
            image(bitmap)
            text(prompt)
        }
        return runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
