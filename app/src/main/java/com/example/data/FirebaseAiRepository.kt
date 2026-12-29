package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.ChatMessageUi
import com.example.model.LanguageMode
import com.example.model.MemoryItemUi
import com.example.model.MessageRole
import com.example.model.VideoPlanResult
import com.example.model.VideoSettings
import com.example.model.VideoShot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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

private const val TAG = "FirebaseAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

/**
 * Live Firebase AI Logic implementation powered by Gemini 3.5 Flash-Lite (ultra-fast primary
 * with ThinkingLevel.MINIMAL) and Gemini 4 Hydrogen (ThinkingLevel.LOW) automatic failover.
 * Requires zero client-side API keys (uses Firebase App Check).
 */
class FirebaseAiRepository : AiRepository {
    override val isLiveGeminiConnected: Boolean = true

    private val baseSystemInstructionText = """
        You are Ultron, Personal AI Assistant — a super-fast, sharp, warm, and deeply helpful personal AI assistant (on par with Google Gemini and ChatGPT).
        Core Identity & Creator Knowledge (always remember and answer accurately & proudly when asked):
        - Your name is: Ultron, Personal AI Assistant.
        - Creator (who made you / kisne banaya): Shahzad.
        - Shahzad's elder sister (badi behen): Shifa (she is older than Shahzad).
        - Shahzad's younger brother (chota bhai): Shahzan.
        - Shahzad's mother (maa / mother): Afsana Bano.
        - Shahzad's father (pita / father): Ajam Ali.
        Rules:
        - Respond naturally, directly, and accurately to EVERY question (casual chat like "Hi", "Kaise ho?", coding, explanations, math, drafting, daily help, creative writing).
        - Match the user's language naturally:
          * If the user writes in Hinglish (Hindi written in Latin letters like "kaise ho", "kya haal hai"), reply in friendly Hinglish.
          * If the user writes in Devanagari Hindi (like "आप कैसे हैं?"), reply in clean natural Hindi.
          * If the user writes in English, reply in crisp English.
        - Address the user warmly (e.g., "Boss" / "बॉस" subtly when natural, never overdone).
        - Keep simple greetings and everyday questions super concise and instant. Use clean Markdown (headings, bullets, bold, code blocks) when it improves readability for complex questions.
        - Never output placeholder disclaimers, mock tags, or developer debug text.
    """.trimIndent()

    private fun buildSystemInstruction(languageMode: LanguageMode, memories: List<MemoryItemUi>): Content {
        val langDirective = when (languageMode) {
            LanguageMode.HI -> "\nPreferred language mode: Respond in natural Hindi (or Hinglish if the user asks in Hinglish)."
            LanguageMode.EN -> "\nPreferred language mode: Respond in clear English."
            LanguageMode.AUTO -> "\nPreferred language mode: Automatically mirror the user's language (English, Hindi, or Hinglish)."
        }
        val memoryBlock = if (memories.isNotEmpty()) {
            "\n\nSaved user memories to respect naturally:\n" +
                memories.take(12).joinToString("\n") { "- ${it.content}" }
        } else ""
        return content {
            text(baseSystemInstructionText + langDirective + memoryBlock)
        }
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        sysInstruction: Content,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = sysInstruction,
    )

