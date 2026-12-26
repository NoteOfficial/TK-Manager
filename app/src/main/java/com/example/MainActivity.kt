package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.i18n.stringsFor
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.statusBarsPadding
import com.example.ui.components.InAppNotificationHost
import com.example.ui.components.MtLoadingProgressDialog
import com.example.ui.components.Neon3DGlassDialog
import com.example.ui.components.Neon3DGlassPopup
import com.example.ui.components.NeonTopAppBar
import com.example.ui.components.ScanReportGlassPopup
import com.example.ui.screens.ApkSplitScreen
import com.example.ui.screens.ArscEditorModal
import com.example.ui.screens.ArscOpenWithDialog
import com.example.ui.screens.BulkReplaceModal
import com.example.ui.screens.CloneApkDialog
import com.example.ui.screens.CodeEditorOverlay
import com.example.ui.screens.DexEditorPlusModal
import com.example.ui.screens.DexOpenWithDialog
import com.example.ui.screens.DexRedivisionDialog
import com.example.ui.screens.HtmlPreviewModal
import com.example.ui.screens.InjectComponentDialog
import com.example.core.ApkFunctionSuiteEngine
import com.example.core.LanQuickTransferEngine
import com.example.core.UiAnalysisEngine
import com.example.core.WorkspaceStorageEngine
import com.example.ui.screens.BatchRenameModal
import com.example.ui.screens.DexDiffModal
import com.example.ui.screens.FileListExportModal
import com.example.ui.screens.HexCompareModal
import com.example.ui.screens.ImageViewerModal
import com.example.ui.screens.KeystoreManagerModal
import com.example.ui.screens.MusicPlayerModal
import com.example.ui.screens.SoEditorModal
import com.example.ui.screens.SqliteEditorModal
import com.example.ui.screens.KillSignatureVerificationDialog
import com.example.ui.screens.MtAddArchiveDialog
import com.example.ui.screens.MtApkFunctionMenuDialog
import com.example.ui.screens.MtApkTapInfoDialog
import com.example.ui.screens.MtSignApkDialog
import com.example.ui.screens.MtVectorPreviewDialog
import com.example.ui.screens.MtXmlOpenWithDialog
import com.example.ui.screens.MultiBufferTextEditorOverlay
import com.example.ui.screens.PendingDexApkUpdateDialog
import com.example.ui.screens.PreferencesModal
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TkDrawerSheetContent
import com.example.ui.screens.TkFontPreviewModal
import com.example.ui.screens.TkManagerScreen
import com.example.ui.screens.TkSidebarToolModal
import com.example.ui.screens.VirtualApkBrowserModal
import com.example.ui.screens.WebFunctionsDialog
import com.example.ui.screens.XmlBatchReplaceDialog
import com.example.data.AnimationMode
import com.example.ui.theme.ApkSplitTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.ActivePane
import com.example.viewmodel.BulkReplaceTarget
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val bootTheme = com.example.data.PreferencesRepository.readBootThemeMode(this)
        val bootBg = when (bootTheme) {
            com.example.data.ThemeMode.LIGHT -> android.graphics.Color.WHITE
            com.example.data.ThemeMode.BLUE -> android.graphics.Color.parseColor("#060E1D")
            com.example.data.ThemeMode.GOLDEN -> android.graphics.Color.parseColor("#070512")
            com.example.data.ThemeMode.DARK -> android.graphics.Color.BLACK
        }
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bootBg))
        val isLightBoot = bootTheme == com.example.data.ThemeMode.LIGHT
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = isLightBoot
            isAppearanceLightNavigationBars = isLightBoot
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ApkSplitRootApp(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onHostResume()
    }

    internal fun applyScreenSecure(enabled: Boolean) {
        if (enabled) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

@Composable
fun ApkSplitRootApp(viewModel: MainViewModel) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tkToolsState by viewModel.tkTools.state.collectAsStateWithLifecycle()
    val suiteState by viewModel.apkSplitSuite.state.collectAsStateWithLifecycle()
    val history by viewModel.historyRecords.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val strings = stringsFor(prefs.language)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    var promptedFilePermThisSession by rememberSaveable { mutableStateOf(false) }
    var showTerminalDialog by remember { mutableStateOf(false) }
    var imageViewerPath by remember { mutableStateOf<String?>(null) }
    var musicPlayerPath by remember { mutableStateOf<String?>(null) }
    var hexComparePair by remember { mutableStateOf<Pair<String, String>?>(null) }
    var activeSqlitePath by remember { mutableStateOf<String?>(null) }
    var batchRenamePaths by remember { mutableStateOf<List<String>?>(null) }
    var dexDiffPair by remember { mutableStateOf<Pair<String, String>?>(null) }
    var quickTransferInitialFile by remember { mutableStateOf<String?>(null) }
    var activeSoPath by remember { mutableStateOf<String?>(null) }
    var fontPreviewPath by remember { mutableStateOf<String?>(null) }
    var exportListTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val extrasForSync = LocalNeonExtras.current
    LaunchedEffect(prefs.mcpDisabledTools, bookmarks, extrasForSync.isDark) {
        viewModel.tkTools.syncRemoteServerConfig(
            disabledToolsCsv = prefs.mcpDisabledTools,
            bookmarkPaths = bookmarks.map { it.path },
            isDarkTheme = extrasForSync.isDark
        )
    }

    val launchStandaloneTerminal: (String, String, String) -> Unit = { initialDir, title, initialCmd ->
        val intent = Intent(context, TerminalActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            putExtra(TerminalActivity.EXTRA_INITIAL_DIR, initialDir)
            putExtra(TerminalActivity.EXTRA_TITLE, title)
            if (initialCmd.isNotBlank()) putExtra(TerminalActivity.EXTRA_INITIAL_CMD, initialCmd)
        }
        runCatching { context.startActivity(intent) }.onFailure { showTerminalDialog = true }
    }

    val launchVideoPlayer: (String) -> Unit = { path ->
        UiAnalysisEngine.record("Player", "Opened VideoPlayer: ${java.io.File(path).name}")
        val intent = Intent(context, VideoPlayerActivity::class.java).apply {
            putExtra(VideoPlayerActivity.EXTRA_VIDEO_PATH, path)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            viewModel.postNotice("Video Player", "Unable to launch player: ${it.message}")
        }
    }

    LaunchedEffect(uiState.selectedBottomTab) {
        val tabName = when (uiState.selectedBottomTab) {
            0 -> "TK Manager"
            1 -> "ApkSplit"
            else -> "Profile"
        }
        UiAnalysisEngine.record("Navigation", "Switched to tab: $tabName")
    }

    val legacyStorageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionAndWorkspace(showPopup = false)
    }

    val requestStartupFilePermission: () -> Unit = {
        if (!promptedFilePermThisSession && !com.example.core.WorkspaceStorageEngine.hasAllFilesPermission(context)) {
            promptedFilePermThisSession = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val appIntent = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                val fallbackIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                if (runCatching { context.startActivity(appIntent) }.isFailure) {
                    runCatching { context.startActivity(fallbackIntent) }
                }
            } else {
                legacyStorageLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    )
                )
            }
        }
    }

    val safTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            viewModel.updatePreferences { it.copy(safTreeUri = uri.toString()) }
            viewModel.refreshPermissionAndWorkspace(showPopup = false)
        }
    }

    val safDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importDocumentsViaSaf(uris, openInSplitAfter = uiState.selectedBottomTab == 1)
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        requestStartupFilePermission()
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !com.example.core.AppNotificationHelper.hasNotificationPermission(context)
        ) {
            val launched = runCatching {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }.isSuccess
            if (!launched) {
                requestStartupFilePermission()
            }
        } else {
            requestStartupFilePermission()
        }
    }

    val sysDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
    val effectiveThemeMode = if (prefs.followSystemTheme) {
        if (sysDarkTheme) com.example.data.ThemeMode.DARK else com.example.data.ThemeMode.LIGHT
    } else {
        prefs.themeMode
    }

    val isPinActive = remember { com.example.security.AppLockGuard.isPinEnabled(context) }
    var pinUnlocked by rememberSaveable {
        mutableStateOf(!isPinActive)
    }
    LaunchedEffect(prefs.screenSecureEnabled) {
        (context as? MainActivity)?.applyScreenSecure(prefs.screenSecureEnabled)
    }

    ApkSplitTheme(
        themeMode = effectiveThemeMode,
        highlightIntensity = prefs.highlightIntensity,
        uiScale = prefs.uiScale,
        animationSmoothness = prefs.animationSmoothness,
        animationMode = prefs.animationMode
    ) {
        val extras = LocalNeonExtras.current

        if (!pinUnlocked && isPinActive) {
            var pinInput by remember { mutableStateOf("") }
            var lockError by remember { mutableStateOf<String?>(null) }
            Surface(
                color = extras.background,
                modifier = Modifier.fillMaxSize().statusBarsPadding()
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "App Locked",
                            tint = extras.primaryGlow,
                            modifier = Modifier.height(48.dp)
                        )
                        Text(
                            text = "ApkSplit dev Locked",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = extras.textPrimary
                        )
                        Text(
                            text = "Enter your PIN to unlock the workspace.",
                            fontSize = 12.5.sp,
                            color = extras.textMuted
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 12) pinInput = it.filter(Char::isDigit) },
                            label = { Text("PIN") },
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("app_lock_pin_input")
                        )
                        if (lockError != null) {
                            Text(lockError.orEmpty(), fontSize = 12.sp, color = extras.warningGlow)
                        }
                        Button(
                            onClick = {
                                val res = com.example.security.AppLockGuard.verifyPin(context, pinInput)
                                if (res.unlocked) {
                                    pinUnlocked = true
                                    pinInput = ""
                                    lockError = null
                                } else {
                                    lockError = res.message
                                    pinInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("app_lock_unlock_btn")
                        ) {
                            Text("Unlock", color = extras.background, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            return@ApkSplitTheme
        }

        androidx.activity.compose.BackHandler(enabled = uiState.selectedBottomTab != 0) {
            viewModel.selectBottomTab(0)
        }
        androidx.activity.compose.BackHandler(enabled = drawerState.isOpen) {
            drawerScope.launch { drawerState.close() }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = uiState.selectedBottomTab == 0,
            drawerContent = {
                TkDrawerSheetContent(
                    customWorkspaceDir = prefs.customWorkspaceDir,
                    openBufferCount = tkToolsState.openBuffers.size,
                    followSystemTheme = prefs.followSystemTheme,
                    customLocalPaths = prefs.customLocalPaths,
                    showLocalSection = prefs.showLocalSection,
                    showToolsSection = prefs.showToolsSection,
                    onNavigateRoot = { viewModel.navigatePane(uiState.activePane, "/") },
                    onNavigateStorage = {
                        val storagePath = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
                        viewModel.navigatePane(uiState.activePane, storagePath)
                    },
                    onNavigatePath = { path -> viewModel.navigatePane(uiState.activePane, path) },
                    onOpenTool = { tool -> viewModel.tkTools.openSidebarTool(tool) },
                    onRestoreTextEditor = {
                        if (tkToolsState.openBuffers.isNotEmpty()) {
                            viewModel.tkTools.restoreEditor()
                        } else {
                            val activeDir = if (uiState.activePane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
                            viewModel.tkTools.openNewScratchBuffer(activeDir)
                        }
                    },
                    onOpenTerminal = {
                        val activeDir = if (uiState.activePane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
                        launchStandaloneTerminal(activeDir, "Terminal Simulator", "")
                    },
                    onOpenRecycleBin = {
                        val recycleDir = com.example.core.WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, ".recycle").absolutePath
                        viewModel.navigatePane(uiState.activePane, recycleDir)
                    },
                    onToggleDarkLight = { isDark -> viewModel.toggleDarkLightTheme(isDark) },
                    onToggleFollowSystemTheme = { viewModel.toggleFollowSystemTheme() },
                    onToggleLocalSection = { visible -> viewModel.setDrawerSectionVisible(isLocal = true, visible = visible) },
                    onToggleToolsSection = { visible -> viewModel.setDrawerSectionVisible(isLocal = false, visible = visible) },
                    onAddLocalPath = { path -> viewModel.addCustomLocalPath(path) },
                    onRemoveLocalPath = { path -> viewModel.removeCustomLocalPath(path) },
                    onCleanTemp = { viewModel.cleanTempDirectory() },
                    onOpenPreferences = { viewModel.setPreferencesOpen(true) },
                    onCloseDrawer = { drawerScope.launch { drawerState.close() } }
                )
            }
        ) {
            Scaffold(
                containerColor = extras.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (uiState.selectedBottomTab != 0) {
                    val subtitle = when (uiState.selectedBottomTab) {
                        1 -> strings.installPriorityHint
                        else -> strings.appVersionTag
                    }
                    NeonTopAppBar(
                        title = strings.appTitle,
                        subtitle = subtitle,
                        taskState = uiState.taskState,
                        installerBadge = if (uiState.rootAvailable) "Root" else "System Installer",
                        isRootActive = uiState.rootAvailable
                    )
                }
            },
            bottomBar = {
                val navBg = extras.surface
                val navDivider = extras.border
                val navIndicator = extras.primaryGlow.copy(alpha = if (extras.isDark) 0.16f else 0.14f)
                Column {
                    HorizontalDivider(color = navDivider, thickness = 0.8.dp)
                    NavigationBar(
                        containerColor = navBg,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        val navColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = extras.primaryGlow,
                            selectedTextColor = extras.primaryGlow,
                            indicatorColor = navIndicator,
                            unselectedIconColor = extras.textMuted,
                            unselectedTextColor = extras.textMuted
                        )

                    NavigationBarItem(
                        selected = uiState.selectedBottomTab == 0,
                        onClick = { viewModel.selectBottomTab(0) },
                        icon = {
                            Icon(
                                if (uiState.selectedBottomTab == 0) Icons.Filled.FolderCopy else Icons.Outlined.FolderCopy,
                                contentDescription = strings.tabTkManager
                            )
                        },
                        label = { Text(strings.tabTkManager, maxLines = 1) },
                        colors = navColors,
                        modifier = Modifier.testTag("bottom_tab_tk_manager")
                    )

                    NavigationBarItem(
                        selected = uiState.selectedBottomTab == 1,
                        onClick = { viewModel.selectBottomTab(1) },
                        icon = {
                            Icon(
                                if (uiState.selectedBottomTab == 1) Icons.Filled.Build else Icons.Outlined.Build,
                                contentDescription = strings.tabApkSplit
                            )
                        },
                        label = { Text(strings.tabApkSplit, maxLines = 1) },
                        colors = navColors,
                        modifier = Modifier.testTag("bottom_tab_apksplit")
                    )

                    NavigationBarItem(
                        selected = uiState.selectedBottomTab == 2,
                        onClick = { viewModel.selectBottomTab(2) },
                        icon = {
                            Icon(
                                if (uiState.selectedBottomTab == 2) Icons.Filled.Person else Icons.Outlined.Person,
                                contentDescription = strings.tabProfile
                            )
                        },
                        label = { Text(strings.tabProfile, maxLines = 1) },
                        colors = navColors,
                        modifier = Modifier.testTag("bottom_tab_profile")
                    )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Keep TK Manager alive in memory (0ms instant switch back, scroll/history preserved)
                // while skipping measure/layout/draw completely when another tab is active.
                val isTkActive = uiState.selectedBottomTab == 0
                val isMinimalAnim = extras.animationMode == AnimationMode.MINIMAL
                val tkProgress by animateFloatAsState(
                    targetValue = if (isTkActive) 1f else 0f,
                    animationSpec = if (isMinimalAnim) tween(0) else spring(dampingRatio = 0.82f, stiffness = 420f),
                    label = "tk_tab_3d"
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layout { measurable, constraints ->
                            if (isTkActive) {
                                val placeable = measurable.measure(constraints)
                                layout(placeable.width, placeable.height) {
                                    placeable.place(0, 0)
                                }
                            } else {
                                layout(0, 0) {}
                            }
                        }
                        .graphicsLayer {
                            if (!isMinimalAnim) {
                                val p = tkProgress.coerceIn(0f, 1f)
                                cameraDistance = 14f * density
                                alpha = 0.35f + 0.65f * p
                                val s = 0.965f + 0.035f * p
                                scaleX = s
                                scaleY = s
                                rotationY = (1f - p) * -4.5f
                            }
                        }
                ) {
                    TkManagerScreen(
                        uiState = uiState,
                        prefs = prefs,
                        bookmarks = bookmarks,
                        strings = strings,
                        onRequestAllFilesPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                runCatching { context.startActivity(intent) }
                            } else {
                                legacyStorageLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_EXTERNAL_STORAGE,
                                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                                    )
                                )
                            }
                        },
                        onOpenSafFolderPicker = { safTreeLauncher.launch(null) },
                        onInitWorkspace = { viewModel.refreshPermissionAndWorkspace(showPopup = false) },
                        onCleanTemp = { viewModel.cleanTempDirectory() },
                        onSetActivePane = viewModel::setActivePane,
                        onNavigatePane = viewModel::navigatePane,
                        onNavigateUp = viewModel::navigateUp,
                        onRefreshPanes = viewModel::refreshBothPanes,
                        onToggleSelect = viewModel::toggleSelectEntry,
                        onSelectAll = viewModel::selectAllInPane,
                        onClearSelection = viewModel::clearSelection,
                        onToggleDualPane = {
                            viewModel.updatePreferences { it.copy(dualPaneEnabled = !it.dualPaneEnabled) }
                        },
                        onCopyOther = viewModel::copySelectedToOtherPane,
                        onMoveOther = viewModel::moveSelectedToOtherPane,
                        onDeleteSelected = viewModel::deleteSelected,
                        onCreateFolder = viewModel::createNewFolder,
                        onCreateFile = viewModel::createNewFile,
                        onRenameFile = viewModel::renameSelected,
                        onCompressSelected = viewModel::compressSelectedToZip,
                        onExtractArchive = viewModel::extractArchiveFile,
                        onBrowseArchive = viewModel::browseArchive,
                        onInspectApk = viewModel::inspectApk,
                        onSignApk = viewModel::signApkFile,
                        onMergeSplit = { p -> viewModel.runDirectAntiSplit(listOf(p), switchToTab = true) },
                        onInstallApk = { p -> viewModel.requestInstallPackages(listOf(p), java.io.File(p).name) },
                        onOpenEditor = viewModel::openTextOrHexInEditor,
                        onShowHashes = viewModel::showFileHashes,
                        onBookmarkPath = viewModel::addBookmark,
                        onRemoveBookmark = viewModel::removeBookmark,
                        onOpenDrawer = { drawerScope.launch { drawerState.open() } },
                        openBufferCount = tkToolsState.openBuffers.size,
                        onRestoreMinimizedEditor = { viewModel.tkTools.restoreEditor() },
                        onOpenVirtualApk = { apkPath -> viewModel.tkTools.openVirtualApk(apkPath) },
                        onPromptDexOpenWith = { dexPath -> viewModel.tkTools.promptDexOpenWith(null, null, dexPath) },
                        onPromptArscOpenWith = { arscPath -> viewModel.tkTools.promptArscOpenWith(null, arscPath) },
                        onPromptHtmlFunctions = { htmlPath -> viewModel.tkTools.promptHtmlFunctions(htmlPath) },
                        onOpenBufferEditor = { path, kind -> viewModel.tkTools.openFileInBufferEditor(path, kind) },
                        onApkTapInfo = { apkPath -> viewModel.tkTools.showApkQuickInfo(apkPath) },
                        onShareFile = { filePath ->
                            runCatching {
                                val f = java.io.File(filePath)
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                val mime = if (f.extension.equals("apk", true)) "application/vnd.android.package-archive" else "*/*"
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = mime
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share ${f.name}"))
                            }
                        },
                        onPromptAddToArchive = { targetArchive, sources ->
                            viewModel.tkTools.promptAddToArchive(targetArchive, sources)
                        },
                        onPromptAddToArchiveWithPrefix = { targetArchive, sources, prefix ->
                            viewModel.tkTools.promptAddToArchive(targetArchive, sources, prefix)
                        },
                        leftVirtualApk = tkToolsState.leftVirtualApk,
                        rightVirtualApk = tkToolsState.rightVirtualApk,
                        onVirtualApkNavigate = { pane, prefix -> viewModel.tkTools.navigateVirtualApk(prefix, pane) },
                        onVirtualApkClose = { pane -> viewModel.tkTools.closeVirtualApk(pane) },
                        onVirtualApkRefresh = { pane -> viewModel.tkTools.refreshVirtualApk(pane) },
                        onVirtualApkExtractEntry = { apkPath, entryPath, isFolder, destDir ->
                            viewModel.tkTools.extractVirtualEntryToDir(apkPath, entryPath, isFolder, destDir)
                        },
                        onVirtualApkDeleteEntry = { apkPath, entryPath, isFolder, pane ->
                            viewModel.tkTools.deleteVirtualEntry(apkPath, entryPath, isFolder, pane)
                        },
                        onVirtualApkRenameEntry = { apkPath, oldPath, newName, isFolder, pane ->
                            viewModel.tkTools.renameVirtualEntry(apkPath, oldPath, newName, isFolder, pane)
                        },
                        onVirtualApkOpenExtracted = { apkPath, entryName, kind ->
                            viewModel.tkTools.extractVirtualEntryToTemp(apkPath, entryName) { tempPath ->
                                when (kind) {
                                    "SO" -> activeSoPath = tempPath
                                    "FONT" -> fontPreviewPath = tempPath
                                    "IMAGE" -> imageViewerPath = tempPath
                                    "AUDIO" -> musicPlayerPath = tempPath
                                    "SQLITE" -> activeSqlitePath = tempPath
                                    "VIDEO" -> launchVideoPlayer(tempPath)
                                }
                            }
                        },
                        onVirtualApkFunction = { apkPath -> viewModel.tkTools.openApkFunctionMenu(apkPath) },
                        onVirtualApkOpenManifest = { apkPath -> viewModel.tkTools.promptXmlOpenWith(apkPath, "AndroidManifest.xml") },
                        onVirtualApkOpenDex = { apkPath, dexEntry -> viewModel.tkTools.promptDexOpenWith(apkPath, dexEntry, null) },
                        onVirtualApkOpenArsc = { apkPath -> viewModel.tkTools.promptArscOpenWith(apkPath, null) },
                        onVirtualApkOpenXml = { apkPath, entry -> viewModel.tkTools.promptXmlOpenWith(apkPath, entry) },
                        onVirtualApkOpenBuffer = { apkPath, entry -> viewModel.tkTools.openApkEntryInBufferEditor(apkPath, entry) },
                        onToggleHiddenFiles = { show -> viewModel.setShowHiddenFiles(show) },
                        onSetSortMode = { mode -> viewModel.setSortMode(mode) },
                        onSwapWindows = { viewModel.swapWindows() },
                        onSetHomePath = { path -> viewModel.setHomePath(path) },
                        onOpenTerminal = {
                            val activeDir = if (uiState.activePane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
                            launchStandaloneTerminal(activeDir, "Terminal Simulator", "")
                        },
                        onOpenPreferences = { viewModel.setPreferencesOpen(true) },
                        onExitApp = { (context as? android.app.Activity)?.finish() },
                        onRunRecursiveSearch = { root, q, sub, content ->
                            viewModel.runRecursiveSearch(root, q, sub, content)
                        },
                        onCancelSearch = { viewModel.cancelRecursiveSearch() },
                        onClearSearchResults = { viewModel.clearSearchResults() },
                        onLocateSearchResult = { path -> viewModel.locatePathInTkManager(path) },
                        onPreviewHtmlDirect = { path -> viewModel.tkTools.openHtmlOfflinePreview(path) },
                        onOpenImageViewer = { path ->
                            UiAnalysisEngine.record("Viewer", "Opened ImageViewer: ${java.io.File(path).name}")
                            imageViewerPath = path
                        },
                        onOpenMusicPlayer = { path ->
                            UiAnalysisEngine.record("Player", "Opened MusicPlayer: ${java.io.File(path).name}")
                            musicPlayerPath = path
                        },
                        onOpenHexCompare = { left, right ->
                            UiAnalysisEngine.record("HexCompare", "Comparing ${java.io.File(left).name} vs ${java.io.File(right).name}")
                            hexComparePair = left to right
                        },
                        onOpenTarArchive = { path -> viewModel.tkTools.extractTarArchive(path) },
                        onOpenSqlite = { path ->
                            UiAnalysisEngine.record("SQLite", "Opened ${java.io.File(path).name}")
                            activeSqlitePath = path
                        },
                        onOpenVideo = { path -> launchVideoPlayer(path) },
                        onOpenBatchRename = { paths ->
                            if (paths.isNotEmpty()) batchRenamePaths = paths
                        },
                        onOpenDexDiff = { left, right ->
                            UiAnalysisEngine.record("DexDiff", "Comparing ${java.io.File(left).name} vs ${java.io.File(right).name}")
                            dexDiffPair = left to right
                        },
                        onQuickTransferFile = { path ->
                            val receiveDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "QuickTransfer")
                            if (!LanQuickTransferEngine.getInstance().isRunning) {
                                LanQuickTransferEngine.getInstance().start(receiveDir)
                            }
                            quickTransferInitialFile = path
                            viewModel.tkTools.openSidebarTool(com.example.viewmodel.TkSidebarTool.QUICK_TRANSFER)
                        },
                        onOpenSoEditor = { path ->
                            UiAnalysisEngine.record("SO Editor", "Opened ${java.io.File(path).name}")
                            activeSoPath = path
                        },
                        onOpenFileListExport = { path, isArch ->
                            UiAnalysisEngine.record("ExportList", "Exporting ${java.io.File(path).name}")
                            exportListTarget = path to isArch
                        },
                        onUpdatePrefs = { transform -> viewModel.updatePreferences(transform) },
                        onStatusNotice = { msg -> viewModel.postNotice("TK Manager", msg) }
                    )
                }

                if (uiState.selectedBottomTab == 1) {
                    Smooth3DTabEnter(tabKey = 1, isMinimal = isMinimalAnim) {
                        ApkSplitScreen(
                            uiState = uiState,
                            suiteState = suiteState,
                            suiteController = viewModel.apkSplitSuite,
                            strings = strings,
                            onSelectSegment = viewModel::selectApkSplitSegment,
                            onImportViaSaf = { safDocumentLauncher.launch(arrayOf("*/*")) },
                            onJumpToWorkspacePicker = { viewModel.selectBottomTab(0) },
                            onToggleSplitId = viewModel::toggleSplitItem,
                            onUpdateOutputName = viewModel::updateMergeOutputName,
                            onToggleAutoSign = viewModel::toggleAutoSignMerged,
                            onRunSplitMerge = viewModel::runSplitMerge,
                            onInstallApk = viewModel::requestInstallPackages,
                            onInspectApk = viewModel::inspectApk,
                            onSignApk = viewModel::signApkFile,
                            onOpenApkEntry = viewModel::openApkEntryInEditor,
                            onLoadInstalledAppSplits = { appItem ->
                                val paths = listOfNotNull(appItem.appInfo.sourceDir) + appItem.appInfo.splitSourceDirs.orEmpty()
                                viewModel.runDirectAntiSplit(
                                    paths,
                                    outputBaseName = "${appItem.label}_${appItem.versionName}",
                                    switchToTab = true
                                )
                            },
                            onUpdateAppSearch = viewModel::updateAppSearchQuery,
                            onToggleSystemApps = viewModel::toggleIncludeSystemApps,
                            onRefreshApps = viewModel::loadInstalledApps,
                            onExportApp = viewModel::exportInstalledApp
                        )
                    }
                } else if (uiState.selectedBottomTab == 2) {
                    Smooth3DTabEnter(tabKey = 2, isMinimal = isMinimalAnim) {
                        ProfileScreen(
                            prefs = prefs,
                            history = history,
                            logoPreviewState = uiState.logoSlotPreviewState,
                            strings = strings,
                            onOpenPreferences = { viewModel.setPreferencesOpen(true) },
                            onCycleLogoState = viewModel::cycleLogoPreviewState,
                            onSelectTheme = viewModel::setThemeMode,
                            onSelectLanguage = viewModel::setLanguage,
                            onUpdatePrefs = viewModel::updatePreferences,
                            onDeleteHistoryItem = viewModel::deleteHistoryItem,
                            onClearHistory = viewModel::clearAllHistory
                        )
                    }
                }
            }
        }
        } // end ModalNavigationDrawer

        // Tab 1 Sidebar Tools & Extract APK Modal
        TkSidebarToolModal(
            toolsState = tkToolsState,
            installedApps = uiState.installedApps,
            onClose = {
                quickTransferInitialFile = null
                viewModel.tkTools.closeSidebarTool()
            },
            onCreatePlugin = { name -> viewModel.tkTools.createSamplePluginScheme(name) },
            onTogglePlugin = { item -> viewModel.tkTools.togglePluginScheme(item) },
            onToggleRemoteServer = { port -> viewModel.tkTools.toggleRemoteServer(port) },
            onInspectAppDetail = { appItem -> viewModel.tkTools.inspectAppDetail(appItem) },
            onDismissAppDetail = { viewModel.tkTools.dismissAppDetail() },
            onExtractApp = { appItem -> viewModel.tkTools.extractAppToExtractedFolder(appItem) },
            onDismissExtractFinished = { viewModel.tkTools.dismissExtractFinished() },
            onLocatePath = { path ->
                viewModel.tkTools.closeSidebarTool()
                viewModel.locatePathInTkManager(path)
            },
            onRequestOverlayPerm = {},
            mcpDisabledTools = prefs.mcpDisabledTools,
            onUpdateMcpDisabledTools = { nextCsv ->
                viewModel.updatePreferences { it.copy(mcpDisabledTools = nextCsv) }
            },
            sftpProfilesJson = prefs.sftpProfilesJson,
            onSaveSftpProfilesJson = { nextJson ->
                viewModel.updatePreferences { it.copy(sftpProfilesJson = nextJson) }
            },
            customWorkspaceDir = prefs.customWorkspaceDir,
            quickTransferInitialFile = quickTransferInitialFile,
            onOpenSshTerminal = { title, cmd ->
                val activeDir = if (uiState.activePane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
                launchStandaloneTerminal(activeDir, title, cmd)
            },
            onStatusNotice = { msg -> viewModel.postNotice("Quick Transfer", msg) }
        )

        // Virtual APK browser now lives inline inside the active dual-pane (MT Manager behavior)
        if (tkToolsState.pendingDexOpenTarget != null) {
            DexOpenWithDialog(
                onSelectMode = { mode -> viewModel.tkTools.executeDexOpenWith(mode) },
                onDismiss = { viewModel.tkTools.dismissDexOpenPrompt() }
            )
        }

        tkToolsState.dexEditor?.let { dEditor ->
            val dexKeyProfiles = remember(dEditor.activeDexEntry, suiteState.keyProfiles) {
                viewModel.tkTools.getDexKeyProfiles()
            }
            DexEditorPlusModal(
                state = dEditor,
                onSwitchDex = { entry -> viewModel.tkTools.switchDexEditorEntry(entry) },
                onToggleMultiDex = { entry -> viewModel.tkTools.toggleMultiDexSelection(entry) },
                onSelectTab = { tab -> viewModel.tkTools.setDexEditorTab(tab) },
                onOpenClass = { desc -> viewModel.tkTools.openSmaliClassInDexEditor(desc) },
                onSwitchSmaliTab = { idx -> viewModel.tkTools.switchSmaliTab(idx) },
                onCloseSmaliTab = { idx -> viewModel.tkTools.closeSmaliTab(idx) },
                onUpdateSmali = { txt -> viewModel.tkTools.updateActiveSmaliContent(txt) },
                onCompileSmali = { viewModel.tkTools.compileActiveSmaliToDex() },
                onUpdateCompileOpts = { v, s, l, p, pr, loc -> viewModel.tkTools.updateDexCompileOpts(v, s, l, p, pr, loc) },
                onSearchDex = { q, sc, mc, rx, ex ->
                    viewModel.tkTools.addDexSearchHistory(q)
                    viewModel.tkTools.runDexSearch(q, sc, mc, rx, ex)
                },
                onOpenBulkReplaceStrings = { viewModel.tkTools.openBulkReplace(BulkReplaceTarget.DEX_STRINGS) },
                onReloadStrings = { viewModel.tkTools.reloadDexStrings() },
                onToggleTranslationMode = { viewModel.tkTools.toggleDexTranslationMode() },
                onQuickReplaceStrings = { f, r, mc -> viewModel.tkTools.quickReplaceDexString(f, r, mc) },
                onUpdateStringTranslation = { orig, trans -> viewModel.tkTools.updateDexStringTranslation(orig, trans) },
                onApplyTranslations = { viewModel.tkTools.applyDexStringTranslations() },
                onToggleAutoSign = { viewModel.tkTools.toggleDexAutoSign() },
                onUpdateSignSettings = { scheme, keyId -> viewModel.tkTools.updateDexSignSettings(scheme, keyId) },
                keyProfiles = dexKeyProfiles,
                onSaveAndExit = { viewModel.tkTools.saveAndExitDexEditor() },
                onClose = { viewModel.tkTools.closeDexEditor() },
                onOpenMultiDexPicker = { viewModel.tkTools.setDexMultiDexPickerVisible(true) },
                onConfirmMultiDex = { sel -> viewModel.tkTools.applyMultiDexSelection(sel) },
                onDismissMultiDex = { viewModel.tkTools.setDexMultiDexPickerVisible(false) },
                onClearSearchResults = { viewModel.tkTools.clearDexSearchResults() },
                onDeleteSearchHistory = { h -> viewModel.tkTools.removeDexSearchHistory(h) },
                onOpenPreferences = { viewModel.setPreferencesOpen(true) },
                onBackupDex = { viewModel.tkTools.backupActiveDexToTemp() },
                onSaveAsProject = { viewModel.tkTools.saveDexAsProjectSnapshot() }
            )
        }

        tkToolsState.pendingDexApkUpdate?.let { pendingUpd ->
            val updProfiles = remember(pendingUpd.dexEntry, suiteState.keyProfiles) {
                viewModel.tkTools.getDexKeyProfiles()
            }
            PendingDexApkUpdateDialog(
                pending = pendingUpd,
                keyProfiles = updProfiles,
                onToggleAutoSign = { viewModel.tkTools.togglePendingDexAutoSign() },
                onUpdateSignSettings = { sc, id -> viewModel.tkTools.updatePendingDexSignSettings(sc, id) },
                onDismiss = { viewModel.tkTools.dismissPendingDexApkUpdate() },
                onConfirmUpdate = { viewModel.tkTools.confirmPendingDexApkUpdate() }
            )
        }

        if (tkToolsState.pendingArscOpenTarget != null) {
            ArscOpenWithDialog(
                onOpenArsc = { trans -> viewModel.tkTools.openArscEditor(trans) },
                onDismiss = { viewModel.tkTools.dismissArscPrompt() }
            )
        }

        tkToolsState.arscEditor?.let { aEditor ->
            ArscEditorModal(
                state = aEditor,
                onUpdateFilters = { t, v, id -> viewModel.tkTools.updateArscFilters(t, v, id) },
                onToggleTranslationMode = { viewModel.tkTools.toggleArscTranslationMode() },
                onEditStringValue = { idx, valStr -> viewModel.tkTools.editArscStringValue(idx, valStr) },
                onAddPoolString = { newStr -> viewModel.tkTools.addArscPoolString(newStr) },
                onSaveEdits = { viewModel.tkTools.saveArscEdits() },
                onOpenBulkReplace = { viewModel.tkTools.openBulkReplace(BulkReplaceTarget.ARSC_STRINGS) },
                onClose = { viewModel.tkTools.closeArscEditor() }
            )
        }

        tkToolsState.pendingHtmlFile?.let { htmlPath ->
            WebFunctionsDialog(
                filePath = htmlPath,
                currentOpenMode = prefs.webFileOpenMode,
                onChangeOpenMode = { mode -> viewModel.updatePreferences { it.copy(webFileOpenMode = mode) } },
                onEdit = { p ->
                    viewModel.tkTools.dismissHtmlPrompt()
                    viewModel.tkTools.openFileInBufferEditor(p, null)
                },
                onPreview = { p -> viewModel.tkTools.openHtmlOfflinePreview(p) },
                onDismiss = { viewModel.tkTools.dismissHtmlPrompt() }
            )
        }

        tkToolsState.htmlPreview?.let { hPreview ->
            HtmlPreviewModal(
                state = hPreview,
                currentOpenMode = prefs.webFileOpenMode,
                onChangeOpenMode = { mode -> viewModel.updatePreferences { it.copy(webFileOpenMode = mode) } },
                onEditHtml = { p ->
                    viewModel.tkTools.closeHtmlPreview()
                    viewModel.tkTools.openFileInBufferEditor(p, null)
                },
                onClose = { viewModel.tkTools.closeHtmlPreview() }
            )
        }

        if (tkToolsState.isEditorVisible && tkToolsState.openBuffers.isNotEmpty()) {
            val activeDir = if (uiState.activePane == ActivePane.LEFT) uiState.leftPath else uiState.rightPath
            MultiBufferTextEditorOverlay(
                buffers = tkToolsState.openBuffers,
                activeIndex = tkToolsState.activeBufferIndex,
                onSelectBuffer = { idx -> viewModel.tkTools.selectEditorBuffer(idx) },
                onCloseBuffer = { idx -> viewModel.tkTools.closeBufferAt(idx) },
                onMinimize = { viewModel.tkTools.minimizeEditor() },
                onUpdateContent = { txt, cursor -> viewModel.tkTools.updateActiveBufferContent(txt, cursor) },
                onUpdateOptions = { wrap, ro, sm -> viewModel.tkTools.updateActiveBufferOptions(wrap, ro, sm) },
                onSave = { viewModel.tkTools.saveActiveBuffer() },
                onOpenBulkReplace = { viewModel.tkTools.openBulkReplace(BulkReplaceTarget.TEXT_BUFFER) },
                onOpenPreferences = { viewModel.setPreferencesOpen(true) },
                onNewBuffer = { viewModel.tkTools.openNewScratchBuffer(activeDir) },
                onReloadBuffer = { viewModel.tkTools.reloadActiveBuffer() },
                onSaveAs = { dest -> viewModel.tkTools.saveActiveBufferAs(dest) },
                onExportPlainText = { dest -> viewModel.tkTools.exportBufferPlainText(dest) },
                onCloseAllBuffers = { viewModel.tkTools.closeAllBuffers() },
                onCloseOtherBuffers = { keepIdx -> viewModel.tkTools.closeOtherBuffers(keepIdx) },
                onSaveAllBuffers = { viewModel.tkTools.saveAllDirtyBuffers() },
                onPinBookmark = { targetPath -> viewModel.addBookmark(targetPath) }
            )
        }

        tkToolsState.bulkReplace?.let { bReplace ->
            BulkReplaceModal(
                state = bReplace,
                onComputeMatches = { f, r, mc, rx -> viewModel.tkTools.computeBulkMatches(f, r, mc, rx) },
                onToggleItem = { id -> viewModel.tkTools.toggleBulkMatchItem(id) },
                onSelectAll = { sel -> viewModel.tkTools.setAllBulkMatchesSelected(sel) },
                onApply = { viewModel.tkTools.applyBulkReplaceAll() },
                onClose = { viewModel.tkTools.closeBulkReplace() }
            )
        }

        // Overlays & Modals
        uiState.editorSession?.let { session ->
            CodeEditorOverlay(
                session = session,
                strings = strings,
                onSave = viewModel::saveEditorContent,
                onClose = viewModel::closeEditor
            )
        }

        if (uiState.showPreferencesSheet) {
            PreferencesModal(
                prefs = prefs,
                bookmarks = bookmarks,
                strings = strings,
                hasOverlayPermission = false,
                hasAccessibilityEnabled = false,
                onUpdatePrefs = { updater ->
                    val next = updater(prefs)
                    viewModel.updatePreferences(updater)
                    viewModel.tkTools.updateMcpCompactMode(next.mcpCompactMode)
                },
                onCleanTemp = viewModel::cleanTempDirectory,
                onRemoveBookmark = viewModel::removeBookmark,
                onRequestOverlayPermission = {},
                onOpenAccessibilitySettings = {},
                onDismiss = { viewModel.setPreferencesOpen(false) }
            )
        }

        imageViewerPath?.let { imgPath ->
            ImageViewerModal(
                filePath = imgPath,
                onClose = { imageViewerPath = null }
            )
        }

        musicPlayerPath?.let { audioPath ->
            MusicPlayerModal(
                filePath = audioPath,
                onStatusMessage = { msg ->
                    viewModel.postNotice("Music Player", msg)
                },
                onLocateFile = { targetPath ->
                    musicPlayerPath = null
                    viewModel.locatePathInTkManager(targetPath)
                },
                onClose = { musicPlayerPath = null }
            )
        }

        hexComparePair?.let { (leftPath, rightPath) ->
            HexCompareModal(
                leftPath = leftPath,
                rightPath = rightPath,
                createBackup = prefs.createBakBackup,
                onStatusMessage = { msg ->
                    viewModel.postNotice("HEX Compare", msg)
                },
                onClose = { hexComparePair = null }
            )
        }

        activeSqlitePath?.let { dbPath ->
            SqliteEditorModal(
                dbPath = dbPath,
                onDismiss = { activeSqlitePath = null },
                onStatusNotice = { msg -> viewModel.postNotice("SQLite Editor", msg) }
            )
        }

        batchRenamePaths?.let { paths ->
            BatchRenameModal(
                selectedPaths = paths,
                onDismiss = { batchRenamePaths = null },
                onCompleted = { msg ->
                    batchRenamePaths = null
                    viewModel.clearSelection(uiState.activePane)
                    viewModel.refreshBothPanes()
                    viewModel.postNotice("Batch Rename", msg)
                }
            )
        }

        dexDiffPair?.let { (leftDex, rightDex) ->
            val exportDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Extracted")
            DexDiffModal(
                leftPath = leftDex,
                rightPath = rightDex,
                exportDir = exportDir,
                onDismiss = { dexDiffPair = null },
                onNotice = { msg -> viewModel.postNotice("DEX Compare", msg) }
            )
        }

        activeSoPath?.let { soPath ->
            SoEditorModal(
                soPath = soPath,
                createBackup = prefs.createBakBackup,
                onStatusNotice = { msg -> viewModel.postNotice("SO Editor", msg) },
                onDismiss = { activeSoPath = null }
            )
        }

        fontPreviewPath?.let { fPath ->
            TkFontPreviewModal(
                fontPath = fPath,
                onDismiss = { fontPreviewPath = null }
            )
        }

        exportListTarget?.let { (targetPath, isArchive) ->
            val exportDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Extracted")
            FileListExportModal(
                targetPath = targetPath,
                isArchive = isArchive,
                exportDir = exportDir,
                onStatusNotice = { msg -> viewModel.postNotice("Export File List", msg) },
                onDismiss = { exportListTarget = null }
            )
        }

        uiState.pendingTransfer?.let { req ->
            val srcPaneLabel = if (req.fromPane == ActivePane.LEFT) "Pane A" else "Pane B"
            val dstPaneLabel = if (req.fromPane == ActivePane.LEFT) "Pane B" else "Pane A"
            val actionVerb = if (req.isMove) "MOVE" else "COPY"
            val previewNames = req.sourcePaths.take(4).joinToString("\n") { "• " + java.io.File(it).name }
            val extraCount = (req.sourcePaths.size - 4).coerceAtLeast(0)
            Neon3DGlassDialog(
                title = "Confirm $actionVerb (${req.sourcePaths.size} item${if (req.sourcePaths.size == 1) "" else "s"})",
                subtitle = "$srcPaneLabel → LOCKED $dstPaneLabel",
                taskState = if (req.isMove) TaskVisualState.WARNING_FAIL else TaskVisualState.IDLE,
                onDismiss = viewModel::dismissTransferConfirmation
            ) {
                Text(
                    text = previewNames + if (extraCount > 0) "\n… +$extraCount more" else "",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = extras.textPrimary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extras.primaryGlow.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                        .border(1.dp, extras.primaryGlow.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "LOCKED DESTINATION PATH ($dstPaneLabel):",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = extras.primaryGlow
                    )
                    Text(
                        text = req.lockedDestDir,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = extras.textPrimary
                    )
                }
                Text(
                    text = "Atomic safety: writes via .part temp file, verifies byte size & SHA-256 checksum, then commits${if (prefs.createBakBackup) " (keeps .bak backup)" else ""}.",
                    fontSize = 10.5.sp,
                    color = extras.textMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = viewModel::dismissTransferConfirmation,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = viewModel::confirmTransferAndExecute,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (req.isMove) extras.warningGlow else extras.primaryGlow
                        ),
                        modifier = Modifier.weight(1.2f).height(48.dp).testTag("confirm_transfer_btn")
                    ) {
                        Text(
                            text = if (req.isMove) "MOVE HERE" else "COPY HERE",
                            color = extras.background,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        uiState.pendingInstall?.let { pending ->
            Neon3DGlassDialog(
                title = strings.confirmInstallTitle,
                subtitle = pending.displayTitle,
                onDismiss = viewModel::dismissInstallConfirmation
            ) {
                Text(
                    text = strings.confirmInstallMessage,
                    fontSize = 12.5.sp,
                    color = extras.textMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = viewModel::dismissInstallConfirmation,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = viewModel::confirmInstallAndExecute,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(strings.confirmProceed, color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val activeFunctionApk = suiteState.functionTargetApkPath.ifEmpty {
            uiState.inspectedApkReport?.apkPath.orEmpty()
        }

        if (suiteState.showKeystoreManager) {
            KeystoreManagerModal(
                profiles = suiteState.keyProfiles,
                selectedProfileId = suiteState.selectedKeyProfileId,
                onSelectProfile = { id -> viewModel.apkSplitSuite.selectKeyProfile(id) },
                onCreateCustomKey = { n, cn, o, c, y -> viewModel.apkSplitSuite.createCustomKey(n, cn, o, c, y) },
                onImportKeystore = { n, p, sp, a, kp -> viewModel.apkSplitSuite.importKeystore(n, p, sp, a, kp) },
                onDeleteProfile = { id -> viewModel.apkSplitSuite.deleteCustomKey(id) },
                onClose = { viewModel.apkSplitSuite.setKeystoreManagerVisible(false) }
            )
        }

        if (suiteState.showCloneDialog && activeFunctionApk.isNotEmpty()) {
            CloneApkDialog(
                onConfirm = { newPkg, newLbl -> viewModel.apkSplitSuite.runCloneApk(activeFunctionApk, newPkg, newLbl) },
                onDismiss = { viewModel.apkSplitSuite.openCloneDialog(false) }
            )
        }

        if (suiteState.showDexRedivDialog && activeFunctionApk.isNotEmpty()) {
            DexRedivisionDialog(
                onConfirm = { maxMethods -> viewModel.apkSplitSuite.runDexRedivision(activeFunctionApk, maxMethods) },
                onDismiss = { viewModel.apkSplitSuite.openDexRedivDialog(false) }
            )
        }

        if (suiteState.showXmlBatchDialog && activeFunctionApk.isNotEmpty()) {
            XmlBatchReplaceDialog(
                onConfirm = { find, rep -> viewModel.apkSplitSuite.runXmlBatchReplace(activeFunctionApk, find, rep) },
                onDismiss = { viewModel.apkSplitSuite.openXmlBatchDialog(false) }
            )
        }

        suiteState.injectDialogKind?.let { kind ->
            if (activeFunctionApk.isNotEmpty()) {
                InjectComponentDialog(
                    kind = kind,
                    onConfirm = { v ->
                        if (kind == "DOC_PROVIDER") {
                            viewModel.apkSplitSuite.runInjectDocumentsProvider(activeFunctionApk, v)
                        } else {
                            viewModel.apkSplitSuite.runInjectLogging(activeFunctionApk, v)
                        }
                    },
                    onDismiss = { viewModel.apkSplitSuite.openInjectDialog(null) }
                )
            }
        }

        if (suiteState.showKillSigDialog && activeFunctionApk.isNotEmpty()) {
            KillSignatureVerificationDialog(
                onConfirm = { acc, cls, lib, asset, autoSign ->
                    viewModel.apkSplitSuite.runKillSigTest(activeFunctionApk, acc, cls, lib, asset, autoSign)
                },
                onDismiss = { viewModel.apkSplitSuite.openKillSigDialog(false) }
            )
        }

        suiteState.diagnosticReport?.let { diagReport ->
            ScanReportGlassPopup(
                report = diagReport,
                onOpenInspect = { path -> viewModel.inspectApk(path) },
                onInstall = { path -> viewModel.requestInstallPackages(listOf(path), java.io.File(path).name) },
                onShare = { path ->
                    runCatching {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", java.io.File(path))
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/vnd.android.package-archive"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share APK"))
                    }
                },
                onCopyReport = { txt -> clipboard.setText(AnnotatedString(txt)) },
                onDismiss = { viewModel.apkSplitSuite.dismissDiagnosticReport() }
            )
        }

        // MT Manager APK Quick Tap Info Dialog (FUNCTION | VIEW | INSTALL)
        tkToolsState.pendingApkQuickInfo?.let { quickInfo ->
            MtApkTapInfoDialog(
                info = quickInfo,
                onFunction = { viewModel.tkTools.openApkFunctionMenu(quickInfo.apkPath) },
                onView = {
                    viewModel.tkTools.dismissApkQuickInfo()
                    viewModel.tkTools.openVirtualApk(quickInfo.apkPath)
                },
                onInstall = {
                    viewModel.tkTools.dismissApkQuickInfo()
                    viewModel.requestInstallPackages(listOf(quickInfo.apkPath), java.io.File(quickInfo.apkPath).name)
                },
                onDismiss = { viewModel.tkTools.dismissApkQuickInfo() }
            )
        }

        // Exact 15-item MT Manager APK FUNCTION menu
        tkToolsState.pendingApkFunctionPath?.let { targetApk ->
            MtApkFunctionMenuDialog(
                onAction = { actionId ->
                    viewModel.tkTools.dismissApkFunctionMenu()
                    viewModel.apkSplitSuite.setFunctionTargetApk(targetApk)
                    when (actionId) {
                        "SIGN_APK" -> viewModel.tkTools.openMtSignDialog(targetApk)
                        "CLONE_APK" -> viewModel.apkSplitSuite.openCloneDialog(true)
                        "OPTIMIZE_APK" -> viewModel.apkSplitSuite.runOptimizeApk(targetApk)
                        "DEX_REDIVISION" -> viewModel.apkSplitSuite.openDexRedivDialog(true)
                        "DEX_ANTI_CONFUSION" -> viewModel.apkSplitSuite.runDexAntiConfusion(targetApk, true, false)
                        "DECRYPT_DEX_STRINGS" -> viewModel.apkSplitSuite.runDexAntiConfusion(targetApk, false, true)
                        "RES_CONFUSION" -> viewModel.apkSplitSuite.runResourcesOp(targetApk, ApkFunctionSuiteEngine.ResourceOpMode.CONFUSION)
                        "RES_ANTI_CONFUSION" -> viewModel.apkSplitSuite.runResourcesOp(targetApk, ApkFunctionSuiteEngine.ResourceOpMode.ANTI_CONFUSION)
                        "RES_MINIFICATION" -> viewModel.apkSplitSuite.runResourcesOp(targetApk, ApkFunctionSuiteEngine.ResourceOpMode.MINIFICATION)
                        "XML_BATCH_REPLACE" -> viewModel.apkSplitSuite.openXmlBatchDialog(true)
                        "XML_TRANSLATION_MODE" -> viewModel.tkTools.openArscEditorDirect(targetApk, true)
                        "KILL_SIG" -> viewModel.apkSplitSuite.openKillSigDialog(true)
                        "APK_DATA_MULTIPLEX" -> viewModel.apkSplitSuite.runApkDataMultiplexing(targetApk)
                        "INJECT_DOC_PROVIDER" -> viewModel.apkSplitSuite.openInjectDialog("DOC_PROVIDER")
                        "INJECT_LOGGING" -> viewModel.apkSplitSuite.openInjectDialog("LOGGING")
                    }
                },
                onDismiss = { viewModel.tkTools.dismissApkFunctionMenu() }
            )
        }

        // Exact MT Manager Sign APK Dialog
        tkToolsState.pendingSignDialogTarget?.let { (apkPath, pkgName) ->
            val profiles = remember(suiteState.keyProfiles) {
                suiteState.keyProfiles.ifEmpty { viewModel.tkTools.getDexKeyProfiles() }
            }
            MtSignApkDialog(
                packageName = pkgName,
                profiles = profiles,
                selectedProfileId = suiteState.selectedKeyProfileId,
                selectedScheme = suiteState.selectedScheme,
                onManageKeys = {
                    viewModel.tkTools.dismissMtSignDialog()
                    viewModel.apkSplitSuite.setKeystoreManagerVisible(true)
                },
                onConfirmSign = { profileId, scheme, customV1Name, _ ->
                    viewModel.tkTools.dismissMtSignDialog()
                    viewModel.apkSplitSuite.selectKeyProfile(profileId)
                    viewModel.apkSplitSuite.selectSignScheme(scheme)
                    viewModel.signApkFileWithOptions(apkPath, profileId, scheme, customV1Name)
                },
                onDismiss = { viewModel.tkTools.dismissMtSignDialog() }
            )
        }

        // MT Manager "Add" to Archive / APK Dialog
        tkToolsState.pendingAddArchive?.let { (targetArchive, sources, _) ->
            MtAddArchiveDialog(
                targetArchivePath = targetArchive,
                sourceFileName = if (sources.size == 1) java.io.File(sources.first()).name else "${sources.size} items",
                onConfirm = { rename, level, updateMode, deleteAfter, autoSign ->
                    viewModel.tkTools.executeAddToArchive(rename, level, updateMode, deleteAfter, autoSign)
                },
                onDismiss = { viewModel.tkTools.dismissAddArchiveDialog() }
            )
        }

        // MT Manager XML "Open with..." Radio Dialog (AndroidManifest.xml / res/*.xml)
        tkToolsState.pendingXmlOpenTarget?.let { (_, entryName) ->
            val lowerEntry = entryName.lowercase(java.util.Locale.US)
            val isVectorCandidate = lowerEntry.endsWith(".xml") &&
                (lowerEntry.startsWith("res/drawable") || lowerEntry.startsWith("res/mipmap"))
            MtXmlOpenWithDialog(
                entryName = entryName,
                isVectorCandidate = isVectorCandidate,
                onSelect = { mode -> viewModel.tkTools.executeXmlOpenWith(mode) },
                onDismiss = { viewModel.tkTools.dismissXmlOpenWith() }
            )
        }

        // Rendered VectorDrawable Preview Popup with Xml2Svg & Xml2Png export
        tkToolsState.vectorPreview?.let { (entryName, bmp) ->
            MtVectorPreviewDialog(
                entryName = entryName,
                bitmap = bmp,
                onExportSvg = { viewModel.tkTools.exportCurrentVectorSvg() },
                onExportPng = { viewModel.tkTools.exportCurrentVectorPng() },
                onDismiss = { viewModel.tkTools.dismissVectorPreview() }
            )
        }

        uiState.glassPopup?.let { popup ->
            Neon3DGlassPopup(
                popup = popup,
                dismissLabel = strings.ok,
                onDismiss = viewModel::dismissGlassPopup
            )
        }

        // Global MT Manager-style modal loading popup
        uiState.progressDialog?.let { pState ->
            MtLoadingProgressDialog(state = pState)
        }

        if (showTerminalDialog) {
            val cwd = if (uiState.activePane == com.example.viewmodel.ActivePane.LEFT) uiState.leftPath else uiState.rightPath
            val storageRoot = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
            MtTerminalDialog(
                initialWorkingDir = cwd.ifEmpty { storageRoot },
                defaultHomeDir = storageRoot,
                isRootAvailable = uiState.rootAvailable,
                onDismiss = { showTerminalDialog = false }
            )
        }

        // Floating animated in-app notification banner queue
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            InAppNotificationHost(
                notices = uiState.notices,
                onDismiss = viewModel::dismissNotice,
                modifier = Modifier.statusBarsPadding()
            )
        }
    }
}

@Composable
private fun MtTerminalDialog(
    initialWorkingDir: String,
    defaultHomeDir: String,
    isRootAvailable: Boolean,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val session = remember(initialWorkingDir, defaultHomeDir) {
        com.example.core.TerminalSessionEngine(initialWorkingDir, defaultHomeDir)
    }
    var currentCwd by remember { mutableStateOf(session.currentDir) }
    var useRootMode by remember { mutableStateOf(false) }
    var cmdInput by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    val history = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var historyIdx by remember { mutableStateOf(-1) }
    var logText by remember {
        mutableStateOf(
            "ApkSplit dev Shell • cwd: ${session.currentDir}\n" +
                if (isRootAvailable) "Root available (toggle 'sh'/'su' below)\n" else "Standard sh shell\n"
        )
    }

    fun executeCommand(rawCmd: String) {
        val cmd = rawCmd.trim()
        if (cmd.isEmpty() || running) return
        if (history.isEmpty() || history.last() != cmd) {
            history.add(cmd)
        }
        historyIdx = -1
        cmdInput = ""
        running = true
        val prompt = if (isRootAvailable && useRootMode) "#" else "$"
        logText += "\n$currentCwd $prompt $cmd\n"
        scope.launch {
            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                session.execute(cmd, useRootMode, isRootAvailable)
            }
            currentCwd = res.cwd
            if (res.output.isNotEmpty()) logText += "${res.output}\n"
            if (res.exitCode != 0) logText += "[exit ${res.exitCode}]\n"
            running = false
        }
    }

    val quickCmds = listOf("ls -la", "pwd", "id", "df -h", "cd ..")

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = androidx.compose.ui.graphics.Color(0xFF181818),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.76f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Terminal Simulator",
                            color = androidx.compose.ui.graphics.Color(0xFFEEEEEE),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = currentCwd,
                            color = androidx.compose.ui.graphics.Color(0xFF1B96F3),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isRootAvailable) {
                            Surface(
                                color = if (useRootMode) androidx.compose.ui.graphics.Color(0xFFD32F2F) else androidx.compose.ui.graphics.Color(0xFF2D2D2D),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { useRootMode = !useRootMode }
                                    .padding(horizontal = 12.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (useRootMode) "su" else "sh",
                                        color = androidx.compose.ui.graphics.Color.White,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { logText = "cwd: $currentCwd\n" }) {
                            Text("Clear", color = androidx.compose.ui.graphics.Color(0xFF9E9E9E))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Close Terminal",
                                tint = androidx.compose.ui.graphics.Color(0xFFEEEEEE)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(
                            androidx.compose.ui.graphics.Color(0xFF101010),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(10.dp)
                ) {
                    val scroll = rememberScrollState()
                    LaunchedEffect(logText) { scroll.animateScrollTo(scroll.maxValue) }
                    Text(
                        text = logText,
                        color = androidx.compose.ui.graphics.Color(0xFF8BE9A8),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.5.sp,
                        modifier = Modifier.fillMaxSize().verticalScroll(scroll)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    quickCmds.forEach { qc ->
                        Surface(
                            color = androidx.compose.ui.graphics.Color(0xFF282828),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(enabled = !running) { executeCommand(qc) }
                                .padding(horizontal = 12.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = qc,
                                    color = androidx.compose.ui.graphics.Color(0xFFDFDFDF),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = androidx.compose.ui.graphics.Color(0xFF282828),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(enabled = history.isNotEmpty()) {
                                val nextIdx = if (historyIdx == -1) history.lastIndex else (historyIdx - 1).coerceAtLeast(0)
                                historyIdx = nextIdx
                                cmdInput = history[nextIdx]
                            }
                            .padding(horizontal = 14.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("↑", color = androidx.compose.ui.graphics.Color(0xFFEEEEEE), fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        color = androidx.compose.ui.graphics.Color(0xFF282828),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(enabled = history.isNotEmpty() && historyIdx >= 0) {
                                val nextIdx = historyIdx + 1
                                if (nextIdx >= history.size) {
                                    historyIdx = -1
                                    cmdInput = ""
                                } else {
                                    historyIdx = nextIdx
                                    cmdInput = history[nextIdx]
                                }
                            }
                            .padding(horizontal = 14.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("↓", color = androidx.compose.ui.graphics.Color(0xFFEEEEEE), fontWeight = FontWeight.Bold)
                        }
                    }
                    androidx.compose.material3.OutlinedTextField(
                        value = cmdInput,
                        onValueChange = { cmdInput = it },
                        placeholder = { Text("ls -la", fontFamily = JetBrainsMonoFontFamily) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = !running && cmdInput.isNotBlank(),
                        onClick = { executeCommand(cmdInput) },
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(if (running) "..." else "Run")
                    }
                }
            }
        }
    }
}

@Composable
private fun Smooth3DTabEnter(
    tabKey: Int,
    isMinimal: Boolean,
    content: @Composable () -> Unit
) {
    var entered by remember(tabKey) { mutableStateOf(isMinimal) }
    LaunchedEffect(tabKey, isMinimal) { entered = true }
    val progress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = if (isMinimal) tween(0) else spring(dampingRatio = 0.8f, stiffness = 380f),
        label = "tab_enter_3d_$tabKey"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (!isMinimal) {
                    val p = progress.coerceIn(0f, 1f)
                    cameraDistance = 14f * density
                    alpha = 0.25f + 0.75f * p
                    val scale = 0.955f + 0.045f * p
                    scaleX = scale
                    scaleY = scale
                    rotationY = (1f - p) * 6f
                    translationY = (1f - p) * 18f * density
                }
            }
    ) {
        content()
    }
}

