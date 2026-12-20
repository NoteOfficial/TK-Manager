package com.example.ui.screens

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.ApkSignerEngine
import com.example.data.AnimationMode
import com.example.i18n.AppStrings
import com.example.ui.components.AppPreviewIcon
import com.example.ui.components.LiquidWaveFillLoader
import com.example.ui.components.LoopingMutedVideoBackground
import com.example.ui.components.MorphingBlobLoader
import com.example.ui.components.Neon3DCard
import com.example.ui.components.Neon3DGlassDialog
import com.example.ui.components.ProceduralMiniLogo
import com.example.ui.components.PulsingRippleLoader
import com.example.ui.components.mtPressScale
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.ApkSplitSuiteController
import com.example.viewmodel.ApkSplitSuiteState
import com.example.viewmodel.InstalledAppItem
import com.example.viewmodel.MainUiState
import java.io.File
import kotlin.math.roundToInt

/**
 * Focused, 3D glass & neon-animated AntiSplit workspace.
 * Keeps the public signature compatible with MainActivity while exposing only the AntiSplit engine.
 */
@Composable
fun ApkSplitScreen(
    uiState: MainUiState,
    suiteState: ApkSplitSuiteState,
    suiteController: ApkSplitSuiteController,
    strings: AppStrings,
    @Suppress("UNUSED_PARAMETER") onSelectSegment: (Int) -> Unit,
    onImportViaSaf: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onJumpToWorkspacePicker: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleSplitId: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onUpdateOutputName: (String) -> Unit,
    onToggleAutoSign: (Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onRunSplitMerge: () -> Unit,
    onInstallApk: (List<String>, String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onInspectApk: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSignApk: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenApkEntry: (String, String) -> Unit,
    onLoadInstalledAppSplits: (InstalledAppItem) -> Unit,
    @Suppress("UNUSED_PARAMETER") onUpdateAppSearch: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleSystemApps: (Boolean) -> Unit,
    onRefreshApps: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onExportApp: (InstalledAppItem) -> Unit
) {
    SplitMergerPane(
        uiState = uiState,
        suiteState = suiteState,
        suiteController = suiteController,
        strings = strings,
        onImportViaSaf = onImportViaSaf,
        onToggleAutoSign = onToggleAutoSign,
        onInstallApk = onInstallApk,
        onLoadInstalledAppSplits = onLoadInstalledAppSplits,
        onRefreshApps = onRefreshApps
    )
}

@Composable
private fun SplitMergerPane(
    uiState: MainUiState,
    suiteState: ApkSplitSuiteState,
    suiteController: ApkSplitSuiteController,
    strings: AppStrings,
    onImportViaSaf: () -> Unit,
    onToggleAutoSign: (Boolean) -> Unit,
    onInstallApk: (List<String>, String) -> Unit,
    onLoadInstalledAppSplits: (InstalledAppItem) -> Unit,
    onRefreshApps: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val logListState = rememberLazyListState()

    var showSettingsDialog by remember { mutableStateOf(false) }
    var showInstalledPicker by remember { mutableStateOf(false) }
    var appFilter by remember { mutableStateOf("") }
    var copiedPulse by remember { mutableStateOf(false) }
    var isLogExpanded by remember { mutableStateOf(false) }
    var showCompletionGlassPopup by remember { mutableStateOf(false) }
    var lastNotifiedMergedPath by remember { mutableStateOf<String?>(null) }

    val logs = suiteState.liveConsoleLogs
    val mergedResult = uiState.lastMergeResult?.takeIf { it.success }
    val failedResult = uiState.lastMergeResult?.takeIf { !it.success }
    val hasError = failedResult != null || logs.any { it.startsWith("ERROR:") || it.contains("FAILED") }
    val visualState = when {
        suiteState.isRunning -> TaskVisualState.RUNNING
        mergedResult != null -> TaskVisualState.SUCCESS
        hasError -> TaskVisualState.WARNING_FAIL
        else -> uiState.taskState
    }
    val stateGlow = extras.glowForState(visualState)

    val animateMotion = extras.animationMode != AnimationMode.MINIMAL

    val smoothProgress by animateFloatAsState(
        targetValue = suiteState.mergeProgress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "antisplit_progress"
    )

    LaunchedEffect(logs.size, isLogExpanded) {
        if (logs.isNotEmpty() && isLogExpanded) {
            kotlinx.coroutines.delay(90L)
            logListState.scrollToItem(logs.lastIndex)
        }
    }

    LaunchedEffect(mergedResult?.outputApkPath, suiteState.isRunning) {
        val outPath = mergedResult?.outputApkPath
        if (!suiteState.isRunning && outPath != null && outPath != lastNotifiedMergedPath) {
            lastNotifiedMergedPath = outPath
            if (!isLogExpanded) {
                showCompletionGlassPopup = true
            }
        }
    }

    LaunchedEffect(copiedPulse) {
        if (copiedPulse) {
            kotlinx.coroutines.delay(1300L)
            copiedPulse = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        extras.background,
                        extras.primaryGlow.copy(alpha = if (extras.isDark) 0.06f else 0.04f),
                        extras.background
                    )
                )
            )
    ) {
        // Subtle ambient neon orb isolated so animation runs only in the draw phase
        AntiSplitAmbientHalo(
            stateGlow = stateGlow,
            isDark = extras.isDark,
            animateMotion = animateMotion,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // Floating 3D Emblem + Glowing Title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                AntiSplitFloatingHeroLogo(
                    stateGlow = stateGlow,
                    animateMotion = animateMotion
                )

                // 3D layered title text
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "AntiSplit",
                        style = TextStyle(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp,
                            color = stateGlow.copy(alpha = if (extras.isDark) 0.5f else 0.25f)
                        ),
                        modifier = Modifier.graphicsLayer {
                            translationX = 1.5.dp.toPx()
                            translationY = 2.dp.toPx()
                        }
                    )
                    Text(
                        text = "AntiSplit",
                        style = TextStyle(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    extras.primaryGlow,
                                    extras.textPrimary,
                                    extras.secondaryGlow
                                )
                            )
                        )
                    )
                }

                // Compact live status pill
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = stateGlow.copy(alpha = 0.14f),
                    modifier = Modifier.border(
                        0.9.dp,
                        stateGlow.copy(alpha = 0.45f),
                        RoundedCornerShape(999.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                suiteState.isRunning -> Icons.AutoMirrored.Filled.MergeType
                                mergedResult != null -> Icons.Filled.CheckCircle
                                hasError -> Icons.Filled.ErrorOutline
                                else -> Icons.AutoMirrored.Filled.MergeType
                            },
                            contentDescription = null,
                            tint = stateGlow,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = when {
                                suiteState.isRunning -> "Merging • ${(smoothProgress * 100f).roundToInt()}%"
                                mergedResult != null -> "Ready • ${File(mergedResult.outputApkPath).name}"
                                hasError -> "Check console log"
                                uiState.autoSignMerged -> "Auto-Sign ${suiteState.selectedScheme.label} • ${suiteState.selectedKeyProfileId}"
                                else -> "Unsigned Output Mode"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = stateGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 3D Glass Beveled Action Card
            Neon3DCard(
                taskState = visualState,
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val safInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .mtPressScale(safInteraction, pressedScale = 0.96f)
                            .shadow(
                                elevation = if (!suiteState.isRunning) 4.dp else 1.dp,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = if (!suiteState.isRunning) {
                                        listOf(extras.primaryGlow, extras.secondaryGlow)
                                    } else {
                                        listOf(
                                            extras.primaryGlow.copy(alpha = 0.4f),
                                            extras.secondaryGlow.copy(alpha = 0.4f)
                                        )
                                    }
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)
                                ),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable(
                                enabled = !suiteState.isRunning,
                                interactionSource = safInteraction,
                                indication = null,
                                onClick = onImportViaSaf
                            )
                            .testTag("split_import_saf_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                tint = extras.background,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Select split APK to Merge/AntiSplit",
                                color = extras.background,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val installedInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .mtPressScale(installedInteraction, pressedScale = 0.96f)
                            .shadow(
                                elevation = 2.dp,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        extras.surfaceElevated,
                                        extras.background.copy(alpha = 0.72f)
                                    )
                                )
                            )
                            .border(
                                width = 1.2.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        extras.primaryGlow.copy(alpha = 0.65f),
                                        extras.border,
                                        extras.secondaryGlow.copy(alpha = 0.55f)
                                    )
                                ),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable(
                                enabled = !suiteState.isRunning,
                                interactionSource = installedInteraction,
                                indication = null,
                                onClick = {
                                    if (uiState.installedApps.isEmpty()) onRefreshApps()
                                    showInstalledPicker = true
                                }
                            )
                            .testTag("split_installed_apps_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Apps,
                                contentDescription = null,
                                tint = if (!suiteState.isRunning) extras.primaryGlow else extras.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Select from Installed Apps",
                                color = if (!suiteState.isRunning) extras.textPrimary else extras.textMuted,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Animated 3D Processing / Loading Status Card
            AnimatedVisibility(
                visible = suiteState.isRunning,
                enter = fadeIn(tween(240)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = 320f)),
                exit = fadeOut(tween(200)) + shrinkVertically(tween(220))
            ) {
                Neon3DCard(
                    taskState = TaskVisualState.RUNNING,
                    cornerRadius = 18.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // 4. Liquid Wave Fill animated progress indicator
                            LiquidWaveFillLoader(
                                progress = smoothProgress,
                                size = 50.dp,
                                showPercentage = true
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Processing AntiSplit",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = extras.textPrimary
                                )
                                Text(
                                    text = logs.lastOrNull() ?: "Preparing split modules...",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = extras.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { smoothProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = extras.primaryGlow,
                            trackColor = extras.border.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            }

            // Lower background video canvas matching the AntiSplit overlay zone (below card to bottom bar)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(extras.background)
                    .testTag("antisplit_bg_video_container")
            ) {
                LoopingMutedVideoBackground(
                    assetPath = "cfg/rt_0x7a.bin",
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("antisplit_bg_video")
                )

                // Soft theme veil only dims slightly when the expanded Liquid Glass log panel is open
                if (logs.isNotEmpty() && isLogExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(extras.background.copy(alpha = if (extras.isDark) 0.44f else 0.50f))
                    )
                }

                // Subtle top & bottom feather gradients for seamless background integration
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(extras.background.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, extras.background.copy(alpha = 0.52f))
                            )
                        )
                )

                // Minimized 1-line Liquid Glass Live Log Bar (default collapsed over the video)
                androidx.compose.animation.AnimatedVisibility(
                    visible = logs.isNotEmpty() && !isLogExpanded,
                    enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { -it / 2 },
                    exit = fadeOut(tween(160)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    val barInteraction = remember { MutableInteractionSource() }
                    val glassFill = if (extras.isDark) {
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xCC111626),
                                Color(0xB80E1B30),
                                Color(0xCC1A1332)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xD9FFFFFF),
                                Color(0xCCF2F6FF),
                                Color(0xD9F7F3FF)
                            )
                        )
                    }
                    val glassBorder = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (extras.isDark) 0.34f else 0.90f),
                            extras.primaryGlow.copy(alpha = 0.55f),
                            extras.secondaryGlow.copy(alpha = 0.50f)
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .mtPressScale(barInteraction, 0.98f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(glassFill)
                            .border(1.dp, glassBorder, RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = barInteraction,
                                indication = androidx.compose.foundation.LocalIndication.current,
                                onClick = { isLogExpanded = true }
                            )
                            .padding(start = 10.dp, end = 8.dp)
                            .testTag("antisplit_minimized_log_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (suiteState.isRunning) {
                            PulsingRippleLoader(size = 24.dp)
                        } else {
                            Icon(
                                imageVector = if (hasError) Icons.Filled.ErrorOutline else if (mergedResult != null) Icons.Filled.CheckCircle else Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = stateGlow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = logs.lastOrNull().orEmpty(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = extras.primaryGlow.copy(alpha = if (extras.isDark) 0.22f else 0.14f),
                            modifier = Modifier.border(
                                0.8.dp,
                                extras.primaryGlow.copy(alpha = 0.55f),
                                RoundedCornerShape(999.dp)
                            )
                        ) {
                            Text(
                                text = "View",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = extras.primaryGlow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Expanded Liquid Glass Live Log Overlay over the video
                androidx.compose.animation.AnimatedVisibility(
                    visible = logs.isNotEmpty() && isLogExpanded,
                    enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 6 },
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    val panelFill = if (extras.isDark) {
                        Brush.verticalGradient(
                            listOf(Color(0xD60C1120), Color(0xCC090C18))
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(Color(0xE8FFFFFF), Color(0xDCF4F7FF))
                        )
                    }
                    val panelBorder = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (extras.isDark) 0.34f else 0.92f),
                            extras.primaryGlow.copy(alpha = 0.58f),
                            extras.secondaryGlow.copy(alpha = 0.52f)
                        )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(20.dp))
                            .background(panelFill)
                            .border(1.1.dp, panelBorder, RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = stateGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Live Log",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = extras.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = stateGlow.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${logs.size} lines",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = stateGlow,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = extras.surfaceElevated.copy(alpha = 0.85f),
                                onClick = { isLogExpanded = false },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(0.8.dp, extras.border, RoundedCornerShape(999.dp))
                                    .testTag("antisplit_minimize_log_btn")
                            ) {
                                Text(
                                    text = "Minimize",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = extras.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(extras.background.copy(alpha = if (extras.isDark) 0.56f else 0.72f))
                                .border(0.8.dp, extras.border.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            LazyColumn(
                                state = logListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("antisplit_live_console"),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                items(logs.size) { index ->
                                    val line = logs[index]
                                    val lineColor = when {
                                        line.startsWith("ERROR:") || line.contains("FAILED") -> extras.warningGlow
                                        line.startsWith("WARN:") -> extras.secondaryGlow
                                        line == "File saved successfully" || line.startsWith("Output:") -> extras.successGlow
                                        else -> extras.textPrimary
                                    }
                                    Text(
                                        text = line,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 16.5.sp,
                                        fontWeight = if (
                                            line == "File saved successfully" ||
                                            line.startsWith("Searching") ||
                                            line.startsWith("Found modules:")
                                        ) FontWeight.SemiBold else FontWeight.Normal,
                                        color = lineColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom-right 3D floating action stack (Copy, Install/Save, Settings)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AntiSplitFab3D(
                icon = if (copiedPulse) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                contentDescription = strings.copyConsole,
                active = logs.isNotEmpty(),
                highlighted = copiedPulse,
                glowColor = if (copiedPulse) extras.successGlow else extras.primaryGlow,
                testTag = "antisplit_copy_log_btn",
                onClick = {
                    if (logs.isNotEmpty()) {
                        clipboard.setText(AnnotatedString(logs.joinToString("\n")))
                        copiedPulse = true
                    }
                }
            )

            AntiSplitFab3D(
                icon = Icons.Filled.Download,
                contentDescription = strings.installApk,
                active = mergedResult != null,
                highlighted = mergedResult != null,
                glowColor = extras.primaryGlow,
                testTag = "antisplit_install_output_btn",
                onClick = {
                    if (mergedResult != null) {
                        onInstallApk(
                            listOf(mergedResult.outputApkPath),
                            File(mergedResult.outputApkPath).name
                        )
                    }
                }
            )

            AntiSplitFab3D(
                icon = Icons.Filled.Settings,
                contentDescription = "AntiSplit Settings",
                active = true,
                highlighted = false,
                glowColor = extras.secondaryGlow,
                testTag = "antisplit_settings_btn",
                onClick = { showSettingsDialog = true }
            )
        }
    }

    // Liquid Glass Completion Popup (shown when AntiSplit finishes while Live Log is minimized)
    if (showCompletionGlassPopup && mergedResult != null) {
        val outFile = remember(mergedResult.outputApkPath) { File(mergedResult.outputApkPath) }
        val folderPath = outFile.parent ?: outFile.absolutePath
        LiquidGlassCompletionDialog(
            fileName = outFile.name,
            folderPath = folderPath,
            onInstall = {
                showCompletionGlassPopup = false
                onInstallApk(listOf(mergedResult.outputApkPath), outFile.name)
            },
            onViewLog = {
                showCompletionGlassPopup = false
                isLogExpanded = true
            },
            onDismiss = { showCompletionGlassPopup = false }
        )
    }

    // Compact 3D Settings Dialog
    if (showSettingsDialog) {
        Neon3DGlassDialog(
            title = "AntiSplit Settings",
            subtitle = "Signing & output configuration",
            onDismiss = { showSettingsDialog = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.autoSignMerged, fontSize = 13.5.sp, color = extras.textPrimary)
                        Text(
                            text = if (uiState.autoSignMerged) "${suiteState.selectedScheme.label} • ${suiteState.selectedKeyProfileId}" else "Unsigned APK output",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = extras.textMuted
                        )
                    }
                    Switch(checked = uiState.autoSignMerged, onCheckedChange = onToggleAutoSign)
                }

                Text("Signature Scheme", fontSize = 12.sp, color = extras.textMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ApkSignerEngine.SignScheme.entries.forEach { scheme ->
                        FilterChip(
                            selected = suiteState.selectedScheme == scheme,
                            onClick = { suiteController.selectSignScheme(scheme) },
                            label = { Text(scheme.label, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp) }
                        )
                    }
                }

                if (suiteState.keyProfiles.isNotEmpty()) {
                    Text("Key Profile", fontSize = 12.sp, color = extras.textMuted)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suiteState.keyProfiles.forEach { kp ->
                            FilterChip(
                                selected = suiteState.selectedKeyProfileId == kp.id,
                                onClick = { suiteController.selectKeyProfile(kp.id) },
                                label = { Text(kp.displayName, fontSize = 11.5.sp) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            suiteController.clearConsole()
                            showSettingsDialog = false
                        }
                    ) {
                        Text(strings.clearConsole, color = extras.warningGlow)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { showSettingsDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
                    ) {
                        Text("Done", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Installed Split Apps Picker Dialog
    if (showInstalledPicker) {
        val splitApps = remember(uiState.installedApps, appFilter) {
            uiState.installedApps.filter { app ->
                appFilter.isBlank() ||
                    app.label.contains(appFilter, ignoreCase = true) ||
                    app.packageName.contains(appFilter, ignoreCase = true)
            }.sortedByDescending { it.splitCount }
        }

        Neon3DGlassDialog(
            title = "Select Installed App",
            subtitle = "${splitApps.size} apps available",
            onDismiss = { showInstalledPicker = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text(strings.searchAppsHint, fontSize = 12.5.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (uiState.isLoadingApps && uiState.installedApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // 1. Morphing Blob liquid loader for installed apps scan
                        MorphingBlobLoader(size = 62.dp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(splitApps, key = { it.packageName }) { app ->
                            val rowInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mtPressScale(rowInteraction, pressedScale = 0.97f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(extras.surface)
                                    .border(0.8.dp, extras.border, RoundedCornerShape(12.dp))
                                    .clickable(
                                        interactionSource = rowInteraction,
                                        indication = null
                                    ) {
                                        showInstalledPicker = false
                                        onLoadInstalledAppSplits(app)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppPreviewIcon(
                                    packageName = app.packageName,
                                    drawable = app.icon,
                                    contentDescription = app.label,
                                    sizeDp = 36.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = extras.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "v${app.versionName} • ${Formatter.formatFileSize(context, app.totalSizeBytes)}",
                                        fontSize = 11.sp,
                                        color = extras.textMuted
                                    )
                                }
                                if (app.splitCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = extras.primaryGlow.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "${app.splitCount + 1} SPLIT",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = extras.primaryGlow,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onRefreshApps) {
                        Text("Refresh", color = extras.primaryGlow)
                    }
                    TextButton(onClick = { showInstalledPicker = false }) {
                        Text("Cancel", color = extras.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun AntiSplitFab3D(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    highlighted: Boolean,
    glowColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(17.dp)

    Box(
        modifier = Modifier
            .size(52.dp)
            .mtPressScale(interaction, pressedScale = 0.90f)
            .shadow(
                elevation = if (highlighted) 5.dp else 2.dp,
                shape = shape
            )
            .clip(shape)
            .background(
                if (highlighted) {
                    Brush.linearGradient(listOf(glowColor, extras.secondaryGlow))
                } else {
                    Brush.verticalGradient(listOf(extras.surfaceElevated, extras.surface))
                }
            )
            .border(
                width = if (highlighted) 1.3.dp else 1.dp,
                color = if (highlighted) Color.White.copy(alpha = 0.4f) else extras.border,
                shape = shape
            )
            .clickable(
                enabled = active,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                highlighted -> extras.background
                active -> extras.textPrimary
                else -> extras.textMuted
            },
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun AntiSplitAmbientHalo(
    stateGlow: Color,
    isDark: Boolean,
    animateMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val scaleState = if (animateMotion) {
        val transition = rememberInfiniteTransition(label = "antisplit_halo")
        transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "halo_scale"
        )
    } else {
        null
    }
    val glowAlpha = if (isDark) 0.22f else 0.14f
    Canvas(modifier = modifier) {
        val scale = scaleState?.value ?: 1f
        val radius = size.minDimension * 0.72f * scale
        val center = Offset(size.width * 0.5f, size.height * 0.42f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(stateGlow.copy(alpha = glowAlpha), Color.Transparent),
                center = center,
                radius = radius
            ),
            center = center,
            radius = radius
        )
    }
}

@Composable
private fun AntiSplitFloatingHeroLogo(
    stateGlow: Color,
    animateMotion: Boolean
) {
    val extras = LocalNeonExtras.current
    val floatState = if (animateMotion) {
        val transition = rememberInfiniteTransition(label = "antisplit_float")
        transition.animateFloat(
            initialValue = -4f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "emblem_float"
        )
    } else {
        null
    }
    val shape = remember { RoundedCornerShape(22.dp) }
    val bgBrush = remember(extras.surfaceElevated, extras.surface) {
        Brush.linearGradient(colors = listOf(extras.surfaceElevated, extras.surface))
    }
    val borderBrush = remember(stateGlow, extras.secondaryGlow, extras.primaryGlow) {
        Brush.linearGradient(
            colors = listOf(
                stateGlow,
                extras.secondaryGlow,
                extras.primaryGlow.copy(alpha = 0.6f)
            )
        )
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(74.dp)
            .graphicsLayer {
                translationY = (floatState?.value ?: 0f).dp.toPx()
            }
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .shadow(elevation = 6.dp, shape = shape)
                .clip(shape)
                .background(bgBrush)
                .border(width = 1.8.dp, brush = borderBrush, shape = shape),
            contentAlignment = Alignment.Center
        ) {
            val cachedLogo = com.example.ui.components.rememberCachedLogo(R.drawable.apksplit_app_logo, 256)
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
}

@Composable
private fun LiquidGlassCompletionDialog(
    fileName: String,
    folderPath: String,
    onInstall: () -> Unit,
    onViewLog: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val animate = extras.animationMode != AnimationMode.MINIMAL
    var entered by remember { mutableStateOf(!animate) }
    LaunchedEffect(Unit) { entered = true }

    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.88f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "glass_popup_scale"
    )
    val rotX by animateFloatAsState(
        targetValue = if (entered) 0f else 14f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 320f),
        label = "glass_popup_rot"
    )
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "glass_popup_alpha"
    )

    val cardShape = RoundedCornerShape(26.dp)
    val glassFill = if (extras.isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xE011192E),
                Color(0xD80A1020),
                Color(0xE015112C)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xF5FFFFFF),
                Color(0xEEF2F7FF),
                Color(0xF2F7F4FF)
            )
        )
    }
    val rimBorder = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (extras.isDark) 0.45f else 0.96f),
            extras.primaryGlow.copy(alpha = 0.65f),
            extras.secondaryGlow.copy(alpha = 0.58f),
            extras.successGlow.copy(alpha = 0.48f)
        )
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationX = rotX
                    cameraDistance = 16f * density
                    this.alpha = alpha
                }
                .shadow(elevation = 16.dp, shape = cardShape)
                .clip(cardShape)
                .background(glassFill)
                .border(1.3.dp, rimBorder, cardShape)
                .padding(20.dp)
                .testTag("antisplit_completion_popup")
        ) {
            // Subtle top liquid specular sheen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (extras.isDark) 0.10f else 0.65f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Success orb badge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    extras.successGlow.copy(alpha = 0.28f),
                                    extras.primaryGlow.copy(alpha = 0.12f)
                                )
                            )
                        )
                        .border(
                            1.4.dp,
                            Brush.linearGradient(listOf(extras.successGlow, extras.primaryGlow)),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Completed",
                        tint = extras.successGlow,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = "AntiSplit Completed",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = extras.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Your merged APK file is ready in this folder:",
                    fontSize = 12.5.sp,
                    color = extras.textMuted,
                    textAlign = TextAlign.Center
                )

                // File & folder glass card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (extras.isDark) Color(0x80070B14) else Color(0xB8FFFFFF)
                        )
                        .border(
                            0.9.dp,
                            extras.primaryGlow.copy(alpha = 0.32f),
                            RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = extras.primaryGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = fileName,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = extras.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = extras.secondaryGlow,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(15.dp)
                        )
                        Text(
                            text = folderPath,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = extras.textMuted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Actions row (all 48.dp+ touch targets)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onViewLog,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("antisplit_popup_view_log_btn")
                    ) {
                        Text(
                            text = "View Log",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = extras.secondaryGlow
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("antisplit_popup_ok_btn")
                    ) {
                        Text(
                            text = "OK",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = extras.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = onInstall,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extras.primaryGlow,
                            contentColor = extras.background
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("antisplit_popup_install_btn")
                    ) {
                        Text(
                            text = "Install",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}


