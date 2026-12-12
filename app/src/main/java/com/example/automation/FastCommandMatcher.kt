package com.example.automation

import com.example.data.AssistantLanguage
import com.example.data.StructuredIntentResult

object FastCommandMatcher {

    fun matchImmediate(raw: String, language: AssistantLanguage): StructuredIntentResult? {
        val text = raw.trim()
        val lower = text.lowercase()
        if (lower.isEmpty()) return null

        fun reply(en: String, hi: String): String =
            if (language == AssistantLanguage.HINDI) hi else en

        // Emergency stop / stop scrolling
        if (lower in setOf("stop", "stop scrolling", "stop automation", "emergency stop", "ruko", "band karo", "rok do") ||
            lower.contains("stop scroll") ||
            lower.contains("stop automation") ||
            lower.contains("स्क्रॉल बंद") ||
            lower.contains("रोक दो")
        ) {
            return StructuredIntentResult(
                intentType = "STOP_ALL",
                spokenReply = reply(
                    "Emergency stop activated. All automation halted.",
                    "ऑटोमेशन तुरंत रोक दिया गया है।"
                )
            )
        }

        // Auto-scroll Shorts / Reels
        if (lower.contains("auto scroll") || lower.contains("autoscroll") ||
            lower.contains("start automation") || lower.contains("ऑटो स्क्रॉल")
        ) {
            val target = when {
                lower.contains("reel") || lower.contains("instagram") || lower.contains("इंस्टाग्राम") -> "reels"
                lower.contains("short") || lower.contains("youtube") || lower.contains("यूट्यूब") -> "shorts"
                else -> "shorts"
            }
            val sec = Regex("\\b(\\d{1,2})\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 12
            return StructuredIntentResult(
                intentType = "START_AUTO_SCROLL",
                targetApp = target,
                intervalSeconds = sec.coerceIn(4, 60),
                spokenReply = reply(
                    "Starting auto-scroll every $sec seconds.",
                    "हर $sec सेकंड में ऑटो-स्क्रॉल शुरू कर रहा हूँ।"
                )
            )
        }

        // Video & Scroll controls
        if (lower.contains("next video") || lower.contains("next short") || lower.contains("next reel") ||
            lower.contains("agla video") || lower.contains("अगला वीडियो")
        ) {
            return StructuredIntentResult(
                intentType = "NEXT_VIDEO",
                spokenReply = reply("Switching to the next video.", "अगले वीडियो पर जा रहा हूँ।")
            )
        }

        if (lower.contains("previous video") || lower.contains("prev video") || lower.contains("last video") ||
            lower.contains("pichla video") || lower.contains("पिछला वीडियो")
        ) {
            return StructuredIntentResult(
                intentType = "PREV_VIDEO",
                spokenReply = reply("Going back to the previous video.", "पिछले वीडियो पर वापस जा रहा हूँ।")
            )
        }

        if (lower == "scroll down" || lower.contains("scroll down") || lower.contains("नीचे स्क्रॉल") || lower.contains("niche scroll")) {
            return StructuredIntentResult(
                intentType = "SCROLL_DOWN",
                spokenReply = reply("Scrolling down.", "नीचे स्क्रॉल कर रहा हूँ।")
            )
        }

        if (lower == "scroll up" || lower.contains("scroll up") || lower.contains("ऊपर स्क्रॉल") || lower.contains("upar scroll")) {
            return StructuredIntentResult(
                intentType = "SCROLL_UP",
                spokenReply = reply("Scrolling up.", "ऊपर स्क्रॉल कर रहा हूँ।")
            )
        }

        if (lower in setOf("play", "pause", "play video", "pause video", "play pause", "वीडियो चलाओ", "वीडियो रोको")) {
            return StructuredIntentResult(
                intentType = "PLAY_PAUSE",
                spokenReply = reply("Toggling video playback.", "वीडियो प्ले-पॉज़ कर रहा हूँ।")
            )
        }

        // Volume controls
        if (lower.contains("volume up") || lower.contains("increase volume") || lower.contains("louder") ||
            lower.contains("awaz badhao") || lower.contains("आवाज़ बढ़ाओ") || lower.contains("आवाज बढ़ाओ")
        ) {
            return StructuredIntentResult(
                intentType = "VOLUME_UP",
                spokenReply = reply("Increasing volume.", "वॉल्यूम बढ़ा रहा हूँ।")
            )
        }

        if (lower.contains("volume down") || lower.contains("decrease volume") || lower.contains("quieter") ||
            lower.contains("awaz kam") || lower.contains("आवाज़ कम") || lower.contains("आवाज कम")
        ) {
            return StructuredIntentResult(
                intentType = "VOLUME_DOWN",
                spokenReply = reply("Lowering volume.", "वॉल्यूम कम कर रहा हूँ।")
            )
        }

        if (lower == "mute" || lower.contains("mute volume") || lower.contains("म्यूट")) {
            return StructuredIntentResult(
                intentType = "VOLUME_MUTE",
                spokenReply = reply("Toggling mute.", "ऑडियो म्यूट टॉगल कर रहा हूँ।")
            )
        }

        // Read screen
        if (lower.contains("read screen") || lower.contains("what is on my screen") ||
            lower.contains("screen padho") || lower.contains("स्क्रीन पढ़ो")
        ) {
            return StructuredIntentResult(
                intentType = "READ_SCREEN",
                spokenReply = reply("Reading visible screen content.", "स्क्रीन का टेक्स्ट पढ़ रहा हूँ।")
            )
        }

        // Direct open apps
        if (lower.startsWith("open ") || lower.endsWith(" kholo") || lower.endsWith(" खोलो")) {
            val appTarget = lower
                .removePrefix("open ")
                .removeSuffix(" kholo")
                .removeSuffix(" खोलो")
                .trim()
            if (appTarget.isNotBlank() && appTarget.length <= 32) {
                return StructuredIntentResult(
                    intentType = "OPEN_APP",
                    targetApp = appTarget,
                    spokenReply = reply("Opening $appTarget.", "$appTarget खोल रहा हूँ।")
                )
            }
        }

        // Direct web search
        if (lower.startsWith("search ") || lower.startsWith("google ")) {
            val query = text.substringAfter(' ').trim()
            if (query.isNotBlank()) {
                return StructuredIntentResult(
                    intentType = "WEB_SEARCH",
                    queryOrText = query,
                    spokenReply = reply("Searching the internet for $query.", "इंटरनेट पर $query खोज रहा हूँ।")
                )
            }
        }

        return null
    }
}
