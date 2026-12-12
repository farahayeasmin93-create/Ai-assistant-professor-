package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AssistantLanguage
import com.example.data.AutomationLogEntity
import com.example.ui.components.HudGlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CrimsonOverride
import com.example.ui.theme.EmeraldActive
import com.example.viewmodel.JarvisUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityCenterScreen(
    state: JarvisUiState,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onRequestClearData: (Boolean, Boolean) -> Unit
) {
    var showBuildGuide by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Permission & System Service Hub
            item {
                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Permissions and security",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Permissions & System Authorization",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    PermissionRowItem(
                        icon = Icons.Filled.TouchApp,
                        title = "Android Accessibility Service",
                        subtitle = "Required for Shorts/Reels auto-scroll, screen reading, and authorized clicks/typing.",
                        isGranted = state.isAccessibilityConnected,
                        actionLabel = if (state.isAccessibilityConnected) "Manage" else "Enable",
                        testTag = "perm_accessibility_btn",
                        onAction = onOpenAccessibilitySettings
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    PermissionRowItem(
                        icon = Icons.Filled.Mic,
                        title = "Microphone (RECORD_AUDIO)",
                        subtitle = "Required for voice commands and \"Hey JARVIS\" wake-word detection.",
                        isGranted = state.hasMicPermission,
                        actionLabel = if (state.hasMicPermission) "Granted" else "Grant",
                        testTag = "perm_mic_btn",
                        onAction = onRequestMicPermission
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    PermissionRowItem(
                        icon = Icons.Filled.Notifications,
                        title = "Notifications (Android 13+)",
                        subtitle = "Optional alerts for automation status updates.",
                        isGranted = true,
                        actionLabel = "Configure",
                        testTag = "perm_notif_btn",
                        onAction = onRequestNotificationPermission
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    PermissionRowItem(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "Android Photo Picker",
                        subtitle = "Zero broad storage permissions — picks only photos/videos you explicitly select.",
                        isGranted = true,
                        actionLabel = "Zero-Perm",
                        testTag = "perm_photo_picker_badge",
                        onAction = {}
                    )
                }
            }

            // 2. Assistant Preferences & Security Guardrails
            item {
                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Language, Voice & Safety Guardrails",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Assistant Language",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AssistantLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = state.settings.language == lang,
                                onClick = { onSelectLanguage(lang) },
                                modifier = Modifier.testTag("lang_chip_${lang.code}"),
                                label = { Text(lang.displayName) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    PreferenceToggleRow(
                        title = "Futuristic Dark HUD Mode",
                        subtitle = "Obsidian & Electric Cyan dark interface",
                        checked = state.settings.darkMode,
                        testTag = "toggle_dark_mode",
                        onCheckedChange = onToggleDarkMode
                    )
                    PreferenceToggleRow(
                        title = "Always-Ready \"Hey JARVIS\"",
                        subtitle = "Continuous voice wake listener when app is active",
                        checked = state.settings.wakeWordEnabled,
                        testTag = "toggle_security_wake",
                        onCheckedChange = onToggleWakeWord
                    )
                    PreferenceToggleRow(
                        title = "Natural AI Voice Replies (TTS)",
                        subtitle = "Speak Gemini answers aloud in English or Hindi",
                        checked = state.settings.autoSpeakReplies,
                        testTag = "toggle_auto_speak",
                        onCheckedChange = onToggleAutoSpeak
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, EmeraldActive.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Zero-trust security",
                                    tint = EmeraldActive,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Hard-Enforced Security Guarantees",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EmeraldActive
                                )
                            }
                            Text(
                                text = "• Zero hardcoded API keys — Gemini AI uses Firebase AI Logic + App Check attestation.\n• Explicit user confirmation is mandatory before sending messages, typing text, uploading media, dialing calls, or deleting data.\n• Persistent Crimson STOP button immediately halts all gestures, scrolling, and voice loops.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 3. Release APK Build Instructions Card
            item {
                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Build,
                                contentDescription = "Release APK build guide",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Signed APK & Release Build",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        OutlinedButton(
                            onClick = { showBuildGuide = !showBuildGuide },
                            modifier = Modifier.testTag("toggle_build_guide_btn")
                        ) {
                            Text(if (showBuildGuide) "Hide" else "View Steps")
                        }
                    }

                    if (showBuildGuide) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "1. Export the Android Studio project ZIP or push to GitHub.\n" +
                                "2. Generate a keystore with keytool:\n" +
                                "   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload\n" +
                                "3. Set KEYSTORE_PATH, STORE_PASSWORD, and KEY_PASSWORD environment variables.\n" +
                                "4. Run ./gradlew assembleRelease (APK) or ./gradlew bundleRelease (Play Store AAB).\n" +
                                "5. Register your release SHA-1/SHA-256 fingerprint in Firebase Console for App Check reCAPTCHA.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4. Live Transparent Audit Log Header + Clear Controls
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Automation Audit Log (${state.auditLogs.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onRequestClearData(true, false) },
                            modifier = Modifier.testTag("security_clear_chat_btn")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear chat", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Chat")
                        }
                        OutlinedButton(
                            onClick = { onRequestClearData(false, true) },
                            modifier = Modifier.testTag("security_clear_logs_btn")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear logs", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Logs")
                        }
                    }
                }
            }

            if (state.auditLogs.isEmpty()) {
                item {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = "Clean audit log",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "No automation actions recorded yet. Every voice command, swipe, and confirmation appears here transparently.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(state.auditLogs, key = { it.id }) { log ->
                    AuditLogRow(log = log)
                }
            }
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (isGranted) EmeraldActive else AmberCaution,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                if (isGranted) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Enabled",
                        tint = EmeraldActive,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Button(
            onClick = onAction,
            modifier = Modifier.testTag(testTag),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(actionLabel, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun AuditLogRow(log: AutomationLogEntity) {
    val badgeColor = when (log.status) {
        "APPROVED", "EXECUTED" -> EmeraldActive
        "STOPPED", "DENIED" -> CrimsonOverride
        else -> MaterialTheme.colorScheme.primary
    }
    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp))

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "[$timeStr] ${log.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = log.actionTitle,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = log.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(label = log.status, dotColor = badgeColor)
        }
    }
}
