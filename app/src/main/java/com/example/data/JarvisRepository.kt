package com.example.data

import kotlinx.coroutines.flow.Flow

class JarvisRepository(
    private val chatDao: ChatDao,
    private val logDao: AutomationLogDao,
    private val preferences: JarvisPreferences
) {
    val chatMessages: Flow<List<ChatMessageEntity>> = chatDao.observeMessages()
    val automationLogs: Flow<List<AutomationLogEntity>> = logDao.observeLogs()
    val settings: Flow<JarvisSettings> = preferences.settingsFlow

    suspend fun getRecentConversation(limit: Int = 18): List<ChatMessageEntity> {
        return chatDao.getRecentMessages(limit).reversed()
    }

    suspend fun saveMessage(
        role: String,
        content: String,
        languageCode: String,
        actionBadge: String? = null,
        attachedImageUri: String? = null
    ) {
        chatDao.insertMessage(
            ChatMessageEntity(
                role = role,
                content = content,
                languageCode = languageCode,
                actionBadge = actionBadge,
                attachedImageUri = attachedImageUri
            )
        )
    }

    suspend fun logAutomation(
        category: String,
        actionTitle: String,
        details: String,
        status: String
    ) {
        logDao.insertLog(
            AutomationLogEntity(
                category = category,
                actionTitle = actionTitle,
                details = details,
                status = status
            )
        )
    }

    suspend fun clearChatHistory() = chatDao.clearAll()
    suspend fun clearAuditLogs() = logDao.clearAll()

    suspend fun setLanguage(language: AssistantLanguage) = preferences.setLanguage(language)
    suspend fun setDarkMode(enabled: Boolean) = preferences.setDarkMode(enabled)
    suspend fun setWakeWordEnabled(enabled: Boolean) = preferences.setWakeWordEnabled(enabled)
    suspend fun setAutoSpeakReplies(enabled: Boolean) = preferences.setAutoSpeakReplies(enabled)
    suspend fun setAutoScrollInterval(seconds: Int) = preferences.setAutoScrollInterval(seconds)
    suspend fun setTargetVideoPlatform(platform: VideoPlatform) =
        preferences.setTargetVideoPlatform(platform)
}
