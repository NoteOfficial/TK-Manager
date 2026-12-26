package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.UiAnalysisEngine
import com.example.core.WorkspaceStorageEngine
import com.example.service.ActivityRecordTracker
import com.example.ui.components.AppPreviewIcon
import com.example.ui.components.MorphingBlobLoader
import com.example.ui.components.Neon3DCard
import com.example.ui.components.Neon3DGlassDialog
import com.example.ui.components.NeonSegmentBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.ExtendedAppDetail
import com.example.viewmodel.InstalledAppItem
import com.example.viewmodel.TkSidebarTool
import com.example.viewmodel.TkToolsState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class MtDrawerColors(
    val headerBg: Color,
    val drawerBg: Color,
    val sectionBg: Color,
    val popupBg: Color,
    val iconCircleBg: Color,
    val iconTint: Color,
    val titleText: Color,
    val subText: Color,
    val sectionText: Color,
    val blueBar: Color,
    val barTrack: Color,
    val divider: Color
)

private fun mtDrawerColors(extras: com.example.ui.theme.NeonThemeExtras): MtDrawerColors = if (extras.isDark) {
    MtDrawerColors(
        headerBg = extras.surface,
        drawerBg = extras.background,
        sectionBg = extras.surfaceElevated,
        popupBg = extras.surfaceElevated,
        iconCircleBg = extras.surface,
        iconTint = extras.primaryGlow,
        titleText = extras.textPrimary,
        subText = extras.textMuted,
        sectionText = extras.textMuted,
        blueBar = extras.primaryGlow,
        barTrack = extras.border,
        divider = extras.border
    )
} else {
    MtDrawerColors(
        headerBg = extras.surfaceElevated,
        drawerBg = extras.surface,
        sectionBg = extras.surfaceElevated,
        popupBg = extras.surface,
        iconCircleBg = extras.surfaceElevated,
        iconTint = extras.primaryGlow,
        titleText = extras.textPrimary,
        subText = extras.textMuted,
        sectionText = extras.textMuted,
        blueBar = extras.primaryGlow,
        barTrack = extras.border,
        divider = extras.border
    )
}

