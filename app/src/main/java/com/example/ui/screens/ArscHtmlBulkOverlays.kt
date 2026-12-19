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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
    onEdit: (String) -> Unit,
    onPreview: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val file = File(filePath)
    val rootDir = file.parent ?: "/"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        icon = { Icon(Icons.Filled.Language, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(28.dp)) },
        title = { Text("Web Functions", color = extras.primaryGlow) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(file.name, fontWeight = FontWeight.Bold, color = extras.textPrimary)
                Text("Root dir: $rootDir", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.textMuted)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onEdit(filePath) }, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("EDIT")
                }
                Button(
                    onClick = { onPreview(filePath) },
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlPreviewModal(
    state: HtmlPreviewState,
    onEditHtml: (String) -> Unit,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var showRaw by remember { mutableStateOf(false) }
    var failedExternalCount by remember { mutableIntStateOf(0) }
    var reloadNonce by remember { mutableIntStateOf(0) }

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
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("html_preview_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(File(state.filePath).name, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary, maxLines = 1)
                        Text(
                            if (failedExternalCount > 0) "Offline fallback active • $failedExternalCount external resource(s) skipped"
                            else "Offline Local Preview • file://${state.rootDir}/",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = if (failedExternalCount > 0) extras.warningGlow else extras.successGlow,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = { showRaw = !showRaw }) {
                        Icon(Icons.Filled.Code, contentDescription = "Source", tint = if (showRaw) extras.primaryGlow else extras.textMuted)
                    }
                    IconButton(onClick = { onEditHtml(state.filePath) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit HTML", tint = extras.secondaryGlow)
                    }
                    IconButton(onClick = {
                        failedExternalCount = 0
                        reloadNonce++
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reload", tint = extras.textPrimary)
                    }
                }
                HorizontalDivider(color = extras.border)

                if (showRaw) {
                    Text(
                        text = state.htmlContent,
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
                        modifier = Modifier.fillMaxSize().background(Color.White),
                        factory = { ctx ->
                            val canonicalRoot = runCatching { File(state.rootDir).canonicalPath }.getOrDefault(state.rootDir)
                            val rootPrefix = if (canonicalRoot.endsWith(File.separator)) canonicalRoot else (canonicalRoot + File.separator)
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.allowFileAccess = true
                                settings.allowContentAccess = false
                                @Suppress("DEPRECATION")
                                settings.allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                settings.allowUniversalAccessFromFileURLs = false
                                settings.blockNetworkLoads = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                webViewClient = object : WebViewClient() {
                                    private fun isAllowedLocalUri(uri: Uri?): Boolean {
                                        if (uri == null) return false
                                        val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
                                        if (scheme == "about" || scheme == "data") return true
                                        if (scheme != "file") return false
                                        val path = uri.path ?: return false
                                        val targetCanon = runCatching { File(path).canonicalPath }.getOrNull() ?: return false
                                        return targetCanon == canonicalRoot || targetCanon.startsWith(rootPrefix)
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
                                }
                            }
                        },
                        update = { webView ->
                            val base = "file://${state.rootDir.trimEnd('/')}/"
                            webView.tag = reloadNonce
                            webView.loadDataWithBaseURL(base, state.htmlContent, "text/html", "UTF-8", null)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MultiBufferTextEditorOverlay(
    buffers: List<TextBufferTab>,
    activeIndex: Int,
    onSelectBuffer: (Int) -> Unit,
    onCloseBuffer: (Int) -> Unit,
    onMinimize: () -> Unit,
    onUpdateContent: (String, Int) -> Unit,
    onUpdateOptions: (softWrap: Boolean?, readOnly: Boolean?, smooth: Boolean?) -> Unit,
    onSave: () -> Unit,
    onOpenBulkReplace: () -> Unit,
    onOpenPreferences: () -> Unit
) {
    val active = buffers.getOrNull(activeIndex) ?: return
    val extras = LocalNeonExtras.current

    var fieldValue by remember(active.id) {
        mutableStateOf(TextFieldValue(active.content, TextRange(active.cursorIndex.coerceIn(0, active.content.length))))
    }
    LaunchedEffect(active.content) {
        if (fieldValue.text != active.content) {
            fieldValue = fieldValue.copy(text = active.content, selection = TextRange(fieldValue.selection.start.coerceIn(0, active.content.length)))
        }
    }

    val cursorHistory = remember(active.id) { mutableStateListOf(active.cursorIndex.coerceIn(0, active.content.length)) }
    var historyPtr by remember(active.id) { mutableIntStateOf(0) }
    val undoStack = remember(active.id) { mutableStateListOf<String>() }
    val redoStack = remember(active.id) { mutableStateListOf<String>() }
    var showOverflow by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpLineInput by remember { mutableStateOf("") }
    var showBufferInfoDialog by remember { mutableStateOf(false) }
    val editorVerticalScroll = rememberScrollState()
    val editorScope = rememberCoroutineScope()
    val density = LocalDensity.current

    fun scrollToBufferLine(lineNumber: Int) {
        val target = lineNumber.coerceAtLeast(1)
        val pxPerLine = with(density) { 19.sp.toPx() }
        val offsetPx = ((target - 3).coerceAtLeast(0) * pxPerLine).toInt()
        editorScope.launch {
            editorVerticalScroll.animateScrollTo(offsetPx)
        }
    }

    val syntaxVisual = remember(active.title, active.kind, extras) {
        SyntaxHighlightTransformation(
            ext = File(active.title).extension.lowercase(Locale.US),
            kind = active.kind,
            tagColor = extras.primaryGlow,
            attrColor = extras.secondaryGlow,
            stringColor = extras.successGlow,
            commentColor = extras.textMuted,
            keywordColor = extras.warningGlow
        )
    }

    Dialog(onDismissRequest = onMinimize, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onMinimize)
        Surface(
            color = extras.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onMinimize, modifier = Modifier.testTag("multi_editor_minimize")) {
                        Icon(Icons.Filled.Menu, contentDescription = "Minimize", tint = extras.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(active.title, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(active.subtitle, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textMuted, maxLines = 1)
                    }
                    if (active.editable && !active.readOnlyMode) {
                        IconButton(
                            enabled = undoStack.isNotEmpty(),
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    redoStack.add(fieldValue.text)
                                    val prev = undoStack.removeAt(undoStack.lastIndex)
                                    fieldValue = TextFieldValue(prev, TextRange(prev.length))
                                    onUpdateContent(prev, prev.length)
                                }
                            },
                            modifier = Modifier.testTag("xml_editor_undo_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (undoStack.isNotEmpty()) extras.textPrimary else extras.textMuted.copy(alpha = 0.4f))
                        }
                        IconButton(
                            enabled = redoStack.isNotEmpty(),
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    undoStack.add(fieldValue.text)
                                    val next = redoStack.removeAt(redoStack.lastIndex)
                                    fieldValue = TextFieldValue(next, TextRange(next.length))
                                    onUpdateContent(next, next.length)
                                }
                            },
                            modifier = Modifier.testTag("xml_editor_redo_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (redoStack.isNotEmpty()) extras.textPrimary else extras.textMuted.copy(alpha = 0.4f))
                        }
                        IconButton(onClick = onSave, modifier = Modifier.testTag("multi_editor_save")) {
                            Icon(Icons.Filled.Save, contentDescription = "Save", tint = extras.successGlow)
                        }
                        IconButton(
                            onClick = {
                                val formatted = prettyFormatXmlSafe(fieldValue.text)
                                if (formatted != fieldValue.text) {
                                    undoStack.add(fieldValue.text)
                                    redoStack.clear()
                                    fieldValue = TextFieldValue(formatted, TextRange(0))
                                    onUpdateContent(formatted, 0)
                                }
                            },
                            modifier = Modifier.testTag("xml_editor_format_btn")
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = "Format XML", tint = extras.primaryGlow)
                        }
                    } else {
                        IconButton(onClick = onOpenBulkReplace) {
                            Icon(Icons.Filled.FindReplace, contentDescription = "Bulk Replace", tint = extras.secondaryGlow)
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflow = true }, modifier = Modifier.testTag("editor_overflow_menu")) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Menu", tint = extras.textPrimary)
                        }
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                            DropdownMenuItem(text = { Text("File") }, onClick = {
                                showOverflow = false
                                showBufferInfoDialog = true
                            })
                            DropdownMenuItem(text = { Text("Search") }, onClick = {
                                showOverflow = false
                                showSearchBar = !showSearchBar
                            })
                            DropdownMenuItem(text = { Text("Previous position") }, onClick = {
                                showOverflow = false
                                if (historyPtr > 0) {
                                    historyPtr--
                                    val pos = cursorHistory[historyPtr].coerceIn(0, fieldValue.text.length)
                                    fieldValue = fieldValue.copy(selection = TextRange(pos))
                                }
                            })
                            DropdownMenuItem(text = { Text("Next position") }, onClick = {
                                showOverflow = false
                                if (historyPtr < cursorHistory.lastIndex) {
                                    historyPtr++
                                    val pos = cursorHistory[historyPtr].coerceIn(0, fieldValue.text.length)
                                    fieldValue = fieldValue.copy(selection = TextRange(pos))
                                }
                            })
                            DropdownMenuItem(text = { Text("Jump to line") }, onClick = {
                                showOverflow = false
                                showJumpDialog = true
                            })
                            DropdownMenuItem(text = { Text("Soft wrap: ${if (active.softWrap) "ON" else "OFF"}") }, onClick = {
                                showOverflow = false
                                onUpdateOptions(!active.softWrap, null, null)
                            })
                            DropdownMenuItem(text = { Text("Read-only mode: ${if (active.readOnlyMode) "ON" else "OFF"}") }, onClick = {
                                showOverflow = false
                                onUpdateOptions(null, !active.readOnlyMode, null)
                            })
                            DropdownMenuItem(text = { Text("Smooth mode: ${if (active.smoothMode) "ON" else "OFF"}") }, onClick = {
                                showOverflow = false
                                onUpdateOptions(null, null, !active.smoothMode)
                            })
                            DropdownMenuItem(text = { Text("Preferences") }, onClick = {
                                showOverflow = false
                                onOpenPreferences()
                            })
                            DropdownMenuItem(text = { Text("Close file") }, onClick = {
                                showOverflow = false
                                onCloseBuffer(activeIndex)
                            })
                        }
                    }
                }

                // Multi-file Tab Switcher Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extras.surfaceElevated)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    buffers.forEachIndexed { idx, buf ->
                        val isAct = idx == activeIndex
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isAct) extras.primaryGlow.copy(alpha = 0.2f) else extras.surface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, if (isAct) extras.primaryGlow else extras.border, RoundedCornerShape(8.dp))
                                .clickable { onSelectBuffer(idx) }
                        ) {
                            Row(modifier = Modifier.padding(start = 10.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(buf.title, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (isAct) extras.primaryGlow else extras.textPrimary)
                                IconButton(onClick = { onCloseBuffer(idx) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close buffer", modifier = Modifier.size(14.dp), tint = extras.textMuted)
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = onMinimize, modifier = Modifier.height(36.dp)) {
                        Text("MINIMIZE", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Inline Search Bar
                if (showSearchBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surface)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Find in buffer...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            if (searchQuery.isNotEmpty()) {
                                val start = fieldValue.selection.end.coerceIn(0, fieldValue.text.length)
                                val hit = fieldValue.text.indexOf(searchQuery, start, ignoreCase = true)
                                    .takeIf { it >= 0 } ?: fieldValue.text.indexOf(searchQuery, 0, ignoreCase = true)
                                if (hit >= 0) {
                                    fieldValue = fieldValue.copy(selection = TextRange(hit, hit + searchQuery.length))
                                    val hitLine = fieldValue.text.substring(0, hit).count { it == '\n' } + 1
                                    scrollToBufferLine(hitLine)
                                }
                            }
                        }) { Text("Next") }
                    }
                }

                // Cursor & Range Strip (34.dp)
                val pos = fieldValue.selection.start.coerceIn(0, fieldValue.text.length)
                val prefix = fieldValue.text.substring(0, pos)
                val lineNum = prefix.count { it == '\n' } + 1
                val colNum = pos - (prefix.lastIndexOf('\n').takeIf { it >= 0 }?.plus(1) ?: 0) + 1
                val selLen = kotlin.math.abs(fieldValue.selection.end - fieldValue.selection.start)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(extras.surfaceElevated)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Ln $lineNum : Col $colNum • Sel $selLen",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = extras.primaryGlow
                    )
                    Text(
                        "${if (active.softWrap) "WRAP" else "NOWRAP"} • ${if (active.readOnlyMode || !active.editable) "READ-ONLY" else "EDITABLE"}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = extras.textMuted
                    )
                }

                // Editor Body with Line Gutter
                val lines = remember(fieldValue.text) { fieldValue.text.split('\n') }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(editorVerticalScroll)
                ) {
                    Column(
                        modifier = Modifier
                            .width(44.dp)
                            .background(extras.surface)
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        for (i in 1..lines.size.coerceAtMost(8000)) {
                            val isCurrent = i == lineNum
                            Text(
                                text = i.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 19.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                color = if (isCurrent) extras.primaryGlow else extras.textMuted,
                                textAlign = TextAlign.End,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isCurrent) extras.primaryGlow.copy(alpha = 0.22f) else Color.Transparent)
                            )
                        }
                    }
                    val contentBoxMod = if (active.softWrap) {
                        Modifier.weight(1f).padding(8.dp)
                    } else {
                        Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(8.dp)
                    }
                    Box(modifier = contentBoxMod) {
                        BasicTextField(
                            value = fieldValue,
                            onValueChange = { next ->
                                val prevCursor = fieldValue.selection.start
                                val textChanged = next.text != fieldValue.text
                                if (active.editable && !active.readOnlyMode && textChanged) {
                                    if (undoStack.size > 40) undoStack.removeAt(0)
                                    undoStack.add(fieldValue.text)
                                    redoStack.clear()
                                }
                                fieldValue = if (!active.editable || active.readOnlyMode) {
                                    fieldValue.copy(selection = next.selection)
                                } else {
                                    next
                                }
                                val newCursor = fieldValue.selection.start
                                if (kotlin.math.abs(newCursor - prevCursor) > 12) {
                                    if (historyPtr < cursorHistory.lastIndex) {
                                        cursorHistory.subList(historyPtr + 1, cursorHistory.size).clear()
                                    }
                                    cursorHistory.add(newCursor)
                                    historyPtr = cursorHistory.lastIndex
                                }
                                onUpdateContent(fieldValue.text, newCursor)
                            },
                            readOnly = !active.editable || active.readOnlyMode,
                            visualTransformation = syntaxVisual,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = (13f * extras.uiScale).sp,
                                lineHeight = 19.sp,
                                color = extras.textPrimary
                            ),
                            cursorBrush = SolidColor(extras.primaryGlow),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Bottom Quick Insert & Symbol Bar (42.dp) matching Collage 5
                if (active.editable && !active.readOnlyMode) {
                    val snippets = remember(active.kind, active.title) {
                        val ext = File(active.title).extension.lowercase(Locale.US)
                        val baseSymbols = listOf("<", ">", "/", "\"", "=", ":", "{", "}")
                        when {
                            active.kind == EditorKind.AXML || ext == "xml" -> baseSymbols + listOf(
                                "android:exported=\"true\"",
                                "android:debuggable=\"true\"",
                                "<uses-permission android:name=\"\" />",
                                "</"
                            )
                            ext == "html" || ext == "htm" -> baseSymbols + listOf("<div>", "</div>", "<script>", "</script>")
                            ext == "json" -> listOf("{", "}", "[", "]", "\"", ":", ",", "true", "false")
                            ext == "py" -> listOf("    ", ":", "(", ")", "[", "]", "\"", "def ", "return ")
                            ext == "php" -> listOf("<?php", "?>", "$", ";", "->", "=>", "\"", "echo ")
                            else -> baseSymbols + listOf("    ", "()", "[]")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .background(extras.surface)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        snippets.forEach { snip ->
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(extras.surfaceElevated)
                                    .clickable {
                                        if (undoStack.size > 40) undoStack.removeAt(0)
                                        undoStack.add(fieldValue.text)
                                        redoStack.clear()
                                        val s = fieldValue.selection.start.coerceIn(0, fieldValue.text.length)
                                        val e = fieldValue.selection.end.coerceIn(s, fieldValue.text.length)
                                        val updated = fieldValue.text.replaceRange(s, e, snip)
                                        val nextPos = s + snip.length
                                        fieldValue = TextFieldValue(updated, TextRange(nextPos))
                                        onUpdateContent(updated, nextPos)
                                    }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(snip, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.primaryGlow)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            containerColor = extras.surface,
            title = { Text("Jump to Line", color = extras.primaryGlow) },
            text = {
                OutlinedTextField(
                    value = jumpLineInput,
                    onValueChange = { jumpLineInput = it.filter { c -> c.isDigit() } },
                    placeholder = { Text("Line number (1..)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val targetLine = (jumpLineInput.toIntOrNull() ?: 1).coerceAtLeast(1)
                    var curLine = 1
                    var offset = 0
                    for (i in fieldValue.text.indices) {
                        if (curLine >= targetLine) { offset = i; break }
                        if (fieldValue.text[i] == '\n') curLine++
                    }
                    fieldValue = fieldValue.copy(selection = TextRange(offset))
                    showJumpDialog = false
                    scrollToBufferLine(targetLine)
                }) { Text("Jump") }
            },
            dismissButton = { TextButton(onClick = { showJumpDialog = false }) { Text("Cancel") } }
        )
    }

    if (showBufferInfoDialog) {
        AlertDialog(
            onDismissRequest = { showBufferInfoDialog = false },
            containerColor = extras.surface,
            title = { Text("Active File Buffer", color = extras.primaryGlow) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Name: ${active.title}", fontWeight = FontWeight.Bold, color = extras.textPrimary)
                    Text("Source: ${active.filePath ?: active.apkPath ?: "Memory"}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.textMuted)
                    Text("Open Buffers: ${buffers.size}", fontSize = 12.sp, color = extras.secondaryGlow)
                }
            },
            confirmButton = { TextButton(onClick = { showBufferInfoDialog = false }) { Text("OK") } }
        )
    }
}

private fun prettyFormatXmlSafe(input: String): String {
    val trimmed = input.trim()
    if (!trimmed.startsWith("<")) return input
    val sb = StringBuilder()
    var indent = 0
    val tokens = trimmed.replace(Regex(">\\s*<"), ">\n<").split('\n')
    for (raw in tokens) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("</")) {
            indent = (indent - 1).coerceAtLeast(0)
        }
        repeat(indent) { sb.append("    ") }
        sb.append(line).append('\n')
        if (line.startsWith("<") && !line.startsWith("</") && !line.startsWith("<?") &&
            !line.startsWith("<!") && !line.endsWith("/>") && !line.contains("</")
        ) {
            indent++
        }
    }
    return sb.toString().trimEnd()
}

private class SyntaxHighlightTransformation(
    private val ext: String,
    private val kind: EditorKind,
    private val tagColor: Color,
    private val attrColor: Color,
    private val stringColor: Color,
    private val commentColor: Color,
    private val keywordColor: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.length > 60_000) return TransformedText(text, OffsetMapping.Identity)

        val builder = AnnotatedString.Builder(raw)
        fun applyPattern(regex: String, style: SpanStyle) {
            val m = Pattern.compile(regex, Pattern.MULTILINE).matcher(raw)
            var count = 0
            while (m.find() && count < 1500) {
                builder.addStyle(style, m.start(), m.end())
                count++
            }
        }

        when {
            kind == EditorKind.AXML || ext in setOf("xml", "html", "htm") -> {
                applyPattern("</?[A-Za-z0-9_:-]+|/?>", SpanStyle(color = tagColor, fontWeight = FontWeight.Bold))
                applyPattern("[A-Za-z0-9_:-]+(?==)", SpanStyle(color = attrColor))
                applyPattern("\"[^\"]*\"", SpanStyle(color = stringColor))
                applyPattern("<!--.*?-->", SpanStyle(color = commentColor))
            }
            ext == "json" -> {
                applyPattern("\"[^\"]+\"\\s*:", SpanStyle(color = tagColor, fontWeight = FontWeight.Bold))
                applyPattern(":\\s*\"[^\"]*\"", SpanStyle(color = stringColor))
                applyPattern("\\b(true|false|null)\\b", SpanStyle(color = keywordColor, fontWeight = FontWeight.Bold))
            }
            ext in setOf("py", "php") -> {
                applyPattern("\\b(def|class|import|from|return|if|else|elif|for|while|function|echo|public|private|true|false|null|None)\\b", SpanStyle(color = keywordColor, fontWeight = FontWeight.Bold))
                applyPattern("\"[^\"]*\"|'[^']*'", SpanStyle(color = stringColor))
                applyPattern("(#|//).*$", SpanStyle(color = commentColor))
            }
            ext == "smali" || kind == EditorKind.DEX_SMALI -> {
                applyPattern("\\.(class|super|source|method|end method|field|locals|registers|line|param|prologue)\\b", SpanStyle(color = keywordColor, fontWeight = FontWeight.Bold))
                applyPattern("\\b[vp][0-9]+\\b", SpanStyle(color = attrColor))
                applyPattern("\"[^\"]*\"", SpanStyle(color = stringColor))
                applyPattern("#.*$", SpanStyle(color = commentColor))
            }
        }
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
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
