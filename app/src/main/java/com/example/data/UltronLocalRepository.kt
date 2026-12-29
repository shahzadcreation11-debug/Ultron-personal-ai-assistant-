package com.example.data

import com.example.model.ConnectedAppUi
import com.example.model.ConversationUi
import com.example.model.MemoryItemUi
import com.example.model.MessageRole
import com.example.model.QuickContactUi
import com.example.model.ChatMessageUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class UltronLocalRepository(private val dao: UltronDao) {

    val conversations: Flow<List<ConversationUi>> = dao.observeConversations().map { list ->
        list.map { ConversationUi(it.id, it.title, it.mode, it.updatedAt) }
    }

    val memories: Flow<List<MemoryItemUi>> = dao.observeMemories().map { list ->
        list.map { MemoryItemUi(it.id, it.content, it.category, it.createdAt) }
    }

    val contacts: Flow<List<QuickContactUi>> = dao.observeContacts().map { list ->
        list.map { QuickContactUi(it.id, it.name, it.phone) }
    }

    val apps: Flow<List<ConnectedAppUi>> = dao.observeApps().map { list ->
        list.map {
            ConnectedAppUi(
                id = it.id,
                name = it.name,
                packageName = it.packageName,
                fallbackUrl = it.fallbackUrl,
                category = it.category,
                isConnected = it.isConnected,
                isCustom = it.isCustom,
                iconKey = it.iconKey,
            )
        }
    }

    fun observeMessages(conversationId: Long): Flow<List<ChatMessageUi>> =
        dao.observeMessages(conversationId).map { list ->
            list.map { entity ->
                ChatMessageUi(
                    id = entity.id,
                    conversationId = entity.conversationId,
                    role = runCatching { MessageRole.valueOf(entity.role) }.getOrDefault(MessageRole.ASSISTANT),
                    text = entity.text,
                    attachmentUri = entity.attachmentUri,
                    attachmentName = entity.attachmentName,
                    isPlaceholderAi = entity.isPlaceholderAi,
                    detectedIntents = entity.detectedIntentsCsv.split("|").filter { it.isNotBlank() },
                    timestamp = entity.timestamp,
                )
            }
        }

    suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity> =
        dao.getMessagesOnce(conversationId)

    suspend fun ensureDefaultAppsSeeded() {
        if (dao.countApps() > 0) return
        val defaults = listOf(
            ConnectedAppEntity("youtube", "YouTube", "com.google.android.youtube", "https://www.youtube.com", "Media", true, false, "youtube"),
            ConnectedAppEntity("calling", "Calling", "com.android.dialer", "tel:", "Communication", true, false, "phone"),
            ConnectedAppEntity("google", "Google", "com.google.android.googlequicksearchbox", "https://www.google.com", "Search", true, false, "google"),
            ConnectedAppEntity("whatsapp", "WhatsApp", "com.whatsapp", "https://api.whatsapp.com", "Communication", true, false, "whatsapp"),
            ConnectedAppEntity("messages", "Messages", "com.google.android.apps.messaging", "sms:", "Communication", true, false, "sms"),
            ConnectedAppEntity("spotify", "Spotify", "com.spotify.music", "https://open.spotify.com", "Media", true, false, "spotify"),
            ConnectedAppEntity("gmail", "Gmail", "com.google.android.gm", "https://mail.google.com", "Productivity", true, false, "gmail"),
            ConnectedAppEntity("maps", "Google Maps", "com.google.android.apps.maps", "https://maps.google.com", "Navigation", true, false, "maps"),
            ConnectedAppEntity("instagram", "Instagram", "com.instagram.android", "https://www.instagram.com", "Social", true, false, "instagram"),
            ConnectedAppEntity("ytmusic", "YT Music & Media", "com.google.android.apps.youtube.music", "https://music.youtube.com", "Media", true, false, "music"),
            ConnectedAppEntity("telegram", "Telegram", "org.telegram.messenger", "https://t.me", "Extra", false, false, "telegram"),
            ConnectedAppEntity("facebook", "Facebook", "com.facebook.katana", "https://www.facebook.com", "Extra", false, false, "facebook"),
            ConnectedAppEntity("snapchat", "Snapchat", "com.snapchat.android", "https://www.snapchat.com", "Extra", false, false, "snapchat"),
            ConnectedAppEntity("paytm", "Paytm", "net.one97.paytm", "https://paytm.com", "Extra", false, false, "paytm"),
            ConnectedAppEntity("phonepe", "PhonePe", "com.phonepe.app", "https://www.phonepe.com", "Extra", false, false, "phonepe"),
        )
        dao.insertApps(defaults)
    }

    suspend fun createConversation(title: String = "New Conversation", mode: String = "chat"): Long =
        dao.insertConversation(ConversationEntity(title = title, mode = mode))

    suspend fun renameConversation(id: Long, title: String) =
        dao.updateConversationTitle(id, title)

    suspend fun deleteConversation(id: Long) {
        dao.deleteMessagesForConversation(id)
        dao.deleteConversation(id)
    }

    suspend fun addMessage(
        conversationId: Long,
        role: MessageRole,
        text: String,
        attachmentUri: String? = null,
        attachmentName: String? = null,
        isPlaceholderAi: Boolean = false,
        detectedIntents: List<String> = emptyList(),
    ): Long {
        val id = dao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = role.name,
                text = text,
                attachmentUri = attachmentUri,
                attachmentName = attachmentName,
                isPlaceholderAi = isPlaceholderAi,
                detectedIntentsCsv = detectedIntents.joinToString("|"),
            )
        )
        dao.touchConversation(conversationId)
        return id
    }

    suspend fun updateMessage(id: Long, text: String, isPlaceholder: Boolean = true) =
        dao.updateMessageText(id, text, isPlaceholder)

    suspend fun addMemory(content: String, category: String = "Preference"): Long =
        dao.insertMemory(MemoryEntity(content = content.trim(), category = category))

    suspend fun deleteMemory(id: Long) = dao.deleteMemory(id)

    suspend fun addContact(name: String, phone: String): Long =
        dao.insertContact(QuickContactEntity(name = name.trim(), phone = phone.trim()))

    suspend fun deleteContact(id: Long) = dao.deleteContact(id)

    suspend fun toggleApp(id: String, connected: Boolean) =
        dao.setAppConnected(id, connected)

    suspend fun setAllCoreApps(connected: Boolean) =
        dao.setAllAppsConnected(connected)

    suspend fun addCustomApp(name: String, packageName: String, url: String) {
        val cleanId = "custom_${name.lowercase().replace(Regex("[^a-z0-9]"), "_")}_${System.currentTimeMillis() % 10000}"
        dao.insertApp(
            ConnectedAppEntity(
                id = cleanId,
                name = name.trim(),
                packageName = packageName.trim(),
                fallbackUrl = url.trim().ifBlank { "https://www.google.com/search?q=${name.trim()}" },
                category = "Custom",
                isConnected = true,
                isCustom = true,
                iconKey = "custom",
            )
        )
    }

    suspend fun deleteApp(id: String) = dao.deleteApp(id)
}