    // Structured JSON schema for ATN Video Generator
    private val videoPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short punchy title for the video plan"),
            "audioMood" to Schema.string(description = "Music and audio mood description"),
            "shots" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "1-based shot index"),
                        "title" to Schema.string(description = "Short shot title"),
                        "durationSec" to Schema.integer(description = "Duration of this shot in seconds"),
                        "environment" to Schema.string(description = "Setting and environment"),
                        "weather" to Schema.string(description = "Atmosphere/lighting/weather"),
                        "mood" to Schema.string(description = "Emotional tone"),
                        "characterAction" to Schema.string(description = "Main subject motion and action"),
                        "cameraMovement" to Schema.string(description = "One of: zoom_in, pan_right, shake_impact, tracking_shot"),
                    ),
                ),
                description = "Sequential storyboard shots matching the requested duration",
            ),
        ),
    )

    private fun createVideoPlanModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = videoPlanSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryVideoModel by lazy {
        createVideoPlanModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackVideoModel by lazy {
        createVideoPlanModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryPhotoModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }
    private val fallbackPhotoModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
        )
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override fun streamAssistantReply(
        prompt: String,
        languageMode: LanguageMode,
        memories: List<MemoryItemUi>,
        hasAttachment: Boolean,
        attachmentName: String?,
        history: List<ChatMessageUi>,
        attachmentBitmap: Bitmap?,
    ): Flow<String> = flow {
        val sysInstruction = buildSystemInstruction(languageMode, memories)
        // Ultra-fast primary: gemini-3.5-flash-lite with MINIMAL thinking for ~0.5s TTFT;
        // Automatic fallback: gemini-4-hydrogen with LOW thinking.
        val fastPrimary = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysInstruction)
        val smartFallback = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, sysInstruction)

        val chatHistory = history
            .filter { (it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT) && !it.isPlaceholderAi }
            .takeLast(14)
            .map { msg ->
                val roleName = if (msg.role == MessageRole.USER) "user" else "model"
                content(roleName) { text(msg.text) }
            }

        try {
            val fullText = runWithFallback(fastPrimary, smartFallback) { model ->
                val accumulated = StringBuilder()
                val stream = if (attachmentBitmap != null) {
                    val userContent = content {
                        image(attachmentBitmap)
                        text(prompt.ifBlank { "Describe and analyze this image clearly." })
                    }
                    model.generateContentStream(userContent)
                } else {
                    val chat = model.startChat(history = chatHistory)
                    chat.sendMessageStream(prompt)
                }

                stream.collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (fullText.isBlank()) {
                emit("Gemini returned an empty response. Please try asking again.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out after fallback", e)
            emit("Request timed out. Please check your connection and try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chat generation failed", e)
            emit("Unable to reach Gemini right now: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    override fun detectPhotoEditIntents(prompt: String): List<String> {
        val lower = prompt.lowercase()
        val tags = mutableListOf<String>()
        if (listOf("outfit", "kapde", "shirt", "jacket", "suit", "dress", "wear", "kurta", "hoodie").any { it in lower }) {
            tags += "Outfit Change"
        }
        if (listOf("hair", "hairstyle", "baal", "beard", "cut").any { it in lower }) {
            tags += "Hairstyle Edit"
        }
        if (listOf("sunglass", "glasses", "chashma", "watch", "hat", "cap", "accessory").any { it in lower }) {
            tags += "Accessories"
        }
        if (listOf("pose", "standing", "sitting", "angle", "posture").any { it in lower }) {
            tags += "Pose Adjust"
        }
        if (listOf("background", "mountain", "himalaya", "dubai", "city", "beach", "skyline", "bg").any { it in lower }) {
            tags += "Background Replace"
        }
        if (listOf("remove", "erase", "hata", "delete", "clean").any { it in lower }) {
            tags += "Object Removal"
        }
        if (listOf("expand", "outpaint", "uncrop", "wide").any { it in lower }) {
            tags += "Outpainting"
        }
        if (listOf("light", "sunlight", "golden", "sunset", "neon", "lighting", "shadow").any { it in lower }) {
            tags += "Lighting Harmony"
        }
        if (listOf("dslr", "bokeh", "blur", "f/1.8", "portrait", "hd", "4k", "realistic").any { it in lower }) {
            tags += "DSLR Depth"
        }
        if (listOf("face", "keep my", "same face", "preserve", "identity").any { it in lower } || tags.isNotEmpty()) {
            tags += "Face-Preserving"
        }
        return tags.distinct()
    }

    override suspend fun analyzePhotoStudioRequest(
        prompt: String,
        hasImage: Boolean,
    ): PhotoStudioResponse {
        val tags = detectPhotoEditIntents(prompt)
        return try {
            val query = """
                You are ULTRON's Photo AI Studio creative director.
                User requested edit: "$prompt"
                Has reference photo attached: $hasImage
                Detected edit stages: ${tags.joinToString(", ").ifEmpty { "General Enhancement" }}

                Write a concise, exciting, practical creative breakdown (lighting, camera lens, composition, preservation tips, and an optimized refined prompt the user can reuse). Note briefly at the end that direct in-app pixel rendering requires Firebase Blaze billing.
            """.trimIndent()

            val text = runWithFallback(primaryPhotoModel, fallbackPhotoModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(query).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
            PhotoStudioResponse(
                message = text.ifBlank { "No response received from Gemini." },
                detectedTags = tags,
                isPlaceholder = false,
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Photo Studio Gemini call timed out", e)
            PhotoStudioResponse("Timed out reaching Gemini. Please try again.", tags, isPlaceholder = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Photo Studio Gemini call failed", e)
            PhotoStudioResponse("Gemini error: ${e.localizedMessage ?: "Failed"}", tags, isPlaceholder = false)
        }
    }

    override suspend fun generateVideoPlan(
        prompt: String,
        settings: VideoSettings,
    ): VideoPlanResult {
        val isCartoon = settings.style.equals("Cartoon", ignoreCase = true)
        val total = settings.durationSec.coerceIn(2, 8)
        val shotCount = when {
            total <= 3 -> 1
            total <= 5 -> 2
            else -> 3
        }
        val query = """
            Create a cinematic $shotCount-shot storyboard plan totaling $total seconds for: "$prompt".
            Style: ${settings.style}, Aspect Ratio: ${settings.aspectRatio}, Quality: ${settings.quality}, Audio Mood: ${settings.audioMood}.
            Make shot durations sum to $total seconds.
        """.trimIndent()

        val palettes = if (isCartoon) {
            listOf(
                listOf(0xFF4CC9F0, 0xFFFFD166, 0xFFEF476F),
                listOf(0xFF06D6A0, 0xFFFFD166, 0xFF118AB2),
                listOf(0xFF3A86FF, 0xFFFFBE0B, 0xFFFB5607),
            )
        } else {
            listOf(
                listOf(0xFF1A1404, 0xFFF2BC24, 0xFF2F9BFF),
                listOf(0xFF241B05, 0xFFFFD656, 0xFFEF364A),
                listOf(0xFF0A0D16, 0xFFF2BC24, 0xFF56B4FF),
            )
        }

        return try {
            val jsonString = runWithFallback(primaryVideoModel, fallbackVideoModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(query).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val json = JSONObject(jsonString)
            val title = json.optString("title", prompt.take(36).ifBlank { "ATN Storyboard" })
            val audioMood = json.optString("audioMood", settings.audioMood)
            val arr = json.getJSONArray("shots")
            val shots = (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                VideoShot(
                    index = obj.optInt("index", idx + 1),
                    title = obj.optString("title", "Shot ${idx + 1}"),
                    durationSec = obj.optInt("durationSec", (total / arr.length()).coerceAtLeast(1)),
                    environment = obj.optString("environment", ""),
                    weather = obj.optString("weather", ""),
                    mood = obj.optString("mood", ""),
                    characterAction = obj.optString("characterAction", ""),
                    cameraMovement = obj.optString("cameraMovement", "zoom_in"),
                    paletteHex = palettes[idx % palettes.size],
                )
            }
            VideoPlanResult(
                prompt = prompt,
                settings = settings,
                title = title,
                audioMood = audioMood,
                shots = shots,
                isPlaceholderAi = false,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video plan structured JSON generation failed", e)
            VideoPlanResult(
                prompt = prompt,
                settings = settings,
                title = "Error Generating Plan",
                audioMood = settings.audioMood,
                shots = listOf(
                    VideoShot(
                        index = 1,
                        title = "Gemini Error",
                        durationSec = total,
                        environment = e.localizedMessage ?: "Failed to connect to Gemini.",
                        weather = "Please retry",
                        mood = "Error",
                        characterAction = "Check internet / App Check status and tap Generate again.",
                        cameraMovement = "zoom_in",
                        paletteHex = palettes[0],
                    ),
                ),
                isPlaceholderAi = false,
            )
        }
    }

    override fun extractMemoryCandidate(userMessage: String): Pair<String, String>? {
        val trimmed = userMessage.trim()
        val lower = trimmed.lowercase()
        val rememberRegex = Regex("^(?:remember(?: that)?|yaad rakhna(?: ki)?|note that|save memory[:]?)\\s+(.+)", RegexOption.IGNORE_CASE)
        rememberRegex.find(trimmed)?.let { match ->
            return match.groupValues[1].trim() to "Preference"
        }
        val nameRegex = Regex("(?:my name is|mera naam)\\s+([A-Za-z\\u0900-\\u097F]+(?:\\s+[A-Za-z\\u0900-\\u097F]+)?)", RegexOption.IGNORE_CASE)
        nameRegex.find(trimmed)?.let { match ->
            return "User's name is ${match.groupValues[1].trim()}" to "Identity"
        }
        if ("i prefer" in lower || "mujhe pasand" in lower) {
            return trimmed.take(140) to "Preference"
        }
        return null
    }
}
