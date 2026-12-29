package com.example.model

enum class UltronTab(val label: String, val title: String) {
    ULTRON("ULTRON", "New Conversation"),
    APPS("Apps", "Phone Apps"),
    PHOTO_AI("Photo AI", "Artificial AI"),
    VIDEO("Video", "ATN video generator"),
}

enum class LanguageMode(val label: String) {
    AUTO("Auto"),
    EN("EN"),
    HI("हिन्दी"),
}

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    AUTO("Auto"),
}

enum class OrbState(val displayLabel: String, val hint: String) {
    SLEEPING("Sleeping", "Sleeping · Tap the core or microphone to speak"),
    WAKE_LISTENING("Wake Listening", "Listening for \"Ultron\" wake word..."),
    WAKE_DETECTED("Wake Detected", "जी, बोलिए — Ready for your command"),
    COMMAND_LISTENING("Command Listening", "Listening... speak in Hindi, Hinglish, or English"),
    PROCESSING("Processing", "Thinking through your request..."),
    SPEAKING("Speaking", "ULTRON is speaking · Tap core to interrupt"),
}

enum class VoicePersona(
    val displayName: String,
    val pitch: Float,
    val rate: Float,
    val vibe: String,
) {
    CHARON("Charon", 0.78f, 0.94f, "Deep & cinematic"),
    FENRIR("Fenrir", 0.88f, 1.02f, "Bold & tactical"),
    KORE("Kore", 1.12f, 0.98f, "Warm & clear"),
    PUCK("Puck", 1.06f, 1.10f, "Energetic & fast"),
    ZEPHYR("Zephyr", 1.00f, 0.92f, "Calm & soothing"),
}

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM_ACTION,
}

data class ChatMessageUi(
    val id: Long = 0L,
    val conversationId: Long,
    val role: MessageRole,
    val text: String,
    val attachmentUri: String? = null,
    val attachmentName: String? = null,
    val isPlaceholderAi: Boolean = false,
    val detectedIntents: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
)

data class ConversationUi(
    val id: Long,
    val title: String,
    val mode: String, // "chat", "photo", "video"
    val updatedAt: Long,
)

data class MemoryItemUi(
    val id: Long,
    val content: String,
    val category: String,
    val createdAt: Long,
)

data class ConnectedAppUi(
    val id: String,
    val name: String,
    val packageName: String,
    val fallbackUrl: String,
    val category: String,
    val isConnected: Boolean,
    val isCustom: Boolean = false,
    val iconKey: String,
)

data class QuickContactUi(
    val id: Long,
    val name: String,
    val phone: String,
)

data class WeatherSnapshot(
    val temperatureC: Double,
    val windKmh: Double,
    val condition: String,
    val humidityPercent: Int,
    val city: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

data class BatterySnapshot(
    val levelPercent: Int,
    val isCharging: Boolean,
    val temperatureC: Float,
    val statusText: String,
)

data class VideoSettings(
    val style: String = "Anime", // "Anime" or "Cartoon"
    val aspectRatio: String = "9:16", // "9:16" or "16:9"
    val quality: String = "750p", // "320p", "750p", "1020p"
    val durationSec: Int = 8, // 2..8
    val audioMood: String = "epic_anime",
) {
    fun summary(): String = "$aspectRatio · $quality · ${durationSec}s · $style"
}

data class VideoShot(
    val index: Int,
    val title: String,
    val durationSec: Int,
    val environment: String,
    val weather: String,
    val mood: String,
    val characterAction: String,
    val cameraMovement: String,
    val paletteHex: List<Long>,
)

data class VideoPlanResult(
    val prompt: String,
    val settings: VideoSettings,
    val title: String,
    val audioMood: String,
    val shots: List<VideoShot>,
    val isPlaceholderAi: Boolean = true,
)

data class RegistryModule(
    val id: String,
    val title: String,
    val description: String,
    val status: String,
    val requiresFirebase: Boolean = false,
    val setupNotes: String,
)

data class StarterPrompt(
    val tag: String,
    val prompt: String,
    val tagColorType: String = "red", // "red", "blue", "purple"
)

data class PhotoMessageUi(
    val id: Long = System.currentTimeMillis(),
    val isUser: Boolean,
    val text: String,
    val attachedImageUri: String? = null,
    val detectedEditTags: List<String> = emptyList(),
    val isPlaceholderAi: Boolean = false,
)

data class UltronToast(
    val message: String,
    val isError: Boolean = false,
)
