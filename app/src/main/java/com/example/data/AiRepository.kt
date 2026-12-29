package com.example.data

import com.example.model.LanguageMode
import com.example.model.MemoryItemUi
import com.example.model.VideoPlanResult
import com.example.model.VideoSettings
import com.example.model.VideoShot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Unified AI interface so the app can transparently swap in Firebase AI Logic (Gemini)
 * once the user enables Firebase.
 */
interface AiRepository {
    val isLiveGeminiConnected: Boolean

    fun streamAssistantReply(
        prompt: String,
        languageMode: LanguageMode,
        memories: List<MemoryItemUi>,
        hasAttachment: Boolean,
        attachmentName: String?,
        history: List<com.example.model.ChatMessageUi> = emptyList(),
        attachmentBitmap: android.graphics.Bitmap? = null,
    ): Flow<String>

    fun detectPhotoEditIntents(prompt: String): List<String>

    suspend fun analyzePhotoStudioRequest(
        prompt: String,
        hasImage: Boolean,
    ): PhotoStudioResponse

    suspend fun generateVideoPlan(
        prompt: String,
        settings: VideoSettings,
    ): VideoPlanResult

    fun extractMemoryCandidate(userMessage: String): Pair<String, String>?
}

data class PhotoStudioResponse(
    val message: String,
    val detectedTags: List<String>,
    val isPlaceholder: Boolean,
)

/**
 * Placeholder implementation used because Firebase setup was declined.
 * All AI outputs are clearly labeled as sample responses requiring Firebase AI Logic.
 */
class PlaceholderAiRepository : AiRepository {
    override val isLiveGeminiConnected: Boolean = false

