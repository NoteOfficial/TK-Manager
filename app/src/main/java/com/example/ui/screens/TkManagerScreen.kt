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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Build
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.core.FileSearchEngine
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
import com.example.viewmodel.FileSortMode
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
    onLocateSearchResult: (String) -> Unit = {}
) {
    val extras = LocalNeonExtras.current
    val palette = remember(extras.isDark) { mtPaletteFor(extras.isDark) }
    var activeActionEntry by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var contextMenuEntry by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var addTargetPickerSource by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var dialogMode by remember { mutableStateOf<String?>(null) } // "CREATE_CHOICE", "NEW_FOLDER", "NEW_FILE", "RENAME", "COMPRESS", "QUICK_FOLDERS", "SEARCH", "FILTER", "SORT"
    var dialogInput by remember { mutableStateOf("") }
    var renameTargetPath by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showHiddenSubmenu by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("ALL") }
    var searchIncludeSubfolders by remember { mutableStateOf(true) }
    var searchInsideText by remember { mutableStateOf(false) }
    var customExtInput by remember { mutableStateOf("") }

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
    val sortMode = uiState.sortMode
    val displayLeftEntries = remember(uiState.leftEntries, searchQuery, activeFilter, sortMode, activePane) {
        val base = if (activePane == ActivePane.LEFT) {
            filterAndSortEntries(uiState.leftEntries, searchQuery, activeFilter, sortMode)
        } else {
            filterAndSortEntries(uiState.leftEntries, "", "ALL", sortMode)
        }
        base
    }
    val displayRightEntries = remember(uiState.rightEntries, searchQuery, activeFilter, sortMode, activePane) {
        val base = if (activePane == ActivePane.RIGHT) {
            filterAndSortEntries(uiState.rightEntries, searchQuery, activeFilter, sortMode)
        } else {
            filterAndSortEntries(uiState.rightEntries, "", "ALL", sortMode)
        }
        base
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
                            if (activeVirtualApk == null && diskUsage.isNotEmpty()) {
                                append("  Disk: ").append(diskUsage)
                            }
                        },
                        fontSize = 11.5.sp,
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
                        containerColor = if (extras.isDark) Color(0xFF333333) else Color.White,
                        modifier = Modifier.width(232.dp)
                    ) {
                        val menuText = if (extras.isDark) Color(0xFFEEEEEE) else Color(0xFF1F2937)
                        val menuIcon = if (extras.isDark) Color(0xFFE6E6E6) else Color(0xFF374151)
                        val menuSub = if (extras.isDark) Color(0xFFA0A0A0) else Color(0xFF6B7280)

                        if (showHiddenSubmenu) {
                            MtOverflowMenuRow(Icons.Filled.Visibility, "Show hidden files", menuText, menuIcon, trailing = if (uiState.showHiddenFiles) ({ Icon(Icons.Filled.Check, null, tint = Color(0xFF1B96F3), modifier = Modifier.size(18.dp)) }) else null) {
                                showOverflowMenu = false
                                showHiddenSubmenu = false
                                onToggleHiddenFiles(true)
                            }
                            MtOverflowMenuRow(Icons.Filled.VisibilityOff, "Hide hidden files", menuText, menuIcon, trailing = if (!uiState.showHiddenFiles) ({ Icon(Icons.Filled.Check, null, tint = Color(0xFF1B96F3), modifier = Modifier.size(18.dp)) }) else null) {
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
                                MtOverflowMenuRow(Icons.Filled.Close, "Close APK", menuText, menuIcon) {
                                    showOverflowMenu = false
                                    onVirtualApkClose(activePane)
                                }
                                HorizontalDivider(color = if (extras.isDark) Color(0xFF474747) else Color(0xFFE5E7EB), modifier = Modifier.padding(vertical = 4.dp))
                            }
                            MtOverflowMenuRow(Icons.Filled.Refresh, "Refresh", menuText, menuIcon) {
                                showOverflowMenu = false
                                onRefreshPanes()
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
                            MtOverflowMenuRow(Icons.Outlined.FilterAlt, "Filter", menuText, menuIcon) {
                                showOverflowMenu = false
                                customExtInput = if (activeFilter.startsWith("EXT:")) activeFilter.removePrefix("EXT:") else ""
                                dialogMode = "FILTER"
                            }
                            MtOverflowMenuRow(Icons.AutoMirrored.Filled.Sort, "Sort", menuText, menuIcon) {
                                showOverflowMenu = false
                                dialogMode = "SORT"
                            }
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
                        tint = Color(0xFF1B96F3),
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
                        color = Color(0xFF1B96F3).copy(alpha = 0.16f),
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
                            color = Color(0xFF1B96F3)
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
                        entries = if (isLeft) displayLeftEntries else displayRightEntries,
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
                            entries = displayLeftEntries,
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
                    // Crisp 1dp MT Manager center pane divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(palette.paneDivider)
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
                            entries = displayRightEntries,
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

        // Exact MT Manager 5-icon Bottom Quick Bar (48dp)
        if (prefs.showBottomQuickBar) {
            HorizontalDivider(color = palette.bottomBarDivider, thickness = 0.8.dp)
            Surface(
                color = palette.bottomBarBg,
                tonalElevation = 0.dp,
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
                            Icon(Icons.Filled.ContentCopy, contentDescription = strings.copyToOtherPane, tint = palette.headerIcon, modifier = Modifier.size(20.dp))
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
                        val canGoFwd = if (activePane == ActivePane.LEFT) leftFwdStack.isNotEmpty() else rightFwdStack.isNotEmpty()
                        IconButton(
                            onClick = { goHistoryBack(activePane) },
                            modifier = Modifier.weight(1f).testTag("mt_bar_back_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Back",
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
                        IconButton(
                            onClick = { dialogMode = "CREATE_CHOICE" },
                            modifier = Modifier.weight(1f).testTag("plus_create_btn")
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "Create File or Folder",
                                tint = palette.barIcon,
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
                                tint = palette.barIcon,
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
            "ARCHIVE" -> !e.isDirectory && e.extension.lowercase(Locale.US) in setOf("zip", "aab", "jar", "7z", "rar", "tar", "gz", "bz2", "xz", "aar")
            "CODE" -> !e.isDirectory && e.extension.lowercase(Locale.US) in setOf("dex", "xml", "axml", "json", "txt", "py", "php", "html", "htm", "css", "js", "java", "kt", "smali", "sh")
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

private fun mtPaletteFor(isDark: Boolean): MtPalette = if (isDark) {
    MtPalette(
        headerBg = Color(0xFF212121),
        bottomBarBg = Color(0xFF2A2A2A),
        bottomBarDivider = Color(0xFF3A3A3A),
        activePaneBg = Color(0xFF303030),
        inactivePaneBg = Color(0xFF262626),
        paneDivider = Color(0xFF1A1A1A),
        folderTileActive = Color(0xFF1D1D1D),
        folderTileInactive = Color(0xFF181818),
        folderGlyphActive = Color(0xFFE6E6E6),
        folderGlyphInactive = Color(0xFFC2C2C2),
        titleActive = Color(0xFFEEEEEE),
        titleInactive = Color(0xFFD2D2D2),
        metaActive = Color(0xFFA0A0A0),
        metaInactive = Color(0xFF888888),
        barIcon = Color(0xFFB5B5B5),
        barIconDisabled = Color(0xFF5A5A5A),
        headerIcon = Color(0xFFEEEEEE),
        scrollbarThumb = Color(0x73B8B8B8)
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
    val palette = remember(extras.isDark) { mtPaletteFor(extras.isDark) }
    val iconSize = if (compactMode) 34.dp else 36.dp
    val showParentRow = path != "/" && path.isNotEmpty()
    val paneBg = if (isActive) palette.activePaneBg else palette.inactivePaneBg
    val folderTile = if (isActive) palette.folderTileActive else palette.folderTileInactive
    val folderGlyph = if (isActive) palette.folderGlyphActive else palette.folderGlyphInactive
    val titleColor = if (isActive) palette.titleActive else palette.titleInactive
    val metaColor = if (isActive) palette.metaActive else palette.metaInactive
    val listState = rememberLazyListState()

    Box(
        modifier = modifier
            .background(paneBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onActivate
            )
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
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
                            .height(if (compactMode) 48.dp else 52.dp)
                            .clickable(onClick = onNavigateUp)
                            .padding(horizontal = if (compactMode) 8.dp else 12.dp)
                            .testTag("pane_up_${pane.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MtFolderIcon(
                            color = folderGlyph,
                            sizeDp = iconSize,
                            tileColor = folderTile
                        )
                        Spacer(modifier = Modifier.width(if (compactMode) 10.dp else 12.dp))
                        Text(
                            text = "..",
                            fontSize = if (compactMode) 14.sp else 15.sp,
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

                    val rowInteraction = remember(entry.path) { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mtPressScale(rowInteraction, pressedScale = 0.985f)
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
                                horizontal = if (compactMode) 8.dp else 12.dp,
                                vertical = if (compactMode) 6.dp else 7.dp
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

                        Spacer(modifier = Modifier.width(if (compactMode) 10.dp else 12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                fontSize = if (compactMode) (13f * extras.uiScale).sp else (14f * extras.uiScale).sp,
                                lineHeight = if (compactMode) 16.sp else 17.5.sp,
                                fontWeight = FontWeight.Normal,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            val meta = remember(entry.lastModified, entry.sizeBytes, entry.isDirectory) {
                                val dateText = ApkIconLoader.formatMtDate(entry.lastModified)
                                if (entry.isDirectory) dateText else "$dateText  ${ApkIconLoader.formatMtSize(entry.sizeBytes)}"
                            }
                            Text(
                                text = meta,
                                fontSize = if (compactMode) 10.5.sp else 11.5.sp,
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
    val palette = remember(extras.isDark) { mtPaletteFor(extras.isDark) }
    val iconSize = if (compactMode) 32.dp else 34.dp
    val prefix = state.currentFolderPrefix
    val apkFile = remember(state.apkPath) { File(state.apkPath) }
    val paneBg = if (isActive) palette.activePaneBg else palette.inactivePaneBg
    val folderTile = if (isActive) palette.folderTileActive else palette.folderTileInactive
    val folderGlyph = if (isActive) palette.folderGlyphActive else palette.folderGlyphInactive
    val titleColor = if (isActive) palette.titleActive else palette.titleInactive
    val metaColor = if (isActive) palette.metaActive else palette.metaInactive
    val listState = rememberLazyListState()

    val childRows = remember(state.allEntries, prefix) {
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
        val folderList = folderSizes.keys
            .sortedBy { it.lowercase(Locale.US) }
            .map { name -> Triple(name, folderSizes[name] ?: 0L, folderTimes[name] ?: 0L) }
        folderList to files.sortedBy { it.name.lowercase(Locale.US) }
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
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isActive) Modifier.mtScrollbar(listState, palette.scrollbarThumb)
                    else Modifier
                )
        ) {
            item(key = "vapk_up") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactMode) 48.dp else 52.dp)
                        .clickable {
                            if (prefix.isEmpty()) {
                                onExitApk()
                            } else {
                                val trimmed = prefix.trimEnd('/')
                                val slash = trimmed.lastIndexOf('/')
                                onNavigateFolder(if (slash >= 0) trimmed.substring(0, slash + 1) else "")
                            }
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MtFolderIcon(color = folderGlyph, sizeDp = iconSize, tileColor = folderTile)
                    Spacer(Modifier.width(10.dp))
                    Text("..", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = titleColor)
                }
            }
            items(folders, key = { "dir_$prefix${it.first}" }) { (folder, totalSize, latestTime) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactMode) 48.dp else 52.dp)
                        .clickable { onNavigateFolder("$prefix$folder/") }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MtFolderIcon(color = folderGlyph, sizeDp = iconSize, folderName = folder, tileColor = folderTile)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder,
                            fontSize = if (compactMode) 13.sp else 14.sp,
                            fontWeight = FontWeight.Normal,
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaText = buildString {
                            if (latestTime > 0L) append(ApkIconLoader.formatMtDate(latestTime))
                            if (totalSize > 0L) {
                                if (isNotEmpty()) append("  ")
                                append(ApkIconLoader.formatMtSize(totalSize))
                            }
                        }
                        if (metaText.isNotEmpty()) {
                            Text(
                                text = metaText,
                                fontSize = 10.sp,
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
                        .height(if (compactMode) 48.dp else 52.dp)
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
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MtFileTypeBadge(fileName = shortName, sizeDp = iconSize)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shortName,
                            fontSize = if (compactMode) 12.8.sp else 13.8.sp,
                            fontWeight = FontWeight.Normal,
                            color = if (isModified) extras.successGlow else titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val fileMeta = buildString {
                            if (entry.time > 0L) {
                                append(ApkIconLoader.formatMtDate(entry.time))
                                append("  ")
                            }
                            append(ApkIconLoader.formatMtSize(entry.sizeBytes))
                            if (isModified) append(" • UPDATED")
                        }
                        Text(
                            text = fileMeta,
                            fontSize = 10.sp,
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

