package com.example.viewmodel

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.core.ApkSignerEngine
import com.example.core.ArscEditorEngine
import com.example.core.AtomicBuildPipeline
import com.example.core.AxmlEditorEngine
import com.example.core.AxmlParser
import com.example.core.LanWebServerEngine
import com.example.core.RootAndInstallerEngine
import com.example.core.SmaliDexEngine
import com.example.core.TarArchiveEngine
import com.example.core.UiAnalysisEngine
import com.example.core.WorkspaceStorageEngine
import com.example.core.ZipArchiveEngine
import com.example.data.AppPreferences
import com.example.data.WorkspaceRepository
import com.example.ui.components.GlassPopupState
import com.example.ui.components.InAppNoticeKind
import com.example.ui.components.MtProgressState
import com.example.ui.theme.TaskVisualState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.regex.Pattern

data class TkToolsState(
    val activeSidebarTool: TkSidebarTool = TkSidebarTool.NONE,
    val pluginSchemes: List<PluginSchemeItem> = emptyList(),
    val remoteServer: RemoteServerState = RemoteServerState(),
    val appDetailModal: ExtendedAppDetail? = null,
    val extractProgress: ExtractProgressState? = null,
    val extractFinished: ExtractFinishedState? = null,
    // Multi-file Text / AXML / Smali buffer switcher
    val openBuffers: List<TextBufferTab> = emptyList(),
    val activeBufferIndex: Int = -1,
    val isEditorVisible: Boolean = false,
    // Virtual APK folder view (per-pane for dual-pane MT Manager browsing)
    val virtualApk: VirtualApkState? = null,
    val leftVirtualApk: VirtualApkState? = null,
    val rightVirtualApk: VirtualApkState? = null,
    // DEX / Smali Editor Plus
    val dexEditor: DexEditorState? = null,
    val pendingDexOpenTarget: Triple<String?, String?, String?>? = null, // (apkPath, dexEntry, standalonePath)
    val pendingDexApkUpdate: PendingDexApkUpdate? = null,
    // ARSC Editor
    val arscEditor: ArscEditorState? = null,
    val pendingArscOpenTarget: Pair<String?, String?>? = null, // (apkPath, standalonePath)
    // HTML Web Functions & Offline Preview
    val pendingHtmlFile: String? = null,
    val htmlPreview: HtmlPreviewState? = null,
    // Unified Search + Match List + Bulk Replace All
    val bulkReplace: BulkReplaceState? = null,
    // MT Manager APK Info / Function / Sign / XML Open-With / Vector Preview / Add Archive
    val pendingApkQuickInfo: com.example.ui.screens.MtApkQuickInfo? = null,
    val pendingApkFunctionPath: String? = null,
    val pendingSignDialogTarget: Pair<String, String>? = null, // (apkPath, packageName)
    val pendingXmlOpenTarget: Pair<String, String>? = null, // (apkPath, entryName)
    val vectorPreview: Pair<String, android.graphics.Bitmap>? = null, // (entryName, bitmap)
    val vectorPreviewXml: Pair<String, String>? = null, // (entryName, rawXml)
    val pendingAddArchive: Triple<String, List<String>, String>? = null // (targetArchivePath, sourcePaths, targetPrefix)
)

