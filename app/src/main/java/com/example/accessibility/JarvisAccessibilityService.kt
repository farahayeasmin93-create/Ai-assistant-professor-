package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.ScreenSnapshot
import com.example.data.VideoPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "JarvisAccessibility"

class JarvisAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var autoScrollJob: Job? = null
    private var lastSnapshotTimeMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityBridge.attach(this)
        captureCurrentScreenSnapshot()
        Log.d(TAG, "JarvisAccessibilityService connected.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val now = System.currentTimeMillis()
        if (now - lastSnapshotTimeMs < 350L) return
        lastSnapshotTimeMs = now
        captureCurrentScreenSnapshot()
    }

    override fun onInterrupt() {
        stopAutoScrollLoop()
        Log.w(TAG, "JarvisAccessibilityService interrupted.")
    }

    override fun onDestroy() {
        stopAutoScrollLoop()
        serviceScope.cancel()
        AccessibilityBridge.detach()
        super.onDestroy()
    }

    fun captureCurrentScreenSnapshot(): ScreenSnapshot {
        val root = rootInActiveWindow ?: return AccessibilityBridge.screenSnapshot.value
        val pkg = root.packageName?.toString().orEmpty()
        val visibleTexts = LinkedHashSet<String>()
        val clickableLabels = LinkedHashSet<String>()

        traverseNodes(root, visibleTexts, clickableLabels, maxNodes = 120)

        val appName = friendlyAppName(pkg)
        val isVideoFeed = pkg == "com.google.android.youtube" ||
            pkg == "com.instagram.android" ||
            visibleTexts.any { line ->
                line.contains("Shorts", ignoreCase = true) ||
                    line.contains("Reels", ignoreCase = true)
            }

        val videoSummary = if (isVideoFeed) {
            visibleTexts
                .filter { it.length in 6..120 }
                .take(3)
                .joinToString(" • ")
                .ifBlank { "Active $appName video feed detected" }
        } else {
            ""
        }

        val snapshot = ScreenSnapshot(
            activePackage = pkg,
            appDisplayName = appName,
            isVideoFeedDetected = isVideoFeed,
            detectedVideoSummary = videoSummary,
            visibleTextLines = visibleTexts.toList(),
            clickableLabels = clickableLabels.toList(),
            capturedAtMillis = System.currentTimeMillis()
        )
        AccessibilityBridge.updateSnapshot(snapshot)
        return snapshot
    }

    fun performSwipeUp(isShortFeed: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels * 0.52f
        val startY = metrics.heightPixels * if (isShortFeed) 0.78f else 0.72f
        val endY = metrics.heightPixels * if (isShortFeed) 0.22f else 0.30f
        val duration = if (isShortFeed) 280L else 360L
        return dispatchLinearGesture(centerX, startY, centerX, endY, duration, "Swiped up / Next")
    }

    fun performSwipeDown(isShortFeed: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels * 0.52f
        val startY = metrics.heightPixels * if (isShortFeed) 0.26f else 0.30f
        val endY = metrics.heightPixels * if (isShortFeed) 0.78f else 0.72f
        val duration = if (isShortFeed) 280L else 360L
        return dispatchLinearGesture(centerX, startY, centerX, endY, duration, "Swiped down / Previous")
    }

    fun performCenterTap(): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val y = metrics.heightPixels * 0.5f
        return dispatchTapGesture(x, y, "Tapped center of screen")
    }

    fun clickNodeMatching(query: String): Pair<Boolean, String> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return false to "Please specify a button or text label to click."
        val root = rootInActiveWindow ?: return false to "No active screen window available."

        val matched = findFirstMatchingNode(root, cleanQuery)
            ?: return false to "Could not find \"$cleanQuery\" on the current screen."

        var clickableNode: AccessibilityNodeInfo? = matched
        while (clickableNode != null && !clickableNode.isClickable) {
            clickableNode = clickableNode.parent
        }

        if (clickableNode != null && clickableNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            AccessibilityBridge.updateGestureStatus("Clicked \"$cleanQuery\"")
            return true to "Clicked \"$cleanQuery\" successfully."
        }

        val bounds = Rect()
        matched.getBoundsInScreen(bounds)
        if (!bounds.isEmpty) {
            val tapped = dispatchTapGesture(
                bounds.exactCenterX(),
                bounds.exactCenterY(),
                "Tapped \"$cleanQuery\""
            )
            return if (tapped) {
                true to "Tapped \"$cleanQuery\" at (${bounds.centerX()}, ${bounds.centerY()})."
            } else {
                false to "Tap gesture on \"$cleanQuery\" was rejected by the system."
            }
        }
        return false to "Found \"$cleanQuery\", but it is not clickable."
    }

    fun setTextOnFocusedInput(text: String): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return false to "No active screen window available."
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findFirstEditableNode(root)
            ?: return false to "No editable text input field is currently focused on screen."

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) {
            AccessibilityBridge.updateGestureStatus("Typed authorized text into input field")
            true to "Typed authorized text into active field."
        } else {
            false to "The active app rejected automated text entry."
        }
    }

    fun startAutoScrollLoop(platform: VideoPlatform, intervalSeconds: Int) {
        stopAutoScrollLoop()
        val safeInterval = intervalSeconds.coerceIn(4, 60)
        AccessibilityBridge.updateAutoScrollState(
            active = true,
            platform = platform,
            countdownSec = safeInterval
        )
        AccessibilityBridge.updateGestureStatus("Auto-scroll armed for ${platform.label} (${safeInterval}s)")

        autoScrollJob = serviceScope.launch {
            while (isActive) {
                for (remaining in safeInterval downTo 1) {
                    AccessibilityBridge.updateAutoScrollState(
                        active = true,
                        platform = platform,
                        countdownSec = remaining
                    )
                    delay(1_000L)
                }
                val currentPkg = rootInActiveWindow?.packageName?.toString().orEmpty()
                val shouldSwipe = when (platform) {
                    VideoPlatform.ANY_FEED -> currentPkg != packageName
                    VideoPlatform.YOUTUBE_SHORTS ->
                        currentPkg == VideoPlatform.YOUTUBE_SHORTS.packageName ||
                            currentPkg != packageName
                    VideoPlatform.INSTAGRAM_REELS ->
                        currentPkg == VideoPlatform.INSTAGRAM_REELS.packageName ||
                            currentPkg != packageName
                }
                if (shouldSwipe) {
                    performSwipeUp(isShortFeed = true)
                    delay(450L)
                    captureCurrentScreenSnapshot()
                } else {
                    AccessibilityBridge.updateGestureStatus(
                        "Waiting for ${platform.label} to be in foreground..."
                    )
                }
            }
        }
    }

    fun stopAutoScrollLoop() {
        autoScrollJob?.cancel()
        autoScrollJob = null
        AccessibilityBridge.updateAutoScrollState(active = false, countdownSec = 0)
    }

    private fun dispatchLinearGesture(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long,
        label: String
    ): Boolean {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val accepted = dispatchGesture(gesture, null, null)
        if (accepted) {
            AccessibilityBridge.updateGestureStatus(label)
        }
        return accepted
    }

    private fun dispatchTapGesture(x: Float, y: Float, label: String): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 80L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val accepted = dispatchGesture(gesture, null, null)
        if (accepted) {
            AccessibilityBridge.updateGestureStatus(label)
        }
        return accepted
    }

    private fun traverseNodes(
        root: AccessibilityNodeInfo,
        texts: LinkedHashSet<String>,
        clickableLabels: LinkedHashSet<String>,
        maxNodes: Int
    ) {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val label = text.ifBlank { desc }

            if (label.isNotBlank() && label.length <= 160) {
                texts.add(label)
                if (node.isClickable && label.length <= 48) {
                    clickableLabels.add(label)
                }
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                queue.add(child)
            }
        }
    }

    private fun findFirstMatchingNode(
        root: AccessibilityNodeInfo,
        query: String
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 160) {
            val node = queue.removeFirst()
            visited++
            val text = node.text?.toString().orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            if (text.contains(query, ignoreCase = true) || desc.contains(query, ignoreCase = true)) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun findFirstEditableNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 160) {
            val node = queue.removeFirst()
            visited++
            if (node.isEditable) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun friendlyAppName(packageName: String): String {
        return when (packageName) {
            "com.google.android.youtube" -> "YouTube"
            "com.instagram.android" -> "Instagram"
            "com.whatsapp" -> "WhatsApp"
            "com.android.chrome" -> "Chrome"
            "com.android.settings" -> "Settings"
            this.packageName -> "Jarvis AI"
            "" -> "Standby"
            else -> packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }
}
