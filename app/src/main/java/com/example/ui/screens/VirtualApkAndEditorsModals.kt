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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.launch
import java.util.regex.Pattern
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.core.ApkSignerEngine
import com.example.core.SmaliDexEngine
import com.example.ui.components.ApkFileBadgeIcon
import com.example.ui.components.ApkIconLoader
import com.example.ui.components.MtDexIcon
import com.example.ui.components.MtFolderIcon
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
    onOpenEntryBuffer: (String, String) -> Unit,
    onOpenXmlPrompt: (apkPath: String, entryName: String) -> Unit = { a, e ->
        if (e == "AndroidManifest.xml") onOpenManifest(a) else onOpenEntryBuffer(a, e)
    }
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
                    }
                    val apkFile = remember(state.apkPath) { File(state.apkPath) }
                    ApkFileBadgeIcon(
                        filePath = state.apkPath,
                        fileSize = apkFile.length(),
                        lastModified = apkFile.lastModified(),
                        isSplitBundle = false,
                        sizeDp = 30.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(apkFile.name + "/", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "/${prefix}  •  Folders: ${folderNames.size}  Files: ${directFiles.size}",
                            fontSize = 10.5.sp,
                            color = extras.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                    if (prefix.isNotEmpty()) {
                        item(key = "vapk_up") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .clickable {
                                        val parent = prefix.dropLast(1).substringBeforeLast('/', "")
                                        onNavigateFolder(if (parent.isEmpty()) "" else "$parent/")
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MtFolderIcon(color = Color(0xFF9EA6B2), sizeDp = 28.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("..", fontWeight = FontWeight.SemiBold, color = extras.textPrimary, fontSize = 14.sp)
                            }
                            HorizontalDivider(color = extras.border.copy(alpha = 0.25f), thickness = 0.5.dp)
                        }
                    }
                    items(folderNames, key = { "dir_$it" }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { onNavigateFolder(prefix + folder) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MtFolderIcon(color = Color(0xFF9EA6B2), sizeDp = 28.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(folder.dropLast(1), fontWeight = FontWeight.Medium, color = extras.textPrimary, fontSize = 13.5.sp)
                        }
                        HorizontalDivider(color = extras.border.copy(alpha = 0.25f), thickness = 0.5.dp)
                    }
                    items(directFiles, key = { it.name }) { entry ->
                        val shortName = entry.name.removePrefix(prefix)
                        val isUpdatedDex = entry.name in state.updatedDexEntries
                        val isDex = entry.name.matches(Regex("classes[0-9]*\\.dex"))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(if (isUpdatedDex) extras.successGlow.copy(alpha = 0.14f) else extras.background)
                                .clickable {
                                    when {
                                        entry.name == "AndroidManifest.xml" || entry.name.endsWith(".xml", true) -> onOpenXmlPrompt(state.apkPath, entry.name)
                                        isDex -> onOpenDexPrompt(state.apkPath, entry.name)
                                        entry.name == "resources.arsc" -> onOpenArscPrompt(state.apkPath)
                                        else -> onOpenEntryBuffer(state.apkPath, entry.name)
                                    }
                                }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isDex) {
                                MtDexIcon(sizeDp = 28.dp)
                            } else {
                                ProceduralBadge(letter = entry.badge, sizeDp = 28.dp)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        shortName,
                                        fontSize = 13.sp,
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
                                Text(ApkIconLoader.formatMtSize(entry.sizeBytes), fontSize = 11.sp, color = extras.textMuted)
                            }
                        }
                        HorizontalDivider(color = extras.border.copy(alpha = 0.25f), thickness = 0.5.dp)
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
    onClose: () -> Unit,
    onOpenMultiDexPicker: () -> Unit = {},
    onConfirmMultiDex: (Set<String>) -> Unit = {},
    onDismissMultiDex: () -> Unit = {},
    onClearSearchResults: () -> Unit = {},
    onDeleteSearchHistory: (String) -> Unit = {},
    onOpenPreferences: () -> Unit = {},
    onBackupDex: () -> Unit = {},
    onSaveAsProject: () -> Unit = {}
) {
    val extras = LocalNeonExtras.current
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val smaliScope = rememberCoroutineScope()
    val smaliVerticalScroll = rememberScrollState()
    var smaliHighlightedLine by remember(state.activeSmaliIndex) { mutableIntStateOf(-1) }
    val model = state.modelInfo
    val methodCount = model?.methodCount ?: 0
    val methodRatio = (methodCount.toFloat() / SmaliDexEngine.DEX_METHOD_LIMIT.toFloat()).coerceIn(0f, 1f)
    var showCompileOpts by remember { mutableStateOf(false) }
    var showQuickReplace by remember { mutableStateOf(false) }
    var showSignSettings by remember { mutableStateOf(false) }
    var showNewSearchDialog by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var showDexOverflowMenu by remember { mutableStateOf(false) }
    var showSmaliOverflowMenu by remember { mutableStateOf(false) }
    var showSmaliNavPopup by remember { mutableStateOf(false) }
    var activeMemberMenuSymbol by remember { mutableStateOf<SmaliNavSymbol?>(null) }
    var showSmaliInlineSearch by remember { mutableStateOf(false) }
    var smaliSearchQuery by remember { mutableStateOf("") }
    var smaliSoftWrap by remember { mutableStateOf(false) }
    var smaliReadOnly by remember { mutableStateOf(false) }
    var smaliShowJumpDialog by remember { mutableStateOf(false) }
    var smaliJumpInput by remember { mutableStateOf("") }
    var editStringTarget by remember { mutableStateOf<String?>(null) }
    var showStringFilterDialog by remember { mutableStateOf(false) }
    var strFilterQuery by remember { mutableStateOf("") }
    var strFilterMatchCase by remember { mutableStateOf(false) }
    var strFilterRegex by remember { mutableStateOf(false) }
    var strFilterExact by remember { mutableStateOf(false) }
    var showReplaceInfoPopup by remember { mutableStateOf(false) }
    val smaliUndoStack = remember(state.activeSmaliIndex) { mutableStateListOf<String>() }
    val smaliRedoStack = remember(state.activeSmaliIndex) { mutableStateListOf<String>() }
    val smaliHighlighter = remember(extras) {
        SmaliSyntaxHighlightTransformation(
            directiveColor = extras.warningGlow,
            registerColor = extras.secondaryGlow,
            stringColor = extras.successGlow,
            commentColor = extras.textMuted,
            typeColor = extras.primaryGlow,
            labelColor = Color(0xFFFF8A65)
        )
    }

    fun scrollToSmaliLine(lineNumber: Int) {
        val target = lineNumber.coerceAtLeast(1)
        smaliHighlightedLine = target
        val pxPerLine = with(density) { 18.sp.toPx() }
        val offsetPx = ((target - 3).coerceAtLeast(0) * pxPerLine).toInt()
        smaliScope.launch {
            smaliVerticalScroll.animateScrollTo(offsetPx)
        }
    }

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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = state.availableDexEntries.size > 1) { onOpenMultiDexPicker() }
                    ) {
                        Text(
                            "Dex Editor plus",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = extras.textPrimary,
                            maxLines = 1
                        )
                        val subtitleLabel = if (state.isMultiDexActive) {
                            "${state.selectedDexEntries.size} DEX merged • ${state.effectiveClasses.size} cls • ${state.effectiveMethodCount} m"
                        } else {
                            "${state.activeDexEntry} • DEX ${model?.dexVersion ?: "?"} • $methodCount / ${SmaliDexEngine.DEX_METHOD_LIMIT}"
                        }
                        Text(
                            subtitleLabel,
                            fontSize = 10.5.sp,
                            color = if (!state.isMultiDexActive && methodCount > 62000) extras.warningGlow else extras.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.availableDexEntries.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (state.isMultiDexActive) extras.primaryGlow.copy(alpha = 0.2f) else extras.surfaceElevated,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    0.8.dp,
                                    if (state.isMultiDexActive) extras.primaryGlow else extras.border,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onOpenMultiDexPicker() }
                                .testTag("dex_multidex_chip")
                        ) {
                            Text(
                                text = if (state.isMultiDexActive) "${state.selectedDexEntries.size}/${state.availableDexEntries.size} DEX" else "MultiDex",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (state.isMultiDexActive) extras.primaryGlow else extras.textPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                    IconButton(onClick = { showCompileOpts = !showCompileOpts }) {
                        Icon(Icons.Filled.Build, contentDescription = "Compilation Options", tint = extras.textPrimary)
                    }
                    if (state.activeSmaliIndex in state.openSmaliTabs.indices) {
                        IconButton(onClick = onCompileSmali, modifier = Modifier.testTag("dex_compile_btn")) {
                            Icon(Icons.Filled.Save, contentDescription = "Compile Smali", tint = extras.successGlow)
                        }
                    }
                    Box {
                        IconButton(onClick = { showDexOverflowMenu = true }, modifier = Modifier.testTag("dex_overflow_menu_btn")) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "DEX Menu", tint = extras.textPrimary)
                        }
                        DropdownMenu(expanded = showDexOverflowMenu, onDismissRequest = { showDexOverflowMenu = false }) {
                            DropdownMenuItem(text = { Text("Save as Project") }, onClick = { showDexOverflowMenu = false; onSaveAsProject() })
                            DropdownMenuItem(text = { Text("Select dex") }, onClick = { showDexOverflowMenu = false; onOpenMultiDexPicker() })
                            DropdownMenuItem(text = { Text("Compilation options") }, onClick = { showDexOverflowMenu = false; showCompileOpts = !showCompileOpts })
                            DropdownMenuItem(text = { Text("Backup") }, onClick = { showDexOverflowMenu = false; onBackupDex() })
                            DropdownMenuItem(text = { Text("Preferences") }, onClick = { showDexOverflowMenu = false; onOpenPreferences() })
                            DropdownMenuItem(text = { Text("Exit") }, onClick = { showDexOverflowMenu = false; showExitConfirmDialog = true })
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
                    // MT Smali Editor Toolbar: ≡ (Navigation) | Undo | Redo | Save | Wand | ⋮
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(extras.surface)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showSmaliNavPopup = true }, modifier = Modifier.testTag("smali_nav_btn")) {
                            Icon(Icons.Filled.Menu, contentDescription = "Navigation", tint = extras.textPrimary)
                        }
                        Text(
                            text = activeTab.simpleName,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).clickable { showSmaliNavPopup = true }
                        )
                        IconButton(
                            enabled = smaliUndoStack.isNotEmpty(),
                            onClick = {
                                if (smaliUndoStack.isNotEmpty()) {
                                    smaliRedoStack.add(activeTab.smaliContent)
                                    onUpdateSmali(smaliUndoStack.removeAt(smaliUndoStack.lastIndex))
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (smaliUndoStack.isNotEmpty()) extras.textPrimary else extras.textMuted.copy(alpha = 0.4f))
                        }
                        IconButton(
                            enabled = smaliRedoStack.isNotEmpty(),
                            onClick = {
                                if (smaliRedoStack.isNotEmpty()) {
                                    smaliUndoStack.add(activeTab.smaliContent)
                                    onUpdateSmali(smaliRedoStack.removeAt(smaliRedoStack.lastIndex))
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (smaliRedoStack.isNotEmpty()) extras.textPrimary else extras.textMuted.copy(alpha = 0.4f))
                        }
                        IconButton(onClick = onCompileSmali) {
                            Icon(Icons.Filled.Save, contentDescription = "Save & Compile", tint = extras.successGlow)
                        }
                        IconButton(onClick = {
                            val indented = activeTab.smaliContent.lines().joinToString("\n") { line ->
                                val tr = line.trim()
                                when {
                                    tr.isEmpty() || tr.startsWith(".") || tr.startsWith(":") || tr.startsWith("#") -> tr
                                    else -> "    $tr"
                                }
                            }
                            if (indented != activeTab.smaliContent) {
                                smaliUndoStack.add(activeTab.smaliContent)
                                smaliRedoStack.clear()
                                onUpdateSmali(indented)
                            }
                        }) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = "Format Smali", tint = extras.primaryGlow)
                        }
                        Box {
                            IconButton(onClick = { showSmaliOverflowMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Smali Menu", tint = extras.textPrimary)
                            }
                            DropdownMenu(expanded = showSmaliOverflowMenu, onDismissRequest = { showSmaliOverflowMenu = false }) {
                                DropdownMenuItem(text = { Text("Search") }, onClick = { showSmaliOverflowMenu = false; showSmaliInlineSearch = !showSmaliInlineSearch })
                                DropdownMenuItem(text = { Text("Navigation (C / F / M)") }, onClick = { showSmaliOverflowMenu = false; showSmaliNavPopup = true })
                                DropdownMenuItem(text = { Text("Jump to line") }, onClick = { showSmaliOverflowMenu = false; smaliShowJumpDialog = true })
                                DropdownMenuItem(text = { Text("Soft wrap: ${if (smaliSoftWrap) "ON" else "OFF"}") }, onClick = { showSmaliOverflowMenu = false; smaliSoftWrap = !smaliSoftWrap })
                                DropdownMenuItem(text = { Text("Read-only mode: ${if (smaliReadOnly) "ON" else "OFF"}") }, onClick = { showSmaliOverflowMenu = false; smaliReadOnly = !smaliReadOnly })
                                DropdownMenuItem(text = { Text("Copy Smali") }, onClick = { showSmaliOverflowMenu = false; clipboard.setText(AnnotatedString(activeTab.smaliContent)) })
                                DropdownMenuItem(text = { Text("Preferences") }, onClick = { showSmaliOverflowMenu = false; onOpenPreferences() })
                                DropdownMenuItem(text = { Text("Close") }, onClick = { showSmaliOverflowMenu = false; onCloseSmaliTab(state.activeSmaliIndex) })
                            }
                        }
                    }

                    // Open Smali tabs strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surfaceElevated)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.openSmaliTabs.forEachIndexed { idx, sTab ->
                            val isAct = idx == state.activeSmaliIndex
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isAct) extras.primaryGlow.copy(alpha = 0.2f) else extras.surface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSwitchSmaliTab(idx) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 8.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DexCircleBadge("C", DexBadgeClassBlue, sizeDp = 18.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(sTab.simpleName, fontSize = 11.5.sp, color = if (isAct) extras.primaryGlow else extras.textPrimary)
                                    IconButton(onClick = { onCloseSmaliTab(idx) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(14.dp), tint = extras.textMuted)
                                    }
                                }
                            }
                        }
                        OutlinedButton(onClick = { onSwitchSmaliTab(-1) }, modifier = Modifier.height(34.dp)) {
                            Text("SWITCH", fontSize = 10.5.sp)
                        }
                    }

                    if (showSmaliInlineSearch) {
                        Row(
                            modifier = Modifier.fillMaxWidth().background(extras.surface).padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = smaliSearchQuery,
                                onValueChange = { smaliSearchQuery = it },
                                placeholder = { Text("Search in Smali...", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${if (smaliSearchQuery.isBlank()) 0 else activeTab.smaliContent.split(smaliSearchQuery, ignoreCase = true).size - 1} hits",
                                fontSize = 11.sp,
                                color = extras.primaryGlow
                            )
                            IconButton(onClick = { showSmaliInlineSearch = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close search", tint = extras.textMuted)
                            }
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
                                fontSize = 10.5.sp,
                                color = if (syn.valid) extras.successGlow else extras.warningGlow
                            )
                        }
                    }

                    // Smali Line-Numbered Editor with Syntax Highlighting & Current-Line Highlight
                    val lines = remember(activeTab.smaliContent) { activeTab.smaliContent.split('\n') }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(smaliVerticalScroll)
                    ) {
                        Column(
                            modifier = Modifier
                                .width(42.dp)
                                .background(extras.surface)
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            for (i in 1..lines.size.coerceAtMost(6000)) {
                                val isLineHi = i == smaliHighlightedLine
                                Text(
                                    text = i.toString(),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = if (isLineHi) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isLineHi) extras.primaryGlow else extras.textMuted,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isLineHi) extras.primaryGlow.copy(alpha = 0.22f) else Color.Transparent)
                                        .clickable { smaliHighlightedLine = i }
                                )
                            }
                        }
                        val editorBoxMod = if (smaliSoftWrap) {
                            Modifier.weight(1f).padding(8.dp)
                        } else {
                            Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(8.dp)
                        }
                        Box(modifier = editorBoxMod) {
                            BasicTextField(
                                value = activeTab.smaliContent,
                                onValueChange = { next ->
                                    if (!smaliReadOnly) {
                                        if (smaliUndoStack.size > 40) smaliUndoStack.removeAt(0)
                                        smaliUndoStack.add(activeTab.smaliContent)
                                        smaliRedoStack.clear()
                                        onUpdateSmali(next)
                                    }
                                },
                                readOnly = smaliReadOnly,
                                visualTransformation = smaliHighlighter,
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = extras.textPrimary
                                ),
                                cursorBrush = SolidColor(extras.primaryGlow),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Exact MT Manager Symbol Bar + Smali Quick Insert Bar
                    val inserts = listOf(
                        "{" to "{",
                        "}" to "}",
                        "\"" to "\"",
                        "'" to "'",
                        ":" to ":",
                        ";" to ";",
                        "=" to "=",
                        "<" to "<",
                        ">" to ">",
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
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        inserts.forEach { (label, snippet) ->
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(extras.surfaceElevated)
                                    .clickable {
                                        if (!smaliReadOnly) {
                                            smaliUndoStack.add(activeTab.smaliContent)
                                            smaliRedoStack.clear()
                                            val sep = if (label.length == 1) "" else "\n    "
                                            onUpdateSmali(activeTab.smaliContent + sep + snippet)
                                        }
                                    }
                                    .padding(horizontal = if (label.length == 1) 11.dp else 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.textPrimary, fontWeight = FontWeight.SemiBold)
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
                            val explorerClasses = state.effectiveClasses
                            Column(modifier = Modifier.fillMaxSize()) {
                                OutlinedTextField(
                                    value = clsFilter,
                                    onValueChange = { clsFilter = it },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    placeholder = {
                                        Text(
                                            if (state.isMultiDexActive) "Filter ${explorerClasses.size} classes (${state.selectedDexEntries.size} DEX)..."
                                            else "Filter ${explorerClasses.size} classes..."
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                                DexExplorerPackageTree(
                                    classes = explorerClasses,
                                    filterQuery = clsFilter,
                                    onOpenClass = onOpenClass,
                                    classOriginMap = state.classOriginMap,
                                    showOriginBadge = state.isMultiDexActive
                                )
                            }
                        }

                        DexEditorTab.HISTORY -> {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                item {
                                    Text(
                                        "Recently",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = extras.textMuted,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                                if (state.classHistory.isEmpty()) {
                                    item {
                                        Text(
                                            "Opened classes will appear here.",
                                            fontSize = 12.5.sp,
                                            color = extras.textMuted,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                                        )
                                    }
                                } else {
                                    items(state.classHistory) { desc ->
                                        val simple = desc.substringAfterLast('/').removeSuffix(";")
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .clickable { onOpenClass(desc) }
                                                .padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            DexCircleBadge("C", DexBadgeClassBlue, sizeDp = 24.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(simple, fontSize = 13.5.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(desc, fontSize = 10.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        HorizontalDivider(color = extras.border.copy(alpha = 0.22f), thickness = 0.5.dp)
                                    }
                                }
                            }
                        }

                        DexEditorTab.SEARCH -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Text(
                                    "Function",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = extras.textMuted,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                                MtFunctionRow(Icons.Filled.Search, "Start a new search") { showNewSearchDialog = true }
                                if (state.searchHits.isNotEmpty()) {
                                    MtFunctionRow(Icons.Filled.FilterList, "Search in current results") { showNewSearchDialog = true }
                                    MtFunctionRow(Icons.Filled.FindReplace, "Replace in current results") { showQuickReplace = true }
                                    MtFunctionRow(Icons.Filled.ClearAll, "Clear search results") { onClearSearchResults() }
                                }
                                HorizontalDivider(color = extras.border.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 4.dp))
                                if (state.searchQuery.isNotEmpty()) {
                                    Text(
                                        "search results (${state.searchHits.size}) - ${state.searchQuery}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = extras.textMuted,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                }
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(state.searchHits) { hit ->
                                        val hitOrigin = state.searchHitOriginMap[hit.classDescriptor]
                                        val hitTag = hitOrigin?.let {
                                            val n = it.removePrefix("classes").removeSuffix(".dex")
                                            if (n.isEmpty()) "d1" else "d$n"
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { if (hit.classDescriptor.isNotEmpty()) onOpenClass(hit.classDescriptor) }
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            DexCircleBadge("C", DexBadgeClassBlue, sizeDp = 22.dp)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(
                                                        hit.classDescriptor.ifBlank { hit.location },
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = extras.primaryGlow,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (state.isMultiDexActive && hitTag != null) {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = extras.primaryGlow.copy(alpha = 0.14f)
                                                        ) {
                                                            Text(
                                                                hitTag,
                                                                fontFamily = JetBrainsMonoFontFamily,
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = extras.primaryGlow,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(hit.preview, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        HorizontalDivider(color = extras.border.copy(alpha = 0.22f), thickness = 0.5.dp)
                                    }
                                }
                            }
                        }

                        DexEditorTab.STRINGS -> {
                            val allStrings = state.effectiveStrings
                            val strs = remember(allStrings, strFilterQuery, strFilterMatchCase, strFilterRegex, strFilterExact) {
                                allStrings.filter { s ->
                                    if (strFilterQuery.isBlank()) true
                                    else if (strFilterRegex) runCatching {
                                        val opts = if (strFilterMatchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
                                        Regex(strFilterQuery, opts).containsMatchIn(s)
                                    }.getOrDefault(false)
                                    else if (strFilterExact) {
                                        if (strFilterMatchCase) s == strFilterQuery else s.equals(strFilterQuery, true)
                                    } else {
                                        s.contains(strFilterQuery, ignoreCase = !strFilterMatchCase)
                                    }
                                }.take(400)
                            }
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(extras.surfaceElevated)
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(onClick = onReloadStrings, modifier = Modifier.height(38.dp)) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reload", fontSize = 11.5.sp)
                                    }
                                    OutlinedButton(onClick = { showStringFilterDialog = true }, modifier = Modifier.height(38.dp)) {
                                        Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (strFilterQuery.isBlank()) "Filter" else "Filter*", fontSize = 11.5.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { showQuickReplace = true },
                                        modifier = Modifier.height(38.dp).testTag("dex_quick_replace_btn")
                                    ) {
                                        Icon(Icons.Filled.FindReplace, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Replace", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    if (state.stringEdits.isNotEmpty()) {
                                        Button(
                                            onClick = {
                                                onApplyTranslations()
                                                showReplaceInfoPopup = true
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                                            modifier = Modifier.height(38.dp).testTag("dex_apply_strings_btn")
                                        ) {
                                            Text("Apply (${state.stringEdits.size})", color = extras.background, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (state.modifiedStrings.isNotEmpty() || state.stringEdits.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(extras.successGlow.copy(alpha = 0.14f))
                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Modified: ${state.modifiedStrings.size + state.stringEdits.size} • Total replaced: ${state.totalReplacedCount}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = extras.successGlow
                                        )
                                        if (state.lastBackupPath.isNotEmpty()) {
                                            Text(".bak saved", fontSize = 10.5.sp, color = extras.textMuted)
                                        }
                                    }
                                }

                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(strs) { str ->
                                        val isPendingEdit = state.stringEdits.containsKey(str)
                                        val isAppliedModified = str in state.modifiedStrings
                                        val displayVal = state.stringEdits[str] ?: str
                                        val highlight = isPendingEdit || isAppliedModified
                                        val hlColor = if (isPendingEdit) extras.warningGlow else extras.successGlow

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (highlight) hlColor.copy(alpha = 0.12f) else extras.background)
                                                .clickable { editStringTarget = str }
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = displayVal,
                                                fontSize = 13.sp,
                                                color = if (highlight) hlColor else extras.textPrimary,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isPendingEdit) {
                                                Text(
                                                    text = "was: $str",
                                                    fontSize = 10.5.sp,
                                                    color = extras.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = extras.border.copy(alpha = 0.22f), thickness = 0.5.dp)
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

    // MT Replace Dialog (with Search type dropdown)
    if (showQuickReplace) {
        DexMtReplaceDialog(
            initialFind = state.searchQuery,
            onReplace = { f, r, mc ->
                onQuickReplaceStrings(f, r, mc)
            },
            onDismiss = { showQuickReplace = false }
        )
    }

    // Inline String Edit Dialog (SEARCH | CANCEL | OK)
    editStringTarget?.let { orig ->
        DexStringEditDialog(
            original = orig,
            currentValue = state.stringEdits[orig] ?: orig,
            onSearchString = { s ->
                onSearchDex(s, SmaliDexEngine.SearchScope.STRING, false, false, false)
                onSelectTab(DexEditorTab.SEARCH)
            },
            onSave = { updated -> onUpdateStringTranslation(orig, updated) },
            onDismiss = { editStringTarget = null }
        )
    }

    // String Filter Dialog
    if (showStringFilterDialog) {
        DexStringFilterDialog(
            initialQuery = strFilterQuery,
            initialMatchCase = strFilterMatchCase,
            initialRegex = strFilterRegex,
            initialExact = strFilterExact,
            onApply = { q, mc, rx, ex ->
                strFilterQuery = q
                strFilterMatchCase = mc
                strFilterRegex = rx
                strFilterExact = ex
            },
            onDismiss = { showStringFilterDialog = false }
        )
    }

    // Replace Info Popup
    if (showReplaceInfoPopup) {
        Neon3DGlassDialog(
            title = "Info",
            subtitle = state.activeDexEntry,
            taskState = TaskVisualState.SUCCESS,
            onDismiss = { showReplaceInfoPopup = false }
        ) {
            Text(
                "Total replaced ${state.totalReplacedCount} times in ${state.modifiedStrings.size} string(s).",
                fontSize = 13.5.sp,
                color = extras.textPrimary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { showReplaceInfoPopup = false }) {
                    Text("CLOSE", color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Navigation Popup (C blue / F amber / M red)
    if (showSmaliNavPopup && state.activeSmaliIndex in state.openSmaliTabs.indices) {
        val activeTab = state.openSmaliTabs[state.activeSmaliIndex]
        DexNavigationPopupDialog(
            classDescriptor = activeTab.classDescriptor,
            smaliContent = activeTab.smaliContent,
            onJumpToLine = { line ->
                showSmaliNavPopup = false
                scrollToSmaliLine(line)
            },
            onOpenMemberMenu = { sym ->
                showSmaliNavPopup = false
                activeMemberMenuSymbol = sym
            },
            onSwitchTab = { onSwitchSmaliTab(-1) },
            onOpenPreferences = onOpenPreferences,
            onDismiss = { showSmaliNavPopup = false }
        )
    }

    activeMemberMenuSymbol?.let { sym ->
        DexMemberActionMenuDialog(
            symbol = sym,
            onJumpToLine = { line ->
                activeMemberMenuSymbol = null
                scrollToSmaliLine(line)
            },
            onDismiss = { activeMemberMenuSymbol = null }
        )
    }

    if (smaliShowJumpDialog) {
        Neon3DGlassDialog(
            title = "Jump to line",
            subtitle = state.activeDexEntry,
            onDismiss = { smaliShowJumpDialog = false }
        ) {
            OutlinedTextField(
                value = smaliJumpInput,
                onValueChange = { smaliJumpInput = it.filter { c -> c.isDigit() } },
                singleLine = true,
                placeholder = { Text("Line number") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { smaliShowJumpDialog = false }) { Text("CANCEL", color = extras.primaryGlow, fontWeight = FontWeight.Bold) }
                TextButton(onClick = {
                    val target = smaliJumpInput.toIntOrNull() ?: 1
                    smaliShowJumpDialog = false
                    scrollToSmaliLine(target)
                }) { Text("OK", color = extras.primaryGlow, fontWeight = FontWeight.Bold) }
            }
        }
    }

    if (state.showMultiDexPicker) {
        MtMultiDexPickerDialog(
            dexEntries = state.availableDexEntries,
            selectedDexEntries = state.selectedDexEntries,
            onConfirmSelection = onConfirmMultiDex,
            onDismiss = onDismissMultiDex
        )
    }

    state.compilingStatus?.let { lbl ->
        DexCompilingProgressDialog(label = lbl)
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

    // MT Manager "Search" Dialog with history dropdown & Search type selector
    if (showNewSearchDialog) {
        DexMtSearchDialog(
            initialQuery = state.searchQuery,
            initialScope = state.searchScope,
            initialMatchCase = state.searchMatchCase,
            initialRegex = state.searchRegex,
            initialExact = state.searchExact,
            history = state.searchHistory,
            onDeleteHistory = onDeleteSearchHistory,
            onSearch = { q, sc, mc, rx, ex -> onSearchDex(q, sc, mc, rx, ex) },
            onDismiss = { showNewSearchDialog = false }
        )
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
private fun MtFunctionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val extras = LocalNeonExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, contentDescription = label, tint = extras.textMuted, modifier = Modifier.size(20.dp))
        Text(label, fontSize = 14.sp, color = extras.textPrimary)
    }
}

@Composable
private fun StripOptChip(label: String, checked: Boolean, onToggle: () -> Unit) {
    FilterChip(selected = checked, onClick = onToggle, label = { Text(label, fontSize = 11.sp) })
}

private class SmaliSyntaxHighlightTransformation(
    private val directiveColor: Color,
    private val registerColor: Color,
    private val stringColor: Color,
    private val commentColor: Color,
    private val typeColor: Color,
    private val labelColor: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.length > 65_000) return TransformedText(text, OffsetMapping.Identity)
        val builder = AnnotatedString.Builder(raw)
        fun apply(regex: String, style: SpanStyle, limit: Int = 1800) {
            val m = Pattern.compile(regex, Pattern.MULTILINE).matcher(raw)
            var count = 0
            while (m.find() && count < limit) {
                builder.addStyle(style, m.start(), m.end())
                count++
            }
        }
        apply("\\.(class|super|source|implements|annotation|end annotation|field|end field|method|end method|locals|registers|line|param|end param|prologue|local|end local|restart local|catch|catchall|packed-switch|sparse-switch|array-data)\\b", SpanStyle(color = directiveColor, fontWeight = FontWeight.Bold))
        apply("\\b[vp][0-9]+\\b", SpanStyle(color = registerColor))
        apply("L[A-Za-z0-9_$/]+;", SpanStyle(color = typeColor))
        apply(":(?:cond|goto|try_start|try_end|catch|catchall|pswitch|sswitch|array)_[A-Za-z0-9_]+", SpanStyle(color = labelColor))
        apply("\"[^\"]*\"", SpanStyle(color = stringColor))
        apply("#.*$", SpanStyle(color = commentColor))
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}