class TkEngineController(
    private val app: Application,
    private val scope: CoroutineScope,
    private val workspaceRepo: WorkspaceRepository,
    private val getPrefs: () -> AppPreferences,
    private val onPopup: (GlassPopupState) -> Unit,
    private val onTaskState: (TaskVisualState) -> Unit,
    private val onRefreshPanes: () -> Unit,
    private val onShowScanReport: (AtomicBuildPipeline.PipelineDiagnosticReport) -> Unit,
    private val onProgress: (MtProgressState?) -> Unit = {},
    private val onNotice: (String, String, InAppNoticeKind) -> Unit = { _, _, _ -> },
    private val getActivePane: () -> ActivePane = { ActivePane.LEFT }
) {
    private val _state = MutableStateFlow(TkToolsState())
    val state: StateFlow<TkToolsState> = _state.asStateFlow()

    private val lanServer = LanWebServerEngine()

    fun release() {
        lanServer.stop()
    }

    // ---- Sidebar Drawer Tools ----

    fun openSidebarTool(tool: TkSidebarTool) {
        UiAnalysisEngine.record("Tool", "Opened sidebar tool: ${tool.name}")
        _state.update { it.copy(activeSidebarTool = tool) }
        if (tool == TkSidebarTool.PLUGIN_MANAGER) {
            loadPluginSchemes()
        } else if (tool == TkSidebarTool.REMOTE_MANAGEMENT) {
            refreshRemoteServerLogs()
        }
    }

    fun closeSidebarTool() {
        _state.update { it.copy(activeSidebarTool = TkSidebarTool.NONE) }
    }

    fun loadPluginSchemes() {
        scope.launch {
            val prefs = getPrefs()
            val list = withContext(Dispatchers.IO) {
                val schemesDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "injectionSchemes")
                val keysDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "keys")
                val items = mutableListOf<PluginSchemeItem>()
                listOf(schemesDir, keysDir).forEach { dir ->
                    dir.listFiles()?.forEach { f ->
                        if (f.isFile && !f.name.endsWith(".bak")) {
                            items.add(
                                PluginSchemeItem(
                                    name = f.name,
                                    path = f.absolutePath,
                                    sizeBytes = f.length(),
                                    enabled = !f.name.endsWith(".disabled")
                                )
                            )
                        }
                    }
                }
                items.sortedBy { it.name.lowercase(Locale.US) }
            }
            _state.update { it.copy(pluginSchemes = list) }
        }
    }

    fun createSamplePluginScheme(name: String) {
        val prefs = getPrefs()
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                val dir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "injectionSchemes")
                if (!dir.exists()) dir.mkdirs()
                val rawName = name.trim().ifEmpty { "scheme_${System.currentTimeMillis() / 1000}" }
                val safeFileName = rawName
                    .replace(Regex("[\\\\/:*?\"<>|\\x00]"), "_")
                    .replace("..", "_")
                    .trim('.')
                    .ifEmpty { "scheme_${System.currentTimeMillis() / 1000}" }
                val jsonSafeName = rawName
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                val file = File(dir, if (safeFileName.endsWith(".json")) safeFileName else "$safeFileName.json")
                val payload = """
                    {
                      "name": "$jsonSafeName",
                      "version": "1.1.0",
                      "target": "dex_string_pool",
                      "enabled": true
                    }
                """.trimIndent()
                WorkspaceStorageEngine.writeTextFile(file.absolutePath, payload, false, true)
            }
            if (res.success) {
                loadPluginSchemes()
                onRefreshPanes()
            }
        }
    }

    fun togglePluginScheme(item: PluginSchemeItem) {
        scope.launch {
            withContext(Dispatchers.IO) {
                val f = File(item.path)
                val target = if (item.enabled) {
                    File(f.parentFile, f.name + ".disabled")
                } else {
                    File(f.parentFile, f.name.removeSuffix(".disabled"))
                }
                f.renameTo(target)
            }
            loadPluginSchemes()
        }
    }

    fun toggleRemoteServer(port: Int = 8080) {
        lanServer.setAppContext(app)
        lanServer.setCompactMode(getPrefs().mcpCompactMode)
        val disabled = getPrefs().mcpDisabledTools
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        lanServer.setDisabledTools(disabled)
        if (lanServer.isRunning()) {
            lanServer.stop()
            UiAnalysisEngine.record("MCP", "Stopped remote LAN/MCP server")
        } else {
            val root = WorkspaceStorageEngine.resolveWorkspaceRoot(getPrefs().customWorkspaceDir)
            if (!root.exists()) root.mkdirs()
            UiAnalysisEngine.record("MCP", "Starting LAN/MCP server on port $port (compact=${getPrefs().mcpCompactMode})")
            scope.launch(Dispatchers.IO) {
                lanServer.start(root, port) { running, url, count, log ->
                    val compact = getPrefs().mcpCompactMode
                    _state.update {
                        it.copy(
                            remoteServer = RemoteServerState(
                                isRunning = running,
                                url = url,
                                requestCount = count,
                                lastLog = log,
                                recentLogs = lanServer.recentLogs,
                                compactMode = compact
                            )
                        )
                    }
                }
            }
        }
    }

    fun syncRemoteServerConfig(disabledToolsCsv: String, bookmarkPaths: List<String>, isDarkTheme: Boolean) {
        val disabled = disabledToolsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        lanServer.setDisabledTools(disabled)
        lanServer.setBookmarks(bookmarkPaths)
        lanServer.setDarkWebTheme(isDarkTheme)
    }

    fun updateMcpCompactMode(compact: Boolean) {
        lanServer.setCompactMode(compact)
        _state.update { it.copy(remoteServer = it.remoteServer.copy(compactMode = compact)) }
    }

    fun refreshRemoteServerLogs() {
        _state.update {
            it.copy(
                remoteServer = it.remoteServer.copy(
                    recentLogs = lanServer.recentLogs,
                    compactMode = getPrefs().mcpCompactMode
                )
            )
        }
    }

    // ---- Extract APK & Extended App Detail ----

    fun inspectAppDetail(appItem: InstalledAppItem) {
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val detail = withContext(Dispatchers.IO) {
                val pm = app.packageManager
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pm.getPackageInfo(appItem.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(appItem.packageName, PackageManager.GET_SIGNATURES)
                }
                val srcPath = appItem.appInfo.sourceDir ?: ""
                val sig = if (srcPath.isNotEmpty()) ApkSignerEngine.inspectSignature(srcPath) else null
                val flags = appItem.appInfo.flags
                val protList = mutableListOf<String>()
                if ((flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) protList.add("Debuggable")
                if ((flags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0) protList.add("AllowBackup")
                if ((flags and ApplicationInfo.FLAG_TEST_ONLY) != 0) protList.add("TestOnly")
                if (appItem.splitCount > 0) protList.add("SplitAPK(${appItem.splitCount + 1})")
                if (protList.isEmpty()) protList.add("Release / Standard")

                val minSdk = appItem.appInfo.minSdkVersion
                ExtendedAppDetail(
                    label = appItem.label,
                    packageName = appItem.packageName,
                    versionName = appItem.versionName,
                    versionCode = appItem.versionCode,
                    fileSizeBytes = appItem.totalSizeBytes,
                    signatureSummary = sig?.schemeSummary ?: "System Package",
                    certFingerprint = sig?.sha256Fingerprint ?: "",
                    protectionSummary = protList.joinToString(" • "),
                    targetSdk = appItem.appInfo.targetSdkVersion,
                    minSdk = minSdk,
                    isInstalled = true,
                    dataDir = appItem.appInfo.dataDir ?: "",
                    apkPath = srcPath,
                    firstInstallTimeMs = pkgInfo.firstInstallTime,
                    lastUpdateTimeMs = pkgInfo.lastUpdateTime,
                    uid = appItem.appInfo.uid,
                    isSystem = appItem.isSystem,
                    splitCount = appItem.splitCount,
                    icon = appItem.icon
                )
            }
            onTaskState(TaskVisualState.IDLE)
            _state.update { it.copy(appDetailModal = detail) }
        }
    }

    fun dismissAppDetail() {
        _state.update { it.copy(appDetailModal = null) }
    }

    fun extractAppToExtractedFolder(appItem: InstalledAppItem) {
        val extractedDir = WorkspaceStorageEngine.getSubfolder(getPrefs().customWorkspaceDir, "Extracted").absolutePath
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            _state.update {
                it.copy(
                    extractProgress = ExtractProgressState(appItem.label, appItem.packageName, "Copying..."),
                    extractFinished = null
                )
            }
            val res = withContext(Dispatchers.IO) {
                RootAndInstallerEngine.exportInstalledApp(appItem.appInfo, appItem.label, extractedDir)
            }
            val state = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(state)
            _state.update {
                it.copy(
                    extractProgress = null,
                    extractFinished = ExtractFinishedState(
                        appLabel = appItem.label,
                        success = res.success,
                        outputPath = res.outputPath,
                        message = res.message
                    )
                )
            }
            workspaceRepo.logOperation(
                "EXTRACT_APK",
                appItem.label,
                res.outputPath,
                if (res.success) "SUCCESS" else "WARNING_FAIL",
                res.message
            )
            onRefreshPanes()
        }
    }

    fun dismissExtractFinished() {
        _state.update { it.copy(extractFinished = null) }
    }

    // ---- Multi-File Text / AXML Buffer Editor ----

    fun openFileInBufferEditor(path: String, forceKind: EditorKind? = null) {
        val existingIdx = _state.value.openBuffers.indexOfFirst { it.filePath == path && (forceKind == null || it.kind == forceKind) }
        if (existingIdx >= 0) {
            _state.update { it.copy(activeBufferIndex = existingIdx, isEditorVisible = true) }
            return
        }
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val tabRes = withContext(Dispatchers.IO) {
                runCatching {
                    val rawFile = File(path)
                    val f = when {
                        rawFile.exists() -> rawFile
                        else -> runCatching { rawFile.canonicalFile }.getOrDefault(rawFile)
                    }
                    val resolvedPath = f.absolutePath
                    val ext = f.extension.lowercase(Locale.US)
                    val kind = forceKind ?: when {
                        ext == "xml" -> EditorKind.AXML
                        ext == "dex" -> EditorKind.DEX_SMALI
                        ext == "arsc" -> EditorKind.ARSC
                        ext in setOf("so", "bin", "png", "jpg", "webp") -> EditorKind.HEX
                        else -> EditorKind.CODE
                    }
                    when (kind) {
                        EditorKind.HEX -> {
                            val bytes = WorkspaceStorageEngine.readFileBytes(resolvedPath, 32 * 1024)
                            TextBufferTab("file:$resolvedPath:hex", f.name, "Hex View (${bytes.size} B)", EditorKind.HEX, formatHex(bytes), resolvedPath, editable = false)
                        }
                        EditorKind.AXML -> {
                            val bytes = WorkspaceStorageEngine.readFileBytes(resolvedPath, 2 * 1024 * 1024)
                            if (bytes.size >= 4 && bytes[0] == 0x03.toByte()) {
                                val parsed = AxmlParser.parse(bytes)
                                TextBufferTab("file:$resolvedPath", f.name, "Binary AXML", EditorKind.AXML,
                                    if (parsed.valid) parsed.xmlText else parsed.errorMessage, resolvedPath, editable = true)
                            } else {
                                TextBufferTab("file:$resolvedPath", f.name, "XML • ${f.length()} B", EditorKind.CODE,
                                    WorkspaceStorageEngine.readTextFile(resolvedPath, 1024 * 1024), resolvedPath, editable = true)
                            }
                        }
                        else -> {
                            val text = WorkspaceStorageEngine.readTextFile(resolvedPath, 1024 * 1024)
                            TextBufferTab("file:$resolvedPath", f.name, "${ext.uppercase(Locale.US)} • ${f.length()} B", EditorKind.CODE, text, resolvedPath, editable = true)
                        }
                    }
                }
            }
            tabRes.onSuccess { tab ->
                onTaskState(TaskVisualState.IDLE)
                _state.update { st ->
                    val next = st.openBuffers + tab
                    st.copy(openBuffers = next, activeBufferIndex = next.lastIndex, isEditorVisible = true)
                }
            }.onFailure { err ->
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("Open Failed", err.message ?: "Error reading file", TaskVisualState.WARNING_FAIL))
            }
        }
    }

    private fun isArchiveTextExtension(lower: String): Boolean {
        return lower.endsWith(".txt") || lower.endsWith(".json") || lower.endsWith(".html") ||
            lower.endsWith(".htm") || lower.endsWith(".md") || lower.endsWith(".markdown") ||
            lower.endsWith(".properties") || lower.endsWith(".mf") || lower.endsWith(".sf") ||
            lower.endsWith(".js") || lower.endsWith(".ts") || lower.endsWith(".css") ||
            lower.endsWith(".lua") || lower.endsWith(".aly") || lower.endsWith(".smali") ||
            lower.endsWith(".yaml") || lower.endsWith(".yml") || lower.endsWith(".csv") ||
            lower.endsWith(".ini") || lower.endsWith(".cfg") || lower.endsWith(".sql") ||
            lower.endsWith(".pro") || lower.endsWith(".sh") || lower.endsWith(".svg") ||
            lower.endsWith(".gradle") || lower.endsWith(".kts") || lower.endsWith(".java") ||
            lower.endsWith(".kt") || lower.endsWith(".py") || lower.endsWith(".php") ||
            lower.endsWith(".log") || lower.endsWith(".version")
    }

    private fun isBinaryAxml(bytes: ByteArray): Boolean {
        return bytes.size >= 4 && bytes[0] == 0x03.toByte() && bytes[1] == 0x00.toByte() &&
            bytes[2] == 0x08.toByte() && bytes[3] == 0x00.toByte()
    }

    fun openApkEntryInBufferEditor(apkPath: String, entryName: String) {
        val existingIdx = _state.value.openBuffers.indexOfFirst { it.apkPath == apkPath && it.apkEntryName == entryName }
        if (existingIdx >= 0) {
            _state.update { it.copy(activeBufferIndex = existingIdx, isEditorVisible = true) }
            return
        }
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val tabRes = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = ZipArchiveEngine.readArchiveEntryBytes(apkPath, entryName, 8 * 1024 * 1024)
                    val lower = entryName.lowercase(Locale.US)
                    val archiveName = File(apkPath).name
                    val entryTitle = File(entryName).name
                    when {
                        lower == "androidmanifest.xml" || lower.endsWith(".xml") -> {
                            if (isBinaryAxml(bytes)) {
                                val parsed = AxmlParser.parse(bytes)
                                TextBufferTab(
                                    id = "apk:$apkPath:$entryName",
                                    title = entryTitle,
                                    subtitle = "$archiveName • AXML",
                                    kind = EditorKind.AXML,
                                    content = if (parsed.valid) parsed.xmlText else formatHex(bytes),
                                    apkPath = apkPath,
                                    apkEntryName = entryName,
                                    editable = parsed.valid
                                )
                            } else {
                                TextBufferTab(
                                    id = "apk:$apkPath:$entryName",
                                    title = entryTitle,
                                    subtitle = "$archiveName • XML • ${bytes.size} B",
                                    kind = EditorKind.CODE,
                                    content = String(bytes, Charsets.UTF_8),
                                    apkPath = apkPath,
                                    apkEntryName = entryName,
                                    editable = true
                                )
                            }
                        }
                        isArchiveTextExtension(lower) -> {
                            TextBufferTab(
                                id = "apk:$apkPath:$entryName",
                                title = entryTitle,
                                subtitle = "$archiveName • ${bytes.size} B",
                                kind = EditorKind.CODE,
                                content = String(bytes, Charsets.UTF_8),
                                apkPath = apkPath,
                                apkEntryName = entryName,
                                editable = true
                            )
                        }
                        else -> {
                            TextBufferTab(
                                id = "apk:$apkPath:$entryName",
                                title = entryTitle,
                                subtitle = "Hex (${bytes.size} B)",
                                kind = EditorKind.HEX,
                                content = formatHex(bytes),
                                apkPath = apkPath,
                                apkEntryName = entryName,
                                editable = false
                            )
                        }
                    }
                }
            }
            tabRes.onSuccess { tab ->
                onTaskState(TaskVisualState.IDLE)
                _state.update { st ->
                    val next = st.openBuffers + tab
                    st.copy(openBuffers = next, activeBufferIndex = next.lastIndex, isEditorVisible = true)
                }
            }.onFailure { err ->
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("Entry Open Error", err.message ?: "Failed", TaskVisualState.WARNING_FAIL))
            }
        }
    }

    fun selectEditorBuffer(index: Int) {
        _state.update { st ->
            if (index in st.openBuffers.indices) st.copy(activeBufferIndex = index, isEditorVisible = true) else st
        }
    }

    fun updateActiveBufferContent(newContent: String, cursor: Int) {
        _state.update { st ->
            val idx = st.activeBufferIndex
            if (idx !in st.openBuffers.indices) return@update st
            val updated = st.openBuffers.toMutableList()
            val cur = updated[idx]
            val changed = newContent != cur.content
            updated[idx] = cur.copy(
                content = newContent,
                cursorIndex = cursor,
                dirty = cur.dirty || changed
            )
            st.copy(openBuffers = updated)
        }
    }

    fun updateActiveBufferOptions(softWrap: Boolean? = null, readOnly: Boolean? = null, smooth: Boolean? = null) {
        _state.update { st ->
            val idx = st.activeBufferIndex
            if (idx !in st.openBuffers.indices) return@update st
            val updated = st.openBuffers.toMutableList()
            val cur = updated[idx]
            updated[idx] = cur.copy(
                softWrap = softWrap ?: cur.softWrap,
                readOnlyMode = readOnly ?: cur.readOnlyMode,
                smoothMode = smooth ?: cur.smoothMode
            )
            st.copy(openBuffers = updated)
        }
    }

    fun minimizeEditor() {
        _state.update { it.copy(isEditorVisible = false) }
    }

    fun restoreEditor() {
        if (_state.value.openBuffers.isNotEmpty()) {
            _state.update { it.copy(isEditorVisible = true) }
        }
    }

    fun openNewScratchBuffer(defaultDir: String) {
        val safeDir = defaultDir.ifBlank { "/storage/emulated/0" }
        val stamp = System.currentTimeMillis() / 1000
        val fileName = "untitled_$stamp.txt"
        val tab = TextBufferTab(
            id = "scratch:${System.nanoTime()}",
            title = "untitled.txt",
            subtitle = "New Text File",
            kind = EditorKind.CODE,
            content = "",
            filePath = File(safeDir, fileName).absolutePath,
            editable = true,
            softWrap = true,
            dirty = false
        )
        _state.update { st ->
            val next = st.openBuffers + tab
            st.copy(openBuffers = next, activeBufferIndex = next.lastIndex, isEditorVisible = true)
        }
    }

    fun closeBufferAt(index: Int) {
        _state.update { st ->
            if (index !in st.openBuffers.indices) return@update st
            val list = st.openBuffers.toMutableList().apply { removeAt(index) }
            val nextIdx = if (list.isEmpty()) -1 else index.coerceAtMost(list.lastIndex)
            st.copy(openBuffers = list, activeBufferIndex = nextIdx, isEditorVisible = list.isNotEmpty() && st.isEditorVisible)
        }
    }

    fun closeOtherBuffers(keepIndex: Int) {
        _state.update { st ->
            if (keepIndex !in st.openBuffers.indices) return@update st
            val kept = st.openBuffers[keepIndex]
            st.copy(openBuffers = listOf(kept), activeBufferIndex = 0, isEditorVisible = st.isEditorVisible)
        }
    }

    fun closeAllBuffers() {
        _state.update { it.copy(openBuffers = emptyList(), activeBufferIndex = -1, isEditorVisible = false) }
    }

    fun saveActiveBuffer() {
        val st = _state.value
        val idx = st.activeBufferIndex
        if (idx !in st.openBuffers.indices) return
        val buf = st.openBuffers[idx]
        if (!buf.editable || buf.readOnlyMode) return
        val prefs = getPrefs()

        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val res = withContext(Dispatchers.IO) {
                saveSingleBuffer(buf, prefs.createBakBackup, prefs.preserveFileTimestamp)
            }
            if (res.success) {
                _state.update { cur ->
                    val list = cur.openBuffers.toMutableList()
                    val pos = list.indexOfFirst { it.id == buf.id }
                    if (pos >= 0) list[pos] = list[pos].copy(dirty = false)
                    cur.copy(openBuffers = list)
                }
            }
            val vState = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vState)
            onPopup(GlassPopupState("Save ${buf.title}", res.message, vState))
            workspaceRepo.logOperation("SAVE_BUFFER", buf.title, res.outputPath, if (res.success) "SUCCESS" else "WARNING_FAIL", res.message)
            if (res.success && buf.apkPath != null) {
                if (_state.value.leftVirtualApk?.apkPath == buf.apkPath) refreshVirtualApk(ActivePane.LEFT)
                if (_state.value.rightVirtualApk?.apkPath == buf.apkPath) refreshVirtualApk(ActivePane.RIGHT)
            }
            onRefreshPanes()
        }
    }

    fun saveAllDirtyBuffers() {
        val dirtyBuffers = _state.value.openBuffers.filter { it.dirty && it.editable && !it.readOnlyMode }
        if (dirtyBuffers.isEmpty()) {
            onNotice("Save All", "No unsaved changes", InAppNoticeKind.INFO)
            return
        }
        val prefs = getPrefs()
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            var okCount = 0
            val savedIds = mutableSetOf<String>()
            withContext(Dispatchers.IO) {
                for (buf in dirtyBuffers) {
                    val res = saveSingleBuffer(buf, prefs.createBakBackup, prefs.preserveFileTimestamp)
                    if (res.success) {
                        okCount++
                        savedIds.add(buf.id)
                    }
                }
            }
            _state.update { cur ->
                val list = cur.openBuffers.map { if (it.id in savedIds) it.copy(dirty = false) else it }
                cur.copy(openBuffers = list)
            }
            val vState = if (okCount == dirtyBuffers.size) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vState)
            onPopup(GlassPopupState("Save All", "Saved $okCount of ${dirtyBuffers.size} file(s)", vState))
            val savedApkPaths = dirtyBuffers.filter { it.id in savedIds }.mapNotNull { it.apkPath }.toSet()
            if (_state.value.leftVirtualApk?.apkPath in savedApkPaths) refreshVirtualApk(ActivePane.LEFT)
            if (_state.value.rightVirtualApk?.apkPath in savedApkPaths) refreshVirtualApk(ActivePane.RIGHT)
            onRefreshPanes()
        }
    }

    fun saveActiveBufferAs(destPath: String) {
        val st = _state.value
        val idx = st.activeBufferIndex
        if (idx !in st.openBuffers.indices) return
        val buf = st.openBuffers[idx]
        val trimmed = destPath.trim()
        if (trimmed.isEmpty()) return
        val prefs = getPrefs()
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val res = withContext(Dispatchers.IO) {
                WorkspaceStorageEngine.writeTextFile(trimmed, buf.content, prefs.createBakBackup, prefs.preserveFileTimestamp)
            }
            if (res.success) {
                val f = File(trimmed)
                _state.update { cur ->
                    val list = cur.openBuffers.toMutableList()
                    val pos = list.indexOfFirst { it.id == buf.id }
                    if (pos >= 0) {
                        list[pos] = list[pos].copy(
                            title = f.name,
                            filePath = f.absolutePath,
                            apkPath = null,
                            apkEntryName = null,
                            editable = true,
                            dirty = false
                        )
                    }
                    cur.copy(openBuffers = list)
                }
            }
            val vState = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vState)
            onPopup(GlassPopupState("Save As", res.message, vState))
            onRefreshPanes()
        }
    }

    fun exportBufferPlainText(destPath: String) {
        val st = _state.value
        val idx = st.activeBufferIndex
        if (idx !in st.openBuffers.indices) return
        val buf = st.openBuffers[idx]
        val trimmed = destPath.trim()
        if (trimmed.isEmpty()) return
        val prefs = getPrefs()
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val res = withContext(Dispatchers.IO) {
                WorkspaceStorageEngine.writeTextFile(trimmed, buf.content, prefs.createBakBackup, prefs.preserveFileTimestamp)
            }
            val vState = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vState)
            onPopup(GlassPopupState("Export Plain Text", res.message, vState))
            onRefreshPanes()
        }
    }

    fun reloadActiveBuffer() {
        val st = _state.value
        val idx = st.activeBufferIndex
        if (idx !in st.openBuffers.indices) return
        val buf = st.openBuffers[idx]
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        buf.apkPath != null && buf.apkEntryName != null -> {
                            val bytes = ZipArchiveEngine.readArchiveEntryBytes(buf.apkPath, buf.apkEntryName, 8 * 1024 * 1024)
                            val lower = buf.apkEntryName.lowercase(Locale.US)
                            if (lower == "androidmanifest.xml" || lower.endsWith(".xml")) {
                                if (isBinaryAxml(bytes)) {
                                    val parsed = AxmlParser.parse(bytes)
                                    if (parsed.valid) parsed.xmlText else formatHex(bytes)
                                } else {
                                    String(bytes, Charsets.UTF_8)
                                }
                            } else if (buf.kind == EditorKind.HEX) {
                                formatHex(bytes)
                            } else {
                                String(bytes, Charsets.UTF_8)
                            }
                        }
                        buf.filePath != null -> {
                            val rawFile = File(buf.filePath)
                            val f = when {
                                rawFile.exists() -> rawFile
                                else -> runCatching { rawFile.canonicalFile }.getOrDefault(rawFile)
                            }
                            if (!f.exists()) {
                                // Keep newly created/scratch or temporarily unavailable local buffers open
                                // instead of falsely treating them as deleted.
                                if (buf.subtitle == "New Text File" || !rawFile.isAbsolute) {
                                    buf.content
                                } else if (f.parentFile?.exists() == true && f.parentFile?.listFiles()?.any { it.name == f.name } == true) {
                                    WorkspaceStorageEngine.readTextFile(f.absolutePath, 1024 * 1024)
                                } else {
                                    error("Cannot access file right now: ${f.name}")
                                }
                            } else {
                                val targetPath = f.absolutePath
                                if (buf.kind == EditorKind.HEX) {
                                    formatHex(WorkspaceStorageEngine.readFileBytes(targetPath, 32 * 1024))
                                } else if (buf.kind == EditorKind.AXML) {
                                    val bytes = WorkspaceStorageEngine.readFileBytes(targetPath, 2 * 1024 * 1024)
                                    if (bytes.size >= 4 && bytes[0] == 0x03.toByte()) {
                                        val parsed = AxmlParser.parse(bytes)
                                        if (parsed.valid) parsed.xmlText else parsed.errorMessage
                                    } else {
                                        WorkspaceStorageEngine.readTextFile(targetPath, 1024 * 1024)
                                    }
                                } else {
                                    WorkspaceStorageEngine.readTextFile(targetPath, 1024 * 1024)
                                }
                            }
                        }
                        else -> buf.content
                    }
                }
            }
            loaded.onSuccess { fresh ->
                _state.update { cur ->
                    val list = cur.openBuffers.toMutableList()
                    val pos = list.indexOfFirst { it.id == buf.id }
                    if (pos >= 0) {
                        list[pos] = list[pos].copy(
                            content = fresh,
                            cursorIndex = list[pos].cursorIndex.coerceIn(0, fresh.length),
                            dirty = false
                        )
                    }
                    cur.copy(openBuffers = list)
                }
                onTaskState(TaskVisualState.IDLE)
                onNotice("Reloaded", buf.title, InAppNoticeKind.INFO)
            }.onFailure { err ->
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("Reload Failed", err.message ?: "Could not reload file", TaskVisualState.WARNING_FAIL))
            }
        }
    }

    private fun saveSingleBuffer(
        buf: TextBufferTab,
        createBakBackup: Boolean,
        preserveTimestamp: Boolean
    ): WorkspaceStorageEngine.OperationResult {
        return when {
            buf.apkPath != null && buf.apkEntryName != null -> {
                if (buf.kind == EditorKind.AXML) {
                    val enc = AxmlEditorEngine.encodeXmlToBinaryAxml(buf.content)
                    if (!enc.success) {
                        WorkspaceStorageEngine.OperationResult(false, "", enc.message, 0, 0L)
                    } else {
                        AxmlEditorEngine.patchEntryInApkWithRollback(buf.apkPath, buf.apkEntryName, enc.axmlBytes, createBakBackup)
                    }
                } else if (buf.kind == EditorKind.CODE) {
                    val rawBytes = buf.content.toByteArray(Charsets.UTF_8)
                    AxmlEditorEngine.patchEntryInApkWithRollback(buf.apkPath, buf.apkEntryName, rawBytes, createBakBackup)
                } else {
                    WorkspaceStorageEngine.OperationResult(false, "", "Buffer is read-only", 0, 0L)
                }
            }
            buf.filePath != null -> {
                WorkspaceStorageEngine.writeTextFile(buf.filePath, buf.content, createBakBackup, preserveTimestamp)
            }
            else -> WorkspaceStorageEngine.OperationResult(false, "", "Buffer is read-only", 0, 0L)
        }
    }

    // ---- Virtual APK Folder View (Dual-Pane inside active pane) ----

    fun openVirtualApk(apkPath: String, targetPane: ActivePane = getActivePane()) {
        scope.launch {
            val fileName = File(apkPath).name
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Opening APK", "Reading entries from $fileName..."))
            val listing = withContext(Dispatchers.IO) { ZipArchiveEngine.listArchiveEntries(apkPath) }
            onProgress(null)
            if (!listing.valid) {
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("Invalid APK", listing.errorMessage, TaskVisualState.WARNING_FAIL))
                return@launch
            }
            val dexList = listing.entries.filter { !it.isDirectory && it.name.matches(Regex("classes[0-9]*\\.dex")) }
                .map { it.name }.sorted()
            val vState = VirtualApkState(
                apkPath = apkPath,
                currentFolderPrefix = "",
                allEntries = listing.entries,
                dexFiles = dexList
            )
            onTaskState(TaskVisualState.IDLE)
            _state.update {
                if (targetPane == ActivePane.LEFT) {
                    it.copy(leftVirtualApk = vState)
                } else {
                    it.copy(rightVirtualApk = vState)
                }
            }
            onNotice("APK Opened", "$fileName • ${listing.entries.size} entries", InAppNoticeKind.INFO)
        }
    }

    fun navigateVirtualApk(prefix: String, pane: ActivePane = getActivePane()) {
        _state.update { st ->
            if (pane == ActivePane.LEFT) {
                st.copy(leftVirtualApk = st.leftVirtualApk?.copy(currentFolderPrefix = prefix))
            } else {
                st.copy(rightVirtualApk = st.rightVirtualApk?.copy(currentFolderPrefix = prefix))
            }
        }
    }

    fun closeVirtualApk(pane: ActivePane = getActivePane()) {
        _state.update { st ->
            if (pane == ActivePane.LEFT) st.copy(leftVirtualApk = null)
            else st.copy(rightVirtualApk = null)
        }
    }

    fun swapVirtualApkPanes() {
        _state.update { st ->
            st.copy(leftVirtualApk = st.rightVirtualApk, rightVirtualApk = st.leftVirtualApk)
        }
    }

    fun virtualApkForPane(pane: ActivePane): VirtualApkState? {
        val st = _state.value
        return if (pane == ActivePane.LEFT) st.leftVirtualApk else st.rightVirtualApk
    }

    fun refreshVirtualApk(pane: ActivePane = getActivePane()) {
        val current = virtualApkForPane(pane) ?: return
        val preservePrefix = current.currentFolderPrefix
        val apkPath = current.apkPath
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val listing = withContext(Dispatchers.IO) { ZipArchiveEngine.listArchiveEntries(apkPath) }
            if (!listing.valid) {
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("Refresh Failed", listing.errorMessage, TaskVisualState.WARNING_FAIL))
                return@launch
            }
            val dexList = listing.entries.filter { !it.isDirectory && it.name.matches(Regex("classes[0-9]*\\.dex")) }
                .map { it.name }.sorted()
            val prefixStillValid = preservePrefix.isEmpty() || listing.entries.any { it.name.startsWith(preservePrefix) }
            val nextPrefix = if (prefixStillValid) preservePrefix else ""
            onTaskState(TaskVisualState.IDLE)
            _state.update { st ->
                val cur = if (pane == ActivePane.LEFT) st.leftVirtualApk else st.rightVirtualApk
                val updated = (cur ?: VirtualApkState(apkPath = apkPath)).copy(
                    apkPath = apkPath,
                    currentFolderPrefix = nextPrefix,
                    allEntries = listing.entries,
                    dexFiles = dexList
                )
                if (pane == ActivePane.LEFT) st.copy(leftVirtualApk = updated)
                else st.copy(rightVirtualApk = updated)
            }
            onNotice("Refreshed", "${File(apkPath).name} • ${listing.entries.size} entries", InAppNoticeKind.INFO)
        }
    }

    fun extractVirtualEntryToDir(apkPath: String, entryPath: String, isFolder: Boolean, destDirPath: String) {
        scope.launch {
            val label = entryPath.trimEnd('/').substringAfterLast('/')
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Extracting", "$label → ${File(destDirPath).name}"))
            val res = withContext(Dispatchers.IO) {
                ZipArchiveEngine.extractEntryOrFolder(apkPath, entryPath, isFolder, destDirPath)
            }
            onProgress(null)
            val visual = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(visual)
            onPopup(GlassPopupState(if (res.success) "Extracted" else "Extract Failed", res.message, visual))
            if (res.success) onRefreshPanes()
        }
    }

    fun deleteVirtualEntry(apkPath: String, entryPath: String, isFolder: Boolean, pane: ActivePane) {
        val prefs = getPrefs()
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val res = withContext(Dispatchers.IO) {
                ZipArchiveEngine.deleteEntryOrFolder(apkPath, entryPath, isFolder, prefs.createBakBackup)
            }
            val visual = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(visual)
            if (res.success) {
                onNotice("Deleted", res.message, InAppNoticeKind.INFO)
                refreshVirtualApk(pane)
                onRefreshPanes()
            } else {
                onPopup(GlassPopupState("Delete Failed", res.message, visual))
            }
        }
    }

    fun renameVirtualEntry(apkPath: String, oldPath: String, newName: String, isFolder: Boolean, pane: ActivePane) {
        val prefs = getPrefs()
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val res = withContext(Dispatchers.IO) {
                ZipArchiveEngine.renameEntryOrFolder(apkPath, oldPath, newName, isFolder, prefs.createBakBackup)
            }
            val visual = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(visual)
            if (res.success) {
                onNotice("Renamed", res.message, InAppNoticeKind.INFO)
                refreshVirtualApk(pane)
                onRefreshPanes()
            } else {
                onPopup(GlassPopupState("Rename Failed", res.message, visual))
            }
        }
    }

    fun extractVirtualEntryToTemp(apkPath: String, entryName: String, onReady: (String) -> Unit) {
        scope.launch {
            val shortName = entryName.substringAfterLast('/')
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Opening", "Extracting $shortName..."))
            val outPath = withContext(Dispatchers.IO) {
                val safeTag = apkPath.hashCode().toUInt().toString(16)
                val cacheRoot = File(app.cacheDir, "vapk_preview/$safeTag")
                cacheRoot.mkdirs()
                val res = ZipArchiveEngine.extractEntryOrFolder(apkPath, entryName, false, cacheRoot.absolutePath)
                if (res.success && File(res.outputPath).exists()) res.outputPath else null
            }
            onProgress(null)
            if (outPath != null) {
                onTaskState(TaskVisualState.IDLE)
                onReady(outPath)
            } else {
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("Open Failed", "Could not extract $shortName", TaskVisualState.WARNING_FAIL))
            }
        }
    }

    private fun dexSortKey(name: String): Int {
        val raw = name.substringAfterLast('/').removePrefix("classes").removeSuffix(".dex")
        return if (raw.isEmpty()) 1 else raw.toIntOrNull() ?: Int.MAX_VALUE
    }

    private fun resolveDexEntriesForApk(apkPath: String?, dexEntry: String?, standalonePath: String?): List<String> {
        val st = _state.value
        val match = listOfNotNull(st.leftVirtualApk, st.rightVirtualApk, st.virtualApk)
            .firstOrNull { apkPath != null && it.apkPath == apkPath }
        if (match != null && match.dexFiles.isNotEmpty()) return match.dexFiles.sortedBy { dexSortKey(it) }
        if (apkPath != null) {
            val found = runCatching {
                java.util.zip.ZipFile(apkPath).use { zf ->
                    zf.entries().asSequence()
                        .filter { !it.isDirectory && it.name.matches(Regex("classes[0-9]*\\.dex")) }
                        .map { it.name }
                        .sortedBy { dexSortKey(it) }
                        .toList()
                }
            }.getOrDefault(emptyList())
            if (found.isNotEmpty()) return found
        }
        return listOf(dexEntry ?: File(standalonePath ?: "classes.dex").name)
    }

    private data class MergedMultiDexPayload(
        val bytesByEntry: Map<String, ByteArray>,
        val modelsByEntry: Map<String, SmaliDexEngine.DexModelInfo>,
        val classOriginMap: Map<String, String>,
        val mergedClasses: List<SmaliDexEngine.DexClassInfo>,
        val mergedStrings: List<String>,
        val totalMethods: Int,
        val totalStrings: Int
    )

    private fun rebuildMergedFromMaps(
        orderedEntries: List<String>,
        bytesByEntry: Map<String, ByteArray>,
        modelsByEntry: Map<String, SmaliDexEngine.DexModelInfo>
    ): MergedMultiDexPayload {
        val classOrigin = linkedMapOf<String, String>()
        val mergedClasses = mutableListOf<SmaliDexEngine.DexClassInfo>()
        val strSet = linkedSetOf<String>()
        var totalMethods = 0
        var totalStrings = 0
        for (entry in orderedEntries) {
            val m = modelsByEntry[entry] ?: continue
            totalMethods += m.methodCount
            totalStrings += m.stringCount
            for (c in m.classes) {
                if (classOrigin.putIfAbsent(c.descriptor, entry) == null) {
                    mergedClasses.add(c)
                }
            }
            strSet.addAll(m.strings)
        }
        return MergedMultiDexPayload(
            bytesByEntry = bytesByEntry,
            modelsByEntry = modelsByEntry,
            classOriginMap = classOrigin,
            mergedClasses = mergedClasses,
            mergedStrings = strSet.toList(),
            totalMethods = totalMethods,
            totalStrings = totalStrings
        )
    }

    // ---- DEX / Smali Editor Plus ----

    fun promptDexOpenWith(apkPath: String?, dexEntry: String?, standaloneDexPath: String?) {
        _state.update { it.copy(pendingDexOpenTarget = Triple(apkPath, dexEntry, standaloneDexPath)) }
    }

    fun dismissDexOpenPrompt() {
        _state.update { it.copy(pendingDexOpenTarget = null) }
    }

    fun executeDexOpenWith(mode: DexOpenMode) {
        val target = _state.value.pendingDexOpenTarget ?: return
        _state.update { it.copy(pendingDexOpenTarget = null) }
        val (apkPath, dexEntry, standalonePath) = target
        val prefs = getPrefs()

        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val label = dexEntry ?: File(standalonePath ?: "classes.dex").name
            onProgress(MtProgressState("Opening DEX", "Reading $label..."))
            val rawBytes = withContext(Dispatchers.IO) {
                if (apkPath != null && dexEntry != null) {
                    ZipArchiveEngine.readArchiveEntryBytes(apkPath, dexEntry, 48 * 1024 * 1024)
                } else if (standalonePath != null) {
                    WorkspaceStorageEngine.readFileBytes(standalonePath, 48 * 1024 * 1024)
                } else ByteArray(0)
            }

            when (mode) {
                DexOpenMode.REPAIR_DEX -> {
                    val res = withContext(Dispatchers.IO) { SmaliDexEngine.repairDexHeader(rawBytes) }
                    if (!res.success) {
                        onTaskState(TaskVisualState.WARNING_FAIL)
                        onPopup(GlassPopupState("Repair DEX Failed", res.message, TaskVisualState.WARNING_FAIL))
                    } else {
                        val writeRes = withContext(Dispatchers.IO) {
                            if (apkPath != null && dexEntry != null) {
                                AxmlEditorEngine.patchEntryInApkWithRollback(apkPath, dexEntry, res.dexBytes, prefs.createBakBackup)
                            } else if (standalonePath != null) {
                                WorkspaceStorageEngine.createBackupFile(File(standalonePath))
                                File(standalonePath).writeBytes(res.dexBytes)
                                WorkspaceStorageEngine.OperationResult(true, standalonePath, res.message, 1, res.dexBytes.size.toLong())
                            } else {
                                WorkspaceStorageEngine.OperationResult(false, "", "No output target", 0, 0L)
                            }
                        }
                        val st = if (writeRes.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
                        onTaskState(st)
                        onPopup(GlassPopupState("Repair DEX", writeRes.message, st))
                    }
                }
                DexOpenMode.DEX_PROPERTY -> {
                    val model = withContext(Dispatchers.IO) { SmaliDexEngine.loadDexModel(rawBytes) }
                    onTaskState(if (model.valid) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL)
                    onPopup(
                        GlassPopupState(
                            title = "DEX Property (${dexEntry ?: File(standalonePath ?: "").name})",
                            message = if (model.valid) "DEX v${model.dexVersion} • ${model.classCount} Classes" else model.errorMessage,
                            taskState = if (model.valid) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL,
                            details = if (model.valid) listOf(
                                "Methods: ${model.methodCount} / ${SmaliDexEngine.DEX_METHOD_LIMIT}",
                                "Fields: ${model.fieldCount}",
                                "Strings: ${model.stringCount}",
                                "Types: ${model.poolStats["types"] ?: 0} • Protos: ${model.poolStats["protos"] ?: 0}"
                            ) else emptyList()
                        )
                    )
                }
                DexOpenMode.DEX2JAR -> {
                    val outDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Projects").absolutePath
                    val name = (dexEntry ?: File(standalonePath ?: "classes.dex").name).removeSuffix(".dex") + "_classes.jar"
                    val res = withContext(Dispatchers.IO) { SmaliDexEngine.exportDexMetadataJar(rawBytes, File(outDir, name).absolutePath) }
                    val st = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
                    onTaskState(st)
                    onPopup(GlassPopupState("Dex2Jar", res.message, st, listOf(res.outputPath)))
                    onRefreshPanes()
                }
                DexOpenMode.DEX2SMALI -> {
                    val outBase = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Extracted").absolutePath
                    val tempDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Temp").absolutePath
                    val res = withContext(Dispatchers.IO) {
                        val srcFile = if (standalonePath != null) File(standalonePath) else {
                            File(tempDir, "baksmali_${System.currentTimeMillis()}.dex").apply {
                                parentFile?.mkdirs()
                                writeBytes(rawBytes)
                            }
                        }
                        val outDir = File(outBase, (dexEntry ?: srcFile.name).replace(".dex", "_smali"))
                        val r = SmaliDexEngine.disassembleDexToFolder(srcFile.absolutePath, outDir.absolutePath, 28)
                        if (standalonePath == null) srcFile.delete()
                        r
                    }
                    val st = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
                    onTaskState(st)
                    onPopup(GlassPopupState("Dex2Smali", res.message, st, listOf(res.outputPath)))
                    onRefreshPanes()
                }
                DexOpenMode.DECRYPT_DEX_STRINGS -> {
                    val model = withContext(Dispatchers.IO) { SmaliDexEngine.loadDexModel(rawBytes) }
                    if (!model.valid) {
                        onTaskState(TaskVisualState.WARNING_FAIL)
                        onPopup(GlassPopupState("Decrypt DEX Strings", model.errorMessage, TaskVisualState.WARNING_FAIL))
                        return@launch
                    }
                    val suspectCount = withContext(Dispatchers.IO) {
                        model.strings.count { s ->
                            s.length >= 16 && (s.matches(Regex("^[A-Za-z0-9+/=]{16,}$")) || s.contains("\\u"))
                        }
                    }
                    val dexFiles = resolveDexEntriesForApk(apkPath, dexEntry, standalonePath)
                    onProgress(null)
                    onTaskState(TaskVisualState.SUCCESS)
                    _state.update {
                        it.copy(
                            dexEditor = DexEditorState(
                                sourceApkPath = apkPath,
                                standaloneDexPath = standalonePath,
                                availableDexEntries = dexFiles,
                                selectedDexEntries = setOf(dexEntry ?: dexFiles.first()),
                                activeDexEntry = dexEntry ?: dexFiles.first(),
                                dexBytes = rawBytes,
                                modelInfo = model,
                                activeTab = DexEditorTab.STRINGS,
                                translationMode = false
                            )
                        )
                    }
                    onPopup(
                        GlassPopupState(
                            title = "String Encryption Scan",
                            message = "Scanned ${model.stringCount} strings in ${dexEntry ?: "DEX"}. Found $suspectCount Base64/escaped candidate(s). Custom packer/runtime decryptors require manual smali analysis.",
                            taskState = TaskVisualState.SUCCESS
                        )
                    )
                }
                DexOpenMode.DEX_EDITOR_PLUS, DexOpenMode.DEX_EDITOR, DexOpenMode.TRANSLATION_MODE -> {
                    onProgress(MtProgressState("DEX Editor Plus", "Indexing classes & strings..."))
                    val model = withContext(Dispatchers.IO) { SmaliDexEngine.loadDexModel(rawBytes) }
                    onProgress(null)
                    if (!model.valid) {
                        onTaskState(TaskVisualState.WARNING_FAIL)
                        onPopup(GlassPopupState("DEX Load Failed", model.errorMessage, TaskVisualState.WARNING_FAIL))
                        return@launch
                    }
                    val dexFiles = resolveDexEntriesForApk(apkPath, dexEntry, standalonePath)
                    val activeEntry = dexEntry ?: dexFiles.first()
                    val singleBytesMap = mapOf(activeEntry to rawBytes)
                    val singleModelMap = mapOf(activeEntry to model)
                    val merged = rebuildMergedFromMaps(listOf(activeEntry), singleBytesMap, singleModelMap)
                    onProgress(null)
                    onTaskState(TaskVisualState.IDLE)
                    _state.update {
                        it.copy(
                            dexEditor = DexEditorState(
                                sourceApkPath = apkPath,
                                standaloneDexPath = standalonePath,
                                availableDexEntries = dexFiles,
                                selectedDexEntries = setOf(activeEntry),
                                activeDexEntry = activeEntry,
                                dexBytes = rawBytes,
                                modelInfo = model,
                                activeTab = if (mode == DexOpenMode.TRANSLATION_MODE) DexEditorTab.STRINGS else DexEditorTab.EXPLORER,
                                translationMode = mode == DexOpenMode.TRANSLATION_MODE,
                                showMultiDexPicker = apkPath != null && dexFiles.size > 1 && mode != DexOpenMode.DEX_EDITOR,
                                dexBytesByEntry = merged.bytesByEntry,
                                dexModelsByEntry = merged.modelsByEntry,
                                classOriginMap = merged.classOriginMap,
                                mergedClasses = merged.mergedClasses,
                                mergedStrings = merged.mergedStrings,
                                totalMethodCount = merged.totalMethods,
                                totalStringCount = merged.totalStrings
                            )
                        )
                    }
                }
            }
        }
    }

    fun switchDexEditorEntry(entryName: String) {
        val de = _state.value.dexEditor ?: return
        val apkPath = de.sourceApkPath ?: return
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Switching DEX", "Loading $entryName..."))
            val bytes = withContext(Dispatchers.IO) {
                ZipArchiveEngine.readArchiveEntryBytes(apkPath, entryName, 48 * 1024 * 1024)
            }
            val model = withContext(Dispatchers.IO) { SmaliDexEngine.loadDexModel(bytes) }
            onProgress(null)
            onTaskState(TaskVisualState.IDLE)
            _state.update {
                it.copy(
                    dexEditor = de.copy(
                        activeDexEntry = entryName,
                        dexBytes = bytes,
                        modelInfo = model,
                        openSmaliTabs = emptyList(),
                        activeSmaliIndex = -1
                    )
                )
            }
        }
    }

    fun toggleMultiDexSelection(entryName: String) {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            val next = if (entryName in de.selectedDexEntries) de.selectedDexEntries - entryName else de.selectedDexEntries + entryName
            st.copy(dexEditor = de.copy(selectedDexEntries = if (next.isEmpty()) setOf(de.activeDexEntry) else next))
        }
    }

    fun setDexEditorTab(tab: DexEditorTab) {
        _state.update { st -> st.copy(dexEditor = st.dexEditor?.copy(activeTab = tab)) }
    }

    fun updateDexCompileOpts(
        version: String? = null,
        stripSource: Boolean? = null,
        stripLine: Boolean? = null,
        stripParam: Boolean? = null,
        stripPrologue: Boolean? = null,
        stripLocal: Boolean? = null
    ) {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            st.copy(
                dexEditor = de.copy(
                    dexVersionTarget = version ?: de.dexVersionTarget,
                    stripSource = stripSource ?: de.stripSource,
                    stripLine = stripLine ?: de.stripLine,
                    stripParam = stripParam ?: de.stripParam,
                    stripPrologue = stripPrologue ?: de.stripPrologue,
                    stripLocal = stripLocal ?: de.stripLocal
                )
            )
        }
    }

    fun openSmaliClassInDexEditor(classDescriptor: String) {
        val de = _state.value.dexEditor ?: return
        val existing = de.openSmaliTabs.indexOfFirst { it.classDescriptor == classDescriptor }
        if (existing >= 0) {
            _state.update { it.copy(dexEditor = de.copy(activeSmaliIndex = existing)) }
            return
        }
        scope.launch {
            val simple = classDescriptor.substringAfterLast('/').removeSuffix(";")
            val ownerDex = de.classOriginMap[classDescriptor] ?: de.activeDexEntry
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Disassembling Smali", "Opening $simple ($ownerDex)..."))
            val ownerBytes = withContext(Dispatchers.IO) {
                de.dexBytesByEntry[ownerDex]
                    ?: if (ownerDex == de.activeDexEntry && de.dexBytes.isNotEmpty()) de.dexBytes
                    else if (de.sourceApkPath != null) ZipArchiveEngine.readArchiveEntryBytes(de.sourceApkPath, ownerDex, 48 * 1024 * 1024)
                    else de.dexBytes
            }
            val ownerModel = de.dexModelsByEntry[ownerDex] ?: de.modelInfo
            val opts = SmaliDexEngine.CompilationOpts(
                SmaliDexEngine.apiLevelForDexVersion(de.dexVersionTarget),
                de.stripSource, de.stripLine, de.stripParam, de.stripPrologue, de.stripLocal
            )
            val smali = withContext(Dispatchers.IO) {
                SmaliDexEngine.disassembleClassToSmali(ownerBytes, classDescriptor, opts)
            }
            val check = SmaliDexEngine.checkSmaliSyntax(smali)
            val tab = SmaliOpenTab(classDescriptor, simple, smali, check)
            onProgress(null)
            onTaskState(TaskVisualState.IDLE)
            _state.update { st ->
                val cur = st.dexEditor ?: return@update st
                val nextTabs = cur.openSmaliTabs + tab
                val nextHistory = (listOf(classDescriptor) + cur.classHistory.filterNot { it == classDescriptor }).take(30)
                st.copy(
                    dexEditor = cur.copy(
                        activeDexEntry = ownerDex,
                        dexBytes = ownerBytes,
                        modelInfo = ownerModel,
                        openSmaliTabs = nextTabs,
                        activeSmaliIndex = nextTabs.lastIndex,
                        classHistory = nextHistory
                    )
                )
            }
        }
    }

    fun updateActiveSmaliContent(newText: String) {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            val idx = de.activeSmaliIndex
            if (idx !in de.openSmaliTabs.indices) return@update st
            val tabs = de.openSmaliTabs.toMutableList()
            tabs[idx] = tabs[idx].copy(smaliContent = newText, syntaxCheck = SmaliDexEngine.checkSmaliSyntax(newText))
            st.copy(dexEditor = de.copy(openSmaliTabs = tabs))
        }
    }

    fun switchSmaliTab(index: Int) {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            st.copy(dexEditor = de.copy(activeSmaliIndex = index))
        }
    }

    fun closeSmaliTab(index: Int) {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            if (index !in de.openSmaliTabs.indices) return@update st
            val next = de.openSmaliTabs.toMutableList().apply { removeAt(index) }
            val nextIdx = if (next.isEmpty()) -1 else index.coerceAtMost(next.lastIndex)
            st.copy(dexEditor = de.copy(openSmaliTabs = next, activeSmaliIndex = nextIdx))
        }
    }

    fun compileActiveSmaliToDex() {
        val de = _state.value.dexEditor ?: return
        val idx = de.activeSmaliIndex
        if (idx !in de.openSmaliTabs.indices) return
        val tab = de.openSmaliTabs[idx]
        val prefs = getPrefs()
        val tempDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Temp")

        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Compiling Smali", "Assembling ${tab.simpleName} into ${de.activeDexEntry}..."))
            val opts = SmaliDexEngine.CompilationOpts(
                SmaliDexEngine.apiLevelForDexVersion(de.dexVersionTarget),
                de.stripSource, de.stripLine, de.stripParam, de.stripPrologue, de.stripLocal
            )
            val res = withContext(Dispatchers.IO) {
                SmaliDexEngine.compileSmaliIntoDex(de.dexBytes, tab.classDescriptor, tab.smaliContent, opts, tempDir)
            }
            if (!res.success) {
                onProgress(null)
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("Smali Compile Failed", res.message, TaskVisualState.WARNING_FAIL))
                return@launch
            }
            val saveRes = withContext(Dispatchers.IO) {
                if (de.sourceApkPath != null) {
                    AxmlEditorEngine.patchEntryInApkWithRollback(de.sourceApkPath, de.activeDexEntry, res.dexBytes, prefs.createBakBackup)
                } else if (de.standaloneDexPath != null) {
                    WorkspaceStorageEngine.createBackupFile(File(de.standaloneDexPath))
                    File(de.standaloneDexPath).writeBytes(res.dexBytes)
                    WorkspaceStorageEngine.OperationResult(true, de.standaloneDexPath, res.message, 1, res.dexBytes.size.toLong())
                } else {
                    WorkspaceStorageEngine.OperationResult(false, "", "No DEX destination", 0, 0L)
                }
            }
            val updatedModel = withContext(Dispatchers.IO) { SmaliDexEngine.loadDexModel(res.dexBytes) }
            onProgress(null)
            val vState = if (saveRes.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vState)
            if (saveRes.success) {
                _state.update { st ->
                    val cur = st.dexEditor ?: return@update st
                    val nextBytesMap = cur.dexBytesByEntry.toMutableMap().apply { put(cur.activeDexEntry, res.dexBytes) }
                    val nextModelsMap = cur.dexModelsByEntry.toMutableMap().apply { put(cur.activeDexEntry, updatedModel) }
                    val merged = rebuildMergedFromMaps(
                        cur.selectedDexEntries.toList().sortedBy { dexSortKey(it) },
                        nextBytesMap,
                        nextModelsMap
                    )
                    st.copy(
                        dexEditor = cur.copy(
                            dexBytes = res.dexBytes,
                            modelInfo = updatedModel,
                            dexBytesByEntry = merged.bytesByEntry,
                            dexModelsByEntry = merged.modelsByEntry,
                            classOriginMap = merged.classOriginMap,
                            mergedClasses = merged.mergedClasses,
                            mergedStrings = merged.mergedStrings,
                            totalMethodCount = merged.totalMethods,
                            totalStringCount = merged.totalStrings
                        )
                    )
                }
            }
            onPopup(GlassPopupState("Smali Compile", saveRes.message, vState, listOf("Methods: ${res.totalMethodRefs} / ${SmaliDexEngine.DEX_METHOD_LIMIT}")))
            workspaceRepo.logOperation("SMALI_COMPILE", tab.simpleName, de.sourceApkPath ?: de.standaloneDexPath.orEmpty(),
                if (saveRes.success) "SUCCESS" else "WARNING_FAIL", saveRes.message)
        }
    }

    fun runDexSearch(
        query: String,
        scopeSel: SmaliDexEngine.SearchScope,
        matchCase: Boolean,
        regex: Boolean,
        exact: Boolean
    ) {
        val de = _state.value.dexEditor ?: return
        val ordered = de.selectedDexEntries.toList().sortedBy { dexSortKey(it) }.ifEmpty { listOf(de.activeDexEntry) }
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Searching DEX", "Scanning ${ordered.size} DEX file(s) for \"$query\"..."))
            val (hits, originMap) = withContext(Dispatchers.IO) {
                val allHits = mutableListOf<SmaliDexEngine.SearchHit>()
                val hitOrigins = linkedMapOf<String, String>()
                val perDexLimit = (250 / ordered.size.coerceAtLeast(1)).coerceAtLeast(50)
                for (entry in ordered) {
                    val bytes = de.dexBytesByEntry[entry]
                        ?: if (entry == de.activeDexEntry && de.dexBytes.isNotEmpty()) de.dexBytes
                        else if (de.sourceApkPath != null) ZipArchiveEngine.readArchiveEntryBytes(de.sourceApkPath, entry, 48 * 1024 * 1024)
                        else ByteArray(0)
                    if (bytes.isEmpty()) continue
                    val part = SmaliDexEngine.searchDex(bytes, query, scopeSel, matchCase, regex, exact, perDexLimit)
                    for (h in part) {
                        allHits.add(h)
                        if (h.classDescriptor.isNotEmpty()) {
                            hitOrigins.putIfAbsent(h.classDescriptor, entry)
                        }
                        if (allHits.size >= 300) break
                    }
                    if (allHits.size >= 300) break
                }
                allHits to hitOrigins
            }
            onProgress(null)
            onTaskState(TaskVisualState.IDLE)
            _state.update { st ->
                st.copy(
                    dexEditor = st.dexEditor?.copy(
                        searchQuery = query,
                        searchScope = scopeSel,
                        searchMatchCase = matchCase,
                        searchRegex = regex,
                        searchExact = exact,
                        searchHits = hits,
                        searchHitOriginMap = originMap
                    )
                )
            }
        }
    }

    fun closeDexEditor() {
        _state.update { it.copy(dexEditor = null) }
    }

    fun updateDexStringTranslation(original: String, translated: String) {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            val next = de.stringEdits.toMutableMap()
            if (translated == original) next.remove(original) else next[original] = translated
            st.copy(dexEditor = de.copy(stringEdits = next))
        }
    }

    fun toggleDexTranslationMode() {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            st.copy(dexEditor = de.copy(translationMode = !de.translationMode))
        }
    }

    fun toggleDexAutoSign() {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            st.copy(dexEditor = de.copy(autoSignOnSave = !de.autoSignOnSave))
        }
    }

    fun updateDexSignSettings(scheme: ApkSignerEngine.SignScheme, keyProfileId: String) {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            st.copy(dexEditor = de.copy(signScheme = scheme, selectedKeyProfileId = keyProfileId))
        }
    }

    fun getDexKeyProfiles(): List<ApkSignerEngine.KeyProfile> {
        val ksDir = WorkspaceStorageEngine.getSubfolder(getPrefs().customWorkspaceDir, "keystore").absolutePath
        return ApkSignerEngine.listKeyProfiles(ksDir)
    }

    fun reloadDexStrings() {
        val de = _state.value.dexEditor ?: return
        scope.launch {
            val refreshed = withContext(Dispatchers.IO) { SmaliDexEngine.loadDexModel(de.dexBytes) }
            if (refreshed.valid) {
                _state.update { st ->
                    st.copy(dexEditor = st.dexEditor?.copy(modelInfo = refreshed))
                }
            }
        }
    }

    fun quickReplaceDexString(find: String, replace: String, matchCase: Boolean) {
        val de = _state.value.dexEditor ?: return
        if (find.isEmpty()) return
        val strings = de.modelInfo?.strings.orEmpty()
        val edits = de.stringEdits.toMutableMap()
        var matched = 0
        for (s in strings) {
            val hit = if (matchCase) s.contains(find) else s.contains(find, ignoreCase = true)
            if (hit) {
                val updated = if (matchCase) {
                    s.replace(find, replace)
                } else {
                    s.replace(Regex(Regex.escape(find), RegexOption.IGNORE_CASE), Regex.escapeReplacement(replace))
                }
                if (updated != s) {
                    edits[s] = updated
                    matched++
                }
            }
        }
        _state.update { st ->
            val cur = st.dexEditor ?: return@update st
            st.copy(dexEditor = cur.copy(stringEdits = edits, translationMode = true))
        }
        onPopup(
            GlassPopupState(
                title = "DEX String Replace",
                message = if (matched > 0) "Queued $matched string replacement(s). Tap 'Apply changes' or 'SAVE AND EXIT'." else "No matching strings found for \"$find\".",
                taskState = if (matched > 0) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            )
        )
    }

    fun applyDexStringTranslations() {
        val de = _state.value.dexEditor ?: return
        if (de.stringEdits.isEmpty()) return
        val prefs = getPrefs()
        val tempDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Temp")
        val pendingEdits = de.stringEdits.toMap()

        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Applying Strings", "Rewriting ${pendingEdits.size} string(s) in ${de.activeDexEntry}..."))
            val rewrite = withContext(Dispatchers.IO) {
                SmaliDexEngine.bulkReplaceDexStrings(
                    de.dexBytes,
                    pendingEdits,
                    SmaliDexEngine.apiLevelForDexVersion(de.dexVersionTarget),
                    tempDir
                )
            }
            if (!rewrite.success) {
                onProgress(null)
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("DEX String Apply Failed", rewrite.message, TaskVisualState.WARNING_FAIL))
                return@launch
            }
            var bakPath = de.lastBackupPath
            val saveRes = withContext(Dispatchers.IO) {
                if (de.sourceApkPath != null) {
                    if (prefs.createBakBackup) {
                        WorkspaceStorageEngine.createBackupFile(File(de.sourceApkPath))
                        bakPath = de.sourceApkPath + ".bak"
                    }
                    AxmlEditorEngine.patchEntryInApkWithRollback(de.sourceApkPath, de.activeDexEntry, rewrite.dexBytes, prefs.createBakBackup)
                } else if (de.standaloneDexPath != null) {
                    WorkspaceStorageEngine.createBackupFile(File(de.standaloneDexPath))
                    bakPath = de.standaloneDexPath + ".bak"
                    File(de.standaloneDexPath).writeBytes(rewrite.dexBytes)
                    WorkspaceStorageEngine.OperationResult(true, de.standaloneDexPath, rewrite.message, 1, rewrite.dexBytes.size.toLong())
                } else WorkspaceStorageEngine.OperationResult(false, "", "No DEX destination", 0, 0L)
            }
            val refreshed = withContext(Dispatchers.IO) { SmaliDexEngine.loadDexModel(rewrite.dexBytes) }
            onProgress(null)
            val vState = if (saveRes.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vState)
            if (saveRes.success) {
                val highlighted = (de.modifiedStrings + pendingEdits.values).toSet()
                val totalCount = de.totalReplacedCount + pendingEdits.size
                _state.update { st ->
                    val cur = st.dexEditor ?: return@update st
                    val nextBytesMap = cur.dexBytesByEntry.toMutableMap().apply { put(cur.activeDexEntry, rewrite.dexBytes) }
                    val nextModelsMap = cur.dexModelsByEntry.toMutableMap().apply { put(cur.activeDexEntry, refreshed) }
                    val merged = rebuildMergedFromMaps(
                        cur.selectedDexEntries.toList().sortedBy { dexSortKey(it) },
                        nextBytesMap,
                        nextModelsMap
                    )
                    st.copy(
                        dexEditor = cur.copy(
                            dexBytes = rewrite.dexBytes,
                            modelInfo = refreshed,
                            stringEdits = emptyMap(),
                            modifiedStrings = highlighted,
                            totalReplacedCount = totalCount,
                            lastBackupPath = bakPath,
                            dexBytesByEntry = merged.bytesByEntry,
                            dexModelsByEntry = merged.modelsByEntry,
                            classOriginMap = merged.classOriginMap,
                            mergedClasses = merged.mergedClasses,
                            mergedStrings = merged.mergedStrings,
                            totalMethodCount = merged.totalMethods,
                            totalStringCount = merged.totalStrings
                        )
                    )
                }
                onPopup(
                    GlassPopupState(
                        title = "Applied DEX Strings",
                        message = "Total replaced $totalCount times across class pool • Verified DEX header & checksum ✓",
                        taskState = TaskVisualState.SUCCESS,
                        details = listOfNotNull(
                            if (bakPath.isNotEmpty()) "Backup: $bakPath" else null,
                            "Methods: ${refreshed.methodCount} / ${SmaliDexEngine.DEX_METHOD_LIMIT}",
                            "Strings: ${refreshed.stringCount}"
                        )
                    )
                )
            } else {
                onPopup(GlassPopupState("DEX Save Failed", saveRes.message, TaskVisualState.WARNING_FAIL))
            }
        }
    }

    fun saveAndExitDexEditor() {
        val de = _state.value.dexEditor ?: return
        val prefs = getPrefs()
        val startMs = System.currentTimeMillis()
        val tempDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Temp")

        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Saving DEX", "Compiling & validating ${de.activeDexEntry}..."))
            val outcome = withContext(Dispatchers.IO) {
                var currentBytes = de.dexBytes
                var replacedHere = 0
                var errorReason = ""

                val activeTab = de.openSmaliTabs.getOrNull(de.activeSmaliIndex)
                if (activeTab != null && activeTab.syntaxCheck.valid) {
                    val opts = SmaliDexEngine.CompilationOpts(
                        SmaliDexEngine.apiLevelForDexVersion(de.dexVersionTarget),
                        de.stripSource, de.stripLine, de.stripParam, de.stripPrologue, de.stripLocal
                    )
                    val smaliRes = SmaliDexEngine.compileSmaliIntoDex(currentBytes, activeTab.classDescriptor, activeTab.smaliContent, opts, tempDir)
                    if (!smaliRes.success) {
                        errorReason = "Smali compile error: ${smaliRes.message}"
                    } else {
                        currentBytes = smaliRes.dexBytes
                    }
                }

                if (errorReason.isEmpty() && de.stringEdits.isNotEmpty()) {
                    val strRes = SmaliDexEngine.bulkReplaceDexStrings(
                        currentBytes,
                        de.stringEdits,
                        SmaliDexEngine.apiLevelForDexVersion(de.dexVersionTarget),
                        tempDir
                    )
                    if (!strRes.success) {
                        errorReason = "String rewrite error: ${strRes.message}"
                    } else {
                        currentBytes = strRes.dexBytes
                        replacedHere = de.stringEdits.size
                    }
                }

                val checkModel = if (errorReason.isEmpty()) SmaliDexEngine.loadDexModel(currentBytes) else null
                if (errorReason.isEmpty() && (currentBytes.isEmpty() || checkModel?.valid != true)) {
                    errorReason = "DEX integrity failed: ${checkModel?.errorMessage ?: "empty DEX"}"
                }

                Triple(currentBytes, replacedHere, errorReason)
            }

            val (compiledBytes, replacedHere, errorReason) = outcome
            if (errorReason.isNotEmpty()) {
                onProgress(null)
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("DEX Compile Failed", errorReason, TaskVisualState.WARNING_FAIL))
                return@launch
            }

            val totalReplaced = de.totalReplacedCount + replacedHere
            val classCount = de.effectiveClasses.size

            // If DEX belongs to an APK -> return to Virtual APK view & prompt "File classesX.dex has been modified. Do you want to update it?"
            if (de.sourceApkPath != null) {
                onProgress(null)
                onTaskState(TaskVisualState.IDLE)
                _state.update { st ->
                    st.copy(
                        dexEditor = null,
                        pendingDexApkUpdate = PendingDexApkUpdate(
                            apkPath = de.sourceApkPath,
                            dexEntry = de.activeDexEntry,
                            dexBytes = compiledBytes,
                            autoSign = de.autoSignOnSave,
                            signScheme = de.signScheme,
                            selectedKeyProfileId = de.selectedKeyProfileId,
                            totalReplaced = totalReplaced,
                            affectedClassCount = classCount
                        )
                    )
                }
                return@launch
            }

            // Standalone DEX -> write .bak into Projects/Temp and save atomically
            val targetPath = de.standaloneDexPath.orEmpty()
            val projTempDir = File(WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Projects"), "Temp")
            if (!projTempDir.exists()) projTempDir.mkdirs()

            val report = withContext(Dispatchers.IO) {
                val targetFile = File(targetPath)
                var bakPath = ""
                if (targetFile.exists()) {
                    val bakFile = File(projTempDir, targetFile.name + ".bak")
                    targetFile.copyTo(bakFile, overwrite = true)
                    bakPath = bakFile.absolutePath
                }
                val part = File(targetFile.parentFile, targetFile.name + ".part")
                part.writeBytes(compiledBytes)
                val okWrite = if (part.length() == compiledBytes.size.toLong()) {
                    if (targetFile.exists()) targetFile.delete()
                    part.renameTo(targetFile)
                } else {
                    part.delete()
                    false
                }
                val elapsed = System.currentTimeMillis() - startMs
                AtomicBuildPipeline.PipelineDiagnosticReport(
                    okWrite,
                    "DEX Save & Exit (${de.activeDexEntry})",
                    targetPath,
                    if (okWrite) AtomicBuildPipeline.PipelineStage.COMPLETE else AtomicBuildPipeline.PipelineStage.ROLLED_BACK,
                    targetFile.exists(),
                    if (targetFile.exists()) targetFile.length() else 0L,
                    de.dexBytes.size.toLong(),
                    okWrite,
                    1,
                    okWrite,
                    "",
                    0L,
                    0,
                    0,
                    1,
                    okWrite,
                    "N/A (Standalone DEX)",
                    "Standalone DEX",
                    okWrite,
                    if (bakPath.isNotEmpty()) "Backup: $bakPath" else "No backup",
                    if (okWrite) "" else "Atomic rename failed",
                    emptyList(),
                    listOf("Total replaced $totalReplaced times in $classCount classes.", if (bakPath.isNotEmpty()) "Backup: $bakPath" else ""),
                    elapsed
                )
            }
            onTaskState(if (report.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL)
            if (report.success) _state.update { it.copy(dexEditor = null) }
            onShowScanReport(report)
            onRefreshPanes()
        }
    }

    fun togglePendingDexAutoSign() {
        _state.update { st ->
            st.copy(pendingDexApkUpdate = st.pendingDexApkUpdate?.let { it.copy(autoSign = !it.autoSign) })
        }
    }

    fun updatePendingDexSignSettings(scheme: ApkSignerEngine.SignScheme, keyProfileId: String) {
        _state.update { st ->
            st.copy(
                pendingDexApkUpdate = st.pendingDexApkUpdate?.let {
                    it.copy(signScheme = scheme, selectedKeyProfileId = keyProfileId)
                }
            )
        }
    }

    fun dismissPendingDexApkUpdate() {
        _state.update { it.copy(pendingDexApkUpdate = null) }
    }

    fun confirmPendingDexApkUpdate() {
        val pending = _state.value.pendingDexApkUpdate ?: return
        _state.update { it.copy(pendingDexApkUpdate = null) }
        val prefs = getPrefs()
        val startMs = System.currentTimeMillis()
        val projTempDir = File(WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Projects"), "Temp")
        val tempDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Temp")
        val ksDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "keystore").absolutePath

        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val report = withContext(Dispatchers.IO) {
                if (!projTempDir.exists()) projTempDir.mkdirs()
                val apkFile = File(pending.apkPath)
                var bakPath = ""
                var errorReason = ""
                if (apkFile.exists()) {
                    val bakFile = File(projTempDir, apkFile.name + ".bak")
                    apkFile.copyTo(bakFile, overwrite = true)
                    bakPath = bakFile.absolutePath
                }

                val patchRes = AxmlEditorEngine.patchEntryInApkWithRollback(pending.apkPath, pending.dexEntry, pending.dexBytes, true)
                if (!patchRes.success) errorReason = patchRes.message

                var signedNote = "AUTO SIGN OFF (Unsigned)"
                if (errorReason.isEmpty() && pending.autoSign) {
                    val signedTmp = File(tempDir, "dex_upd_${System.currentTimeMillis()}.apk")
                    if (!tempDir.exists()) tempDir.mkdirs()
                    val signRes = ApkSignerEngine.signApk(
                        pending.apkPath,
                        signedTmp.absolutePath,
                        ksDir,
                        pending.signScheme,
                        pending.selectedKeyProfileId
                    )
                    if (!signRes.success || !signedTmp.exists() || signedTmp.length() == 0L) {
                        errorReason = "AUTO SIGN failed: ${signRes.message}"
                    } else {
                        if (apkFile.exists()) apkFile.delete()
                        if (!signedTmp.renameTo(apkFile)) {
                            WorkspaceStorageEngine.copyFileOrDirectory(signedTmp.absolutePath, apkFile.parentFile?.absolutePath ?: ksDir, false, false)
                            signedTmp.delete()
                        }
                        signedNote = "Signed (${signRes.schemeLabel} / ${signRes.keyProfileName})"
                    }
                }

                val logsList = listOf(
                    "Updated ${pending.dexEntry} inside ${apkFile.name}",
                    "Total replaced ${pending.totalReplaced} times in ${pending.affectedClassCount} classes.",
                    if (bakPath.isNotEmpty()) "Backup in Projects/Temp: $bakPath" else "Backup: none",
                    signedNote
                )
                val scanned = AtomicBuildPipeline.scanApk(
                    "Update ${pending.dexEntry} in APK",
                    apkFile,
                    apkFile.length(),
                    if (errorReason.isEmpty()) AtomicBuildPipeline.PipelineStage.COMPLETE else AtomicBuildPipeline.PipelineStage.ROLLED_BACK,
                    if (bakPath.isNotEmpty()) "Backup preserved: $bakPath" else "No rollback needed",
                    logsList,
                    System.currentTimeMillis() - startMs
                )
                if (errorReason.isNotEmpty() || (pending.autoSign && !scanned.sigVerified)) {
                    AtomicBuildPipeline.PipelineDiagnosticReport(
                        false, scanned.operationTitle, scanned.targetPath,
                        AtomicBuildPipeline.PipelineStage.ROLLED_BACK,
                        scanned.fileExists, scanned.fileSizeBytes, scanned.originalSizeBytes,
                        scanned.zipValid, scanned.totalEntries, scanned.axmlValid,
                        scanned.packageName, scanned.versionCode, scanned.minSdk, scanned.targetSdk,
                        scanned.dexCount, scanned.dexValid, scanned.arscStatus,
                        scanned.signatureSummary, scanned.sigVerified, scanned.rollbackStatus,
                        errorReason.ifEmpty { "Signature verification failed after AUTO SIGN" },
                        scanned.detectedLimitations, scanned.consoleLogs, scanned.elapsedMs
                    )
                } else scanned
            }

            onTaskState(if (report.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL)
            if (report.success) {
                _state.update { st ->
                    val lv = st.leftVirtualApk
                    val rv = st.rightVirtualApk
                    val v = st.virtualApk
                    st.copy(
                        virtualApk = if (v != null && v.apkPath == pending.apkPath) v.copy(updatedDexEntries = v.updatedDexEntries + pending.dexEntry) else v,
                        leftVirtualApk = if (lv != null && lv.apkPath == pending.apkPath) lv.copy(updatedDexEntries = lv.updatedDexEntries + pending.dexEntry) else lv,
                        rightVirtualApk = if (rv != null && rv.apkPath == pending.apkPath) rv.copy(updatedDexEntries = rv.updatedDexEntries + pending.dexEntry) else rv
                    )
                }
            }
            onShowScanReport(report)
            onRefreshPanes()
            workspaceRepo.logOperation(
                "DEX_APK_UPDATE",
                pending.dexEntry,
                pending.apkPath,
                if (report.success) "SUCCESS" else "WARNING_FAIL",
                if (report.success) "Total replaced ${pending.totalReplaced} times in ${pending.affectedClassCount} classes." else report.rootCause
            )
        }
    }

    // ---- ARSC Editor ----

    fun promptArscOpenWith(apkPath: String?, standaloneArscPath: String?) {
        _state.update { it.copy(pendingArscOpenTarget = apkPath to standaloneArscPath) }
    }

    fun dismissArscPrompt() {
        _state.update { it.copy(pendingArscOpenTarget = null) }
    }

    fun openArscEditorDirect(apkPath: String, translationMode: Boolean) {
        _state.update { it.copy(pendingArscOpenTarget = apkPath to null) }
        openArscEditor(translationMode)
    }

    fun openArscEditor(translationMode: Boolean) {
        val target = _state.value.pendingArscOpenTarget ?: return
        _state.update { it.copy(pendingArscOpenTarget = null) }
        val (apkPath, standalonePath) = target
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val bytes = withContext(Dispatchers.IO) {
                if (apkPath != null) ZipArchiveEngine.readArchiveEntryBytes(apkPath, "resources.arsc", 32 * 1024 * 1024)
                else if (standalonePath != null) WorkspaceStorageEngine.readFileBytes(standalonePath, 32 * 1024 * 1024)
                else ByteArray(0)
            }
            val doc = withContext(Dispatchers.IO) { ArscEditorEngine.decode(bytes) }
            if (!doc.valid) {
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("ARSC Error", doc.errorMessage, TaskVisualState.WARNING_FAIL))
                return@launch
            }
            onTaskState(TaskVisualState.IDLE)
            _state.update {
                it.copy(
                    arscEditor = ArscEditorState(
                        sourceApkPath = apkPath,
                        standaloneArscPath = standalonePath,
                        arscBytes = bytes,
                        document = doc,
                        translationMode = translationMode
                    )
                )
            }
        }
    }

    fun updateArscFilters(type: String? = null, valueQuery: String? = null, idQuery: String? = null) {
        _state.update { st ->
            val ae = st.arscEditor ?: return@update st
            st.copy(
                arscEditor = ae.copy(
                    selectedTypeFilter = type ?: ae.selectedTypeFilter,
                    valueSearchQuery = valueQuery ?: ae.valueSearchQuery,
                    idSearchQuery = idQuery ?: ae.idSearchQuery
                )
            )
        }
    }

    fun editArscStringValue(poolIndex: Int, newValue: String) {
        _state.update { st ->
            val ae = st.arscEditor ?: return@update st
            val next = ae.editedStringsByIndex.toMutableMap().apply { put(poolIndex, newValue) }
            st.copy(arscEditor = ae.copy(editedStringsByIndex = next))
        }
    }

    fun saveArscEdits() {
        val ae = _state.value.arscEditor ?: return
        if (ae.editedStringsByIndex.isEmpty()) return
        val prefs = getPrefs()
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val rewrite = withContext(Dispatchers.IO) {
                ArscEditorEngine.rewriteGlobalStrings(ae.arscBytes, ae.editedStringsByIndex)
            }
            if (!rewrite.success) {
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("ARSC Save Failed", rewrite.message, TaskVisualState.WARNING_FAIL))
                return@launch
            }
            val saveRes = withContext(Dispatchers.IO) {
                if (ae.sourceApkPath != null) {
                    AxmlEditorEngine.patchEntryInApkWithRollback(ae.sourceApkPath, "resources.arsc", rewrite.arscBytes, prefs.createBakBackup)
                } else if (ae.standaloneArscPath != null) {
                    WorkspaceStorageEngine.createBackupFile(File(ae.standaloneArscPath))
                    File(ae.standaloneArscPath).writeBytes(rewrite.arscBytes)
                    WorkspaceStorageEngine.OperationResult(true, ae.standaloneArscPath, rewrite.message, 1, rewrite.arscBytes.size.toLong())
                } else WorkspaceStorageEngine.OperationResult(false, "", "No ARSC destination", 0, 0L)
            }
            val refreshedDoc = withContext(Dispatchers.IO) { ArscEditorEngine.decode(rewrite.arscBytes) }
            val vState = if (saveRes.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vState)
            if (saveRes.success) {
                _state.update {
                    it.copy(arscEditor = ae.copy(arscBytes = rewrite.arscBytes, document = refreshedDoc, editedStringsByIndex = emptyMap()))
                }
            }
            onPopup(GlassPopupState("ARSC Save", saveRes.message, vState))
        }
    }

    fun toggleArscTranslationMode() {
        _state.update { st ->
            val ae = st.arscEditor ?: return@update st
            st.copy(arscEditor = ae.copy(translationMode = !ae.translationMode))
        }
    }

    fun addArscPoolString(newValue: String) {
        val ae = _state.value.arscEditor ?: return
        if (newValue.isBlank()) return
        val prefs = getPrefs()
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val appendRes = withContext(Dispatchers.IO) {
                ArscEditorEngine.appendPoolString(ae.arscBytes, newValue)
            }
            if (!appendRes.success) {
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("ARSC Add Failed", appendRes.message, TaskVisualState.WARNING_FAIL))
                return@launch
            }
            val saveRes = withContext(Dispatchers.IO) {
                if (ae.sourceApkPath != null) {
                    AxmlEditorEngine.patchEntryInApkWithRollback(ae.sourceApkPath, "resources.arsc", appendRes.arscBytes, prefs.createBakBackup)
                } else if (ae.standaloneArscPath != null) {
                    WorkspaceStorageEngine.createBackupFile(File(ae.standaloneArscPath))
                    File(ae.standaloneArscPath).writeBytes(appendRes.arscBytes)
                    WorkspaceStorageEngine.OperationResult(true, ae.standaloneArscPath, appendRes.message, 1, appendRes.arscBytes.size.toLong())
                } else WorkspaceStorageEngine.OperationResult(false, "", "No ARSC destination", 0, 0L)
            }
            val refreshedDoc = withContext(Dispatchers.IO) { ArscEditorEngine.decode(appendRes.arscBytes) }
            val vState = if (saveRes.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vState)
            if (saveRes.success) {
                _state.update { it.copy(arscEditor = ae.copy(arscBytes = appendRes.arscBytes, document = refreshedDoc)) }
            }
            onPopup(GlassPopupState("ARSC Pool String Added", saveRes.message, vState))
        }
    }

    fun closeArscEditor() {
        _state.update { it.copy(arscEditor = null) }
    }

    // ---- HTML Web Functions & Offline Preview ----

    fun promptHtmlFunctions(filePath: String) {
        _state.update { it.copy(pendingHtmlFile = filePath) }
    }

    fun dismissHtmlPrompt() {
        _state.update { it.copy(pendingHtmlFile = null) }
    }

    fun openHtmlOfflinePreview(filePath: String) {
        _state.update { it.copy(pendingHtmlFile = null) }
        UiAnalysisEngine.record("Preview", "Opened web/markdown preview: ${File(filePath).name}")
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching { WorkspaceStorageEngine.readTextFile(filePath, 2 * 1024 * 1024) }
                    .getOrDefault("<h3>Unable to load file</h3>")
            }
            val rootDir = File(filePath).parent ?: "/"
            _state.update { it.copy(htmlPreview = HtmlPreviewState(filePath, rootDir, content)) }
        }
    }

    fun closeHtmlPreview() {
        _state.update { it.copy(htmlPreview = null) }
    }

    fun extractTarArchive(tarPath: String) {
        scope.launch {
            val file = File(tarPath)
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Opening TAR", "Extracting ${file.name} (multi-part supported)..."))
            val res = withContext(Dispatchers.IO) {
                val baseName = file.name
                    .replace(Regex("\\.tar\\.(part[a-z]{2,4}|\\d{3,4})$", RegexOption.IGNORE_CASE), "")
                    .removeSuffix(".tar")
                    .ifBlank { "tar_extracted" }
                val destDir = File(file.parentFile ?: file, "${baseName}_extracted")
                val entriesCount = runCatching { TarArchiveEngine.listEntries(file).size }.getOrDefault(0)
                val ex = TarArchiveEngine.extractTo(file, destDir)
                Triple(ex, destDir.absolutePath, entriesCount)
            }
            onProgress(null)
            val (ex, outPath, entriesCount) = res
            val vs = if (ex.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vs)
            UiAnalysisEngine.record("TAR", "${file.name} -> ${ex.message} (7z ref v${TarArchiveEngine.SEVEN_ZIP_VERSION})")
            onPopup(
                GlassPopupState(
                    title = if (ex.success) "TAR Extracted" else "TAR Extraction Failed",
                    message = "${ex.message}\nParts: ${ex.partCount} • Entries: $entriesCount\nOutput: $outPath",
                    taskState = vs
                )
            )
            onRefreshPanes()
        }
    }

    // ---- Unified Search + Match List + Bulk Replace All ----

    fun openBulkReplace(target: BulkReplaceTarget) {
        _state.update { it.copy(bulkReplace = BulkReplaceState(target = target)) }
    }

    fun closeBulkReplace() {
        _state.update { it.copy(bulkReplace = null) }
    }

    fun computeBulkMatches(findQuery: String, replaceWith: String, matchCase: Boolean, useRegex: Boolean) {
        val br = _state.value.bulkReplace ?: return
        if (findQuery.isEmpty()) {
            _state.update { it.copy(bulkReplace = br.copy(findQuery = findQuery, replaceWith = replaceWith, matches = emptyList())) }
            return
        }
        val regex = runCatching {
            if (useRegex) Pattern.compile(findQuery, if (matchCase) 0 else Pattern.CASE_INSENSITIVE)
            else Pattern.compile(Pattern.quote(findQuery), if (matchCase) 0 else Pattern.CASE_INSENSITIVE)
        }.getOrNull() ?: return

        val matches = mutableListOf<BulkMatchItem>()
        when (br.target) {
            BulkReplaceTarget.TEXT_BUFFER -> {
                val st = _state.value
                val buf = st.openBuffers.getOrNull(st.activeBufferIndex)
                if (buf != null) {
                    val lines = buf.content.split('\n')
                    lines.forEachIndexed { idx, line ->
                        if (regex.matcher(line).find() && matches.size < 250) {
                            val after = regex.matcher(line).replaceAll(replaceWith)
                            matches.add(BulkMatchItem("ln_$idx", "Line ${idx + 1}", line.trim(), after.trim()))
                        }
                    }
                }
            }
            BulkReplaceTarget.DEX_STRINGS -> {
                val strings = _state.value.dexEditor?.modelInfo?.strings.orEmpty()
                strings.forEachIndexed { idx, s ->
                    if (regex.matcher(s).find() && matches.size < 250) {
                        val after = regex.matcher(s).replaceAll(replaceWith)
                        matches.add(BulkMatchItem("dex_$idx", "DEX String #$idx", s, after, idx))
                    }
                }
            }
            BulkReplaceTarget.ARSC_STRINGS -> {
                val strings = _state.value.arscEditor?.document?.globalStrings.orEmpty()
                strings.forEachIndexed { idx, s ->
                    if (regex.matcher(s).find() && matches.size < 250) {
                        val after = regex.matcher(s).replaceAll(replaceWith)
                        matches.add(BulkMatchItem("arsc_$idx", "ARSC Pool #$idx", s, after, idx))
                    }
                }
            }
        }
        _state.update {
            it.copy(
                bulkReplace = br.copy(
                    findQuery = findQuery,
                    replaceWith = replaceWith,
                    matchCase = matchCase,
                    useRegex = useRegex,
                    matches = matches,
                    statusNote = "${matches.size} match(es) previewed"
                )
            )
        }
    }

    fun toggleBulkMatchItem(id: String) {
        _state.update { st ->
            val br = st.bulkReplace ?: return@update st
            val next = br.matches.map { if (it.id == id) it.copy(selected = !it.selected) else it }
            st.copy(bulkReplace = br.copy(matches = next))
        }
    }

    fun setAllBulkMatchesSelected(selected: Boolean) {
        _state.update { st ->
            val br = st.bulkReplace ?: return@update st
            st.copy(bulkReplace = br.copy(matches = br.matches.map { it.copy(selected = selected) }))
        }
    }

    fun applyBulkReplaceAll() {
        val br = _state.value.bulkReplace ?: return
        val selected = br.matches.filter { it.selected }
        if (selected.isEmpty()) return
        val prefs = getPrefs()

        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            when (br.target) {
                BulkReplaceTarget.TEXT_BUFFER -> {
                    val st = _state.value
                    val buf = st.openBuffers.getOrNull(st.activeBufferIndex) ?: return@launch
                    val regex = if (br.useRegex) {
                        Pattern.compile(br.findQuery, if (br.matchCase) 0 else Pattern.CASE_INSENSITIVE)
                    } else {
                        Pattern.compile(Pattern.quote(br.findQuery), if (br.matchCase) 0 else Pattern.CASE_INSENSITIVE)
                    }
                    val selectedLineNums = selected.mapNotNull { it.id.removePrefix("ln_").toIntOrNull() }.toSet()
                    val lines = buf.content.split('\n').mapIndexed { idx, line ->
                        if (idx in selectedLineNums) regex.matcher(line).replaceAll(br.replaceWith) else line
                    }
                    val newText = lines.joinToString("\n")
                    // Create .bak snapshot if disk file exists
                    if (buf.filePath != null) {
                        withContext(Dispatchers.IO) { WorkspaceStorageEngine.createBackupFile(File(buf.filePath)) }
                    }
                    updateActiveBufferContent(newText, 0)
                    onTaskState(TaskVisualState.SUCCESS)
                    _state.update { it.copy(bulkReplace = null) }
                    onPopup(GlassPopupState("Bulk Replace Complete", "Updated ${selected.size} line(s) with .bak snapshot", TaskVisualState.SUCCESS))
                }

                BulkReplaceTarget.DEX_STRINGS -> {
                    val de = _state.value.dexEditor ?: return@launch
                    val tempDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Temp")
                    val repMap = selected.associate { it.before to it.after }
                    val rewrite = withContext(Dispatchers.IO) {
                        SmaliDexEngine.bulkReplaceDexStrings(
                            de.dexBytes,
                            repMap,
                            SmaliDexEngine.apiLevelForDexVersion(de.dexVersionTarget),
                            tempDir
                        )
                    }
                    if (!rewrite.success) {
                        onTaskState(TaskVisualState.WARNING_FAIL)
                        onPopup(GlassPopupState("DEX Replace Failed", rewrite.message, TaskVisualState.WARNING_FAIL))
                        return@launch
                    }
                    val saveRes = withContext(Dispatchers.IO) {
                        if (de.sourceApkPath != null) {
                            AxmlEditorEngine.patchEntryInApkWithRollback(de.sourceApkPath, de.activeDexEntry, rewrite.dexBytes, true)
                        } else if (de.standaloneDexPath != null) {
                            WorkspaceStorageEngine.createBackupFile(File(de.standaloneDexPath))
                            File(de.standaloneDexPath).writeBytes(rewrite.dexBytes)
                            WorkspaceStorageEngine.OperationResult(true, de.standaloneDexPath, rewrite.message, 1, rewrite.dexBytes.size.toLong())
                        } else WorkspaceStorageEngine.OperationResult(false, "", "No target", 0, 0L)
                    }
                    val refreshed = withContext(Dispatchers.IO) { SmaliDexEngine.loadDexModel(rewrite.dexBytes) }
                    val vState = if (saveRes.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
                    onTaskState(vState)
                    if (saveRes.success) {
                        _state.update { it.copy(dexEditor = de.copy(dexBytes = rewrite.dexBytes, modelInfo = refreshed), bulkReplace = null) }
                    }
                    onPopup(GlassPopupState("DEX Bulk Replace", saveRes.message, vState))
                }

                BulkReplaceTarget.ARSC_STRINGS -> {
                    val ae = _state.value.arscEditor ?: return@launch
                    val repMap = selected.filter { it.stringPoolIndex >= 0 }.associate { it.stringPoolIndex to it.after }
                    val rewrite = withContext(Dispatchers.IO) { ArscEditorEngine.rewriteGlobalStrings(ae.arscBytes, repMap) }
                    if (!rewrite.success) {
                        onTaskState(TaskVisualState.WARNING_FAIL)
                        onPopup(GlassPopupState("ARSC Replace Failed", rewrite.message, TaskVisualState.WARNING_FAIL))
                        return@launch
                    }
                    val saveRes = withContext(Dispatchers.IO) {
                        if (ae.sourceApkPath != null) {
                            AxmlEditorEngine.patchEntryInApkWithRollback(ae.sourceApkPath, "resources.arsc", rewrite.arscBytes, true)
                        } else if (ae.standaloneArscPath != null) {
                            WorkspaceStorageEngine.createBackupFile(File(ae.standaloneArscPath))
                            File(ae.standaloneArscPath).writeBytes(rewrite.arscBytes)
                            WorkspaceStorageEngine.OperationResult(true, ae.standaloneArscPath, rewrite.message, 1, rewrite.arscBytes.size.toLong())
                        } else WorkspaceStorageEngine.OperationResult(false, "", "No target", 0, 0L)
                    }
                    val refreshed = withContext(Dispatchers.IO) { ArscEditorEngine.decode(rewrite.arscBytes) }
                    val vState = if (saveRes.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
                    onTaskState(vState)
                    if (saveRes.success) {
                        _state.update { it.copy(arscEditor = ae.copy(arscBytes = rewrite.arscBytes, document = refreshed), bulkReplace = null) }
                    }
                    onPopup(GlassPopupState("ARSC Bulk Replace", saveRes.message, vState))
                }
            }
        }
    }

    // ---- MT Manager APK Tap Info / Function / Sign / Add-to-Archive / XML Open-With ----

    fun showApkQuickInfo(apkPath: String) {
        scope.launch {
            val fileName = File(apkPath).name
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Inspecting APK", "Reading metadata for $fileName..."))
            val info = withContext(Dispatchers.IO) {
                val f = File(apkPath)
                if (!f.exists() || !f.isFile) return@withContext null
                val pm = app.packageManager
                @Suppress("DEPRECATION")
                val pkgInfo = runCatching { pm.getPackageArchiveInfo(apkPath, 0) }.getOrNull()
                val appInfo = pkgInfo?.applicationInfo?.apply {
                    sourceDir = apkPath
                    publicSourceDir = apkPath
                }
                val appLabel = runCatching { appInfo?.loadLabel(pm)?.toString() }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: f.nameWithoutExtension
                val sig = ApkSignerEngine.inspectSignature(apkPath)
                val manifestBytes = runCatching {
                    ZipArchiveEngine.readArchiveEntryBytes(apkPath, "AndroidManifest.xml", 4 * 1024 * 1024)
                }.getOrNull()
                val parsedManifest = manifestBytes?.let { AxmlParser.parse(it) }

                val pkgName = pkgInfo?.packageName ?: parsedManifest?.packageName.orEmpty()
                val verName = pkgInfo?.versionName ?: parsedManifest?.versionName.orEmpty()
                val verCode = if (pkgInfo != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode
                    else @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
                } else parsedManifest?.versionCode ?: 0L

                val targetSdk = appInfo?.targetSdkVersion ?: parsedManifest?.targetSdk ?: 0
                val minSdk = appInfo?.minSdkVersion ?: parsedManifest?.minSdk ?: 0

                val flags = appInfo?.flags ?: 0
                val protList = mutableListOf<String>()
                if ((flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) protList.add("Debuggable")
                if ((flags and ApplicationInfo.FLAG_TEST_ONLY) != 0) protList.add("TestOnly")
                val protection = if (protList.isEmpty()) "No Detected" else protList.joinToString(" • ")

                var isInstalled = false
                var installedVer = ""
                var dataDir1 = ""
                var dataDir2 = ""
                var installedPath = ""
                var firstInstall = 0L
                var lastUpdate = 0L
                var uid = 0
                if (pkgName.isNotEmpty()) {
                    val inst = runCatching { pm.getPackageInfo(pkgName, 0) }.getOrNull()
                    if (inst != null) {
                        isInstalled = true
                        val instCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) inst.longVersionCode
                        else @Suppress("DEPRECATION") inst.versionCode.toLong()
                        installedVer = "${inst.versionName ?: ""} ($instCode)"
                        dataDir1 = inst.applicationInfo?.dataDir.orEmpty()
                        dataDir2 = "/storage/emulated/0/Android/data/$pkgName"
                        installedPath = inst.applicationInfo?.sourceDir.orEmpty()
                        firstInstall = inst.firstInstallTime
                        lastUpdate = inst.lastUpdateTime
                        uid = inst.applicationInfo?.uid ?: 0
                    }
                }

                val sigShort = when {
                    sig.hasV1 && sig.hasV2 && sig.hasV3 -> "V1 + V2 + V3"
                    sig.hasV1 && sig.hasV2 -> "V1 + V2"
                    sig.hasV1 && sig.hasV3 -> "V1 + V3"
                    sig.hasV2 && sig.hasV3 -> "V2 + V3"
                    sig.hasV1 -> "V1"
                    sig.hasV2 -> "V2"
                    sig.hasV3 -> "V3"
                    else -> sig.schemeSummary
                }

                com.example.ui.screens.MtApkQuickInfo(
                    apkPath = apkPath,
                    appName = appLabel,
                    versionName = verName,
                    packageName = pkgName,
                    versionCode = verCode,
                    fileSizeBytes = f.length(),
                    lastModifiedMs = f.lastModified(),
                    signatureSummary = sigShort,
                    protectionSummary = protection,
                    targetSdk = targetSdk,
                    minSdk = minSdk,
                    isInstalled = isInstalled,
                    installedVersion = installedVer,
                    dataDir1 = dataDir1,
                    dataDir2 = dataDir2,
                    installedApkPath = installedPath,
                    firstInstallTimeMs = firstInstall,
                    lastUpdateTimeMs = lastUpdate,
                    uid = uid
                )
            }
            onTaskState(TaskVisualState.IDLE)
            if (info != null) {
                _state.update { it.copy(pendingApkQuickInfo = info) }
            } else {
                onPopup(GlassPopupState("APK Read Failed", "Could not parse APK archive: $apkPath", TaskVisualState.WARNING_FAIL))
            }
        }
    }

    fun dismissApkQuickInfo() {
        _state.update { it.copy(pendingApkQuickInfo = null) }
    }

    fun openApkFunctionMenu(apkPath: String) {
        _state.update { it.copy(pendingApkQuickInfo = null, pendingApkFunctionPath = apkPath) }
    }

    fun dismissApkFunctionMenu() {
        _state.update { it.copy(pendingApkFunctionPath = null) }
    }

    fun openMtSignDialog(apkPath: String, packageName: String = "") {
        scope.launch {
            val resolvedPkg = if (packageName.isNotEmpty()) packageName else withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = ZipArchiveEngine.readArchiveEntryBytes(apkPath, "AndroidManifest.xml", 2 * 1024 * 1024)
                    AxmlParser.parse(bytes).packageName
                }.getOrDefault("")
            }
            _state.update {
                it.copy(
                    pendingApkFunctionPath = null,
                    pendingSignDialogTarget = apkPath to resolvedPkg
                )
            }
        }
    }

    fun dismissMtSignDialog() {
        _state.update { it.copy(pendingSignDialogTarget = null) }
    }

    fun promptAddToArchive(targetArchivePath: String, sourcePaths: List<String>, targetPrefix: String = "") {
        if (sourcePaths.isEmpty()) return
        _state.update { it.copy(pendingAddArchive = Triple(targetArchivePath, sourcePaths, targetPrefix)) }
    }

    fun dismissAddArchiveDialog() {
        _state.update { it.copy(pendingAddArchive = null) }
    }

    fun executeAddToArchive(
        renameEntry: String,
        compressionLevel: Int,
        updateMode: ZipArchiveEngine.UpdateMode,
        deleteSourceAfter: Boolean,
        autoSign: Boolean
    ) {
        val req = _state.value.pendingAddArchive ?: return
        _state.update { it.copy(pendingAddArchive = null) }
        val (archivePath, sourcePaths, prefix) = req
        val prefs = getPrefs()
        val ksDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "keystore").absolutePath

        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val res = withContext(Dispatchers.IO) {
                val addRes = ZipArchiveEngine.addEntriesToArchive(
                    archivePath,
                    sourcePaths,
                    prefix,
                    renameEntry,
                    compressionLevel,
                    updateMode,
                    deleteSourceAfter,
                    prefs.createBakBackup,
                    null
                )
                if (addRes.success && autoSign && archivePath.endsWith(".apk", true)) {
                    val tmpSigned = File(archivePath + ".signed.tmp")
                    val sr = ApkSignerEngine.signApk(
                        archivePath,
                        tmpSigned.absolutePath,
                        ksDir,
                        ApkSignerEngine.SignScheme.V1_V2_V3,
                        "default"
                    )
                    if (sr.success && tmpSigned.exists()) {
                        File(archivePath).delete()
                        tmpSigned.renameTo(File(archivePath))
                        WorkspaceStorageEngine.OperationResult(true, archivePath, "${addRes.message} • ${sr.message}", addRes.itemsAffected, File(archivePath).length())
                    } else {
                        tmpSigned.delete()
                        WorkspaceStorageEngine.OperationResult(false, archivePath, "Added ok, but AUTO SIGN failed: ${sr.message}", addRes.itemsAffected, File(archivePath).length())
                    }
                } else addRes
            }
            val vState = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vState)
            onPopup(GlassPopupState("Add to Archive", res.message, vState))
            if (res.success) {
                if (_state.value.leftVirtualApk?.apkPath == archivePath) {
                    openVirtualApk(archivePath, ActivePane.LEFT)
                }
                if (_state.value.rightVirtualApk?.apkPath == archivePath) {
                    openVirtualApk(archivePath, ActivePane.RIGHT)
                }
            }
            onRefreshPanes()
        }
    }

    fun promptXmlOpenWith(apkPath: String, entryName: String) {
        _state.update { it.copy(pendingXmlOpenTarget = apkPath to entryName) }
    }

    fun dismissXmlOpenWith() {
        _state.update { it.copy(pendingXmlOpenTarget = null) }
    }

    fun executeXmlOpenWith(mode: String) {
        val target = _state.value.pendingXmlOpenTarget ?: return
        _state.update { it.copy(pendingXmlOpenTarget = null) }
        val (apkPath, entryName) = target
        val prefs = getPrefs()

        when (mode) {
            "DECOMPILE" -> openApkEntryInBufferEditor(apkPath, entryName)
            "STRING_POOL" -> {
                scope.launch {
                    onTaskState(TaskVisualState.RUNNING)
                    val text = withContext(Dispatchers.IO) {
                        runCatching {
                            val bytes = ZipArchiveEngine.readArchiveEntryBytes(apkPath, entryName, 4 * 1024 * 1024)
                            val parsed = AxmlParser.parse(bytes)
                            if (parsed.valid) {
                                val pool = Regex("\"([^\"]+)\"").findAll(parsed.xmlText)
                                    .map { it.groupValues[1] }
                                    .distinct()
                                    .toList()
                                pool.mapIndexed { i, s -> "[$i] $s" }.joinToString("\n")
                            } else {
                                "Failed to decode AXML string pool: ${parsed.errorMessage}"
                            }
                        }.getOrElse { it.message ?: "Error reading XML" }
                    }
                    onTaskState(TaskVisualState.IDLE)
                    val tab = TextBufferTab(
                        id = "xmlpool:$apkPath:$entryName",
                        title = "${File(entryName).name} (String pool)",
                        subtitle = File(apkPath).name,
                        kind = EditorKind.CODE,
                        content = text,
                        apkPath = apkPath,
                        apkEntryName = entryName,
                        editable = false
                    )
                    _state.update { st ->
                        val next = st.openBuffers + tab
                        st.copy(openBuffers = next, activeBufferIndex = next.lastIndex, isEditorVisible = true)
                    }
                }
            }
            "VIEW_IMAGE", "XML2SVG", "XML2PNG" -> {
                scope.launch {
                    onTaskState(TaskVisualState.RUNNING)
                    val decoded = withContext(Dispatchers.IO) {
                        runCatching {
                            val bytes = ZipArchiveEngine.readArchiveEntryBytes(apkPath, entryName, 2 * 1024 * 1024)
                            val parsed = AxmlParser.parse(bytes)
                            if (parsed.valid) parsed.xmlText else String(bytes, Charsets.UTF_8)
                        }.getOrNull()
                    }
                    if (decoded.isNullOrBlank()) {
                        onTaskState(TaskVisualState.WARNING_FAIL)
                        onPopup(GlassPopupState("XML Read Failed", "Could not decode $entryName", TaskVisualState.WARNING_FAIL))
                        return@launch
                    }
                    when (mode) {
                        "VIEW_IMAGE" -> {
                            val bmp = withContext(Dispatchers.IO) {
                                com.example.core.VectorDrawableTool.renderVectorToBitmap(decoded, 512)
                            }
                            onTaskState(if (bmp != null) TaskVisualState.IDLE else TaskVisualState.WARNING_FAIL)
                            if (bmp != null) {
                                _state.update {
                                    it.copy(
                                        vectorPreview = entryName to bmp,
                                        vectorPreviewXml = entryName to decoded
                                    )
                                }
                            } else {
                                onPopup(GlassPopupState("Not a Vector XML", "This XML is not a renderable <vector> drawable.", TaskVisualState.WARNING_FAIL))
                            }
                        }
                        "XML2SVG" -> exportVectorSvg(entryName, decoded, prefs.customWorkspaceDir)
                        "XML2PNG" -> exportVectorPng(entryName, decoded, prefs.customWorkspaceDir)
                    }
                }
            }
        }
    }

    fun dismissVectorPreview() {
        _state.update { it.copy(vectorPreview = null, vectorPreviewXml = null) }
    }

    fun exportCurrentVectorSvg() {
        val (entryName, xml) = _state.value.vectorPreviewXml ?: return
        exportVectorSvg(entryName, xml, getPrefs().customWorkspaceDir)
    }

    fun exportCurrentVectorPng() {
        val (entryName, xml) = _state.value.vectorPreviewXml ?: return
        exportVectorPng(entryName, xml, getPrefs().customWorkspaceDir)
    }

    private fun exportVectorSvg(entryName: String, xml: String, customWsDir: String) {
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val res = withContext(Dispatchers.IO) {
                val outDir = WorkspaceStorageEngine.getSubfolder(customWsDir, "Extracted")
                val outFile = File(outDir, File(entryName).nameWithoutExtension + ".svg")
                com.example.core.VectorDrawableTool.exportVectorToSvg(xml, outFile.absolutePath)
            }
            val vs = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vs)
            onPopup(GlassPopupState("Xml2Svg", res.message + if (res.success) "\n${res.outputPath}" else "", vs))
            onRefreshPanes()
        }
    }

    private fun exportVectorPng(entryName: String, xml: String, customWsDir: String) {
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val res = withContext(Dispatchers.IO) {
                val outDir = WorkspaceStorageEngine.getSubfolder(customWsDir, "Extracted")
                val outFile = File(outDir, File(entryName).nameWithoutExtension + ".png")
                com.example.core.VectorDrawableTool.exportVectorToPng(xml, outFile.absolutePath, 512)
            }
            val vs = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(vs)
            onPopup(GlassPopupState("Xml2Png", res.message + if (res.success) "\n${res.outputPath}" else "", vs))
            onRefreshPanes()
        }
    }

    fun clearDexSearchResults() {
        _state.update { st ->
            st.copy(dexEditor = st.dexEditor?.copy(searchHits = emptyList(), searchQuery = ""))
        }
    }

    fun addDexSearchHistory(query: String) {
        if (query.isBlank()) return
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            val next = (listOf(query) + de.searchHistory.filterNot { it == query }).take(20)
            st.copy(dexEditor = de.copy(searchHistory = next))
        }
    }

    fun removeDexSearchHistory(query: String) {
        _state.update { st ->
            val de = st.dexEditor ?: return@update st
            st.copy(dexEditor = de.copy(searchHistory = de.searchHistory.filterNot { it == query }))
        }
    }

    fun setDexMultiDexPickerVisible(visible: Boolean) {
        _state.update { st -> st.copy(dexEditor = st.dexEditor?.copy(showMultiDexPicker = visible)) }
    }

    fun applyMultiDexSelection(selected: Set<String>) {
        val de = _state.value.dexEditor ?: return
        if (selected.isEmpty()) return
        val ordered = selected.toList().sortedBy { dexSortKey(it) }
        val active = if (de.activeDexEntry in selected) de.activeDexEntry else ordered.first()
        val apkPath = de.sourceApkPath

        _state.update { st ->
            st.copy(dexEditor = st.dexEditor?.copy(showMultiDexPicker = false))
        }

        if (apkPath == null) {
            _state.update { st ->
                st.copy(dexEditor = st.dexEditor?.copy(selectedDexEntries = selected))
            }
            return
        }

        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val total = ordered.size
            val nextBytesMap = de.dexBytesByEntry.toMutableMap()
            val nextModelsMap = de.dexModelsByEntry.toMutableMap()
            val merged = withContext(Dispatchers.IO) {
                ordered.forEachIndexed { idx, entry ->
                    onProgress(
                        MtProgressState(
                            title = "Loading MultiDex",
                            message = "Indexing $entry (${idx + 1}/$total)...",
                            progress = idx.toFloat() / total.coerceAtLeast(1),
                            processed = idx,
                            total = total
                        )
                    )
                    if (!nextBytesMap.containsKey(entry)) {
                        val b = ZipArchiveEngine.readArchiveEntryBytes(apkPath, entry, 48 * 1024 * 1024)
                        if (b.isNotEmpty()) {
                            nextBytesMap[entry] = b
                        }
                    }
                    val bytes = nextBytesMap[entry]
                    if (bytes != null && !nextModelsMap.containsKey(entry)) {
                        val m = SmaliDexEngine.loadDexModel(bytes)
                        if (m.valid) nextModelsMap[entry] = m
                    }
                }
                rebuildMergedFromMaps(ordered, nextBytesMap.filterKeys { it in selected }, nextModelsMap.filterKeys { it in selected })
            }
            onProgress(null)
            onTaskState(TaskVisualState.IDLE)
            val activeBytes = merged.bytesByEntry[active] ?: de.dexBytes
            val activeModel = merged.modelsByEntry[active] ?: de.modelInfo
            _state.update { st ->
                val cur = st.dexEditor ?: return@update st
                st.copy(
                    dexEditor = cur.copy(
                        selectedDexEntries = ordered.toSet(),
                        activeDexEntry = active,
                        dexBytes = activeBytes,
                        modelInfo = activeModel,
                        showMultiDexPicker = false,
                        dexBytesByEntry = merged.bytesByEntry,
                        dexModelsByEntry = merged.modelsByEntry,
                        classOriginMap = merged.classOriginMap,
                        mergedClasses = merged.mergedClasses,
                        mergedStrings = merged.mergedStrings,
                        totalMethodCount = merged.totalMethods,
                        totalStringCount = merged.totalStrings
                    )
                )
            }
            onNotice(
                "MultiDex Loaded",
                "${ordered.size} DEX file(s) • ${merged.mergedClasses.size} classes indexed",
                InAppNoticeKind.SUCCESS
            )
        }
    }

    fun backupActiveDexToTemp() {
        val de = _state.value.dexEditor ?: return
        val prefs = getPrefs()
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Backing up DEX", "Writing .bak snapshot for ${de.activeDexEntry}..."))
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val projTempDir = File(WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Projects"), "Temp")
                    if (!projTempDir.exists()) projTempDir.mkdirs()
                    val stem = (de.sourceApkPath?.let { File(it).nameWithoutExtension + "_" } ?: "") + de.activeDexEntry
                    val bakFile = File(projTempDir, "${stem}_${System.currentTimeMillis()}.bak")
                    bakFile.writeBytes(de.dexBytes)
                    bakFile.absolutePath
                }
            }
            onProgress(null)
            res.onSuccess { path ->
                onTaskState(TaskVisualState.SUCCESS)
                _state.update { st -> st.copy(dexEditor = st.dexEditor?.copy(lastBackupPath = path)) }
                onPopup(GlassPopupState("DEX Backup Saved", "Saved snapshot to:\n$path", TaskVisualState.SUCCESS))
                onRefreshPanes()
            }.onFailure { err ->
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("Backup Failed", err.message ?: "Unable to write backup", TaskVisualState.WARNING_FAIL))
            }
        }
    }

    fun saveDexAsProjectSnapshot() {
        val de = _state.value.dexEditor ?: return
        val prefs = getPrefs()
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            onProgress(MtProgressState("Saving Project", "Creating workspace project snapshot..."))
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val base = (de.sourceApkPath ?: de.standaloneDexPath ?: "dex_project")
                    val projName = File(base).nameWithoutExtension.replace(Regex("[^A-Za-z0-9._-]"), "_") +
                        "_${System.currentTimeMillis() / 1000}"
                    val projDir = File(WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Projects"), projName)
                    if (!projDir.exists()) projDir.mkdirs()
                    File(projDir, de.activeDexEntry).writeBytes(de.dexBytes)
                    val meta = buildString {
                        appendLine("project=$projName")
                        appendLine("sourceApk=${de.sourceApkPath.orEmpty()}")
                        appendLine("standaloneDex=${de.standaloneDexPath.orEmpty()}")
                        appendLine("activeDexEntry=${de.activeDexEntry}")
                        appendLine("dexVersion=${de.dexVersionTarget}")
                        appendLine("classCount=${de.modelInfo?.classCount ?: 0}")
                        appendLine("methodCount=${de.modelInfo?.methodCount ?: 0}")
                        appendLine("stringEdits=${de.stringEdits.size}")
                    }
                    File(projDir, "project.properties").writeText(meta)
                    val openTab = de.openSmaliTabs.getOrNull(de.activeSmaliIndex)
                    if (openTab != null) {
                        val smaliDir = File(projDir, "smali").apply { mkdirs() }
                        File(smaliDir, "${openTab.simpleName}.smali").writeText(openTab.smaliContent)
                    }
                    projDir.absolutePath
                }
            }
            onProgress(null)
            res.onSuccess { dirPath ->
                onTaskState(TaskVisualState.SUCCESS)
                onPopup(GlassPopupState("Project Saved", "Saved snapshot to:\n$dirPath", TaskVisualState.SUCCESS))
                onRefreshPanes()
            }.onFailure { err ->
                onTaskState(TaskVisualState.WARNING_FAIL)
                onPopup(GlassPopupState("Save Project Failed", err.message ?: "Error", TaskVisualState.WARNING_FAIL))
            }
        }
    }

    private fun formatHex(bytes: ByteArray): String {
        val limit = minOf(bytes.size, 8192)
        val sb = StringBuilder()
        var offset = 0
        while (offset < limit) {
            sb.append(String.format(Locale.US, "%08X  ", offset))
            val ascii = StringBuilder()
            for (i in 0 until 16) {
                if (offset + i < limit) {
                    val b = bytes[offset + i].toInt() and 0xFF
                    sb.append(String.format(Locale.US, "%02X ", b))
                    ascii.append(if (b in 32..126) b.toChar() else '.')
                } else {
                    sb.append("   ")
                }
                if (i == 7) sb.append(' ')
            }
            sb.append(" |").append(ascii).append("|\n")
            offset += 16
        }
        return sb.toString()
    }
}
