package com.example.ui.screens

import android.graphics.BitmapFactory
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.WorkspaceStorageEngine
import com.example.data.AppPreferences
import com.example.data.BookmarkRecord
import com.example.i18n.AppStrings
import com.example.ui.components.Neon3DCard
import com.example.ui.components.ProceduralBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.ActivePane
import com.example.viewmodel.EditorKind
import com.example.viewmodel.MainUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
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
    onOpenBufferEditor: (String, EditorKind?) -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    var activeActionEntry by remember { mutableStateOf<Pair<ActivePane, WorkspaceStorageEngine.FileEntry>?>(null) }
    var dialogMode by remember { mutableStateOf<String?>(null) } // "NEW_FOLDER", "NEW_FILE", "RENAME", "COMPRESS"
    var dialogInput by remember { mutableStateOf("") }
    var renameTargetPath by remember { mutableStateOf("") }

    val activePane = uiState.activePane
    val activeSelected = if (activePane == ActivePane.LEFT) uiState.leftSelectedPaths else uiState.rightSelectedPaths

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.background)
    ) {
        // Storage & Root Status Strip
        if (!uiState.hasAllFilesAccess) {
            Neon3DCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                taskState = TaskVisualState.WARNING_FAIL,
                cornerRadius = 14.dp
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = strings.storagePermissionTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = extras.warningGlow
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.storagePermissionBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.textMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRequestAllFilesPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("grant_all_files_button")
                        ) {
                            Text(strings.grantAllFiles, color = extras.background, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenSafFolderPicker,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("saf_folder_button")
                        ) {
                            Text(strings.useSafPicker)
                        }
                    }
                }
            }
        }

        // Quick Workspace & Dual-Pane Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.testTag("open_sidebar_drawer_btn")
            ) {
                Icon(Icons.Filled.Menu, contentDescription = "Open Sidebar", tint = extras.primaryGlow)
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = (if (uiState.rootAvailable) extras.successGlow else extras.primaryGlow).copy(alpha = 0.14f),
                modifier = Modifier.border(
                    1.dp,
                    (if (uiState.rootAvailable) extras.successGlow else extras.primaryGlow).copy(alpha = 0.5f),
                    RoundedCornerShape(10.dp)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.rootAvailable) Icons.Filled.Shield else Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (uiState.rootAvailable) extras.successGlow else extras.primaryGlow,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (uiState.rootAvailable) strings.rootAvailable else strings.rootUnavailable,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = extras.textPrimary
                    )
                }
            }

            if (openBufferCount > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = extras.successGlow.copy(alpha = 0.18f),
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, extras.successGlow, RoundedCornerShape(10.dp))
                        .clickable(onClick = onRestoreMinimizedEditor)
                        .testTag("resume_minimized_editor_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.EditNote, contentDescription = "Resume Editor", tint = extras.successGlow, modifier = Modifier.size(16.dp))
                        Text("$openBufferCount", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = extras.successGlow)
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            IconButton(
                onClick = { dialogMode = "CREATE_CHOICE" },
                modifier = Modifier.testTag("plus_create_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create File or Folder", tint = extras.primaryGlow)
            }
            IconButton(
                onClick = onInitWorkspace,
                modifier = Modifier.testTag("init_workspace_btn")
            ) {
                Icon(Icons.Filled.Storage, contentDescription = strings.initWorkspace, tint = extras.primaryGlow)
            }
            IconButton(
                onClick = onCleanTemp,
                modifier = Modifier.testTag("clean_temp_btn")
            ) {
                Icon(Icons.Filled.CleaningServices, contentDescription = strings.cleanTemp, tint = extras.secondaryGlow)
            }
            IconButton(
                onClick = onToggleDualPane,
                modifier = Modifier.testTag("toggle_dual_pane_btn")
            ) {
                Icon(Icons.Filled.ViewColumn, contentDescription = strings.dualPane, tint = extras.textPrimary)
            }
            IconButton(
                onClick = onRefreshPanes,
                modifier = Modifier.testTag("refresh_panes_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = extras.textPrimary)
            }
        }

        // Quick Bookmarks & Workspace Shortcuts Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val rootDir = uiState.workspaceInitResult?.rootPath
                ?: WorkspaceStorageEngine.resolveWorkspaceRoot(prefs.customWorkspaceDir).absolutePath
            val defaultChips = listOf(
                "TK Managerv0" to rootDir,
                "apks" to File(rootDir, "apks").absolutePath,
                "Merged" to File(rootDir, "Merged").absolutePath,
                "Signed" to File(rootDir, "Signed").absolutePath,
                "Extracted" to File(rootDir, "Extracted").absolutePath,
                "Compressed" to File(rootDir, "Compressed").absolutePath,
                "Projects" to File(rootDir, "Projects").absolutePath,
                "keystore" to File(rootDir, "keystore").absolutePath
            )
            defaultChips.forEach { (label, targetPath) ->
                QuickPathChip(
                    label = label,
                    isActive = (if (activePane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath) == targetPath,
                    onClick = { onNavigatePane(activePane, targetPath) }
                )
            }
            bookmarks.forEach { bm ->
                QuickPathChip(
                    label = "★ ${bm.label}",
                    isActive = false,
                    onClick = { onNavigatePane(activePane, bm.path) },
                    onRemove = { onRemoveBookmark(bm.path) }
                )
            }
        }

        // Dual-Pane / Single-Pane Area
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            val isWide = maxWidth >= 640.dp
            if (!prefs.dualPaneEnabled) {
                val isLeft = activePane == ActivePane.LEFT
                FilePaneBox(
                    pane = activePane,
                    title = if (isLeft) strings.paneLeft else strings.paneRight,
                    path = if (isLeft) uiState.leftPath else uiState.rightPath,
                    entries = if (isLeft) uiState.leftEntries else uiState.rightEntries,
                    selectedPaths = activeSelected,
                    isActive = true,
                    emptyText = strings.emptyFolder,
                    modifier = Modifier.fillMaxSize(),
                    onActivate = {},
                    onNavigateUp = { onNavigateUp(activePane) },
                    onEntryClick = { entry ->
                        if (entry.isDirectory) {
                            onNavigatePane(activePane, entry.path)
                        } else {
                            activeActionEntry = activePane to entry
                        }
                    },
                    onEntryLongClick = { entry -> onToggleSelect(activePane, entry.path) }
                )
            } else if (isWide) {
                val ratio = prefs.dualPaneSplitRatio.coerceIn(0.35f, 0.65f)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilePaneBox(
                        pane = ActivePane.LEFT,
                        title = strings.paneLeft,
                        path = uiState.leftPath,
                        entries = uiState.leftEntries,
                        selectedPaths = uiState.leftSelectedPaths,
                        isActive = activePane == ActivePane.LEFT,
                        emptyText = strings.emptyFolder,
                        modifier = Modifier
                            .weight(ratio)
                            .fillMaxHeight(),
                        onActivate = { onSetActivePane(ActivePane.LEFT) },
                        onNavigateUp = { onNavigateUp(ActivePane.LEFT) },
                        onEntryClick = { entry ->
                            onSetActivePane(ActivePane.LEFT)
                            if (entry.isDirectory) onNavigatePane(ActivePane.LEFT, entry.path)
                            else activeActionEntry = ActivePane.LEFT to entry
                        },
                        onEntryLongClick = { entry -> onToggleSelect(ActivePane.LEFT, entry.path) }
                    )
                    FilePaneBox(
                        pane = ActivePane.RIGHT,
                        title = strings.paneRight,
                        path = uiState.rightPath,
                        entries = uiState.rightEntries,
                        selectedPaths = uiState.rightSelectedPaths,
                        isActive = activePane == ActivePane.RIGHT,
                        emptyText = strings.emptyFolder,
                        modifier = Modifier
                            .weight(1f - ratio)
                            .fillMaxHeight(),
                        onActivate = { onSetActivePane(ActivePane.RIGHT) },
                        onNavigateUp = { onNavigateUp(ActivePane.RIGHT) },
                        onEntryClick = { entry ->
                            onSetActivePane(ActivePane.RIGHT)
                            if (entry.isDirectory) onNavigatePane(ActivePane.RIGHT, entry.path)
                            else activeActionEntry = ActivePane.RIGHT to entry
                        },
                        onEntryLongClick = { entry -> onToggleSelect(ActivePane.RIGHT, entry.path) }
                    )
                }
            } else {
                val ratio = prefs.dualPaneSplitRatio.coerceIn(0.35f, 0.65f)
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilePaneBox(
                        pane = ActivePane.LEFT,
                        title = strings.paneLeft,
                        path = uiState.leftPath,
                        entries = uiState.leftEntries,
                        selectedPaths = uiState.leftSelectedPaths,
                        isActive = activePane == ActivePane.LEFT,
                        emptyText = strings.emptyFolder,
                        modifier = Modifier
                            .weight(ratio)
                            .fillMaxWidth(),
                        onActivate = { onSetActivePane(ActivePane.LEFT) },
                        onNavigateUp = { onNavigateUp(ActivePane.LEFT) },
                        onEntryClick = { entry ->
                            onSetActivePane(ActivePane.LEFT)
                            if (entry.isDirectory) onNavigatePane(ActivePane.LEFT, entry.path)
                            else activeActionEntry = ActivePane.LEFT to entry
                        },
                        onEntryLongClick = { entry -> onToggleSelect(ActivePane.LEFT, entry.path) }
                    )
                    FilePaneBox(
                        pane = ActivePane.RIGHT,
                        title = strings.paneRight,
                        path = uiState.rightPath,
                        entries = uiState.rightEntries,
                        selectedPaths = uiState.rightSelectedPaths,
                        isActive = activePane == ActivePane.RIGHT,
                        emptyText = strings.emptyFolder,
                        modifier = Modifier
                            .weight(1f - ratio)
                            .fillMaxWidth(),
                        onActivate = { onSetActivePane(ActivePane.RIGHT) },
                        onNavigateUp = { onNavigateUp(ActivePane.RIGHT) },
                        onEntryClick = { entry ->
                            onSetActivePane(ActivePane.RIGHT)
                            if (entry.isDirectory) onNavigatePane(ActivePane.RIGHT, entry.path)
                            else activeActionEntry = ActivePane.RIGHT to entry
                        },
                        onEntryLongClick = { entry -> onToggleSelect(ActivePane.RIGHT, entry.path) }
                    )
                }
            }
        }

        // Bottom Quick-Action Bar (configurable in Preferences)
        if (prefs.showBottomQuickBar) {
            Surface(
                color = extras.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, extras.border, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (activeSelected.isNotEmpty()) {
                        Surface(
                            color = extras.primaryGlow.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${activeSelected.size} ${strings.selectedCount}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = extras.primaryGlow
                                )
                                IconButton(onClick = { onClearSelection(activePane) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp), tint = extras.primaryGlow)
                                }
                            }
                        }
                        QuickActionButton(Icons.Filled.ContentCopy, strings.copyToOtherPane) { onCopyOther(activePane) }
                        QuickActionButton(Icons.Filled.DriveFileMove, strings.moveToOtherPane) { onMoveOther(activePane) }
                        QuickActionButton(Icons.Filled.FolderZip, strings.compressZip) {
                            dialogInput = "archive_${System.currentTimeMillis() / 1000}"
                            dialogMode = "COMPRESS"
                        }
                        if (activeSelected.size == 1) {
                            QuickActionButton(Icons.Filled.DriveFileRenameOutline, strings.rename) {
                                renameTargetPath = activeSelected.first()
                                dialogInput = File(renameTargetPath).name
                                dialogMode = "RENAME"
                            }
                        }
                        QuickActionButton(Icons.Filled.Delete, strings.deleteItem) { onDeleteSelected(activePane) }
                    } else {
                        QuickActionButton(Icons.Filled.Add, "+ Create") {
                            dialogMode = "CREATE_CHOICE"
                        }
                        QuickActionButton(Icons.Filled.CreateNewFolder, strings.newFolder) {
                            dialogInput = ""
                            dialogMode = "NEW_FOLDER"
                        }
                        QuickActionButton(Icons.Filled.NoteAdd, strings.newFile) {
                            dialogInput = ""
                            dialogMode = "NEW_FILE"
                        }
                        QuickActionButton(Icons.Filled.Bookmark, strings.bookmarkPath) {
                            val current = if (activePane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
                            onBookmarkPath(current)
                        }
                    }
                }
            }
        }
    }

    // File Action Bottom Sheet
    activeActionEntry?.let { (pane, entry) ->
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
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.textPrimary
                )
                Text(
                    text = "${Formatter.formatFileSize(context, entry.sizeBytes)} • ${entry.path}",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 6.dp))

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
                    SheetActionRow(Icons.Filled.Code, "Open DEX with... (Smali / Repair / Dex2Jar)") {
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
                    SheetActionRow(Icons.Filled.ViewColumn, strings.mergeSplit) {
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
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // "+" Create Choice Popup (FILE / FOLDER / CANCEL) or Input Dialog
    if (dialogMode == "CREATE_CHOICE") {
        AlertDialog(
            onDismissRequest = { dialogMode = null },
            containerColor = extras.surface,
            title = { Text("Create New Item", color = extras.primaryGlow) },
            text = {
                Text(
                    "Target directory:\n${if (activePane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.5.sp,
                    color = extras.textMuted
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            dialogInput = ""
                            dialogMode = "NEW_FILE"
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("FILE", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            dialogInput = ""
                            dialogMode = "NEW_FOLDER"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("FOLDER", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { dialogMode = null }) {
                    Text("CANCEL")
                }
            }
        )
    } else dialogMode?.let { mode ->
        val title = when (mode) {
            "NEW_FOLDER" -> strings.newFolder
            "NEW_FILE" -> strings.newFile
            "RENAME" -> strings.rename
            else -> strings.compressZip
        }
        AlertDialog(
            onDismissRequest = { dialogMode = null },
            containerColor = extras.surface,
            title = { Text(title, color = extras.textPrimary) },
            text = {
                OutlinedTextField(
                    value = dialogInput,
                    onValueChange = { dialogInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val value = dialogInput.trim()
                    when (mode) {
                        "NEW_FOLDER" -> onCreateFolder(activePane, value)
                        "NEW_FILE" -> onCreateFile(activePane, value)
                        "RENAME" -> onRenameFile(activePane, renameTargetPath, value)
                        "COMPRESS" -> onCompressSelected(activePane, value)
                    }
                    dialogMode = null
                }) {
                    Text(strings.ok)
                }
            },
            dismissButton = {
                TextButton(onClick = { dialogMode = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun FilePaneBox(
    pane: ActivePane,
    title: String,
    path: String,
    entries: List<WorkspaceStorageEngine.FileEntry>,
    selectedPaths: Set<String>,
    isActive: Boolean,
    emptyText: String,
    modifier: Modifier = Modifier,
    onActivate: () -> Unit,
    onNavigateUp: () -> Unit,
    onEntryClick: (WorkspaceStorageEngine.FileEntry) -> Unit,
    onEntryLongClick: (WorkspaceStorageEngine.FileEntry) -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    val borderColor = if (isActive) extras.primaryGlow else extras.border

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(extras.surface)
            .border(if (isActive) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onActivate)
    ) {
        // Pane Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extras.surfaceElevated)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateUp,
                modifier = Modifier.testTag("pane_up_${pane.name.lowercase()}")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Up", tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) extras.primaryGlow else extras.textMuted
                )
                Text(
                    text = path,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = extras.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(emptyText, style = MaterialTheme.typography.bodySmall, color = extras.textMuted)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(entries, key = { it.path }) { entry ->
                    val isSelected = entry.path in selectedPaths
                    val rowBg = if (isSelected) extras.primaryGlow.copy(alpha = 0.14f) else extras.surface
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .background(rowBg)
                            .clickable { onEntryClick(entry) }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (entry.isDirectory) {
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = null,
                                tint = extras.secondaryGlow,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            FileTypeIconOrThumbnail(entry = entry)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                fontSize = (13.5f * extras.uiScale).sp,
                                fontWeight = FontWeight.Medium,
                                color = extras.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = if (entry.isDirectory) {
                                "${entry.childCount} items • ${dateFmt.format(Date(entry.lastModified))}"
                            } else {
                                "${Formatter.formatFileSize(context, entry.sizeBytes)} • ${dateFmt.format(Date(entry.lastModified))}"
                            }
                            Text(
                                text = meta,
                                fontSize = 11.sp,
                                color = extras.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        // Selection toggle button (48dp touch target)
                        IconButton(onClick = { onEntryLongClick(entry) }) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (isSelected) extras.primaryGlow else extras.surfaceElevated)
                                    .border(1.2.dp, if (isSelected) extras.primaryGlow else extras.border, RoundedCornerShape(5.dp))
                            )
                        }
                    }
                    HorizontalDivider(color = extras.border.copy(alpha = 0.35f), thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun FileTypeIconOrThumbnail(entry: WorkspaceStorageEngine.FileEntry) {
    val extras = LocalNeonExtras.current
    val ext = entry.extension.lowercase(Locale.US)
    when {
        ext in setOf("png", "jpg", "jpeg", "webp") -> {
            val thumb by produceState<ImageBitmap?>(initialValue = null, key1 = entry.path) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                        BitmapFactory.decodeFile(entry.path, opts)?.asImageBitmap()
                    }.getOrNull()
                }
            }
            if (thumb != null) {
                Image(
                    bitmap = thumb!!,
                    contentDescription = entry.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, extras.primaryGlow.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                )
            } else {
                Icon(Icons.Filled.Image, contentDescription = entry.name, tint = extras.secondaryGlow, modifier = Modifier.size(24.dp))
            }
        }
        ext == "html" || ext == "htm" -> {
            Icon(Icons.Filled.Language, contentDescription = "HTML", tint = extras.primaryGlow, modifier = Modifier.size(24.dp))
        }
        ext == "py" -> {
            ProceduralBadge(letter = "PY", sizeDp = 28.dp)
        }
        ext == "php" -> {
            ProceduralBadge(letter = "PHP", sizeDp = 28.dp)
        }
        ext in setOf("json", "txt", "md", "log", "properties", "cfg") -> {
            Icon(Icons.Filled.Description, contentDescription = ext.uppercase(), tint = extras.secondaryGlow, modifier = Modifier.size(24.dp))
        }
        ext in setOf("zip", "aab", "jar", "apks", "xapk", "apkm") -> {
            Icon(Icons.Filled.FolderZip, contentDescription = "Archive", tint = extras.warningGlow, modifier = Modifier.size(24.dp))
        }
        else -> {
            ProceduralBadge(letter = badgeForExtension(ext), sizeDp = 28.dp)
        }
    }
}

private fun badgeForExtension(ext: String): String = when (ext.lowercase(Locale.US)) {
    "dex", "so", "smali", "class", "jar" -> "C"
    "xml", "axml", "json", "yml", "yaml" -> "M"
    "apk", "apks", "xapk", "apkm", "arsc", "rsa", "sf", "p12", "jks" -> "S"
    else -> "F"
}

@Composable
private fun QuickPathChip(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null
) {
    val extras = LocalNeonExtras.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isActive) extras.primaryGlow.copy(alpha = 0.22f) else extras.surfaceElevated,
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, if (isActive) extras.primaryGlow else extras.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isActive) extras.primaryGlow else extras.textPrimary
            )
            if (onRemove != null) {
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove bookmark", modifier = Modifier.size(14.dp), tint = extras.textMuted)
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val extras = LocalNeonExtras.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = extras.surfaceElevated,
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
        }
    }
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
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = extras.textPrimary)
    }
}
