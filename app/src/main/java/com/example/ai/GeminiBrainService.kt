package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AssistantLanguage
import com.example.data.ChatMessageEntity
import com.example.data.ScreenSnapshot
import com.example.data.StructuredIntentResult
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiBrainService"
private const val MODEL_NAME = "gemini-3.8-flash"
private const val REQUEST_TIMEOUT_MS = 60_000L

class GeminiBrainService {

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content {
                text(
                    """
                    You are JARVIS AI, an advanced, crisp, helpful Android smart assistant inspired by JARVIS, ChatGPT, and Gemini.
                    - Respond clearly, concisely, and naturally so your reply sounds great both visually and when spoken aloud via Text-to-Speech.
                    - You are fluent in both English and Hindi (Devanagari and Hinglish). Match the user's selected language preference or mirror Hindi if the user speaks/writes in Hindi.
                    - Never claim to secretly control the phone. Always remind the user that sensitive actions (messages, uploads, calls, deletions) require explicit authorization.
                    - Keep answers well-structured, accurate, and directly useful.
                    """.trimIndent()
                )
            }
        )
    }

    private val intentSchema = Schema.obj(
        properties = mapOf(
            "intentType" to Schema.enumeration(
                values = listOf(
                    "CHAT_QUESTION",
                    "OPEN_APP",
                    "SCROLL_UP",
                    "SCROLL_DOWN",
                    "NEXT_VIDEO",
                    "PREV_VIDEO",
                    "PLAY_PAUSE",
                    "VOLUME_UP",
                    "VOLUME_DOWN",
                    "VOLUME_MUTE",
                    "START_AUTO_SCROLL",
                    "STOP_ALL",
                    "CLICK_TEXT",
                    "TYPE_TEXT",
                    "SEND_MESSAGE",
                    "UPLOAD_MEDIA",
                    "MAKE_CALL",
                    "WEB_SEARCH",
                    "OPEN_SETTINGS",
                    "READ_SCREEN"
                ),
                description = "Classified intent type for the Android user's English or Hindi command"
            ),
            "targetApp" to Schema.string(
                description = "App name if relevant (youtube, whatsapp, instagram, chrome, settings, shorts, reels, or other app name)"
            ),
            "queryOrText" to Schema.string(
                description = "Search query, button label to click, text to type, or message body"
            ),
            "recipient" to Schema.string(
                description = "Message recipient or phone contact/number if relevant"
            ),
            "intervalSeconds" to Schema.integer(
                description = "Auto-scroll interval in seconds if user specifies one, else 12"
            ),
            "spokenReply" to Schema.string(
                description = "Short confirmation or helpful reply in the user's language"
            )
        ),
        optionalProperties = listOf("targetApp", "queryOrText", "recipient", "intervalSeconds")
    )

    private val intentRouterModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = intentSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(
                    """
                    You are an Android command classifier for JARVIS AI supporting English, Hindi, and Hinglish.
                    Classify the user's utterance into one of the allowed intentType values.
                    - Use CHAT_QUESTION for general questions, knowledge, coding, writing, advice, or conversation.
                    - Use device automation intents ONLY when the user explicitly asks to control the phone, apps, media, scrolling, screen reading, messaging, calling, or uploading.
                    - Keep spokenReply short (1 sentence) in the requested language.
                    """.trimIndent()
                )
            }
        )
    }

    private val visionModel by lazy {
        Firebase.ai.generativeModel(modelName = MODEL_NAME)
    }

    suspend fun classifyCommand(
        utterance: String,
        language: AssistantLanguage,
        screenSnapshot: ScreenSnapshot
    ): StructuredIntentResult {
        val prompt = buildString {
            appendLine("Preferred language: ${language.displayName}")
            if (screenSnapshot.appDisplayName.isNotBlank()) {
                appendLine("Active app on screen: ${screenSnapshot.appDisplayName}")
            }
            if (screenSnapshot.clickableLabels.isNotEmpty()) {
                appendLine(
                    "Visible clickable buttons: ${
                        screenSnapshot.clickableLabels.take(12).joinToString(", ")
                    }"
                )
            }
            appendLine("User utterance: $utterance")
        }

        val response = withTimeout(REQUEST_TIMEOUT_MS) {
            intentRouterModel.generateContent(prompt)
        }
        val rawJson = response.text
            ?: throw IllegalStateException("Gemini returned an empty intent payload.")
        val json = JSONObject(rawJson)
        return StructuredIntentResult(
            intentType = json.optString("intentType", "CHAT_QUESTION"),
            targetApp = json.optString("targetApp", ""),
            queryOrText = json.optString("queryOrText", ""),
            recipient = json.optString("recipient", ""),
            intervalSeconds = json.optInt("intervalSeconds", 12).coerceIn(4, 60),
            spokenReply = json.optString("spokenReply", "")
        )
    }

    fun streamConversationReply(
        userPrompt: String,
        history: List<ChatMessageEntity>,
        language: AssistantLanguage,
        screenSnapshot: ScreenSnapshot? = null
    ): Flow<String> = flow {
        val chatHistory = history.takeLast(14).map { msg ->
            content(role = if (msg.role == "user") "user" else "model") {
                text(msg.content)
            }
        }
        val chat = chatModel.startChat(history = chatHistory)
        val enrichedPrompt = buildString {
            append("[Language mode: ${language.displayName}] ")
            if (screenSnapshot != null && screenSnapshot.visibleTextLines.isNotEmpty()) {
                append("[Visible screen app: ${screenSnapshot.appDisplayName}. ")
                append(
                    "Screen excerpt: ${
                        screenSnapshot.visibleTextLines.take(8).joinToString(" | ")
                    }] "
                )
            }
            append(userPrompt)
        }

        val accumulated = StringBuilder()
        try {
            withTimeout(REQUEST_TIMEOUT_MS) {
                chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Streaming chat timed out", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Streaming chat failed", e)
            throw e
        }
    }

    suspend fun analyzeImageAndOcr(
        bitmap: Bitmap,
        instruction: String,
        language: AssistantLanguage
    ): String {
        val scaledBitmap = scaleBitmapForPayload(bitmap, maxDimension = 1280)
        val promptText = buildString {
            append("Respond in ${language.displayName}. ")
            append(
                instruction.ifBlank {
                    "Extract all readable text (OCR) from this image accurately, then summarize what is shown on screen."
                }
            )
        }
        val response = withTimeout(REQUEST_TIMEOUT_MS) {
            visionModel.generateContent(
                content {
                    image(scaledBitmap)
                    text(promptText)
                }
            )
        }
        return response.text?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Gemini Vision returned an empty analysis.")
    }

    suspend fun summarizeScreenContext(
        snapshot: ScreenSnapshot,
        language: AssistantLanguage
    ): String {
        val screenLines = snapshot.visibleTextLines.take(30).joinToString("\n")
        val prompt = buildString {
            appendLine("Respond briefly in ${language.displayName} (2-4 concise sentences).")
            appendLine("Active app: ${snapshot.appDisplayName} (${snapshot.activePackage})")
            if (snapshot.isVideoFeedDetected) {
                appendLine("Video feed detected (Shorts/Reels).")
            }
            appendLine("Captured visible screen text:")
            appendLine(screenLines.ifBlank { "(No text nodes available)" })
            appendLine("Summarize what is currently on screen and highlight any key video title, creator, or actionable buttons.")
        }
        val response = withTimeout(REQUEST_TIMEOUT_MS) {
            chatModel.generateContent(prompt)
        }
        return response.text?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Gemini returned an empty screen summary.")
    }

    private fun scaleBitmapForPayload(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * scale).toInt().coerceAtLeast(1)
        val targetH = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
