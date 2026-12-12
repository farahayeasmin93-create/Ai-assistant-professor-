package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AssistantLanguage
import com.example.data.JarvisTab
import com.example.ui.components.EmergencyStopPill
import com.example.ui.components.SensitiveActionConfirmationDialog
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AutomationControlScreen
import com.example.ui.screens.HudDashboardScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.theme.JarvisTheme
import com.example.viewmodel.JarvisViewModel

@Composable
fun JarvisAppRoot(viewModel: JarvisViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh permission & Accessibility Service connection status when returning from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndService()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // BackHandler returns from secondary tabs to Core HUD
    BackHandler(enabled = state.activeTab != JarvisTab.HUD) {
        viewModel.selectTab(JarvisTab.HUD)
    }

    // Runtime permission launchers
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted)
        if (granted) {
            viewModel.startVoiceCommandListening()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshPermissionsAndService()
    }

    // Zero-permission Android Photo Picker for Gemini Vision OCR
    val ocrPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.selectTab(JarvisTab.CHAT)
            viewModel.analyzeImageForOcr(uri)
        }
    }

    // Zero-permission Android Photo Picker for Authorized Media Upload (always confirms before sharing)
    val uploadMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.requestUploadMediaConfirmation(uri)
        }
    }

    LaunchedEffect(state.pendingUploadPickerRequest) {
        if (state.pendingUploadPickerRequest) {
            viewModel.consumeUploadPickerRequest()
            uploadMediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        }
    }

    val triggerMic = {
        if (state.hasMicPermission) {
            viewModel.startVoiceCommandListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val triggerWakeWord: (Boolean) -> Unit = { enable ->
        if (enable && !state.hasMicPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            viewModel.toggleWakeWord(enable)
        }
    }

    JarvisTheme(darkTheme = state.settings.darkMode) {
        val bgGradient = Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                MaterialTheme.colorScheme.background
            )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(bgGradient)
        ) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    JarvisHudTopBar(
                        language = state.settings.language,
                        darkMode = state.settings.darkMode,
                        onToggleLanguage = {
                            val next = if (state.settings.language == AssistantLanguage.ENGLISH) {
                                AssistantLanguage.HINDI
                            } else {
                                AssistantLanguage.ENGLISH
                            }
                            viewModel.setLanguage(next)
                        },
                        onToggleTheme = { viewModel.toggleDarkMode(!state.settings.darkMode) },
                        onEmergencyStop = { viewModel.emergencyStopAll() }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            JarvisTab.entries.forEach { tab ->
                                val selected = state.activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    modifier = Modifier.testTag("nav_${tab.route}"),
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            JarvisTab.entries.forEach { tab ->
                                val selected = state.activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    modifier = Modifier.testTag("rail_${tab.route}"),
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Transparent Error or Status Banner
                        AnimatedVisibility(visible = state.errorBanner != null || state.statusBanner != null) {
                            val isError = state.errorBanner != null
                            val bannerText = state.errorBanner ?: state.statusBanner.orEmpty()
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isError) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = bannerText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isError) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.dismissBanner() },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Dismiss notification",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            when (state.activeTab) {
                                JarvisTab.HUD -> HudDashboardScreen(
                                    state = state,
                                    onMicClick = triggerMic,
                                    onToggleWakeWord = triggerWakeWord,
                                    onStartAutomation = { viewModel.startAutoScroll() },
                                    onStopAutomation = { viewModel.stopAutoScroll() },
                                    onQuickLaunchApp = { viewModel.launchQuickApp(it) },
                                    onQuickGesture = { viewModel.performManualGesture(it) },
                                    onReadScreen = {
                                        viewModel.selectTab(JarvisTab.CHAT)
                                        viewModel.readAndUnderstandActiveScreen()
                                    },
                                    onOpenOcrPicker = {
                                        ocrPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onNavigateTab = { viewModel.selectTab(it) },
                                    onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() }
                                )

                                JarvisTab.CHAT -> AiChatScreen(
                                    state = state,
                                    onSendPrompt = { viewModel.submitUserInput(it, fromVoice = false) },
                                    onMicTap = triggerMic,
                                    onPickImageForOcr = {
                                        ocrPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onSpeakText = { viewModel.speakMessage(it) },
                                    onStopSpeaking = { viewModel.stopSpeaking() },
                                    onRequestClearChat = {
                                        viewModel.requestClearDataConfirmation(clearChat = true, clearLogs = false)
                                    }
                                )

                                JarvisTab.AUTOMATE -> AutomationControlScreen(
                                    state = state,
                                    onSelectPlatform = { viewModel.setTargetVideoPlatform(it) },
                                    onSelectInterval = { viewModel.setAutoScrollInterval(it) },
                                    onStartAutoScroll = { viewModel.startAutoScroll() },
                                    onStopAutoScroll = { viewModel.stopAutoScroll() },
                                    onManualGesture = { viewModel.performManualGesture(it) },
                                    onLaunchApp = { viewModel.launchQuickApp(it) },
                                    onWebSearch = { viewModel.runWebSearch(it) },
                                    onClickButtonLabel = { viewModel.clickVisibleButton(it) },
                                    onRequestTypeText = { viewModel.requestTypeTextConfirmation(it) },
                                    onRequestSendMessage = { app, recipient, body ->
                                        viewModel.requestSendMessageConfirmation(app, recipient, body)
                                    },
                                    onRequestMakeCall = { viewModel.requestCallConfirmation(it) },
                                    onPickMediaForAuthorizedUpload = {
                                        uploadMediaPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    onReadScreen = {
                                        viewModel.selectTab(JarvisTab.CHAT)
                                        viewModel.readAndUnderstandActiveScreen()
                                    },
                                    onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() }
                                )

                                JarvisTab.SECURITY -> SecurityCenterScreen(
                                    state = state,
                                    onRequestMicPermission = {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onRequestNotificationPermission = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                                    onSelectLanguage = { viewModel.setLanguage(it) },
                                    onToggleDarkMode = { viewModel.toggleDarkMode(it) },
                                    onToggleWakeWord = triggerWakeWord,
                                    onToggleAutoSpeak = { viewModel.toggleAutoSpeak(it) },
                                    onRequestClearData = { clearChat, clearLogs ->
                                        viewModel.requestClearDataConfirmation(clearChat, clearLogs)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Explicit Confirmation Modal for EVERY Sensitive Action
            state.pendingSensitiveAction?.let { pending ->
                SensitiveActionConfirmationDialog(
                    action = pending,
                    onApprove = { viewModel.approvePendingAction() },
                    onDeny = { viewModel.denyPendingAction() }
                )
            }
        }
    }
}

@Composable
private fun JarvisHudTopBar(
    language: AssistantLanguage,
    darkMode: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onEmergencyStop: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Jarvis AI core",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "JARVIS AI",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "GEMINI SMART CORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onToggleLanguage,
                    modifier = Modifier.testTag("topbar_language_toggle"),
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = language.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("topbar_theme_toggle")
                ) {
                    Icon(
                        imageVector = if (darkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = "Toggle dark or light theme",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                EmergencyStopPill(onEmergencyStop = onEmergencyStop)
            }
        }
    }
}

private fun tabIcon(tab: JarvisTab, selected: Boolean) = when (tab) {
    JarvisTab.HUD -> if (selected) Icons.Filled.Radar else Icons.Outlined.Radar
    JarvisTab.CHAT -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
    JarvisTab.AUTOMATE -> if (selected) Icons.Filled.TouchApp else Icons.Outlined.TouchApp
    JarvisTab.SECURITY -> if (selected) Icons.Filled.Shield else Icons.Outlined.Shield
}
