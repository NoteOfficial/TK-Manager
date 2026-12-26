package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowRight
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ExtraArchiveEngine
import com.example.core.FileAttributesEngine
import com.example.core.FileSearchEngine
import com.example.core.PayloadBinInspector
import com.example.core.RarVolumeHelper
import com.example.core.RootAndInstallerEngine
import com.example.core.TarArchiveEngine
import com.example.core.WorkspaceStorageEngine
import com.example.core.ZipArchiveEngine
import com.example.data.AppPreferences
import com.example.data.BookmarkRecord
import com.example.data.TkRowDensity
import com.example.data.WebFileOpenMode
import com.example.i18n.AppStrings
import com.example.ui.components.ApkFileBadgeIcon
import com.example.ui.components.ApkIconLoader
import com.example.ui.components.AudioThumbnailBadge
import com.example.ui.components.ImageThumbnailBadge
import com.example.ui.components.MtDexIcon
import com.example.ui.components.MtFileTypeBadge
import com.example.ui.components.MtFolderIcon
import com.example.ui.components.Neon3DCard
import com.example.ui.components.Neon3DGlassDialog
import com.example.ui.components.ProceduralBadge
import com.example.ui.components.ZipArchiveBadgeIcon
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.ActivePane
import com.example.viewmodel.EditorKind
import com.example.viewmodel.FileSortMode
import com.example.viewmodel.MainUiState
import com.example.viewmodel.VirtualApkState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TkManagerScreen(
    uiState: MainUiState,
    prefs: AppPreferences,
    bookmarks: List<BookmarkRecord>,
    strings: AppStrings,
    onRequestAllFilesPermission: () -> Unit,
    onOpenSafFolderPicker: () -> Unit,
    onInitWorkspace: () -> Unit,
    onCleanTemp: () -> Unit,
    onSetActivePane: (ActivePane) -> Unit,
    onNavigatePane: (ActivePane, String) -> Unit,
    onNavigateUp: (ActivePane) -> Unit,
    onRefreshPanes: () -> Unit,
    onToggleSelect: (ActivePane, String) -> Unit,
    onSelectAll: (ActivePane) -> Unit,
    onClearSelection: (ActivePane) -> Unit,
    onToggleDualPane: () -> Unit,
    onCopyOther: (ActivePane) -> Unit,
    onMoveOther: (ActivePane) -> Unit,
    onDeleteSelected: (ActivePane) -> Unit,
    onCreateFolder: (ActivePane, String) -> Unit,
    onCreateFile: (ActivePane, String) -> Unit,
    onRenameFile: (ActivePane, String, String) -> Unit,
    onCompressSelected: (ActivePane, String) -> Unit,
    onExtractArchive: (String) -> Unit,
    onBrowseArchive: (String) -> Unit,
    onInspectApk: (String) -> Unit,
    onSignApk: (String) -> Unit,
    onMergeSplit: (String) -> Unit,
    onInstallApk: (String) -> Unit,
    onOpenEditor: (String, Boolean) -> Unit,
    onShowHashes: (String) -> Unit,
    onBookmarkPath: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    openBufferCount: Int,
    onRestoreMinimizedEditor: () -> Unit,
    onOpenVirtualApk: (String) -> Unit,
    onPromptDexOpenWith: (String) -> Unit,
    onPromptArscOpenWith: (String) -> Unit,
    onPromptHtmlFunctions: (String) -> Unit,
    onOpenBufferEditor: (String, EditorKind?) -> Unit,
    onApkTapInfo: (String) -> Unit = onInspectApk,
    onShareFile: (String) -> Unit = {},
    onPromptAddToArchive: (targetArchive: String, sources: List<String>) -> Unit = { _, _ -> },
    onPromptAddToArchiveWithPrefix: (targetArchive: String, sources: List<String>, targetPrefix: String) -> Unit = { target, sources, _ ->
        onPromptAddToArchive(target, sources)
    },
    leftVirtualApk: VirtualApkState? = null,
    rightVirtualApk: VirtualApkState? = null,
    onVirtualApkNavigate: (ActivePane, String) -> Unit = { _, _ -> },
    onVirtualApkClose: (ActivePane) -> Unit = {},
    onVirtualApkRefresh: (ActivePane) -> Unit = {},
    onVirtualApkExtractEntry: (apkPath: String, entryPath: String, isFolder: Boolean, destDir: String) -> Unit = { _, _, _, _ -> },
    onVirtualApkDeleteEntry: (apkPath: String, entryPath: String, isFolder: Boolean, pane: ActivePane) -> Unit = { _, _, _, _ -> },
    onVirtualApkRenameEntry: (apkPath: String, oldPath: String, newName: String, isFolder: Boolean, pane: ActivePane) -> Unit = { _, _, _, _, _ -> },
    onVirtualApkOpenExtracted: (apkPath: String, entryName: String, kind: String) -> Unit = { _, _, _ -> },
    onVirtualApkFunction: (String) -> Unit = {},
    onVirtualApkOpenManifest: (String) -> Unit = {},
    onVirtualApkOpenDex: (String, String) -> Unit = { _, _ -> },
    onVirtualApkOpenArsc: (String) -> Unit = {},
    onVirtualApkOpenXml: (String, String) -> Unit = { _, _ -> },
    onVirtualApkOpenBuffer: (String, String) -> Unit = { _, _ -> },
    onToggleHiddenFiles: (Boolean) -> Unit = {},
    onSetSortMode: (FileSortMode) -> Unit = {},
    onSwapWindows: () -> Unit = {},
    onSetHomePath: (String) -> Unit = {},
    onOpenTerminal: () -> Unit = {},
    onOpenPreferences: () -> Unit = {},
    onExitApp: () -> Unit = {},
    onRunRecursiveSearch: (rootPath: String, query: String, includeSubfolders: Boolean, searchContent: Boolean) -> Unit = { _, _, _, _ -> },
    onCancelSearch: () -> Unit = {},
    onClearSearchResults: () -> Unit = {},
    onLocateSearchResult: (String) -> Unit = {},
    onPreviewHtmlDirect: (String) -> Unit = onPromptHtmlFunctions,
    onOpenImageViewer: (String) -> Unit = {},
    onOpenMusicPlayer: (String) -> Unit = {},
    onOpenHexCompare: (String, String) -> Unit = { _, _ -> },
    onOpenTarArchive: (String) -> Unit = {},
    onOpenSqlite: (String) -> Unit = {},
    onOpenVideo: (String) -> Unit = {},
    onOpenBatchRename: (List<String>) -> Unit = {},
    onOpenDexDiff: (String, String) -> Unit = { _, _ -> },
    onQuickTransferFile: (String) -> Unit = {},
    onOpenSoEditor: (String) -> Unit = {},
    onOpenFileListExport: (String, Boolean) -> Unit = { _, _ -> },
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit = {},
    onStatusNotice: (String) -> Unit = {}
) {
    val extras = LocalNeonExtras.current
    val palette = remember(extras) { mtPaletteFor(extras) }
    var activeActionEntry by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var contextMenuEntry by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var vApkContextMenu by remember { mutableStateOf<VirtualEntryTarget?>(null) }
    var vApkPropertiesTarget by remember { mutableStateOf<VirtualEntryTarget?>(null) }
    var vApkRenameTarget by remember { mutableStateOf<VirtualEntryTarget?>(null) }
    var addTargetPickerSource by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var dialogMode by remember { mutableStateOf<String?>(null) } // "CREATE_CHOICE", "APK_QUICK", "NEW_FOLDER", "NEW_FILE", "RENAME", "COMPRESS", "QUICK_FOLDERS", "SEARCH", "FILTER", "SORT"
    var dialogInput by remember { mutableStateOf("") }
    var renameTargetPath by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showHiddenSubmenu by remember { mutableStateOf(false) }
    var showCompareMenu by remember { mutableStateOf(false) }
    var showCompareMoreSubmenu by remember { mutableStateOf(false) }
    var shareChoicePath by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("ALL") }
    var searchIncludeSubfolders by remember { mutableStateOf(true) }
    var searchInsideText by remember { mutableStateOf(false) }
    var customExtInput by remember { mutableStateOf("") }
    var permissionsTargetPath by remember { mutableStateOf<String?>(null) }
    var symlinkTargetPath by remember { mutableStateOf<String?>(null) }
    var propertiesTargetPath by remember { mutableStateOf<String?>(null) }
    var showStorageAnalyzer by remember { mutableStateOf(false) }
    var showTkCustomize by remember { mutableStateOf(false) }
    var showRecycleBin by remember { mutableStateOf(false) }
    var fontPreviewPath by remember { mutableStateOf<String?>(null) }
    var showFolderCompare by remember { mutableStateOf(false) }
    var integrityReportPair by remember { mutableStateOf<Pair<String, ZipArchiveEngine.IntegrityReport>?>(null) }
    var bookmarkSearchQuery by remember { mutableStateOf("") }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showSyncMenuDialog by remember { mutableStateOf(false) }
    var showNetworkStorage by remember { mutableStateOf(false) }
    var showShizukuManager by remember { mutableStateOf(false) }
    var extraArchivePath by remember { mutableStateOf<String?>(null) }
    var payloadInspectPath by remember { mutableStateOf<String?>(null) }
    var compressFormat by remember { mutableStateOf("ZIP") } // "ZIP" or "7Z"

    // Independent multi-tab strips per pane
    val leftTabs = remember { mutableStateListOf(uiState.leftPath.ifBlank { "/" }) }
    var leftActiveTabIdx by remember { mutableIntStateOf(0) }
    val rightTabs = remember { mutableStateListOf(uiState.rightPath.ifBlank { "/" }) }
    var rightActiveTabIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(uiState.leftPath) {
        if (uiState.leftPath.isNotEmpty() && leftActiveTabIdx in leftTabs.indices) {
            leftTabs[leftActiveTabIdx] = uiState.leftPath
        }
    }
    LaunchedEffect(uiState.rightPath) {
        if (uiState.rightPath.isNotEmpty() && rightActiveTabIdx in rightTabs.indices) {
            rightTabs[rightActiveTabIdx] = uiState.rightPath
        }
    }
    val rootAvailable by produceState(initialValue = false) {
        value = withContext(Dispatchers.IO) { RootAndInstallerEngine.isRootAvailable() }
    }
    val density = LocalDensity.current
    val tkScope = rememberCoroutineScope()

    // Per-pane session navigation history for MT-style ‹ Back / › Forward arrows
    val leftBackStack = remember { mutableStateListOf<String>() }
    val leftFwdStack = remember { mutableStateListOf<String>() }
    val rightBackStack = remember { mutableStateListOf<String>() }
    val rightFwdStack = remember { mutableStateListOf<String>() }

    val clipboard = LocalClipboardManager.current

    fun openFileSmart(pane: ActivePane, entry: WorkspaceStorageEngine.FileEntry) {
        val ext = entry.extension.lowercase(Locale.US)
        when {
            ext == "apk" -> onApkTapInfo(entry.path)
            ext in setOf("zip", "jar", "aab", "aar", "apks", "xapk", "apkm") -> onOpenVirtualApk(entry.path)
            ext == "dex" -> onPromptDexOpenWith(entry.path)
            ext == "arsc" -> onPromptArscOpenWith(entry.path)
            ext in WEB_DOC_EXTS -> when (prefs.webFileOpenMode) {
                WebFileOpenMode.EDIT -> onOpenBufferEditor(entry.path, null)
                WebFileOpenMode.PREVIEW -> onPreviewHtmlDirect(entry.path)
                WebFileOpenMode.ASK -> onPromptHtmlFunctions(entry.path)
            }
            ext in IMAGE_THUMB_EXTS -> onOpenImageViewer(entry.path)
            ext in AUDIO_THUMB_EXTS -> onOpenMusicPlayer(entry.path)
            ext in setOf("db", "sqlite", "sqlite3", "db3") -> onOpenSqlite(entry.path)
            ext in setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v") -> onOpenVideo(entry.path)
            ext == "so" -> onOpenSoEditor(entry.path)
            ext in setOf("ttf", "otf") -> fontPreviewPath = entry.path
            ext in setOf(
                "xml", "json", "txt", "smali", "java", "kt", "kts", "py", "php", "sh",
                "properties", "log", "css", "js", "ts", "c", "cpp", "h", "cfg", "ini",
                "yaml", "yml", "toml", "gradle", "sql", "lua", "pro", "mf", "sf", "csv"
            ) -> onOpenBufferEditor(entry.path, null)
            PayloadBinInspector.isPayloadBin(entry.name) -> payloadInspectPath = entry.path
            TarArchiveEngine.isTarOrMultiPart(entry.name) -> onOpenTarArchive(entry.path)
            ExtraArchiveEngine.isSupportedArchive(entry.name) -> extraArchivePath = entry.path
            RarVolumeHelper.isRarOrMultiPart(entry.name) -> extraArchivePath = entry.path
            else -> activeActionEntry = pane to entry
        }
    }

    fun stepUpVirtualApkOrPane(pane: ActivePane) {
        val vApk = if (pane == ActivePane.LEFT) leftVirtualApk else rightVirtualApk
        if (vApk != null) {
            if (vApk.currentFolderPrefix.isEmpty()) {
                onVirtualApkClose(pane)
            } else {
                val trimmed = vApk.currentFolderPrefix.trimEnd('/')
                val slash = trimmed.lastIndexOf('/')
                onVirtualApkNavigate(pane, if (slash >= 0) trimmed.substring(0, slash + 1) else "")
            }
        } else {
            onNavigateUp(pane)
        }
    }

    fun handleVirtualEntryTap(apkPath: String, entryName: String) {
        val ext = entryName.substringAfterLast('.', "").lowercase(Locale.US)
        when {
            entryName == "AndroidManifest.xml" -> onVirtualApkOpenManifest(apkPath)
            CLASSES_DEX_REGEX.matches(entryName) -> onVirtualApkOpenDex(apkPath, entryName)
            entryName == "resources.arsc" -> onVirtualApkOpenArsc(apkPath)
            entryName.endsWith(".xml", true) -> onVirtualApkOpenXml(apkPath, entryName)
            ext == "so" -> onVirtualApkOpenExtracted(apkPath, entryName, "SO")
            ext in setOf("ttf", "otf") -> onVirtualApkOpenExtracted(apkPath, entryName, "FONT")
            ext in IMAGE_THUMB_EXTS -> onVirtualApkOpenExtracted(apkPath, entryName, "IMAGE")
            ext in AUDIO_THUMB_EXTS -> onVirtualApkOpenExtracted(apkPath, entryName, "AUDIO")
            ext in setOf("db", "sqlite", "sqlite3", "db3") -> onVirtualApkOpenExtracted(apkPath, entryName, "SQLITE")
            ext in setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v") -> onVirtualApkOpenExtracted(apkPath, entryName, "VIDEO")
            else -> onVirtualApkOpenBuffer(apkPath, entryName)
        }
    }

    fun navigateTracked(pane: ActivePane, targetPath: String) {
        val current = if (pane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
        if (current != targetPath && current.isNotEmpty()) {
            if (pane == ActivePane.LEFT) {
                leftBackStack.add(current)
                leftFwdStack.clear()
            } else {
                rightBackStack.add(current)
                rightFwdStack.clear()
            }
        }
        onNavigatePane(pane, targetPath)
    }

    fun goHistoryBack(pane: ActivePane) {
        val back = if (pane == ActivePane.LEFT) leftBackStack else rightBackStack
        val fwd = if (pane == ActivePane.LEFT) leftFwdStack else rightFwdStack
        val current = if (pane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
        if (back.isNotEmpty()) {
            val prev = back.removeAt(back.lastIndex)
            fwd.add(current)
            onNavigatePane(pane, prev)
        } else {
            onNavigateUp(pane)
        }
    }

    fun goHistoryForward(pane: ActivePane) {
        val back = if (pane == ActivePane.LEFT) leftBackStack else rightBackStack
        val fwd = if (pane == ActivePane.LEFT) leftFwdStack else rightFwdStack
        val current = if (pane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
        if (fwd.isNotEmpty()) {
            val next = fwd.removeAt(fwd.lastIndex)
            back.add(current)
            onNavigatePane(pane, next)
        }
    }

    val activePane = uiState.activePane
    val activePath = if (activePane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
    val sortMode = uiState.sortMode
    val leftQuery = if (activePane == ActivePane.LEFT) searchQuery else ""
    val leftFilter = if (activePane == ActivePane.LEFT) activeFilter else "ALL"
    val rightQuery = if (activePane == ActivePane.RIGHT) searchQuery else ""
    val rightFilter = if (activePane == ActivePane.RIGHT) activeFilter else "ALL"
    val displayLeftEntries = remember(uiState.leftEntries, leftQuery, leftFilter, sortMode) {
        filterAndSortEntries(uiState.leftEntries, leftQuery, leftFilter, sortMode)
    }
    val displayRightEntries = remember(uiState.rightEntries, rightQuery, rightFilter, sortMode) {
        filterAndSortEntries(uiState.rightEntries, rightQuery, rightFilter, sortMode)
    }
    val activeEntries = if (activePane == ActivePane.LEFT) displayLeftEntries else displayRightEntries
    val activeSelected = if (activePane == ActivePane.LEFT) uiState.leftSelectedPaths else uiState.rightSelectedPaths

    val activeVirtualApk = if (activePane == ActivePane.LEFT) leftVirtualApk else rightVirtualApk
    val activeVirtualCounts = remember(activeVirtualApk?.allEntries, activeVirtualApk?.currentFolderPrefix) {
        if (activeVirtualApk == null) {
            null
        } else {
            val prefix = activeVirtualApk.currentFolderPrefix
            val vFolders = linkedSetOf<String>()
            var vFiles = 0
            for (e in activeVirtualApk.allEntries) {
                if (!e.name.startsWith(prefix)) continue
                val rest = e.name.removePrefix(prefix)
                if (rest.isEmpty()) continue
                val slash = rest.indexOf('/')
                if (slash >= 0) {
                    val f = rest.substring(0, slash)
                    if (f.isNotEmpty()) vFolders.add(f)
                } else if (!e.isDirectory) {
                    vFiles++
                }
            }
            vFolders.size to vFiles
        }
    }

    val folderCount = activeVirtualCounts?.first ?: remember(activeEntries) { activeEntries.count { it.isDirectory } }
    val fileCount = activeVirtualCounts?.second ?: remember(activeEntries) { activeEntries.size - folderCount }
    val diskUsage by produceState(
        initialValue = if (activePath.isNotEmpty()) ApkIconLoader.getMemoryCachedDiskUsage(activePath) else "",
        key1 = activePath
    ) {
        if (activePath.isEmpty()) return@produceState
        value = withContext(Dispatchers.IO) { ApkIconLoader.formatDiskUsage(activePath) }
    }

    val activeDisplayPath = remember(activePath, activeVirtualApk?.apkPath, activeVirtualApk?.currentFolderPrefix) {
        if (activeVirtualApk != null) {
            val apkName = File(activeVirtualApk.apkPath).name
            val pfx = activeVirtualApk.currentFolderPrefix
            if (pfx.isEmpty()) "$apkName/" else "$apkName/$pfx"
        } else {
            if (activePath.endsWith("/")) activePath else "$activePath/"
        }
    }

    val canHandleBack = activeSelected.isNotEmpty() || activeVirtualApk != null ||
        (activePath.length > 1 && activePath.contains('/') && activePath != "/storage/emulated/0")
    BackHandler(enabled = canHandleBack) {
        when {
            activeSelected.isNotEmpty() -> onClearSelection(activePane)
            activeVirtualApk != null -> stepUpVirtualApkOrPane(activePane)
            else -> onNavigateUp(activePane)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.inactivePaneBg)
    ) {
        // Exact MT Manager-style flat Header Bar (#212121 in dark mode)
        Surface(
            color = palette.headerBg,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("open_sidebar_drawer_btn")
                ) {
                    Icon(
                        Icons.Filled.Menu,
                        contentDescription = "Open Sidebar",
                        tint = palette.headerIcon,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .clickable { dialogMode = "QUICK_FOLDERS" }
                ) {
                    Text(
                        text = activeDisplayPath,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.headerIcon,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("Folders: ").append(folderCount)
                            append("  Files: ").append(fileCount)
                            if (activeVirtualApk == null && prefs.tkShowHeaderDiskUsage && diskUsage.isNotEmpty()) {
                                append("  Disk: ").append(diskUsage)
                            }
                        },
                        fontSize = 11.sp,
                        color = palette.metaActive,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (openBufferCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = extras.successGlow.copy(alpha = 0.16f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onRestoreMinimizedEditor)
                            .testTag("resume_minimized_editor_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Filled.EditNote,
                                contentDescription = "Resume Editor",
                                tint = extras.successGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "$openBufferCount",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = extras.successGlow
                            )
                        }
                    }
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("tk_overflow_menu_btn")
                    ) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "More Options",
                            tint = palette.headerIcon,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    // Exact MT Manager Overflow Menu matching Screenshot 1
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = {
                            showOverflowMenu = false
                            showHiddenSubmenu = false
                        },
                        containerColor = extras.surfaceElevated,
                        modifier = Modifier.width(232.dp)
                    ) {
                        val menuText = extras.textPrimary
                        val menuIcon = extras.textPrimary
                        val menuSub = extras.textMuted

                        if (showHiddenSubmenu) {
                            MtOverflowMenuRow(Icons.Filled.Visibility, "Show hidden files", menuText, menuIcon, trailing = if (uiState.showHiddenFiles) ({ Icon(Icons.Filled.Check, null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp)) }) else null) {
                                showOverflowMenu = false
                                showHiddenSubmenu = false
                                onToggleHiddenFiles(true)
                            }
                            MtOverflowMenuRow(Icons.Filled.VisibilityOff, "Hide hidden files", menuText, menuIcon, trailing = if (!uiState.showHiddenFiles) ({ Icon(Icons.Filled.Check, null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp)) }) else null) {
                                showOverflowMenu = false
                                showHiddenSubmenu = false
                                onToggleHiddenFiles(false)
                            }
                            MtOverflowMenuRow(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back to menu", menuSub, menuSub) {
                                showHiddenSubmenu = false
                            }
                        } else {
                            if (activeVirtualApk != null) {
                                MtOverflowMenuRow(Icons.Filled.Build, "APK Function", menuText, menuIcon) {
                                    showOverflowMenu = false
                                    onVirtualApkFunction(activeVirtualApk.apkPath)
                                }
                                MtOverflowMenuRow(Icons.Filled.Info, "APK Info", menuText, menuIcon) {
                                    showOverflowMenu = false
                                    onInspectApk(activeVirtualApk.apkPath)
                                }
                                MtOverflowMenuRow(Icons.Filled.InstallMobile, "Install APK", menuText, menuIcon) {
                                    showOverflowMenu = false
                                    onInstallApk(activeVirtualApk.apkPath)
                                }
                                MtOverflowMenuRow(Icons.Filled.VerifiedUser, "Test Archive", menuText, menuIcon) {
                                    val targetApk = activeVirtualApk.apkPath
                                    showOverflowMenu = false
                                    onStatusNotice("Testing archive integrity...")
                                    tkScope.launch {
                                        val report = withContext(Dispatchers.IO) {
                                            ZipArchiveEngine.testArchiveIntegrity(targetApk)
                                        }
                                        integrityReportPair = File(targetApk).name to report
                                    }
                                }
                                MtOverflowMenuRow(Icons.Filled.Close, "Close APK", menuText, menuIcon) {
                                    showOverflowMenu = false
                                    onVirtualApkClose(activePane)
                                }
                                HorizontalDivider(color = if (extras.isDark) Color(0xFF474747) else Color(0xFFE5E7EB), modifier = Modifier.padding(vertical = 4.dp))
                            }
                            MtOverflowMenuRow(Icons.Filled.Refresh, "Refresh", menuText, menuIcon) {
                                showOverflowMenu = false
                                if (activeVirtualApk != null) onVirtualApkRefresh(activePane)
                                else onRefreshPanes()
                            }
                            MtOverflowMenuRow(Icons.Filled.Search, "Search", menuText, menuIcon) {
                                showOverflowMenu = false
                                dialogInput = searchQuery
                                dialogMode = "SEARCH"
                            }
                            MtOverflowMenuRow(Icons.Outlined.SelectAll, "Select all", menuText, menuIcon) {
                                showOverflowMenu = false
                                onSelectAll(activePane)
                            }
                            MtOverflowMenuRow(Icons.Filled.SelectAll, "Invert selection", menuText, menuIcon) {
                                showOverflowMenu = false
                                activeEntries.forEach { e -> onToggleSelect(activePane, e.path) }
                            }
                            if (activeSelected.isNotEmpty() && activeVirtualApk == null) {
                                MtOverflowMenuRow(Icons.Filled.Category, "Select same type", menuText, menuIcon) {
                                    showOverflowMenu = false
                                    val selectedSet = activeSelected
                                    val wantDirs = activeEntries.any { it.path in selectedSet && it.isDirectory }
                                    val wantExts = activeEntries
                                        .filter { it.path in selectedSet && !it.isDirectory }
                                        .map { it.extension.lowercase(Locale.US) }
                                        .toSet()
                                    var added = 0
                                    activeEntries.forEach { e ->
                                        val match = (wantDirs && e.isDirectory) ||
                                            (!e.isDirectory && e.extension.lowercase(Locale.US) in wantExts)
                                        if (match && e.path !in selectedSet) {
                                            onToggleSelect(activePane, e.path)
                                            added++
                                        }
                                    }
                                    onStatusNotice(if (added > 0) "Selected $added more matching item(s)" else "All matching items selected")
                                }
                            }
                            MtOverflowMenuRow(Icons.Outlined.FilterAlt, "Filter", menuText, menuIcon) {
                                showOverflowMenu = false
                                customExtInput = if (activeFilter.startsWith("EXT:")) activeFilter.removePrefix("EXT:") else ""
                                dialogMode = "FILTER"
                            }
                            MtOverflowMenuRow(Icons.AutoMirrored.Filled.Sort, "Sort", menuText, menuIcon) {
                                showOverflowMenu = false
                                dialogMode = "SORT"
                            }
                            HorizontalDivider(color = extras.border.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 3.dp))
                            MtOverflowMenuRow(Icons.Filled.BarChart, "Storage Analyzer", menuText, menuIcon) {
                                showOverflowMenu = false
                                showStorageAnalyzer = true
                            }
                            MtOverflowMenuRow(Icons.Filled.CompareArrows, "Folder Compare", menuText, menuIcon) {
                                showOverflowMenu = false
                                showFolderCompare = true
                            }
                            MtOverflowMenuRow(Icons.Filled.RestoreFromTrash, "Recycle Bin", menuText, menuIcon) {
                                showOverflowMenu = false
                                showRecycleBin = true
                            }
                            MtOverflowMenuRow(Icons.Filled.Cloud, "Network Storage", menuText, menuIcon) {
                                showOverflowMenu = false
                                showNetworkStorage = true
                            }
                            MtOverflowMenuRow(Icons.Filled.Shield, "Shizuku Manager", menuText, menuIcon) {
                                showOverflowMenu = false
                                showShizukuManager = true
                            }
                            MtOverflowMenuRow(Icons.Filled.Tune, "Customize layout & size", menuText, menuIcon) {
                                showOverflowMenu = false
                                showTkCustomize = true
                            }
                            MtOverflowMenuRow(Icons.Filled.Sync, "Sync opposite pane", menuText, menuIcon) {
                                showOverflowMenu = false
                                val other = if (activePane == ActivePane.LEFT) ActivePane.RIGHT else ActivePane.LEFT
                                onNavigatePane(other, activePath)
                                onStatusNotice("Synced opposite pane")
                            }
                            MtOverflowMenuRow(
                                icon = Icons.Filled.ViewColumn,
                                label = if (prefs.dualPaneEnabled) "Single pane mode" else "Dual pane mode",
                                textColor = menuText,
                                iconTint = menuIcon
                            ) {
                                showOverflowMenu = false
                                onToggleDualPane()
                            }
                            MtOverflowMenuRow(Icons.Filled.Security, "Folder permissions", menuText, menuIcon) {
                                showOverflowMenu = false
                                permissionsTargetPath = activePath
                            }
                            if (rootAvailable) {
                                MtOverflowMenuRow(Icons.Filled.Shield, "Remount /system R/W", menuText, extras.successGlow) {
                                    showOverflowMenu = false
                                    tkScope.launch {
                                        val r = withContext(Dispatchers.IO) {
                                            FileAttributesEngine.remountPath("/system", true)
                                        }
                                        onStatusNotice(r.message)
                                    }
                                }
                            }
                            HorizontalDivider(color = extras.border.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 3.dp))
                            MtOverflowMenuRow(Icons.Filled.Terminal, "Open terminal", menuText, menuIcon) {
                                showOverflowMenu = false
                                onOpenTerminal()
                            }
                            MtOverflowMenuRow(
                                icon = if (uiState.showHiddenFiles) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                label = "Hidden files",
                                textColor = menuText,
                                iconTint = menuIcon,
                                trailing = {
                                    Icon(Icons.Filled.ArrowRight, contentDescription = null, tint = menuSub, modifier = Modifier.size(20.dp))
                                }
                            ) {
                                showHiddenSubmenu = true
                            }
                            MtOverflowMenuRow(Icons.Outlined.BookmarkAdd, "Add bookmark", menuText, menuIcon) {
                                showOverflowMenu = false
                                onBookmarkPath(activePath)
                            }
                            MtOverflowMenuRow(Icons.Filled.Description, "Export file list", menuText, menuIcon) {
                                showOverflowMenu = false
                                if (activeVirtualApk != null) {
                                    onOpenFileListExport(activeVirtualApk.apkPath, true)
                                } else {
                                    onOpenFileListExport(activePath, false)
                                }
                            }
                            MtOverflowMenuRow(Icons.Filled.Home, "Set as Home", menuText, menuIcon) {
                                showOverflowMenu = false
                                onSetHomePath(activePath)
                            }
                            MtOverflowMenuRow(Icons.Filled.SwapHoriz, "Swap windows", menuText, menuIcon) {
                                showOverflowMenu = false
                                onSwapWindows()
                            }
                            MtOverflowMenuRow(Icons.Filled.Settings, "Preferences", menuText, menuIcon) {
                                showOverflowMenu = false
                                onOpenPreferences()
                            }
                            MtOverflowMenuRow(Icons.AutoMirrored.Filled.ExitToApp, "Exit", menuText, menuIcon) {
                                showOverflowMenu = false
                                onExitApp()
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = palette.paneDivider, thickness = 0.8.dp)

        // Active Search / Filter dismissible bar
        if (searchQuery.isNotEmpty() || activeFilter != "ALL") {
            Surface(
                color = palette.headerBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (searchQuery.isNotEmpty()) Icons.Filled.Search else Icons.Outlined.FilterAlt,
                        contentDescription = null,
                        tint = extras.primaryGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = buildString {
                            if (searchQuery.isNotEmpty()) append("Search: \"$searchQuery\"")
                            if (searchQuery.isNotEmpty() && activeFilter != "ALL") append("  •  ")
                            if (activeFilter != "ALL") {
                                append("Filter: ")
                                append(if (activeFilter.startsWith("EXT:")) ".${activeFilter.removePrefix("EXT:")}" else activeFilter)
                            }
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.headerIcon,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = extras.primaryGlow.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                searchQuery = ""
                                activeFilter = "ALL"
                                onClearSearchResults()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Clear",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = extras.primaryGlow
                        )
                    }
                }
            }
            HorizontalDivider(color = palette.paneDivider, thickness = 0.6.dp)
        }

        // All-Files Permission Card (only when access missing)
        if (!uiState.hasAllFilesAccess) {
            Neon3DCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                taskState = TaskVisualState.WARNING_FAIL,
                cornerRadius = 12.dp
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(strings.storagePermissionTitle, style = MaterialTheme.typography.titleSmall, color = extras.warningGlow)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(strings.storagePermissionBody, style = MaterialTheme.typography.bodySmall, color = extras.textMuted)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRequestAllFilesPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier.height(48.dp).testTag("grant_all_files_button")
                        ) {
                            Text(strings.grantAllFiles, color = extras.background, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenSafFolderPicker,
                            modifier = Modifier.height(48.dp).testTag("saf_folder_button")
                        ) {
                            Text(strings.useSafPicker)
                        }
                    }
                }
            }
        }

        // Multi-Tab Strip (independent per active pane)
        val curTabs = if (activePane == ActivePane.LEFT) leftTabs else rightTabs
        val curTabIdx = if (activePane == ActivePane.LEFT) leftActiveTabIdx else rightActiveTabIdx
        if (curTabs.size > 1 || prefs.dualPaneEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(palette.headerBg.copy(alpha = 0.85f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                curTabs.forEachIndexed { idx, tabPath ->
                    val isSel = idx == curTabIdx
                    val label = File(tabPath).name.ifEmpty { "/" }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (isSel) extras.primaryGlow.copy(alpha = 0.2f) else extras.surfaceElevated.copy(alpha = 0.5f),
                        modifier = Modifier
                            .height(26.dp)
                            .clickable {
                                if (activePane == ActivePane.LEFT) leftActiveTabIdx = idx else rightActiveTabIdx = idx
                                onNavigatePane(activePane, tabPath)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 8.dp, end = if (curTabs.size > 1) 2.dp else 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSel) extras.primaryGlow else extras.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (curTabs.size > 1) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Close tab",
                                    tint = extras.textMuted,
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .size(14.dp)
                                        .clickable {
                                            curTabs.removeAt(idx)
                                            val newIdx = idx.coerceAtMost(curTabs.lastIndex).coerceAtLeast(0)
                                            if (activePane == ActivePane.LEFT) leftActiveTabIdx = newIdx else rightActiveTabIdx = newIdx
                                            onNavigatePane(activePane, curTabs[newIdx])
                                        }
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = extras.surfaceElevated.copy(alpha = 0.6f),
                    modifier = Modifier
                        .size(26.dp)
                        .clickable {
                            curTabs.add(activePath)
                            if (activePane == ActivePane.LEFT) leftActiveTabIdx = curTabs.lastIndex else rightActiveTabIdx = curTabs.lastIndex
                        }
                        .testTag("add_pane_tab_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, contentDescription = "New tab", tint = extras.primaryGlow, modifier = Modifier.size(16.dp))
                    }
                }
            }
            HorizontalDivider(color = palette.paneDivider, thickness = 0.6.dp)
        }

        // Edge-to-Edge MT-Style Dual / Single Pane Area
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val rowMetrics = remember(prefs.tkRowDensity, prefs.tkIconScale, prefs.tkFontScale, prefs.dualPaneEnabled) {
                tkRowMetricsFor(prefs, compactMode = prefs.dualPaneEnabled)
            }
            if (!prefs.dualPaneEnabled) {
                val isLeft = activePane == ActivePane.LEFT
                val activeVirtual = if (isLeft) leftVirtualApk else rightVirtualApk
                if (activeVirtual != null) {
                    VirtualApkPaneList(
                        state = activeVirtual,
                        isActive = true,
                        compactMode = false,
                        sortMode = sortMode,
                        metrics = rowMetrics,
                        prefs = prefs,
                        modifier = Modifier.fillMaxSize(),
                        onActivate = {},
                        onNavigateFolder = { prefix -> onVirtualApkNavigate(activePane, prefix) },
                        onExitApk = { onVirtualApkClose(activePane) },
                        onFunction = { onVirtualApkFunction(activeVirtual.apkPath) },
                        onViewInspect = { onInspectApk(activeVirtual.apkPath) },
                        onInstall = { onInstallApk(activeVirtual.apkPath) },
                        onOpenEntry = { entryName -> handleVirtualEntryTap(activeVirtual.apkPath, entryName) },
                        onEntryLongClick = { target -> vApkContextMenu = target.copy(pane = activePane) }
                    )
                } else {
                    FilePaneList(
                        pane = activePane,
                        path = if (isLeft) uiState.leftPath else uiState.rightPath,
                        entries = if (isLeft) displayLeftEntries else displayRightEntries,
                        selectedPaths = activeSelected,
                        highlightedPath = uiState.highlightedFilePath,
                        isActive = true,
                        emptyText = strings.emptyFolder,
                        compactMode = false,
                        metrics = rowMetrics,
                        prefs = prefs,
                        modifier = Modifier.fillMaxSize(),
                        onActivate = {},
                        onNavigateUp = { onNavigateUp(activePane) },
                        onEntryClick = { entry ->
                            if (activeSelected.isNotEmpty()) {
                                onToggleSelect(activePane, entry.path)
                            } else if (entry.isDirectory) {
                                navigateTracked(activePane, entry.path)
                            } else {
                                openFileSmart(activePane, entry)
                            }
                        },
                        onEntryLongClick = { entry ->
                            onSetActivePane(activePane)
                            contextMenuEntry = activePane to entry
                        },
                        onEntryIconClick = { entry ->
                            onSetActivePane(activePane)
                            onToggleSelect(activePane, entry.path)
                        }
                    )
                }
            } else {
                val ratio = prefs.dualPaneSplitRatio.coerceIn(0.35f, 0.65f)
                val totalWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
                Row(modifier = Modifier.fillMaxSize()) {
                    if (leftVirtualApk != null) {
                        VirtualApkPaneList(
                            state = leftVirtualApk,
                            isActive = activePane == ActivePane.LEFT,
                            compactMode = true,
                            sortMode = sortMode,
                            metrics = rowMetrics,
                            prefs = prefs,
                            modifier = Modifier
                                .weight(ratio)
                                .fillMaxHeight(),
                            onActivate = { onSetActivePane(ActivePane.LEFT) },
                            onNavigateFolder = { prefix ->
                                onSetActivePane(ActivePane.LEFT)
                                onVirtualApkNavigate(ActivePane.LEFT, prefix)
                            },
                            onExitApk = {
                                onSetActivePane(ActivePane.LEFT)
                                onVirtualApkClose(ActivePane.LEFT)
                            },
                            onFunction = { onVirtualApkFunction(leftVirtualApk.apkPath) },
                            onViewInspect = { onInspectApk(leftVirtualApk.apkPath) },
                            onInstall = { onInstallApk(leftVirtualApk.apkPath) },
                            onOpenEntry = { entryName -> handleVirtualEntryTap(leftVirtualApk.apkPath, entryName) },
                            onEntryLongClick = { target ->
                                onSetActivePane(ActivePane.LEFT)
                                vApkContextMenu = target.copy(pane = ActivePane.LEFT)
                            }
                        )
                    } else {
                        FilePaneList(
                            pane = ActivePane.LEFT,
                            path = uiState.leftPath,
                            entries = displayLeftEntries,
                            selectedPaths = uiState.leftSelectedPaths,
                            highlightedPath = uiState.highlightedFilePath,
                            isActive = activePane == ActivePane.LEFT,
                            emptyText = strings.emptyFolder,
                            compactMode = true,
                            metrics = rowMetrics,
                            prefs = prefs,
                            modifier = Modifier
                                .weight(ratio)
                                .fillMaxHeight(),
                            onActivate = { onSetActivePane(ActivePane.LEFT) },
                            onNavigateUp = {
                                onSetActivePane(ActivePane.LEFT)
                                onNavigateUp(ActivePane.LEFT)
                            },
                            onEntryClick = { entry ->
                                onSetActivePane(ActivePane.LEFT)
                                if (uiState.leftSelectedPaths.isNotEmpty()) {
                                    onToggleSelect(ActivePane.LEFT, entry.path)
                                } else if (entry.isDirectory) {
                                    navigateTracked(ActivePane.LEFT, entry.path)
                                } else {
                                    openFileSmart(ActivePane.LEFT, entry)
                                }
                            },
                            onEntryLongClick = { entry ->
                                onSetActivePane(ActivePane.LEFT)
                                contextMenuEntry = ActivePane.LEFT to entry
                            },
                            onEntryIconClick = { entry ->
                                onSetActivePane(ActivePane.LEFT)
                                onToggleSelect(ActivePane.LEFT, entry.path)
                            }
                        )
                    }
                    // Crisp draggable MT Manager center pane divider (drag horizontally to resize panes)
                    Box(
                        modifier = Modifier
                            .width(9.dp)
                            .fillMaxHeight()
                            .pointerInput(totalWidthPx, ratio) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    val delta = dragAmount / totalWidthPx
                                    onUpdatePrefs { p ->
                                        val next = (p.dualPaneSplitRatio + delta).coerceIn(0.35f, 0.65f)
                                        p.copy(dualPaneSplitRatio = next)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(palette.paneDivider)
                        )
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(28.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(extras.primaryGlow.copy(alpha = 0.32f))
                        )
                    }
                    if (rightVirtualApk != null) {
                        VirtualApkPaneList(
                            state = rightVirtualApk,
                            isActive = activePane == ActivePane.RIGHT,
                            compactMode = true,
                            sortMode = sortMode,
                            metrics = rowMetrics,
                            prefs = prefs,
                            modifier = Modifier
                                .weight(1f - ratio)
                                .fillMaxHeight(),
                            onActivate = { onSetActivePane(ActivePane.RIGHT) },
                            onNavigateFolder = { prefix ->
                                onSetActivePane(ActivePane.RIGHT)
                                onVirtualApkNavigate(ActivePane.RIGHT, prefix)
                            },
                            onExitApk = {
                                onSetActivePane(ActivePane.RIGHT)
                                onVirtualApkClose(ActivePane.RIGHT)
                            },
                            onFunction = { onVirtualApkFunction(rightVirtualApk.apkPath) },
                            onViewInspect = { onInspectApk(rightVirtualApk.apkPath) },
                            onInstall = { onInstallApk(rightVirtualApk.apkPath) },
                            onOpenEntry = { entryName -> handleVirtualEntryTap(rightVirtualApk.apkPath, entryName) },
                            onEntryLongClick = { target ->
                                onSetActivePane(ActivePane.RIGHT)
                                vApkContextMenu = target.copy(pane = ActivePane.RIGHT)
                            }
                        )
                    } else {
                        FilePaneList(
                            pane = ActivePane.RIGHT,
                            path = uiState.rightPath,
                            entries = displayRightEntries,
                            selectedPaths = uiState.rightSelectedPaths,
                            highlightedPath = uiState.highlightedFilePath,
                            isActive = activePane == ActivePane.RIGHT,
                            emptyText = strings.emptyFolder,
                            compactMode = true,
                            metrics = rowMetrics,
                            prefs = prefs,
                            modifier = Modifier
                                .weight(1f - ratio)
                                .fillMaxHeight(),
                            onActivate = { onSetActivePane(ActivePane.RIGHT) },
                            onNavigateUp = {
                                onSetActivePane(ActivePane.RIGHT)
                                onNavigateUp(ActivePane.RIGHT)
                            },
                            onEntryClick = { entry ->
                                onSetActivePane(ActivePane.RIGHT)
                                if (uiState.rightSelectedPaths.isNotEmpty()) {
                                    onToggleSelect(ActivePane.RIGHT, entry.path)
                                } else if (entry.isDirectory) {
                                    navigateTracked(ActivePane.RIGHT, entry.path)
                                } else {
                                    openFileSmart(ActivePane.RIGHT, entry)
                                }
                            },
                            onEntryLongClick = { entry ->
                                onSetActivePane(ActivePane.RIGHT)
                                contextMenuEntry = ActivePane.RIGHT to entry
                            },
                            onEntryIconClick = { entry ->
                                onSetActivePane(ActivePane.RIGHT)
                                onToggleSelect(ActivePane.RIGHT, entry.path)
                            }
                        )
                    }
                }
            }
        }

        // Exact MT Manager 5-icon Bottom Quick Bar (48dp)
        if (prefs.showBottomQuickBar) {
            HorizontalDivider(color = palette.bottomBarDivider, thickness = 0.8.dp)
            var bottomSwipeDrag by remember { mutableStateOf(0f) }
            Surface(
                color = palette.bottomBarBg,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(activePane, activePath) {
                        detectVerticalDragGestures(
                            onDragStart = { bottomSwipeDrag = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                bottomSwipeDrag += dragAmount
                            },
                            onDragEnd = {
                                if (bottomSwipeDrag < -56f) {
                                    dialogMode = "QUICK_FOLDERS"
                                }
                                bottomSwipeDrag = 0f
                            },
                            onDragCancel = { bottomSwipeDrag = 0f }
                        )
                    }
            ) {
                if (activeSelected.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = extras.primaryGlow.copy(alpha = 0.16f),
                            modifier = Modifier.padding(start = 6.dp, end = 2.dp)
                        ) {
                            Text(
                                text = "${activeSelected.size}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = extras.primaryGlow,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(onClick = { onCopyOther(activePane) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = strings.copyToOtherPane, tint = palette.headerIcon, modifier = Modifier.size(20.dp))
                        }
                        if (activeVirtualApk == null) {
                            IconButton(
                                onClick = {
                                    val selectedSet = activeSelected
                                    val wantDirs = activeEntries.any { it.path in selectedSet && it.isDirectory }
                                    val wantExts = activeEntries
                                        .filter { it.path in selectedSet && !it.isDirectory }
                                        .map { it.extension.lowercase(Locale.US) }
                                        .toSet()
                                    var added = 0
                                    activeEntries.forEach { e ->
                                        val match = (wantDirs && e.isDirectory) ||
                                            (!e.isDirectory && e.extension.lowercase(Locale.US) in wantExts)
                                        if (match && e.path !in selectedSet) {
                                            onToggleSelect(activePane, e.path)
                                            added++
                                        }
                                    }
                                    onStatusNotice(if (added > 0) "Selected $added matching item(s)" else "All matching items selected")
                                },
                                modifier = Modifier.testTag("class_select_btn")
                            ) {
                                Icon(Icons.Filled.Category, contentDescription = "Select same type", tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(onClick = { onMoveOther(activePane) }) {
                            Icon(Icons.Filled.DriveFileMove, contentDescription = strings.moveToOtherPane, tint = palette.headerIcon, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = {
                            dialogInput = "archive_${System.currentTimeMillis() / 1000}"
                            dialogMode = "COMPRESS"
                        }) {
                            Icon(Icons.Filled.FolderZip, contentDescription = strings.compressZip, tint = palette.headerIcon, modifier = Modifier.size(20.dp))
                        }
                        if (activeSelected.size == 1) {
                            IconButton(onClick = {
                                renameTargetPath = activeSelected.first()
                                dialogInput = File(renameTargetPath).name
                                dialogMode = "RENAME"
                            }) {
                                Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = strings.rename, tint = palette.headerIcon, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { permissionsTargetPath = activeSelected.first() }) {
                                Icon(Icons.Filled.Security, contentDescription = "Permissions", tint = palette.headerIcon, modifier = Modifier.size(20.dp))
                            }
                        } else if (activeSelected.size >= 2) {
                            IconButton(
                                onClick = { onOpenBatchRename(activeSelected.toList()) },
                                modifier = Modifier.testTag("batch_rename_action_btn")
                            ) {
                                Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Batch Rename", tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                            }
                        }
                        if (activeSelected.size == 2) {
                            val pair = activeSelected.toList()
                            if (pair.all { p -> activeEntries.any { it.path == p && !it.isDirectory } }) {
                                val bothDex = pair.all { it.endsWith(".dex", ignoreCase = true) }
                                val compareEntries = buildList<Pair<String, () -> Unit>> {
                                    add("HEX Compare" to { onOpenHexCompare(pair[0], pair[1]) })
                                    if (bothDex) add("DEX Compare" to { onOpenDexDiff(pair[0], pair[1]) })
                                    add("Compare First (Editor)" to { onOpenEditor(pair[0], false) })
                                    add("Compare Second (Editor)" to { onOpenEditor(pair[1], false) })
                                    add("Inspect Hash & Size" to { onShowHashes(pair[0]) })
                                }
                                Box {
                                    IconButton(
                                        onClick = {
                                            showCompareMoreSubmenu = false
                                            showCompareMenu = true
                                        },
                                        modifier = Modifier.testTag("hex_compare_action_btn")
                                    ) {
                                        Icon(Icons.Filled.CompareArrows, contentDescription = "File Compare", tint = extras.primaryGlow, modifier = Modifier.size(21.dp))
                                    }
                                    DropdownMenu(
                                        expanded = showCompareMenu,
                                        onDismissRequest = {
                                            showCompareMenu = false
                                            showCompareMoreSubmenu = false
                                        },
                                        containerColor = if (extras.isDark) Color(0xFF333333) else Color.White
                                    ) {
                                        if (showCompareMoreSubmenu) {
                                            DropdownMenuItem(
                                                text = { Text("‹ Back", color = extras.textMuted, fontSize = 13.sp) },
                                                onClick = { showCompareMoreSubmenu = false }
                                            )
                                            compareEntries.drop(3).forEach { (title, action) ->
                                                DropdownMenuItem(
                                                    text = { Text(title, color = if (extras.isDark) Color.White else Color(0xFF1F2937), fontSize = 13.5.sp) },
                                                    onClick = {
                                                        showCompareMenu = false
                                                        showCompareMoreSubmenu = false
                                                        action()
                                                    }
                                                )
                                            }
                                        } else {
                                            compareEntries.take(3).forEach { (title, action) ->
                                                DropdownMenuItem(
                                                    text = { Text(title, color = if (extras.isDark) Color.White else Color(0xFF1F2937), fontSize = 13.5.sp) },
                                                    onClick = {
                                                        showCompareMenu = false
                                                        action()
                                                    }
                                                )
                                            }
                                            if (compareEntries.size > 3) {
                                                DropdownMenuItem(
                                                    text = { Text("More...", color = extras.primaryGlow, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp) },
                                                    onClick = { showCompareMoreSubmenu = true }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { onDeleteSelected(activePane) }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.deleteItem, tint = extras.warningGlow, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = { onClearSelection(activePane) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear Selection", tint = palette.barIcon, modifier = Modifier.size(20.dp))
                        }
                    }
                } else {
                    // Exact 5-icon MT Manager strip: ‹ Back | › Forward | + Create | ⇄ Dual/Sync | ↑ Parent
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        val canGoFwd = activeVirtualApk == null &&
                            if (activePane == ActivePane.LEFT) leftFwdStack.isNotEmpty() else rightFwdStack.isNotEmpty()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .combinedClickable(
                                    onClick = {
                                        if (activeVirtualApk != null) stepUpVirtualApkOrPane(activePane)
                                        else goHistoryBack(activePane)
                                    },
                                    onLongClick = { showHistoryDialog = true }
                                )
                                .testTag("mt_bar_back_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Back (Long-press for history)",
                                tint = palette.barIcon,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        IconButton(
                            onClick = { goHistoryForward(activePane) },
                            enabled = canGoFwd,
                            modifier = Modifier.weight(1f).testTag("mt_bar_forward_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Forward",
                                tint = if (canGoFwd) palette.barIcon else palette.barIconDisabled,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .combinedClickable(
                                    onClick = {
                                        dialogMode = if (activeVirtualApk != null) "APK_QUICK" else "CREATE_CHOICE"
                                    },
                                    onLongClick = {
                                        if (activeVirtualApk != null) {
                                            dialogMode = "APK_QUICK"
                                        } else {
                                            val clipText = clipboard.getText()?.text.orEmpty()
                                            if (clipText.isBlank()) {
                                                dialogMode = "CREATE_CHOICE"
                                            } else {
                                                val fileName = "clip_${System.currentTimeMillis() / 1000}.txt"
                                                val targetDir = activePath
                                                tkScope.launch {
                                                    val createdPath = withContext(Dispatchers.IO) {
                                                        runCatching {
                                                            val out = File(targetDir, fileName)
                                                            out.writeText(clipText, Charsets.UTF_8)
                                                            out.absolutePath
                                                        }.getOrNull()
                                                    }
                                                    if (createdPath != null) {
                                                        onRefreshPanes()
                                                        onStatusNotice("Created $fileName from clipboard")
                                                        onOpenBufferEditor(createdPath, null)
                                                    } else {
                                                        onStatusNotice("Failed to create file from clipboard")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                                .testTag("plus_create_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = if (activeVirtualApk != null) "APK Actions" else "Create (Long-press: from clipboard)",
                                tint = palette.barIcon,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .combinedClickable(
                                    onClick = {
                                        if (prefs.dualPaneEnabled) {
                                            val other = if (activePane == ActivePane.LEFT) ActivePane.RIGHT else ActivePane.LEFT
                                            onSetActivePane(other)
                                        } else {
                                            onToggleDualPane()
                                        }
                                    },
                                    onLongClick = {
                                        showSyncMenuDialog = true
                                    }
                                )
                                .testTag("mt_bar_switch_pane_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                contentDescription = "Switch Active Pane (Long-press for Sync/Swap menu)",
                                tint = palette.barIcon,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { stepUpVirtualApkOrPane(activePane) },
                            modifier = Modifier.weight(1f).testTag("mt_bar_up_btn")
                        ) {
                            Icon(
                                Icons.Filled.ArrowUpward,
                                contentDescription = "Parent Directory",
                                tint = palette.barIcon,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // MT Manager 2-column long-press Context Menu Dialog
    contextMenuEntry?.let { (pane, entry) ->
        val otherVirtualApk = if (pane == ActivePane.LEFT) rightVirtualApk else leftVirtualApk
        val otherPaneEntries = if (pane == ActivePane.LEFT) uiState.rightEntries else uiState.leftEntries
        val otherPaneArchives = otherPaneEntries.filter {
            !it.isDirectory && it.extension.lowercase(Locale.US) in setOf("apk", "zip", "jar")
        }
        val willAddToArchive = otherVirtualApk != null || (!entry.isDirectory && otherPaneArchives.isNotEmpty())
        MtLongPressContextMenuDialog(
            entry = entry,
            primaryActionLabel = if (willAddToArchive) "Add →" else "Copy →",
            onAdd = {
                contextMenuEntry = null
                if (otherVirtualApk != null) {
                    onPromptAddToArchiveWithPrefix(
                        otherVirtualApk.apkPath,
                        listOf(entry.path),
                        otherVirtualApk.currentFolderPrefix
                    )
                } else if (!entry.isDirectory && otherPaneArchives.isNotEmpty()) {
                    if (otherPaneArchives.size == 1) {
                        onPromptAddToArchive(otherPaneArchives.first().path, listOf(entry.path))
                    } else {
                        addTargetPickerSource = pane to entry
                    }
                } else {
                    onClearSelection(pane)
                    onToggleSelect(pane, entry.path)
                    onCopyOther(pane)
                }
            },
            onMove = {
                contextMenuEntry = null
                onClearSelection(pane)
                onToggleSelect(pane, entry.path)
                onMoveOther(pane)
            },
            onDelete = {
                contextMenuEntry = null
                onClearSelection(pane)
                onToggleSelect(pane, entry.path)
                onDeleteSelected(pane)
            },
            onRename = {
                contextMenuEntry = null
                renameTargetPath = entry.path
                dialogInput = entry.name
                dialogMode = "RENAME"
            },
            onTools = {
                contextMenuEntry = null
                openFileSmart(pane, entry)
            },
            onCompress = {
                contextMenuEntry = null
                onClearSelection(pane)
                onToggleSelect(pane, entry.path)
                dialogInput = File(entry.path).nameWithoutExtension.ifBlank { "archive_${System.currentTimeMillis() / 1000}" }
                dialogMode = "COMPRESS"
            },
            onProperties = {
                contextMenuEntry = null
                if (entry.extension.equals("apk", true)) onApkTapInfo(entry.path)
                else propertiesTargetPath = entry.path
            },
            onShare = {
                contextMenuEntry = null
                if (!entry.isDirectory) shareChoicePath = entry.path
            },
            onOpenWith = {
                contextMenuEntry = null
                if (entry.isDirectory) navigateTracked(pane, entry.path)
                else activeActionEntry = pane to entry
            },
            onAddBookmark = {
                contextMenuEntry = null
                onBookmarkPath(entry.path)
            },
            onPermissions = {
                contextMenuEntry = null
                permissionsTargetPath = entry.path
            },
            onCreateLink = {
                contextMenuEntry = null
                symlinkTargetPath = entry.path
            },
            onDismiss = { contextMenuEntry = null }
        )
    }

    // Virtual APK / ZIP Entry Long-Press Context Menu
    vApkContextMenu?.let { target ->
        val oppositeDir = if (target.pane == ActivePane.LEFT) uiState.rightPath else uiState.leftPath
        MtVirtualEntryContextMenuDialog(
            displayName = target.displayName,
            isFolder = target.isFolder,
            onExtract = {
                vApkContextMenu = null
                onVirtualApkExtractEntry(target.apkPath, target.fullEntryPath, target.isFolder, oppositeDir)
            },
            onOpenWith = {
                vApkContextMenu = null
                handleVirtualEntryTap(target.apkPath, target.fullEntryPath)
            },
            onRename = {
                vApkContextMenu = null
                vApkRenameTarget = target
            },
            onDelete = {
                vApkContextMenu = null
                onVirtualApkDeleteEntry(target.apkPath, target.fullEntryPath, target.isFolder, target.pane)
            },
            onCopyName = {
                vApkContextMenu = null
                clipboard.setText(AnnotatedString(target.displayName))
                onStatusNotice("Copied: ${target.displayName}")
            },
            onCopyPath = {
                vApkContextMenu = null
                clipboard.setText(AnnotatedString(target.fullEntryPath))
                onStatusNotice("Copied path")
            },
            onProperties = {
                vApkContextMenu = null
                vApkPropertiesTarget = target
            },
            onDismiss = { vApkContextMenu = null }
        )
    }

    vApkPropertiesTarget?.let { target ->
        MtVirtualEntryPropertiesDialog(
            displayName = target.displayName,
            fullEntryPath = target.fullEntryPath,
            isFolder = target.isFolder,
            sizeBytes = target.sizeBytes,
            compressedBytes = target.compressedBytes,
            crc32 = target.crc32,
            method = target.method,
            timeMs = target.timeMs,
            onCopyPath = {
                clipboard.setText(AnnotatedString(target.fullEntryPath))
                onStatusNotice("Copied path")
                vApkPropertiesTarget = null
            },
            onDismiss = { vApkPropertiesTarget = null }
        )
    }

    vApkRenameTarget?.let { target ->
        MtRenameDialog(
            initialName = target.displayName,
            sourcePath = "",
            onConfirm = { newName ->
                onVirtualApkRenameEntry(target.apkPath, target.fullEntryPath, newName, target.isFolder, target.pane)
                vApkRenameTarget = null
            },
            onDismiss = { vApkRenameTarget = null }
        )
    }

    shareChoicePath?.let { targetPath ->
        Neon3DGlassDialog(
            title = "Share File",
            subtitle = File(targetPath).name,
            onDismiss = { shareChoicePath = null }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val path = targetPath
                        shareChoicePath = null
                        onQuickTransferFile(path)
                    },
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_lan_qt_btn")
                ) {
                    Text("LAN Quick Transfer", color = extras.background, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        val path = targetPath
                        shareChoicePath = null
                        onShareFile(path)
                    },
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_system_btn")
                ) {
                    Text("System Share Sheet", color = extras.primaryGlow)
                }
            }
        }
    }

    // Target archive picker when right/left pane has multiple .apk/.zip/.jar files for "Add →"
    addTargetPickerSource?.let { (pane, entry) ->
        val otherEntries = if (pane == ActivePane.LEFT) uiState.rightEntries else uiState.leftEntries
        val archives = otherEntries.filter {
            !it.isDirectory && it.extension.lowercase(Locale.US) in ARCHIVE_PICKER_EXTS
        }
        Neon3DGlassDialog(
            title = "Add → Target",
            subtitle = entry.name,
            onDismiss = { addTargetPickerSource = null }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(220.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item {
                    SheetActionRow(Icons.Filled.ContentCopy, "Copy to opposite folder") {
                        addTargetPickerSource = null
                        onClearSelection(pane)
                        onToggleSelect(pane, entry.path)
                        onCopyOther(pane)
                    }
                }
                items(archives, key = { it.path }) { arch ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                addTargetPickerSource = null
                                onPromptAddToArchive(arch.path, listOf(entry.path))
                            }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FileTypeIconOrThumbnail(entry = arch, sizeDp = 24.dp)
                        Text(arch.name, fontSize = 13.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    // Grouped File Action Bottom Sheet
    activeActionEntry?.let { (_, entry) ->
        ModalBottomSheet(
            onDismissRequest = { activeActionEntry = null },
            containerColor = extras.surface
        ) {
            val ext = entry.extension.lowercase(Locale.US)
            val isApk = ext == "apk"
            val isSplitBundle = ext in setOf("apks", "xapk", "apkm")
            val isArchive = isApk || isSplitBundle || ext == "zip" || ext == "jar" || ext == "aab"
            val isDex = ext == "dex"
            val isArsc = ext == "arsc"
            val isHtml = ext in WEB_DOC_EXTS
            val isImage = ext in IMAGE_THUMB_EXTS
            val isAudio = ext in AUDIO_THUMB_EXTS
            val isTar = TarArchiveEngine.isTarOrMultiPart(entry.name)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FileTypeIconOrThumbnail(entry = entry, sizeDp = 34.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${ApkIconLoader.formatMtSize(entry.sizeBytes)} • ${ApkIconLoader.formatMtDate(entry.lastModified)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = extras.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 4.dp))

                SheetSectionHeader("BINARY & APK TOOLS")
                if (isApk) {
                    SheetActionRow(Icons.Filled.FolderZip, "Open Virtual APK (FUNCTION / VIEW / INSTALL)") {
                        activeActionEntry = null
                        onOpenVirtualApk(entry.path)
                    }
                    SheetActionRow(Icons.Filled.Info, strings.inspectApk) {
                        activeActionEntry = null
                        onInspectApk(entry.path)
                    }
                    SheetActionRow(Icons.Filled.Security, strings.signApk) {
                        activeActionEntry = null
                        onSignApk(entry.path)
                    }
                }
                if (isDex) {
                    SheetActionRow(Icons.Filled.Code, "Open DEX with... (Editor / Repair / Decrypt Strings / Dex2Jar)") {
                        activeActionEntry = null
                        onPromptDexOpenWith(entry.path)
                    }
                }
                if (isArsc) {
                    SheetActionRow(Icons.Filled.Storage, "Open resources.arsc with... (ARSC Editor Plus)") {
                        activeActionEntry = null
                        onPromptArscOpenWith(entry.path)
                    }
                }
                if (isHtml) {
                    SheetActionRow(Icons.Filled.Language, if (ext in setOf("md", "markdown")) "Markdown Functions (EDIT / PREVIEW)" else "Web Functions (EDIT / Offline PREVIEW)") {
                        activeActionEntry = null
                        onPromptHtmlFunctions(entry.path)
                    }
                }
                if (isImage) {
                    SheetActionRow(Icons.Filled.Image, "Open Image Viewer (EXIF & Details)") {
                        activeActionEntry = null
                        onOpenImageViewer(entry.path)
                    }
                }
                if (isAudio) {
                    SheetActionRow(Icons.Filled.MusicNote, "Play Audio (Album Art Viewer)") {
                        activeActionEntry = null
                        onOpenMusicPlayer(entry.path)
                    }
                }
                if (isTar) {
                    SheetActionRow(Icons.Filled.Unarchive, "Extract TAR / Multi-part Archive") {
                        activeActionEntry = null
                        onOpenTarArchive(entry.path)
                    }
                }
                if (isApk || isSplitBundle) {
                    SheetActionRow(Icons.Filled.InstallMobile, strings.installApk) {
                        activeActionEntry = null
                        onInstallApk(entry.path)
                    }
                    SheetActionRow(Icons.Filled.ViewColumn, if (isSplitBundle) "AntiSplit (Merge to APK)" else strings.mergeSplit) {
                        activeActionEntry = null
                        onMergeSplit(entry.path)
                    }
                }
                if (isArchive) {
                    SheetActionRow(Icons.Filled.FolderZip, strings.browseArchive) {
                        activeActionEntry = null
                        onBrowseArchive(entry.path)
                    }
                    SheetActionRow(Icons.Filled.Unarchive, strings.extractHere) {
                        activeActionEntry = null
                        onExtractArchive(entry.path)
                    }
                }
                SheetActionRow(Icons.Filled.EditNote, "Open in Multi-Buffer Code / AXML Editor") {
                    activeActionEntry = null
                    onOpenBufferEditor(entry.path, null)
                }
                SheetActionRow(Icons.Filled.Storage, strings.openHexView) {
                    activeActionEntry = null
                    onOpenBufferEditor(entry.path, EditorKind.HEX)
                }

                HorizontalDivider(color = extras.border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 4.dp))
                SheetSectionHeader("FILE OPERATIONS")
                SheetActionRow(Icons.Filled.Info, "Properties & Checksums") {
                    activeActionEntry = null
                    propertiesTargetPath = entry.path
                }
                SheetActionRow(Icons.Filled.Security, "Permissions (chmod)") {
                    activeActionEntry = null
                    permissionsTargetPath = entry.path
                }
                SheetActionRow(Icons.Filled.Link, "Create Symbolic Link") {
                    activeActionEntry = null
                    symlinkTargetPath = entry.path
                }
                SheetActionRow(Icons.Filled.DriveFileRenameOutline, strings.rename) {
                    renameTargetPath = entry.path
                    dialogInput = entry.name
                    activeActionEntry = null
                    dialogMode = "RENAME"
                }
                SheetActionRow(Icons.Filled.Bookmark, strings.bookmarkPath) {
                    activeActionEntry = null
                    onBookmarkPath(entry.path)
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // Quick Folders & Bookmarks Dialog (triggered from path bar or ⋮ menu)
    if (dialogMode == "QUICK_FOLDERS") {
        val rootDir = uiState.workspaceInitResult?.rootPath
            ?: WorkspaceStorageEngine.resolveWorkspaceRoot(prefs.customWorkspaceDir).absolutePath
        val storageRoot = android.os.Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
        val shortcuts = listOf(
            "Device Storage" to storageRoot,
            "TK Managerv0" to rootDir,
            "apks" to File(rootDir, "apks").absolutePath,
            "Merged" to File(rootDir, "Merged").absolutePath,
            "Signed" to File(rootDir, "Signed").absolutePath,
            "Extracted" to File(rootDir, "Extracted").absolutePath,
            "Compressed" to File(rootDir, "Compressed").absolutePath,
            "Projects" to File(rootDir, "Projects").absolutePath,
            "keystore" to File(rootDir, "keystore").absolutePath
        )
        var jumpPathInput by remember(activePath, activeVirtualApk?.apkPath) {
            mutableStateOf(if (activeVirtualApk != null) activeVirtualApk.apkPath else activePath)
        }
        val breadcrumbParts = remember(activePath, activeVirtualApk?.apkPath, activeVirtualApk?.currentFolderPrefix) {
            if (activeVirtualApk != null) {
                val segs = activeVirtualApk.currentFolderPrefix.split('/').filter { it.isNotEmpty() }
                buildList {
                    add(File(activeVirtualApk.apkPath).name to "")
                    var acc = ""
                    for (s in segs) {
                        acc = "$acc$s/"
                        add(s to acc)
                    }
                }
            } else {
                val segs = activePath.split('/').filter { it.isNotEmpty() }
                buildList {
                    add("/" to "/")
                    var acc = ""
                    for (s in segs) {
                        acc = "$acc/$s"
                        add(s to acc)
                    }
                }
            }
        }
        Neon3DGlassDialog(
            title = "Quick Folders & Bookmarks",
            subtitle = "Target: ${if (activePane == ActivePane.LEFT) "Left Pane" else "Right Pane"}",
            onDismiss = { dialogMode = null }
        ) {
            // Clickable breadcrumb bar (works for both real folders and open APK/ZIP archives!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                breadcrumbParts.forEachIndexed { idx, (label, target) ->
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (idx == breadcrumbParts.lastIndex) extras.primaryGlow.copy(alpha = 0.18f) else extras.surface,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                dialogMode = null
                                if (activeVirtualApk != null) {
                                    onVirtualApkNavigate(activePane, target)
                                } else {
                                    navigateTracked(activePane, target)
                                }
                            }
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (idx == breadcrumbParts.lastIndex) FontWeight.Bold else FontWeight.Medium,
                            color = if (idx == breadcrumbParts.lastIndex) extras.primaryGlow else extras.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    if (idx < breadcrumbParts.lastIndex) {
                        Text("/", fontSize = 11.sp, color = extras.textMuted)
                    }
                }
            }
            // Direct path entry + Copy / Go actions (MT Manager path bar power flow)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = jumpPathInput,
                    onValueChange = { jumpPathInput = it },
                    placeholder = { Text("Enter path...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(activeDisplayPath))
                        onStatusNotice("Copied path")
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy path", tint = extras.primaryGlow, modifier = Modifier.size(19.dp))
                }
                Button(
                    onClick = {
                        val cleaned = jumpPathInput.trim()
                        if (cleaned.isNotEmpty()) {
                            dialogMode = null
                            val f = File(cleaned)
                            if (f.isFile && f.extension.lowercase(Locale.US) in setOf("apk", "zip", "jar", "aab", "aar", "apks", "xapk", "apkm")) {
                                onOpenVirtualApk(f.absolutePath)
                            } else {
                                navigateTracked(activePane, cleaned)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("GO", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(shortcuts, key = { it.second }) { (label, targetPath) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                dialogMode = null
                                navigateTracked(activePane, targetPath)
                            }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MtFolderIcon(color = extras.secondaryGlow, sizeDp = 24.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                            Text(targetPath, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (bookmarks.isNotEmpty()) {
                    val filteredBookmarks = bookmarks.filter { bm ->
                        val q = bookmarkSearchQuery.trim()
                        q.isEmpty() || bm.label.contains(q, ignoreCase = true) || bm.path.contains(q, ignoreCase = true)
                    }
                    item {
                        HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 4.dp))
                        SheetSectionHeader("BOOKMARKS (${filteredBookmarks.size}/${bookmarks.size})")
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(
                            value = bookmarkSearchQuery,
                            onValueChange = { bookmarkSearchQuery = it },
                            placeholder = { Text("Search bookmarks...") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = if (bookmarkSearchQuery.isNotEmpty()) ({
                                IconButton(onClick = { bookmarkSearchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                                }
                            }) else null,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).testTag("bookmark_search_input")
                        )
                    }
                    items(filteredBookmarks, key = { "bm_" + it.path }) { bm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    dialogMode = null
                                    navigateTracked(activePane, bm.path)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Bookmark, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = extras.textPrimary)
                                Text(bm.path, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onRemoveBookmark(bm.path) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove bookmark", tint = extras.textMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    } else if (dialogMode == "APK_QUICK" && activeVirtualApk != null) {
        val otherDir = if (activePane == ActivePane.LEFT) uiState.rightPath else uiState.leftPath
        val apkName = File(activeVirtualApk.apkPath).name
        Neon3DGlassDialog(
            title = apkName,
            subtitle = if (activeVirtualApk.currentFolderPrefix.isEmpty()) "Archive root" else activeVirtualApk.currentFolderPrefix,
            onDismiss = { dialogMode = null }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val p = activeVirtualApk.apkPath
                        dialogMode = null
                        onExtractArchive(p)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Unarchive, contentDescription = null, tint = extras.background, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Extract All", color = extras.background, fontWeight = FontWeight.Bold)
                }
                if (activeVirtualApk.currentFolderPrefix.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            val p = activeVirtualApk.apkPath
                            val pfx = activeVirtualApk.currentFolderPrefix
                            dialogMode = null
                            onVirtualApkExtractEntry(p, pfx, true, otherDir)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Extract Current Folder →")
                    }
                }
                if (activeVirtualApk.apkPath.endsWith(".apk", true)) {
                    OutlinedButton(
                        onClick = {
                            val p = activeVirtualApk.apkPath
                            dialogMode = null
                            onVirtualApkFunction(p)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("APK Function")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val p = activeVirtualApk.apkPath
                                dialogMode = null
                                onInspectApk(p)
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("APK Info")
                        }
                        OutlinedButton(
                            onClick = {
                                val p = activeVirtualApk.apkPath
                                dialogMode = null
                                onInstallApk(p)
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Install")
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { dialogMode = null },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    OutlinedButton(
                        onClick = {
                            dialogMode = null
                            onVirtualApkClose(activePane)
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Close Archive")
                    }
                }
            }
        }
    } else if (dialogMode == "CREATE_CHOICE") {
        Neon3DGlassDialog(
            title = "Create New Item",
            subtitle = "Target: ${if (activePane == ActivePane.LEFT) "Left Pane" else "Right Pane"}",
            onDismiss = { dialogMode = null }
        ) {
            Text(
                text = activePath,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = extras.textMuted
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { dialogMode = null },
                    modifier = Modifier.weight(0.9f).height(48.dp)
                ) {
                    Text("CANCEL", fontSize = 11.5.sp)
                }
                OutlinedButton(
                    onClick = {
                        dialogInput = ""
                        dialogMode = "NEW_FILE"
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("FILE", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
                Button(
                    onClick = {
                        dialogInput = ""
                        dialogMode = "NEW_FOLDER"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.weight(1.1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = extras.background, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("FOLDER", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
            }
            val clipPreview = clipboard.getText()?.text.orEmpty()
            if (clipPreview.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        dialogMode = null
                        val fileName = "clip_${System.currentTimeMillis() / 1000}.txt"
                        val targetDir = activePath
                        tkScope.launch {
                            val createdPath = withContext(Dispatchers.IO) {
                                runCatching {
                                    val out = File(targetDir, fileName)
                                    out.writeText(clipPreview, Charsets.UTF_8)
                                    out.absolutePath
                                }.getOrNull()
                            }
                            if (createdPath != null) {
                                onRefreshPanes()
                                onStatusNotice("Created $fileName from clipboard")
                                onOpenBufferEditor(createdPath, null)
                            } else {
                                onStatusNotice("Failed to create file from clipboard")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_from_clipboard_btn")
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("NEW FILE FROM CLIPBOARD (${clipPreview.length} chars)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    } else if (dialogMode == "SEARCH") {
        Neon3DGlassDialog(
            title = "Search files",
            subtitle = activePath,
            onDismiss = {
                if (uiState.isSearching) onCancelSearch()
                dialogMode = null
            }
        ) {
            OutlinedTextField(
                value = dialogInput,
                onValueChange = { dialogInput = it },
                placeholder = { Text("Name or text to find...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Include subfolders", fontSize = 12.5.sp, color = extras.textPrimary)
                Switch(checked = searchIncludeSubfolders, onCheckedChange = { searchIncludeSubfolders = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Search inside text files", fontSize = 12.5.sp, color = extras.textPrimary)
                Switch(checked = searchInsideText, onCheckedChange = { searchInsideText = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        searchQuery = dialogInput.trim()
                        dialogMode = null
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Filter view", maxLines = 1, fontSize = 12.sp) }
                Button(
                    onClick = {
                        if (uiState.isSearching) {
                            onCancelSearch()
                        } else {
                            onRunRecursiveSearch(activePath, dialogInput.trim(), searchIncludeSubfolders, searchInsideText)
                        }
                    },
                    enabled = uiState.isSearching || dialogInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = if (uiState.isSearching) extras.warningGlow else extras.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(
                        if (uiState.isSearching) "Stop" else "Deep search",
                        color = extras.background,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        fontSize = 12.sp
                    )
                }
            }
            if (uiState.isSearching) {
                Text(
                    text = "Scanning subfolders...",
                    fontSize = 11.5.sp,
                    color = extras.primaryGlow
                )
            } else if (uiState.searchResults.isNotEmpty() || uiState.searchScannedCount > 0) {
                Text(
                    text = buildString {
                        append("${uiState.searchResults.size} match(es) • ${uiState.searchScannedCount} scanned")
                        if (uiState.searchTruncated) append(" (capped)")
                    },
                    fontSize = 11.sp,
                    color = extras.textMuted
                )
            }
            if (uiState.searchResults.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(uiState.searchResults, key = { it.path }) { res ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(extras.surface.copy(alpha = 0.55f))
                                .clickable {
                                    dialogMode = null
                                    onLocateSearchResult(res.path)
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (res.isDirectory) {
                                MtFolderIcon(color = extras.primaryGlow, sizeDp = 24.dp, folderName = res.name)
                            } else {
                                MtFileTypeBadge(fileName = res.name, sizeDp = 24.dp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = res.name,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = extras.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (res.matchHint.startsWith("Text:")) res.matchHint else res.relativePath,
                                    fontSize = 10.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = extras.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        searchQuery = ""
                        dialogInput = ""
                        onClearSearchResults()
                        dialogMode = null
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Clear all") }
                OutlinedButton(
                    onClick = {
                        if (uiState.isSearching) onCancelSearch()
                        dialogMode = null
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Close") }
            }
        }
    } else if (dialogMode == "FILTER") {
        val filterOptions = listOf(
            "ALL" to "All files & folders",
            "FOLDERS" to "Folders only",
            "APK" to "APKs & split bundles",
            "ARCHIVE" to "Archives (zip, aab, rar, 7z)",
            "CODE" to "DEX, XML, JSON, Python, PHP",
            "IMAGE" to "Images"
        )
        Neon3DGlassDialog(
            title = "Filter",
            subtitle = "Active pane",
            onDismiss = { dialogMode = null }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                filterOptions.forEach { (key, label) ->
                    val selected = activeFilter == key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) extras.primaryGlow.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable {
                                activeFilter = key
                                dialogMode = null
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, color = if (selected) extras.primaryGlow else extras.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customExtInput,
                        onValueChange = { customExtInput = it },
                        placeholder = { Text("Custom ext (e.g. smali)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = customExtInput.trim().trimStart('.').isNotEmpty(),
                        onClick = {
                            val ext = customExtInput.trim().trimStart('.').lowercase(Locale.US)
                            activeFilter = "EXT:$ext"
                            dialogMode = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Apply", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    } else if (dialogMode == "SORT") {
        Neon3DGlassDialog(
            title = "Sort by",
            subtitle = "Both panes",
            onDismiss = { dialogMode = null }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FileSortMode.entries.forEach { mode ->
                    val selected = sortMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) extras.primaryGlow.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable {
                                onSetSortMode(mode)
                                dialogMode = null
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(mode.label, color = if (selected) extras.primaryGlow else extras.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    } else if (dialogMode == "RENAME") {
        MtRenameDialog(
            initialName = dialogInput,
            sourcePath = renameTargetPath,
            onConfirm = { newName ->
                onRenameFile(activePane, renameTargetPath, newName)
                dialogMode = null
            },
            onDismiss = { dialogMode = null }
        )
    } else dialogMode?.let { mode ->
        val title = when (mode) {
            "NEW_FOLDER" -> strings.newFolder
            "NEW_FILE" -> strings.newFile
            else -> strings.compressZip
        }
        Neon3DGlassDialog(
            title = if (mode == "COMPRESS") "Compress Archive ($compressFormat)" else title,
            subtitle = activePath,
            onDismiss = { dialogMode = null }
        ) {
            if (mode == "COMPRESS") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    listOf("ZIP", "7Z").forEach { fmt ->
                        val active = compressFormat == fmt
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (active) extras.primaryGlow else extras.surface,
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().clickable { compressFormat = fmt }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(fmt, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = if (active) extras.background else extras.textPrimary)
                            }
                        }
                    }
                }
            }
            OutlinedTextField(
                value = dialogInput,
                onValueChange = { dialogInput = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { dialogMode = null },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        val value = dialogInput.trim()
                        if (value.isEmpty()) {
                            onStatusNotice("Please enter a valid name.")
                            return@Button
                        }
                        when (mode) {
                            "NEW_FOLDER" -> onCreateFolder(activePane, value)
                            "NEW_FILE" -> onCreateFile(activePane, value)
                            "COMPRESS" -> {
                                if (compressFormat == "7Z") {
                                    val sources = activeSelected.toList()
                                    val outName = if (value.endsWith(".7z", true)) value else "$value.7z"
                                    val outPath = File(activePath, outName).absolutePath
                                    tkScope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            ExtraArchiveEngine.create7z(sources, outPath)
                                        }
                                        onStatusNotice(res.message)
                                        if (res.success) {
                                            onClearSelection(activePane)
                                            onRefreshPanes()
                                        }
                                    }
                                } else {
                                    onCompressSelected(activePane, value)
                                }
                            }
                        }
                        dialogMode = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(strings.ok, color = extras.background, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    permissionsTargetPath?.let { target ->
        TkPermissionsDialog(
            targetPath = target,
            onResult = { msg, ok ->
                onStatusNotice(msg)
                if (ok) onRefreshPanes()
            },
            onDismiss = { permissionsTargetPath = null }
        )
    }

    symlinkTargetPath?.let { target ->
        val oppDir = if (activePane == ActivePane.LEFT) uiState.rightPath else uiState.leftPath
        val defaultDir = if (oppDir.isNotBlank() && oppDir != activePath) oppDir else activePath
        TkCreateSymlinkDialog(
            targetPath = target,
            defaultDestDir = defaultDir,
            onResult = { msg, ok ->
                onStatusNotice(msg)
                if (ok) onRefreshPanes()
            },
            onDismiss = { symlinkTargetPath = null }
        )
    }

    propertiesTargetPath?.let { target ->
        TkPropertiesDialog(
            targetPath = target,
            onOpenPermissions = { p -> permissionsTargetPath = p },
            onStatusNotice = onStatusNotice,
            onDismiss = { propertiesTargetPath = null }
        )
    }

    if (showStorageAnalyzer) {
        TkStorageAnalyzerModal(
            rootPath = activePath,
            onLocatePath = { p -> onLocateSearchResult(p) },
            onStatusNotice = onStatusNotice,
            onRefreshPanes = onRefreshPanes,
            onDismiss = { showStorageAnalyzer = false }
        )
    }

    if (showTkCustomize) {
        TkCustomizeLayoutModal(
            prefs = prefs,
            onUpdatePrefs = onUpdatePrefs,
            onDismiss = { showTkCustomize = false }
        )
    }

    if (showRecycleBin) {
        TkRecycleBinModal(
            customWorkspaceDir = prefs.customWorkspaceDir,
            restoreTargetDir = activePath,
            onNotice = onStatusNotice,
            onChanged = onRefreshPanes,
            onDismiss = { showRecycleBin = false }
        )
    }

    fontPreviewPath?.let { fPath ->
        TkFontPreviewModal(
            fontPath = fPath,
            onDismiss = { fontPreviewPath = null }
        )
    }

    if (showFolderCompare) {
        TkFolderCompareModal(
            leftPath = uiState.leftPath,
            rightPath = uiState.rightPath,
            onNotice = onStatusNotice,
            onChanged = onRefreshPanes,
            onDismiss = { showFolderCompare = false }
        )
    }

    integrityReportPair?.let { (archName, report) ->
        TkArchiveIntegrityDialog(
            archiveName = archName,
            report = report,
            onDismiss = { integrityReportPair = null }
        )
    }

    if (showHistoryDialog) {
        val stack = if (activePane == ActivePane.LEFT) leftBackStack else rightBackStack
        val fwd = if (activePane == ActivePane.LEFT) leftFwdStack else rightFwdStack
        Neon3DGlassDialog(
            title = "Directory History",
            subtitle = "${if (activePane == ActivePane.LEFT) "Left" else "Right"} Pane • ${stack.size} visited",
            onDismiss = { showHistoryDialog = false }
        ) {
            if (stack.isEmpty()) {
                Text("No previous directories recorded in this pane yet.", fontSize = 13.sp, color = extras.textMuted)
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(stack.asReversed().mapIndexed { idx, p -> (stack.lastIndex - idx) to p }, key = { "hist_${it.first}_${it.second}" }) { (origIdx, histPath) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    showHistoryDialog = false
                                    while (stack.size > origIdx + 1) stack.removeAt(stack.lastIndex)
                                    val target = stack.removeAt(stack.lastIndex)
                                    fwd.add(activePath)
                                    onNavigatePane(activePane, target)
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(File(histPath).name.ifEmpty { "/" }, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(histPath, fontSize = 10.5.sp, fontFamily = JetBrainsMonoFontFamily, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(
                        onClick = {
                            stack.clear()
                            fwd.clear()
                            showHistoryDialog = false
                            onStatusNotice("Cleared pane history")
                        },
                        modifier = Modifier.height(48.dp)
                    ) { Text("Clear History") }
                    OutlinedButton(onClick = { showHistoryDialog = false }, modifier = Modifier.height(48.dp)) { Text("Close") }
                }
            }
        }
    }

    if (showSyncMenuDialog) {
        val otherPane = if (activePane == ActivePane.LEFT) ActivePane.RIGHT else ActivePane.LEFT
        val otherPath = if (activePane == ActivePane.LEFT) uiState.rightPath else uiState.leftPath
        Neon3DGlassDialog(
            title = "Dual-Pane Sync & Switch",
            subtitle = "Active: ${if (activePane == ActivePane.LEFT) "Left" else "Right"} Pane",
            onDismiss = { showSyncMenuDialog = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        showSyncMenuDialog = false
                        onNavigatePane(otherPane, activePath)
                        onStatusNotice("Synced opposite pane to ${File(activePath).name.ifEmpty { "/" }}")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, tint = extras.background, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sync Other Pane → Current", color = extras.background, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        showSyncMenuDialog = false
                        navigateTracked(activePane, otherPath)
                        onStatusNotice("Matched active pane to opposite directory")
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Match Current ← Other Pane") }
                if (prefs.dualPaneEnabled) {
                    OutlinedButton(
                        onClick = {
                            showSyncMenuDialog = false
                            onSwapWindows()
                            onStatusNotice("Swapped left & right panes")
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Swap Left & Right Panes") }
                }
                OutlinedButton(
                    onClick = {
                        showSyncMenuDialog = false
                        onToggleDualPane()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(if (prefs.dualPaneEnabled) "Switch to Single-Pane Mode" else "Switch to Dual-Pane Mode") }
            }
        }
    }

    if (showNetworkStorage) {
        NetworkStorageModal(
            activeLocalDir = activePath,
            onNotice = onStatusNotice,
            onFilesChanged = onRefreshPanes,
            onDismiss = { showNetworkStorage = false }
        )
    }

    if (showShizukuManager) {
        ShizukuManagerModal(
            activeLocalDir = activePath,
            onFilesChanged = onRefreshPanes,
            onNotice = onStatusNotice,
            onDismiss = { showShizukuManager = false }
        )
    }

    extraArchivePath?.let { archPath ->
        val archFile = remember(archPath) { File(archPath) }
        val otherDir = if (activePane == ActivePane.LEFT) uiState.rightPath else uiState.leftPath
        val is7z = archFile.name.endsWith(".7z", true)
        val isRar = RarVolumeHelper.isRarOrMultiPart(archFile.name)
        val cleanExtractFolder = remember(archFile.name) {
            val lower = archFile.name.lowercase(Locale.US)
            val doubleExt = listOf(".tar.gz", ".tar.bz2", ".tar.xz", ".tar.zst", ".tar.lz4").firstOrNull { lower.endsWith(it) }
            if (doubleExt != null) archFile.name.dropLast(doubleExt.length).ifBlank { "extracted" }
            else archFile.nameWithoutExtension.ifBlank { "extracted" }
        }
        var passwordInput by remember(archPath) { mutableStateOf("") }
        var previewEntries by remember(archPath) { mutableStateOf<List<ExtraArchiveEngine.ExtraEntry>>(emptyList()) }
        var previewErr by remember(archPath) { mutableStateOf<String?>(null) }
        val loadPreview: (String?) -> Unit = { pw ->
            tkScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        if (is7z) ExtraArchiveEngine.list7z(archPath, pw)
                        else ExtraArchiveEngine.listRar(archPath, pw)
                    }
                }
                previewEntries = res.getOrDefault(emptyList())
                previewErr = res.exceptionOrNull()?.message
            }
        }
        LaunchedEffect(archPath) {
            if (is7z || isRar) loadPreview(null)
        }
        Neon3DGlassDialog(
            title = archFile.name,
            subtitle = "${ApkIconLoader.formatMtSize(archFile.length())} • Multi-Format Archive",
            onDismiss = { extraArchivePath = null }
        ) {
            if (is7z || isRar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("extra_archive_password_input")
                    )
                    OutlinedButton(
                        onClick = { loadPreview(passwordInput.ifBlank { null }) },
                        modifier = Modifier.height(48.dp).testTag("extra_archive_unlock_btn")
                    ) { Text("List", fontSize = 12.sp) }
                }
                if (previewErr != null) {
                    Text(previewErr.orEmpty(), fontSize = 11.5.sp, color = extras.warningGlow)
                } else if (previewEntries.isNotEmpty()) {
                    Text("${previewEntries.size} entries", fontSize = 11.5.sp, color = extras.textMuted)
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp)) {
                        items(previewEntries.take(80), key = { it.name }) { en ->
                            Text(
                                text = (if (en.isDirectory) "📁 " else "📄 ") + en.name,
                                fontSize = 11.5.sp,
                                color = extras.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val dest = File(activePath, cleanExtractFolder).absolutePath
                        val pw = passwordInput.ifBlank { null }
                        extraArchivePath = null
                        tkScope.launch {
                            val r = withContext(Dispatchers.IO) {
                                ExtraArchiveEngine.extractAny(archPath, dest, pw)
                            }
                            onStatusNotice(r.message)
                            if (r.success) onRefreshPanes()
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("extra_archive_extract_here_btn")
                ) { Text("Extract Here", fontSize = 12.sp) }
                Button(
                    onClick = {
                        val pw = passwordInput.ifBlank { null }
                        extraArchivePath = null
                        tkScope.launch {
                            val r = withContext(Dispatchers.IO) {
                                ExtraArchiveEngine.extractAny(archPath, otherDir, pw)
                            }
                            onStatusNotice(r.message)
                            if (r.success) onRefreshPanes()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("extra_archive_extract_other_btn")
                ) { Text("Extract →", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }
    }

    payloadInspectPath?.let { pPath ->
        var extractingPartition by remember(pPath) { mutableStateOf<String?>(null) }
        val summary by produceState<PayloadBinInspector.PayloadSummary?>(initialValue = null, pPath) {
            value = withContext(Dispatchers.IO) { PayloadBinInspector.inspect(pPath) }
        }
        Neon3DGlassDialog(
            title = File(pPath).name,
            subtitle = "Android OTA Payload Inspector",
            onDismiss = { payloadInspectPath = null }
        ) {
            val info = summary
            if (info == null) {
                Text("Inspecting CrAU header…", fontSize = 12.5.sp, color = extras.textMuted)
            } else {
                Text(
                    info.message,
                    fontSize = 12.sp,
                    color = if (info.valid) extras.primaryGlow else extras.warningGlow
                )
                if (info.valid) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = extras.surface,
                        modifier = Modifier.fillMaxWidth().border(0.8.dp, extras.border, RoundedCornerShape(6.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Format version: CrAU v${info.formatVersion}", fontSize = 11.5.sp, fontFamily = JetBrainsMonoFontFamily, color = extras.textPrimary)
                            Text("File size: ${ApkIconLoader.formatMtSize(info.fileSizeBytes)}", fontSize = 11.5.sp, fontFamily = JetBrainsMonoFontFamily, color = extras.textPrimary)
                            Text("Manifest size: ${ApkIconLoader.formatMtSize(info.manifestSizeBytes)}", fontSize = 11.5.sp, fontFamily = JetBrainsMonoFontFamily, color = extras.textPrimary)
                            Text("Metadata sig: ${info.metadataSigSizeBytes} B", fontSize = 11.5.sp, fontFamily = JetBrainsMonoFontFamily, color = extras.textMuted)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (info.partitionEntries.isEmpty()) "No partitions found in manifest."
                        else "Partitions (${info.partitionEntries.size}) • Extract to ${File(activePath).name}/",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = extras.textPrimary
                    )
                    if (info.partitionEntries.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                            items(info.partitionEntries, key = { it.name }) { part ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${part.name}.img",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = extras.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(ApkIconLoader.formatMtSize(part.estimatedSizeBytes))
                                                append(" • ${part.opCount} op(s)")
                                                if (!part.isFullExtractable) append(" • delta")
                                            },
                                            fontSize = 10.5.sp,
                                            color = if (part.isFullExtractable) extras.textMuted else extras.warningGlow
                                        )
                                    }
                                    val isThisExtracting = extractingPartition == part.name
                                    OutlinedButton(
                                        enabled = part.isFullExtractable && extractingPartition == null,
                                        onClick = {
                                            val targetDir = activePath
                                            extractingPartition = part.name
                                            tkScope.launch {
                                                val r = withContext(Dispatchers.IO) {
                                                    PayloadBinInspector.extractPartition(pPath, part.name, targetDir)
                                                }
                                                extractingPartition = null
                                                onStatusNotice(r.message)
                                                if (r.success) onRefreshPanes()
                                            }
                                        },
                                        modifier = Modifier.height(48.dp).testTag("payload_extract_${part.name}_btn")
                                    ) {
                                        Text(
                                            when {
                                                isThisExtracting -> "…"
                                                part.isFullExtractable -> "Extract"
                                                else -> "Delta"
                                            },
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                HorizontalDivider(color = extras.border.copy(alpha = 0.25f))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        payloadInspectPath = null
                        onOpenBufferEditor(pPath, EditorKind.HEX)
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("payload_open_hex_btn")
                ) { Text("Hex View", fontSize = 12.sp) }
                Button(
                    onClick = { payloadInspectPath = null },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("payload_close_btn")
                ) { Text("Close", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun MtOverflowMenuRow(
    icon: ImageVector,
    label: String,
    textColor: Color,
    iconTint: Color,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

private fun filterAndSortEntries(
    entries: List<WorkspaceStorageEngine.FileEntry>,
    query: String,
    filter: String,
    sortMode: FileSortMode
): List<WorkspaceStorageEngine.FileEntry> {
    val q = query.trim().lowercase(Locale.US)
    val filtered = entries.filter { e ->
        val matchesQuery = q.isEmpty() || e.name.lowercase(Locale.US).contains(q)
        if (!matchesQuery) return@filter false
        when (filter) {
            "FOLDERS" -> e.isDirectory
            "APK" -> !e.isDirectory && e.extension.lowercase(Locale.US) in setOf("apk", "apks", "xapk", "apkm")
            "ARCHIVE" -> !e.isDirectory && (e.extension.lowercase(Locale.US) in setOf("zip", "aab", "jar", "7z", "rar", "tar", "gz", "bz2", "xz", "zst", "lz4", "tzst", "aar", "cpio") || TarArchiveEngine.isTarOrMultiPart(e.name) || RarVolumeHelper.isRarOrMultiPart(e.name))
            "CODE" -> !e.isDirectory && e.extension.lowercase(Locale.US) in setOf("dex", "xml", "axml", "json", "txt", "py", "php", "html", "htm", "md", "markdown", "css", "js", "java", "kt", "smali", "sh")
            "IMAGE" -> !e.isDirectory && e.extension.lowercase(Locale.US) in IMAGE_THUMB_EXTS
            else -> if (filter.startsWith("EXT:")) {
                val targetExt = filter.removePrefix("EXT:").trimStart('.').lowercase(Locale.US)
                !e.isDirectory && e.extension.lowercase(Locale.US) == targetExt
            } else true
        }
    }
    val dirs = filtered.filter { it.isDirectory }
    val files = filtered.filter { !it.isDirectory }
    val comp: Comparator<WorkspaceStorageEngine.FileEntry> = when (sortMode) {
        FileSortMode.NAME_ASC -> compareBy { it.name.lowercase(Locale.US) }
        FileSortMode.NAME_DESC -> compareByDescending { it.name.lowercase(Locale.US) }
        FileSortMode.DATE_DESC -> compareByDescending { it.lastModified }
        FileSortMode.DATE_ASC -> compareBy { it.lastModified }
        FileSortMode.SIZE_DESC -> compareByDescending { it.sizeBytes }
        FileSortMode.SIZE_ASC -> compareBy { it.sizeBytes }
    }
    return dirs.sortedWith(comp) + files.sortedWith(comp)
}

private data class MtPalette(
    val headerBg: Color,
    val bottomBarBg: Color,
    val bottomBarDivider: Color,
    val activePaneBg: Color,
    val inactivePaneBg: Color,
    val paneDivider: Color,
    val folderTileActive: Color,
    val folderTileInactive: Color,
    val folderGlyphActive: Color,
    val folderGlyphInactive: Color,
    val titleActive: Color,
    val titleInactive: Color,
    val metaActive: Color,
    val metaInactive: Color,
    val barIcon: Color,
    val barIconDisabled: Color,
    val headerIcon: Color,
    val scrollbarThumb: Color
)

private fun mtPaletteFor(extras: com.example.ui.theme.NeonThemeExtras): MtPalette = if (extras.isDark) {
    MtPalette(
        headerBg = extras.surface,
        bottomBarBg = extras.surface,
        bottomBarDivider = extras.border,
        activePaneBg = extras.background,
        inactivePaneBg = extras.surface.copy(alpha = 0.72f),
        paneDivider = extras.border,
        folderTileActive = extras.surfaceElevated,
        folderTileInactive = extras.surface,
        folderGlyphActive = extras.primaryGlow,
        folderGlyphInactive = extras.textMuted,
        titleActive = extras.textPrimary,
        titleInactive = extras.textPrimary.copy(alpha = 0.80f),
        metaActive = extras.textMuted,
        metaInactive = extras.textMuted.copy(alpha = 0.75f),
        barIcon = extras.textMuted,
        barIconDisabled = extras.textMuted.copy(alpha = 0.35f),
        headerIcon = extras.textPrimary,
        scrollbarThumb = extras.primaryGlow.copy(alpha = 0.45f)
    )
} else {
    MtPalette(
        headerBg = Color(0xFFF5F6F8),
        bottomBarBg = Color(0xFFF5F6F8),
        bottomBarDivider = Color(0xFFDCDFE5),
        activePaneBg = Color(0xFFFFFFFF),
        inactivePaneBg = Color(0xFFECEFF3),
        paneDivider = Color(0xFFD6DAE0),
        folderTileActive = Color(0xFFE2E6EC),
        folderTileInactive = Color(0xFFD7DCE4),
        folderGlyphActive = Color(0xFF3E4652),
        folderGlyphInactive = Color(0xFF5E6673),
        titleActive = Color(0xFF1F242C),
        titleInactive = Color(0xFF4B5563),
        metaActive = Color(0xFF6B7280),
        metaInactive = Color(0xFF7D8590),
        barIcon = Color(0xFF4B5563),
        barIconDisabled = Color(0xFFB0B7C3),
        headerIcon = Color(0xFF1F242C),
        scrollbarThumb = Color(0x666B7280)
    )
}

private fun Modifier.mtScrollbar(
    listState: LazyListState,
    thumbColor: Color
): Modifier = drawWithContent {
    drawContent()
    val info = listState.layoutInfo
    val total = info.totalItemsCount
    val visible = info.visibleItemsInfo.size
    if (total <= 0 || visible <= 0 || total <= visible) return@drawWithContent
    val viewportH = size.height
    val firstIdx = listState.firstVisibleItemIndex.toFloat()
    val firstItem = info.visibleItemsInfo.firstOrNull()
    val itemOffsetFraction = if (firstItem != null && firstItem.size > 0) {
        (listState.firstVisibleItemScrollOffset.toFloat() / firstItem.size.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val proportionVisible = (visible.toFloat() / total.toFloat()).coerceIn(0.06f, 1f)
    val thumbH = (viewportH * proportionVisible).coerceAtLeast(28.dp.toPx())
    val maxScrollIdx = (total - visible).coerceAtLeast(1).toFloat()
    val scrollFraction = ((firstIdx + itemOffsetFraction) / maxScrollIdx).coerceIn(0f, 1f)
    val thumbTop = scrollFraction * (viewportH - thumbH)
    val barWidth = 2.5.dp.toPx()
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(size.width - barWidth - 1.dp.toPx(), thumbTop),
        size = Size(barWidth, thumbH),
        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
    )
}

private data class TkRowMetrics(
    val iconSize: Dp,
    val titleSize: TextUnit,
    val titleLineHeight: TextUnit,
    val metaSize: TextUnit,
    val hPad: Dp,
    val vPad: Dp,
    val iconGap: Dp,
    val minRowHeight: Dp
)

private fun tkRowMetricsFor(prefs: AppPreferences, compactMode: Boolean): TkRowMetrics {
    val baseIcon = when (prefs.tkRowDensity) {
        TkRowDensity.COMPACT -> if (compactMode) 27f else 30f
        TkRowDensity.STANDARD -> if (compactMode) 33f else 36f
        TkRowDensity.COMFORTABLE -> if (compactMode) 39f else 42f
    }
    val baseTitle = when (prefs.tkRowDensity) {
        TkRowDensity.COMPACT -> if (compactMode) 11.8f else 12.6f
        TkRowDensity.STANDARD -> if (compactMode) 13.0f else 14.0f
        TkRowDensity.COMFORTABLE -> if (compactMode) 14.2f else 15.2f
    }
    val baseMeta = when (prefs.tkRowDensity) {
        TkRowDensity.COMPACT -> if (compactMode) 9.0f else 9.8f
        TkRowDensity.STANDARD -> if (compactMode) 10.2f else 11.2f
        TkRowDensity.COMFORTABLE -> if (compactMode) 11.0f else 12.0f
    }
    val vPad = when (prefs.tkRowDensity) {
        TkRowDensity.COMPACT -> 3.5.dp
        TkRowDensity.STANDARD -> if (compactMode) 5.5.dp else 6.5.dp
        TkRowDensity.COMFORTABLE -> 8.dp
    }
    val iconDp = (baseIcon * prefs.tkIconScale).coerceIn(22f, 52f).dp
    val titleSp = (baseTitle * prefs.tkFontScale).coerceIn(10f, 18.5f)
    val metaSp = (baseMeta * prefs.tkFontScale).coerceIn(8.5f, 14f)
    val minH = when (prefs.tkRowDensity) {
        TkRowDensity.COMPACT -> 40.dp
        TkRowDensity.STANDARD -> 48.dp
        TkRowDensity.COMFORTABLE -> 56.dp
    }
    return TkRowMetrics(
        iconSize = iconDp,
        titleSize = titleSp.sp,
        titleLineHeight = (titleSp * 1.24f).sp,
        metaSize = metaSp.sp,
        hPad = if (compactMode) 8.dp else 12.dp,
        vPad = vPad,
        iconGap = if (compactMode) 9.dp else 12.dp,
        minRowHeight = minH
    )
}

private val tkPermCache = java.util.concurrent.ConcurrentHashMap<String, String>()

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilePaneList(
    pane: ActivePane,
    path: String,
    entries: List<WorkspaceStorageEngine.FileEntry>,
    selectedPaths: Set<String>,
    highlightedPath: String?,
    isActive: Boolean,
    emptyText: String,
    compactMode: Boolean,
    metrics: TkRowMetrics = TkRowMetrics(34.dp, 13.sp, 16.sp, 10.2.sp, 8.dp, 6.dp, 10.dp, 48.dp),
    prefs: AppPreferences = AppPreferences(),
    modifier: Modifier = Modifier,
    onActivate: () -> Unit,
    onNavigateUp: () -> Unit,
    onEntryClick: (WorkspaceStorageEngine.FileEntry) -> Unit,
    onEntryLongClick: (WorkspaceStorageEngine.FileEntry) -> Unit,
    onEntryIconClick: (WorkspaceStorageEngine.FileEntry) -> Unit = onEntryLongClick
) {
    val extras = LocalNeonExtras.current
    val palette = remember(extras) { mtPaletteFor(extras) }
    val iconSize = metrics.iconSize
    val showParentRow = path != "/" && path.isNotEmpty()
    val paneBg = if (isActive) palette.activePaneBg else palette.inactivePaneBg
    val folderTile = if (isActive) palette.folderTileActive else palette.folderTileInactive
    val folderGlyph = if (isActive) palette.folderGlyphActive else palette.folderGlyphInactive
    val titleColor = if (isActive) palette.titleActive else palette.titleInactive
    val metaColor = if (isActive) palette.metaActive else palette.metaInactive
    val listState = rememberLazyListState()

    Column(
        modifier = modifier
            .background(paneBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onActivate
            )
    ) {
        // Subtle 2dp active pane top accent strip in dual-pane mode
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (isActive && compactMode) extras.primaryGlow else Color.Transparent)
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(
                    if (isActive) Modifier.mtScrollbar(listState, palette.scrollbarThumb)
                    else Modifier
                )
        ) {
            if (showParentRow) {
                item(key = "parent_row_${pane.name}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = metrics.minRowHeight)
                            .clickable(onClick = onNavigateUp)
                            .padding(horizontal = metrics.hPad, vertical = metrics.vPad)
                            .testTag("pane_up_${pane.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MtFolderIcon(
                            color = folderGlyph,
                            sizeDp = iconSize,
                            tileColor = folderTile
                        )
                        Spacer(modifier = Modifier.width(metrics.iconGap))
                        Text(
                            text = "..",
                            fontSize = metrics.titleSize,
                            fontWeight = FontWeight.Medium,
                            color = titleColor
                        )
                    }
                }
            }

            if (entries.isEmpty()) {
                item(key = "empty_${pane.name}") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emptyText, fontSize = 11.5.sp, color = metaColor)
                    }
                }
            } else {
                items(
                    items = entries,
                    key = { it.path },
                    contentType = { if (it.isDirectory) "dir" else it.extension.ifEmpty { "file" } }
                ) { entry ->
                    val isSelected = entry.path in selectedPaths
                    val isHighlighted = highlightedPath != null && entry.path == highlightedPath
                    val rowBg = when {
                        isSelected -> extras.primaryGlow.copy(alpha = 0.22f)
                        isHighlighted -> extras.successGlow.copy(alpha = 0.18f)
                        else -> Color.Transparent
                    }

                    val permBadge = if (!prefs.tkShowPermissionBadge) {
                        ""
                    } else {
                        val permCacheKey = "${entry.path}:${entry.lastModified}:${entry.isDirectory}"
                        val resolvedBadge by produceState(
                            initialValue = tkPermCache[permCacheKey].orEmpty(),
                            key1 = permCacheKey
                        ) {
                            val cached = tkPermCache[permCacheKey]
                            if (cached != null) {
                                value = cached
                            } else {
                                val resolved = withContext(Dispatchers.IO) {
                                    FileAttributesEngine.formatShortRwxForRow(entry.path, entry.isDirectory)
                                }
                                if (tkPermCache.size > 800) tkPermCache.clear()
                                tkPermCache[permCacheKey] = resolved
                                value = resolved
                            }
                        }
                        resolvedBadge
                    }

                    val rowInteraction = remember(entry.path) { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = metrics.minRowHeight)
                            .background(rowBg)
                            .then(
                                if (isHighlighted) Modifier.border(0.8.dp, extras.successGlow.copy(alpha = 0.7f))
                                else Modifier
                            )
                            .combinedClickable(
                                interactionSource = rowInteraction,
                                indication = androidx.compose.foundation.LocalIndication.current,
                                onClick = { onEntryClick(entry) },
                                onLongClick = { onEntryLongClick(entry) }
                            )
                            .padding(
                                horizontal = metrics.hPad,
                                vertical = metrics.vPad
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Tapping the icon directly toggles selection (MT Manager ergonomics)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(iconSize)
                                .clickable { onEntryIconClick(entry) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (entry.isDirectory) {
                                MtFolderIcon(
                                    color = if (isSelected) extras.primaryGlow else folderGlyph,
                                    sizeDp = iconSize,
                                    folderName = entry.name,
                                    tileColor = folderTile
                                )
                            } else {
                                FileTypeIconOrThumbnail(entry = entry, sizeDp = iconSize)
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(15.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(extras.primaryGlow),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = extras.background,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(metrics.iconGap))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                fontSize = metrics.titleSize,
                                lineHeight = metrics.titleLineHeight,
                                fontWeight = FontWeight.Normal,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = remember(entry.lastModified, entry.sizeBytes, entry.isDirectory, prefs.tkShowFileDate, prefs.tkShowFileSize, permBadge) {
                                buildString {
                                    if (prefs.tkShowFileDate) {
                                        append(ApkIconLoader.formatMtDate(entry.lastModified))
                                    }
                                    if (prefs.tkShowFileSize && !entry.isDirectory) {
                                        if (isNotEmpty()) append("  ")
                                        append(ApkIconLoader.formatMtSize(entry.sizeBytes))
                                    }
                                    if (permBadge.isNotEmpty()) {
                                        if (isNotEmpty()) append("  ")
                                        append(permBadge)
                                    }
                                }
                            }
                            if (meta.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(1.dp))
                                Text(
                                    text = meta,
                                    fontSize = metrics.metaSize,
                                    color = metaColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class VirtualEntryTarget(
    val pane: ActivePane,
    val apkPath: String,
    val displayName: String,
    val fullEntryPath: String,
    val isFolder: Boolean,
    val sizeBytes: Long,
    val compressedBytes: Long = 0L,
    val crc32: Long = 0L,
    val method: Int = -1,
    val timeMs: Long = 0L
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VirtualApkPaneList(
    state: VirtualApkState,
    isActive: Boolean,
    compactMode: Boolean,
    sortMode: FileSortMode = FileSortMode.NAME_ASC,
    metrics: TkRowMetrics = TkRowMetrics(32.dp, 13.sp, 16.sp, 10.sp, 8.dp, 5.dp, 10.dp, 48.dp),
    prefs: AppPreferences = AppPreferences(),
    modifier: Modifier = Modifier,
    onActivate: () -> Unit,
    onNavigateFolder: (String) -> Unit,
    onExitApk: () -> Unit,
    onFunction: () -> Unit,
    onViewInspect: () -> Unit,
    onInstall: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onEntryLongClick: (VirtualEntryTarget) -> Unit
) {
    val extras = LocalNeonExtras.current
    val palette = remember(extras) { mtPaletteFor(extras) }
    val iconSize = metrics.iconSize
    val prefix = state.currentFolderPrefix
    val paneBg = if (isActive) palette.activePaneBg else palette.inactivePaneBg
    val folderTile = if (isActive) palette.folderTileActive else palette.folderTileInactive
    val folderGlyph = if (isActive) palette.folderGlyphActive else palette.folderGlyphInactive
    val titleColor = if (isActive) palette.titleActive else palette.titleInactive
    val metaColor = if (isActive) palette.metaActive else palette.metaInactive
    val listState = rememberLazyListState()

    val childRows = remember(state.allEntries, prefix, sortMode) {
        val folderSizes = linkedMapOf<String, Long>()
        val folderTimes = linkedMapOf<String, Long>()
        val files = mutableListOf<com.example.core.ZipArchiveEngine.ArchiveEntryInfo>()
        for (e in state.allEntries) {
            if (!e.name.startsWith(prefix)) continue
            val rest = e.name.removePrefix(prefix)
            if (rest.isEmpty()) continue
            val slash = rest.indexOf('/')
            if (slash >= 0) {
                val f = rest.substring(0, slash)
                if (f.isNotEmpty()) {
                    folderSizes[f] = (folderSizes[f] ?: 0L) + if (!e.isDirectory) e.sizeBytes.coerceAtLeast(0L) else 0L
                    val prevTime = folderTimes[f] ?: 0L
                    if (e.time > prevTime) folderTimes[f] = e.time
                }
            } else if (!e.isDirectory) {
                files.add(e)
            }
        }
        val rawFolders = folderSizes.keys.map { name -> Triple(name, folderSizes[name] ?: 0L, folderTimes[name] ?: 0L) }
        val sortedFolders = when (sortMode) {
            FileSortMode.NAME_ASC -> rawFolders.sortedBy { it.first.lowercase(Locale.US) }
            FileSortMode.NAME_DESC -> rawFolders.sortedByDescending { it.first.lowercase(Locale.US) }
            FileSortMode.DATE_DESC -> rawFolders.sortedByDescending { it.third }
            FileSortMode.DATE_ASC -> rawFolders.sortedBy { it.third }
            FileSortMode.SIZE_DESC -> rawFolders.sortedByDescending { it.second }
            FileSortMode.SIZE_ASC -> rawFolders.sortedBy { it.second }
        }
        val sortedFiles = when (sortMode) {
            FileSortMode.NAME_ASC -> files.sortedBy { it.name.removePrefix(prefix).lowercase(Locale.US) }
            FileSortMode.NAME_DESC -> files.sortedByDescending { it.name.removePrefix(prefix).lowercase(Locale.US) }
            FileSortMode.DATE_DESC -> files.sortedByDescending { it.time }
            FileSortMode.DATE_ASC -> files.sortedBy { it.time }
            FileSortMode.SIZE_DESC -> files.sortedByDescending { it.sizeBytes }
            FileSortMode.SIZE_ASC -> files.sortedBy { it.sizeBytes }
        }
        sortedFolders to sortedFiles
    }
    val folders = childRows.first
    val files = childRows.second

    Column(
        modifier = modifier
            .background(paneBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onActivate
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (isActive && compactMode) extras.primaryGlow else Color.Transparent)
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(
                    if (isActive) Modifier.mtScrollbar(listState, palette.scrollbarThumb)
                    else Modifier
                )
        ) {
            item(key = "vapk_up") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = metrics.minRowHeight)
                        .clickable {
                            if (prefix.isEmpty()) {
                                onExitApk()
                            } else {
                                val trimmed = prefix.trimEnd('/')
                                val slash = trimmed.lastIndexOf('/')
                                onNavigateFolder(if (slash >= 0) trimmed.substring(0, slash + 1) else "")
                            }
                        }
                        .padding(horizontal = metrics.hPad, vertical = metrics.vPad),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MtFolderIcon(color = folderGlyph, sizeDp = iconSize, tileColor = folderTile)
                    Spacer(Modifier.width(metrics.iconGap))
                    Text("..", fontSize = metrics.titleSize, fontWeight = FontWeight.Medium, color = titleColor)
                }
            }
            items(folders, key = { "dir_$prefix${it.first}" }) { (folder, totalSize, latestTime) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = metrics.minRowHeight)
                        .combinedClickable(
                            onClick = { onNavigateFolder("$prefix$folder/") },
                            onLongClick = {
                                onEntryLongClick(
                                    VirtualEntryTarget(
                                        pane = ActivePane.LEFT,
                                        apkPath = state.apkPath,
                                        displayName = folder,
                                        fullEntryPath = "$prefix$folder/",
                                        isFolder = true,
                                        sizeBytes = totalSize,
                                        timeMs = latestTime
                                    )
                                )
                            }
                        )
                        .padding(horizontal = metrics.hPad, vertical = metrics.vPad),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MtFolderIcon(color = folderGlyph, sizeDp = iconSize, folderName = folder, tileColor = folderTile)
                    Spacer(Modifier.width(metrics.iconGap))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder,
                            fontSize = metrics.titleSize,
                            lineHeight = metrics.titleLineHeight,
                            fontWeight = FontWeight.Normal,
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaText = buildString {
                            if (prefs.tkShowFileDate && latestTime > 0L) append(ApkIconLoader.formatMtDate(latestTime))
                            if (prefs.tkShowFileSize && totalSize > 0L) {
                                if (isNotEmpty()) append("  ")
                                append(ApkIconLoader.formatMtSize(totalSize))
                            }
                        }
                        if (metaText.isNotEmpty()) {
                            Text(
                                text = metaText,
                                fontSize = metrics.metaSize,
                                color = metaColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            items(files, key = { it.name }) { entry ->
                val shortName = entry.name.removePrefix(prefix)
                val isModified = entry.name in state.updatedDexEntries
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = metrics.minRowHeight)
                        .background(if (isModified) extras.successGlow.copy(alpha = 0.14f) else Color.Transparent)
                        .combinedClickable(
                            onClick = { onOpenEntry(entry.name) },
                            onLongClick = {
                                onEntryLongClick(
                                    VirtualEntryTarget(
                                        pane = ActivePane.LEFT,
                                        apkPath = state.apkPath,
                                        displayName = shortName,
                                        fullEntryPath = entry.name,
                                        isFolder = false,
                                        sizeBytes = entry.sizeBytes,
                                        compressedBytes = entry.compressedBytes,
                                        crc32 = entry.crc32,
                                        method = entry.method,
                                        timeMs = entry.time
                                    )
                                )
                            }
                        )
                        .padding(horizontal = metrics.hPad, vertical = metrics.vPad),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MtFileTypeBadge(fileName = shortName, sizeDp = iconSize)
                    Spacer(Modifier.width(metrics.iconGap))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shortName,
                            fontSize = metrics.titleSize,
                            lineHeight = metrics.titleLineHeight,
                            fontWeight = FontWeight.Normal,
                            color = if (isModified) extras.successGlow else titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val fileMeta = buildString {
                            if (prefs.tkShowFileDate && entry.time > 0L) {
                                append(ApkIconLoader.formatMtDate(entry.time))
                            }
                            if (prefs.tkShowFileSize) {
                                if (isNotEmpty()) append("  ")
                                append(ApkIconLoader.formatMtSize(entry.sizeBytes))
                            }
                            if (isModified) append(" • UPDATED")
                        }
                        if (fileMeta.isNotEmpty()) {
                            Text(
                                text = fileMeta,
                                fontSize = metrics.metaSize,
                                color = if (isModified) extras.successGlow else metaColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileTypeIconOrThumbnail(
    entry: WorkspaceStorageEngine.FileEntry,
    sizeDp: androidx.compose.ui.unit.Dp
) {
    val ext = entry.extension
    when {
        ext == "apk" -> ApkFileBadgeIcon(
            filePath = entry.path,
            fileSize = entry.sizeBytes,
            lastModified = entry.lastModified,
            isSplitBundle = false,
            sizeDp = sizeDp
        )
        ext in SPLIT_BUNDLE_EXTS -> ApkFileBadgeIcon(
            filePath = entry.path,
            fileSize = entry.sizeBytes,
            lastModified = entry.lastModified,
            isSplitBundle = true,
            sizeDp = sizeDp
        )
        ext in IMAGE_THUMB_EXTS -> ImageThumbnailBadge(
            filePath = entry.path,
            fileSize = entry.sizeBytes,
            lastModified = entry.lastModified,
            sizeDp = sizeDp
        )
        ext in AUDIO_THUMB_EXTS -> AudioThumbnailBadge(
            filePath = entry.path,
            fileSize = entry.sizeBytes,
            lastModified = entry.lastModified,
            sizeDp = sizeDp
        )
        else -> MtFileTypeBadge(fileName = entry.name, sizeDp = sizeDp)
    }
}

private val SPLIT_BUNDLE_EXTS = setOf("apks", "xapk", "apkm")
private val IMAGE_THUMB_EXTS = setOf("png", "jpg", "jpeg", "webp", "bmp", "gif")
private val AUDIO_THUMB_EXTS = setOf("mp3", "wav", "ogg", "m4a", "flac", "aac", "opus")
private val WEB_DOC_EXTS = setOf("html", "htm", "md", "markdown")
private val ARCHIVE_PICKER_EXTS = setOf("apk", "zip", "jar")

@Composable
private fun SheetSectionHeader(title: String) {
    val extras = LocalNeonExtras.current
    Text(
        text = title,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = extras.primaryGlow,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
    )
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val extras = LocalNeonExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = extras.primaryGlow, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val CLASSES_DEX_REGEX = Regex("^classes[0-9]*\\.dex$")

