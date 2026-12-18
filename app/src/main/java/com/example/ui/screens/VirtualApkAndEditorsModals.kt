package com.example.ui.screens

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ApkSignerEngine
import com.example.core.SmaliDexEngine
import com.example.ui.components.Neon3DCard
import com.example.ui.components.Neon3DGlassDialog
import com.example.ui.components.NeonSegmentBar
import com.example.ui.components.ProceduralBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.BulkReplaceTarget
import com.example.viewmodel.DexEditorState
import com.example.viewmodel.DexEditorTab
import com.example.viewmodel.DexOpenMode
import com.example.viewmodel.PendingDexApkUpdate
import com.example.viewmodel.VirtualApkState
import java.io.File

@Composable
fun VirtualApkBrowserModal(
    state: VirtualApkState,
    onNavigateFolder: (String) -> Unit,
    onClose: () -> Unit,
    onFunctionSign: (String) -> Unit,
    onViewInspect: (String) -> Unit,
    onInstall: (String) -> Unit,
    onOpenManifest: (String) -> Unit,
    onOpenDexPrompt: (String, String) -> Unit,
    onOpenArscPrompt: (String) -> Unit,
    onOpenEntryBuffer: (String, String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val prefix = state.currentFolderPrefix

    val folderNames = remember(state.allEntries, prefix) {
        state.allEntries.asSequence()
            .filter { it.name.startsWith(prefix) && it.name.length > prefix.length }
            .mapNotNull {
                val rest = it.name.removePrefix(prefix)
                val slash = rest.indexOf('/')
                if (slash > 0) rest.substring(0, slash + 1) else null
            }.distinct().sorted().toList()
    }
    val directFiles = remember(state.allEntries, prefix) {
        state.allEntries.filter {
            !it.isDirectory && it.name.startsWith(prefix) &&
                !it.name.removePrefix(prefix).contains('/')
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = {
            if (prefix.isNotEmpty()) {
                val parent = prefix.dropLast(1).substringBeforeLast('/', "")
                onNavigateFolder(if (parent.isEmpty()) "" else "$parent/")
            } else onClose()
        })
        Surface(
            color = extras.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (prefix.isNotEmpty()) {
                            val parent = prefix.dropLast(1).substringBeforeLast('/', "")
                            onNavigateFolder(if (parent.isEmpty()) "" else "$parent/")
                        } else onClose()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(File(state.apkPath).name, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary, maxLines = 1)
                        Text("/$prefix", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.primaryGlow)
                    }
                }

                // FUNCTION / VIEW / INSTALL Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extras.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onFunctionSign(state.apkPath) },
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("FUNCTION", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onViewInspect(state.apkPath) },
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("VIEW", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onInstall(state.apkPath) },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Icon(Icons.Filled.InstallMobile, contentDescription = null, tint = extras.background, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("INSTALL", fontSize = 11.sp, color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = extras.border)

                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(folderNames, key = { "dir_$it" }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable { onNavigateFolder(prefix + folder) }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = extras.secondaryGlow, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(folder.dropLast(1), fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                        }
                        HorizontalDivider(color = extras.border.copy(alpha = 0.3f))
                    }
                    items(directFiles, key = { it.name }) { entry ->
                        val shortName = entry.name.removePrefix(prefix)
                        val isUpdatedDex = entry.name in state.updatedDexEntries
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(if (isUpdatedDex) extras.successGlow.copy(alpha = 0.14f) else extras.background)
                                .clickable {
                                    when {
                                        entry.name == "AndroidManifest.xml" -> onOpenManifest(state.apkPath)
                                        entry.name.matches(Regex("classes[0-9]*\\.dex")) -> onOpenDexPrompt(state.apkPath, entry.name)
                                        entry.name == "resources.arsc" -> onOpenArscPrompt(state.apkPath)
                                        else -> onOpenEntryBuffer(state.apkPath, entry.name)
                                    }
                                }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProceduralBadge(letter = entry.badge, sizeDp = 28.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        shortName,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.5.sp,
                                        color = if (isUpdatedDex) extras.successGlow else extras.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isUpdatedDex) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = extras.successGlow.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                "UPDATED",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = extras.successGlow,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(Formatter.formatFileSize(context, entry.sizeBytes), fontSize = 11.sp, color = extras.textMuted)
                            }
                        }
                        HorizontalDivider(color = extras.border.copy(alpha = 0.3f))
                    }
                }
            }
        }
    }
}

