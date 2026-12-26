package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.DexDiffEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class DexDiffTab { CLASSES, METHODS, STRINGS }

@Composable
fun DexDiffModal(
    leftPath: String,
    rightPath: String,
    exportDir: File,
    onDismiss: () -> Unit,
    onNotice: (String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<DexDiffEngine.DexDiffReport?>(null) }
    var activeTab by remember { mutableStateOf(DexDiffTab.CLASSES) }
    var exporting by remember { mutableStateOf(false) }

    LaunchedEffect(leftPath, rightPath) {
        report = withContext(Dispatchers.IO) {
            DexDiffEngine.compare(File(leftPath), File(rightPath))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler { onDismiss() }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(extras.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surface)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("dex_diff_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close DEX diff", tint = extras.textPrimary)
                }
                Icon(Icons.Filled.CompareArrows, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("DEX Comparison", color = extras.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${File(leftPath).name} vs ${File(rightPath).name}",
                        color = extras.textMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        if (!exporting) {
                            exporting = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    DexDiffEngine.exportDiffDexAndReport(File(leftPath), File(rightPath), exportDir)
                                }
                                exporting = false
                                onNotice(res.message)
                            }
                        }
                    },
                    modifier = Modifier.testTag("dex_diff_export")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Export diff DEX", tint = extras.successGlow)
                }
            }
            HorizontalDivider(color = extras.border, thickness = 0.8.dp)

            val r = report
            if (r == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Comparing DEX structures...", color = extras.textMuted, fontSize = 12.sp)
                }
            } else if (!r.success) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(r.error, color = extras.warningGlow, fontSize = 12.sp)
                }
            } else {
                // Summary strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extras.surfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("v${r.leftVersion}→v${r.rightVersion} • ${r.elapsedMs}ms", color = extras.textMuted, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)
                    Text("+${r.addedClasses}  -${r.removedClasses}  ~${r.modifiedClasses} cls", color = extras.primaryGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                }
                // Tabs
                Row(
                    modifier = Modifier.fillMaxWidth().background(extras.surface).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DexDiffTab.entries.forEach { tab ->
                        val active = activeTab == tab
                        val count = when (tab) {
                            DexDiffTab.CLASSES -> r.classDiffs.size
                            DexDiffTab.METHODS -> r.methodDiffs.size
                            DexDiffTab.STRINGS -> r.stringDiffs.size
                        }
                        Surface(
                            color = if (active) extras.primaryGlow else extras.surfaceElevated,
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                .clickable { activeTab = tab }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                "${tab.name} ($count)",
                                color = if (active) extras.background else extras.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                val entries = when (activeTab) {
                    DexDiffTab.CLASSES -> r.classDiffs
                    DexDiffTab.METHODS -> r.methodDiffs
                    DexDiffTab.STRINGS -> r.stringDiffs
                }
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(entries) { e ->
                        val badgeColor = when (e.type) {
                            DexDiffEngine.ChangeType.ADDED -> extras.successGlow
                            DexDiffEngine.ChangeType.REMOVED -> extras.warningGlow
                            DexDiffEngine.ChangeType.MODIFIED -> extras.secondaryGlow
                        }
                        val mark = when (e.type) {
                            DexDiffEngine.ChangeType.ADDED -> "+"
                            DexDiffEngine.ChangeType.REMOVED -> "-"
                            DexDiffEngine.ChangeType.MODIFIED -> "~"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(mark, color = badgeColor, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, modifier = Modifier.width(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.symbol, color = extras.textPrimary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(e.detail, color = extras.textMuted, fontSize = 10.sp)
                            }
                        }
                        HorizontalDivider(color = extras.border, thickness = 0.4.dp)
                    }
                }
            }
        }
    }
}
