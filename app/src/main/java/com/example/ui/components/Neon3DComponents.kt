package com.example.ui.components

import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AnimationMode
import com.example.ui.theme.BadgeClassColor
import com.example.ui.theme.BadgeFileColor
import com.example.ui.theme.BadgeManifestColor
import com.example.ui.theme.BadgeSignatureColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState

@Composable
fun rememberPulseAlpha(state: TaskVisualState): Float {
    val extras = LocalNeonExtras.current
    if (extras.animationMode == AnimationMode.MINIMAL || state != TaskVisualState.RUNNING) {
        return extras.highlightIntensity
    }
    val duration = (950 / extras.animationSmoothness).toInt().coerceIn(450, 1800)
    val transition = rememberInfiniteTransition(label = "neon_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(duration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    return (pulse * extras.highlightIntensity).coerceIn(0.25f, 1.0f)
}

@Composable
fun NeonTopAppBar(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    taskState: TaskVisualState = TaskVisualState.IDLE,
    installerBadge: String? = null,
    isRootActive: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val extras = LocalNeonExtras.current
    val glowColor = extras.glowForState(taskState)
    val pulse = rememberPulseAlpha(taskState)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .background(extras.surface)
            .statusBarsPadding()
            .height(56.dp),
        color = extras.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.18f * pulse),
                                glowColor.copy(alpha = 0.85f * pulse),
                                extras.secondaryGlow.copy(alpha = 0.45f * pulse)
                            )
                        ),
                        start = Offset(0f, size.height - 1.5.dp.toPx()),
                        end = Offset(size.width, size.height - 1.5.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                .padding(horizontal = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProceduralMiniLogo(state = taskState, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = (18.5f * extras.uiScale).sp
                        ),
                        color = extras.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = extras.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!installerBadge.isNullOrBlank()) {
                    val badgeColor = if (isRootActive) extras.successGlow else extras.primaryGlow
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor.copy(alpha = 0.14f),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .testTag("top_bar_installer_badge")
                    ) {
                        Text(
                            text = installerBadge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    content = actions
                )
            }
        }
    }
}

private object AppIconBitmapCache {
    val cache = LruCache<String, ImageBitmap>(180)
}

@Composable
fun AppPreviewIcon(
    packageName: String,
    drawable: Drawable?,
    contentDescription: String,
    sizeDp: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val extras = LocalNeonExtras.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = AppIconBitmapCache.cache.get(packageName),
        key1 = packageName,
        key2 = drawable
    ) {
        if (value != null) return@produceState
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val resolved = drawable ?: context.packageManager.getApplicationIcon(packageName)
                val bmp = resolved.toBitmap(width = 96, height = 96).asImageBitmap()
                AppIconBitmapCache.cache.put(packageName, bmp)
                bmp
            }.getOrNull()
        }
        value = loaded
    }

    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(10.dp))
            .background(extras.surfaceElevated)
            .border(0.8.dp, extras.border, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Text(
                text = contentDescription.take(1).uppercase(),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = extras.primaryGlow
            )
        }
    }
}

@Composable
fun Neon3DCard(
    modifier: Modifier = Modifier,
    taskState: TaskVisualState = TaskVisualState.IDLE,
    cornerRadius: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val extras = LocalNeonExtras.current
    val glow = extras.glowForState(taskState)
    val pulse = rememberPulseAlpha(taskState)
    val shape = RoundedCornerShape(cornerRadius)

    val borderBrush = remember(glow, pulse, extras.border, extras.secondaryGlow) {
        Brush.linearGradient(
            colors = listOf(
                glow.copy(alpha = (0.60f * pulse).coerceIn(0.22f, 0.90f)),
                extras.border,
                extras.secondaryGlow.copy(alpha = (0.42f * pulse).coerceIn(0.15f, 0.65f))
            )
        )
    }

    val cardModifier = modifier
        .shadow(
            elevation = if (extras.isDark) 3.dp else 2.dp,
            shape = shape
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    extras.surfaceElevated,
                    extras.surface
                )
            )
        )
        .border(width = 1.dp, brush = borderBrush, shape = shape)
        .then(
            if (onClick != null) {
                val cardInteraction = remember { MutableInteractionSource() }
                Modifier
                    .mtPressScale(cardInteraction, pressedScale = 0.97f)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = onClick
                    )
            } else Modifier
        )

    Box(modifier = cardModifier, content = content)
}

