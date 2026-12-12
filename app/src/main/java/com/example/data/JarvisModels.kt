package com.example.data

import android.net.Uri

enum class AssistantLanguage(
    val code: String,
    val localeTag: String,
    val shortLabel: String,
    val displayName: String
) {
    ENGLISH("en", "en-US", "EN", "English"),
    HINDI("hi", "hi-IN", "हिंदी", "हिन्दी (Hindi)")
}

enum class VideoPlatform(
    val id: String,
    val label: String,
    val packageName: String,
    val fallbackUrl: String
) {
    YOUTUBE_SHORTS(
        id = "youtube_shorts",
        label = "YouTube Shorts",
        packageName = "com.google.android.youtube",
        fallbackUrl = "https://www.youtube.com/shorts"
    ),
    INSTAGRAM_REELS(
        id = "instagram_reels",
        label = "Instagram Reels",
        packageName = "com.instagram.android",
        fallbackUrl = "https://www.instagram.com/reels/"
    ),
    ANY_FEED(
        id = "any_feed",
        label = "Any Video Feed",
        packageName = "",
        fallbackUrl = ""
    )
}

enum class JarvisTab(val route: String, val label: String) {
    HUD("hud", "Core"),
    CHAT("chat", "AI Chat"),
    AUTOMATE("automate", "Automate"),
    SECURITY("security", "Security")
}

enum class VoiceState {
    IDLE,
    WAKE_LISTENING,
    ACTIVE_LISTENING,
    THINKING,
    SPEAKING
}

data class ScreenSnapshot(
    val activePackage: String = "",
    val appDisplayName: String = "Standby",
    val isVideoFeedDetected: Boolean = false,
    val detectedVideoSummary: String = "",
    val visibleTextLines: List<String> = emptyList(),
    val clickableLabels: List<String> = emptyList(),
    val capturedAtMillis: Long = 0L
)

data class StructuredIntentResult(
    val intentType: String,
    val targetApp: String = "",
    val queryOrText: String = "",
    val recipient: String = "",
    val intervalSeconds: Int = 10,
    val spokenReply: String = ""
)

sealed interface PendingSensitiveAction {
    val title: String
    val summary: String
    val riskTag: String

    data class SendMessage(
        val appName: String,
        val recipient: String,
        val messageBody: String
    ) : PendingSensitiveAction {
        override val title: String = "Confirm Message Dispatch"
        override val summary: String =
            "Prepare and send via $appName${if (recipient.isNotBlank()) " to $recipient" else ""}:\n\"$messageBody\""
        override val riskTag: String = "OUTBOUND MESSAGE"
    }

    data class TypeTextOnScreen(
        val textToType: String,
        val targetContext: String
    ) : PendingSensitiveAction {
        override val title: String = "Confirm Automated Typing"
        override val summary: String =
            "Insert text into the active input field ($targetContext):\n\"$textToType\""
        override val riskTag: String = "ACCESSIBILITY INPUT"
    }

    data class UploadMedia(
        val mediaUri: Uri,
        val mediaLabel: String,
        val targetApp: String
    ) : PendingSensitiveAction {
        override val title: String = "Confirm Media Upload / Share"
        override val summary: String =
            "Share selected media ($mediaLabel) using $targetApp. You retain final control in the destination app."
        override val riskTag: String = "FILE UPLOAD"
    }

    data class MakeCall(
        val phoneNumberOrContact: String
    ) : PendingSensitiveAction {
        override val title: String = "Confirm Phone Call"
        override val summary: String =
            "Open the system dialer with \"$phoneNumberOrContact\" ready to place a call."
        override val riskTag: String = "VOICE CALL"
    }

    data class ClearData(
        val scopeLabel: String,
        val clearChat: Boolean,
        val clearLogs: Boolean
    ) : PendingSensitiveAction {
        override val title: String = "Confirm Data Deletion"
        override val summary: String =
            "Permanently erase $scopeLabel from this device. This cannot be undone."
        override val riskTag: String = "DATA DELETION"
    }
}
