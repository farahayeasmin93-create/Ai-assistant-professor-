package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.JarvisTab
import com.example.data.VoiceState
import com.example.ui.components.HudGlassCard
import com.example.ui.components.JarvisCoreOrb
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CrimsonOverride
import com.example.ui.theme.EmeraldActive
import com.example.viewmodel.JarvisUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HudDashboardScreen(
    state: JarvisUiState,
    onMicClick: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onStartAutomation: () -> Unit,
    onStopAutomation: () -> Unit,
    onQuickLaunchApp: (String) -> Unit,
    onQuickGesture: (String) -> Unit,
    onReadScreen: () -> Unit,
    onOpenOcrPicker: () -> Unit,
    onNavigateTab: (JarvisTab) -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val isHindi = state.settings.language == AssistantLanguage.HINDI
    val statusLabel = when {
        state.isAutoScrolling -> "AUTO-SCROLL • ${state.autoScrollCountdownSec}s"
        state.voiceState == VoiceState.ACTIVE_LISTENING -> stringResource(id = R.string.status_listening)
        state.voiceState == VoiceState.THINKING -> stringResource(id = R.string.status_thinking)
        state.voiceState == VoiceState.SPEAKING -> stringResource(id = R.string.status_speaking)
        state.voiceState == VoiceState.WAKE_LISTENING -> stringResource(id = R.string.status_wake_ready)
        else -> stringResource(id = R.string.status_ready)
    }
    val statusColor = when {
        state.isAutoScrolling -> EmeraldActive
        state.voiceState == VoiceState.ACTIVE_LISTENING -> MaterialTheme.colorScheme.primary
        state.voiceState == VoiceState.SPEAKING -> EmeraldActive
        state.voiceState == VoiceState.THINKING -> MaterialTheme.colorScheme.secondary
        state.voiceState == VoiceState.WAKE_LISTENING -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Centerpiece Holographic Voice Core
            item {
                HudGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = statusColor.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(label = statusLabel, dotColor = statusColor)
                        StatusPill(
                            label = if (state.isAccessibilityConnected) "TOUCH ARMED" else "TOUCH OFF",
                            dotColor = if (state.isAccessibilityConnected) EmeraldActive else AmberCaution
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        JarvisCoreOrb(
                            voiceState = state.voiceState,
                            audioLevel = state.audioLevel,
                            isAutoScrolling = state.isAutoScrolling,
                            onMicTap = onMicClick
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = when {
                            state.partialTranscript.isNotBlank() -> "\"${state.partialTranscript}\""
                            state.voiceState == VoiceState.ACTIVE_LISTENING ->
                                if (isHindi) "सुन रहा हूँ… बोलिए!" else "Listening for your voice command…"
                            state.voiceState == VoiceState.WAKE_LISTENING ->
                                if (isHindi) "\"Hey JARVIS\" या \"हे जार्विस\" बोलें" else "Say \"Hey JARVIS\" anytime"
                            else ->
                                if (isHindi) "माइक टैप करें या \"Hey JARVIS\" चालू करें" else "Tap the core to speak or arm \"Hey JARVIS\""
                        },
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onMicClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hud_speak_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Speak to Jarvis",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isHindi) "बोलें" else "Speak Now")
                        }

                        FilledTonalButton(
                            onClick = { onNavigateTab(JarvisTab.CHAT) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hud_open_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = "Open AI Chat",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isHindi) "AI चैट" else "AI Chat")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Hearing,
                                    contentDescription = "Wake word detection",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = if (isHindi) "वेक वर्ड: \"Hey JARVIS\"" else "Always-Ready: \"Hey JARVIS\"",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (isHindi) "आवाज़ से तुरंत सक्रिय करें" else "Hands-free bilingual wake listener",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = state.settings.wakeWordEnabled,
                                onCheckedChange = onToggleWakeWord,
                                modifier = Modifier.testTag("wake_word_switch")
                            )
                        }
                    }
                }
            }

            // 2. Start / Stop Automation Control Cockpit
            item {
                HudGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (state.isAutoScrolling) {
                        EmeraldActive.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "ऑटोमैटिक वीडियो कंट्रोल" else "Automatic Video Control",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${state.settings.targetVideoPlatform.label} • every ${state.settings.autoScrollIntervalSec}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!state.isAccessibilityConnected) {
                            OutlinedButton(
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier.testTag("hud_enable_accessibility_button")
                            ) {
                                Text("Enable Service")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartAutomation,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_automation_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(id = R.string.start_automation),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "ऑटो शुरू करें" else "Start Automation",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = onStopAutomation,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("stop_automation_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrimsonOverride.copy(alpha = 0.9f),
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = stringResource(id = R.string.stop_automation),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "बंद करें" else "Stop Automation",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 3. Quick Phone Launchers & Media Deck
            item {
                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isHindi) "क्विक फोन ऑटोमेशन" else "Quick Phone Automation",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        QuickHudChip("YouTube Shorts", Icons.Filled.SmartDisplay, "quick_youtube") {
                            onQuickLaunchApp("shorts")
                        }
                        QuickHudChip("Instagram Reels", Icons.Filled.PlayCircle, "quick_instagram") {
                            onQuickLaunchApp("reels")
                        }
                        QuickHudChip("WhatsApp", Icons.Filled.OpenInNew, "quick_whatsapp") {
                            onQuickLaunchApp("whatsapp")
                        }
                        QuickHudChip("Chrome", Icons.Filled.OpenInNew, "quick_chrome") {
                            onQuickLaunchApp("chrome")
                        }
                        QuickHudChip("Settings", Icons.Filled.Settings, "quick_settings") {
                            onQuickLaunchApp("settings")
                        }
                        QuickHudChip("Play / Pause", Icons.Filled.PlayArrow, "quick_play_pause") {
                            onQuickGesture("PLAY_PAUSE")
                        }
                        QuickHudChip("Vol +", Icons.AutoMirrored.Filled.VolumeUp, "quick_vol_up") {
                            onQuickGesture("VOLUME_UP")
                        }
                        QuickHudChip("Vol -", Icons.AutoMirrored.Filled.VolumeDown, "quick_vol_down") {
                            onQuickGesture("VOLUME_DOWN")
                        }
                    }
                }
            }

            // 4. Screen Understanding & OCR Card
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
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = "Screen understanding",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isHindi) "स्क्रीन समझ और OCR" else "Screen Understanding & OCR",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = state.screenSnapshot.appDisplayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = state.screenSnapshot.detectedVideoSummary.ifBlank {
                            state.screenSnapshot.visibleTextLines.take(3).joinToString(" • ")
                                .ifBlank {
                                    if (isHindi) {
                                        "लाइव स्क्रीन पढ़ने के लिए Accessibility चालू करें या किसी भी स्क्रीनशॉट का Gemini OCR करें।"
                                    } else {
                                        "Enable Accessibility for live screen reading, or scan any screenshot/photo using Gemini Vision OCR."
                                    }
                                }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onReadScreen,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hud_read_screen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = "Read live screen",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isHindi) "स्क्रीन पढ़ें" else "Read Screen")
                        }

                        OutlinedButton(
                            onClick = onOpenOcrPicker,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hud_photo_ocr_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DocumentScanner,
                                contentDescription = "Scan image OCR",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isHindi) "फोटो OCR" else "Photo OCR")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickHudChip(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        },
        shape = RoundedCornerShape(12.dp)
    )
}
