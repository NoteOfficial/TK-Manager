package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ApkFunctionSuiteEngine
import com.example.core.ApkSignerEngine
import com.example.i18n.AppStrings
import com.example.ui.components.Neon3DCard
import com.example.ui.components.NeonSegmentBar
import com.example.ui.components.ProceduralBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.ApkSplitSuiteController
import com.example.viewmodel.ApkSplitSuiteState
import com.example.viewmodel.InstalledAppItem
import com.example.viewmodel.MainUiState
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ApkSplitScreen(
    uiState: MainUiState,
    suiteState: ApkSplitSuiteState,
    suiteController: ApkSplitSuiteController,
    strings: AppStrings,
    onSelectSegment: (Int) -> Unit,
    onImportViaSaf: () -> Unit,
    onJumpToWorkspacePicker: () -> Unit,
    onToggleSplitId: (String) -> Unit,
    onUpdateOutputName: (String) -> Unit,
    onToggleAutoSign: (Boolean) -> Unit,
    onRunSplitMerge: () -> Unit,
    onInstallApk: (List<String>, String) -> Unit,
    onInspectApk: (String) -> Unit,
    onSignApk: (String) -> Unit,
    onOpenApkEntry: (String, String) -> Unit,
    onLoadInstalledAppSplits: (InstalledAppItem) -> Unit,
    onUpdateAppSearch: (String) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit,
    onRefreshApps: () -> Unit,
    onExportApp: (InstalledAppItem) -> Unit
) {
    val extras = LocalNeonExtras.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.background)
    ) {
        NeonSegmentBar(
            items = listOf(
                strings.segmentSplitMerger,
                strings.segmentFunctions,
                strings.segmentApkInspector,
                strings.segmentInstalledApps
            ),
            selectedIndex = uiState.apkSplitSegment,
            onSelect = onSelectSegment
        )

        when (uiState.apkSplitSegment) {
            0 -> SplitMergerPane(
                uiState = uiState,
                suiteState = suiteState,
                suiteController = suiteController,
                strings = strings,
                onImportViaSaf = onImportViaSaf,
                onJumpToWorkspacePicker = onJumpToWorkspacePicker,
                onToggleSplitId = onToggleSplitId,
                onUpdateOutputName = onUpdateOutputName,
                onToggleAutoSign = onToggleAutoSign,
                onRunSplitMerge = onRunSplitMerge,
                onInstallApk = onInstallApk,
                onInspectApk = onInspectApk
            )
            1 -> ApkFunctionSuitePane(
                uiState = uiState,
                suiteState = suiteState,
                suiteController = suiteController,
                strings = strings,
                onImportViaSaf = onImportViaSaf,
                onJumpToWorkspacePicker = onJumpToWorkspacePicker,
                onSignApk = onSignApk
            )
            2 -> ApkInspectorPane(
                uiState = uiState,
                strings = strings,
                onJumpToWorkspacePicker = onJumpToWorkspacePicker,
                onImportViaSaf = onImportViaSaf,
                onSignApk = onSignApk,
                onInstallApk = { p -> onInstallApk(listOf(p), File(p).name) },
                onOpenApkEntry = onOpenApkEntry
            )
            else -> InstalledAppsPane(
                uiState = uiState,
                strings = strings,
                onUpdateSearch = onUpdateAppSearch,
                onToggleSystemApps = onToggleSystemApps,
                onRefresh = onRefreshApps,
                onExportApp = onExportApp,
                onInspectApk = onInspectApk,
                onMergeAppSplits = onLoadInstalledAppSplits
            )
        }
    }
}

