package com.example.ui.screens

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import com.example.core.SmaliDexEngine
import com.example.ui.components.Neon3DCard
import com.example.ui.components.NeonSegmentBar
import com.example.ui.components.ProceduralBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.BulkReplaceTarget
import com.example.viewmodel.DexEditorState
import com.example.viewmodel.DexEditorTab
import com.example.viewmodel.DexOpenMode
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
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
                                Text(shortName, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.5.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        DexOpenMode.TRANSLATION_MODE to "Translation mode"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        title = { Text("Open DEX with...", color = extras.primaryGlow) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (mode, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectMode(mode) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, color = extras.textPrimary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        title = { Text("Open resources.arsc with...", color = extras.primaryGlow) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (label, trans) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenArsc(trans) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, color = extras.textPrimary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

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
    onUpdateStringTranslation: (String, String) -> Unit,
    onApplyTranslations: () -> Unit,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val model = state.modelInfo
    val methodCount = model?.methodCount ?: 0
    val methodRatio = (methodCount.toFloat() / SmaliDexEngine.DEX_METHOD_LIMIT.toFloat()).coerceIn(0f, 1f)
    var showCompileOpts by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onClose)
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
                    IconButton(onClick = onClose, modifier = Modifier.testTag("dex_editor_back")) {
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
                                    OutlinedTextField(
                                        value = q,
                                        onValueChange = { q = it },
                                        placeholder = { Text("Search DEX...") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(onClick = { onSearchDex(q, sc, mc, rx, ex) }, modifier = Modifier.height(52.dp)) {
                                        Text("Find")
                                    }
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmaliDexEngine.SearchScope.entries.forEach { scopeItem ->
                                        FilterChip(selected = sc == scopeItem, onClick = { sc = scopeItem }, label = { Text(scopeItem.name, fontSize = 11.sp) })
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StripOptChip("Match case", mc) { mc = !mc }
                                    StripOptChip("Regex", rx) { rx = !rx }
                                    StripOptChip("Exact", ex) { ex = !ex }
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
                            Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = sFilter,
                                        onValueChange = { sFilter = it },
                                        placeholder = { Text("Filter ${model?.stringCount ?: 0} DEX strings...") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (state.translationMode && state.stringEdits.isNotEmpty()) {
                                        Button(
                                            onClick = onApplyTranslations,
                                            colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                                            modifier = Modifier.height(52.dp)
                                        ) {
                                            Text("Apply (${state.stringEdits.size})", color = extras.background, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        Button(onClick = onOpenBulkReplaceStrings, modifier = Modifier.height(52.dp)) {
                                            Text("Bulk Replace", fontSize = 11.5.sp)
                                        }
                                    }
                                }
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(strs) { str ->
                                        if (state.translationMode) {
                                            val edited = state.stringEdits[str] ?: str
                                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                                Text(str, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted, maxLines = 2)
                                                Spacer(modifier = Modifier.height(4.dp))
                                                OutlinedTextField(
                                                    value = edited,
                                                    onValueChange = { onUpdateStringTranslation(str, it) },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = str,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 12.sp,
                                                color = extras.textPrimary,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                                            )
                                        }
                                        HorizontalDivider(color = extras.border.copy(alpha = 0.25f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StripOptChip(label: String, checked: Boolean, onToggle: () -> Unit) {
    FilterChip(selected = checked, onClick = onToggle, label = { Text(label, fontSize = 11.sp) })
}