@Composable
fun DexOpenWithDialog(
    onSelectMode: (DexOpenMode) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val options = listOf(
        DexOpenMode.DEX_EDITOR_PLUS to "Dex Editor plus",
        DexOpenMode.DEX_EDITOR to "Dex Editor",
        DexOpenMode.REPAIR_DEX to "Repair dex file",
        DexOpenMode.DEX_PROPERTY to "Dex property",
        DexOpenMode.DEX2JAR to "Dex2Jar",
        DexOpenMode.DEX2SMALI to "Dex2Smali",
        DexOpenMode.DECRYPT_DEX_STRINGS to "Decrypt dex strings",
        DexOpenMode.TRANSLATION_MODE to "Translation mode"
    )
    Neon3DGlassDialog(
        title = "Open DEX with...",
        subtitle = "Choose inspection or editor engine",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { (mode, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(extras.surfaceElevated.copy(alpha = 0.6f))
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, color = extras.textPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    }
}

@Composable
fun ArscOpenWithDialog(
    onOpenArsc: (translationMode: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val options = listOf(
        "Arsc Editor plus" to false,
        "Arsc Editor" to false,
        "Translation mode" to true,
        "Resource querier" to false
    )
    Neon3DGlassDialog(
        title = "Open resources.arsc with...",
        subtitle = "ARSC Resource Pool Tools",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { (label, trans) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(extras.surfaceElevated.copy(alpha = 0.6f))
                        .clickable { onOpenArsc(trans) }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, color = extras.textPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DexEditorPlusModal(
    state: DexEditorState,
    onSwitchDex: (String) -> Unit,
    onToggleMultiDex: (String) -> Unit,
    onSelectTab: (DexEditorTab) -> Unit,
    onOpenClass: (String) -> Unit,
    onSwitchSmaliTab: (Int) -> Unit,
    onCloseSmaliTab: (Int) -> Unit,
    onUpdateSmali: (String) -> Unit,
    onCompileSmali: () -> Unit,
    onUpdateCompileOpts: (String?, Boolean?, Boolean?, Boolean?, Boolean?, Boolean?) -> Unit,
    onSearchDex: (String, SmaliDexEngine.SearchScope, Boolean, Boolean, Boolean) -> Unit,
    onOpenBulkReplaceStrings: () -> Unit,
    onReloadStrings: () -> Unit,
    onToggleTranslationMode: () -> Unit,
    onQuickReplaceStrings: (String, String, Boolean) -> Unit,
    onUpdateStringTranslation: (String, String) -> Unit,
    onApplyTranslations: () -> Unit,
    onToggleAutoSign: () -> Unit,
    onUpdateSignSettings: (ApkSignerEngine.SignScheme, String) -> Unit,
    keyProfiles: List<ApkSignerEngine.KeyProfile>,
    onSaveAndExit: () -> Unit,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val model = state.modelInfo
    val methodCount = model?.methodCount ?: 0
    val methodRatio = (methodCount.toFloat() / SmaliDexEngine.DEX_METHOD_LIMIT.toFloat()).coerceIn(0f, 1f)
    var showCompileOpts by remember { mutableStateOf(false) }
    var showQuickReplace by remember { mutableStateOf(false) }
    var showSignSettings by remember { mutableStateOf(false) }
    var showNewSearchDialog by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { showExitConfirmDialog = true }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = { showExitConfirmDialog = true })
        Surface(
            color = extras.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showExitConfirmDialog = true }, modifier = Modifier.testTag("dex_editor_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dex Editor Plus • ${state.activeDexEntry}", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary, maxLines = 1)
                        Text(
                            "DEX ${model?.dexVersion ?: "?"} • Methods: $methodCount / ${SmaliDexEngine.DEX_METHOD_LIMIT}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = if (methodCount > 62000) extras.warningGlow else extras.primaryGlow
                        )
                    }
                    IconButton(onClick = { showCompileOpts = !showCompileOpts }) {
                        Icon(Icons.Filled.Build, contentDescription = "Compilation Options", tint = extras.secondaryGlow)
                    }
                    if (state.activeSmaliIndex in state.openSmaliTabs.indices) {
                        IconButton(onClick = onCompileSmali, modifier = Modifier.testTag("dex_compile_btn")) {
                            Icon(Icons.Filled.Save, contentDescription = "Compile Smali", tint = extras.successGlow)
                        }
                    }
                }

                // 65,536-method limit guard bar
                LinearProgressIndicator(
                    progress = { methodRatio },
                    color = if (methodCount > 60000) extras.warningGlow else extras.primaryGlow,
                    trackColor = extras.surfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(3.dp)
                )

                // MultiDex Switcher Strip
                if (state.availableDexEntries.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surfaceElevated)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.availableDexEntries.forEach { dexName ->
                            FilterChip(
                                selected = dexName == state.activeDexEntry,
                                onClick = { onSwitchDex(dexName) },
                                label = { Text(dexName, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                // Compilation Options Panel
                if (showCompileOpts) {
                    Neon3DCard(cornerRadius = 12.dp, modifier = Modifier.padding(8.dp)) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Compilation Options (dex 035–039)", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("035", "037", "038", "039").forEach { ver ->
                                    FilterChip(
                                        selected = state.dexVersionTarget == ver,
                                        onClick = { onUpdateCompileOpts(ver, null, null, null, null, null) },
                                        label = { Text(ver, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StripOptChip(".source", state.stripSource) { onUpdateCompileOpts(null, !state.stripSource, null, null, null, null) }
                                StripOptChip(".line", state.stripLine) { onUpdateCompileOpts(null, null, !state.stripLine, null, null, null) }
                                StripOptChip(".param", state.stripParam) { onUpdateCompileOpts(null, null, null, !state.stripParam, null, null) }
                                StripOptChip(".prologue", state.stripPrologue) { onUpdateCompileOpts(null, null, null, null, !state.stripPrologue, null) }
                                StripOptChip(".local", state.stripLocal) { onUpdateCompileOpts(null, null, null, null, null, !state.stripLocal) }
                            }
                        }
                    }
                }

                // Active Smali Editor OR Explorer/History/Search/Strings Tabs
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxSize()) {
                if (state.activeSmaliIndex in state.openSmaliTabs.indices) {
                    val activeTab = state.openSmaliTabs[state.activeSmaliIndex]
                    // C/F/M/S + SWITCH / CLOSE Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surface)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.openSmaliTabs.forEachIndexed { idx, sTab ->
                            val isAct = idx == state.activeSmaliIndex
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isAct) extras.primaryGlow.copy(alpha = 0.2f) else extras.surfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSwitchSmaliTab(idx) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProceduralBadge("C", sizeDp = 20.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(sTab.simpleName, fontSize = 11.5.sp, color = if (isAct) extras.primaryGlow else extras.textPrimary)
                                    IconButton(onClick = { onCloseSmaliTab(idx) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(14.dp), tint = extras.textMuted)
                                    }
                                }
                            }
                        }
                        OutlinedButton(onClick = { onSwitchSmaliTab(-1) }, modifier = Modifier.height(36.dp)) {
                            Text("SWITCH", fontSize = 11.sp)
                        }
                    }

                    // Syntax & Method Balance Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val syn = activeTab.syntaxCheck
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                if (syn.valid) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (syn.valid) extras.successGlow else extras.warningGlow,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (syn.valid) "Valid Smali • ${syn.methodOpenCount} method(s)" else syn.diagnostics.firstOrNull().orEmpty(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = if (syn.valid) extras.successGlow else extras.warningGlow
                            )
                        }
                    }

                    // Smali Line-Numbered Editor
                    val lines = remember(activeTab.smaliContent) { activeTab.smaliContent.split('\n') }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Column(
                            modifier = Modifier
                                .width(44.dp)
                                .background(extras.surface)
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            for (i in 1..lines.size.coerceAtMost(6000)) {
                                Text(
                                    text = i.toString(),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 18.sp,
                                    color = extras.textMuted,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                                .padding(8.dp)
                        ) {
                            BasicTextField(
                                value = activeTab.smaliContent,
                                onValueChange = onUpdateSmali,
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                    color = extras.textPrimary
                                ),
                                cursorBrush = SolidColor(extras.primaryGlow),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Smali Quick Insert Bar
                    val inserts = listOf(
                        "True" to "0x1",
                        "False" to "0x0",
                        "Null" to "const/4 v0, 0x0",
                        "Int Max" to "0x7fffffff",
                        "Long Max" to "0x7fffffffffffffffL",
                        "const/4" to "const/4 v0, 0x1",
                        "return-void" to "return-void",
                        "invoke-virtual" to "invoke-virtual {p0}, ",
                        "invoke-static" to "invoke-static {}, "
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .background(extras.surface)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        inserts.forEach { (label, snippet) ->
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(extras.surfaceElevated)
                                    .clickable { onUpdateSmali(activeTab.smaliContent + "\n    " + snippet) }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    NeonSegmentBar(
                        items = listOf("EXPLORER", "HISTORY", "SEARCH", "STRINGS"),
                        selectedIndex = state.activeTab.ordinal,
                        onSelect = { onSelectTab(DexEditorTab.entries[it]) }
                    )
                    when (state.activeTab) {
                        DexEditorTab.EXPLORER -> {
                            var clsFilter by remember { mutableStateOf("") }
                            val classes = remember(model, clsFilter) {
                                model?.classes.orEmpty().filter {
                                    clsFilter.isBlank() || it.descriptor.contains(clsFilter, true)
                                }.take(300)
                            }
                            OutlinedTextField(
                                value = clsFilter,
                                onValueChange = { clsFilter = it },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                placeholder = { Text("Filter ${model?.classCount ?: 0} classes...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(10.dp)
                            )
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(classes, key = { it.descriptor }) { cls ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clickable { onOpenClass(cls.descriptor) }
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ProceduralBadge("C", sizeDp = 26.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cls.simpleName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = extras.textPrimary)
                                            Text("${cls.packageName} • ${cls.methodCount}m / ${cls.fieldCount}f", fontSize = 11.sp, color = extras.textMuted)
                                        }
                                    }
                                    HorizontalDivider(color = extras.border.copy(alpha = 0.3f))
                                }
                            }
                        }

                        DexEditorTab.HISTORY -> {
                            LazyColumn(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(state.classHistory) { desc ->
                                    Neon3DCard(cornerRadius = 10.dp, onClick = { onOpenClass(desc) }) {
                                        Text(desc, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.primaryGlow, modifier = Modifier.padding(12.dp))
                                    }
                                }
                            }
                        }

                        DexEditorTab.SEARCH -> {
                            var q by remember { mutableStateOf(state.searchQuery) }
                            var sc by remember { mutableStateOf(state.searchScope) }
                            var mc by remember { mutableStateOf(state.searchMatchCase) }
                            var rx by remember { mutableStateOf(state.searchRegex) }
                            var ex by remember { mutableStateOf(state.searchExact) }

                            Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = { showNewSearchDialog = true },
                                        modifier = Modifier.weight(1f).height(44.dp).testTag("dex_new_search_btn")
                                    ) {
                                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Start a new search", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    Button(onClick = { onSearchDex(q, sc, mc, rx, ex) }, modifier = Modifier.height(44.dp)) {
                                        Text("Find")
                                    }
                                }
                                if (state.searchQuery.isNotEmpty()) {
                                    Text(
                                        "Query: \"${state.searchQuery}\" • ${state.searchScope.name} • ${state.searchHits.size} hit(s)",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.5.sp,
                                        color = extras.primaryGlow
                                    )
                                }
                                LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(state.searchHits) { hit ->
                                        Neon3DCard(
                                            cornerRadius = 10.dp,
                                            onClick = { if (hit.classDescriptor.isNotEmpty()) onOpenClass(hit.classDescriptor) }
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text("${hit.location} • ${hit.classDescriptor}", fontSize = 11.sp, color = extras.primaryGlow)
                                                Text(hit.preview, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.textPrimary, maxLines = 2)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        DexEditorTab.STRINGS -> {
                            var sFilter by remember { mutableStateOf("") }
                            val strs = remember(model, sFilter) {
                                model?.strings.orEmpty().filter {
                                    sFilter.isBlank() || it.contains(sFilter, true)
                                }.take(300)
                            }
                            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = sFilter,
                                    onValueChange = { sFilter = it },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    placeholder = { Text("Filter ${model?.stringCount ?: 0} DEX strings...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = onReloadStrings,
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reload", fontSize = 11.5.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { showQuickReplace = true },
                                        modifier = Modifier.height(40.dp).testTag("dex_quick_replace_btn")
                                    ) {
                                        Icon(Icons.Filled.FindReplace, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Replace", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = onOpenBulkReplaceStrings,
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Text("Bulk Replace", fontSize = 11.5.sp)
                                    }
                                    FilterChip(
                                        selected = state.translationMode,
                                        onClick = onToggleTranslationMode,
                                        leadingIcon = { Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Edit Mode", fontSize = 11.sp) }
                                    )
                                    if (state.stringEdits.isNotEmpty()) {
                                        Button(
                                            onClick = onApplyTranslations,
                                            colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                                            modifier = Modifier.height(40.dp).testTag("dex_apply_strings_btn")
                                        ) {
                                            Text("Apply changes (${state.stringEdits.size})", color = extras.background, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                // Modified / Total replaced status counter
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (state.modifiedStrings.isNotEmpty() || state.stringEdits.isNotEmpty()) {
                                        extras.successGlow.copy(alpha = 0.14f)
                                    } else extras.surfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            if (state.modifiedStrings.isNotEmpty() || state.stringEdits.isNotEmpty()) extras.successGlow.copy(alpha = 0.45f) else extras.border,
                                            RoundedCornerShape(8.dp)
                                        )
                                ) {
                                    Text(
                                        text = "Modified: ${state.modifiedStrings.size + state.stringEdits.size} • Total replaced: ${state.totalReplacedCount}" +
                                            if (state.lastBackupPath.isNotEmpty()) " • .bak saved" else "",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (state.modifiedStrings.isNotEmpty() || state.stringEdits.isNotEmpty()) extras.successGlow else extras.textMuted,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }

                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(strs) { str ->
                                        val isPendingEdit = state.stringEdits.containsKey(str)
                                        val isAppliedModified = str in state.modifiedStrings
                                        val highlight = isPendingEdit || isAppliedModified
                                        val hlColor = if (isPendingEdit) extras.warningGlow else extras.successGlow

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (highlight) hlColor.copy(alpha = 0.1f) else extras.background)
                                                .then(
                                                    if (highlight) Modifier.border(0.8.dp, hlColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                                    else Modifier
                                                )
                                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                        ) {
                                            if (highlight) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.padding(bottom = 2.dp)
                                                ) {
                                                    Surface(
                                                        color = hlColor.copy(alpha = 0.2f),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = if (isPendingEdit) "PENDING" else "EDITED",
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = hlColor,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                    if (isPendingEdit) {
                                                        Text(
                                                            text = "→ ${state.stringEdits[str].orEmpty()}",
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontSize = 10.sp,
                                                            color = extras.primaryGlow,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                            if (state.translationMode) {
                                                val edited = state.stringEdits[str] ?: str
                                                Text(str, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textMuted, maxLines = 2)
                                                Spacer(modifier = Modifier.height(3.dp))
                                                OutlinedTextField(
                                                    value = edited,
                                                    onValueChange = { onUpdateStringTranslation(str, it) },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            } else {
                                                Text(
                                                    text = str,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 11.5.sp,
                                                    color = if (highlight) hlColor else extras.textPrimary,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = extras.border.copy(alpha = 0.22f))
                                    }
                                }
                            }
                        }
                    }
                }
                } // end inner Column
                } // end weight(1f) Box

                // Persistent DEX Editor Plus Bottom Workflow Bar (AUTO SIGN + Long-Press Key Settings | SAVE AND EXIT)
                HorizontalDivider(color = extras.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extras.surface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (state.autoSignOnSave) extras.primaryGlow.copy(alpha = 0.16f) else extras.surfaceElevated,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                1.2.dp,
                                if (state.autoSignOnSave) extras.primaryGlow else extras.border,
                                RoundedCornerShape(10.dp)
                            )
                            .combinedClickable(
                                onClick = onToggleAutoSign,
                                onLongClick = { showSignSettings = true }
                            )
                            .testTag("dex_auto_sign_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.Security,
                                contentDescription = "AUTO SIGN",
                                tint = if (state.autoSignOnSave) extras.primaryGlow else extras.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.autoSignOnSave) "AUTO SIGN: ON" else "AUTO SIGN: OFF",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (state.autoSignOnSave) extras.primaryGlow else extras.textMuted,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${state.signScheme.label} • Hold for keys",
                                    fontSize = 9.5.sp,
                                    color = extras.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onSaveAndExit,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(48.dp)
                            .testTag("dex_save_and_exit_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, tint = extras.background, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SAVE AND EXIT", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    // Quick Find & Replace 3D Glass Dialog
    if (showQuickReplace) {
        var findTxt by remember { mutableStateOf("") }
        var replaceTxt by remember { mutableStateOf("") }
        var matchCase by remember { mutableStateOf(false) }
        Neon3DGlassDialog(
            title = "DEX String Replace",
            subtitle = "Queues changes with EDITED highlight & counter",
            onDismiss = { showQuickReplace = false }
        ) {
            OutlinedTextField(
                value = findTxt,
                onValueChange = { findTxt = it },
                label = { Text("Find text") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = replaceTxt,
                onValueChange = { replaceTxt = it },
                label = { Text("Replace with") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = matchCase, onCheckedChange = { matchCase = it })
                Text("Match case", color = extras.textPrimary, fontSize = 12.5.sp)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showQuickReplace = false },
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onQuickReplaceStrings(findTxt, replaceTxt, matchCase)
                        showQuickReplace = false
                    },
                    enabled = findTxt.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("Queue Replace", color = extras.background, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Long-Press Signature Settings 3D Glass Dialog
    if (showSignSettings) {
        Neon3DGlassDialog(
            title = "Signature Settings",
            subtitle = "Applies on SAVE AND EXIT (apksig)",
            onDismiss = { showSignSettings = false }
        ) {
            Text("SIGNING SCHEME", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ApkSignerEngine.SignScheme.entries.forEach { scheme ->
                    FilterChip(
                        selected = state.signScheme == scheme,
                        onClick = { onUpdateSignSettings(scheme, state.selectedKeyProfileId) },
                        label = { Text(scheme.label, fontSize = 11.sp) }
                    )
                }
            }
            Text("KEY PROFILE", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val profilesToShow = keyProfiles.ifEmpty {
                    listOf(
                        ApkSignerEngine.KeyProfile("default", "Default", "CN=Android Debug", true, true, "")
                    )
                }
                profilesToShow.forEach { profile ->
                    val selected = profile.id == state.selectedKeyProfileId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) extras.primaryGlow.copy(alpha = 0.18f) else extras.surfaceElevated)
                            .border(1.dp, if (selected) extras.primaryGlow else extras.border, RoundedCornerShape(8.dp))
                            .clickable { onUpdateSignSettings(state.signScheme, profile.id) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) extras.primaryGlow else extras.textPrimary
                            )
                            Text(
                                text = profile.distinguishedName,
                                fontSize = 9.5.sp,
                                color = extras.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = { showSignSettings = false },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("Done", color = extras.background, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // "Start a new search" 3D Glass Dialog
    if (showNewSearchDialog) {
        var findQuery by remember { mutableStateOf(state.searchQuery) }
        var searchPath by remember { mutableStateOf("") }
        var excludeList by remember { mutableStateOf("") }
        var searchSubdirs by remember { mutableStateOf(true) }
        var matchCase by remember { mutableStateOf(state.searchMatchCase) }
        var useRegex by remember { mutableStateOf(state.searchRegex) }
        var exactMatch by remember { mutableStateOf(state.searchExact) }
        var scopeSel by remember { mutableStateOf(state.searchScope) }

        Neon3DGlassDialog(
            title = "Start a new search",
            subtitle = state.activeDexEntry,
            onDismiss = { showNewSearchDialog = false }
        ) {
            OutlinedTextField(
                value = findQuery,
                onValueChange = { findQuery = it },
                label = { Text("Text to find") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchPath,
                    onValueChange = { searchPath = it },
                    label = { Text("Path (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = excludeList,
                    onValueChange = { excludeList = it },
                    label = { Text("Exclude") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("SEARCH TYPE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmaliDexEngine.SearchScope.entries.forEach { sc ->
                    FilterChip(selected = scopeSel == sc, onClick = { scopeSel = sc }, label = { Text(sc.name, fontSize = 11.sp) })
                }
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StripOptChip("Subdirs", searchSubdirs) { searchSubdirs = !searchSubdirs }
                StripOptChip("Match case", matchCase) { matchCase = !matchCase }
                StripOptChip("Regex", useRegex) { useRegex = !useRegex }
                StripOptChip("Exact match", exactMatch) { exactMatch = !exactMatch }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showNewSearchDialog = false }, modifier = Modifier.weight(1f).height(46.dp)) {
                    Text("CANCEL")
                }
                Button(
                    onClick = {
                        onSearchDex(findQuery, scopeSel, matchCase, useRegex, exactMatch)
                        showNewSearchDialog = false
                    },
                    enabled = findQuery.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("OK", color = extras.background, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // "Do you want to compile and save the file?" Exit Confirmation Dialog
    if (showExitConfirmDialog) {
        Neon3DGlassDialog(
            title = "Exit DEX Editor?",
            subtitle = state.activeDexEntry,
            taskState = TaskVisualState.WARNING_FAIL,
            onDismiss = { showExitConfirmDialog = false }
        ) {
            Text(
                "Do you want to compile and save the file?",
                fontSize = 13.sp,
                color = extras.textPrimary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        showExitConfirmDialog = false
                        onClose()
                    },
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("EXIT DIRECTLY", fontSize = 10.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { showExitConfirmDialog = false },
                    modifier = Modifier.weight(0.75f).height(46.dp)
                ) {
                    Text("CANCEL", fontSize = 10.sp, maxLines = 1)
                }
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        onSaveAndExit()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                    modifier = Modifier.weight(1.05f).height(46.dp)
                ) {
                    Text("SAVE & EXIT", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PendingDexApkUpdateDialog(
    pending: PendingDexApkUpdate,
    keyProfiles: List<ApkSignerEngine.KeyProfile>,
    onToggleAutoSign: () -> Unit,
    onUpdateSignSettings: (ApkSignerEngine.SignScheme, String) -> Unit,
    onDismiss: () -> Unit,
    onConfirmUpdate: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var showKeyPicker by remember { mutableStateOf(false) }

    Neon3DGlassDialog(
        title = "Update Modified DEX?",
        subtitle = "File ${pending.dexEntry} has been modified",
        onDismiss = onDismiss
    ) {
        Text(
            "File ${pending.dexEntry} has been modified. Do you want to update it?",
            fontSize = 13.sp,
            color = extras.textPrimary
        )
        Text(
            "Total replaced ${pending.totalReplaced} times in ${pending.affectedClassCount} classes.\nBackup (.bak) will be saved to Projects/Temp/.",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.5.sp,
            color = extras.successGlow
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(extras.surfaceElevated)
                .border(1.dp, if (pending.autoSign) extras.primaryGlow else extras.border, RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = onToggleAutoSign,
                    onLongClick = { showKeyPicker = true }
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = pending.autoSign, onCheckedChange = { onToggleAutoSign() })
            Column(modifier = Modifier.weight(1f)) {
                Text("AUTO SIGN (${pending.signScheme.label})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                Text("Long-hold to open signature settings", fontSize = 10.sp, color = extras.textMuted)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("CANCEL")
            }
            Button(
                onClick = onConfirmUpdate,
                colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                modifier = Modifier.weight(1f).height(48.dp).testTag("confirm_dex_apk_update_btn")
            ) {
                Text("OK", color = extras.background, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showKeyPicker) {
        Neon3DGlassDialog(
            title = "Signature Settings",
            subtitle = "Applies during APK update",
            onDismiss = { showKeyPicker = false }
        ) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ApkSignerEngine.SignScheme.entries.forEach { scheme ->
                    FilterChip(
                        selected = pending.signScheme == scheme,
                        onClick = { onUpdateSignSettings(scheme, pending.selectedKeyProfileId) },
                        label = { Text(scheme.label, fontSize = 11.sp) }
                    )
                }
            }
            keyProfiles.ifEmpty {
                listOf(ApkSignerEngine.KeyProfile("default", "Default", "CN=Android Debug", true, true, ""))
            }.forEach { profile ->
                val selected = profile.id == pending.selectedKeyProfileId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) extras.primaryGlow.copy(alpha = 0.18f) else extras.surfaceElevated)
                        .clickable { onUpdateSignSettings(pending.signScheme, profile.id) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(profile.displayName, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) extras.primaryGlow else extras.textPrimary)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(onClick = { showKeyPicker = false }, colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)) {
                    Text("Done", color = extras.background, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StripOptChip(label: String, checked: Boolean, onToggle: () -> Unit) {
    FilterChip(selected = checked, onClick = onToggle, label = { Text(label, fontSize = 11.sp) })
}
