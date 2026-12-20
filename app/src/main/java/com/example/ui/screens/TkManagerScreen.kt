package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewColumn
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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.WorkspaceStorageEngine
import com.example.data.AppPreferences
import com.example.data.BookmarkRecord
import com.example.i18n.AppStrings
import com.example.ui.components.ApkFileBadgeIcon
import com.example.ui.components.ApkIconLoader
import com.example.ui.components.ImageThumbnailBadge
import com.example.ui.components.MtDexIcon
import com.example.ui.components.MtFileTypeBadge
import com.example.ui.components.MtFolderIcon
import com.example.ui.components.Neon3DCard
import com.example.ui.components.Neon3DGlassDialog
import com.example.ui.components.ProceduralBadge
import com.example.ui.components.ZipArchiveBadgeIcon
import com.example.ui.components.mtPressScale
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.ActivePane
import com.example.viewmodel.EditorKind
import com.example.viewmodel.MainUiState
import com.example.viewmodel.VirtualApkState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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
    leftVirtualApk: VirtualApkState? = null,
    rightVirtualApk: VirtualApkState? = null,
    onVirtualApkNavigate: (ActivePane, String) -> Unit = { _, _ -> },
    onVirtualApkClose: (ActivePane) -> Unit = {},
    onVirtualApkFunction: (String) -> Unit = {},
    onVirtualApkOpenManifest: (String) -> Unit = {},
    onVirtualApkOpenDex: (String, String) -> Unit = { _, _ -> },
    onVirtualApkOpenArsc: (String) -> Unit = {},
    onVirtualApkOpenXml: (String, String) -> Unit = { _, _ -> },
    onVirtualApkOpenBuffer: (String, String) -> Unit = { _, _ -> }
) {
    val extras = LocalNeonExtras.current
    var activeActionEntry by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var contextMenuEntry by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var addTargetPickerSource by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var dialogMode by remember { mutableStateOf<String?>(null) } // "CREATE_CHOICE", "NEW_FOLDER", "NEW_FILE", "RENAME", "COMPRESS", "QUICK_FOLDERS"
    var dialogInput by remember { mutableStateOf("") }
    var renameTargetPath by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }

    // Per-pane session navigation history for MT-style ‹ Back / › Forward arrows
    val leftBackStack = remember { mutableStateListOf<String>() }
    val leftFwdStack = remember { mutableStateListOf<String>() }
    val rightBackStack = remember { mutableStateListOf<String>() }
    val rightFwdStack = remember { mutableStateListOf<String>() }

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
    val activeEntries = if (activePane == ActivePane.LEFT) uiState.leftEntries else uiState.rightEntries
    val activeSelected = if (activePane == ActivePane.LEFT) uiState.leftSelectedPaths else uiState.rightSelectedPaths

    val folderCount = remember(activeEntries) { activeEntries.count { it.isDirectory } }
    val fileCount = remember(activeEntries) { activeEntries.size - folderCount }
    val diskUsage by produceState(
        initialValue = if (activePath.isNotEmpty()) ApkIconLoader.getMemoryCachedDiskUsage(activePath) else "",
        key1 = activePath
    ) {
        if (activePath.isEmpty()) return@produceState
        value = withContext(Dispatchers.IO) { ApkIconLoader.formatDiskUsage(activePath) }
    }

    val activeDisplayPath = remember(activePath) {
        if (activePath.endsWith("/")) activePath else "$activePath/"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.background)
    ) {
        // Single crisp MT Manager-style Header Bar (56dp, NO duplicate header or double badges!)
        Surface(
            color = extras.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(54.dp)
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
                        tint = extras.textPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .clickable { dialogMode = "QUICK_FOLDERS" }
                ) {
                    Text(
                        text = activeDisplayPath,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = extras.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("Folders: ").append(folderCount)
                            append("  Files: ").append(fileCount)
                            if (diskUsage.isNotEmpty()) {
                                append("  Disk: ").append(diskUsage)
                            }
                        },
                        fontSize = 10.5.sp,
                        color = extras.textMuted,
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
                            tint = extras.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (uiState.rootAvailable) strings.rootAvailable else strings.rootUnavailable,
                                    color = if (uiState.rootAvailable) extras.successGlow else extras.primaryGlow,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (uiState.rootAvailable) Icons.Filled.Shield else Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (uiState.rootAvailable) extras.successGlow else extras.primaryGlow
                                )
                            },
                            onClick = { showOverflowMenu = false }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(if (prefs.dualPaneEnabled) strings.singlePane else strings.dualPane) },
                            leadingIcon = { Icon(Icons.Filled.ViewColumn, contentDescription = null) },
                            onClick = { showOverflowMenu = false; onToggleDualPane() }
                        )
                        DropdownMenuItem(
                            text = { Text("Quick Folders & Bookmarks") },
                            leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                            onClick = { showOverflowMenu = false; dialogMode = "QUICK_FOLDERS" }
                        )
                        DropdownMenuItem(
                            text = { Text("Select All") },
                            leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null) },
                            onClick = { showOverflowMenu = false; onSelectAll(activePane) }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.bookmarkPath) },
                            leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                            onClick = { showOverflowMenu = false; onBookmarkPath(activePath) }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.initWorkspace) },
                            leadingIcon = { Icon(Icons.Filled.Storage, contentDescription = null) },
                            onClick = { showOverflowMenu = false; onInitWorkspace() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.cleanTemp) },
                            leadingIcon = { Icon(Icons.Filled.CleaningServices, contentDescription = null) },
                            onClick = { showOverflowMenu = false; onCleanTemp() }
                        )
                        DropdownMenuItem(
                            text = { Text("Refresh") },
                            leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                            onClick = { showOverflowMenu = false; onRefreshPanes() }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = extras.border.copy(alpha = 0.7f), thickness = 0.8.dp)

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

        // Edge-to-Edge MT-Style Dual / Single Pane Area
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (!prefs.dualPaneEnabled) {
                val isLeft = activePane == ActivePane.LEFT
                val activeVirtual = if (isLeft) leftVirtualApk else rightVirtualApk
                if (activeVirtual != null) {
                    VirtualApkPaneList(
                        state = activeVirtual,
                        isActive = true,
                        compactMode = false,
                        modifier = Modifier.fillMaxSize(),
                        onActivate = {},
                        onNavigateFolder = { prefix -> onVirtualApkNavigate(activePane, prefix) },
                        onExitApk = { onVirtualApkClose(activePane) },
                        onFunction = { onVirtualApkFunction(activeVirtual.apkPath) },
                        onViewInspect = { onInspectApk(activeVirtual.apkPath) },
                        onInstall = { onInstallApk(activeVirtual.apkPath) },
                        onOpenManifest = { onVirtualApkOpenManifest(activeVirtual.apkPath) },
                        onOpenDex = { dex -> onVirtualApkOpenDex(activeVirtual.apkPath, dex) },
                        onOpenArsc = { onVirtualApkOpenArsc(activeVirtual.apkPath) },
                        onOpenXml = { entry -> onVirtualApkOpenXml(activeVirtual.apkPath, entry) },
                        onOpenBuffer = { entry -> onVirtualApkOpenBuffer(activeVirtual.apkPath, entry) }
                    )
                } else {
                    FilePaneList(
                        pane = activePane,
                        path = if (isLeft) uiState.leftPath else uiState.rightPath,
                        entries = if (isLeft) uiState.leftEntries else uiState.rightEntries,
                        selectedPaths = activeSelected,
                        highlightedPath = uiState.highlightedFilePath,
                        isActive = true,
                        emptyText = strings.emptyFolder,
                        compactMode = false,
                        modifier = Modifier.fillMaxSize(),
                        onActivate = {},
                        onNavigateUp = { onNavigateUp(activePane) },
                        onEntryClick = { entry ->
                            if (activeSelected.isNotEmpty()) {
                                onToggleSelect(activePane, entry.path)
                            } else if (entry.isDirectory) {
                                navigateTracked(activePane, entry.path)
                            } else {
                                when (entry.extension.lowercase(Locale.US)) {
                                    "apk" -> onApkTapInfo(entry.path)
                                    "dex" -> onPromptDexOpenWith(entry.path)
                                    "arsc" -> onPromptArscOpenWith(entry.path)
                                    "html", "htm" -> onPromptHtmlFunctions(entry.path)
                                    else -> activeActionEntry = activePane to entry
                                }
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
                val ratio = prefs.dualPaneSplitRatio.coerceIn(0.40f, 0.60f)
                Row(modifier = Modifier.fillMaxSize()) {
                    if (leftVirtualApk != null) {
                        VirtualApkPaneList(
                            state = leftVirtualApk,
                            isActive = activePane == ActivePane.LEFT,
                            compactMode = true,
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
                            onOpenManifest = { onVirtualApkOpenManifest(leftVirtualApk.apkPath) },
                            onOpenDex = { dex -> onVirtualApkOpenDex(leftVirtualApk.apkPath, dex) },
                            onOpenArsc = { onVirtualApkOpenArsc(leftVirtualApk.apkPath) },
                            onOpenXml = { entry -> onVirtualApkOpenXml(leftVirtualApk.apkPath, entry) },
                            onOpenBuffer = { entry -> onVirtualApkOpenBuffer(leftVirtualApk.apkPath, entry) }
                        )
                    } else {
                        FilePaneList(
                            pane = ActivePane.LEFT,
                            path = uiState.leftPath,
                            entries = uiState.leftEntries,
                            selectedPaths = uiState.leftSelectedPaths,
                            highlightedPath = uiState.highlightedFilePath,
                            isActive = activePane == ActivePane.LEFT,
                            emptyText = strings.emptyFolder,
                            compactMode = true,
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
                                    when (entry.extension.lowercase(Locale.US)) {
                                        "apk" -> onApkTapInfo(entry.path)
                                        "dex" -> onPromptDexOpenWith(entry.path)
                                        "arsc" -> onPromptArscOpenWith(entry.path)
                                        "html", "htm" -> onPromptHtmlFunctions(entry.path)
                                        else -> activeActionEntry = ActivePane.LEFT to entry
                                    }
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
                    // Crisp subtle 1dp MT Manager divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(extras.border)
                    )
                    if (rightVirtualApk != null) {
                        VirtualApkPaneList(
                            state = rightVirtualApk,
                            isActive = activePane == ActivePane.RIGHT,
                            compactMode = true,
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
                            onOpenManifest = { onVirtualApkOpenManifest(rightVirtualApk.apkPath) },
                            onOpenDex = { dex -> onVirtualApkOpenDex(rightVirtualApk.apkPath, dex) },
                            onOpenArsc = { onVirtualApkOpenArsc(rightVirtualApk.apkPath) },
                            onOpenXml = { entry -> onVirtualApkOpenXml(rightVirtualApk.apkPath, entry) },
                            onOpenBuffer = { entry -> onVirtualApkOpenBuffer(rightVirtualApk.apkPath, entry) }
                        )
                    } else {
                        FilePaneList(
                            pane = ActivePane.RIGHT,
                            path = uiState.rightPath,
                            entries = uiState.rightEntries,
                            selectedPaths = uiState.rightSelectedPaths,
                            highlightedPath = uiState.highlightedFilePath,
                            isActive = activePane == ActivePane.RIGHT,
                            emptyText = strings.emptyFolder,
                            compactMode = true,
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
                                    when (entry.extension.lowercase(Locale.US)) {
                                        "apk" -> onApkTapInfo(entry.path)
                                        "dex" -> onPromptDexOpenWith(entry.path)
                                        "arsc" -> onPromptArscOpenWith(entry.path)
                                        "html", "htm" -> onPromptHtmlFunctions(entry.path)
                                        else -> activeActionEntry = ActivePane.RIGHT to entry
                                    }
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

        // Ultra-Clean MT Manager Bottom Icon Bar (48dp)
        if (prefs.showBottomQuickBar) {
            HorizontalDivider(color = extras.border.copy(alpha = 0.7f), thickness = 0.8.dp)
            Surface(
                color = extras.surface,
                modifier = Modifier.fillMaxWidth()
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
                            Icon(Icons.Filled.ContentCopy, contentDescription = strings.copyToOtherPane, tint = extras.textPrimary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onMoveOther(activePane) }) {
                            Icon(Icons.Filled.DriveFileMove, contentDescription = strings.moveToOtherPane, tint = extras.textPrimary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = {
                            dialogInput = "archive_${System.currentTimeMillis() / 1000}"
                            dialogMode = "COMPRESS"
                        }) {
                            Icon(Icons.Filled.FolderZip, contentDescription = strings.compressZip, tint = extras.textPrimary, modifier = Modifier.size(20.dp))
                        }
                        if (activeSelected.size == 1) {
                            IconButton(onClick = {
                                renameTargetPath = activeSelected.first()
                                dialogInput = File(renameTargetPath).name
                                dialogMode = "RENAME"
                            }) {
                                Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = strings.rename, tint = extras.textPrimary, modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(onClick = { onDeleteSelected(activePane) }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.deleteItem, tint = extras.warningGlow, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = { onClearSelection(activePane) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear Selection", tint = extras.textMuted, modifier = Modifier.size(20.dp))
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
                        val canGoFwd = if (activePane == ActivePane.LEFT) leftFwdStack.isNotEmpty() else rightFwdStack.isNotEmpty()
                        IconButton(
                            onClick = { goHistoryBack(activePane) },
                            modifier = Modifier.weight(1f).testTag("mt_bar_back_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Back",
                                tint = extras.textPrimary,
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
                                tint = if (canGoFwd) extras.textPrimary else extras.textMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        IconButton(
                            onClick = { dialogMode = "CREATE_CHOICE" },
                            modifier = Modifier.weight(1f).testTag("plus_create_btn")
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "Create File or Folder",
                                tint = extras.textPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (prefs.dualPaneEnabled) {
                                    val other = if (activePane == ActivePane.LEFT) ActivePane.RIGHT else ActivePane.LEFT
                                    onSetActivePane(other)
                                } else {
                                    onToggleDualPane()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("mt_bar_switch_pane_btn")
                        ) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                contentDescription = "Switch Active Pane",
                                tint = extras.textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { onNavigateUp(activePane) },
                            modifier = Modifier.weight(1f).testTag("mt_bar_up_btn")
                        ) {
                            Icon(
                                Icons.Filled.ArrowUpward,
                                contentDescription = "Parent Directory",
                                tint = extras.textPrimary,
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
        val otherPaneEntries = if (pane == ActivePane.LEFT) uiState.rightEntries else uiState.leftEntries
        val otherPaneArchives = otherPaneEntries.filter {
            !it.isDirectory && it.extension.lowercase(Locale.US) in setOf("apk", "zip", "jar")
        }
        MtLongPressContextMenuDialog(
            entry = entry,
            onAdd = {
                contextMenuEntry = null
                if (!entry.isDirectory && otherPaneArchives.isNotEmpty()) {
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
                when (entry.extension.lowercase(Locale.US)) {
                    "apk" -> onApkTapInfo(entry.path)
                    "dex" -> onPromptDexOpenWith(entry.path)
                    "arsc" -> onPromptArscOpenWith(entry.path)
                    "html", "htm" -> onPromptHtmlFunctions(entry.path)
                    else -> activeActionEntry = pane to entry
                }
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
                else onShowHashes(entry.path)
            },
            onShare = {
                contextMenuEntry = null
                if (!entry.isDirectory) onShareFile(entry.path)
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
            onDismiss = { contextMenuEntry = null }
        )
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
            val isHtml = ext == "html" || ext == "htm"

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
                    SheetActionRow(Icons.Filled.Language, "Web Functions (EDIT / Offline PREVIEW)") {
                        activeActionEntry = null
                        onPromptHtmlFunctions(entry.path)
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
                SheetActionRow(Icons.Filled.Info, strings.hashesAndInfo) {
                    activeActionEntry = null
                    onShowHashes(entry.path)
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
        val shortcuts = listOf(
            "TK Managerv0" to rootDir,
            "apks" to File(rootDir, "apks").absolutePath,
            "Merged" to File(rootDir, "Merged").absolutePath,
            "Signed" to File(rootDir, "Signed").absolutePath,
            "Extracted" to File(rootDir, "Extracted").absolutePath,
            "Compressed" to File(rootDir, "Compressed").absolutePath,
            "Projects" to File(rootDir, "Projects").absolutePath,
            "keystore" to File(rootDir, "keystore").absolutePath
        )
        Neon3DGlassDialog(
            title = "Quick Folders & Bookmarks",
            subtitle = "Target: ${if (activePane == ActivePane.LEFT) "Left Pane" else "Right Pane"}",
            onDismiss = { dialogMode = null }
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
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
                    item {
                        HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 4.dp))
                        SheetSectionHeader("BOOKMARKS")
                    }
                    items(bookmarks, key = { "bm_" + it.path }) { bm ->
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
        }
    } else if (dialogMode == "RENAME") {
        MtRenameDialog(
            initialName = dialogInput,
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
            title = title,
            subtitle = activePath,
            onDismiss = { dialogMode = null }
        ) {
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
                        when (mode) {
                            "NEW_FOLDER" -> onCreateFolder(activePane, value)
                            "NEW_FILE" -> onCreateFile(activePane, value)
                            "COMPRESS" -> onCompressSelected(activePane, value)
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
}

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
    modifier: Modifier = Modifier,
    onActivate: () -> Unit,
    onNavigateUp: () -> Unit,
    onEntryClick: (WorkspaceStorageEngine.FileEntry) -> Unit,
    onEntryLongClick: (WorkspaceStorageEngine.FileEntry) -> Unit,
    onEntryIconClick: (WorkspaceStorageEngine.FileEntry) -> Unit = onEntryLongClick
) {
    val extras = LocalNeonExtras.current
    val iconSize = if (compactMode) 30.dp else 34.dp
    val showParentRow = path != "/" && path.isNotEmpty()
    val paneBg = if (isActive) extras.background else extras.surface.copy(alpha = 0.72f)
    val folderTint = Color(0xFF9EA6B2)

    Column(
        modifier = modifier
            .background(paneBg)
            .clickable(onClick = onActivate)
    ) {
        // Subtle 1.5dp active pane top indicator (clean, non-garish)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(if (isActive) extras.primaryGlow.copy(alpha = 0.75f) else Color.Transparent)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isActive) 1f else 0.78f)
        ) {
            if (showParentRow) {
                item(key = "parent_row_${pane.name}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compactMode) 40.dp else 44.dp)
                            .clickable(onClick = onNavigateUp)
                            .padding(horizontal = if (compactMode) 6.dp else 10.dp)
                            .testTag("pane_up_${pane.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MtFolderIcon(color = folderTint, sizeDp = iconSize)
                        Spacer(modifier = Modifier.width(if (compactMode) 7.dp else 10.dp))
                        Text(
                            text = "..",
                            fontSize = if (compactMode) 13.sp else 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = extras.textPrimary
                        )
                    }
                    HorizontalDivider(color = extras.border.copy(alpha = 0.22f), thickness = 0.5.dp)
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
                        Text(emptyText, fontSize = 11.5.sp, color = extras.textMuted)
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
                        isSelected -> extras.primaryGlow.copy(alpha = 0.18f)
                        isHighlighted -> extras.successGlow.copy(alpha = 0.18f)
                        else -> Color.Transparent
                    }

                    val rowInteraction = remember(entry.path) { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mtPressScale(rowInteraction, pressedScale = 0.975f)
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
                                horizontal = if (compactMode) 5.dp else 10.dp,
                                vertical = if (compactMode) 5.dp else 6.dp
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
                                    color = if (isSelected) extras.primaryGlow else folderTint,
                                    sizeDp = iconSize,
                                    folderName = entry.name
                                )
                            } else {
                                FileTypeIconOrThumbnail(entry = entry, sizeDp = iconSize)
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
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

                        Spacer(modifier = Modifier.width(if (compactMode) 6.dp else 10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                fontSize = if (compactMode) (12f * extras.uiScale).sp else (13.5f * extras.uiScale).sp,
                                lineHeight = if (compactMode) 14.5.sp else 16.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = extras.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = remember(entry.lastModified, entry.sizeBytes, entry.isDirectory) {
                                val dateText = ApkIconLoader.formatMtDate(entry.lastModified)
                                if (entry.isDirectory) dateText else "$dateText  ${ApkIconLoader.formatMtSize(entry.sizeBytes)}"
                            }
                            Text(
                                text = meta,
                                fontSize = if (compactMode) 9.8.sp else 11.sp,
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

@Composable
private fun VirtualApkPaneList(
    state: VirtualApkState,
    isActive: Boolean,
    compactMode: Boolean,
    modifier: Modifier = Modifier,
    onActivate: () -> Unit,
    onNavigateFolder: (String) -> Unit,
    onExitApk: () -> Unit,
    onFunction: () -> Unit,
    onViewInspect: () -> Unit,
    onInstall: () -> Unit,
    onOpenManifest: () -> Unit,
    onOpenDex: (String) -> Unit,
    onOpenArsc: () -> Unit,
    onOpenXml: (String) -> Unit,
    onOpenBuffer: (String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val iconSize = if (compactMode) 28.dp else 32.dp
    val prefix = state.currentFolderPrefix
    val apkFile = remember(state.apkPath) { File(state.apkPath) }

    val childRows = remember(state.allEntries, prefix) {
        val folders = linkedSetOf<String>()
        val files = mutableListOf<com.example.core.ZipArchiveEngine.ArchiveEntryInfo>()
        for (e in state.allEntries) {
            if (!e.name.startsWith(prefix)) continue
            val rest = e.name.removePrefix(prefix)
            if (rest.isEmpty()) continue
            val slash = rest.indexOf('/')
            if (slash >= 0) {
                val f = rest.substring(0, slash)
                if (f.isNotEmpty()) folders.add(f)
            } else if (!e.isDirectory) {
                files.add(e)
            }
        }
        folders.sortedBy { it.lowercase(Locale.US) } to files.sortedBy { it.name.lowercase(Locale.US) }
    }
    val folders = childRows.first
    val files = childRows.second

    Column(
        modifier = modifier
            .background(if (isActive) extras.background else extras.surface.copy(alpha = 0.72f))
            .clickable(onClick = onActivate)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(if (isActive) extras.primaryGlow else Color.Transparent)
        )
        // Compact Virtual APK header bar inside the pane (opposite pane stays interactive!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extras.surfaceElevated)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            ApkFileBadgeIcon(
                filePath = state.apkPath,
                fileSize = apkFile.length(),
                lastModified = apkFile.lastModified(),
                isSplitBundle = false,
                sizeDp = 24.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${apkFile.name}/",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = extras.primaryGlow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "/$prefix • D:${folders.size} F:${files.size}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    color = extras.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onExitApk) {
                Icon(Icons.Filled.Close, contentDescription = "Exit APK view", tint = extras.textMuted, modifier = Modifier.size(16.dp))
            }
        }
        // Inline compact FUNCTION | VIEW | INSTALL action pills matching MT Manager
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extras.surface)
                .padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                onClick = onFunction,
                shape = RoundedCornerShape(8.dp),
                color = extras.surfaceElevated,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().height(34.dp).border(0.6.dp, extras.border, RoundedCornerShape(8.dp))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("FUNC", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary, maxLines = 1)
                }
            }
            Surface(
                onClick = onViewInspect,
                shape = RoundedCornerShape(8.dp),
                color = extras.surfaceElevated,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().height(34.dp).border(0.6.dp, extras.border, RoundedCornerShape(8.dp))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("INFO", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow, maxLines = 1)
                }
            }
            Surface(
                onClick = onInstall,
                shape = RoundedCornerShape(8.dp),
                color = extras.primaryGlow,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().height(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("INSTALL", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = extras.background, maxLines = 1)
                }
            }
        }
        HorizontalDivider(color = extras.border.copy(alpha = 0.45f), thickness = 0.6.dp)

        LazyColumn(modifier = Modifier.fillMaxSize().alpha(if (isActive) 1f else 0.80f)) {
            item(key = "vapk_up") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactMode) 38.dp else 42.dp)
                        .clickable {
                            if (prefix.isEmpty()) {
                                onExitApk()
                            } else {
                                val trimmed = prefix.trimEnd('/')
                                val slash = trimmed.lastIndexOf('/')
                                onNavigateFolder(if (slash >= 0) trimmed.substring(0, slash + 1) else "")
                            }
                        }
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MtFolderIcon(color = Color(0xFF9EA6B2), sizeDp = iconSize)
                    Spacer(Modifier.width(7.dp))
                    Text("..", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.22f), thickness = 0.5.dp)
            }
            items(folders, key = { "dir_$prefix$it" }) { folder ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactMode) 40.dp else 44.dp)
                        .clickable { onNavigateFolder("$prefix$folder/") }
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MtFolderIcon(color = Color(0xFF9EA6B2), sizeDp = iconSize, folderName = folder)
                    Spacer(Modifier.width(7.dp))
                    Text(folder, fontSize = if (compactMode) 12.sp else 13.5.sp, fontWeight = FontWeight.Medium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.22f), thickness = 0.5.dp)
            }
            items(files, key = { it.name }) { entry ->
                val shortName = entry.name.removePrefix(prefix)
                val isModified = entry.name in state.updatedDexEntries
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isModified) extras.successGlow.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable {
                            when {
                                entry.name == "AndroidManifest.xml" -> onOpenManifest()
                                CLASSES_DEX_REGEX.matches(entry.name) -> onOpenDex(entry.name)
                                entry.name == "resources.arsc" -> onOpenArsc()
                                entry.name.endsWith(".xml", true) -> onOpenXml(entry.name)
                                else -> onOpenBuffer(entry.name)
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MtFileTypeBadge(fileName = shortName, sizeDp = iconSize)
                    Spacer(Modifier.width(7.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shortName,
                            fontSize = if (compactMode) 11.8.sp else 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isModified) extras.successGlow else extras.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = ApkIconLoader.formatMtSize(entry.sizeBytes) + if (isModified) " • UPDATED" else "",
                            fontSize = 9.5.sp,
                            color = if (isModified) extras.successGlow else extras.textMuted,
                            maxLines = 1
                        )
                    }
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.22f), thickness = 0.5.dp)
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
        else -> MtFileTypeBadge(fileName = entry.name, sizeDp = sizeDp)
    }
}

private val SPLIT_BUNDLE_EXTS = setOf("apks", "xapk", "apkm")
private val IMAGE_THUMB_EXTS = setOf("png", "jpg", "jpeg", "webp", "bmp", "gif")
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

