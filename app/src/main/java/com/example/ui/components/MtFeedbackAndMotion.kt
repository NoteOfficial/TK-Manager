package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AnimationMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.delay

/**
 * Global MT Manager-style modal progress state shown during heavy operations.
 */
data class MtProgressState(
    val title: String,
    val message: String,
    val progress: Float? = null,
    val processed: Int = 0,
    val total: Int = 0,
    val cancellable: Boolean = false
)

enum class InAppNoticeKind {
    INFO, PROGRESS, SUCCESS, WARNING, ERROR
}

data class InAppNotice(
    val id: Long,
    val title: String,
    val message: String,
    val kind: InAppNoticeKind = InAppNoticeKind.INFO,
    val durationMs: Long = 3200L
)

/**
 * Adds smooth tactile press-scale animation to interactive elements while respecting AnimationMode.
 */
fun Modifier.mtPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val extras = LocalNeonExtras.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val target = if (isPressed && extras.animationMode != AnimationMode.REDUCED) pressedScale else 1f
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = if (extras.animationMode == AnimationMode.FULL) {
            spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
        } else {
            spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessHigh)
        },
        label = "mtPressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Compact MT Manager-style modal loading dialog with live message, percent/counter, and smooth entry.
 */
@Composable
fun MtLoadingProgressDialog(
    state: MtProgressState,
    onCancel: (() -> Unit)? = null
) {
    val extras = LocalNeonExtras.current
    var entered by remember { mutableStateOf(extras.animationMode == AnimationMode.MINIMAL) }
    LaunchedEffect(Unit) { entered = true }
    val enterScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.87f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "mt_loading_scale"
    )
    val enterRotX by animateFloatAsState(
        targetValue = if (entered) 0f else -9f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 320f),
        label = "mt_loading_rotx"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = if (extras.animationMode == AnimationMode.MINIMAL) 0 else 180),
        label = "mt_loading_alpha"
    )
    Dialog(
        onDismissRequest = { if (state.cancellable) onCancel?.invoke() },
        properties = DialogProperties(
            dismissOnBackPress = state.cancellable,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            color = extras.surfaceElevated,
            shape = RoundedCornerShape(14.dp),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 380.dp)
                .graphicsLayer {
                    cameraDistance = 14f * density
                    rotationX = enterRotX
                    scaleX = enterScale
                    scaleY = enterScale
                    alpha = enterAlpha
                }
                .shadow(16.dp, RoundedCornerShape(14.dp))
                .border(1.dp, extras.primaryGlow.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .testTag("mt_loading_dialog")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(extras.primaryGlow.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.progress != null && state.progress in 0f..1f) {
                            CircularProgressIndicator(
                                progress = { state.progress },
                                color = extras.primaryGlow,
                                trackColor = extras.border,
                                strokeWidth = 3.2.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        } else {
                            CircularProgressIndicator(
                                color = extras.primaryGlow,
                                strokeWidth = 3.2.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        AnimatedContent(
                            targetState = state.message,
                            transitionSpec = {
                                (fadeIn(tween(140)) togetherWith fadeOut(tween(100)))
                            },
                            label = "mtLoadingMsg"
                        ) { msg ->
                            Text(
                                text = msg,
                                fontSize = 12.sp,
                                color = extras.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (state.progress != null && state.progress in 0f..1f) {
                    val pct = (state.progress * 100f).toInt().coerceIn(0, 100)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            color = extras.primaryGlow,
                            trackColor = extras.border,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (state.total > 0) "${state.processed} / ${state.total}" else "Processing...",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                color = extras.textMuted
                            )
                            Text(
                                text = "$pct%",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = extras.primaryGlow
                            )
                        }
                    }
                } else {
                    LinearProgressIndicator(
                        color = extras.primaryGlow,
                        trackColor = extras.border,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }

                if (state.cancellable && onCancel != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onCancel) {
                            Text("Cancel", color = extras.warningGlow, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Animated in-app notification banner host that floats smoothly at the top of the screen
 * without blocking user interaction.
 */
@Composable
fun InAppNotificationHost(
    notices: List<InAppNotice>,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = notices.lastOrNull()
    val extras = LocalNeonExtras.current

    LaunchedEffect(active?.id) {
        if (active != null && active.kind != InAppNoticeKind.PROGRESS) {
            delay(active.durationMs)
            onDismiss(active.id)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = active != null,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(tween(180)) + scaleIn(initialScale = 0.94f),
            exit = slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = tween(180)
            ) + fadeOut(tween(150)) + scaleOut(targetScale = 0.95f)
        ) {
            if (active != null) {
                val accent: Color = when (active.kind) {
                    InAppNoticeKind.SUCCESS -> extras.successGlow
                    InAppNoticeKind.WARNING -> extras.warningGlow
                    InAppNoticeKind.ERROR -> extras.warningGlow
                    InAppNoticeKind.PROGRESS -> extras.primaryGlow
                    InAppNoticeKind.INFO -> extras.secondaryGlow
                }
                val icon = when (active.kind) {
                    InAppNoticeKind.SUCCESS -> Icons.Filled.CheckCircle
                    InAppNoticeKind.WARNING -> Icons.Filled.Warning
                    InAppNoticeKind.ERROR -> Icons.Filled.Error
                    InAppNoticeKind.PROGRESS -> Icons.Filled.Info
                    InAppNoticeKind.INFO -> Icons.Filled.Info
                }
                Surface(
                    color = extras.surfaceElevated.copy(alpha = 0.97f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .shadow(12.dp, RoundedCornerShape(12.dp))
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onDismiss(active.id) }
                        .testTag("in_app_notice_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (active.kind == InAppNoticeKind.PROGRESS) {
                            CircularProgressIndicator(
                                color = accent,
                                strokeWidth = 2.4.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = icon,
                                contentDescription = active.kind.name,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = active.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = extras.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = active.message,
                                fontSize = 11.sp,
                                color = extras.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onDismiss(active.id) }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss notification",
                                tint = extras.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