@Composable
fun NeonSegmentBar(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalNeonExtras.current
    val indicatorPos by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = tween(
            durationMillis = if (extras.animationMode == AnimationMode.MINIMAL) 0 else 220
        ),
        label = "segment_indicator"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
        color = extras.surface
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, label ->
                    val active = index == selectedIndex
                    val segInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .mtPressScale(segInteraction, pressedScale = 0.94f)
                            .testTag("segment_tab_$index")
                            .clickable(
                                interactionSource = segInteraction,
                                indication = null
                            ) { onSelect(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = (12.5f * extras.uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) extras.primaryGlow else extras.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (items.isNotEmpty()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomStart)
                ) {
                    val segWidth = size.width / items.size
                    val startX = segWidth * indicatorPos + segWidth * 0.14f
                    val barW = segWidth * 0.72f
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(extras.primaryGlow, extras.secondaryGlow)
                        ),
                        topLeft = Offset(startX, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }
    }
}

@Composable
fun ProceduralBadge(
    letter: String,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 30.dp
) {
    val badgeColor = when (letter.uppercase()) {
        "C" -> BadgeClassColor
        "M" -> BadgeManifestColor
        "S" -> BadgeSignatureColor
        else -> BadgeFileColor
    }
    val extras = LocalNeonExtras.current
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        badgeColor.copy(alpha = 0.28f),
                        extras.surfaceElevated
                    )
                )
            )
            .border(1.dp, badgeColor.copy(alpha = 0.75f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter.uppercase(),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = badgeColor
        )
    }
}

@Composable
fun ProceduralMiniLogo(
    state: TaskVisualState,
    modifier: Modifier = Modifier
) {
    val extras = LocalNeonExtras.current
    val glow = extras.glowForState(state)
    val pulse = rememberPulseAlpha(state)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = 1.dp,
                color = glow.copy(alpha = (0.65f * pulse).coerceIn(0.25f, 0.95f)),
                shape = RoundedCornerShape(8.dp)
            )
    ) {
        val cachedLogo = rememberCachedLogo(R.drawable.apksplit_app_logo, 128)
        if (cachedLogo != null) {
            Image(
                bitmap = cachedLogo,
                contentDescription = "ApkSplit dev logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Dedicated DEX/Code-driven 3D + Neon Glow Logo Renderer slot on the Profile tab.
 */
@Composable
fun DexLogoRendererSlot(
    title: String,
    subtitle: String,
    activeState: TaskVisualState,
    onCycleState: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalNeonExtras.current
    val glow = extras.glowForState(activeState)
    val pulse = rememberPulseAlpha(activeState)

    Neon3DCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dex_logo_renderer_slot"),
        taskState = activeState,
        cornerRadius = 18.dp,
        onClick = onCycleState
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(extras.background.copy(alpha = 0.6f))
            ) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h / 2f
                val r = minOf(w, h) * 0.36f

                // Circuit grid lines
                drawLine(
                    color = extras.border.copy(alpha = 0.7f),
                    start = Offset(0f, cy),
                    end = Offset(w, cy),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = extras.border.copy(alpha = 0.7f),
                    start = Offset(cx, 0f),
                    end = Offset(cx, h),
                    strokeWidth = 1.dp.toPx()
                )
                // 3D Outer Hexagon
                val hex = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.88f, cy - r * 0.5f)
                    lineTo(cx + r * 0.88f, cy + r * 0.5f)
                    lineTo(cx, cy + r)
                    lineTo(cx - r * 0.88f, cy + r * 0.5f)
                    lineTo(cx - r * 0.88f, cy - r * 0.5f)
                    close()
                }
                drawPath(
                    path = hex,
                    brush = Brush.linearGradient(
                        listOf(glow.copy(alpha = 0.32f * pulse), extras.secondaryGlow.copy(alpha = 0.16f))
                    )
                )
                drawPath(
                    path = hex,
                    color = glow.copy(alpha = 0.92f * pulse),
                    style = Stroke(width = 2.2.dp.toPx())
                )
                // Inner split cube faces
                drawLine(glow, Offset(cx, cy), Offset(cx, cy + r), strokeWidth = 1.8.dp.toPx())
                drawLine(extras.primaryGlow, Offset(cx, cy), Offset(cx - r * 0.88f, cy - r * 0.5f), strokeWidth = 1.8.dp.toPx())
                drawLine(extras.secondaryGlow, Offset(cx, cy), Offset(cx + r * 0.88f, cy - r * 0.5f), strokeWidth = 1.8.dp.toPx())
                drawCircle(color = glow, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = extras.textPrimary
                    )
                    Surface(
                        color = glow.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = activeState.name,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = glow,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textMuted
                )
            }
        }
    }
}

data class GlassPopupState(
    val title: String,
    val message: String,
    val taskState: TaskVisualState,
    val details: List<String> = emptyList(),
    val primaryActionLabel: String? = null,
    val onPrimaryAction: (() -> Unit)? = null
)

