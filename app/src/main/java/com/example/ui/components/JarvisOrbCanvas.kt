package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PendingSensitiveAction
import com.example.data.VoiceState
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CrimsonOverride
import com.example.ui.theme.EmeraldActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisCoreOrb(
    voiceState: VoiceState,
    audioLevel: Float,
    isAutoScrolling: Boolean,
    onMicTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val activeColor = when {
        voiceState == VoiceState.ACTIVE_LISTENING -> primary
        voiceState == VoiceState.SPEAKING -> tertiary
        voiceState == VoiceState.THINKING -> secondary
        isAutoScrolling -> EmeraldActive
        voiceState == VoiceState.WAKE_LISTENING -> primary.copy(alpha = 0.85f)
        else -> primary.copy(alpha = 0.65f)
    }

    val infinite = rememberInfiniteTransition(label = "jarvis_orb_transition")
    val outerRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (voiceState == VoiceState.THINKING) 2600 else 11000,
                easing = LinearEasing
            )
        ),
        label = "outer_rotation"
    )
    val counterRotation by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7500, easing = LinearEasing)
        ),
        label = "counter_rotation"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val smoothAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 260f),
        label = "audio_level"
    )

    Box(
        modifier = modifier.size(244.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f

            // Ambient radial energy aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColor.copy(alpha = 0.24f + smoothAudio * 0.22f),
                        activeColor.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * (0.95f + smoothAudio * 0.08f)
                ),
                radius = maxRadius,
                center = center
            )

            // Outer telemetry segmented arcs
            val outerR = maxRadius * 0.90f
            val outerTopLeft = Offset(center.x - outerR, center.y - outerR)
            val outerSize = Size(outerR * 2f, outerR * 2f)
            for (i in 0 until 3) {
                drawArc(
                    color = activeColor.copy(alpha = 0.72f),
                    startAngle = outerRotation + i * 120f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Counter-rotating dashed inner telemetry ring
            val midR = maxRadius * (0.76f + smoothAudio * 0.05f) * breathe
            val midTopLeft = Offset(center.x - midR, center.y - midR)
            val midSize = Size(midR * 2f, midR * 2f)
            for (i in 0 until 6) {
                drawArc(
                    color = secondary.copy(alpha = 0.55f),
                    startAngle = counterRotation + i * 60f,
                    sweepAngle = 32f,
                    useCenter = false,
                    topLeft = midTopLeft,
                    size = midSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Reactive voice spectrum ticks around perimeter
            val tickCount = 36
            val tickInner = maxRadius * 0.65f
            for (i in 0 until tickCount) {
                val angleRad = (i * (360f / tickCount) + outerRotation * 0.25f) * PI / 180.0
                val waveBoost = if (voiceState == VoiceState.ACTIVE_LISTENING || voiceState == VoiceState.SPEAKING) {
                    val harmonic = (sin(i * 0.9 + outerRotation * 0.12) * 0.5 + 0.5).toFloat()
                    (0.04f + smoothAudio * 0.13f * harmonic) * maxRadius
                } else {
                    0.025f * maxRadius
                }
                val start = Offset(
                    center.x + (tickInner * cos(angleRad)).toFloat(),
                    center.y + (tickInner * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    center.x + ((tickInner + waveBoost) * cos(angleRad)).toFloat(),
                    center.y + ((tickInner + waveBoost) * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = activeColor.copy(alpha = 0.5f + smoothAudio * 0.45f),
                    start = start,
                    end = end,
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Bundled holographic orb artwork clipped cleanly inside the core
        Box(
            modifier = Modifier
                .size(134.dp)
                .clip(CircleShape)
                .border(
                    width = 1.5.dp,
                    color = activeColor.copy(alpha = 0.8f),
                    shape = CircleShape
                )
                .clickable(onClick = onMicTap)
                .testTag("jarvis_core_mic_orb"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_jarvis_orb_aura),
                contentDescription = stringResource(id = R.string.mic_button_desc),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x55070B14)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (voiceState == VoiceState.ACTIVE_LISTENING || voiceState == VoiceState.SPEAKING) {
                        Icons.Filled.GraphicEq
                    } else {
                        Icons.Filled.Mic
                    },
                    contentDescription = stringResource(id = R.string.mic_button_desc),
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}

@Composable
fun HudGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = dotColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = dotColor
            )
        }
    }
}

@Composable
fun EmergencyStopPill(
    onEmergencyStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onEmergencyStop,
        modifier = modifier.testTag("emergency_stop_button"),
        shape = RoundedCornerShape(999.dp),
        color = CrimsonOverride.copy(alpha = 0.18f),
        border = BorderStroke(1.2.dp, CrimsonOverride)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.StopCircle,
                contentDescription = stringResource(id = R.string.emergency_stop_desc),
                tint = CrimsonOverride,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(id = R.string.emergency_stop),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = CrimsonOverride
            )
        }
    }
}

@Composable
fun SensitiveActionConfirmationDialog(
    action: PendingSensitiveAction,
    onApprove: () -> Unit,
    onDeny: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDeny,
        icon = {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "Security authorization required",
                tint = AmberCaution,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                StatusPill(label = action.riskTag, dotColor = AmberCaution)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = action.title,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = action.summary,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "Jarvis AI never performs messages, file uploads, calls, or deletions without your explicit approval.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onApprove,
                modifier = Modifier.testTag("confirm_sensitive_approve"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(stringResource(id = R.string.confirm_approve))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDeny,
                modifier = Modifier.testTag("confirm_sensitive_deny")
            ) {
                Text(stringResource(id = R.string.confirm_deny))
            }
        }
    )
}