    override fun streamAssistantReply(
        prompt: String,
        languageMode: LanguageMode,
        memories: List<MemoryItemUi>,
        hasAttachment: Boolean,
        attachmentName: String?,
        history: List<com.example.model.ChatMessageUi>,
        attachmentBitmap: android.graphics.Bitmap?,
    ): Flow<String> = flow {
        val cleanPrompt = prompt.trim()
        val lower = cleanPrompt.lowercase()
        val hasDevanagari = cleanPrompt.any { it in '\u0900'..'\u097F' }
        val wantsHindi = languageMode == LanguageMode.HI ||
            (languageMode == LanguageMode.AUTO && (hasDevanagari ||
                listOf(
                    "kya", "kaise", "kaisa", "haal", "batao", "hai", "hoon", "mera", "meri",
                    "namaste", "hindi", "samjhao", "mujhe", "tum", "aap", "shukriya", "theek",
                    "bhai", "dost", "yaar", "samay", "tarikh", "baje", "chutkula", "shayari",
                    "salaam", "salam", "kar", "sakte", "acha", "accha", "nahi", "haan",
                ).any { word -> Regex("(?i)\\b${Regex.escape(word)}\\b").containsMatchIn(lower) }))

        val memoryNote = if (memories.isNotEmpty()) {
            "\n\n_Yaad rakhi baat: ${memories.take(2).joinToString(" • ") { it.content }}_"
        } else ""

        val attachNote = if (hasAttachment) {
            if (wantsHindi) "\n\n📎 Attachment mila: **${attachmentName ?: "media"}** (live photo analysis ke liye Firebase AI Logic chahiye)."
            else "\n\n📎 Attachment received: **${attachmentName ?: "media"}** (live vision analysis requires Firebase AI Logic)."
        } else ""

        val now = java.util.Date()
        val timeNow = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(now)
        val dateNow = java.text.SimpleDateFormat("EEEE, d MMMM yyyy", java.util.Locale.getDefault()).format(now)

        val isExactGreeting = Regex("^(hi+|hlo+|hello+|hey+|heyy+|namaste|pranam|salaam|salam|assalam.*|yo+)\\b[!.,?\\s]*$").matches(lower)
        val isHowAreYou = listOf(
            "kaise ho", "kaisa hai", "kya haal", "haal chal", "hal chal",
            "how are you", "how r u", "whats up", "what's up", "wassup", "sup",
        ).any { it in lower }

        val reply = when {
            isExactGreeting -> {
                if (wantsHindi) {
                    "नमस्ते बॉस! 👋\n\nमैं बिल्कुल ठीक हूँ। बताइए, आज मैं आपकी क्या मदद करूँ? आप मुझसे कुछ भी पूछ सकते हैं, कॉल/WhatsApp लगवा सकते हैं, या कोई भी ऐप खुलवा सकते हैं।$memoryNote"
                } else {
                    "Hi Boss! 👋\n\nI'm here and ready. How can I help you today? You can chat, call contacts, send WhatsApp messages, open apps, check weather, or set timers.$memoryNote"
                }
            }

            isHowAreYou -> {
                if (wantsHindi) {
                    "मैं एकदम बढ़िया हूँ बॉस! 😊 आप बताइए, आप कैसे हैं और आपका दिन कैसा चल रहा है? कोई काम हो तो बस बोलिए—मैं तैयार हूँ।$memoryNote"
                } else {
                    "I'm doing great, Boss! 😊 Thanks for asking—how are you doing today? Tell me what you need and I'll jump right on it.$memoryNote"
                }
            }

            listOf("good morning", "suprabhat", "shubh prabhat").any { it in lower } ->
                if (wantsHindi) "सुप्रभात बॉस! ☀️ आपका दिन शानदार और सफल हो। आज का मौसम देखना है या कोई अलार्म/रिमाइंडर लगाना है?"
                else "Good morning, Boss! ☀️ Wishing you a productive and awesome day ahead. Need the weather or a quick task done?"

            listOf("good evening", "shubh sandhya").any { it in lower } ->
                if (wantsHindi) "शुभ संध्या बॉस! 🌆 बताइए, आज शाम के लिए क्या मदद करूँ?"
                else "Good evening, Boss! 🌆 How can I help you wrap up the day?"

            listOf("good night", "shubh ratri").any { it in lower } ->
                if (wantsHindi) "शुभ रात्रि बॉस! 🌙 आराम से सोइए। अगर सुबह का अलार्म लगाना हो तो बस बोल दीजिए।"
                else "Good night, Boss! 🌙 Sleep well—just say the word if you'd like me to set a morning alarm."

            listOf("who are you", "tum kaun ho", "aap kaun", "your name", "tumhara naam").any { it in lower } ->
                if (wantsHindi) "मैं **ULTRON** हूँ — आपका पर्सनल bilingual AI असिस्टेंट! मैं हिंदी, हिंग्लिश और अंग्रेज़ी में बात करता हूँ और आपके फ़ोन के ऐप्स, कॉल, WhatsApp, ईमेल, YouTube, मौसम, टाइमर और मेमोरी को हैंड्स-फ़्री कंट्रोल कर सकता हूँ।"
                else "I'm **ULTRON**, your personal bilingual AI assistant. I chat in English, Hindi, and Hinglish, and handle hands-free calls, WhatsApp messages, emails, YouTube, installed apps, weather, alarms, and local memory."

            listOf("what can you do", "kya kar sakte", "help", "features").any { it in lower } ->
                """
                **मैं ये सब तुरंत कर सकता हूँ:**

                - **बातचीत और मेमोरी**: हिंदी, हिंग्लिश और English में fast chat + `"yaad rakhna..."` से local memory save
                - **कॉल और मैसेज**: `"Asad ko call lagao"`, `"WhatsApp par message bhejo"`, `"call pickup / cut karo"`, `"email bhejo"`
                - **YouTube और ऐप्स**: कोई भी app खोलें, `"YouTube par Techno Gamerz latest video play karo"`, click/type/scroll करें
                - **स्मार्ट कार्ड्स**: Live Weather, Battery Status, Volume, Timer, Alarm, Wi-Fi/Bluetooth panels
                """.trimIndent()

            listOf("thank", "shukriya", "dhanyavad", "dhanyawad", "thx").any { it in lower } ->
                if (wantsHindi) "कोई बात नहीं बॉस! 😊 कभी भी ज़रूरत हो तो बस **\"Ultron\"** बोल दीजिएगा।"
                else "You're very welcome, Boss! 😊 Just say **\"Ultron\"** anytime you need anything."

            listOf("bye", "alvida", "see you").any { it in lower } ->
                if (wantsHindi) "बाय बॉस! 👋 आपका समय अच्छा बीते। जब भी काम हो, मैं यहीं हूँ।"
                else "Bye Boss! 👋 Take care—I'll be right here whenever you need me."

            Regex("^(ok+|okay|theek hai|thik hai|acha|accha|nice|great|cool|good|mast|badiya|badhiya|sahi)[!.,?\\s]*$").matches(lower) ->
                if (wantsHindi) "जी बॉस! 👍 कोई और काम हो या कुछ पूछना हो तो बेझिझक बताइए।"
                else "Got it, Boss! 👍 Let me know whenever you need anything else."

            listOf("what time", "time now", "kitne baje", "kya time", "samay", "time kya").any { it in lower } ->
                if (wantsHindi) "अभी समय है: **$timeNow** ⏰"
                else "The current time is **$timeNow** ⏰"

            listOf("date", "today", "tarikh", "aaj kaun sa din", "aaj kya din").any { it in lower } ->
                if (wantsHindi) "आज की तारीख है: **$dateNow** 📅"
                else "Today is **$dateNow** 📅"

            listOf("joke", "chutkula", "funny", "hasao").any { it in lower } ->
                if (wantsHindi) "टीचर: बताओ, सबसे पुराना जानवर कौन सा है?\nपप्पू: ज़ेब्रा!\nटीचर: वो कैसे?\nपप्पू: क्योंकि वो अभी भी **ब्लैक एंड व्हाइट** है! 😄"
                else "Why don't scientists trust atoms?\nBecause they make up everything! 😄"

            listOf("shayari", "poetry").any { it in lower } ->
                "मंज़िलें उन्हें ही मिलती हैं, जिनके सपनों में जान होती है,\nपंखों से कुछ नहीं होता, हौसलों से उड़ान होती है। ✨"

            "neural network" in lower -> """
                Here is how neural networks learn in 4 simple steps:

                - **Forward Pass**: Input data flows through weighted layers to make a prediction.
                - **Loss Calculation**: A loss function measures how far off the prediction is.
                - **Backpropagation**: Gradients trace backward to find which weights caused the error.
                - **Weight Update**: The optimizer nudges weights slightly to improve accuracy every cycle.$memoryNote$attachNote
            """.trimIndent()

            "गगनयान" in cleanPrompt || "gaganyaan" in lower -> """
                **भारत का गगनयान मिशन** आसान हिंदी में:

                - **लक्ष्य**: यह ISRO का पहला मानव अंतरिक्ष मिशन है, जिसमें भारतीय अंतरिक्ष यात्रियों (गगननॉट्स) को अंतरिक्ष भेजा जाएगा।
                - **ऊंचाई और समय**: क्रू मॉड्यूल लगभग **400 km** की ऊंचाई पर **3 दिन** तक पृथ्वी की परिक्रमा करेगा।
                - **सुरक्षा**: सुरक्षित वापसी के लिए इसमें क्रू एस्केप सिस्टम और पैराशूट लैंडिंग सिस्टम लगाया गया है।
                - **महत्व**: इस मिशन से भारत खुद इंसान को अंतरिक्ष भेजने वाले चुनिंदा देशों में शामिल होगा।$memoryNote$attachNote
            """.trimIndent()

            "remember" in lower || "yaad rakhna" in lower || "mera naam" in lower || "my name is" in lower ->
                if (wantsHindi) "जी बॉस, मैंने यह बात अपनी **Memory** में सेव कर ली है। ✅$memoryNote"
                else "Done, Boss! I've saved that to your local **Memory**. ✅$memoryNote"

            wantsHindi -> """
                मैंने आपका सवाल पढ़ लिया: **"$cleanPrompt"**$attachNote

                मैं अभी **Local Sample Mode** में हूँ, इसलिए रोज़ की बातचीत, समय/तारीख, मौसम, कॉल, WhatsApp, YouTube और ऐप्स तुरंत चला सकता हूँ—लेकिन **Google Gemini / ChatGPT** जैसे हर नए सवाल का लाइव AI जवाब देने के लिए AI Studio में **Firebase AI Logic** चालू करना ज़रूरी है।$memoryNote
            """.trimIndent()

            else -> """
                I heard you: **"$cleanPrompt"**$attachNote

                I'm currently running in **Local Sample Mode**, so greetings, time/date, weather, calls, WhatsApp, YouTube, and app controls work instantly—while live open-ended **Gemini / ChatGPT** answers require enabling **Firebase AI Logic** in AI Studio.$memoryNote
            """.trimIndent()
        }

        // Ultra-fast ChatGPT-style streaming (~0.1-0.3s total)
        val tokens = reply.split(" ")
        val sb = StringBuilder()
        val chunkSize = if (tokens.size > 40) 3 else 2
        var i = 0
        while (i < tokens.size) {
            val end = (i + chunkSize).coerceAtMost(tokens.size)
            for (j in i until end) {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(tokens[j])
            }
            emit(sb.toString())
            i = end
            if (i < tokens.size) delay(10L)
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
        delay(550L)
        val tags = detectPhotoEditIntents(prompt)
        val imageStatus = if (hasImage) "Reference photo loaded via Android Photo Picker." else "No reference photo attached yet — tap + to pick a photo."
        return PhotoStudioResponse(
            message = "**[Sample Response — Firebase Required for AI Image Editing]**\n\n$imageStatus\n\nI analyzed your edit request: *\"$prompt\"*\n\nDetected smart pipeline stages: **${tags.joinToString(", ").ifEmpty { "General Photo Generation" }}**.\n\nTo render real edited/generated HD images in-app with Gemini Nano Banana, enable **Firebase AI Logic** (with Blaze billing).",
            detectedTags = tags,
            isPlaceholder = true,
        )
    }

    override suspend fun generateVideoPlan(
        prompt: String,
        settings: VideoSettings,
    ): VideoPlanResult {
        delay(650L)
        val isCartoon = settings.style.equals("Cartoon", ignoreCase = true)
        val total = settings.durationSec.coerceIn(2, 8)
        val shotDurations = when {
            total <= 3 -> listOf(total)
            total <= 5 -> listOf(2, total - 2)
            else -> {
                val a = total / 3
                val b = total / 3
                listOf(a, b, total - a - b)
            }
        }

        val sampleShots = listOf(
            VideoShot(
                index = 1,
                title = "Establishing Hook",
                durationSec = shotDurations[0],
                environment = if (isCartoon) "Bright stylized town square" else "Neon rooftop overlooking skyline",
                weather = if (isCartoon) "Sunny breeze with confetti" else "Electric dusk haze",
                mood = if (isCartoon) "Joyful & energetic" else "Dramatic & intense",
                characterAction = "Camera reveals main subject from prompt: \"$prompt\"",
                cameraMovement = "zoom_in",
                paletteHex = if (isCartoon) listOf(0xFF4CC9F0, 0xFFFFD166, 0xFFEF476F) else listOf(0xFF1A1404, 0xFFF2BC24, 0xFF2F9BFF),
            ),
            VideoShot(
                index = 2,
                title = "Peak Action Sequence",
                durationSec = shotDurations.getOrElse(1) { 2 },
                environment = if (isCartoon) "Dynamic curved sky track" else "Glowing energy ring vortex",
                weather = if (isCartoon) "Floating sparkles" else "Golden lightning sparks",
                mood = "High momentum",
                characterAction = "Primary motion arc builds to peak frame intensity",
                cameraMovement = "pan_right",
                paletteHex = if (isCartoon) listOf(0xFF06D6A0, 0xFFFFD166, 0xFF118AB2) else listOf(0xFF241B05, 0xFFFFD656, 0xFFEF364A),
            ),
            VideoShot(
                index = 3,
                title = "Hero Finale Freeze",
                durationSec = shotDurations.getOrElse(2) { 2 },
                environment = "Wide dramatic silhouette backdrop",
                weather = "Slow-motion particles",
                mood = "Epic & triumphant",
                characterAction = "Impact frame lands with subtle camera shake and title hold",
                cameraMovement = "shake_impact",
                paletteHex = if (isCartoon) listOf(0xFF3A86FF, 0xFFFFBE0B, 0xFFFB5607) else listOf(0xFF0A0D16, 0xFFF2BC24, 0xFF56B4FF),
            ),
        ).take(shotDurations.size)

        val cleanTitle = prompt.trim().take(36).ifBlank { "Untitled ${settings.style} Plan" }
        return VideoPlanResult(
            prompt = prompt,
            settings = settings,
            title = cleanTitle,
            audioMood = settings.audioMood,
            shots = sampleShots,
            isPlaceholderAi = true,
        )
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
