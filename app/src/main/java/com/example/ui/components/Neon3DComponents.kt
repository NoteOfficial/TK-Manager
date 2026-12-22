package com.example.ui.components

import android.util.LruCache
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.data.AnimationMode
import com.example.ui.theme.BadgeClassColor
import com.example.ui.theme.BadgeFileColor
import com.example.ui.theme.BadgeManifestColor
import com.example.ui.theme.BadgeSignatureColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberPulseAlpha(state: TaskVisualState): Float {
    val extras = LocalNeonExtras.current
    if (extras.animationMode == AnimationMode.MINIMAL || state != TaskVisualState.RUNNING) {
        return 1f
    }
    val duration = (1000 / extras.animationSmoothness).toInt().coerceIn(500, 1800)
    val transition = rememberInfiniteTransition(label = "status_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(duration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    return pulse.coerceIn(0.6f, 1.0f)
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
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .background(extras.surface)
            .statusBarsPadding()
            .height(56.dp),
        color = extras.surface,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawLine(
                        color = extras.border,
                        start = Offset(0f, size.height - 0.8.dp.toPx()),
                        end = Offset(size.width, size.height - 0.8.dp.toPx()),
                        strokeWidth = 0.8.dp.toPx()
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
                            fontSize = (18f * extras.uiScale).sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = extras.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = extras.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!installerBadge.isNullOrBlank()) {
                    val badgeColor = if (isRootActive) extras.successGlow else extras.primaryGlow
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = badgeColor.copy(alpha = 0.14f),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("top_bar_installer_badge")
                    ) {
                        Text(
                            text = installerBadge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
            .clip(RoundedCornerShape(6.dp))
            .background(extras.surfaceElevated),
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
                    .clip(RoundedCornerShape(6.dp))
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
    cornerRadius: Dp = 6.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val extras = LocalNeonExtras.current
    val flatRadius = if (cornerRadius > 8.dp) 6.dp else cornerRadius
    val shape = RoundedCornerShape(flatRadius)
    val bgColor = if (extras.isDark) Color(0xFF383838) else extras.surfaceElevated
    val borderColor = when (taskState) {
        TaskVisualState.RUNNING -> extras.primaryGlow.copy(alpha = 0.65f)
        TaskVisualState.SUCCESS -> extras.successGlow.copy(alpha = 0.55f)
        TaskVisualState.WARNING_FAIL -> extras.warningGlow.copy(alpha = 0.6f)
        TaskVisualState.IDLE -> extras.border
    }

    val cardModifier = modifier
        .clip(shape)
        .background(bgColor)
        .border(width = 0.8.dp, color = borderColor, shape = shape)
        .then(
            if (onClick != null) {
                Modifier.clickable(onClick = onClick)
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
    val barBg = if (extras.isDark) Color(0xFF2B2B2B) else extras.surface
    val activeText = if (extras.isDark) Color.White else extras.primaryGlow
    val inactiveText = if (extras.isDark) Color(0xFFA0A0A0) else extras.textMuted
    val indicatorPos by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = tween(
            durationMillis = if (extras.animationMode == AnimationMode.MINIMAL) 0 else 180
        ),
        label = "segment_indicator"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
        color = barBg,
        tonalElevation = 0.dp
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
                            fontWeight = FontWeight.Medium,
                            color = if (active) activeText else inactiveText,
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
                        .height(2.5.dp)
                        .align(Alignment.BottomStart)
                ) {
                    val segWidth = size.width / items.size
                    val startX = segWidth * indicatorPos
                    drawRect(
                        color = extras.primaryGlow,
                        topLeft = Offset(startX, 0f),
                        size = Size(segWidth, size.height)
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
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(6.dp))
            .background(badgeColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter.uppercase(),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = Color.White
        )
    }
}

@Composable
fun ProceduralMiniLogo(
    state: TaskVisualState,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(6.dp))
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
 * Clean flat emblem slot on the Profile tab.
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
    val accent = extras.glowForState(activeState)

    Neon3DCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dex_logo_renderer_slot"),
        taskState = activeState,
        cornerRadius = 6.dp,
        onClick = onCycleState
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(extras.surface)
            ) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h / 2f
                val r = minOf(w, h) * 0.36f
                val hex = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.88f, cy - r * 0.5f)
                    lineTo(cx + r * 0.88f, cy + r * 0.5f)
                    lineTo(cx, cy + r)
                    lineTo(cx - r * 0.88f, cy + r * 0.5f)
                    lineTo(cx - r * 0.88f, cy - r * 0.5f)
                    close()
                }
                drawPath(path = hex, color = accent.copy(alpha = 0.16f))
                drawPath(path = hex, color = accent, style = Stroke(width = 2.dp.toPx()))
                drawLine(accent, Offset(cx, cy), Offset(cx, cy + r), strokeWidth = 1.6.dp.toPx())
                drawLine(accent, Offset(cx, cy), Offset(cx - r * 0.88f, cy - r * 0.5f), strokeWidth = 1.6.dp.toPx())
                drawLine(accent, Offset(cx, cy), Offset(cx + r * 0.88f, cy - r * 0.5f), strokeWidth = 1.6.dp.toPx())
                drawCircle(color = accent, radius = 3.dp.toPx(), center = Offset(cx, cy))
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
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = activeState.name,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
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
    val accent = extras.glowForState(popup.taskState)
    val dialogBg = if (extras.isDark) Color(0xFF424242) else extras.surfaceElevated
    val titleColor = if (extras.isDark) Color.White else extras.textPrimary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = dialogBg,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            Column(modifier = Modifier.padding(top = 22.dp, start = 22.dp, end = 22.dp, bottom = 10.dp)) {
                Text(
                    text = popup.title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor
                )
                Spacer(modifier = Modifier.height(10.dp))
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
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (extras.isDark) Color(0xFF333333) else extras.background)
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

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (popup.primaryActionLabel != null && popup.onPrimaryAction != null) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                dismissLabel.uppercase(),
                                color = extras.primaryGlow,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        TextButton(
                            onClick = {
                                val act = popup.onPrimaryAction
                                onDismiss()
                                act()
                            },
                            modifier = Modifier.testTag("popup_primary_action")
                        ) {
                            Text(
                                popup.primaryActionLabel.uppercase(),
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("popup_dismiss")
                        ) {
                            Text(
                                dismissLabel.uppercase(),
                                color = extras.primaryGlow,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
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
    widthFraction: Float = 0.90f,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val extras = LocalNeonExtras.current
    val dialogBg = if (extras.isDark) Color(0xFF424242) else extras.surfaceElevated
    val titleColor = if (extras.isDark) Color.White else extras.textPrimary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = dialogBg,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(widthFraction)
        ) {
            Column(
                modifier = Modifier.padding(top = 20.dp, start = 20.dp, end = 20.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 12.sp,
                            color = extras.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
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
    val statusColor = if (report.success) extras.successGlow else extras.warningGlow
    val dialogBg = if (extras.isDark) Color(0xFF424242) else extras.surfaceElevated
    val boxBg = if (extras.isDark) Color(0xFF333333) else extras.background
    val context = androidx.compose.ui.platform.LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = dialogBg,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier.padding(top = 20.dp, start = 20.dp, end = 20.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        report.operationTitle,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (extras.isDark) Color.White else extras.textPrimary
                    )
                    Text(
                        text = "${if (report.success) "SCAN PASSED" else "SCAN FAILED"} • ${report.stageReached.name} • ${report.elapsedMs}ms",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = statusColor
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(boxBg)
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
                        color = extras.textMuted
                    )
                }

                if (report.rootCause.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(extras.warningGlow.copy(alpha = 0.14f))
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
                            .clip(RoundedCornerShape(4.dp))
                            .background(boxBg)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("REAL-WORLD LIMITATIONS DETECTED", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                        report.detectedLimitations.take(4).forEach { lim ->
                            Text("• $lim", fontSize = 11.sp, color = extras.textMuted)
                        }
                    }
                }

                HorizontalDivider(color = extras.border, thickness = 0.8.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onCopyReport(report.formatCopyableReport()) }) {
                        Text("COPY", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    if (report.fileExists) {
                        TextButton(onClick = { onShare(report.targetPath) }) {
                            Text("SHARE", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                        TextButton(onClick = {
                            onDismiss()
                            onOpenInspect(report.targetPath)
                        }) {
                            Text("OPEN", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (report.success && report.fileExists) {
                        TextButton(
                            onClick = {
                                val path = report.targetPath
                                onDismiss()
                                onInstall(path)
                            }
                        ) {
                            Text("INSTALL APK", color = extras.successGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("scan_report_dismiss")
                    ) {
                        Text("CLOSE", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