@Composable
fun Neon3DGlassPopup(
    popup: GlassPopupState,
    dismissLabel: String,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val glow = extras.glowForState(popup.taskState)
    var entered by remember { mutableStateOf(extras.animationMode == AnimationMode.MINIMAL) }
    LaunchedEffect(Unit) { entered = true }
    val enterScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.86f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "popup_enter_scale"
    )
    val enterRotX by animateFloatAsState(
        targetValue = if (entered) 0f else -12f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 320f),
        label = "popup_enter_rotx"
    )
    val enterSlideY by animateFloatAsState(
        targetValue = if (entered) 0f else 28f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f),
        label = "popup_enter_slidey"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = if (extras.animationMode == AnimationMode.MINIMAL) 0 else 190),
        label = "popup_enter_alpha"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .graphicsLayer {
                    cameraDistance = 14f * density
                    rotationX = enterRotX
                    translationY = enterSlideY
                    scaleX = enterScale
                    scaleY = enterScale
                    alpha = enterAlpha
                }
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            extras.surfaceElevated.copy(alpha = 0.96f),
                            extras.surface.copy(alpha = 0.98f)
                        )
                    )
                )
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            glow.copy(alpha = 0.9f),
                            extras.border,
                            extras.secondaryGlow.copy(alpha = 0.6f)
                        )
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(20.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(glow.copy(alpha = 0.16f))
                            .border(1.2.dp, glow, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        ProceduralMiniLogo(state = popup.taskState, modifier = Modifier.size(24.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = popup.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = extras.textPrimary
                        )
                        Text(
                            text = popup.taskState.name,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = glow
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = popup.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = extras.textPrimary
                )

                if (popup.details.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(extras.background.copy(alpha = 0.65f))
                            .border(1.dp, extras.border, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        popup.details.take(6).forEach { line ->
                            Text(
                                text = line,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                color = extras.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (popup.primaryActionLabel != null && popup.onPrimaryAction != null) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(44.dp)
                        ) {
                            Text(dismissLabel)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                val act = popup.onPrimaryAction
                                onDismiss()
                                act()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = glow),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("popup_primary_action")
                        ) {
                            Text(popup.primaryActionLabel, color = extras.background, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = glow),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("popup_dismiss")
                        ) {
                            Text(dismissLabel, color = extras.background, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Neon3DGlassDialog(
    title: String,
    subtitle: String? = null,
    taskState: TaskVisualState = TaskVisualState.IDLE,
    onDismiss: () -> Unit,
    widthFraction: Float = 0.92f,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val extras = LocalNeonExtras.current
    val glow = extras.glowForState(taskState)
    val pulse = rememberPulseAlpha(taskState)
    var entered by remember { mutableStateOf(extras.animationMode == AnimationMode.MINIMAL) }
    LaunchedEffect(Unit) { entered = true }
    val enterScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.87f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 360f),
        label = "dialog_enter_scale"
    )
    val enterRotX by animateFloatAsState(
        targetValue = if (entered) 0f else -10f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 320f),
        label = "dialog_enter_rotx"
    )
    val enterSlideY by animateFloatAsState(
        targetValue = if (entered) 0f else 24f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f),
        label = "dialog_enter_slidey"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = if (extras.animationMode == AnimationMode.MINIMAL) 0 else 180),
        label = "dialog_enter_alpha"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .graphicsLayer {
                    cameraDistance = 14f * density
                    rotationX = enterRotX
                    translationY = enterSlideY
                    scaleX = enterScale
                    scaleY = enterScale
                    alpha = enterAlpha
                }
                .shadow(
                    elevation = if (extras.isDark) 8.dp else 5.dp,
                    shape = RoundedCornerShape(18.dp)
                )
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            extras.surfaceElevated.copy(alpha = 0.97f),
                            extras.surface.copy(alpha = 0.99f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            glow.copy(alpha = (0.9f * pulse).coerceIn(0.35f, 0.98f)),
                            extras.border,
                            extras.secondaryGlow.copy(alpha = 0.6f)
                        )
                    ),
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(glow.copy(alpha = 0.16f))
                            .border(1.1.dp, glow, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        ProceduralMiniLogo(state = taskState, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                color = glow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                content()
            }
        }
    }
}

@Composable
fun ScanReportGlassPopup(
    report: com.example.core.AtomicBuildPipeline.PipelineDiagnosticReport,
    onOpenInspect: (String) -> Unit,
    onInstall: (String) -> Unit,
    onShare: (String) -> Unit,
    onCopyReport: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val taskState = if (report.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
    val glow = extras.glowForState(taskState)
    val context = androidx.compose.ui.platform.LocalContext.current

    var entered by remember { mutableStateOf(extras.animationMode == AnimationMode.MINIMAL) }
    LaunchedEffect(Unit) { entered = true }
    val enterScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.86f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "scan_enter_scale"
    )
    val enterRotX by animateFloatAsState(
        targetValue = if (entered) 0f else -12f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 320f),
        label = "scan_enter_rotx"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = if (extras.animationMode == AnimationMode.MINIMAL) 0 else 190),
        label = "scan_enter_alpha"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .graphicsLayer {
                    cameraDistance = 14f * density
                    rotationX = enterRotX
                    scaleX = enterScale
                    scaleY = enterScale
                    alpha = enterAlpha
                }
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            extras.surfaceElevated.copy(alpha = 0.97f),
                            extras.surface.copy(alpha = 0.99f)
                        )
                    )
                )
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(listOf(glow, extras.border, extras.secondaryGlow)),
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Header with procedural indicator
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(glow.copy(alpha = 0.18f))
                            .border(1.4.dp, glow, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        ProceduralMiniLogo(state = taskState, modifier = Modifier.size(24.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(report.operationTitle, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                        Text(
                            text = "${if (report.success) "SCAN PASSED" else "SCAN FAILED"} • STAGE: ${report.stageReached.name} • ${report.elapsedMs}ms",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = glow
                        )
                    }
                }

                // Target & validation summary box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(extras.background.copy(alpha = 0.7f))
                        .border(1.dp, extras.border, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Target: ${report.targetPath.ifEmpty { "-" }}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = extras.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "File: ${if (report.fileExists) "Exists (${android.text.format.Formatter.formatFileSize(context, report.fileSizeBytes)})" else "Missing"} • ZIP: ${if (report.zipValid) "OK (${report.totalEntries})" else "FAIL"}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = extras.textMuted
                    )
                    if (report.originalSizeBytes > 0 && report.fileSizeBytes > 0) {
                        val origMb = report.originalSizeBytes / (1024.0 * 1024.0)
                        val outMb = report.fileSizeBytes / (1024.0 * 1024.0)
                        val savedMb = (report.originalSizeBytes - report.fileSizeBytes) / (1024.0 * 1024.0)
                        val pct = ((report.originalSizeBytes - report.fileSizeBytes) * 100.0) / report.originalSizeBytes
                        Text(
                            text = String.format(java.util.Locale.US, "Size: %.2f MB -> %.2f MB (Saved %.2f MB / %.1f%%)", origMb, outMb, savedMb, pct),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = extras.primaryGlow
                        )
                    }
                    Text(
                        text = "AXML: ${if (report.axmlValid) "${report.packageName} (v${report.versionCode}, SDK ${report.minSdk}-${report.targetSdk})" else "INVALID"}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = if (report.axmlValid) extras.successGlow else extras.warningGlow
                    )
                    Text(
                        text = "DEX: ${report.dexCount} (${if (report.dexValid) "Readable" else "Invalid"}) • ARSC: ${report.arscStatus}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = extras.textMuted
                    )
                    Text(
                        text = "Signature: ${report.signatureSummary} • Verified=${report.sigVerified}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = if (report.sigVerified) extras.successGlow else extras.warningGlow
                    )
                    Text(
                        text = "Rollback: ${report.rollbackStatus}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = extras.secondaryGlow
                    )
                }

                if (report.rootCause.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(extras.warningGlow.copy(alpha = 0.14f))
                            .border(1.dp, extras.warningGlow, RoundedCornerShape(10.dp))
                            .padding(8.dp)
                    ) {
                        Text("ROOT CAUSE", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = extras.warningGlow)
                        Text(report.rootCause, fontSize = 12.sp, color = extras.textPrimary)
                    }
                }

                if (report.detectedLimitations.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(extras.secondaryGlow.copy(alpha = 0.1f))
                            .border(1.dp, extras.border, RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("REAL-WORLD LIMITATIONS DETECTED", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = extras.secondaryGlow)
                        report.detectedLimitations.take(4).forEach { lim ->
                            Text("• $lim", fontSize = 11.sp, color = extras.textMuted)
                        }
                    }
                }

                // Actions: Copy Report, Share, Open, Install, OK
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopyReport(report.formatCopyableReport()) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Copy", maxLines = 1, fontSize = 12.sp)
                    }
                    if (report.fileExists) {
                        OutlinedButton(
                            onClick = { onShare(report.targetPath) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Share", maxLines = 1, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenInspect(report.targetPath)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Open", maxLines = 1, fontSize = 12.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (report.success && report.fileExists) {
                        Button(
                            onClick = {
                                val path = report.targetPath
                                onDismiss()
                                onInstall(path)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Install APK", color = extras.background, fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = glow),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("scan_report_dismiss")
                    ) {
                        Text("Close", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