@Composable
private fun SplitMergerPane(
    uiState: MainUiState,
    suiteState: ApkSplitSuiteState,
    suiteController: ApkSplitSuiteController,
    strings: AppStrings,
    onImportViaSaf: () -> Unit,
    onJumpToWorkspacePicker: () -> Unit,
    onToggleSplitId: (String) -> Unit,
    onUpdateOutputName: (String) -> Unit,
    onToggleAutoSign: (Boolean) -> Unit,
    onRunSplitMerge: () -> Unit,
    onInstallApk: (List<String>, String) -> Unit,
    onInspectApk: (String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val analysis = uiState.bundleAnalysis

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Neon3DCard(taskState = uiState.taskState, cornerRadius = 16.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.segmentSplitMerger, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                    Text(strings.installPriorityHint, style = MaterialTheme.typography.bodySmall, color = extras.primaryGlow)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onImportViaSaf,
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("split_import_saf_btn")
                        ) {
                            Icon(Icons.Filled.FileOpen, contentDescription = null, tint = extras.background, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.importViaSaf, color = extras.background, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onJumpToWorkspacePicker,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("split_pick_workspace_btn")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.pickBundleOrApks, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        if (analysis == null || !analysis.valid) {
            item {
                Neon3DCard(cornerRadius = 14.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.MergeType, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(36.dp))
                        Text(
                            text = analysis?.errorMessage?.ifEmpty { strings.noSplitsLoaded } ?: strings.noSplitsLoaded,
                            style = MaterialTheme.typography.bodyMedium,
                            color = extras.textMuted
                        )
                    }
                }
            }
        } else {
            item {
                Neon3DCard(taskState = TaskVisualState.SUCCESS, cornerRadius = 14.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = analysis.detectedPackage.ifEmpty { analysis.sourceDescription },
                            style = MaterialTheme.typography.titleSmall,
                            color = extras.primaryGlow
                        )
                        Text(
                            text = "${analysis.splits.size} split APKs detected • Version ${analysis.detectedVersion.ifEmpty { "-" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.textMuted
                        )
                        OutlinedTextField(
                            value = uiState.mergeOutputName,
                            onValueChange = onUpdateOutputName,
                            label = { Text("Output APK Name (/Merged/)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column {
                            Text("ZIP Compression Level: ${suiteState.zipCompressionLevel}", fontSize = 12.sp, color = extras.textPrimary)
                            Slider(
                                value = suiteState.zipCompressionLevel.toFloat(),
                                onValueChange = { suiteController.setCompressionLevel(it.roundToInt()) },
                                valueRange = 0f..9f,
                                steps = 8
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Clean split & tracking meta-data", style = MaterialTheme.typography.bodyMedium, color = extras.textPrimary)
                            Switch(checked = suiteState.cleanSplitAttributes, onCheckedChange = suiteController::setCleanSplitAttributes)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.autoSignMerged, style = MaterialTheme.typography.bodyMedium, color = extras.textPrimary)
                                Text(
                                    text = if (uiState.autoSignMerged) "${suiteState.selectedScheme.label} • Key: ${suiteState.selectedKeyProfileId}" else "Unsigned output (for patching)",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = extras.secondaryGlow
                                )
                            }
                            Switch(checked = uiState.autoSignMerged, onCheckedChange = onToggleAutoSign)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRunSplitMerge,
                                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("run_split_merge_btn")
                            ) {
                                Icon(Icons.Filled.Build, contentDescription = null, tint = extras.background, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.mergeToUniversalApk, color = extras.background, fontWeight = FontWeight.Bold)
                            }
                            if (uiState.splitInputPaths.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { onInstallApk(uiState.splitInputPaths, analysis.sourceDescription) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.installApk)
                                }
                            }
                        }
                    }
                }
            }

            items(analysis.splits, key = { it.id }) { split ->
                val checked = split.id in uiState.selectedSplitIds
                Neon3DCard(cornerRadius = 12.dp, onClick = { onToggleSplitId(split.id) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProceduralBadge(
                            letter = when (split.category) {
                                "BASE" -> "M"
                                "ABI" -> "C"
                                "DENSITY", "LANG" -> "S"
                                else -> "F"
                            },
                            sizeDp = 30.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(split.displayName, fontWeight = FontWeight.SemiBold, color = extras.textPrimary, fontSize = 13.5.sp)
                            Text(
                                text = "${split.category} • ${Formatter.formatFileSize(context, split.sizeBytes)}",
                                fontSize = 11.5.sp,
                                color = extras.textMuted
                            )
                        }
                        Checkbox(checked = checked, onCheckedChange = { onToggleSplitId(split.id) })
                    }
                }
            }
        }

        // Live Execution Console
        item {
            Neon3DCard(
                taskState = if (suiteState.isRunning) TaskVisualState.RUNNING else uiState.taskState,
                cornerRadius = 14.dp
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.liveConsoleTitle, style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(suiteState.liveConsoleLogs.joinToString("\n")))
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = strings.copyConsole, tint = extras.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { suiteController.clearConsole() }) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = strings.clearConsole, tint = extras.warningGlow, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (suiteState.isRunning || suiteState.mergeProgress > 0f) {
                        LinearProgressIndicator(
                            progress = { suiteState.mergeProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                            color = extras.primaryGlow,
                            trackColor = extras.border
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 90.dp, max = 210.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(extras.background.copy(alpha = 0.85f))
                            .border(1.dp, extras.border, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (suiteState.liveConsoleLogs.isEmpty()) {
                            Text("Awaiting ApkSplit execution...", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.textMuted)
                        } else {
                            suiteState.liveConsoleLogs.takeLast(14).forEach { line ->
                                Text(
                                    text = line,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = if (line.contains("ERROR") || line.contains("FAILED")) extras.warningGlow else extras.successGlow
                                )
                            }
                        }
                    }
                }
            }
        }

        uiState.lastMergeResult?.takeIf { it.success }?.let { res ->
            item {
                Neon3DCard(taskState = TaskVisualState.SUCCESS, cornerRadius = 14.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Merged Output Ready (${res.schemeUsed})", style = MaterialTheme.typography.titleSmall, color = extras.successGlow)
                        Text(res.outputApkPath, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onInstallApk(listOf(res.outputApkPath), File(res.outputApkPath).name) },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(strings.installApk, color = extras.background, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onInspectApk(res.outputApkPath) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(strings.inspectApk)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkFunctionSuitePane(
    uiState: MainUiState,
    suiteState: ApkSplitSuiteState,
    suiteController: ApkSplitSuiteController,
    strings: AppStrings,
    onImportViaSaf: () -> Unit,
    onJumpToWorkspacePicker: () -> Unit,
    onSignApk: (String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val targetApk = suiteState.functionTargetApkPath.ifEmpty {
        uiState.inspectedApkReport?.apkPath.orEmpty()
    }
    val hasTarget = targetApk.isNotEmpty() && File(targetApk).exists()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Target APK selector card
        item {
            Neon3DCard(taskState = if (hasTarget) TaskVisualState.SUCCESS else TaskVisualState.IDLE, cornerRadius = 16.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Target APK", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow, modifier = Modifier.weight(1f))
                        TextButton(onClick = onImportViaSaf) {
                            Text("SAF")
                        }
                        TextButton(onClick = onJumpToWorkspacePicker) {
                            Text("TK Manager")
                        }
                    }
                    Text(
                        text = if (hasTarget) targetApk else "No APK selected. Pick via SAF or TK Manager.",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = if (hasTarget) extras.textPrimary else extras.textMuted
                    )
                }
            }
        }

        // Signing & Keystore Configuration (apksig + Named Keys + MANAGE)
        item {
            Neon3DCard(cornerRadius = 16.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Signing (apksig)", style = MaterialTheme.typography.titleSmall, color = extras.textPrimary, modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = { suiteController.setKeystoreManagerVisible(true) },
                            modifier = Modifier.height(48.dp).testTag("open_keystore_manager_btn")
                        ) {
                            Text(strings.keystoreManager, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text("Scheme", fontSize = 12.sp, color = extras.textMuted)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ApkSignerEngine.SignScheme.entries.forEach { scheme ->
                            FilterChip(
                                selected = suiteState.selectedScheme == scheme,
                                onClick = { suiteController.selectSignScheme(scheme) },
                                label = { Text(scheme.label, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    Text("Key Profile", fontSize = 12.sp, color = extras.textMuted)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suiteState.keyProfiles.forEach { kp ->
                            FilterChip(
                                selected = suiteState.selectedKeyProfileId == kp.id,
                                onClick = { suiteController.selectKeyProfile(kp.id) },
                                label = { Text(kp.displayName, fontSize = 12.sp) }
                            )
                        }
                    }

                    Button(
                        onClick = { if (hasTarget) onSignApk(targetApk) },
                        enabled = hasTarget,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_with_apksig_btn")
                    ) {
                        Icon(Icons.Filled.Verified, contentDescription = null, tint = extras.background)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Target APK (${suiteState.selectedScheme.label})", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Safe APK Size Compressor
        item {
            Neon3DCard(cornerRadius = 16.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Compress, contentDescription = null, tint = extras.secondaryGlow)
                        Text(strings.safeCompressorTitle, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                    }
                    Text(
                        text = "Preserves AndroidManifest.xml, STORED resources.arsc, classes*.dex, and required .so libs. Outputs to /Compressed/ with real MB & % report.",
                        fontSize = 11.5.sp,
                        color = extras.textMuted
                    )
                    Text("Deflate Level: ${suiteState.compressorLevel}", fontSize = 12.sp, color = extras.textPrimary)
                    Slider(
                        value = suiteState.compressorLevel.toFloat(),
                        onValueChange = { suiteController.setCompressorLevel(it.roundToInt()) },
                        valueRange = 1f..9f,
                        steps = 7
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Auto-sign compressed APK", fontSize = 13.sp, color = extras.textPrimary)
                        Switch(checked = suiteState.compressorAutoSign, onCheckedChange = suiteController::setCompressorAutoSign)
                    }
                    Button(
                        onClick = { if (hasTarget) suiteController.runSafeCompressor(targetApk) },
                        enabled = hasTarget,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.secondaryGlow),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("safe_compress_apk_btn")
                    ) {
                        Text("Run Safe APK Compressor", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // APK Function Suite Grid
        item {
            Neon3DCard(cornerRadius = 16.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("APK Function Suite (Atomic Pipeline)", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)

                    FunctionActionRow(
                        leftLabel = "Clone APK",
                        rightLabel = "Optimize APK",
                        enabled = hasTarget,
                        onLeft = { suiteController.openCloneDialog(true) },
                        onRight = { suiteController.runOptimizeApk(targetApk) }
                    )
                    FunctionActionRow(
                        leftLabel = "Dex Redivision",
                        rightLabel = "Dex Anti-Confusion",
                        enabled = hasTarget,
                        onLeft = { suiteController.openDexRedivDialog(true) },
                        onRight = { suiteController.runDexAntiConfusion(targetApk, antiConfusion = true, decryptStrings = false) }
                    )
                    FunctionActionRow(
                        leftLabel = "Decrypt Dex Strings",
                        rightLabel = "Res Confusion",
                        enabled = hasTarget,
                        onLeft = { suiteController.runDexAntiConfusion(targetApk, antiConfusion = false, decryptStrings = true) },
                        onRight = { suiteController.runResourcesOp(targetApk, ApkFunctionSuiteEngine.ResourceOpMode.CONFUSION) }
                    )
                    FunctionActionRow(
                        leftLabel = "Res Anti-Confusion",
                        rightLabel = "Res Minification",
                        enabled = hasTarget,
                        onLeft = { suiteController.runResourcesOp(targetApk, ApkFunctionSuiteEngine.ResourceOpMode.ANTI_CONFUSION) },
                        onRight = { suiteController.runResourcesOp(targetApk, ApkFunctionSuiteEngine.ResourceOpMode.MINIFICATION) }
                    )
                    FunctionActionRow(
                        leftLabel = "Xml Batch Replace",
                        rightLabel = "Xml Translation",
                        enabled = hasTarget,
                        onLeft = { suiteController.openXmlBatchDialog(true) },
                        onRight = { suiteController.openXmlBatchDialog(true) }
                    )
                    FunctionActionRow(
                        leftLabel = "Data Multiplexing",
                        rightLabel = "Inject DocProvider",
                        enabled = hasTarget,
                        onLeft = { suiteController.runApkDataMultiplexing(targetApk) },
                        onRight = { suiteController.openInjectDialog("DOC_PROVIDER") }
                    )
                    FunctionActionRow(
                        leftLabel = "Inject Logging",
                        rightLabel = "Kill Sig Verify (Test)",
                        enabled = hasTarget,
                        onLeft = { suiteController.openInjectDialog("LOGGING") },
                        onRight = { suiteController.openKillSigDialog(true) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FunctionActionRow(
    leftLabel: String,
    rightLabel: String,
    enabled: Boolean,
    onLeft: () -> Unit,
    onRight: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onLeft,
            enabled = enabled,
            modifier = Modifier.weight(1f).height(48.dp)
        ) {
            Text(leftLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
        }
        OutlinedButton(
            onClick = onRight,
            enabled = enabled,
            modifier = Modifier.weight(1f).height(48.dp)
        ) {
            Text(rightLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ApkInspectorPane(
    uiState: MainUiState,
    strings: AppStrings,
    onJumpToWorkspacePicker: () -> Unit,
    onImportViaSaf: () -> Unit,
    onSignApk: (String) -> Unit,
    onInstallApk: (String) -> Unit,
    onOpenApkEntry: (String, String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val report = uiState.inspectedApkReport
    val listing = uiState.archiveListing
    var entryFilter by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (report == null && listing == null) {
            item {
                Neon3DCard(cornerRadius = 16.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Android, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(38.dp))
                        Text(strings.pickApkToInspect, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onImportViaSaf,
                                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(strings.importViaSaf, color = extras.background, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = onJumpToWorkspacePicker, modifier = Modifier.height(48.dp)) {
                                Text(strings.tabTkManager)
                            }
                        }
                    }
                }
            }
        }

        if (report != null && report.valid) {
            val manifest = report.manifest
            val sig = report.signature
            item {
                Neon3DCard(taskState = TaskVisualState.SUCCESS, cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = manifest?.packageName?.ifEmpty { File(report.apkPath).name } ?: File(report.apkPath).name,
                            style = MaterialTheme.typography.titleMedium,
                            color = extras.primaryGlow
                        )
                        Text(
                            text = "v${manifest?.versionName ?: "?"} (${manifest?.versionCode ?: 0}) • minSdk ${manifest?.minSdk ?: "?"} • targetSdk ${manifest?.targetSdk ?: "?"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.textPrimary
                        )
                        Text(
                            text = "Size: ${Formatter.formatFileSize(context, report.fileSize)} • DEX: ${report.dexFiles.size} • Entries: ${report.totalEntries}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.textMuted
                        )
                        if (report.abiLibs.isNotEmpty()) {
                            Text(
                                text = "Native ABIs: ${report.abiLibs.joinToString()}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                color = extras.secondaryGlow
                            )
                        }
                        if (sig != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    Icons.Filled.Verified,
                                    contentDescription = null,
                                    tint = if (sig.isSigned) extras.successGlow else extras.warningGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${sig.schemeSummary}${if (sig.sha256Fingerprint.isNotEmpty()) " • ${sig.sha256Fingerprint.take(16)}..." else ""}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp,
                                    color = if (sig.isSigned) extras.successGlow else extras.warningGlow
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onOpenApkEntry(report.apkPath, "AndroidManifest.xml") },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("view_axml_btn")
                            ) {
                                Text(strings.viewAxml, color = extras.background, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            if (report.dexFiles.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { onOpenApkEntry(report.apkPath, report.dexFiles.first()) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("view_dex_btn")
                                ) {
                                    Text(strings.viewDexSmali, maxLines = 1)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onSignApk(report.apkPath) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.signApk, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onInstallApk(report.apkPath) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.installApk, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (listing != null && listing.valid) {
            item {
                OutlinedTextField(
                    value = entryFilter,
                    onValueChange = { entryFilter = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Filter ${listing.entries.size} entries (e.g. classes.dex, AndroidManifest.xml)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            val filtered = listing.entries.filter {
                !it.isDirectory && (entryFilter.isBlank() || it.name.contains(entryFilter, ignoreCase = true))
            }.take(250)

            items(filtered, key = { it.name }) { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(extras.surface)
                        .border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
                        .clickable { onOpenApkEntry(listing.archivePath, entry.name) }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProceduralBadge(letter = entry.badge, sizeDp = 28.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.name,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatter.formatFileSize(context, entry.sizeBytes)} • CRC ${java.lang.Long.toHexString(entry.crc32)}",
                            fontSize = 10.5.sp,
                            color = extras.textMuted
                        )
                    }
                    Icon(Icons.Filled.Code, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun InstalledAppsPane(
    uiState: MainUiState,
    strings: AppStrings,
    onUpdateSearch: (String) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onExportApp: (InstalledAppItem) -> Unit,
    onInspectApk: (String) -> Unit,
    onMergeAppSplits: (InstalledAppItem) -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val filtered = remember(uiState.installedApps, uiState.appSearchQuery, uiState.includeSystemApps) {
        uiState.installedApps.filter { app ->
            (uiState.includeSystemApps || !app.isSystem) &&
                (uiState.appSearchQuery.isBlank() ||
                    app.label.contains(uiState.appSearchQuery, ignoreCase = true) ||
                    app.packageName.contains(uiState.appSearchQuery, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = uiState.appSearchQuery,
                onValueChange = onUpdateSearch,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(strings.searchAppsHint) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh Apps", tint = extras.primaryGlow)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !uiState.includeSystemApps,
                onClick = { onToggleSystemApps(false) },
                label = { Text(strings.filterUserApps) }
            )
            FilterChip(
                selected = uiState.includeSystemApps,
                onClick = { onToggleSystemApps(true) },
                label = { Text(strings.filterSystemApps) }
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "${filtered.size} apps",
                style = MaterialTheme.typography.bodySmall,
                color = extras.textMuted,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }

        if (uiState.isLoadingApps) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = extras.primaryGlow)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    Neon3DCard(cornerRadius = 12.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DrawableIconPreview(app.icon, modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = extras.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = extras.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "v${app.versionName} • ${Formatter.formatFileSize(context, app.totalSizeBytes)}${if (app.splitCount > 0) " • ${app.splitCount + 1} splits" else ""}",
                                    fontSize = 11.sp,
                                    color = if (app.splitCount > 0) extras.secondaryGlow else extras.textMuted
                                )
                            }
                            if (app.splitCount > 0) {
                                IconButton(onClick = { onMergeAppSplits(app) }) {
                                    Icon(Icons.AutoMirrored.Filled.MergeType, contentDescription = strings.mergeSplit, tint = extras.secondaryGlow)
                                }
                            }
                            IconButton(onClick = { app.appInfo.sourceDir?.let(onInspectApk) }) {
                                Icon(Icons.Filled.Code, contentDescription = strings.inspectApk, tint = extras.primaryGlow)
                            }
                            IconButton(onClick = { onExportApp(app) }) {
                                Icon(Icons.Filled.Download, contentDescription = strings.extractToApks, tint = extras.successGlow)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawableIconPreview(drawable: Drawable?, modifier: Modifier = Modifier) {
    val bitmap = remember(drawable) {
        drawable?.let { d ->
            if (d is BitmapDrawable && d.bitmap != null) {
                d.bitmap
            } else {
                val w = d.intrinsicWidth.coerceIn(48, 96)
                val h = d.intrinsicHeight.coerceIn(48, 96)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                d.setBounds(0, 0, c.width, c.height)
                d.draw(c)
                bmp
            }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = modifier.clip(RoundedCornerShape(8.dp))
        )
    } else {
        Icon(Icons.Filled.Android, contentDescription = null, modifier = modifier)
    }
}
