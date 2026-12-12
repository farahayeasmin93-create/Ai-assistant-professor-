package com.example.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.accessibility.AccessibilityBridge
import com.example.ai.GeminiBrainService
import com.example.automation.FastCommandMatcher
import com.example.automation.PhoneAutomationController
import com.example.data.AssistantLanguage
import com.example.data.AutomationLogEntity
import com.example.data.ChatMessageEntity
import com.example.data.JarvisDatabase
import com.example.data.JarvisPreferences
import com.example.data.JarvisRepository
import com.example.data.JarvisSettings
import com.example.data.JarvisTab
import com.example.data.PendingSensitiveAction
import com.example.data.ScreenSnapshot
import com.example.data.StructuredIntentResult
import com.example.data.VideoPlatform
import com.example.data.VoiceState
import com.example.voice.JarvisTtsEngine
import com.example.voice.JarvisVoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "JarvisViewModel"

data class JarvisUiState(
    val activeTab: JarvisTab = JarvisTab.HUD,
    val settings: JarvisSettings = JarvisSettings(),
    val messages: List<ChatMessageEntity> = emptyList(),
    val auditLogs: List<AutomationLogEntity> = emptyList(),
    val streamingReply: String? = null,
    val isThinking: Boolean = false,
    val voiceState: VoiceState = VoiceState.IDLE,
    val audioLevel: Float = 0f,
    val partialTranscript: String = "",
    val isAccessibilityEnabled: Boolean = false,
    val isAccessibilityConnected: Boolean = false,
    val hasMicPermission: Boolean = false,
    val screenSnapshot: ScreenSnapshot = ScreenSnapshot(),
    val isAutoScrolling: Boolean = false,
    val autoScrollPlatform: VideoPlatform = VideoPlatform.YOUTUBE_SHORTS,
    val autoScrollCountdownSec: Int = 0,
    val pendingSensitiveAction: PendingSensitiveAction? = null,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val pendingUploadPickerRequest: Boolean = false
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = JarvisDatabase.getInstance(appContext)
    private val repository = JarvisRepository(
        chatDao = database.chatDao(),
        logDao = database.automationLogDao(),
        preferences = JarvisPreferences(appContext)
    )
    private val geminiBrain = GeminiBrainService()
    private val phoneController = PhoneAutomationController(appContext)

    private val _uiState = MutableStateFlow(JarvisUiState())
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    private var activeAiJob: Job? = null

    private val ttsEngine: JarvisTtsEngine = JarvisTtsEngine(
        context = appContext,
        onSpeechFinished = {
            val settings = _uiState.value.settings
            if (settings.wakeWordEnabled && _uiState.value.hasMicPermission) {
                voiceEngine.resumeAfterTts(settings.language)
            }
        }
    )

    private val voiceEngine: JarvisVoiceEngine = JarvisVoiceEngine(
        context = appContext,
        onWakeWordTriggered = {
            viewModelScope.launch {
                repository.logAutomation(
                    category = "VOICE",
                    actionTitle = "Wake Word Detected",
                    details = "Triggered by \"Hey JARVIS\"",
                    status = "EXECUTED"
                )
                _uiState.update { it.copy(statusBanner = "Hey JARVIS heard — listening…") }
            }
        },
        onFinalCommand = { transcript ->
            submitUserInput(transcript, fromVoice = true)
        },
        onVoiceError = { errorMsg ->
            _uiState.update { it.copy(statusBanner = errorMsg) }
        }
    )

    init {
        refreshPermissionsAndService()
        observeDataStreams()
    }

    private fun observeDataStreams() {
        viewModelScope.launch {
            repository.settings.collect { settings ->
                ttsEngine.applyLanguage(settings.language)
                _uiState.update { it.copy(settings = settings) }
                if (settings.wakeWordEnabled && _uiState.value.hasMicPermission) {
                    voiceEngine.setWakeWordMode(true, settings.language)
                } else {
                    voiceEngine.setWakeWordMode(false, settings.language)
                }
            }
        }

        viewModelScope.launch {
            repository.chatMessages.collect { list ->
                _uiState.update { it.copy(messages = list) }
            }
        }

        viewModelScope.launch {
            repository.automationLogs.collect { logs ->
                _uiState.update { it.copy(auditLogs = logs) }
            }
        }

        viewModelScope.launch {
            combine(
                AccessibilityBridge.isConnected,
                AccessibilityBridge.screenSnapshot,
                AccessibilityBridge.isAutoScrolling,
                AccessibilityBridge.autoScrollPlatform,
                AccessibilityBridge.autoScrollCountdownSec
            ) { connected, snapshot, autoScrolling, platform, countdown ->
                AccessibilityUiUpdate(connected, snapshot, autoScrolling, platform, countdown)
            }.collect { update ->
                val settingsEnabled = phoneController.isAccessibilityEnabledInSettings()
                _uiState.update {
                    it.copy(
                        isAccessibilityConnected = update.connected,
                        isAccessibilityEnabled = update.connected || settingsEnabled,
                        screenSnapshot = update.snapshot,
                        isAutoScrolling = update.autoScrolling,
                        autoScrollPlatform = update.platform,
                        autoScrollCountdownSec = update.countdown
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                voiceEngine.isListening,
                voiceEngine.isWakeListening,
                voiceEngine.audioLevel,
                voiceEngine.partialTranscript,
                ttsEngine.isSpeaking
            ) { listening, wakeListening, level, partial, speaking ->
                VoiceTelemetryUpdate(listening, wakeListening, level, partial, speaking)
            }.collect { v ->
                _uiState.update { state ->
                    val derivedVoiceState = when {
                        v.listening -> VoiceState.ACTIVE_LISTENING
                        state.isThinking -> VoiceState.THINKING
                        v.speaking -> VoiceState.SPEAKING
                        v.wakeListening -> VoiceState.WAKE_LISTENING
                        else -> VoiceState.IDLE
                    }
                    state.copy(
                        voiceState = derivedVoiceState,
                        audioLevel = if (v.speaking) 0.45f else v.level,
                        partialTranscript = v.partial
                    )
                }
            }
        }
    }

    fun selectTab(tab: JarvisTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null, errorBanner = null) }
    }

    fun consumeUploadPickerRequest() {
        _uiState.update { it.copy(pendingUploadPickerRequest = false) }
    }

    fun refreshPermissionsAndService() {
        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val accEnabled = AccessibilityBridge.isConnected.value ||
            phoneController.isAccessibilityEnabledInSettings()
        _uiState.update {
            it.copy(
                hasMicPermission = micGranted,
                isAccessibilityEnabled = accEnabled,
                isAccessibilityConnected = AccessibilityBridge.isConnected.value
            )
        }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasMicPermission = granted) }
        if (granted) {
            if (_uiState.value.settings.wakeWordEnabled) {
                voiceEngine.setWakeWordMode(true, _uiState.value.settings.language)
            }
        } else {
            _uiState.update {
                it.copy(statusBanner = "Microphone permission is required for voice commands.")
            }
        }
    }

    fun setLanguage(language: AssistantLanguage) {
        viewModelScope.launch {
            repository.setLanguage(language)
            repository.logAutomation(
                category = "VOICE",
                actionTitle = "Language Changed",
                details = "Switched assistant voice & AI to ${language.displayName}",
                status = "INFO"
            )
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkMode(enabled) }
    }

    fun toggleAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSpeakReplies(enabled) }
    }

    fun toggleWakeWord(enabled: Boolean) {
        if (enabled && !_uiState.value.hasMicPermission) {
            _uiState.update {
                it.copy(statusBanner = "Grant Microphone permission first to enable \"Hey JARVIS\".")
            }
            return
        }
        viewModelScope.launch {
            repository.setWakeWordEnabled(enabled)
            repository.logAutomation(
                category = "VOICE",
                actionTitle = if (enabled) "Wake Word Armed" else "Wake Word Disarmed",
                details = if (enabled) "Listening for \"Hey JARVIS\"" else "Always-ready voice paused",
                status = "INFO"
            )
        }
    }

    fun setAutoScrollInterval(seconds: Int) {
        viewModelScope.launch { repository.setAutoScrollInterval(seconds) }
    }

    fun setTargetVideoPlatform(platform: VideoPlatform) {
        viewModelScope.launch { repository.setTargetVideoPlatform(platform) }
    }

    fun startVoiceCommandListening() {
        if (!_uiState.value.hasMicPermission) {
            _uiState.update {
                it.copy(statusBanner = "Microphone permission required before listening.")
            }
            return
        }
        ttsEngine.stop()
        voiceEngine.startActiveCommandListening(_uiState.value.settings.language)
    }

    fun openAccessibilitySettings() {
        phoneController.openAccessibilitySettings()
    }

    fun submitUserInput(rawText: String, fromVoice: Boolean = false) {
        val cleanText = rawText.trim()
        if (cleanText.isEmpty()) return

        val language = _uiState.value.settings.language
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(errorBanner = null, statusBanner = null) }
            repository.saveMessage(
                role = "user",
                content = cleanText,
                languageCode = language.code,
                actionBadge = if (fromVoice) "VOICE" else null
            )

            // 1. Instant deterministic fast matcher for zero-latency device/stop commands
            val fastMatch = FastCommandMatcher.matchImmediate(cleanText, language)
            if (fastMatch != null) {
                executeIntentAction(fastMatch, originalPrompt = cleanText)
                return@launch
            }

            // 2. If voice command or looks like device automation, classify with Gemini Structured JSON
            val shouldClassify = fromVoice || looksLikeAutomationRequest(cleanText)
            if (shouldClassify) {
                _uiState.update { it.copy(isThinking = true, voiceState = VoiceState.THINKING) }
                try {
                    val snapshot = AccessibilityBridge.refreshScreenSnapshot()
                    val classified = geminiBrain.classifyCommand(cleanText, language, snapshot)
                    if (classified.intentType != "CHAT_QUESTION") {
                        _uiState.update { it.copy(isThinking = false) }
                        executeIntentAction(classified, originalPrompt = cleanText)
                        return@launch
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Intent classifier fallback to conversational stream", e)
                }
            }

            // 3. Stream rich ChatGPT/Gemini-style conversational reply with persisted history
            streamConversationalAnswer(cleanText, language)
        }
    }

    private suspend fun streamConversationalAnswer(prompt: String, language: AssistantLanguage) {
        _uiState.update {
            it.copy(
                isThinking = true,
                streamingReply = "",
                voiceState = VoiceState.THINKING,
                errorBanner = null
            )
        }
        try {
            val history = repository.getRecentConversation(limit = 16).dropLast(1)
            val snapshot = AccessibilityBridge.screenSnapshot.value
                .takeIf { it.visibleTextLines.isNotEmpty() && it.activePackage != appContext.packageName }

            var finalAnswer = ""
            geminiBrain.streamConversationReply(
                userPrompt = prompt,
                history = history,
                language = language,
                screenSnapshot = snapshot
            ).collect { partial ->
                finalAnswer = partial
                _uiState.update { it.copy(isThinking = false, streamingReply = partial) }
            }

            if (finalAnswer.isNotBlank()) {
                repository.saveMessage(
                    role = "model",
                    content = finalAnswer,
                    languageCode = language.code
                )
                _uiState.update { it.copy(streamingReply = null, isThinking = false) }
                maybeSpeakReply(finalAnswer, language)
            } else {
                _uiState.update {
                    it.copy(
                        streamingReply = null,
                        isThinking = false,
                        errorBanner = "Gemini returned an empty response."
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini request timed out", e)
            _uiState.update {
                it.copy(
                    streamingReply = null,
                    isThinking = false,
                    errorBanner = "Gemini AI timed out after 60 seconds. Please check your connection and try again."
                )
            }
        } catch (e: CancellationException) {
            _uiState.update { it.copy(streamingReply = null, isThinking = false) }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini streaming failed", e)
            _uiState.update {
                it.copy(
                    streamingReply = null,
                    isThinking = false,
                    errorBanner = e.localizedMessage ?: "Gemini AI request failed."
                )
            }
        }
    }

    private suspend fun executeIntentAction(
        intent: StructuredIntentResult,
        originalPrompt: String
    ) {
        val language = _uiState.value.settings.language
        when (intent.intentType) {
            "STOP_ALL" -> {
                emergencyStopAll()
                val msg = intent.spokenReply.ifBlank { "All automation stopped immediately." }
                recordAssistantActionReply(msg, "EMERGENCY STOP", language, speak = true)
            }

            "START_AUTO_SCROLL" -> {
                val platform = when {
                    intent.targetApp.contains("reel", true) ||
                        intent.targetApp.contains("insta", true) -> VideoPlatform.INSTAGRAM_REELS
                    intent.targetApp.contains("short", true) ||
                        intent.targetApp.contains("youtube", true) -> VideoPlatform.YOUTUBE_SHORTS
                    else -> _uiState.value.settings.targetVideoPlatform
                }
                startAutoScroll(platform, intent.intervalSeconds, launchPlatformApp = true)
            }

            "SCROLL_DOWN" -> {
                val ok = AccessibilityBridge.scrollDown()
                handleAccessibilityResult(
                    ok = ok,
                    category = "TOUCH",
                    actionTitle = "Scroll Down",
                    successMsg = intent.spokenReply.ifBlank { "Scrolled down." }
                )
            }

            "SCROLL_UP" -> {
                val ok = AccessibilityBridge.scrollUp()
                handleAccessibilityResult(
                    ok = ok,
                    category = "TOUCH",
                    actionTitle = "Scroll Up",
                    successMsg = intent.spokenReply.ifBlank { "Scrolled up." }
                )
            }

            "NEXT_VIDEO" -> {
                val ok = AccessibilityBridge.nextVideo()
                if (!ok) {
                    val mediaFeedback = phoneController.sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                    recordAssistantActionReply(mediaFeedback, "MEDIA NEXT", language, speak = true)
                    repository.logAutomation("VIDEO", "Next Video", mediaFeedback, "EXECUTED")
                } else {
                    handleAccessibilityResult(
                        ok = true,
                        category = "VIDEO",
                        actionTitle = "Next Video",
                        successMsg = intent.spokenReply.ifBlank { "Swiped to next video." }
                    )
                }
            }

            "PREV_VIDEO" -> {
                val ok = AccessibilityBridge.previousVideo()
                if (!ok) {
                    val mediaFeedback = phoneController.sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                    recordAssistantActionReply(mediaFeedback, "MEDIA PREV", language, speak = true)
                    repository.logAutomation("VIDEO", "Previous Video", mediaFeedback, "EXECUTED")
                } else {
                    handleAccessibilityResult(
                        ok = true,
                        category = "VIDEO",
                        actionTitle = "Previous Video",
                        successMsg = intent.spokenReply.ifBlank { "Swiped to previous video." }
                    )
                }
            }

            "PLAY_PAUSE" -> {
                val feedback = phoneController.sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                AccessibilityBridge.tapCenter()
                repository.logAutomation("VIDEO", "Play / Pause", feedback, "EXECUTED")
                recordAssistantActionReply(
                    intent.spokenReply.ifBlank { feedback },
                    "MEDIA",
                    language,
                    speak = true
                )
            }

            "VOLUME_UP" -> {
                val msg = phoneController.adjustVolume(AudioManager.ADJUST_RAISE)
                repository.logAutomation("APP", "Volume Up", msg, "EXECUTED")
                recordAssistantActionReply(intent.spokenReply.ifBlank { msg }, "VOLUME", language, speak = true)
            }

            "VOLUME_DOWN" -> {
                val msg = phoneController.adjustVolume(AudioManager.ADJUST_LOWER)
                repository.logAutomation("APP", "Volume Down", msg, "EXECUTED")
                recordAssistantActionReply(intent.spokenReply.ifBlank { msg }, "VOLUME", language, speak = true)
            }

            "VOLUME_MUTE" -> {
                val msg = phoneController.adjustVolume(AudioManager.ADJUST_TOGGLE_MUTE)
                repository.logAutomation("APP", "Volume Mute", msg, "EXECUTED")
                recordAssistantActionReply(intent.spokenReply.ifBlank { msg }, "VOLUME", language, speak = true)
            }

            "OPEN_APP" -> {
                val target = intent.targetApp.ifBlank { originalPrompt }
                val (ok, feedback) = phoneController.launchNamedApp(target)
                repository.logAutomation(
                    category = "APP",
                    actionTitle = "Launch App",
                    details = feedback,
                    status = if (ok) "EXECUTED" else "INFO"
                )
                recordAssistantActionReply(feedback, "LAUNCH", language, speak = true)
            }

            "OPEN_SETTINGS" -> {
                val (_, feedback) = phoneController.openPhoneSettings(intent.targetApp.ifBlank { intent.queryOrText })
                repository.logAutomation("APP", "Open Settings", feedback, "EXECUTED")
                recordAssistantActionReply(feedback, "SETTINGS", language, speak = true)
            }

            "WEB_SEARCH" -> {
                val query = intent.queryOrText.ifBlank { originalPrompt }
                val (_, feedback) = phoneController.searchInternet(query)
                repository.logAutomation("APP", "Web Search", feedback, "EXECUTED")
                recordAssistantActionReply(feedback, "SEARCH", language, speak = true)
            }

            "CLICK_TEXT" -> {
                val label = intent.queryOrText.ifBlank { intent.targetApp }
                val (ok, feedback) = AccessibilityBridge.clickElementByText(label)
                repository.logAutomation(
                    category = "TOUCH",
                    actionTitle = "Click \"$label\"",
                    details = feedback,
                    status = if (ok) "EXECUTED" else "INFO"
                )
                recordAssistantActionReply(feedback, "CLICK", language, speak = true)
            }

            "READ_SCREEN" -> {
                readAndUnderstandActiveScreen()
            }

            // Sensitive actions ALWAYS gate behind explicit user confirmation!
            "TYPE_TEXT" -> {
                requestTypeTextConfirmation(intent.queryOrText.ifBlank { originalPrompt })
            }

            "SEND_MESSAGE" -> {
                requestSendMessageConfirmation(
                    appName = intent.targetApp.ifBlank { "WhatsApp" },
                    recipient = intent.recipient,
                    messageBody = intent.queryOrText.ifBlank { originalPrompt }
                )
            }

            "MAKE_CALL" -> {
                requestCallConfirmation(intent.recipient.ifBlank { intent.queryOrText })
            }

            "UPLOAD_MEDIA" -> {
                _uiState.update {
                    it.copy(
                        pendingUploadPickerRequest = true,
                        statusBanner = "Select a photo or video to review before uploading."
                    )
                }
                repository.logAutomation(
                    category = "SECURITY",
                    actionTitle = "Media Upload Requested",
                    details = "Opening zero-permission Photo Picker for user selection & approval",
                    status = "INFO"
                )
            }

            else -> streamConversationalAnswer(originalPrompt, language)
        }
    }

    private suspend fun handleAccessibilityResult(
        ok: Boolean,
        category: String,
        actionTitle: String,
        successMsg: String
    ) {
        val language = _uiState.value.settings.language
        if (ok) {
            repository.logAutomation(category, actionTitle, successMsg, "EXECUTED")
            recordAssistantActionReply(successMsg, category, language, speak = true)
        } else {
            val needMsg = if (language == AssistantLanguage.HINDI) {
                "इस टच ऑटोमेशन के लिए पहले Jarvis Accessibility Service चालू करें।"
            } else {
                "Enable Jarvis Accessibility Service in Security settings to allow authorized touch gestures."
            }
            repository.logAutomation(category, actionTitle, needMsg, "INFO")
            recordAssistantActionReply(needMsg, "PERMISSION NEEDED", language, speak = true)
            _uiState.update { it.copy(statusBanner = needMsg) }
        }
    }

    fun startAutoScroll(
        platform: VideoPlatform = _uiState.value.settings.targetVideoPlatform,
        intervalSeconds: Int = _uiState.value.settings.autoScrollIntervalSec,
        launchPlatformApp: Boolean = true
    ) {
        viewModelScope.launch {
            val language = _uiState.value.settings.language
            repository.setTargetVideoPlatform(platform)
            repository.setAutoScrollInterval(intervalSeconds)

            if (!AccessibilityBridge.isConnected.value) {
                val msg = if (language == AssistantLanguage.HINDI) {
                    "ऑटो-स्क्रॉल शुरू करने के लिए पहले Security टैब से Jarvis Accessibility Service चालू करें।"
                } else {
                    "Enable Jarvis Accessibility Service first (Security tab) to start automatic video scrolling."
                }
                _uiState.update { it.copy(statusBanner = msg) }
                repository.logAutomation("VIDEO", "Auto-Scroll Blocked", msg, "INFO")
                return@launch
            }

            AccessibilityBridge.startAutoScroll(platform, intervalSeconds)
            if (launchPlatformApp && platform != VideoPlatform.ANY_FEED) {
                phoneController.openVideoPlatform(platform)
            }
            val msg = "Auto-scrolling ${platform.label} every ${intervalSeconds}s. Say \"Stop\" or tap STOP anytime."
            repository.logAutomation("VIDEO", "Auto-Scroll Started", msg, "EXECUTED")
            recordAssistantActionReply(msg, "AUTO-SCROLL", language, speak = true)
        }
    }

    fun stopAutoScroll() {
        viewModelScope.launch {
            AccessibilityBridge.stopAutoScroll()
            val msg = "Video auto-scrolling stopped."
            repository.logAutomation("VIDEO", "Auto-Scroll Stopped", msg, "STOPPED")
            _uiState.update { it.copy(statusBanner = msg) }
        }
    }

    fun performManualGesture(action: String) {
        viewModelScope.launch {
            when (action) {
                "SCROLL_UP" -> handleAccessibilityResult(AccessibilityBridge.scrollUp(), "TOUCH", "Scroll Up", "Scrolled up.")
                "SCROLL_DOWN" -> handleAccessibilityResult(AccessibilityBridge.scrollDown(), "TOUCH", "Scroll Down", "Scrolled down.")
                "NEXT_VIDEO" -> {
                    if (!AccessibilityBridge.nextVideo()) {
                        val msg = phoneController.sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                        _uiState.update { it.copy(statusBanner = msg) }
                        repository.logAutomation("VIDEO", "Next Video (Media Key)", msg, "EXECUTED")
                    } else {
                        repository.logAutomation("VIDEO", "Next Video Swipe", "Swiped to next video", "EXECUTED")
                    }
                }
                "PREV_VIDEO" -> {
                    if (!AccessibilityBridge.previousVideo()) {
                        val msg = phoneController.sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                        _uiState.update { it.copy(statusBanner = msg) }
                        repository.logAutomation("VIDEO", "Previous Video (Media Key)", msg, "EXECUTED")
                    } else {
                        repository.logAutomation("VIDEO", "Previous Video Swipe", "Swiped to previous video", "EXECUTED")
                    }
                }
                "PLAY_PAUSE" -> {
                    val msg = phoneController.sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    _uiState.update { it.copy(statusBanner = msg) }
                    repository.logAutomation("VIDEO", "Play / Pause", msg, "EXECUTED")
                }
                "VOLUME_UP" -> {
                    val msg = phoneController.adjustVolume(AudioManager.ADJUST_RAISE)
                    _uiState.update { it.copy(statusBanner = msg) }
                }
                "VOLUME_DOWN" -> {
                    val msg = phoneController.adjustVolume(AudioManager.ADJUST_LOWER)
                    _uiState.update { it.copy(statusBanner = msg) }
                }
                "VOLUME_MUTE" -> {
                    val msg = phoneController.adjustVolume(AudioManager.ADJUST_TOGGLE_MUTE)
                    _uiState.update { it.copy(statusBanner = msg) }
                }
            }
        }
    }

    fun launchQuickApp(appName: String) {
        viewModelScope.launch {
            val (ok, feedback) = phoneController.launchNamedApp(appName)
            repository.logAutomation("APP", "Open $appName", feedback, if (ok) "EXECUTED" else "INFO")
            _uiState.update { it.copy(statusBanner = feedback) }
        }
    }

    fun runWebSearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            val (ok, feedback) = phoneController.searchInternet(query)
            repository.logAutomation("APP", "Web Search", feedback, if (ok) "EXECUTED" else "INFO")
            _uiState.update { it.copy(statusBanner = feedback) }
        }
    }

    fun clickVisibleButton(label: String) {
        if (label.isBlank()) return
        viewModelScope.launch {
            val (ok, feedback) = AccessibilityBridge.clickElementByText(label)
            repository.logAutomation("TOUCH", "Click \"$label\"", feedback, if (ok) "EXECUTED" else "INFO")
            _uiState.update { it.copy(statusBanner = feedback) }
        }
    }

    fun readAndUnderstandActiveScreen() {
        viewModelScope.launch {
            val language = _uiState.value.settings.language
            val snapshot = AccessibilityBridge.refreshScreenSnapshot()
            if (snapshot.visibleTextLines.isEmpty()) {
                val msg = if (!AccessibilityBridge.isConnected.value) {
                    "Enable Jarvis Accessibility Service to read live screen text, or use Photo OCR in AI Chat to analyze any screenshot."
                } else {
                    "No readable text nodes were detected on the active window yet."
                }
                _uiState.update { it.copy(statusBanner = msg) }
                return@launch
            }

            _uiState.update { it.copy(isThinking = true, voiceState = VoiceState.THINKING, errorBanner = null) }
            try {
                val summary = geminiBrain.summarizeScreenContext(snapshot, language)
                repository.logAutomation(
                    category = "OCR",
                    actionTitle = "Screen Understanding (${snapshot.appDisplayName})",
                    details = summary.take(140),
                    status = "EXECUTED"
                )
                recordAssistantActionReply(summary, "SCREEN VISION", language, speak = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Screen summary failed", e)
                _uiState.update {
                    it.copy(errorBanner = e.localizedMessage ?: "Failed to analyze active screen.")
                }
            } finally {
                _uiState.update { it.copy(isThinking = false) }
            }
        }
    }

    fun analyzeImageForOcr(uri: Uri, customPrompt: String = "") {
        val language = _uiState.value.settings.language
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val userLabel = customPrompt.ifBlank {
                if (language == AssistantLanguage.HINDI) {
                    "इस इमेज/स्क्रीनशॉट से टेक्स्ट (OCR) पढ़ें और समझाएँ"
                } else {
                    "Read screen text (OCR) and explain this image"
                }
            }
            repository.saveMessage(
                role = "user",
                content = userLabel,
                languageCode = language.code,
                actionBadge = "OCR SCAN",
                attachedImageUri = uri.toString()
            )
            _uiState.update { it.copy(isThinking = true, voiceState = VoiceState.THINKING, errorBanner = null) }
            try {
                val bitmap = decodeBitmapFromUri(uri)
                    ?: throw IllegalStateException("Could not decode the selected image.")
                val result = geminiBrain.analyzeImageAndOcr(bitmap, customPrompt, language)
                repository.logAutomation(
                    category = "OCR",
                    actionTitle = "Gemini Vision OCR",
                    details = "Analyzed selected image/screenshot successfully",
                    status = "EXECUTED"
                )
                recordAssistantActionReply(result, "VISION OCR", language, speak = true)
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(errorBanner = "Vision OCR timed out after 60 seconds. Please try again.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision OCR failed", e)
                _uiState.update {
                    it.copy(errorBanner = e.localizedMessage ?: "Image OCR analysis failed.")
                }
            } finally {
                _uiState.update { it.copy(isThinking = false) }
            }
        }
    }

    // Confirmation-gated sensitive action entry points
    fun requestSendMessageConfirmation(appName: String, recipient: String, messageBody: String) {
        if (messageBody.isBlank()) return
        _uiState.update {
            it.copy(
                pendingSensitiveAction = PendingSensitiveAction.SendMessage(
                    appName = appName.ifBlank { "WhatsApp" },
                    recipient = recipient.trim(),
                    messageBody = messageBody.trim()
                )
            )
        }
    }

    fun requestTypeTextConfirmation(text: String) {
        if (text.isBlank()) return
        val activeApp = _uiState.value.screenSnapshot.appDisplayName.ifBlank { "Active App" }
        _uiState.update {
            it.copy(
                pendingSensitiveAction = PendingSensitiveAction.TypeTextOnScreen(
                    textToType = text.trim(),
                    targetContext = activeApp
                )
            )
        }
    }

    fun requestUploadMediaConfirmation(uri: Uri, targetApp: String = "Share Sheet") {
        val label = resolveDisplayName(uri)
        _uiState.update {
            it.copy(
                pendingSensitiveAction = PendingSensitiveAction.UploadMedia(
                    mediaUri = uri,
                    mediaLabel = label,
                    targetApp = targetApp
                )
            )
        }
    }

    fun requestCallConfirmation(phoneOrContact: String) {
        if (phoneOrContact.isBlank()) return
        _uiState.update {
            it.copy(
                pendingSensitiveAction = PendingSensitiveAction.MakeCall(
                    phoneNumberOrContact = phoneOrContact.trim()
                )
            )
        }
    }

    fun requestClearDataConfirmation(clearChat: Boolean, clearLogs: Boolean) {
        val label = when {
            clearChat && clearLogs -> "all chat messages and audit logs"
            clearChat -> "all conversation history"
            else -> "all automation audit logs"
        }
        _uiState.update {
            it.copy(
                pendingSensitiveAction = PendingSensitiveAction.ClearData(
                    scopeLabel = label,
                    clearChat = clearChat,
                    clearLogs = clearLogs
                )
            )
        }
    }

    fun approvePendingAction() {
        val action = _uiState.value.pendingSensitiveAction ?: return
        _uiState.update { it.copy(pendingSensitiveAction = null) }

        viewModelScope.launch {
            val language = _uiState.value.settings.language
            when (action) {
                is PendingSensitiveAction.SendMessage -> {
                    val (_, feedback) = phoneController.executeAuthorizedMessage(
                        action.appName,
                        action.recipient,
                        action.messageBody
                    )
                    repository.logAutomation("SECURITY", "Authorized Message", feedback, "APPROVED")
                    recordAssistantActionReply(feedback, "AUTHORIZED", language, speak = true)
                }

                is PendingSensitiveAction.TypeTextOnScreen -> {
                    val (_, feedback) = AccessibilityBridge.typeTextAuthorized(action.textToType)
                    repository.logAutomation("SECURITY", "Authorized Typing", feedback, "APPROVED")
                    recordAssistantActionReply(feedback, "AUTHORIZED", language, speak = true)
                }

                is PendingSensitiveAction.UploadMedia -> {
                    val (_, feedback) = phoneController.executeAuthorizedMediaShare(
                        action.mediaUri,
                        action.targetApp
                    )
                    repository.logAutomation("SECURITY", "Authorized Upload", feedback, "APPROVED")
                    recordAssistantActionReply(feedback, "AUTHORIZED", language, speak = true)
                }

                is PendingSensitiveAction.MakeCall -> {
                    val (_, feedback) = phoneController.executeAuthorizedDial(action.phoneNumberOrContact)
                    repository.logAutomation("SECURITY", "Authorized Dial", feedback, "APPROVED")
                    recordAssistantActionReply(feedback, "AUTHORIZED", language, speak = true)
                }

                is PendingSensitiveAction.ClearData -> {
                    if (action.clearChat) repository.clearChatHistory()
                    if (action.clearLogs) repository.clearAuditLogs()
                    if (!action.clearLogs) {
                        repository.logAutomation("SECURITY", "Cleared Chat Data", action.scopeLabel, "APPROVED")
                    }
                    _uiState.update { it.copy(statusBanner = "Cleared ${action.scopeLabel}.") }
                }
            }
        }
    }

    fun denyPendingAction() {
        val action = _uiState.value.pendingSensitiveAction ?: return
        _uiState.update {
            it.copy(
                pendingSensitiveAction = null,
                statusBanner = "Action cancelled by user (${action.riskTag})."
            )
        }
        viewModelScope.launch {
            repository.logAutomation("SECURITY", "Blocked: ${action.title}", action.summary, "DENIED")
        }
    }

    fun speakMessage(text: String) {
        voiceEngine.pauseForTts()
        ttsEngine.speak(text, _uiState.value.settings.language)
    }

    fun stopSpeaking() {
        ttsEngine.stop()
    }

    fun emergencyStopAll() {
        activeAiJob?.cancel()
        AccessibilityBridge.emergencyStopAll()
        ttsEngine.stop()
        voiceEngine.stopAll()
        viewModelScope.launch {
            repository.setWakeWordEnabled(false)
            repository.logAutomation(
                category = "SECURITY",
                actionTitle = "EMERGENCY STOP",
                details = "Halted auto-scroll, voice listening, TTS, and pending actions",
                status = "STOPPED"
            )
        }
        _uiState.update {
            it.copy(
                isThinking = false,
                streamingReply = null,
                pendingSensitiveAction = null,
                voiceState = VoiceState.IDLE,
                statusBanner = "EMERGENCY STOP — All automation and voice listeners halted."
            )
        }
    }

    private suspend fun recordAssistantActionReply(
        text: String,
        badge: String,
        language: AssistantLanguage,
        speak: Boolean
    ) {
        repository.saveMessage(
            role = "model",
            content = text,
            languageCode = language.code,
            actionBadge = badge
        )
        _uiState.update { it.copy(statusBanner = text) }
        if (speak) {
            maybeSpeakReply(text, language)
        }
    }

    private fun maybeSpeakReply(text: String, language: AssistantLanguage) {
        if (_uiState.value.settings.autoSpeakReplies) {
            voiceEngine.pauseForTts()
            ttsEngine.speak(text, language)
        }
    }

    private fun looksLikeAutomationRequest(input: String): Boolean {
        val lower = input.lowercase()
        val keywords = listOf(
            "open ", "launch ", "scroll", "swipe", "click", "tap ", "press ",
            "type ", "send ", "message ", "whatsapp", "instagram", "youtube",
            "chrome", "reels", "shorts", "volume", "play", "pause", "next video",
            "previous video", "settings", "call ", "dial ", "upload ", "photo",
            "search ", "read screen", "खोलो", "चलाओ", "स्क्रॉल", "मैसेज", "कॉल", "वॉल्यूम"
        )
        return keywords.any { lower.contains(it) }
    }

    private suspend fun decodeBitmapFromUri(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                }
            } else {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed decoding image URI", e)
            null
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        return try {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            } ?: "Selected Media"
        } catch (_: Exception) {
            "Selected Media"
        }
    }

    override fun onCleared() {
        ttsEngine.shutdown()
        voiceEngine.destroy()
        super.onCleared()
    }

    private data class AccessibilityUiUpdate(
        val connected: Boolean,
        val snapshot: ScreenSnapshot,
        val autoScrolling: Boolean,
        val platform: VideoPlatform,
        val countdown: Int
    )

    private data class VoiceTelemetryUpdate(
        val listening: Boolean,
        val wakeListening: Boolean,
        val level: Float,
        val partial: String,
        val speaking: Boolean
    )
}
