package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.net.URLConnection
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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import com.example.data.WebFileOpenMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ArscEditorEngine
import com.example.ui.components.Neon3DCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.ArscEditorState
import com.example.viewmodel.BulkReplaceState
import com.example.viewmodel.BulkReplaceTarget
import com.example.viewmodel.EditorKind
import com.example.viewmodel.HtmlPreviewState
import com.example.viewmodel.TextBufferTab
import java.io.File
import java.util.Locale
import java.util.regex.Pattern

private val ARSC_RESOURCE_TYPES = listOf(
    "ALL", "attr", "color", "dimen", "drawable", "font",
    "id", "integer", "layout", "mipmap", "string", "style", "xml"
)

@Composable
fun ArscEditorModal(
    state: ArscEditorState,
    onUpdateFilters: (type: String?, valueQuery: String?, idQuery: String?) -> Unit,
    onToggleTranslationMode: () -> Unit,
    onEditStringValue: (poolIndex: Int, newValue: String) -> Unit,
    onAddPoolString: (String) -> Unit,
    onSaveEdits: () -> Unit,
    onOpenBulkReplace: () -> Unit,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val doc = state.document
    var showAddDialog by remember { mutableStateOf(false) }
    var newPoolString by remember { mutableStateOf("") }
    var editingPoolIdx by remember { mutableIntStateOf(-1) }

    val filteredEntries = remember(doc, state.selectedTypeFilter, state.valueSearchQuery, state.idSearchQuery) {
        doc?.entries.orEmpty().filter { e ->
            val typeOk = state.selectedTypeFilter == "ALL" || e.typeName.equals(state.selectedTypeFilter, ignoreCase = true)
            val valOk = state.valueSearchQuery.isBlank() ||
                e.valuePreview.contains(state.valueSearchQuery, ignoreCase = true) ||
                e.keyName.contains(state.valueSearchQuery, ignoreCase = true)
            val idOk = state.idSearchQuery.isBlank() ||
                e.resourceIdHex.contains(state.idSearchQuery.trim(), ignoreCase = true)
            typeOk && valOk && idOk
        }.take(400)
    }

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
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("arsc_exit_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit ARSC", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ARSC Editor • ${doc?.packageName.orEmpty()}", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary, maxLines = 1)
                        Text(
                            "Pool: ${doc?.globalStrings?.size ?: 0} strings • Entries: ${doc?.entries?.size ?: 0}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = extras.primaryGlow
                        )
                    }
                    IconButton(onClick = onToggleTranslationMode) {
                        Icon(
                            Icons.Filled.Translate,
                            contentDescription = "Translation mode",
                            tint = if (state.translationMode) extras.successGlow else extras.textMuted
                        )
                    }
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add String", tint = extras.secondaryGlow)
                    }
                    IconButton(onClick = onOpenBulkReplace) {
                        Icon(Icons.Filled.FindReplace, contentDescription = "Bulk Replace", tint = extras.primaryGlow)
                    }
                    if (state.editedStringsByIndex.isNotEmpty()) {
                        IconButton(onClick = onSaveEdits, modifier = Modifier.testTag("arsc_save_btn")) {
                            Icon(Icons.Filled.Save, contentDescription = "Save ARSC", tint = extras.successGlow)
                        }
                    }
                }

                HorizontalDivider(color = extras.border)

                // Search inputs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.valueSearchQuery,
                        onValueChange = { onUpdateFilters(null, it, null) },
                        placeholder = { Text("Search resource value / key", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = state.idSearchQuery,
                        onValueChange = { onUpdateFilters(null, null, it) },
                        placeholder = { Text("ID (0x7F...)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Type Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ARSC_RESOURCE_TYPES.forEach { t ->
                        FilterChip(
                            selected = state.selectedTypeFilter == t,
                            onClick = { onUpdateFilters(t, null, null) },
                            label = { Text(t, fontSize = 11.sp) }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredEntries, key = { "${it.resourceIdHex}_${it.keyName}_${it.globalStringIndex}" }) { item ->
                        ArscEntryRow(
                            item = item,
                            editedMap = state.editedStringsByIndex,
                            translationMode = state.translationMode,
                            isInlineEditing = editingPoolIdx >= 0 && editingPoolIdx == item.globalStringIndex,
                            onTapEdit = {
                                if (item.globalStringIndex >= 0) {
                                    editingPoolIdx = if (editingPoolIdx == item.globalStringIndex) -1 else item.globalStringIndex
                                }
                            },
                            onChangeValue = { newVal ->
                                if (item.globalStringIndex >= 0) onEditStringValue(item.globalStringIndex, newVal)
                            }
                        )
                    }
                }

                // Bottom Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extras.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { showAddDialog = true }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onSaveEdits,
                        enabled = state.editedStringsByIndex.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Save (${state.editedStringsByIndex.size})", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Exit")
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = extras.surface,
            title = { Text("Add String to Global Pool", color = extras.primaryGlow) },
            text = {
                OutlinedTextField(
                    value = newPoolString,
                    onValueChange = { newPoolString = it },
                    placeholder = { Text("Enter new string value...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddPoolString(newPoolString)
                    newPoolString = ""
                    showAddDialog = false
                }) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ArscEntryRow(
    item: ArscEditorEngine.ResourceEntryItem,
    editedMap: Map<Int, String>,
    translationMode: Boolean,
    isInlineEditing: Boolean,
    onTapEdit: () -> Unit,
    onChangeValue: (String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val currentVal = if (item.globalStringIndex >= 0) {
        editedMap[item.globalStringIndex] ?: item.valuePreview
    } else item.valuePreview
    val isModified = item.globalStringIndex >= 0 && editedMap.containsKey(item.globalStringIndex)

    Neon3DCard(
        taskState = if (isModified) TaskVisualState.SUCCESS else TaskVisualState.IDLE,
        cornerRadius = 10.dp,
        onClick = if (item.globalStringIndex >= 0) onTapEdit else null
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("@${item.typeName}/${item.keyName}", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = extras.primaryGlow)
                Text(item.resourceIdHex, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.secondaryGlow)
            }
            if ((translationMode || isInlineEditing) && item.globalStringIndex >= 0) {
                OutlinedTextField(
                    value = currentVal,
                    onValueChange = onChangeValue,
                    singleLine = true,
                    label = { Text("Pool #${item.globalStringIndex}", fontSize = 10.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(currentVal, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun WebFunctionsDialog(
    filePath: String,
    currentOpenMode: WebFileOpenMode = WebFileOpenMode.ASK,
    onChangeOpenMode: (WebFileOpenMode) -> Unit = {},
    onEdit: (String) -> Unit,
    onPreview: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val file = File(filePath)
    val rootDir = file.parent ?: "/"
    val isMarkdown = file.name.endsWith(".md", true) || file.name.endsWith(".markdown", true)
    var selectedMode by remember(currentOpenMode) { mutableStateOf(currentOpenMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = extras.surfaceElevated,
        icon = { Icon(Icons.Filled.Language, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(28.dp)) },
        title = {
            Text(
                if (isMarkdown) "Markdown Functions" else "Web Functions",
                color = extras.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(file.name, fontWeight = FontWeight.Bold, color = extras.textPrimary)
                Text("Root dir: $rootDir", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted)
                HorizontalDivider(color = extras.border.copy(alpha = 0.6f))
                Text("Default opening mode", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = extras.primaryGlow)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        WebFileOpenMode.ASK to "Ask",
                        WebFileOpenMode.EDIT to "Edit",
                        WebFileOpenMode.PREVIEW to "Preview"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = {
                                selectedMode = mode
                                onChangeOpenMode(mode)
                            },
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onEdit(filePath) },
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("EDIT")
                }
                Button(
                    onClick = { onPreview(filePath) },
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = extras.background, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PREVIEW", color = extras.background, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun renderMarkdownToHtml(md: String, isDark: Boolean): String {
    val bg = if (isDark) "#0E1117" else "#FFFFFF"
    val fg = if (isDark) "#E6EDF3" else "#1F2328"
    val muted = if (isDark) "#8B949E" else "#656D76"
    val card = if (isDark) "#161B22" else "#F6F8FA"
    val accent = if (isDark) "#56CCF2" else "#0284C7"

    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    fun inline(s: String): String {
        var r = esc(s)
        r = r.replace(Regex("`([^`]+)`")) { "<code>${it.groupValues[1]}</code>" }
        r = r.replace(Regex("\\*\\*([^*]+)\\*\\*")) { "<strong>${it.groupValues[1]}</strong>" }
        r = r.replace(Regex("\\*([^*]+)\\*")) { "<em>${it.groupValues[1]}</em>" }
        r = r.replace(Regex("\\[([^]]+)]\\(([^)]+)\\)")) { "<span style='color:$accent;text-decoration:underline'>${it.groupValues[1]}</span>" }
        return r
    }

    val body = StringBuilder()
    var inCode = false
    for (line in md.lines()) {
        val trim = line.trim()
        if (trim.startsWith("```")) {
            if (!inCode) {
                body.append("<pre><code>")
                inCode = true
            } else {
                body.append("</code></pre>")
                inCode = false
            }
            continue
        }
        if (inCode) {
            body.append(esc(line)).append('\n')
            continue
        }
        when {
            trim.startsWith("### ") -> body.append("<h3>").append(inline(trim.removePrefix("### "))).append("</h3>")
            trim.startsWith("## ") -> body.append("<h2>").append(inline(trim.removePrefix("## "))).append("</h2>")
            trim.startsWith("# ") -> body.append("<h1>").append(inline(trim.removePrefix("# "))).append("</h1>")
            trim == "---" || trim == "***" -> body.append("<hr/>")
            trim.startsWith("> ") -> body.append("<blockquote>").append(inline(trim.removePrefix("> "))).append("</blockquote>")
            trim.startsWith("- ") || trim.startsWith("* ") -> body.append("<li>").append(inline(trim.drop(2))).append("</li>")
            trim.isEmpty() -> body.append("<br/>")
            else -> body.append("<p>").append(inline(line)).append("</p>")
        }
    }
    if (inCode) body.append("</code></pre>")
    return """<!DOCTYPE html><html><head><meta charset='utf-8'>
<style>
body{background:$bg;color:$fg;font-family:sans-serif;line-height:1.55;padding:16px;margin:0;word-wrap:break-word}
h1,h2,h3{color:$accent;margin:14px 0 6px}
pre{background:$card;padding:12px;border-radius:6px;overflow-x:auto;font-family:monospace;font-size:12.5px}
code{background:$card;padding:2px 5px;border-radius:4px;font-family:monospace;font-size:12.5px}
blockquote{border-left:3px solid $accent;margin:8px 0;padding:4px 12px;color:$muted}
hr{border:none;border-top:1px solid $muted;margin:14px 0}
li{margin-left:18px}
p{margin:4px 0}
</style></head><body>$body</body></html>"""
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlPreviewModal(
    state: HtmlPreviewState,
    currentOpenMode: WebFileOpenMode = WebFileOpenMode.ASK,
    onChangeOpenMode: (WebFileOpenMode) -> Unit = {},
    onEditHtml: (String) -> Unit,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var activeFilePath by remember(state.filePath) { mutableStateOf(state.filePath) }
    var activeRootDir by remember(state.rootDir) { mutableStateOf(state.rootDir) }
    var activeContent by remember(state.filePath, state.htmlContent) { mutableStateOf(state.htmlContent) }

    var showRaw by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilePicker by remember { mutableStateOf(false) }
    var showRootMenu by remember { mutableStateOf(false) }
    var showModeMenu by remember { mutableStateOf(false) }
    var failedExternalCount by remember { mutableIntStateOf(0) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val activeFile = remember(activeFilePath) { File(activeFilePath) }
    val isMarkdown = activeFile.name.endsWith(".md", true) || activeFile.name.endsWith(".markdown", true)
    val renderedHtml = remember(activeContent, isMarkdown, extras.isDark) {
        if (isMarkdown) renderMarkdownToHtml(activeContent, extras.isDark) else activeContent
    }

    val siblingFiles by produceState(initialValue = emptyList<File>(), key1 = activeRootDir) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                File(activeRootDir).listFiles()
                    ?.filter {
                        it.isFile && (
                            it.name.endsWith(".html", true) ||
                                it.name.endsWith(".htm", true) ||
                                it.name.endsWith(".md", true) ||
                                it.name.endsWith(".markdown", true) ||
                                it.name.endsWith(".svg", true)
                            )
                    }
                    ?.sortedBy { it.name.lowercase(Locale.US) }
                    .orEmpty()
            }.getOrDefault(emptyList())
        }
    }

    val rootChoices = remember(activeFilePath) {
        val list = mutableListOf<String>()
        var cursor: File? = File(activeFilePath).parentFile
        repeat(3) {
            if (cursor != null && cursor!!.exists()) {
                list.add(cursor!!.absolutePath)
                cursor = cursor!!.parentFile
            }
        }
        list.distinct()
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onClose)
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
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("html_preview_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeFile.name, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (failedExternalCount > 0) "Offline • $failedExternalCount ext skipped"
                            else "${if (isMarkdown) "Markdown" else "HTML"} • $activeRootDir",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = if (failedExternalCount > 0) extras.warningGlow else extras.successGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { showSearchBar = !showSearchBar }, modifier = Modifier.testTag("html_preview_search_btn")) {
                        Icon(Icons.Filled.Search, contentDescription = "Search", tint = if (showSearchBar) extras.primaryGlow else extras.textMuted)
                    }
                    Box {
                        IconButton(onClick = { showFilePicker = true }, modifier = Modifier.testTag("html_preview_files_btn")) {
                            Icon(Icons.Filled.InsertDriveFile, contentDescription = "Select file", tint = extras.textPrimary)
                        }
                        DropdownMenu(expanded = showFilePicker, onDismissRequest = { showFilePicker = false }) {
                            if (siblingFiles.isEmpty()) {
                                DropdownMenuItem(text = { Text("No HTML/MD files in folder") }, onClick = { showFilePicker = false })
                            } else {
                                siblingFiles.forEach { sf ->
                                    DropdownMenuItem(
                                        text = { Text(sf.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        onClick = {
                                            showFilePicker = false
                                            activeFilePath = sf.absolutePath
                                            activeContent = runCatching { sf.readText() }.getOrDefault("")
                                            failedExternalCount = 0
                                            reloadNonce++
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { showRootMenu = true }, modifier = Modifier.testTag("html_preview_root_btn")) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = "Switch root directory", tint = extras.textPrimary)
                        }
                        DropdownMenu(expanded = showRootMenu, onDismissRequest = { showRootMenu = false }) {
                            rootChoices.forEach { root ->
                                DropdownMenuItem(
                                    text = { Text(root, fontSize = 11.5.sp, fontFamily = JetBrainsMonoFontFamily) },
                                    onClick = {
                                        showRootMenu = false
                                        activeRootDir = root
                                        reloadNonce++
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showRaw = !showRaw }) {
                        Icon(Icons.Filled.Code, contentDescription = "Source", tint = if (showRaw) extras.primaryGlow else extras.textMuted)
                    }
                    IconButton(onClick = { onEditHtml(activeFilePath) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit file", tint = extras.secondaryGlow)
                    }
                    Box {
                        IconButton(onClick = { showModeMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Open mode options", tint = extras.textPrimary)
                        }
                        DropdownMenu(expanded = showModeMenu, onDismissRequest = { showModeMenu = false }) {
                            listOf(
                                WebFileOpenMode.ASK to "Open mode: Ask every time",
                                WebFileOpenMode.EDIT to "Open mode: Edit directly",
                                WebFileOpenMode.PREVIEW to "Open mode: Preview directly"
                            ).forEach { (mode, label) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            (if (currentOpenMode == mode) "✓ " else "") + label,
                                            color = if (currentOpenMode == mode) extras.primaryGlow else extras.textPrimary
                                        )
                                    },
                                    onClick = {
                                        showModeMenu = false
                                        onChangeOpenMode(mode)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Reload preview") },
                                onClick = {
                                    showModeMenu = false
                                    activeContent = runCatching { activeFile.readText() }.getOrDefault(activeContent)
                                    failedExternalCount = 0
                                    reloadNonce++
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(color = extras.border)

                if (showSearchBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surfaceElevated)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { q ->
                                searchQuery = q
                                webViewRef?.findAllAsync(q)
                            },
                            placeholder = { Text("Find in page...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("html_preview_search_input")
                        )
                        IconButton(onClick = { webViewRef?.findNext(false) }) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Previous match", tint = extras.primaryGlow)
                        }
                        IconButton(onClick = { webViewRef?.findNext(true) }) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Next match", tint = extras.primaryGlow)
                        }
                        IconButton(onClick = {
                            searchQuery = ""
                            webViewRef?.clearMatches()
                            showSearchBar = false
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close search", tint = extras.textMuted)
                        }
                    }
                    HorizontalDivider(color = extras.border)
                }

                if (showRaw) {
                    Text(
                        text = activeContent,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = extras.textPrimary,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize().background(if (extras.isDark) Color(0xFF0E1117) else Color.White),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webViewRef = this
                                val bgInt = if (extras.isDark) android.graphics.Color.parseColor("#0E1117") else android.graphics.Color.WHITE
                                setBackgroundColor(bgInt)
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.allowFileAccess = true
                                settings.allowContentAccess = false
                                @Suppress("DEPRECATION")
                                settings.allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                settings.allowUniversalAccessFromFileURLs = false
                                settings.blockNetworkLoads = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                // Prevent white screen on GPUs where hardware-accelerated WebView layers fail
                                setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
                                webViewClient = object : WebViewClient() {
                                    private fun isAllowedLocalUri(uri: Uri?): Boolean {
                                        if (uri == null) return false
                                        val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
                                        if (scheme == "about" || scheme == "data") return true
                                        if (scheme != "file") return false
                                        val path = uri.path ?: return false
                                        val canonRoot = runCatching { File(activeRootDir).canonicalPath }.getOrDefault(activeRootDir)
                                        val prefix = if (canonRoot.endsWith(File.separator)) canonRoot else (canonRoot + File.separator)
                                        val targetCanon = runCatching { File(path).canonicalPath }.getOrNull() ?: return false
                                        return targetCanon == canonRoot || targetCanon.startsWith(prefix)
                                    }

                                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                        return !isAllowedLocalUri(request?.url)
                                    }

                                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                        val uri = request?.url
                                        if (isAllowedLocalUri(uri)) {
                                            val scheme = uri?.scheme?.lowercase(Locale.US).orEmpty()
                                            if (scheme == "file") {
                                                val path = uri?.path ?: return null
                                                val f = File(path)
                                                if (f.exists() && f.isFile) {
                                                    val mime = URLConnection.guessContentTypeFromName(f.name) ?: "application/octet-stream"
                                                    return runCatching {
                                                        WebResourceResponse(mime, "UTF-8", f.inputStream())
                                                    }.getOrNull()
                                                }
                                            }
                                            return null
                                        }
                                        failedExternalCount++
                                        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        val url = request?.url?.toString().orEmpty()
                                        if (url.startsWith("http://") || url.startsWith("https://")) {
                                            failedExternalCount++
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: android.webkit.RenderProcessGoneDetail?
                                    ): Boolean {
                                        reloadNonce++
                                        return true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        view?.setBackgroundColor(bgInt)
                                    }
                                }
                            }
                        },
                        update = { webView ->
                            webViewRef = webView
                            val base = "file://${activeRootDir.trimEnd('/')}/"
                            val key = "$reloadNonce|$activeFilePath|$activeRootDir|${renderedHtml.hashCode()}|${extras.isDark}"
                            if (webView.tag != key) {
                                webView.tag = key
                                val bgInt = if (extras.isDark) android.graphics.Color.parseColor("#0E1117") else android.graphics.Color.WHITE
                                webView.setBackgroundColor(bgInt)
                                val safeHtml = renderedHtml.ifBlank { "<html><body style='padding:16px'>Empty document</body></html>" }
                                webView.loadDataWithBaseURL(base, safeHtml, "text/html", "UTF-8", null)
                            }
                        }
                    )
                }
            }
        }
    }
}



@Composable
fun BulkReplaceModal(
    state: BulkReplaceState,
    onComputeMatches: (find: String, replace: String, matchCase: Boolean, useRegex: Boolean) -> Unit,
    onToggleItem: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onApply: () -> Unit,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var findText by remember(state.target) { mutableStateOf(state.findQuery) }
    var replaceText by remember(state.target) { mutableStateOf(state.replaceWith) }
    var matchCase by remember(state.target) { mutableStateOf(state.matchCase) }
    var useRegex by remember(state.target) { mutableStateOf(state.useRegex) }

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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("bulk_replace_close")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unified Search & Bulk Replace All", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                        val targetName = when (state.target) {
                            BulkReplaceTarget.TEXT_BUFFER -> "Active Text / Code / AXML Buffer"
                            BulkReplaceTarget.DEX_STRINGS -> "DEX String Pool (.bak rollback protected)"
                            BulkReplaceTarget.ARSC_STRINGS -> "resources.arsc Global String Pool"
                        }
                        Text(targetName, fontSize = 11.sp, color = extras.primaryGlow)
                    }
                }
                HorizontalDivider(color = extras.border)

                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = findText,
                        onValueChange = { findText = it },
                        label = { Text("Find text / pattern") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = replaceText,
                        onValueChange = { replaceText = it },
                        label = { Text("Replace with") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = matchCase, onClick = { matchCase = !matchCase }, label = { Text("Match case", fontSize = 11.sp) })
                        FilterChip(selected = useRegex, onClick = { useRegex = !useRegex }, label = { Text("Regex", fontSize = 11.sp) })
                        Spacer(modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onComputeMatches(findText, replaceText, matchCase, useRegex) },
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Preview Matches", color = extras.background, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (state.matches.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(state.statusNote, fontSize = 12.sp, color = extras.successGlow)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onSelectAll(true) }) { Text("All") }
                                TextButton(onClick = { onSelectAll(false) }) { Text("None") }
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(state.matches, key = { it.id }) { m ->
                        Neon3DCard(
                            taskState = if (m.selected) TaskVisualState.RUNNING else TaskVisualState.IDLE,
                            cornerRadius = 10.dp,
                            onClick = { onToggleItem(m.id) }
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = m.selected, onCheckedChange = { onToggleItem(m.id) })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.location, fontSize = 11.sp, color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                                    Text("Before: ${m.before}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.warningGlow, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("After:  ${m.after}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.successGlow, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                val selectedCount = state.matches.count { it.selected }
                Button(
                    onClick = onApply,
                    enabled = selectedCount > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .height(50.dp)
                        .testTag("bulk_apply_btn")
                ) {
                    Text(
                        "Apply Replace All ($selectedCount selected • .bak snapshot)",
                        color = extras.background,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
