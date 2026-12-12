package com.example.accessibility

import com.example.data.ScreenSnapshot
import com.example.data.VideoPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

object AccessibilityBridge {

    private var serviceRef: WeakReference<JarvisAccessibilityService>? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _screenSnapshot = MutableStateFlow(ScreenSnapshot())
    val screenSnapshot: StateFlow<ScreenSnapshot> = _screenSnapshot.asStateFlow()

    private val _isAutoScrolling = MutableStateFlow(false)
    val isAutoScrolling: StateFlow<Boolean> = _isAutoScrolling.asStateFlow()

    private val _autoScrollPlatform = MutableStateFlow(VideoPlatform.YOUTUBE_SHORTS)
    val autoScrollPlatform: StateFlow<VideoPlatform> = _autoScrollPlatform.asStateFlow()

    private val _autoScrollCountdownSec = MutableStateFlow(0)
    val autoScrollCountdownSec: StateFlow<Int> = _autoScrollCountdownSec.asStateFlow()

    private val _lastGestureStatus = MutableStateFlow("")
    val lastGestureStatus: StateFlow<String> = _lastGestureStatus.asStateFlow()

    internal fun attach(service: JarvisAccessibilityService) {
        serviceRef = WeakReference(service)
        _isConnected.value = true
    }

    internal fun detach() {
        serviceRef = null
        _isConnected.value = false
        _isAutoScrolling.value = false
        _autoScrollCountdownSec.value = 0
    }

    internal fun updateSnapshot(snapshot: ScreenSnapshot) {
        _screenSnapshot.value = snapshot
    }

    internal fun updateAutoScrollState(
        active: Boolean,
        platform: VideoPlatform = _autoScrollPlatform.value,
        countdownSec: Int = 0
    ) {
        _isAutoScrolling.value = active
        _autoScrollPlatform.value = platform
        _autoScrollCountdownSec.value = countdownSec
    }

    internal fun updateGestureStatus(status: String) {
        _lastGestureStatus.value = status
    }

    fun refreshScreenSnapshot(): ScreenSnapshot {
        val service = serviceRef?.get()
        return service?.captureCurrentScreenSnapshot() ?: _screenSnapshot.value
    }

    fun scrollDown(): Boolean = serviceRef?.get()?.performSwipeUp(isShortFeed = false) ?: false

    fun scrollUp(): Boolean = serviceRef?.get()?.performSwipeDown(isShortFeed = false) ?: false

    fun nextVideo(): Boolean = serviceRef?.get()?.performSwipeUp(isShortFeed = true) ?: false

    fun previousVideo(): Boolean = serviceRef?.get()?.performSwipeDown(isShortFeed = true) ?: false

    fun tapCenter(): Boolean = serviceRef?.get()?.performCenterTap() ?: false

    fun clickElementByText(query: String): Pair<Boolean, String> {
        val service = serviceRef?.get()
            ?: return false to "Accessibility Service is not enabled."
        return service.clickNodeMatching(query)
    }

    fun typeTextAuthorized(text: String): Pair<Boolean, String> {
        val service = serviceRef?.get()
            ?: return false to "Accessibility Service is not enabled."
        return service.setTextOnFocusedInput(text)
    }

    fun startAutoScroll(platform: VideoPlatform, intervalSeconds: Int): Boolean {
        val service = serviceRef?.get() ?: return false
        service.startAutoScrollLoop(platform, intervalSeconds)
        return true
    }

    fun stopAutoScroll() {
        serviceRef?.get()?.stopAutoScrollLoop()
        _isAutoScrolling.value = false
        _autoScrollCountdownSec.value = 0
    }

    fun emergencyStopAll() {
        stopAutoScroll()
        _lastGestureStatus.value = "Emergency stop executed. All touch automation halted."
    }
}
