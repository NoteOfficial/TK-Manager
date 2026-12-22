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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.launch
import java.util.regex.Pattern
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color(0xFF424242),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(4.dp))
                .testTag("dex_open_with_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 10.dp)
            ) {
                Text(
                    text = "Open with...",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                options.forEach { (mode, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clickable { onSelectMode(mode) }
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .border(2.dp, Color(0xFFB5B5B5), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFEDEDED),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArscOpenWithDialog(
    onOpenArsc: (translationMode: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        "Arsc Editor plus" to false,
        "Arsc Editor" to false,
        "Translation mode" to true,
        "Resource querier" to false
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color(0xFF424242),
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .testTag("arsc_open_with_dialog")
        ) {
            Column(modifier = Modifier.padding(top = 22.dp, start = 24.dp, end = 24.dp, bottom = 14.dp)) {
                Text(
                    text = "Open with...",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(14.dp))
                options.forEachIndexed { idx, (label, trans) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onOpenArsc(trans) }
                            .testTag("arsc_open_opt_$idx"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .border(
                                    width = 2.dp,
                                    color = Color(0xFFB5B5B5),
                                    shape = CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.width(24.dp))
                        Text(
                            text = label,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFF5F5F5)
                        )
                    }
                }
            }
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
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val smaliScope = rememberCoroutineScope()
    val smaliVerticalScroll = rememberScrollState()
    var smaliHighlightedLine by remember(state.activeSmaliIndex) { mutableIntStateOf(-1) }
    val model = state.modelInfo
    val methodCount = model?.methodCount ?: 0
    val methodRatio = (methodCount.toFloat() / SmaliDexEngine.DEX_METHOD_LIMIT.toFloat()).coerceIn(0f, 1f)
    var showCompileOpts by remember { mutableStateOf(false) }
    var showExplorerFilter by remember { mutableStateOf(false) }
    var clsFilter by remember { mutableStateOf("") }
    var showQuickReplace by remember { mutableStateOf(false) }
    var showSignSettings by remember { mutableStateOf(false) }
    var showNewSearchDialog by remember { mutableStateOf(false) }
    var showSearchResultsMenu by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var showDexOverflowMenu by remember { mutableStateOf(false) }
    var showSmaliDrawer by remember { mutableStateOf(false) }
    var showSmaliEditMenu by remember { mutableStateOf(false) }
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
    val smaliHighlighter = remember {
        SmaliSyntaxHighlightTransformation(
            directiveColor = Color(0xFFB47EB3),
            modifierColor = Color(0xFFB69DB0),
            registerColor = Color(0xFF7AA2C4),
            stringColor = Color(0xFF74B06A),
            commentColor = Color(0xFF888888),
            typeColor = Color(0xFFC5B24A),
            labelColor = Color(0xFFFF8A65),
            memberColor = Color(0xFF4DA8C9)
        )
    }

    val isSmaliOpen = state.activeSmaliIndex in state.openSmaliTabs.indices
    val activeSmaliTab = if (isSmaliOpen) state.openSmaliTabs[state.activeSmaliIndex] else null
    var smaliFieldValue by remember(state.activeSmaliIndex) {
        mutableStateOf(TextFieldValue(activeSmaliTab?.smaliContent.orEmpty()))
    }
    LaunchedEffect(state.activeSmaliIndex, activeSmaliTab?.smaliContent) {
        val latest = activeSmaliTab?.smaliContent ?: return@LaunchedEffect
        if (latest != smaliFieldValue.text) {
            val clampedStart = smaliFieldValue.selection.start.coerceIn(0, latest.length)
            val clampedEnd = smaliFieldValue.selection.end.coerceIn(0, latest.length)
            smaliFieldValue = TextFieldValue(latest, TextRange(clampedStart, clampedEnd))
        }
    }

    fun commitSmaliChange(nextText: String, nextCursor: Int? = null) {
        val cur = activeSmaliTab?.smaliContent ?: return
        if (smaliReadOnly) return
        if (nextText != cur) {
            if (smaliUndoStack.size > 40) smaliUndoStack.removeAt(0)
            smaliUndoStack.add(cur)
            smaliRedoStack.clear()
            onUpdateSmali(nextText)
        }
        val sel = (nextCursor ?: smaliFieldValue.selection.end).coerceIn(0, nextText.length)
        smaliFieldValue = TextFieldValue(nextText, TextRange(sel))
    }

    fun reformatActiveSmali() {
        val cur = activeSmaliTab?.smaliContent ?: return
        val formatted = cur.lines().joinToString("\n") { line ->
            val tr = line.trim()
            when {
                tr.isEmpty() || tr.startsWith(".") || tr.startsWith(":") || tr.startsWith("#") -> tr
                else -> "    $tr"
            }
        }
        commitSmaliChange(formatted)
    }

    fun currentLineBounds(text: String, cursor: Int): Pair<Int, Int> {
        val safe = cursor.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', (safe - 1).coerceAtLeast(0)).let { if (safe == 0 || it == -1) 0 else it + 1 }
        val end = text.indexOf('\n', safe).let { if (it == -1) text.length else it }
        return start to end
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

    Dialog(
        onDismissRequest = {
            if (showSmaliDrawer) showSmaliDrawer = false
            else if (isSmaliOpen) onSwitchSmaliTab(-1)
            else showExitConfirmDialog = true
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler {
            when {
                showSmaliDrawer -> showSmaliDrawer = false
                isSmaliOpen -> onSwitchSmaliTab(-1)
                else -> showExitConfirmDialog = true
            }
        }
        Surface(
            color = MtEditorColors.BodyBg,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (isSmaliOpen && activeSmaliTab != null) {
                        // ===== FULLSCREEN SMALI EDITOR (MT Manager Style) =====
                        val cursorPos = smaliFieldValue.selection.end.coerceIn(0, smaliFieldValue.text.length)
                        val lineNo = smaliFieldValue.text.substring(0, cursorPos).count { it == '\n' } + 1
                        val colNo = cursorPos - smaliFieldValue.text.lastIndexOf('\n', (cursorPos - 1).coerceAtLeast(0)).let { if (cursorPos == 0 || it == -1) -1 else it }

                        // Top Bar (#212121, 56.dp): ☰ | Explore | Undo | Redo | Save | Edit | ⋮
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .background(MtEditorColors.TopBar)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showSmaliDrawer = true },
                                modifier = Modifier.testTag("smali_nav_btn")
                            ) {
                                Icon(Icons.Filled.Menu, contentDescription = "Open classes", tint = MtEditorColors.TextPrimary)
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { showSmaliNavPopup = true },
                                modifier = Modifier.testTag("smali_explore_nav_btn")
                            ) {
                                Icon(Icons.Filled.Explore, contentDescription = "Navigation (C/F/M)", tint = MtEditorColors.TextPrimary)
                            }
                            IconButton(
                                enabled = smaliUndoStack.isNotEmpty(),
                                onClick = {
                                    if (smaliUndoStack.isNotEmpty()) {
                                        smaliRedoStack.add(activeSmaliTab.smaliContent)
                                        val prev = smaliUndoStack.removeAt(smaliUndoStack.lastIndex)
                                        onUpdateSmali(prev)
                                        smaliFieldValue = TextFieldValue(prev, TextRange(prev.length))
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Undo",
                                    tint = if (smaliUndoStack.isNotEmpty()) MtEditorColors.TextPrimary else MtEditorColors.TextDisabled
                                )
                            }
                            IconButton(
                                enabled = smaliRedoStack.isNotEmpty(),
                                onClick = {
                                    if (smaliRedoStack.isNotEmpty()) {
                                        smaliUndoStack.add(activeSmaliTab.smaliContent)
                                        val next = smaliRedoStack.removeAt(smaliRedoStack.lastIndex)
                                        onUpdateSmali(next)
                                        smaliFieldValue = TextFieldValue(next, TextRange(next.length))
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Redo,
                                    contentDescription = "Redo",
                                    tint = if (smaliRedoStack.isNotEmpty()) MtEditorColors.TextPrimary else MtEditorColors.TextDisabled
                                )
                            }
                            IconButton(
                                onClick = onCompileSmali,
                                modifier = Modifier.testTag("dex_compile_btn")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = "Save & Compile", tint = MtEditorColors.TextPrimary)
                            }
                            Box {
                                IconButton(
                                    onClick = { showSmaliEditMenu = true },
                                    modifier = Modifier.testTag("smali_edit_menu_btn")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit actions", tint = MtEditorColors.TextPrimary)
                                }
                                MtEditorEditMenu(
                                    expanded = showSmaliEditMenu,
                                    editable = !smaliReadOnly,
                                    onDismiss = { showSmaliEditMenu = false },
                                    onCopyLine = {
                                        val (s, e) = currentLineBounds(smaliFieldValue.text, cursorPos)
                                        clipboard.setText(AnnotatedString(smaliFieldValue.text.substring(s, e)))
                                    },
                                    onCutLine = {
                                        val text = smaliFieldValue.text
                                        val (s, e) = currentLineBounds(text, cursorPos)
                                        clipboard.setText(AnnotatedString(text.substring(s, e)))
                                        val delEnd = if (e < text.length && text[e] == '\n') e + 1 else e
                                        commitSmaliChange(text.removeRange(s, delEnd), s)
                                    },
                                    onDeleteLine = {
                                        val text = smaliFieldValue.text
                                        val (s, e) = currentLineBounds(text, cursorPos)
                                        val delEnd = if (e < text.length && text[e] == '\n') e + 1 else e
                                        commitSmaliChange(text.removeRange(s, delEnd), s)
                                    },
                                    onEmptyLine = {
                                        val text = smaliFieldValue.text
                                        val (s, e) = currentLineBounds(text, cursorPos)
                                        commitSmaliChange(text.replaceRange(s, e, ""), s)
                                    },
                                    onReplaceLine = {
                                        val text = smaliFieldValue.text
                                        val (s, e) = currentLineBounds(text, cursorPos)
                                        val clipText = clipboard.getText()?.text.orEmpty()
                                        commitSmaliChange(text.replaceRange(s, e, clipText), s + clipText.length)
                                    },
                                    onDuplicateLine = {
                                        val text = smaliFieldValue.text
                                        val (s, e) = currentLineBounds(text, cursorPos)
                                        val line = text.substring(s, e)
                                        commitSmaliChange(text.substring(0, e) + "\n" + line + text.substring(e), e + 1 + line.length)
                                    },
                                    onUppercase = {
                                        val sel = smaliFieldValue.selection
                                        val text = smaliFieldValue.text
                                        val (s, e) = if (sel.length > 0) sel.min to sel.max else currentLineBounds(text, cursorPos)
                                        commitSmaliChange(text.replaceRange(s, e, text.substring(s, e).uppercase()), e)
                                    },
                                    onLowercase = {
                                        val sel = smaliFieldValue.selection
                                        val text = smaliFieldValue.text
                                        val (s, e) = if (sel.length > 0) sel.min to sel.max else currentLineBounds(text, cursorPos)
                                        commitSmaliChange(text.replaceRange(s, e, text.substring(s, e).lowercase()), e)
                                    },
                                    onIncreaseIndent = {
                                        val text = smaliFieldValue.text
                                        val (s, e) = currentLineBounds(text, cursorPos)
                                        val line = text.substring(s, e)
                                        commitSmaliChange(text.replaceRange(s, e, "    $line"), e + 4)
                                    },
                                    onDecreaseIndent = {
                                        val text = smaliFieldValue.text
                                        val (s, e) = currentLineBounds(text, cursorPos)
                                        val line = text.substring(s, e)
                                        val stripped = when {
                                            line.startsWith("    ") -> line.drop(4)
                                            line.startsWith("\t") -> line.drop(1)
                                            else -> line.trimStart(' ')
                                        }
                                        val diff = line.length - stripped.length
                                        commitSmaliChange(text.replaceRange(s, e, stripped), (e - diff).coerceAtLeast(s))
                                    },
                                    onToggleComment = {
                                        val text = smaliFieldValue.text
                                        val (s, e) = currentLineBounds(text, cursorPos)
                                        val line = text.substring(s, e)
                                        val trimmed = line.trimStart()
                                        val updated = if (trimmed.startsWith("#")) {
                                            val idx = line.indexOf('#')
                                            val rm = if (idx + 1 < line.length && line[idx + 1] == ' ') 2 else 1
                                            line.removeRange(idx, idx + rm)
                                        } else {
                                            "# $line"
                                        }
                                        commitSmaliChange(text.replaceRange(s, e, updated), s + updated.length)
                                    },
                                    onReformatCode = { reformatActiveSmali() },
                                    onCustomize = { onOpenPreferences() }
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showSmaliOverflowMenu = true },
                                    modifier = Modifier.testTag("smali_overflow_btn")
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "Smali Menu", tint = MtEditorColors.TextPrimary)
                                }
                                DropdownMenu(
                                    expanded = showSmaliOverflowMenu,
                                    onDismissRequest = { showSmaliOverflowMenu = false },
                                    containerColor = MtEditorColors.MenuBg
                                ) {
                                    DropdownMenuItem(text = { Text("Search", color = MtEditorColors.TextPrimary) }, onClick = { showSmaliOverflowMenu = false; showSmaliInlineSearch = !showSmaliInlineSearch })
                                    DropdownMenuItem(text = { Text("Navigation (C / F / M)", color = MtEditorColors.TextPrimary) }, onClick = { showSmaliOverflowMenu = false; showSmaliNavPopup = true })
                                    DropdownMenuItem(text = { Text("Jump to line", color = MtEditorColors.TextPrimary) }, onClick = { showSmaliOverflowMenu = false; smaliShowJumpDialog = true })
                                    DropdownMenuItem(text = { Text("Soft wrap: ${if (smaliSoftWrap) "ON" else "OFF"}", color = MtEditorColors.TextPrimary) }, onClick = { showSmaliOverflowMenu = false; smaliSoftWrap = !smaliSoftWrap })
                                    DropdownMenuItem(text = { Text("Read-only mode: ${if (smaliReadOnly) "ON" else "OFF"}", color = MtEditorColors.TextPrimary) }, onClick = { showSmaliOverflowMenu = false; smaliReadOnly = !smaliReadOnly })
                                    DropdownMenuItem(text = { Text("Copy Smali", color = MtEditorColors.TextPrimary) }, onClick = { showSmaliOverflowMenu = false; clipboard.setText(AnnotatedString(activeSmaliTab.smaliContent)) })
                                    DropdownMenuItem(text = { Text("Preferences", color = MtEditorColors.TextPrimary) }, onClick = { showSmaliOverflowMenu = false; onOpenPreferences() })
                                    DropdownMenuItem(text = { Text("Close", color = MtEditorColors.TextPrimary) }, onClick = { showSmaliOverflowMenu = false; onCloseSmaliTab(state.activeSmaliIndex) })
                                }
                            }
                        }

                        // Sub-header (#2B2B2B, 28.dp): class simple name | line:col ...
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .background(MtEditorColors.SubBar)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = activeSmaliTab.simpleName,
                                fontSize = 12.sp,
                                color = MtEditorColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$lineNo:$colNo | ${if (activeSmaliTab.syntaxCheck.valid) "OK" else "ERR"}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = if (activeSmaliTab.syntaxCheck.valid) MtEditorColors.TextMuted else Color(0xFFFF8A65)
                            )
                        }

                        if (showSmaliInlineSearch) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MtEditorColors.SubBar)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BasicTextField(
                                    value = smaliSearchQuery,
                                    onValueChange = { smaliSearchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = MtEditorColors.TextPrimary, fontSize = 13.sp, fontFamily = JetBrainsMonoFontFamily),
                                    cursorBrush = SolidColor(MtEditorColors.AccentBlue),
                                    decorationBox = { inner ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(0.8.dp, MtEditorColors.GutterDivider, RoundedCornerShape(3.dp))
                                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                        ) {
                                            if (smaliSearchQuery.isEmpty()) {
                                                Text("Search in Smali...", color = MtEditorColors.TextMuted, fontSize = 12.5.sp)
                                            }
                                            inner()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${if (smaliSearchQuery.isBlank()) 0 else activeSmaliTab.smaliContent.split(smaliSearchQuery, ignoreCase = true).size - 1}",
                                    fontSize = 11.5.sp,
                                    color = MtEditorColors.AccentBlue
                                )
                                IconButton(onClick = { showSmaliInlineSearch = false }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close search", tint = MtEditorColors.TextMuted)
                                }
                            }
                        }

                        // Code body with gutter + vertical divider + peeking brush FAB
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(MtEditorColors.BodyBg)
                        ) {
                            val lines = remember(smaliFieldValue.text) { smaliFieldValue.text.split('\n') }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(smaliVerticalScroll)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(42.dp)
                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                ) {
                                    for (i in 1..lines.size.coerceAtMost(6000)) {
                                        val isLineHi = i == smaliHighlightedLine || i == lineNo
                                        Text(
                                            text = i.toString(),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            lineHeight = 18.sp,
                                            color = if (isLineHi) MtEditorColors.TextPrimary else MtEditorColors.LineNum,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (i == smaliHighlightedLine) MtEditorColors.AccentBlue.copy(alpha = 0.2f) else Color.Transparent)
                                                .clickable { smaliHighlightedLine = i }
                                        )
                                    }
                                }
                                VerticalDivider(
                                    color = MtEditorColors.GutterDivider,
                                    thickness = 1.dp,
                                    modifier = Modifier.fillMaxHeight()
                                )
                                val editorBoxMod = if (smaliSoftWrap) {
                                    Modifier.weight(1f).padding(vertical = 8.dp)
                                } else {
                                    Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)
                                }
                                Box(modifier = editorBoxMod) {
                                    // Full-width warm plum/mauve highlight band behind `.method ...` declaration lines
                                    Column(modifier = Modifier.matchParentSize()) {
                                        for (i in lines.indices.take(6000)) {
                                            val isMethodLine = lines[i].trimStart().startsWith(".method ")
                                            val isSelected = (i + 1) == smaliHighlightedLine
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(18.dp)
                                                    .background(
                                                        when {
                                                            isMethodLine -> Color(0xFF3D2D33)
                                                            isSelected -> Color(0xFF2196F3).copy(alpha = 0.14f)
                                                            else -> Color.Transparent
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                    BasicTextField(
                                        value = smaliFieldValue,
                                        onValueChange = { next ->
                                            if (smaliReadOnly) {
                                                smaliFieldValue = next.copy(text = activeSmaliTab.smaliContent)
                                            } else {
                                                if (next.text != activeSmaliTab.smaliContent) {
                                                    if (smaliUndoStack.size > 40) smaliUndoStack.removeAt(0)
                                                    smaliUndoStack.add(activeSmaliTab.smaliContent)
                                                    smaliRedoStack.clear()
                                                    onUpdateSmali(next.text)
                                                }
                                                smaliFieldValue = next
                                            }
                                        },
                                        readOnly = smaliReadOnly,
                                        visualTransformation = smaliHighlighter,
                                        textStyle = TextStyle(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                            color = MtEditorColors.TextCode
                                        ),
                                        cursorBrush = SolidColor(MtEditorColors.AccentBlue),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 8.dp)
                                    )
                                }
                            }

                            // Floating Orange Brush FAB peeking from right edge (formats Smali)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .offset(x = 12.dp)
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clickable { reformatActiveSmali() }
                                    .testTag("smali_format_fab"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .shadow(6.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(MtEditorColors.BrushOrange),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Brush,
                                        contentDescription = "Format Smali",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Bottom Quick-Symbol Bar (#212121, 48.dp)
                        val inserts = listOf(
                            "→" to "->",
                            "/" to "/",
                            "+" to "+",
                            "-" to "-",
                            "*" to "*",
                            "=" to "=",
                            "<" to "<",
                            ">" to ">",
                            "{" to "{",
                            "}" to "}",
                            "\"" to "\"",
                            "'" to "'",
                            ":" to ":",
                            ";" to ";",
                            "const/4" to "const/4 v0, 0x1",
                            "return-void" to "return-void",
                            "invoke-virtual" to "invoke-virtual {p0}, ",
                            "invoke-static" to "invoke-static {}, "
                        )
                        HorizontalDivider(color = MtEditorColors.GutterDivider, thickness = 0.8.dp)
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(MtEditorColors.TopBar)
                        ) {
                            val coreKeyWidth = (maxWidth / 8f).coerceAtLeast(48.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                inserts.forEachIndexed { idx, (label, snippet) ->
                                    Box(
                                        modifier = Modifier
                                            .then(
                                                if (idx < 8) Modifier.width(coreKeyWidth)
                                                else Modifier.minimumInteractiveComponentSize().padding(horizontal = 10.dp)
                                            )
                                            .height(48.dp)
                                            .clickable {
                                                if (!smaliReadOnly) {
                                                    val text = smaliFieldValue.text
                                                    val s = smaliFieldValue.selection.min.coerceIn(0, text.length)
                                                    val e = smaliFieldValue.selection.max.coerceIn(0, text.length)
                                                    val updated = text.replaceRange(s, e, snippet)
                                                    commitSmaliChange(updated, s + snippet.length)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = if (label.length == 1) 16.sp else 12.sp,
                                            color = MtEditorColors.TextPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // ===== DEX EDITOR PLUS MAIN SCREEN (MT Manager Style) =====
                        // Top Bar (#212121, 56.dp): ☰ | Dex Editor plus + Temporary project | Hammer | ⋮
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .background(MtEditorColors.TopBar)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showExitConfirmDialog = true },
                                modifier = Modifier.testTag("dex_editor_back")
                            ) {
                                Icon(Icons.Filled.Menu, contentDescription = "Menu", tint = MtEditorColors.TextPrimary)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                                    .clickable(enabled = state.availableDexEntries.size > 1) { onOpenMultiDexPicker() }
                            ) {
                                Text(
                                    text = "Dex Editor plus",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitleLabel = if (state.isMultiDexActive) {
                                    "${state.selectedDexEntries.size} DEX merged"
                                } else {
                                    "Temporary project"
                                }
                                Text(
                                    text = subtitleLabel,
                                    fontSize = 11.5.sp,
                                    color = MtEditorColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { showCompileOpts = !showCompileOpts },
                                modifier = Modifier.testTag("dex_build_opts_btn")
                            ) {
                                Icon(Icons.Filled.Build, contentDescription = "Compilation Options", tint = MtEditorColors.TextPrimary)
                            }
                            Box {
                                IconButton(
                                    onClick = { showDexOverflowMenu = true },
                                    modifier = Modifier.testTag("dex_overflow_menu_btn")
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "DEX Menu", tint = MtEditorColors.TextPrimary)
                                }
                                DropdownMenu(
                                    expanded = showDexOverflowMenu,
                                    onDismissRequest = { showDexOverflowMenu = false },
                                    containerColor = MtEditorColors.MenuBg
                                ) {
                                    DropdownMenuItem(text = { Text("Save as Project", color = MtEditorColors.TextPrimary) }, onClick = { showDexOverflowMenu = false; onSaveAsProject() })
                                    DropdownMenuItem(text = { Text("Select dex", color = MtEditorColors.TextPrimary) }, onClick = { showDexOverflowMenu = false; onOpenMultiDexPicker() })
                                    DropdownMenuItem(text = { Text(if (showExplorerFilter) "Hide class filter" else "Filter classes", color = MtEditorColors.TextPrimary) }, onClick = { showDexOverflowMenu = false; onSelectTab(DexEditorTab.EXPLORER); showExplorerFilter = !showExplorerFilter })
                                    DropdownMenuItem(text = { Text("Compilation options", color = MtEditorColors.TextPrimary) }, onClick = { showDexOverflowMenu = false; showCompileOpts = !showCompileOpts })
                                    DropdownMenuItem(text = { Text("Backup", color = MtEditorColors.TextPrimary) }, onClick = { showDexOverflowMenu = false; onBackupDex() })
                                    DropdownMenuItem(text = { Text("Preferences", color = MtEditorColors.TextPrimary) }, onClick = { showDexOverflowMenu = false; onOpenPreferences() })
                                    DropdownMenuItem(text = { Text("Exit", color = MtEditorColors.TextPrimary) }, onClick = { showDexOverflowMenu = false; showExitConfirmDialog = true })
                                }
                            }
                        }

                        // Compilation Options Collapsible Panel
                        if (showCompileOpts) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF262626))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "DEX ${model?.dexVersion ?: "?"} • $methodCount / ${SmaliDexEngine.DEX_METHOD_LIMIT} methods",
                                        fontSize = 12.sp,
                                        color = if (methodCount > 60000) Color(0xFFFFB74D) else MtEditorColors.TextMuted
                                    )
                                    Text(
                                        "Target: ${state.dexVersionTarget}",
                                        fontSize = 11.5.sp,
                                        color = MtEditorColors.AccentBlue,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { methodRatio },
                                    color = if (methodCount > 60000) Color(0xFFFFB74D) else MtEditorColors.AccentBlue,
                                    trackColor = Color(0xFF3E3E3E),
                                    modifier = Modifier.fillMaxWidth().height(2.5.dp)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("035", "037", "038", "039").forEach { ver ->
                                        FilterChip(
                                            selected = state.dexVersionTarget == ver,
                                            onClick = { onUpdateCompileOpts(ver, null, null, null, null, null) },
                                            label = { Text(ver, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StripOptChip(".source", state.stripSource) { onUpdateCompileOpts(null, !state.stripSource, null, null, null, null) }
                                    StripOptChip(".line", state.stripLine) { onUpdateCompileOpts(null, null, !state.stripLine, null, null, null) }
                                    StripOptChip(".param", state.stripParam) { onUpdateCompileOpts(null, null, null, !state.stripParam, null, null) }
                                    StripOptChip(".prologue", state.stripPrologue) { onUpdateCompileOpts(null, null, null, null, !state.stripPrologue, null) }
                                    StripOptChip(".local", state.stripLocal) { onUpdateCompileOpts(null, null, null, null, null, !state.stripLocal) }
                                }
                            }
                            HorizontalDivider(color = MtEditorColors.GutterDivider, thickness = 0.8.dp)
                        }

                        // Tab Bar (#2B2B2B, 46.dp): EXPLORER | HISTORY | SEARCH | STRINGS
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .background(MtEditorColors.SubBar)
                        ) {
                            listOf("EXPLORER", "HISTORY", "SEARCH", "STRINGS").forEachIndexed { idx, label ->
                                val selected = state.activeTab.ordinal == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { onSelectTab(DexEditorTab.entries[idx]) }
                                        .testTag("dex_tab_${label.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (selected) Color.White else Color(0xFFA0A0A0),
                                        maxLines = 1
                                    )
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .height(2.5.dp)
                                                .background(MtEditorColors.AccentBlue)
                                        )
                                    }
                                }
                            }
                        }

                        // Tab Content Area (#303030) with peeking orange brush FAB
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(MtEditorColors.BodyBg)
                        ) {
                            when (state.activeTab) {
                                DexEditorTab.EXPLORER -> {
                                    val explorerClasses = state.effectiveClasses
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (showExplorerFilter) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(MtEditorColors.SubBar)
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Filled.Search, contentDescription = null, tint = MtEditorColors.TextMuted, modifier = Modifier.size(18.dp))
                                                BasicTextField(
                                                    value = clsFilter,
                                                    onValueChange = { clsFilter = it },
                                                    singleLine = true,
                                                    textStyle = TextStyle(color = MtEditorColors.TextPrimary, fontSize = 13.5.sp),
                                                    cursorBrush = SolidColor(MtEditorColors.AccentBlue),
                                                    decorationBox = { inner ->
                                                        Box(modifier = Modifier.fillMaxWidth()) {
                                                            if (clsFilter.isEmpty()) {
                                                                Text("Filter ${explorerClasses.size} classes...", color = MtEditorColors.TextMuted, fontSize = 13.sp)
                                                            }
                                                            inner()
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(onClick = { clsFilter = ""; showExplorerFilter = false }) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Close filter", tint = MtEditorColors.TextMuted)
                                                }
                                            }
                                            HorizontalDivider(color = MtEditorColors.GutterDivider, thickness = 0.8.dp)
                                        }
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
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MtEditorColors.BodyBg)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(34.dp)
                                                .background(Color(0xFF383838))
                                                .padding(horizontal = 14.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text("Recently", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFFB8B8B8))
                                        }
                                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                                            if (state.classHistory.isEmpty()) {
                                                item {
                                                    Text(
                                                        "Opened classes will appear here.",
                                                        fontSize = 13.sp,
                                                        color = MtEditorColors.TextMuted,
                                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                                                    )
                                                }
                                            } else {
                                                items(state.classHistory) { desc ->
                                                    val simple = desc.substringAfterLast('/').removeSuffix(";")
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(52.dp)
                                                            .clickable { onOpenClass(desc) }
                                                            .padding(horizontal = 14.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        DexCircleBadge("C", Color(0xFF1E88E5), sizeDp = 28.dp)
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(simple, fontSize = 14.5.sp, color = MtEditorColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            Text(desc, fontSize = 11.sp, color = MtEditorColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                DexEditorTab.SEARCH -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MtEditorColors.BodyBg)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(34.dp)
                                                .background(Color(0xFF383838))
                                                .padding(horizontal = 14.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text("Function", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFFB8B8B8))
                                        }
                                        MtFunctionRow(Icons.Filled.Search, "Start a new search") { showNewSearchDialog = true }
                                        if (state.searchHits.isNotEmpty()) {
                                            MtFunctionRow(Icons.Filled.FilterList, "Search in current results") { showNewSearchDialog = true }
                                            MtFunctionRow(Icons.Filled.FindReplace, "Replace in current results") { showQuickReplace = true }
                                            MtFunctionRow(Icons.Filled.ClearAll, "Clear search results") { onClearSearchResults() }
                                        }
                                        if (state.searchQuery.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(40.dp)
                                                    .background(Color(0xFF383838))
                                                    .padding(start = 14.dp, end = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "search results (${state.searchHits.size}) - ${state.searchQuery}",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFFB8B8B8),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Box {
                                                    IconButton(onClick = { showSearchResultsMenu = true }) {
                                                        Icon(Icons.Filled.MoreVert, contentDescription = "Results menu", tint = Color(0xFFB8B8B8), modifier = Modifier.size(18.dp))
                                                    }
                                                    DropdownMenu(
                                                        expanded = showSearchResultsMenu,
                                                        onDismissRequest = { showSearchResultsMenu = false },
                                                        containerColor = MtEditorColors.MenuBg
                                                    ) {
                                                        DropdownMenuItem(text = { Text("New search", color = MtEditorColors.TextPrimary) }, onClick = { showSearchResultsMenu = false; showNewSearchDialog = true })
                                                        DropdownMenuItem(text = { Text("Replace in results", color = MtEditorColors.TextPrimary) }, onClick = { showSearchResultsMenu = false; showQuickReplace = true })
                                                        DropdownMenuItem(text = { Text("Clear results", color = MtEditorColors.TextPrimary) }, onClick = { showSearchResultsMenu = false; onClearSearchResults() })
                                                    }
                                                }
                                            }
                                        }
                                        DexSearchResultsTree(
                                            hits = state.searchHits,
                                            originMap = state.searchHitOriginMap,
                                            isMultiDexActive = state.isMultiDexActive,
                                            onOpenClass = onOpenClass
                                        )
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
                                    Column(modifier = Modifier.fillMaxSize().background(MtEditorColors.BodyBg)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF383838))
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(
                                                onClick = onReloadStrings,
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = MtEditorColors.TextPrimary, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Reload", color = MtEditorColors.TextPrimary, fontSize = 12.5.sp)
                                            }
                                            TextButton(
                                                onClick = { showStringFilterDialog = true },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(Icons.Filled.FilterList, contentDescription = null, tint = if (strFilterQuery.isBlank()) MtEditorColors.TextPrimary else MtEditorColors.AccentBlue, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(if (strFilterQuery.isBlank()) "Filter" else "Filter*", color = if (strFilterQuery.isBlank()) MtEditorColors.TextPrimary else MtEditorColors.AccentBlue, fontSize = 12.5.sp)
                                            }
                                            TextButton(
                                                onClick = { showQuickReplace = true },
                                                modifier = Modifier.height(48.dp).testTag("dex_quick_replace_btn")
                                            ) {
                                                Icon(Icons.Filled.FindReplace, contentDescription = null, tint = MtEditorColors.TextPrimary, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Replace", color = MtEditorColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                            }
                                            if (state.stringEdits.isNotEmpty()) {
                                                TextButton(
                                                    onClick = {
                                                        onApplyTranslations()
                                                        showReplaceInfoPopup = true
                                                    },
                                                    modifier = Modifier.height(48.dp).testTag("dex_apply_strings_btn")
                                                ) {
                                                    Text(
                                                        "APPLY (${state.stringEdits.size})",
                                                        color = Color(0xFF4CAF50),
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                        if (state.modifiedStrings.isNotEmpty() || state.stringEdits.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color(0xFF263829))
                                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "Modified: ${state.modifiedStrings.size + state.stringEdits.size} • Total replaced: ${state.totalReplacedCount}",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFF81C784)
                                                )
                                                if (state.lastBackupPath.isNotEmpty()) {
                                                    Text(".bak saved", fontSize = 10.5.sp, color = MtEditorColors.TextMuted)
                                                }
                                            }
                                        }
                                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                                            items(strs) { str ->
                                                val isPendingEdit = state.stringEdits.containsKey(str)
                                                val isAppliedModified = str in state.modifiedStrings
                                                val displayVal = state.stringEdits[str] ?: str
                                                val hlColor = when {
                                                    isPendingEdit -> Color(0xFFFFB74D)
                                                    isAppliedModified -> Color(0xFF81C784)
                                                    else -> MtEditorColors.TextPrimary
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(
                                                            when {
                                                                isPendingEdit -> Color(0xFF3E3524)
                                                                isAppliedModified -> Color(0xFF253528)
                                                                else -> MtEditorColors.BodyBg
                                                            }
                                                        )
                                                        .clickable { editStringTarget = str }
                                                        .padding(horizontal = 14.dp, vertical = 11.dp)
                                                ) {
                                                    Text(
                                                        text = displayVal,
                                                        fontSize = 13.5.sp,
                                                        color = hlColor,
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (isPendingEdit) {
                                                        Text(
                                                            text = "was: $str",
                                                            fontSize = 11.sp,
                                                            color = MtEditorColors.TextMuted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                HorizontalDivider(color = MtEditorColors.GutterDivider.copy(alpha = 0.45f), thickness = 0.6.dp)
                                            }
                                        }
                                    }
                                }
                            }

                            // Floating Orange Brush FAB peeking from right edge (matches MT screenshot)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 84.dp)
                                    .offset(x = 12.dp)
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clickable {
                                        if (state.activeTab == DexEditorTab.EXPLORER) {
                                            showExplorerFilter = !showExplorerFilter
                                        } else {
                                            showNewSearchDialog = true
                                        }
                                    }
                                    .testTag("dex_brush_fab"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .shadow(6.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(MtEditorColors.BrushOrange),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Brush,
                                        contentDescription = "Quick action",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Persistent MT Charcoal Bottom Workflow Bar (AUTO SIGN | SAVE AND EXIT)
                        HorizontalDivider(color = MtEditorColors.GutterDivider, thickness = 0.8.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MtEditorColors.TopBar)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (state.autoSignOnSave) Color(0xFF1F3142) else Color(0xFF2D2D2D),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .border(
                                        1.dp,
                                        if (state.autoSignOnSave) MtEditorColors.AccentBlue else Color(0xFF4B4B4B),
                                        RoundedCornerShape(4.dp)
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Security,
                                        contentDescription = "AUTO SIGN",
                                        tint = if (state.autoSignOnSave) MtEditorColors.AccentBlue else MtEditorColors.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (state.autoSignOnSave) "AUTO SIGN: ON" else "AUTO SIGN: OFF",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (state.autoSignOnSave) Color.White else MtEditorColors.TextMuted,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${state.signScheme.label} • Hold for keys",
                                            fontSize = 9.5.sp,
                                            color = MtEditorColors.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = onSaveAndExit,
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MtEditorColors.AccentBlue),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .height(48.dp)
                                    .testTag("dex_save_and_exit_btn")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SAVE AND EXIT", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                    }
                }

                // Left Open-Classes Drawer inside Smali Editor (matches MtEditorBufferDrawer)
                if (showSmaliDrawer && isSmaliOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.56f))
                            .clickable { showSmaliDrawer = false }
                    ) {
                        Column(
                            modifier = Modifier
                                .width(300.dp)
                                .fillMaxHeight()
                                .background(MtEditorColors.BodyBg)
                                .clickable(enabled = false) {}
                                .testTag("smali_open_classes_drawer")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .background(MtEditorColors.TopBar)
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Dex Editor plus",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp)) {
                                itemsIndexed(state.openSmaliTabs, key = { idx, t -> "${t.classDescriptor}_$idx" }) { idx, sTab ->
                                    val isAct = idx == state.activeSmaliIndex
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .background(if (isAct) MtEditorColors.ActiveDrawerRow else Color.Transparent)
                                            .clickable {
                                                onSwitchSmaliTab(idx)
                                                showSmaliDrawer = false
                                            }
                                            .padding(start = 14.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        DexCircleBadge("C", Color(0xFF1E88E5), sizeDp = 26.dp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sTab.simpleName,
                                                fontSize = 14.sp,
                                                fontWeight = if (isAct) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isAct) Color.White else MtEditorColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = sTab.classDescriptor,
                                                fontSize = 10.5.sp,
                                                color = MtEditorColors.TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onCloseSmaliTab(idx) }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Close class", tint = MtEditorColors.TextMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MtEditorColors.GutterDivider, thickness = 0.8.dp)
                            TextButton(
                                onClick = {
                                    showSmaliDrawer = false
                                    onSwitchSmaliTab(-1)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .background(MtEditorColors.SubBar)
                            ) {
                                Text("BACK TO EXPLORER", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            }
                        }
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

    // Replace Info Popup (Flat Charcoal MT Style)
    if (showReplaceInfoPopup) {
        Dialog(onDismissRequest = { showReplaceInfoPopup = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color(0xFF424242),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth(0.84f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                    Text("Info", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Total replaced ${state.totalReplacedCount} times in ${state.modifiedStrings.size} string(s).",
                        fontSize = 14.5.sp,
                        color = Color(0xFFEBEBEB)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showReplaceInfoPopup = false }) {
                            Text("CLOSE", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Navigation Popup (C blue / F amber / M red)
    if (showSmaliNavPopup && isSmaliOpen && activeSmaliTab != null) {
        DexNavigationPopupDialog(
            classDescriptor = activeSmaliTab.classDescriptor,
            smaliContent = activeSmaliTab.smaliContent,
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
        Dialog(onDismissRequest = { smaliShowJumpDialog = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color(0xFF424242),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth(0.84f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                    Text("Jump to line", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = smaliJumpInput,
                        onValueChange = { smaliJumpInput = it.filter { c -> c.isDigit() } },
                        singleLine = true,
                        placeholder = { Text("Line number", color = MtEditorColors.TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = MtEditorColors.AccentBlue,
                            unfocusedBorderColor = Color(0xFF888888),
                            cursorColor = MtEditorColors.AccentBlue
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { smaliShowJumpDialog = false }) {
                            Text("CANCEL", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = {
                            val target = smaliJumpInput.toIntOrNull() ?: 1
                            smaliShowJumpDialog = false
                            scrollToSmaliLine(target)
                        }) {
                            Text("OK", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
                        }
                    }
                }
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

    // Long-Press Signature Settings Dialog (Flat Charcoal MT Style)
    if (showSignSettings) {
        Dialog(onDismissRequest = { showSignSettings = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color(0xFF424242),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth(0.88f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Signature Settings", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("SIGNING SCHEME", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MtEditorColors.AccentBlue)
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
                    Text("KEY PROFILE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MtEditorColors.AccentBlue)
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
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (selected) Color(0xFF28425C) else Color(0xFF353535))
                                    .clickable { onUpdateSignSettings(state.signScheme, profile.id) }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.displayName,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = profile.distinguishedName,
                                        fontSize = 10.sp,
                                        color = MtEditorColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MtEditorColors.AccentBlue, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showSignSettings = false }) {
                            Text("DONE", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
                        }
                    }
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

    // "Do you want to compile and save the file?" Exit Confirmation Dialog (Flat Charcoal MT Style)
    if (showExitConfirmDialog) {
        Dialog(onDismissRequest = { showExitConfirmDialog = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color(0xFF424242),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth(0.88f)
            ) {
                Column(modifier = Modifier.padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 10.dp)) {
                    Text("Exit", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Do you want to compile and save the file?",
                        fontSize = 14.5.sp,
                        color = Color(0xFFEBEBEB)
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { showExitConfirmDialog = false; onClose() }) {
                            Text("EXIT", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
                        }
                        Row {
                            TextButton(onClick = { showExitConfirmDialog = false }) {
                                Text("CANCEL", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { showExitConfirmDialog = false; onSaveAndExit() }) {
                                Text("SAVE & EXIT", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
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
    val accentBlue = Color(0xFF2196F3)
    var showKeyPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color(0xFF424242),
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            Column(
                modifier = Modifier.padding(top = 22.dp, start = 22.dp, end = 22.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Tip", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(
                    "File ${pending.dexEntry} has been modified. Do you want to update it?",
                    fontSize = 14.sp,
                    color = Color(0xFFEBEBEB)
                )
                Text(
                    "Total replaced ${pending.totalReplaced} times in ${pending.affectedClassCount} classes.\nBackup (.bak) will be saved to Projects/Temp/.",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = Color(0xFFBDBDBD)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .combinedClickable(
                            onClick = onToggleAutoSign,
                            onLongClick = { showKeyPicker = true }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DexFlatCheckbox(
                        checked = pending.autoSign,
                        onToggle = onToggleAutoSign,
                        label = "AUTO SIGN (${pending.signScheme.label})",
                        labelColor = accentBlue
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = onConfirmUpdate,
                        modifier = Modifier.testTag("confirm_dex_apk_update_btn")
                    ) {
                        Text("OK", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
            }
        }
    }

    if (showKeyPicker) {
        Dialog(onDismissRequest = { showKeyPicker = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            BackHandler { showKeyPicker = false }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color(0xFF424242),
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth(0.88f)
            ) {
                Column(
                    modifier = Modifier.padding(top = 22.dp, start = 22.dp, end = 22.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Signature Settings", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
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
                                .height(48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (selected) Color(0xFF333333) else Color.Transparent)
                                .clickable { onUpdateSignSettings(pending.signScheme, profile.id) }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                profile.displayName,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) accentBlue else Color(0xFFEBEBEB)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showKeyPicker = false }) {
                            Text("DONE", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                    }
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color(0xFFCFCFCF), modifier = Modifier.size(20.dp))
        Text(label, fontSize = 14.5.sp, color = Color(0xFFEBEBEB))
    }
}

@Composable
private fun StripOptChip(label: String, checked: Boolean, onToggle: () -> Unit) {
    FilterChip(selected = checked, onClick = onToggle, label = { Text(label, fontSize = 11.sp) })
}

private class SmaliSyntaxHighlightTransformation(
    private val directiveColor: Color,
    private val modifierColor: Color,
    private val registerColor: Color,
    private val stringColor: Color,
    private val commentColor: Color,
    private val typeColor: Color,
    private val labelColor: Color,
    private val memberColor: Color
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
        apply("\\.(class|super|source|implements|annotation|end annotation|field|end field|method|end method|locals|registers|line|param|end param|prologue|local|end local|restart local|catch|catchall|packed-switch|sparse-switch|array-data)\\b", SpanStyle(color = directiveColor, fontWeight = FontWeight.Medium))
        apply("\\b(public|private|protected|static|final|synthetic|constructor|abstract|native)\\b", SpanStyle(color = modifierColor))
        apply("\\b[vp][0-9]+\\b", SpanStyle(color = registerColor))
        apply("\\b(?:0x[0-9a-fA-F]+|[0-9]+)\\b", SpanStyle(color = registerColor))
        apply("->([A-Za-z0-9_<>$]+)", SpanStyle(color = memberColor))
        apply("L[A-Za-z0-9_$/]+;", SpanStyle(color = typeColor))
        apply(":(?:cond|goto|try_start|try_end|catch|catchall|pswitch|sswitch|array)_[A-Za-z0-9_]+", SpanStyle(color = labelColor))
        apply("\"[^\"]*\"", SpanStyle(color = stringColor))
        apply("#.*$", SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}