@Composable
fun TkDrawerSheetContent(
    customWorkspaceDir: String,
    openBufferCount: Int,
    followSystemTheme: Boolean = false,
    customLocalPaths: String = "",
    showLocalSection: Boolean = true,
    showToolsSection: Boolean = true,
    onNavigateRoot: () -> Unit,
    onNavigateStorage: () -> Unit,
    onNavigatePath: (String) -> Unit = {},
    onOpenTool: (TkSidebarTool) -> Unit,
    onRestoreTextEditor: () -> Unit,
    onOpenTerminal: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onToggleDarkLight: (Boolean) -> Unit = {},
    onToggleFollowSystemTheme: () -> Unit = {},
    onToggleLocalSection: (Boolean) -> Unit = {},
    onToggleToolsSection: (Boolean) -> Unit = {},
    onAddLocalPath: (String) -> Unit = {},
    onRemoveLocalPath: (String) -> Unit = {},
    onCleanTemp: () -> Unit = {},
    onOpenPreferences: () -> Unit = {},
    onCloseDrawer: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val dc = remember(extras) { mtDrawerColors(extras) }
    var showDrawerMenu by remember { mutableStateOf(false) }
    var showAddLocalDialog by remember { mutableStateOf(false) }
    var addLocalInput by remember { mutableStateOf("") }
    var showManageToolsDialog by remember { mutableStateOf(false) }

    val pinnedFolders = remember(customLocalPaths) {
        customLocalPaths.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }

    val storagePair by produceState(
        initialValue = Pair(Triple(0L, 1L, 0L), Triple(0L, 1L, 0L)),
        key1 = customWorkspaceDir
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            fun stat(path: String): Triple<Long, Long, Long> = runCatching {
                val sf = StatFs(path)
                val total = sf.totalBytes.coerceAtLeast(1L)
                val free = sf.availableBytes.coerceAtLeast(0L)
                val used = (total - free).coerceAtLeast(0L)
                Triple(used, free, total)
            }.getOrDefault(Triple(0L, 0L, 1L))
            val extPath = Environment.getExternalStorageDirectory()?.absolutePath
                ?: WorkspaceStorageEngine.resolveWorkspaceRoot(customWorkspaceDir).absolutePath
            stat("/") to stat(extPath)
        }
    }
    val rootStat = storagePair.first
    val extStat = storagePair.second

    Surface(
        color = dc.drawerBg,
        modifier = Modifier
            .fillMaxHeight()
            .width(308.dp)
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Exact MT Manager Drawer Header (#212121) with ApkSplit dev locked branding
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(dc.headerBg)
                    .statusBarsPadding()
                    .padding(start = 14.dp, end = 2.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.apksplit_app_logo),
                        contentDescription = "ApkSplit dev logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ApkSplit dev",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = dc.titleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Mr TK",
                            fontSize = 11.5.sp,
                            color = dc.subText,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = { onToggleDarkLight(extras.isDark) },
                        modifier = Modifier.testTag("drawer_theme_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (extras.isDark) Icons.Filled.WbSunny else Icons.Filled.DarkMode,
                            contentDescription = "Toggle Theme",
                            tint = dc.iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showDrawerMenu = true },
                            modifier = Modifier.testTag("drawer_overflow_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Drawer Options",
                                tint = dc.iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        // Exact MT Manager Drawer Overflow Popup Menu (Screenshot 3)
                        DropdownMenu(
                            expanded = showDrawerMenu,
                            onDismissRequest = { showDrawerMenu = false },
                            containerColor = dc.popupBg,
                            modifier = Modifier.width(248.dp)
                        ) {
                            DrawerOverflowMenuItem(
                                icon = Icons.Outlined.Checkroom,
                                label = "Theme follows system",
                                textColor = dc.titleText,
                                iconTint = dc.iconTint,
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .border(
                                                width = 1.6.dp,
                                                color = if (followSystemTheme) dc.blueBar else dc.subText,
                                                shape = RoundedCornerShape(3.dp)
                                            )
                                            .background(
                                                if (followSystemTheme) dc.blueBar else Color.Transparent,
                                                RoundedCornerShape(3.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (followSystemTheme) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    showDrawerMenu = false
                                    onToggleFollowSystemTheme()
                                }
                            )
                            DrawerOverflowMenuItem(
                                icon = Icons.Filled.Add,
                                label = "Add local storage",
                                textColor = dc.titleText,
                                iconTint = dc.iconTint,
                                onClick = {
                                    showDrawerMenu = false
                                    addLocalInput = "/storage/emulated/0/Download"
                                    showAddLocalDialog = true
                                }
                            )
                            DrawerOverflowMenuItem(
                                icon = Icons.Outlined.Folder,
                                label = "Workspace folder",
                                textColor = dc.titleText,
                                iconTint = dc.iconTint,
                                onClick = {
                                    showDrawerMenu = false
                                    val rootDir = WorkspaceStorageEngine.resolveWorkspaceRoot(customWorkspaceDir).absolutePath
                                    onNavigatePath(rootDir)
                                    onCloseDrawer()
                                }
                            )
                            DrawerOverflowMenuItem(
                                icon = Icons.Filled.CleaningServices,
                                label = "Clean temp cache",
                                textColor = dc.titleText,
                                iconTint = dc.iconTint,
                                onClick = {
                                    showDrawerMenu = false
                                    onCleanTemp()
                                    onCloseDrawer()
                                }
                            )
                            DrawerOverflowMenuItem(
                                icon = Icons.Filled.Build,
                                label = "Manage tools group",
                                textColor = dc.titleText,
                                iconTint = dc.iconTint,
                                onClick = {
                                    showDrawerMenu = false
                                    showManageToolsDialog = true
                                }
                            )
                            DrawerOverflowMenuItem(
                                icon = Icons.Filled.Settings,
                                label = "Preferences",
                                textColor = dc.titleText,
                                iconTint = dc.iconTint,
                                onClick = {
                                    showDrawerMenu = false
                                    onCloseDrawer()
                                    onOpenPreferences()
                                }
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Collapsible "Local" Section Header
                item(key = "sec_local") {
                    MtDrawerSectionHeader(
                        title = "Local",
                        expanded = showLocalSection,
                        colors = dc,
                        onToggle = { onToggleLocalSection(!showLocalSection) }
                    )
                }

                if (showLocalSection) {
                    item(key = "local_root") {
                        MtStorageRow(
                            icon = Icons.Filled.PhoneAndroid,
                            title = "Root Directory",
                            usedBytes = rootStat.first,
                            freeBytes = rootStat.second,
                            totalBytes = rootStat.third,
                            colors = dc,
                            onClick = {
                                onNavigateRoot()
                                onCloseDrawer()
                            }
                        )
                    }
                    item(key = "local_storage") {
                        MtStorageRow(
                            icon = Icons.Filled.SdStorage,
                            title = "Storage Directory",
                            usedBytes = extStat.first,
                            freeBytes = extStat.second,
                            totalBytes = extStat.third,
                            colors = dc,
                            onClick = {
                                onNavigateStorage()
                                onCloseDrawer()
                            }
                        )
                    }
                    items(pinnedFolders, key = { "pin_$it" }) { path ->
                        val folderName = java.io.File(path).name.ifEmpty { path }
                        MtDrawerToolRow(
                            icon = Icons.Filled.Folder,
                            label = folderName,
                            colors = dc,
                            onClick = {
                                onNavigatePath(path)
                                onCloseDrawer()
                            },
                            trailing = {
                                IconButton(onClick = { onRemoveLocalPath(path) }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove pinned folder",
                                        tint = dc.subText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        )
                    }
                }

                // Collapsible "Tools" Section Header
                item(key = "sec_tools") {
                    Spacer(modifier = Modifier.height(6.dp))
                    MtDrawerSectionHeader(
                        title = "Tools",
                        expanded = showToolsSection,
                        colors = dc,
                        onToggle = { onToggleToolsSection(!showToolsSection) }
                    )
                }

                if (showToolsSection) {
                    item(key = "tool_recycle") {
                        MtDrawerToolRow(Icons.Filled.Delete, "Recycle Bin", dc) {
                            onOpenRecycleBin()
                            onCloseDrawer()
                        }
                    }
                    item(key = "tool_plugins") {
                        MtDrawerToolRow(Icons.Filled.Extension, "Plugin Manager", dc) {
                            onOpenTool(TkSidebarTool.PLUGIN_MANAGER)
                            onCloseDrawer()
                        }
                    }
                    item(key = "tool_remote") {
                        MtDrawerToolRow(Icons.Filled.WifiTethering, "Remote Manager", dc) {
                            onOpenTool(TkSidebarTool.REMOTE_MANAGEMENT)
                            onCloseDrawer()
                        }
                    }
                    item(key = "tool_quick_transfer") {
                        MtDrawerToolRow(Icons.Filled.SwapHoriz, "Quick Transfer (LAN)", dc) {
                            onOpenTool(TkSidebarTool.QUICK_TRANSFER)
                            onCloseDrawer()
                        }
                    }
                    item(key = "tool_sftp_ssh") {
                        MtDrawerToolRow(Icons.Filled.Storage, "SFTP / SSH Terminal", dc) {
                            onOpenTool(TkSidebarTool.SFTP_SSH)
                            onCloseDrawer()
                        }
                    }
                    item(key = "tool_apps") {
                        MtDrawerToolRow(Icons.Filled.Layers, "Installed Apps", dc) {
                            onOpenTool(TkSidebarTool.EXTRACT_APK)
                            onCloseDrawer()
                        }
                    }
                    item(key = "tool_editor") {
                        MtDrawerToolRow(
                            icon = Icons.Filled.Description,
                            label = "Text Editor",
                            colors = dc,
                            trailing = if (openBufferCount > 0) {
                                {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = dc.blueBar.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "$openBufferCount",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = dc.blueBar,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            } else null,
                            onClick = {
                                onRestoreTextEditor()
                                onCloseDrawer()
                            }
                        )
                    }
                    item(key = "tool_terminal") {
                        MtDrawerToolRow(Icons.Filled.Terminal, "Terminal Simulator", dc) {
                            onCloseDrawer()
                            onOpenTerminal()
                        }
                    }
                    item(key = "tool_color") {
                        MtDrawerToolRow(Icons.Filled.Colorize, "Color Picker", dc) {
                            onOpenTool(TkSidebarTool.SCREEN_COLOR_PICKER)
                            onCloseDrawer()
                        }
                    }
                    item(key = "tool_activity") {
                        MtDrawerToolRow(Icons.Filled.TrackChanges, "Activity Record", dc) {
                            onOpenTool(TkSidebarTool.ACTIVITY_RECORD)
                            onCloseDrawer()
                        }
                    }
                    item(key = "tool_smali") {
                        MtDrawerToolRow(Icons.Filled.Search, "Smali Reference", dc) {
                            onOpenTool(TkSidebarTool.SMALI_INSTRUCTIONS)
                            onCloseDrawer()
                        }
                    }
                }
            }
        }
    }

    if (showAddLocalDialog) {
        val extRoot = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
        val wsRoot = WorkspaceStorageEngine.resolveWorkspaceRoot(customWorkspaceDir).absolutePath
        val quickShortcuts = listOf(
            "Download" to "$extRoot/Download",
            "Documents" to "$extRoot/Documents",
            "DCIM" to "$extRoot/DCIM",
            "Pictures" to "$extRoot/Pictures",
            "Music" to "$extRoot/Music",
            "TK Managerv0" to wsRoot
        )
        Neon3DGlassDialog(
            title = "Add local storage",
            subtitle = "Pin a directory under Local",
            onDismiss = { showAddLocalDialog = false }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickShortcuts.forEach { (label, target) ->
                    val selected = addLocalInput.trim() == target
                    Surface(
                        color = if (selected) dc.blueBar.copy(alpha = 0.22f) else dc.iconCircleBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .border(
                                width = 1.dp,
                                color = if (selected) dc.blueBar else dc.divider,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { addLocalInput = target }
                            .padding(horizontal = 12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (selected) dc.blueBar else dc.titleText
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = addLocalInput,
                onValueChange = { addLocalInput = it },
                label = { Text("Directory path") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showAddLocalDialog = false },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Cancel") }
                Button(
                    onClick = {
                        onAddLocalPath(addLocalInput)
                        showAddLocalDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Pin", color = extras.background, fontWeight = FontWeight.Bold) }
            }
        }
    }

    if (showManageToolsDialog) {
        Neon3DGlassDialog(
            title = "Manage tools group",
            subtitle = "Control drawer sections",
            onDismiss = { showManageToolsDialog = false }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Show Local section", color = extras.textPrimary)
                Switch(checked = showLocalSection, onCheckedChange = onToggleLocalSection)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Show Tools section", color = extras.textPrimary)
                Switch(checked = showToolsSection, onCheckedChange = onToggleToolsSection)
            }
            Button(
                onClick = { showManageToolsDialog = false },
                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Done", color = extras.background, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DrawerOverflowMenuItem(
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
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            fontSize = 14.5.sp,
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

@Composable
private fun MtDrawerSectionHeader(
    title: String,
    expanded: Boolean,
    colors: MtDrawerColors,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(colors.sectionBg)
            .clickable(onClick = onToggle)
            .padding(start = 16.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = colors.sectionText,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
            tint = colors.titleText.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun MtStorageRow(
    icon: ImageVector,
    title: String,
    usedBytes: Long,
    freeBytes: Long,
    totalBytes: Long,
    colors: MtDrawerColors,
    onClick: () -> Unit
) {
    val pct = remember(usedBytes, totalBytes) {
        ((usedBytes.toDouble() / totalBytes.coerceAtLeast(1L).toDouble()) * 100.0)
            .toInt()
            .coerceIn(0, 100)
    }
    val subtitle = remember(usedBytes, freeBytes) {
        "${com.example.ui.components.ApkIconLoader.formatMtSize(usedBytes)} used, ${com.example.ui.components.ApkIconLoader.formatMtSize(freeBytes)} available"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.drawerBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.iconCircleBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = colors.iconTint, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.titleText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.barTrack)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = (pct / 100f).coerceIn(0.01f, 1f))
                            .fillMaxHeight()
                            .background(colors.blueBar)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$pct%",
                    fontSize = 11.sp,
                    color = colors.blueBar,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = colors.subText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MtDrawerToolRow(
    icon: ImageVector,
    label: String,
    colors: MtDrawerColors,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(colors.drawerBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.iconCircleBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = colors.iconTint, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Normal,
            color = colors.titleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun TkSidebarToolModal(
    toolsState: TkToolsState,
    installedApps: List<InstalledAppItem>,
    onClose: () -> Unit,
    onCreatePlugin: (String) -> Unit,
    onTogglePlugin: (com.example.viewmodel.PluginSchemeItem) -> Unit,
    onToggleRemoteServer: (Int) -> Unit,
    onInspectAppDetail: (InstalledAppItem) -> Unit,
    onDismissAppDetail: () -> Unit,
    onExtractApp: (InstalledAppItem) -> Unit,
    onDismissExtractFinished: () -> Unit,
    onLocatePath: (String) -> Unit,
    onRequestOverlayPerm: () -> Unit,
    mcpDisabledTools: String = "",
    onUpdateMcpDisabledTools: (String) -> Unit = {},
    sftpProfilesJson: String = "",
    onSaveSftpProfilesJson: (String) -> Unit = {},
    customWorkspaceDir: String = "",
    quickTransferInitialFile: String? = null,
    onOpenSshTerminal: (String, String) -> Unit = { _, _ -> },
    onStatusNotice: (String) -> Unit = {}
) {
    val tool = toolsState.activeSidebarTool
    if (tool == TkSidebarTool.NONE) return
    val extras = LocalNeonExtras.current

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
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
                    IconButton(onClick = onClose, modifier = Modifier.testTag("tool_modal_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Text(
                        text = when (tool) {
                            TkSidebarTool.PLUGIN_MANAGER -> "Plugin Manager"
                            TkSidebarTool.REMOTE_MANAGEMENT -> "Remote Management"
                            TkSidebarTool.QUICK_TRANSFER -> "Quick Transfer (LAN)"
                            TkSidebarTool.SFTP_SSH -> "SFTP / SSH Terminal"
                            TkSidebarTool.SCREEN_COLOR_PICKER -> "Screen Color Picker"
                            TkSidebarTool.EXTRACT_APK -> "Extract APK"
                            TkSidebarTool.ACTIVITY_RECORD -> "Activity Record (Current Activity Extra)"
                            TkSidebarTool.SMALI_INSTRUCTIONS -> "Smali Instructions Reference"
                            else -> ""
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = extras.textPrimary
                    )
                }
                HorizontalDivider(color = extras.border)

                when (tool) {
                    TkSidebarTool.PLUGIN_MANAGER -> PluginManagerBody(toolsState, onCreatePlugin, onTogglePlugin)
                    TkSidebarTool.REMOTE_MANAGEMENT -> RemoteManagementBody(
                        toolsState = toolsState,
                        onToggleServer = onToggleRemoteServer,
                        mcpDisabledTools = mcpDisabledTools,
                        onUpdateMcpDisabledTools = onUpdateMcpDisabledTools
                    )
                    TkSidebarTool.QUICK_TRANSFER -> QuickTransferToolBody(
                        initialFilePath = quickTransferInitialFile,
                        customWorkspaceDir = customWorkspaceDir,
                        onStatusNotice = onStatusNotice
                    )
                    TkSidebarTool.SFTP_SSH -> SftpSshToolBody(
                        sftpProfilesJson = sftpProfilesJson,
                        onSaveProfilesJson = onSaveSftpProfilesJson,
                        onOpenSshTerminal = onOpenSshTerminal
                    )
                    TkSidebarTool.SCREEN_COLOR_PICKER -> ScreenColorPickerBody()
                    TkSidebarTool.EXTRACT_APK -> ExtractApkToolBody(installedApps, onInspectAppDetail, onExtractApp)
                    TkSidebarTool.ACTIVITY_RECORD -> ActivityRecordBody(onRequestOverlayPerm)
                    TkSidebarTool.SMALI_INSTRUCTIONS -> SmaliInstructionsBody()
                    else -> {}
                }
            }
        }
    }

    toolsState.appDetailModal?.let { detail ->
        ExtendedAppDetailDialog(
            detail = detail,
            onDismiss = onDismissAppDetail,
            onLocate = { path ->
                onDismissAppDetail()
                onLocatePath(path)
            },
            onExtract = {
                installedApps.find { it.packageName == detail.packageName }?.let(onExtractApp)
                onDismissAppDetail()
            }
        )
    }

    // Real Extraction Progress Dialog ("Copying...")
    toolsState.extractProgress?.let { prog ->
        Neon3DGlassDialog(
            title = prog.statusText,
            subtitle = prog.packageName,
            taskState = TaskVisualState.RUNNING,
            onDismiss = {}
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                MorphingBlobLoader(size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(prog.appLabel, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                    Text("Writing to TK Managerv0/Extracted/...", fontSize = 11.5.sp, color = extras.textMuted)
                }
            }
        }
    }

    // Extraction Finish Popup with LOCATE & CLOSE
    toolsState.extractFinished?.let { fin ->
        Neon3DGlassDialog(
            title = if (fin.success) "Extracted: ${fin.appLabel}" else "Extract Failed",
            subtitle = fin.appLabel,
            taskState = if (fin.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL,
            onDismiss = onDismissExtractFinished
        ) {
            Text(fin.message, fontSize = 12.sp, color = extras.textPrimary)
            if (fin.outputPath.isNotEmpty()) {
                Text(
                    text = fin.outputPath,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = extras.primaryGlow
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDismissExtractFinished,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("CLOSE")
                }
                if (fin.success && fin.outputPath.isNotEmpty()) {
                    Button(
                        onClick = {
                            onDismissExtractFinished()
                            onLocatePath(fin.outputPath)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                        modifier = Modifier.weight(1.1f).height(48.dp).testTag("extract_finish_locate_btn")
                    ) {
                        Icon(Icons.Filled.Folder, contentDescription = null, tint = extras.background, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("LOCATE", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginManagerBody(
    toolsState: TkToolsState,
    onCreatePlugin: (String) -> Unit,
    onTogglePlugin: (com.example.viewmodel.PluginSchemeItem) -> Unit
) {
    val extras = LocalNeonExtras.current
    var newName by remember { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Neon3DCard(cornerRadius = 14.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Injection Schemes & Keys", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            placeholder = { Text("New scheme name...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onCreatePlugin(newName)
                                newName = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add", tint = extras.background)
                        }
                    }
                }
            }
        }
        items(toolsState.pluginSchemes, key = { it.path }) { item ->
            Neon3DCard(taskState = if (item.enabled) TaskVisualState.SUCCESS else TaskVisualState.IDLE, cornerRadius = 12.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                        Text(item.path, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(checked = item.enabled, onCheckedChange = { onTogglePlugin(item) })
                }
            }
        }
    }
}

@Composable
private fun RemoteManagementBody(
    toolsState: TkToolsState,
    onToggleServer: (Int) -> Unit,
    mcpDisabledTools: String = "",
    onUpdateMcpDisabledTools: (String) -> Unit = {}
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val rs = toolsState.remoteServer
    var portStr by remember { mutableStateOf("8080") }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Server & Logs, 1 = Tools, 2 = Help & API

    val disabledSet = remember(mcpDisabledTools) {
        mcpDisabledTools.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NeonSegmentBar(
            items = listOf("SERVICE", "TOOLS", "TIPS & API"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeTab == 0) {
                item {
                    Neon3DCard(
                        taskState = if (rs.isRunning) TaskVisualState.SUCCESS else TaskVisualState.IDLE,
                        cornerRadius = 4.dp
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("LAN HTTP & MCP Service", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                            Text(
                                text = if (rs.isRunning) "URL (token protected):\n${rs.url}" else "Serves workspace files, bookmarks, clipboard sync, MCP tools, and HTTP upload/download over local Wi-Fi.",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                color = if (rs.isRunning) extras.successGlow else extras.textMuted
                            )
                            if (rs.isRunning && rs.url.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("MCP Remote URL", rs.url))
                                    },
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Tokenized LAN URL", tint = extras.primaryGlow)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Copy Tokenized URL", color = extras.primaryGlow, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            OutlinedTextField(
                                value = portStr,
                                onValueChange = { portStr = it.filter { c -> c.isDigit() } },
                                label = { Text("Port (e.g. 8080)") },
                                enabled = !rs.isRunning,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onToggleServer(portStr.toIntOrNull() ?: 8080) },
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (rs.isRunning) extras.warningGlow else extras.primaryGlow
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("mcp_server_toggle_btn")
                            ) {
                                Text(
                                    text = if (rs.isRunning) "Stop MCP Server" else "Start MCP & Remote Server",
                                    color = extras.background,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "Requests: ${rs.requestCount} • Compact Token Mode: ${if (rs.compactMode) "ON" else "OFF"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.textMuted
                            )
                        }
                    }
                }
                item {
                    Neon3DCard(cornerRadius = 4.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Real-Time MCP Logs", style = MaterialTheme.typography.titleSmall, color = extras.secondaryGlow)
                            if (rs.recentLogs.isEmpty()) {
                                Text(rs.lastLog, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted)
                            } else {
                                rs.recentLogs.take(40).forEach { line ->
                                    Text(line, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textPrimary)
                                }
                            }
                        }
                    }
                }
            } else if (activeTab == 1) {
                item {
                    Neon3DCard(cornerRadius = 4.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("MCP Tools Control", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                            Text(
                                "Enable or disable individual MCP tools exposed to remote AI clients.",
                                fontSize = 11.5.sp,
                                color = extras.textMuted
                            )
                            HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 4.dp))
                            com.example.core.LanWebServerEngine.ALL_MCP_TOOLS.forEach { toolName ->
                                val enabled = !disabledSet.contains(toolName)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        toolName,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        color = if (enabled) extras.textPrimary else extras.textMuted,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { checked ->
                                            val next = disabledSet.toMutableSet()
                                            if (checked) next.remove(toolName) else next.add(toolName)
                                            onUpdateMcpDisabledTools(next.sorted().joinToString(","))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Neon3DCard(cornerRadius = 4.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("HTTP Dashboard & MCP Endpoints", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                            Text("• GET  /mcp/tools  — List enabled MCP tools", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textPrimary)
                            Text("• POST /mcp/call   — Invoke device_info, text/hex search & replace, apk_session_diff, etc.", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textPrimary)
                            Text("• GET  /bookmarks  — Saved folder bookmarks JSON", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.successGlow)
                            Text("• GET/POST /clipboard — Read or write phone clipboard", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.successGlow)
                            Text("• GET  /files/download?path=<rel>  — PC download", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textPrimary)
                            Text("• POST /files/upload?path=<rel>    — PC upload (max 64 MB)", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textPrimary)
                            HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 4.dp))
                            Text("Operation Tips", style = MaterialTheme.typography.titleSmall, color = extras.secondaryGlow)
                            Text("1. Open the tokenized URL in a PC browser on the same Wi-Fi to browse folders, edit clipboard, and use bookmarks.", fontSize = 11.5.sp, color = extras.textMuted)
                            Text("2. Keep your browser theme synced with the app (MT-style dark/light CSS is applied automatically).", fontSize = 11.5.sp, color = extras.textMuted)
                            Text("3. Short obfuscated Java/Smali class names (1–3 chars like a, R, A$1) are fully accepted by MCP tools.", fontSize = 11.5.sp, color = extras.textMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenColorPickerBody() {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    var hue by remember { mutableFloatStateOf(190f) }
    var sat by remember { mutableFloatStateOf(1f) }
    var value by remember { mutableFloatStateOf(1f) }
    var alpha by remember { mutableFloatStateOf(1f) }

    val picked = remember(hue, sat, value, alpha) {
        val hsv = floatArrayOf(hue, sat, value)
        val rgb = android.graphics.Color.HSVToColor((alpha * 255).toInt().coerceIn(0, 255), hsv)
        Color(rgb)
    }
    val hex8 = remember(picked) { String.format(Locale.US, "#%08X", picked.toArgb()) }
    val hex6 = remember(picked) { String.format(Locale.US, "#%06X", picked.toArgb() and 0xFFFFFF) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Neon3DCard(cornerRadius = 16.dp) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(picked)
                            .border(2.dp, extras.border, RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(hex8, fontFamily = JetBrainsMonoFontFamily, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary)
                        Text("RGB: $hex6", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.textMuted)
                    }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Color", hex8))
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Hex", tint = extras.primaryGlow)
                    }
                }

                Text("Hue: ${hue.toInt()}°", style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)

                Text("Saturation: ${(sat * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)

                Text("Value / Brightness: ${(value * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0f..1f)

                Text("Alpha: ${(alpha * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
                Slider(value = alpha, onValueChange = { alpha = it }, valueRange = 0f..1f)
            }
        }
    }
}

@Composable
private fun ExtractApkToolBody(
    installedApps: List<InstalledAppItem>,
    onInspectDetail: (InstalledAppItem) -> Unit,
    onExtractApp: (InstalledAppItem) -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0=USER APP, 1=SYSTEM APP
    var query by remember { mutableStateOf("") }

    val filtered = remember(installedApps, tab, query) {
        installedApps.filter { app ->
            val matchesTab = if (tab == 0) !app.isSystem else app.isSystem
            matchesTab && (query.isBlank() || app.label.contains(query, true) || app.packageName.contains(query, true))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NeonSegmentBar(
            items = listOf("USER APP", "SYSTEM APP"),
            selectedIndex = tab,
            onSelect = { tab = it }
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search ${filtered.size} apps...") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                Neon3DCard(cornerRadius = 12.dp, onClick = { onInspectDetail(app) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppPreviewIcon(
                            packageName = app.packageName,
                            drawable = app.icon,
                            contentDescription = app.label,
                            sizeDp = 42.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    app.label,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = extras.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (app.splitCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = extras.secondaryGlow.copy(alpha = 0.2f),
                                        modifier = Modifier.border(0.8.dp, extras.secondaryGlow.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                                    ) {
                                        Text(
                                            text = "SPLIT+${String.format(Locale.US, "%.1fMB", app.totalSizeBytes / (1024f * 1024f))}",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = extras.secondaryGlow,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                app.packageName,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                color = extras.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "v${app.versionName} (${app.versionCode}) • ${Formatter.formatFileSize(context, app.totalSizeBytes)}",
                                fontSize = 11.sp,
                                color = extras.primaryGlow
                            )
                        }
                        IconButton(onClick = { onExtractApp(app) }) {
                            Icon(Icons.Filled.Download, contentDescription = "Extract APK", tint = extras.successGlow)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtendedAppDetailDialog(
    detail: ExtendedAppDetail,
    onDismiss: () -> Unit,
    onLocate: (String) -> Unit,
    onExtract: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    var moreExpanded by remember { mutableStateOf(false) }
    val dataDir2 = remember(detail.packageName) {
        val extRoot = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
        val extPkg = "$extRoot/Android/data/${detail.packageName}"
        if (java.io.File(extPkg).exists()) extPkg else "N/A (Android scoped / not created)"
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Neon3DCard(taskState = TaskVisualState.IDLE, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth(0.92f)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppPreviewIcon(
                        packageName = detail.packageName,
                        drawable = detail.icon,
                        contentDescription = detail.label,
                        sizeDp = 44.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(detail.label, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(detail.packageName, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.primaryGlow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box {
                        IconButton(onClick = { moreExpanded = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "MORE", tint = extras.textPrimary)
                        }
                        DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Launch") },
                                leadingIcon = { Icon(Icons.Filled.Launch, contentDescription = null) },
                                onClick = {
                                    moreExpanded = false
                                    context.packageManager.getLaunchIntentForPackage(detail.packageName)?.let {
                                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        runCatching { context.startActivity(it) }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Details") },
                                onClick = {
                                    moreExpanded = false
                                    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${detail.packageName}")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(i) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Uninstall") },
                                onClick = {
                                    moreExpanded = false
                                    val i = Intent(Intent.ACTION_DELETE, Uri.parse("package:${detail.packageName}")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(i) }
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = extras.border)

                DetailKv("Version Code", "${detail.versionName} (${detail.versionCode})")
                DetailKv("File Size", Formatter.formatFileSize(context, detail.fileSizeBytes))
                DetailKv("Signature", detail.signatureSummary)
                DetailKv("Protection", detail.protectionSummary)
                DetailKv("Target SDK / Min SDK", "${detail.targetSdk} / ${detail.minSdk}")
                DetailKv("Installed", if (detail.isInstalled) "Yes (UID ${detail.uid})" else "No")
                DetailKv("Data Directory 1", detail.dataDir)
                DetailKv("Data Directory 2", dataDir2)
                DetailKvWithAction("APK Path", detail.apkPath, "LOCATE") {
                    onLocate(detail.apkPath)
                }
                DetailKv("First Install", fmt.format(Date(detail.firstInstallTimeMs)))
                DetailKv("Last Update", fmt.format(Date(detail.lastUpdateTimeMs)))

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(0.85f).height(48.dp)) {
                        Text("Close", fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = { onLocate(detail.apkPath) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("app_detail_locate_btn")
                    ) {
                        Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("LOCATE", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onExtract,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                        modifier = Modifier.weight(1.1f).height(48.dp)
                    ) {
                        Text("EXTRACT", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailKvWithAction(
    label: String,
    value: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val extras = LocalNeonExtras.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, fontSize = 11.5.sp, color = extras.textMuted, modifier = Modifier.width(104.dp))
        Text(
            value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.5.sp,
            color = extras.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = actionLabel,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = extras.primaryGlow,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(extras.primaryGlow.copy(alpha = 0.16f))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DetailKv(label: String, value: String) {
    val extras = LocalNeonExtras.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.5.sp, color = extras.textMuted, modifier = Modifier.width(120.dp))
        Text(value, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textPrimary, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ActivityRecordBody(@Suppress("UNUSED_PARAMETER") onRequestOverlayPerm: () -> Unit) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val trackerState by ActivityRecordTracker.state.collectAsStateWithLifecycle()
    val uiLogs by UiAnalysisEngine.activityLogs.collectAsStateWithLifecycle()
    val layoutNodes by UiAnalysisEngine.layoutSnapshot.collectAsStateWithLifecycle()
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Activity Logs, 1 = Layout Inspector
    var selectedNode by remember { mutableStateOf<UiAnalysisEngine.LayoutNode?>(null) }

    // Pressing Back first dismisses any active selection/overlay in Layout Inspector cleanly
    BackHandler(enabled = selectedNode != null) {
        selectedNode = null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NeonSegmentBar(
            items = listOf("ACTIVITY LOG", "LAYOUT INSPECTOR"),
            selectedIndex = activeTab,
            onSelect = {
                activeTab = it
                if (it != 1) selectedNode = null
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeTab == 0) {
                item {
                    Neon3DCard(cornerRadius = 4.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("UI Analysis & Activity Logging", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                            Text(
                                "Live in-app Activity & screen event tracker without requiring Accessibility or Overlay permissions.",
                                fontSize = 11.5.sp,
                                color = extras.textMuted
                            )
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Hide Notification", color = extras.textPrimary)
                                Switch(checked = trackerState.hideNotification, onCheckedChange = { ActivityRecordTracker.setHideNotification(it) })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("UI Logs", UiAnalysisEngine.formatLogsForExport()))
                                    },
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Copy Logs", fontSize = 11.5.sp) }
                                OutlinedButton(
                                    onClick = { UiAnalysisEngine.clearLogs() },
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Clear", fontSize = 11.5.sp) }
                            }
                        }
                    }
                }

                item {
                    Neon3DCard(taskState = TaskVisualState.SUCCESS, cornerRadius = 4.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Active Package / Class Info", style = MaterialTheme.typography.titleSmall, color = extras.successGlow)
                            Text("Package: ${trackerState.currentPackage}", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.textPrimary)
                            Text("Class: ${trackerState.currentClass}", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.primaryGlow)
                        }
                    }
                }

                items(uiLogs) { entry ->
                    Neon3DCard(cornerRadius = 4.dp) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "[${entry.timestamp}] ${entry.component} • ${entry.event}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = extras.primaryGlow
                            )
                            if (entry.detail.isNotBlank()) {
                                Text(entry.detail, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textMuted)
                            }
                        }
                    }
                }

                items(trackerState.history) { entry ->
                    Text(entry, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted, modifier = Modifier.padding(horizontal = 4.dp))
                }
            } else {
                item {
                    Button(
                        onClick = {
                            selectedNode = null
                            val act = context as? android.app.Activity
                            UiAnalysisEngine.inspectCurrentLayout(act)
                        },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ui_inspect_layout_btn")
                    ) {
                        Text("Inspect Current View Hierarchy", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
                if (layoutNodes.isEmpty()) {
                    item {
                        Text(
                            "Tap 'Inspect Current View Hierarchy' to capture live view bounds, IDs, visibility, and text previews.",
                            fontSize = 12.sp,
                            color = extras.textMuted,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                } else {
                    items(layoutNodes) { node ->
                        val isSelected = selectedNode == node
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = (node.depth.coerceAtMost(8) * 10).dp)
                                .background(
                                    if (isSelected) extras.primaryGlow.copy(alpha = 0.14f) else extras.surface,
                                    RoundedCornerShape(4.dp)
                                )
                                .border(
                                    if (isSelected) 1.2.dp else 0.6.dp,
                                    if (isSelected) extras.primaryGlow else extras.border,
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable { selectedNode = if (isSelected) null else node }
                                .padding(8.dp)
                        ) {
                            Text(
                                buildString {
                                    append(node.className)
                                    if (node.resourceId.isNotBlank()) append(" #${node.resourceId}")
                                    if (node.isClickable) append(" [clickable]")
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = extras.primaryGlow
                            )
                            Text(
                                "${node.bounds} • ${node.visibility}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = extras.textMuted
                            )
                            if (node.textPreview.isNotBlank()) {
                                Text("\"${node.textPreview}\"", fontSize = 10.5.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Docked, non-overlapping action bar for selected Layout Inspector node
        selectedNode?.let { node ->
            HorizontalDivider(color = extras.primaryGlow, thickness = 1.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "${node.className}${if (node.resourceId.isNotBlank()) " #${node.resourceId}" else ""} (${node.bounds})",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = extras.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val summary = "${node.className} id=${node.resourceId} bounds=${node.bounds} vis=${node.visibility} text=${node.textPreview}"
                            cm.setPrimaryClip(ClipData.newPlainText("Layout Node", summary))
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Copy Details", fontSize = 11.5.sp, color = extras.primaryGlow) }
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Bounds", node.bounds))
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("Bounds", fontSize = 11.5.sp, color = extras.primaryGlow) }
                    IconButton(onClick = { selectedNode = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear selection", tint = extras.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmaliInstructionsBody() {
    val extras = LocalNeonExtras.current
    var filter by remember { mutableStateOf("") }
    val opcodes = remember {
        listOf(
            Triple("0x12", "const/4 vA, #+B", "Move 4-bit sign-extended constant (-8..7) into vA."),
            Triple("0x14", "const vAA, #+BBBBBBBB", "Move 32-bit literal constant into vAA."),
            Triple("0x1A", "const-string vAA, string@BBBB", "Load string reference into register vAA."),
            Triple("0x0E", "return-void", "Return from a void method."),
            Triple("0x0F", "return vAA", "Return single-word non-object value in vAA."),
            Triple("0x11", "return-object vAA", "Return object reference in vAA."),
            Triple("0x38", "if-eqz vAA, +BBBB", "Branch to offset if vAA == 0."),
            Triple("0x39", "if-nez vAA, +BBBB", "Branch to offset if vAA != 0."),
            Triple("0x22", "new-instance vAA, type@BBBB", "Allocate new object of specified type into vAA."),
            Triple("0x54", "iget-object vA, vB, field@CCCC", "Read object field from instance vB into vA."),
            Triple("0x5B", "iput-object vA, vB, field@CCCC", "Write object vA into instance field on vB."),
            Triple("0x62", "sget-object vAA, field@BBBB", "Read static object field into vAA."),
            Triple("0x6E", "invoke-virtual {vC..vG}, meth@BBBB", "Invoke virtual instance method."),
            Triple("0x70", "invoke-direct {vC..vG}, meth@BBBB", "Invoke constructor or private method."),
            Triple("0x71", "invoke-static {vC..vG}, meth@BBBB", "Invoke static class method.")
        )
    }
    val shown = opcodes.filter {
        filter.isBlank() || it.second.contains(filter, true) || it.third.contains(filter, true)
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search opcode or syntax...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.first + it.second }) { (hex, syntax, desc) ->
                Neon3DCard(cornerRadius = 12.dp) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("$hex  •  $syntax", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = extras.primaryGlow)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = extras.textMuted)
                    }
                }
            }
        }
    }
}
