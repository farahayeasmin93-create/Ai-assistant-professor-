package com.example.automation

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.KeyEvent
import com.example.accessibility.JarvisAccessibilityService
import com.example.data.VideoPlatform

class PhoneAutomationController(private val context: Context) {

    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun isAccessibilityEnabledInSettings(): Boolean {
        val expectedComponent = ComponentName(context, JarvisAccessibilityService::class.java)
            .flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val item = splitter.next()
            if (item.equals(expectedComponent, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    fun openVideoPlatform(platform: VideoPlatform): Pair<Boolean, String> {
        return when (platform) {
            VideoPlatform.YOUTUBE_SHORTS -> launchAppOrFallback(
                packageName = "com.google.android.youtube",
                fallbackUrl = "https://www.youtube.com/shorts",
                label = "YouTube Shorts"
            )
            VideoPlatform.INSTAGRAM_REELS -> launchAppOrFallback(
                packageName = "com.instagram.android",
                fallbackUrl = "https://www.instagram.com/reels/",
                label = "Instagram Reels"
            )
            VideoPlatform.ANY_FEED -> true to "Ready to auto-scroll your active video feed."
        }
    }

    fun launchNamedApp(rawName: String): Pair<Boolean, String> {
        val key = rawName.trim().lowercase()
        return when {
            key.contains("shorts") -> openVideoPlatform(VideoPlatform.YOUTUBE_SHORTS)
            key.contains("reels") -> openVideoPlatform(VideoPlatform.INSTAGRAM_REELS)
            key.contains("youtube") || key.contains("यूट्यूब") -> launchAppOrFallback(
                "com.google.android.youtube",
                "https://www.youtube.com",
                "YouTube"
            )
            key.contains("whatsapp") || key.contains("व्हाट्सएप") -> launchAppOrFallback(
                "com.whatsapp",
                "https://web.whatsapp.com",
                "WhatsApp"
            )
            key.contains("instagram") || key.contains("insta") || key.contains("इंस्टाग्राम") ->
                launchAppOrFallback(
                    "com.instagram.android",
                    "https://www.instagram.com",
                    "Instagram"
                )
            key.contains("chrome") || key.contains("browser") || key.contains("क्रोम") ->
                launchAppOrFallback(
                    "com.android.chrome",
                    "https://www.google.com",
                    "Chrome"
                )
            key.contains("setting") || key.contains("सेटिंग") -> openPhoneSettings(key)
            else -> launchInstalledAppByLabel(rawName)
        }
    }

    fun openPhoneSettings(topic: String = ""): Pair<Boolean, String> {
        val lower = topic.lowercase()
        val action = when {
            lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("internet") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Settings.Panel.ACTION_INTERNET_CONNECTIVITY
                } else {
                    Settings.ACTION_WIFI_SETTINGS
                }
            }
            lower.contains("bluetooth") -> Settings.ACTION_BLUETOOTH_SETTINGS
            lower.contains("display") || lower.contains("brightness") ->
                Settings.ACTION_DISPLAY_SETTINGS
            lower.contains("sound") || lower.contains("volume") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Settings.Panel.ACTION_VOLUME
                } else {
                    Settings.ACTION_SOUND_SETTINGS
                }
            }
            lower.contains("accessibility") -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val opened = startActivitySafely(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return if (opened) {
            true to "Opened Android Settings."
        } else {
            false to "Unable to open the requested settings panel."
        }
    }

    fun searchInternet(query: String): Pair<Boolean, String> {
        val clean = query.trim()
        if (clean.isEmpty()) return false to "Please provide a search query."
        val url = "https://www.google.com/search?q=${Uri.encode(clean)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startActivitySafely(intent)) {
            true to "Searching the web for \"$clean\"."
        } else {
            false to "No web browser available to search \"$clean\"."
        }
    }

    fun adjustVolume(direction: Int): String {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
        return when (direction) {
            AudioManager.ADJUST_RAISE -> "Media volume increased."
            AudioManager.ADJUST_LOWER -> "Media volume decreased."
            AudioManager.ADJUST_TOGGLE_MUTE -> "Toggled media mute."
            else -> "Adjusted media volume."
        }
    }

    fun sendMediaKey(keyCode: Int): String {
        val eventTime = SystemClock.uptimeMillis()
        val down = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
        val up = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0)
        audioManager.dispatchMediaKeyEvent(down)
        audioManager.dispatchMediaKeyEvent(up)
        return when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "Toggled media play/pause."
            KeyEvent.KEYCODE_MEDIA_NEXT -> "Skipped to next track/video."
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "Returned to previous track/video."
            else -> "Sent media control event."
        }
    }

    fun executeAuthorizedMessage(appName: String, recipient: String, message: String): Pair<Boolean, String> {
        val lower = appName.lowercase()
        val intent = if (lower.contains("whatsapp")) {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            val smsUri = Uri.parse("smsto:${Uri.encode(recipient)}")
            Intent(Intent.ACTION_SENDTO, smsUri).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        if (startActivitySafely(intent)) {
            return true to "Opened $appName composer with your authorized message."
        }

        val shareIntent = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            },
            "Send authorized message"
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (startActivitySafely(shareIntent)) {
            true to "Opened Android share sheet with your authorized message."
        } else {
            false to "No messaging app found to send the message."
        }
    }

    fun executeAuthorizedDial(phoneOrContact: String): Pair<Boolean, String> {
        val cleaned = phoneOrContact.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        val dialUri = Uri.parse("tel:$cleaned")
        val intent = Intent(Intent.ACTION_DIAL, dialUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startActivitySafely(intent)) {
            true to "Opened phone dialer for \"$phoneOrContact\"."
        } else {
            false to "No phone dialer app available on this device."
        }
    }

    fun executeAuthorizedMediaShare(uri: Uri, targetApp: String): Pair<Boolean, String> {
        val mime = context.contentResolver.getType(uri) ?: "image/*"
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            when {
                targetApp.contains("whatsapp", ignoreCase = true) -> setPackage("com.whatsapp")
                targetApp.contains("instagram", ignoreCase = true) -> setPackage("com.instagram.android")
                targetApp.contains("youtube", ignoreCase = true) -> setPackage("com.google.android.youtube")
            }
        }
        if (startActivitySafely(baseIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) {
            return true to "Opened $targetApp with your authorized media upload."
        }
        val chooser = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            "Upload / Share Authorized Media"
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (startActivitySafely(chooser)) {
            true to "Opened Android share sheet for your authorized media upload."
        } else {
            false to "No compatible app found to receive the selected media."
        }
    }

    private fun launchAppOrFallback(
        packageName: String,
        fallbackUrl: String,
        label: String
    ): Pair<Boolean, String> {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (startActivitySafely(launchIntent)) {
                return true to "Launched $label."
            }
        }
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startActivitySafely(webIntent)) {
            true to "$label app not installed; opened $label in browser."
        } else {
            false to "Could not open $label on this device."
        }
    }

    private fun launchInstalledAppByLabel(query: String): Pair<Boolean, String> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val match = apps.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(pm).toString()
            label.contains(query, ignoreCase = true)
        }
        if (match != null) {
            val pkg = match.activityInfo.packageName
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (startActivitySafely(launchIntent)) {
                    return true to "Opened ${match.loadLabel(pm)}."
                }
            }
        }
        return false to "Could not find an installed app matching \"$query\"."
    }

    private fun startActivitySafely(intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
