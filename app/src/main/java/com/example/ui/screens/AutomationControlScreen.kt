package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AssistantLanguage
import com.example.data.VideoPlatform
import com.example.ui.components.HudGlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CrimsonOverride
import com.example.ui.theme.EmeraldActive
import com.example.viewmodel.JarvisUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationControlScreen(
    state: JarvisUiState,
    onSelectPlatform: (VideoPlatform) -> Unit,
    onSelectInterval: (Int) -> Unit,
    onStartAutoScroll: () -> Unit,
    onStopAutoScroll: () -> Unit,
    onManualGesture: (String) -> Unit,
    onLaunchApp: (String) -> Unit,
    onWebSearch: (String) -> Unit,
    onClickButtonLabel: (String) -> Unit,
    onRequestTypeText: (String) -> Unit,
    onRequestSendMessage: (String, String, String) -> Unit,
    onRequestMakeCall: (String) -> Unit,
    onPickMediaForAuthorizedUpload: () -> Unit,
    onReadScreen: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val isHindi = state.settings.language == AssistantLanguage.HINDI
    var clickLabelInput by rememberSaveable { mutableStateOf("") }
    var typeTextInput by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var msgRecipient by rememberSaveable { mutableStateOf("") }
    var msgBody by rememberSaveable { mutableStateOf("") }
    var callTarget by rememberSaveable { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Automatic Video Control (YouTube Shorts & Instagram Reels)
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
                        Text(
                            text = if (isHindi) "ऑटो वीडियो कंट्रोल (Shorts & Reels)" else "Automatic Video Control",
                            style = MaterialTheme.typography.titleLarge
                        )
                        StatusPill(
                            label = if (state.isAutoScrolling) "${state.autoScrollCountdownSec}s" else "IDLE",
                            dotColor = if (state.isAutoScrolling) EmeraldActive else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Target Video Platform",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoPlatform.entries.forEach { platform ->
                            FilterChip(
                                selected = state.settings.targetVideoPlatform == platform,
                                onClick = { onSelectPlatform(platform) },
                                modifier = Modifier.testTag("platform_${platform.id}"),
                                label = { Text(platform.label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Auto-Scroll Interval (Seconds)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 8, 12, 20, 30).forEach { sec ->
                            FilterChip(
                                selected = state.settings.autoScrollIntervalSec == sec,
                                onClick = { onSelectInterval(sec) },
                                modifier = Modifier.testTag("interval_${sec}s"),
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartAutoScroll,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("auto_start_scroll_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Start auto-scroll")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isHindi) "ऑटो स्क्रॉल शुरू" else "Start Auto-Scroll")
                        }
                        Button(
                            onClick = onStopAutoScroll,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("auto_stop_scroll_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrimsonOverride,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = "Stop auto-scroll")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isHindi) "रोकें" else "Stop")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Playback & Swipe D-Pad
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onManualGesture("PREV_VIDEO") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_prev_video")
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous video")
                        }
                        FilledTonalButton(
                            onClick = { onManualGesture("PLAY_PAUSE") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_play_pause")
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = "Play or pause video")
                        }
                        FilledTonalButton(
                            onClick = { onManualGesture("NEXT_VIDEO") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_next_video")
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next video")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onManualGesture("SCROLL_UP") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_scroll_up")
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Scroll up", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Up")
                        }
                        OutlinedButton(
                            onClick = { onManualGesture("SCROLL_DOWN") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_scroll_down")
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Scroll down", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Down")
                        }
                        OutlinedButton(
                            onClick = { onManualGesture("VOLUME_DOWN") },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("btn_vol_down")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Volume down")
                        }
                        OutlinedButton(
                            onClick = { onManualGesture("VOLUME_UP") },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("btn_vol_up")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume up")
                        }
                        OutlinedButton(
                            onClick = { onManualGesture("VOLUME_MUTE") },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("btn_vol_mute")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Mute volume")
                        }
                    }
                }
            }

            // 2. Authorized Touch & Screen Understanding
            item {
                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "टच कंट्रोल और स्क्रीन समझ" else "Authorized Touch Control",
                            style = MaterialTheme.typography.titleLarge
                        )
                        StatusPill(
                            label = if (state.isAccessibilityConnected) "CONNECTED" else "DISABLED",
                            dotColor = if (state.isAccessibilityConnected) EmeraldActive else AmberCaution
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (!state.isAccessibilityConnected) {
                        Button(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("auto_enable_accessibility_btn")
                        ) {
                            Icon(Icons.Filled.TouchApp, contentDescription = "Enable Accessibility Service")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Grant Jarvis Accessibility Service")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    OutlinedButton(
                        onClick = onReadScreen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("auto_read_screen_btn")
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Read screen text")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analyze Active Screen (${state.screenSnapshot.appDisplayName})")
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = clickLabelInput,
                            onValueChange = { clickLabelInput = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_click_target"),
                            label = { Text("Click button by visible text") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        FilledTonalButton(
                            onClick = {
                                onClickButtonLabel(clickLabelInput)
                                clickLabelInput = ""
                            },
                            enabled = clickLabelInput.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("btn_click_target")
                        ) {
                            Icon(Icons.Filled.TouchApp, contentDescription = "Click target")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = typeTextInput,
                            onValueChange = { typeTextInput = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_type_text"),
                            label = { Text("Type text (Confirmation required)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        FilledTonalButton(
                            onClick = {
                                onRequestTypeText(typeTextInput)
                                typeTextInput = ""
                            },
                            enabled = typeTextInput.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("btn_request_type")
                        ) {
                            Icon(Icons.Filled.Keyboard, contentDescription = "Confirm and type")
                        }
                    }
                }
            }

            // 3. Phone Apps, Web Search & Settings
            item {
                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isHindi) "ऐप्स, वेब सर्च और सेटिंग्स" else "Phone Apps, Search & Settings",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("YouTube", "WhatsApp", "Instagram", "Chrome", "Wi-Fi Settings", "Bluetooth Settings", "Display Settings").forEach { app ->
                            FilledTonalButton(
                                onClick = { onLaunchApp(app) },
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("launch_${app.lowercase().replace(" ", "_")}")
                            ) {
                                if (app.contains("Settings")) {
                                    Icon(Icons.Filled.Settings, contentDescription = app, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(app)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_web_search"),
                            label = { Text("Search the internet") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = {
                                onWebSearch(searchQuery)
                                searchQuery = ""
                            },
                            enabled = searchQuery.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("btn_web_search")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "Search web")
                        }
                    }
                }
            }

            // 4. Confirmation-Gated Sensitive Actions (Messages, Calls, Uploads)
            item {
                HudGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = AmberCaution.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "अधिकृत कार्य (पुष्टि आवश्यक)" else "Authorized Sensitive Actions",
                            style = MaterialTheme.typography.titleLarge
                        )
                        StatusPill(label = "CONFIRM GATE", dotColor = AmberCaution)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = msgRecipient,
                        onValueChange = { msgRecipient = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_msg_recipient"),
                        label = { Text("Recipient name or phone (optional for WhatsApp)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = msgBody,
                        onValueChange = { msgBody = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_msg_body"),
                        label = { Text("Message text") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onRequestSendMessage("WhatsApp", msgRecipient, msgBody)
                                msgBody = ""
                            },
                            enabled = msgBody.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_confirm_whatsapp")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send WhatsApp", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("WhatsApp")
                        }
                        OutlinedButton(
                            onClick = {
                                onRequestSendMessage("SMS", msgRecipient, msgBody)
                                msgBody = ""
                            },
                            enabled = msgBody.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_confirm_sms")
                        ) {
                            Text("SMS")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = callTarget,
                            onValueChange = { callTarget = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_call_number"),
                            label = { Text("Phone number to dial") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        FilledTonalButton(
                            onClick = {
                                onRequestMakeCall(callTarget)
                                callTarget = ""
                            },
                            enabled = callTarget.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("btn_confirm_call")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Confirm phone call")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    FilledTonalButton(
                        onClick = onPickMediaForAuthorizedUpload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_authorized_upload")
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = "Upload photo or video with confirmation")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pick Photo / Video for Authorized Upload")
                    }
                }
            }
        }
    }
}
