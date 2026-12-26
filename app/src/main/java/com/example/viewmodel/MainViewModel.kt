package com.example.viewmodel

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ApkSignerEngine
import com.example.core.ApkSplitMerger
import com.example.core.ArscParser
import com.example.core.AtomicBuildPipeline
import com.example.core.AxmlParser
import com.example.core.DexInspector
import com.example.core.FileSearchEngine
import com.example.core.InstallResultReceiver
import com.example.core.RootAndInstallerEngine
import com.example.core.WorkspaceStorageEngine
import com.example.core.ZipArchiveEngine
import java.util.concurrent.atomic.AtomicBoolean
import com.example.data.AnimationMode
import com.example.data.AppDatabase
import com.example.data.AppLanguage
import com.example.data.AppPreferences
import com.example.data.BookmarkRecord
import com.example.data.HistoryRecord
import com.example.data.PreferencesRepository
import com.example.data.StorageAccessMode
import com.example.data.ThemeMode
import com.example.data.WorkspaceRepository
import com.example.core.AppNotificationHelper
import com.example.core.TkTurboEngine
import com.example.ui.components.BrandAssetCache
import com.example.ui.components.GlassPopupState
import com.example.ui.components.InAppNotice
import com.example.ui.components.InAppNoticeKind
import com.example.ui.components.MtProgressState
import com.example.ui.theme.TaskVisualState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class ActivePane { LEFT, RIGHT }

enum class EditorKind { CODE, AXML, DEX_SMALI, ARSC, HEX }

data class EditorSession(
    val title: String,
    val subtitle: String,
    val kind: EditorKind,
    val content: String,
    val filePath: String? = null,
    val editable: Boolean = false
)

data class InstalledAppItem(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val isSystem: Boolean,
    val splitCount: Int,
    val totalSizeBytes: Long,
    val appInfo: ApplicationInfo,
    val icon: Drawable?
)

data class PendingInstallConfirmation(
    val paths: List<String>,
    val displayTitle: String
)

data class PendingTransferConfirmation(
    val isMove: Boolean,
    val fromPane: ActivePane,
    val sourcePaths: List<String>,
    val lockedDestDir: String
)

enum class FileSortMode(val label: String) {
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    DATE_DESC("Date (Newest)"),
    DATE_ASC("Date (Oldest)"),
    SIZE_DESC("Size (Largest)"),
    SIZE_ASC("Size (Smallest)")
}

data class MainUiState(
    val selectedBottomTab: Int = 0, // 0=TK Manager, 1=ApkSplit, 2=Profile
    val apkSplitSegment: Int = 0,   // 0=Merger, 1=Functions, 2=Inspector, 3=Apps
    val hasAllFilesAccess: Boolean = false,
    val rootAvailable: Boolean = false,
    val workspaceInitResult: WorkspaceStorageEngine.WorkspaceInitResult? = null,
    val taskState: TaskVisualState = TaskVisualState.IDLE,
    val statusBannerText: String = "",
    // Dual-pane File Manager
    val activePane: ActivePane = ActivePane.LEFT,
    val leftPath: String = "",
    val rightPath: String = "",
    val leftEntries: List<WorkspaceStorageEngine.FileEntry> = emptyList(),
    val rightEntries: List<WorkspaceStorageEngine.FileEntry> = emptyList(),
    val leftSelectedPaths: Set<String> = emptySet(),
    val rightSelectedPaths: Set<String> = emptySet(),
    val highlightedFilePath: String? = null,
    val showHiddenFiles: Boolean = true,
    val sortMode: FileSortMode = FileSortMode.NAME_ASC,
    // Recursive File Search Engine state
    val searchResults: List<FileSearchEngine.SearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val searchScannedCount: Int = 0,
    val searchTruncated: Boolean = false,
    // ApkSplit Merger
    val splitInputPaths: List<String> = emptyList(),
    val bundleAnalysis: ApkSplitMerger.BundleAnalysis? = null,
    val selectedSplitIds: Set<String> = emptySet(),
    val mergeOutputName: String = "merged_app.apk",
    val autoSignMerged: Boolean = true,
    val lastMergeResult: ApkSplitMerger.MergeResult? = null,
    // APK Inspector & Archive Browser
    val inspectedApkReport: ZipArchiveEngine.ApkFullReport? = null,
    val archiveListing: ZipArchiveEngine.ArchiveListing? = null,
    // Installed Apps
    val installedApps: List<InstalledAppItem> = emptyList(),
    val isLoadingApps: Boolean = false,
    val appSearchQuery: String = "",
    val includeSystemApps: Boolean = false,
    // Overlays / Modals
    val editorSession: EditorSession? = null,
    val glassPopup: GlassPopupState? = null,
    val pendingInstall: PendingInstallConfirmation? = null,
    val pendingTransfer: PendingTransferConfirmation? = null,
    val showPreferencesSheet: Boolean = false,
    val logoSlotPreviewState: TaskVisualState = TaskVisualState.IDLE,
    // Global MT Manager-style loading dialog & non-blocking in-app notifications
    val progressDialog: MtProgressState? = null,
    val notices: List<InAppNotice> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    private val workspaceRepo = WorkspaceRepository(AppDatabase.getInstance(application))

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferencesFlow
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            PreferencesRepository.readInitialPrefs(application)
        )

    val historyRecords: StateFlow<List<HistoryRecord>> = workspaceRepo.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<BookmarkRecord>> = workspaceRepo.bookmarksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var noticeSeq = 0L
    private var bootstrapped = false
    private val turboIoDispatcher = TkTurboEngine.ioExecutor().asCoroutineDispatcher()
    private var progressDebounceJob: Job? = null
    private var pendingProgressState: MtProgressState? = null
    private var preloadAppsJob: Job? = null
    private var leftNavJob: Job? = null
    private var rightNavJob: Job? = null
    private var persistPathsJob: Job? = null
    private var pendingLeftPersistPath: String? = null
    private var pendingRightPersistPath: String? = null
    private var searchJob: Job? = null
    private var searchCancelFlag: AtomicBoolean? = null

    private fun scheduleDebouncedProgress(state: MtProgressState) {
        pendingProgressState = state
        // If already visible, update immediately with zero delay
        if (_uiState.value.progressDialog != null) {
            _uiState.update { it.copy(progressDialog = state) }
            val pct = state.progress?.let { p -> (p * 100f).toInt().coerceIn(0, 100) }
            AppNotificationHelper.showProgress(getApplication(), state.title, state.message, pct)
            return
        }
        // Otherwise wait briefly so fast operations complete instantly with NO annoying flash
        if (progressDebounceJob?.isActive == true) return
        progressDebounceJob = viewModelScope.launch {
            delay(260L)
            val latest = pendingProgressState ?: return@launch
            _uiState.update { it.copy(progressDialog = latest) }
            val pct = latest.progress?.let { p -> (p * 100f).toInt().coerceIn(0, 100) }
            AppNotificationHelper.showProgress(getApplication(), latest.title, latest.message, pct)
        }
    }

    fun showProgress(title: String, message: String, progress: Float? = null, processed: Int = 0, total: Int = 0) {
        scheduleDebouncedProgress(MtProgressState(title, message, progress, processed, total))
    }

    fun hideProgress() {
        pendingProgressState = null
        progressDebounceJob?.cancel()
        progressDebounceJob = null
        if (_uiState.value.progressDialog != null) {
            _uiState.update { it.copy(progressDialog = null) }
            AppNotificationHelper.dismissProgress(getApplication())
        }
    }

    fun postNotice(title: String, message: String, kind: InAppNoticeKind = InAppNoticeKind.INFO, sendSystem: Boolean = false) {
        val id = ++noticeSeq
        _uiState.update { st ->
            st.copy(notices = (st.notices + InAppNotice(id, title, message, kind)).takeLast(4))
        }
        if (sendSystem && (kind == InAppNoticeKind.SUCCESS || kind == InAppNoticeKind.ERROR || kind == InAppNoticeKind.WARNING)) {
            AppNotificationHelper.showResult(getApplication(), title, message, kind == InAppNoticeKind.SUCCESS)
        }
    }

    fun dismissNotice(id: Long) {
        _uiState.update { st -> st.copy(notices = st.notices.filterNot { it.id == id }) }
    }

    val apkSplitSuite = ApkSplitSuiteController(
        app = application,
        scope = viewModelScope,
        workspaceRepo = workspaceRepo,
        getPrefs = { preferences.value },
        onPopup = { popup ->
            _uiState.update { it.copy(glassPopup = popup) }
            val kind = when (popup.taskState) {
                TaskVisualState.SUCCESS -> InAppNoticeKind.SUCCESS
                TaskVisualState.WARNING_FAIL -> InAppNoticeKind.ERROR
                else -> InAppNoticeKind.INFO
            }
            postNotice(popup.title, popup.message, kind, sendSystem = kind != InAppNoticeKind.INFO)
        },
        onTaskState = { st ->
            _uiState.update { it.copy(taskState = st) }
            if (st != TaskVisualState.RUNNING) hideProgress()
        },
        onRefreshPanes = { refreshBothPanes() }
    )

    val tkTools = TkEngineController(
        app = application,
        scope = viewModelScope,
        workspaceRepo = workspaceRepo,
        getPrefs = { preferences.value },
        onPopup = { popup ->
            _uiState.update { it.copy(glassPopup = popup) }
            val kind = when (popup.taskState) {
                TaskVisualState.SUCCESS -> InAppNoticeKind.SUCCESS
                TaskVisualState.WARNING_FAIL -> InAppNoticeKind.ERROR
                else -> InAppNoticeKind.INFO
            }
            postNotice(popup.title, popup.message, kind, sendSystem = kind != InAppNoticeKind.INFO)
        },
        onTaskState = { st ->
            _uiState.update { it.copy(taskState = st) }
            if (st != TaskVisualState.RUNNING) hideProgress()
        },
        onRefreshPanes = { refreshBothPanes() },
        onShowScanReport = { report -> apkSplitSuite.showDiagnosticReport(report) },
        onProgress = { state ->
            if (state == null) hideProgress() else scheduleDebouncedProgress(state)
        },
        onNotice = { title, message, kind -> postNotice(title, message, kind) },
        getActivePane = { _uiState.value.activePane }
    )

    init {
        AppNotificationHelper.ensureChannel(application)
        InstallResultReceiver.setStatusCallback { success, message ->
            viewModelScope.launch {
                val state = if (success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
                _uiState.update {
                    it.copy(
                        taskState = state,
                        glassPopup = GlassPopupState(
                            title = if (success) "PackageInstaller" else "Install Failed",
                            message = message,
                            taskState = state
                        )
                    )
                }
                postNotice(
                    if (success) "PackageInstaller" else "Install Failed",
                    message,
                    if (success) InAppNoticeKind.SUCCESS else InAppNoticeKind.ERROR,
                    sendSystem = true
                )
                workspaceRepo.logOperation(
                    "INSTALL",
                    if (success) "System PackageInstaller" else "Install Failed",
                    "",
                    if (success) "SUCCESS" else "WARNING_FAIL",
                    message
                )
            }
        }
        bootstrapEnvironment()
    }

    fun onHostResume() {
        if (!bootstrapped) {
            bootstrapEnvironment()
            return
        }
        // Lightweight permission check on resume without re-scanning all apps/files
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val perm = withContext(Dispatchers.IO) { WorkspaceStorageEngine.hasAllFilesPermission(ctx) }
            if (perm != _uiState.value.hasAllFilesAccess) {
                refreshPermissionAndWorkspace()
            }
        }
    }

    fun bootstrapEnvironment() {
        bootstrapped = true
        val ctx = getApplication<Application>()
        val quickPerm = WorkspaceStorageEngine.hasAllFilesPermission(ctx)
        val defaultRoot = WorkspaceStorageEngine.resolveWorkspaceRoot("").absolutePath
        val rawStorageRoot = android.os.Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
        val initialLeft = rawStorageRoot.ifEmpty { defaultRoot }
        val initialRight = initialLeft

        // Paint paths and permission state synchronously on frame 1 so the UI opens storage root immediately like MT Manager
        _uiState.update {
            it.copy(
                hasAllFilesAccess = quickPerm,
                leftPath = it.leftPath.ifEmpty { initialLeft },
                rightPath = it.rightPath.ifEmpty { initialRight }
            )
        }

        // 1) Immediately list front pane(s) on TkTurboEngine I/O pool (ZERO waiting on su/StatFs/DataStore!)
        viewModelScope.launch {
            val (resolvedStart, fastLeft, fastRight) = withContext(turboIoDispatcher) {
                val verifiedRoot = if (File(initialLeft).exists()) initialLeft else defaultRoot
                val entries = TkTurboEngine.readDirectoryFast(verifiedRoot, true, false)
                TkTurboEngine.prefetchDirectory(File(verifiedRoot).parent, true)
                Triple(verifiedRoot, entries, entries)
            }
            _uiState.update {
                if (it.leftEntries.isEmpty() && it.rightEntries.isEmpty()) {
                    it.copy(
                        leftPath = resolvedStart,
                        rightPath = resolvedStart,
                        leftEntries = fastLeft,
                        rightEntries = fastRight
                    )
                } else {
                    it
                }
            }
        }

        // 1b) Pre-decode brand PNG logos off the main thread so switching tabs to ApkSplit/Profile is instant
        viewModelScope.launch(turboIoDispatcher) {
            BrandAssetCache.preloadDefaults(ctx)
        }

        // 2) Load saved prefs & ensure workspace folders exist in parallel without blocking initial list
        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            val savedShowHidden = prefs.showHiddenFiles
            val savedSortMode = FileSortMode.entries.find { it.name == prefs.sortModeName } ?: FileSortMode.NAME_ASC
            val currentSnapshot = _uiState.value

            val loaded = withContext(Dispatchers.IO) {
                val perm = WorkspaceStorageEngine.hasAllFilesPermission(ctx)
                val res = WorkspaceStorageEngine.initializeWorkspace(ctx, prefs.customWorkspaceDir)
                val rootPath = res.rootPath
                val defaultRight = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "apks").absolutePath
                val effectiveStorageRoot = if (File(rawStorageRoot).exists()) rawStorageRoot else rootPath
                val configuredHome = prefs.homePath.takeIf { it.isNotEmpty() && File(it).exists() }
                val defaultStart = configuredHome ?: effectiveStorageRoot
                val useSavedLeft = prefs.rememberLastPaths &&
                    prefs.lastLeftPath.isNotEmpty() &&
                    prefs.lastLeftPath != rootPath &&
                    File(prefs.lastLeftPath).exists()
                val useSavedRight = prefs.rememberLastPaths &&
                    prefs.lastRightPath.isNotEmpty() &&
                    prefs.lastRightPath != rootPath &&
                    prefs.lastRightPath != defaultRight &&
                    File(prefs.lastRightPath).exists()
                val leftStart = if (useSavedLeft) prefs.lastLeftPath else defaultStart
                val rightStart = if (useSavedRight) prefs.lastRightPath else defaultStart

                val reuseLeft = currentSnapshot.leftEntries.isNotEmpty() &&
                    currentSnapshot.leftPath == leftStart &&
                    currentSnapshot.showHiddenFiles == savedShowHidden
                val reuseRight = currentSnapshot.rightEntries.isNotEmpty() &&
                    currentSnapshot.rightPath == rightStart &&
                    currentSnapshot.showHiddenFiles == savedShowHidden

                val lEntries = if (reuseLeft) {
                    currentSnapshot.leftEntries
                } else {
                    WorkspaceStorageEngine.listDirectory(leftStart, savedShowHidden)
                }
                val rEntries = when {
                    reuseRight -> currentSnapshot.rightEntries
                    rightStart == leftStart -> lEntries
                    else -> WorkspaceStorageEngine.listDirectory(rightStart, savedShowHidden)
                }
                BootstrapLoadResult(
                    hasStorage = perm,
                    initRes = res,
                    leftStart = leftStart,
                    rightStart = rightStart,
                    leftEntries = lEntries,
                    rightEntries = rEntries
                )
            }

            _uiState.update {
                it.copy(
                    hasAllFilesAccess = loaded.hasStorage,
                    workspaceInitResult = loaded.initRes,
                    leftPath = loaded.leftStart,
                    rightPath = loaded.rightStart,
                    leftEntries = loaded.leftEntries,
                    rightEntries = loaded.rightEntries,
                    showHiddenFiles = savedShowHidden,
                    sortMode = savedSortMode,
                    taskState = if (loaded.initRes.success) TaskVisualState.IDLE else TaskVisualState.WARNING_FAIL,
                    statusBannerText = loaded.initRes.message
                )
            }
            apkSplitSuite.refreshKeyProfiles()
        }

        // 3) Check root independently so slow su binaries never hold up folders (triggers root prompt on rooted devices)
        viewModelScope.launch(Dispatchers.IO) {
            val rootOk = RootAndInstallerEngine.isRootAvailable(true)
            _uiState.update { it.copy(rootAvailable = rootOk) }
        }

        // 4) Low-priority warm preload of installed apps after front folders are settled (zero spinner on tap)
        if (preloadAppsJob == null && _uiState.value.installedApps.isEmpty()) {
            preloadAppsJob = viewModelScope.launch {
                delay(450L)
                if (_uiState.value.installedApps.isEmpty() && !_uiState.value.isLoadingApps) {
                    loadInstalledApps()
                }
            }
        }
    }

    fun refreshPermissionAndWorkspace(showPopup: Boolean = false) {
        viewModelScope.launch {
            val prefs = preferences.value
            val ctx = getApplication<Application>()
            val (hasStorage, rootOk, initRes) = withContext(Dispatchers.IO) {
                val perm = WorkspaceStorageEngine.hasAllFilesPermission(ctx)
                val root = RootAndInstallerEngine.isRootAvailable(false)
                val res = WorkspaceStorageEngine.initializeWorkspace(ctx, prefs.customWorkspaceDir)
                Triple(perm, root, res)
            }
            _uiState.update {
                it.copy(
                    hasAllFilesAccess = hasStorage,
                    rootAvailable = rootOk,
                    workspaceInitResult = initRes,
                    taskState = if (initRes.success) TaskVisualState.IDLE else TaskVisualState.WARNING_FAIL,
                    statusBannerText = initRes.message,
                    glassPopup = if (showPopup || !initRes.success) {
                        GlassPopupState(
                            title = "Workspace Initializer",
                            message = initRes.message,
                            taskState = if (initRes.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL,
                            details = listOf(
                                "Root: ${initRes.rootPath}",
                                "Verified folders: ${initRes.verifiedFolders.size}/11",
                                if (initRes.failedFolders.isNotEmpty()) "Failed: ${initRes.failedFolders.joinToString()}" else "All 11 folders active • .nomedia active"
                            )
                        )
                    } else {
                        it.glassPopup
                    }
                )
            }
            refreshBothPanes()
        }
    }

    fun selectBottomTab(index: Int) {
        _uiState.update { it.copy(selectedBottomTab = index) }
    }

    fun selectApkSplitSegment(index: Int) {
        _uiState.update { it.copy(apkSplitSegment = index) }
    }

    fun setActivePane(pane: ActivePane) {
        _uiState.update { it.copy(activePane = pane) }
    }

    fun navigatePane(pane: ActivePane, path: String, highlightPath: String? = null) {
        val showHidden = _uiState.value.showHiddenFiles
        // Instant 0ms path switch + cached directory display if already visited/prefetched
        val cached = TkTurboEngine.getCachedDirectory(path, showHidden)
        _uiState.update {
            if (pane == ActivePane.LEFT) {
                it.copy(
                    leftPath = path,
                    leftEntries = cached ?: it.leftEntries,
                    leftSelectedPaths = emptySet(),
                    highlightedFilePath = highlightPath,
                    activePane = ActivePane.LEFT
                )
            } else {
                it.copy(
                    rightPath = path,
                    rightEntries = cached ?: it.rightEntries,
                    rightSelectedPaths = emptySet(),
                    highlightedFilePath = highlightPath,
                    activePane = ActivePane.RIGHT
                )
            }
        }

        // Cancel stale rapid-tap job for this pane and validate/refresh via TkTurboEngine
        val job = viewModelScope.launch {
            val entries = withContext(turboIoDispatcher) {
                TkTurboEngine.readDirectoryFast(path, showHidden, false)
            }
            _uiState.update { st ->
                val activeMatches = if (pane == ActivePane.LEFT) st.leftPath == path else st.rightPath == path
                if (!activeMatches) return@update st
                val currentList = if (pane == ActivePane.LEFT) st.leftEntries else st.rightEntries
                if (currentList === entries) return@update st
                if (pane == ActivePane.LEFT) st.copy(leftEntries = entries) else st.copy(rightEntries = entries)
            }
            // Prefetch parent folder so Back / '..' is instantaneous
            File(path).parent?.let { parent ->
                TkTurboEngine.prefetchDirectory(parent, showHidden)
            }
        }
        if (pane == ActivePane.LEFT) {
            leftNavJob?.cancel()
            leftNavJob = job
            pendingLeftPersistPath = path
        } else {
            rightNavJob?.cancel()
            rightNavJob = job
            pendingRightPersistPath = path
        }

        // Debounce DataStore path writes so rapid folder browsing doesn't trigger full-app recompositions
        if (preferences.value.rememberLastPaths) {
            persistPathsJob?.cancel()
            persistPathsJob = viewModelScope.launch {
                delay(800L)
                val l = pendingLeftPersistPath
                val r = pendingRightPersistPath
                val cur = preferences.value
                val changed = (l != null && l != cur.lastLeftPath) || (r != null && r != cur.lastRightPath)
                if (changed) {
                    prefsRepo.update { p ->
                        p.copy(
                            lastLeftPath = l ?: p.lastLeftPath,
                            lastRightPath = r ?: p.lastRightPath
                        )
                    }
                }
            }
        }
    }

    fun navigateUp(pane: ActivePane) {
        val current = if (pane == ActivePane.LEFT) _uiState.value.leftPath else _uiState.value.rightPath
        val parent = File(current).parentFile ?: return
        navigatePane(pane, parent.absolutePath)
    }

    fun refreshBothPanes() {
        viewModelScope.launch {
            val state = _uiState.value
            val (left, right) = withContext(turboIoDispatcher) {
                val lDef = async { TkTurboEngine.readDirectoryFast(state.leftPath, state.showHiddenFiles, true) }
                val rDef = async { TkTurboEngine.readDirectoryFast(state.rightPath, state.showHiddenFiles, true) }
                lDef.await() to rDef.await()
            }
            _uiState.update {
                it.copy(leftEntries = left, rightEntries = right)
            }
        }
    }

    fun setShowHiddenFiles(show: Boolean) {
        if (_uiState.value.showHiddenFiles == show) return
        _uiState.update { it.copy(showHiddenFiles = show) }
        viewModelScope.launch {
            prefsRepo.update { it.copy(showHiddenFiles = show) }
        }
        refreshBothPanes()
        postNotice(
            title = "Hidden files",
            message = if (show) "Showing hidden files" else "Hidden files are now hidden",
            kind = InAppNoticeKind.INFO
        )
    }

    fun setSortMode(mode: FileSortMode) {
        _uiState.update { it.copy(sortMode = mode) }
        viewModelScope.launch {
            prefsRepo.update { it.copy(sortModeName = mode.name) }
        }
    }

    fun setDrawerSectionVisible(isLocal: Boolean, visible: Boolean) {
        viewModelScope.launch {
            prefsRepo.update {
                if (isLocal) it.copy(showLocalSection = visible)
                else it.copy(showToolsSection = visible)
            }
        }
    }

    fun swapWindows() {
        _uiState.update { st ->
            st.copy(
                leftPath = st.rightPath,
                rightPath = st.leftPath,
                leftEntries = st.rightEntries,
                rightEntries = st.leftEntries,
                leftSelectedPaths = st.rightSelectedPaths,
                rightSelectedPaths = st.leftSelectedPaths
            )
        }
        tkTools.swapVirtualApkPanes()
        val st = _uiState.value
        if (preferences.value.rememberLastPaths) {
            viewModelScope.launch {
                prefsRepo.update { it.copy(lastLeftPath = st.leftPath, lastRightPath = st.rightPath) }
            }
        }
        postNotice("Windows swapped", "Left and right panes exchanged", InAppNoticeKind.INFO)
    }

    fun setHomePath(path: String) {
        if (path.isBlank()) return
        viewModelScope.launch {
            prefsRepo.update { it.copy(homePath = path) }
        }
        postNotice("Home directory set", path, InAppNoticeKind.SUCCESS)
    }

    fun runRecursiveSearch(
        rootPath: String,
        query: String,
        includeSubfolders: Boolean,
        searchContent: Boolean
    ) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || rootPath.isBlank()) {
            clearSearchResults()
            return
        }
        cancelRecursiveSearch()
        val cancelFlag = AtomicBoolean(false)
        searchCancelFlag = cancelFlag
        val showHidden = _uiState.value.showHiddenFiles
        _uiState.update {
            it.copy(
                isSearching = true,
                searchResults = emptyList(),
                searchScannedCount = 0,
                searchTruncated = false
            )
        }
        searchJob = viewModelScope.launch {
            val report = withContext(turboIoDispatcher) {
                FileSearchEngine.search(
                    rootPath,
                    trimmed,
                    includeSubfolders,
                    searchContent,
                    showHidden,
                    false,
                    FileSearchEngine.DEFAULT_MAX_RESULTS,
                    FileSearchEngine.DEFAULT_MAX_DEPTH,
                    cancelFlag
                )
            }
            if (!cancelFlag.get()) {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        searchResults = report.results,
                        searchScannedCount = report.scannedCount,
                        searchTruncated = report.truncated
                    )
                }
            }
        }
    }

    fun cancelRecursiveSearch() {
        searchCancelFlag?.set(true)
        searchCancelFlag = null
        searchJob?.cancel()
        searchJob = null
        if (_uiState.value.isSearching) {
            _uiState.update { it.copy(isSearching = false) }
        }
    }

    fun clearSearchResults() {
        cancelRecursiveSearch()
        _uiState.update {
            it.copy(
                searchResults = emptyList(),
                searchScannedCount = 0,
                searchTruncated = false
            )
        }
    }

    fun toggleSelectEntry(pane: ActivePane, path: String) {
        _uiState.update { st ->
            if (pane == ActivePane.LEFT) {
                val next = if (path in st.leftSelectedPaths) st.leftSelectedPaths - path else st.leftSelectedPaths + path
                st.copy(leftSelectedPaths = next, activePane = ActivePane.LEFT)
            } else {
                val next = if (path in st.rightSelectedPaths) st.rightSelectedPaths - path else st.rightSelectedPaths + path
                st.copy(rightSelectedPaths = next, activePane = ActivePane.RIGHT)
            }
        }
    }

    fun clearSelection(pane: ActivePane) {
        _uiState.update {
            if (pane == ActivePane.LEFT) it.copy(leftSelectedPaths = emptySet()) else it.copy(rightSelectedPaths = emptySet())
        }
    }

    fun createNewFolder(pane: ActivePane, name: String) {
        val dir = if (pane == ActivePane.LEFT) _uiState.value.leftPath else _uiState.value.rightPath
        runWorkspaceTask("NEW_FOLDER", "Create Folder") {
            WorkspaceStorageEngine.createDirectory(dir, name)
        }
    }

    fun createNewFile(pane: ActivePane, name: String) {
        val dir = if (pane == ActivePane.LEFT) _uiState.value.leftPath else _uiState.value.rightPath
        runWorkspaceTask("NEW_FILE", "Create File") {
            WorkspaceStorageEngine.createEmptyFile(dir, name)
        }
    }

    fun renameSelected(pane: ActivePane, sourcePath: String, newName: String) {
        val bak = preferences.value.createBakBackup
        runWorkspaceTask("RENAME", "Rename Item") {
            WorkspaceStorageEngine.renameFile(sourcePath, newName, bak)
        }
    }

    fun selectAllInPane(pane: ActivePane) {
        _uiState.update { st ->
            if (pane == ActivePane.LEFT) {
                val all = st.leftEntries.map { it.path }.toSet()
                val next = if (st.leftSelectedPaths.size == all.size && all.isNotEmpty()) emptySet() else all
                st.copy(leftSelectedPaths = next, activePane = ActivePane.LEFT)
            } else {
                val all = st.rightEntries.map { it.path }.toSet()
                val next = if (st.rightSelectedPaths.size == all.size && all.isNotEmpty()) emptySet() else all
                st.copy(rightSelectedPaths = next, activePane = ActivePane.RIGHT)
            }
        }
    }

    fun locatePathInTkManager(targetPath: String) {
        if (targetPath.isBlank()) return
        val file = File(targetPath)
        val dir = if (file.isDirectory) file.absolutePath else (file.parentFile?.absolutePath ?: targetPath)
        val highlight = if (file.isDirectory) null else file.absolutePath
        val pane = _uiState.value.activePane
        _uiState.update { it.copy(selectedBottomTab = 0) }
        navigatePane(pane, dir, highlightPath = highlight)
    }

    fun requestTransferToOtherPane(fromPane: ActivePane, isMove: Boolean) {
        val st = _uiState.value
        val selected = if (fromPane == ActivePane.LEFT) st.leftSelectedPaths else st.rightSelectedPaths
        val destDir = if (fromPane == ActivePane.LEFT) st.rightPath else st.leftPath
        if (selected.isEmpty() || destDir.isBlank()) return
        _uiState.update {
            it.copy(
                pendingTransfer = PendingTransferConfirmation(
                    isMove = isMove,
                    fromPane = fromPane,
                    sourcePaths = selected.toList(),
                    lockedDestDir = destDir
                )
            )
        }
    }

    fun dismissTransferConfirmation() {
        _uiState.update { it.copy(pendingTransfer = null) }
    }

    fun confirmTransferAndExecute() {
        val req = _uiState.value.pendingTransfer ?: return
        _uiState.update { it.copy(pendingTransfer = null) }
        val prefs = preferences.value
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            val total = req.sourcePaths.size
            val verbTitle = if (req.isMove) "Moving Files" else "Copying Files"
            showProgress(verbTitle, "Preparing $total item(s)...", 0f, 0, total)
            val results = withContext(Dispatchers.IO) {
                req.sourcePaths.mapIndexed { idx, src ->
                    val name = File(src).name
                    showProgress(verbTitle, name, idx.toFloat() / total.coerceAtLeast(1), idx, total)
                    if (req.isMove) {
                        WorkspaceStorageEngine.moveFileOrDirectory(src, req.lockedDestDir, prefs.preserveFileTimestamp, prefs.createBakBackup)
                    } else {
                        WorkspaceStorageEngine.copyFileOrDirectory(src, req.lockedDestDir, prefs.preserveFileTimestamp, prefs.createBakBackup)
                    }
                }
            }
            hideProgress()
            val ok = results.all { it.success }
            val verb = if (req.isMove) "Moved" else "Copied"
            val msg = if (ok) {
                "$verb ${results.size} item(s) to locked target:\n${req.lockedDestDir}"
            } else {
                results.first { !it.success }.message
            }
            finishTask(
                if (req.isMove) "MOVE" else "COPY",
                if (req.isMove) "Move Items (Verified)" else "Copy Items (Verified)",
                req.lockedDestDir,
                ok,
                msg,
                results.map { it.message }
            )
            if (req.isMove && ok) {
                clearSelection(req.fromPane)
            }
            refreshBothPanes()
        }
    }

    fun copySelectedToOtherPane(fromPane: ActivePane) = requestTransferToOtherPane(fromPane, isMove = false)

    fun moveSelectedToOtherPane(fromPane: ActivePane) = requestTransferToOtherPane(fromPane, isMove = true)

    fun deleteSelected(pane: ActivePane) {
        val st = _uiState.value
        val selected = if (pane == ActivePane.LEFT) st.leftSelectedPaths else st.rightSelectedPaths
        if (selected.isEmpty()) return
        val prefs = preferences.value
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            showProgress("Deleting Items", "Moving ${selected.size} item(s) to .recycle/...")
            val results = withContext(Dispatchers.IO) {
                selected.map {
                    WorkspaceStorageEngine.deleteFileOrMoveToRecycle(
                        it,
                        prefs.customWorkspaceDir,
                        prefs.preventAccidentalDeletion,
                        true
                    )
                }
            }
            hideProgress()
            val ok = results.all { it.success }
            val msg = if (ok) "Moved ${results.size} item(s) to .recycle/" else results.first { !it.success }.message
            finishTask("DELETE", "Delete / Recycle", "", ok, msg, results.map { it.message })
            clearSelection(pane)
            refreshBothPanes()
        }
    }

    fun compressSelectedToZip(pane: ActivePane, archiveName: String) {
        val st = _uiState.value
        val selected = if (pane == ActivePane.LEFT) st.leftSelectedPaths.toList() else st.rightSelectedPaths.toList()
        if (selected.isEmpty()) return
        val safeName = if (archiveName.endsWith(".zip", true)) archiveName else "$archiveName.zip"
        val outDir = WorkspaceStorageEngine.getSubfolder(preferences.value.customWorkspaceDir, "Compressed").absolutePath
        val outPath = File(outDir, safeName).absolutePath
        runWorkspaceTask("COMPRESS", "Compress ZIP") {
            ZipArchiveEngine.compressToZip(selected, outPath, 6, null)
        }
    }

    fun extractArchiveFile(archivePath: String) {
        val baseName = File(archivePath).nameWithoutExtension
        val outDir = File(
            WorkspaceStorageEngine.getSubfolder(preferences.value.customWorkspaceDir, "Extracted"),
            baseName
        ).absolutePath
        runWorkspaceTask("EXTRACT", "Extract Archive") {
            ZipArchiveEngine.extractArchive(archivePath, outDir, null)
        }
    }

    fun cleanTempDirectory() {
        val customDir = preferences.value.customWorkspaceDir
        runWorkspaceTask("CLEAN_TEMP", "Clean Temp/") {
            WorkspaceStorageEngine.cleanTempDirectory(customDir)
        }
    }

    fun addBookmark(path: String) {
        viewModelScope.launch {
            val label = File(path).name.ifEmpty { "Root" }
            workspaceRepo.addBookmark(path, label)
            _uiState.update {
                it.copy(
                    taskState = TaskVisualState.SUCCESS,
                    glassPopup = GlassPopupState("Bookmark Added", path, TaskVisualState.SUCCESS)
                )
            }
        }
    }

    fun removeBookmark(path: String) {
        viewModelScope.launch { workspaceRepo.removeBookmark(path) }
    }

    fun showFileHashes(path: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    val hashes = WorkspaceStorageEngine.computeFileHashes(path)
                    Triple(file.name, file.length(), hashes)
                }
            }
            result.onSuccess { (name, size, h) ->
                _uiState.update {
                    it.copy(
                        taskState = TaskVisualState.SUCCESS,
                        glassPopup = GlassPopupState(
                            title = name,
                            message = "Size: $size bytes",
                            taskState = TaskVisualState.SUCCESS,
                            details = listOf(
                                "MD5: ${h.md5}",
                                "SHA-1: ${h.sha1}",
                                "SHA-256: ${h.sha256}"
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        taskState = TaskVisualState.WARNING_FAIL,
                        glassPopup = GlassPopupState("Hash Error", err.message ?: "Failed", TaskVisualState.WARNING_FAIL)
                    )
                }
            }
        }
    }

    fun openTextOrHexInEditor(path: String, forceHex: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            val sessionRes = withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(path)
                    val ext = f.extension.lowercase(Locale.US)
                    if (forceHex || ext in setOf("so", "dex", "arsc", "bin", "png", "webp", "jpg")) {
                        val bytes = WorkspaceStorageEngine.readFileBytes(path, 32 * 1024)
                        if (!forceHex && ext == "dex") {
                            val dex = DexInspector.inspect(WorkspaceStorageEngine.readFileBytes(path, 16 * 1024 * 1024), 250)
                            EditorSession(f.name, "DEX v${dex.dexVersion} • ${dex.classCount} classes", EditorKind.DEX_SMALI,
                                if (dex.valid) dex.smaliOutline else dex.errorMessage, path, false)
                        } else if (!forceHex && ext == "arsc") {
                            val arsc = ArscParser.parse(WorkspaceStorageEngine.readFileBytes(path, 16 * 1024 * 1024), 200)
                            EditorSession(f.name, "resources.arsc • ${arsc.globalStringCount} strings", EditorKind.ARSC,
                                if (arsc.valid) arsc.formattedReport else arsc.errorMessage, path, false)
                        } else {
                            EditorSession(f.name, "Hex View (first ${bytes.size} bytes)", EditorKind.HEX, formatHexDump(bytes), path, false)
                        }
                    } else if (ext == "xml") {
                        val raw = WorkspaceStorageEngine.readFileBytes(path, 2 * 1024 * 1024)
                        val axml = AxmlParser.parse(raw)
                        if (axml.valid && raw.size >= 4 && raw[0] == 0x03.toByte()) {
                            EditorSession(f.name, "Binary AXML Decoded", EditorKind.AXML, axml.xmlText, path, false)
                        } else {
                            EditorSession(f.name, "${f.length()} bytes • UTF-8", EditorKind.CODE,
                                WorkspaceStorageEngine.readTextFile(path, 512 * 1024), path, true)
                        }
                    } else {
                        EditorSession(f.name, "${f.length()} bytes • UTF-8", EditorKind.CODE,
                            WorkspaceStorageEngine.readTextFile(path, 512 * 1024), path, true)
                    }
                }
            }
            sessionRes.onSuccess { session ->
                _uiState.update { it.copy(taskState = TaskVisualState.IDLE, editorSession = session) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        taskState = TaskVisualState.WARNING_FAIL,
                        glassPopup = GlassPopupState("Open Failed", err.message ?: "Unable to read file", TaskVisualState.WARNING_FAIL)
                    )
                }
            }
        }
    }

    fun saveEditorContent(path: String, content: String) {
        val prefs = preferences.value
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            val res = withContext(Dispatchers.IO) {
                WorkspaceStorageEngine.writeTextFile(path, content, prefs.createBakBackup, prefs.preserveFileTimestamp)
            }
            finishTask("EDIT_SAVE", "Save File", path, res.success, res.message)
            if (res.success) {
                _uiState.update { st ->
                    st.copy(editorSession = st.editorSession?.copy(content = content))
                }
                refreshBothPanes()
            }
        }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editorSession = null) }
    }

    // ---- APK Inspector & Archive Browser ----

    fun browseArchive(path: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            val listing = withContext(Dispatchers.IO) {
                ZipArchiveEngine.listArchiveEntries(path)
            }
            _uiState.update {
                it.copy(
                    taskState = if (listing.valid) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL,
                    archiveListing = listing,
                    selectedBottomTab = 1,
                    apkSplitSegment = 2,
                    glassPopup = if (!listing.valid) {
                        GlassPopupState("Archive Error", listing.errorMessage, TaskVisualState.WARNING_FAIL)
                    } else null
                )
            }
        }
    }

    fun inspectApk(apkPath: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            showProgress("Inspecting APK", "Analyzing ${File(apkPath).name}...")
            val (report, listing) = withContext(Dispatchers.IO) {
                ZipArchiveEngine.inspectApkFull(apkPath) to ZipArchiveEngine.listArchiveEntries(apkPath)
            }
            hideProgress()
            _uiState.update {
                it.copy(
                    taskState = if (report.valid) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL,
                    inspectedApkReport = report,
                    archiveListing = listing,
                    selectedBottomTab = 1,
                    apkSplitSegment = 2
                )
            }
            if (report.valid) {
                apkSplitSuite.setFunctionTargetApk(apkPath)
            }
            workspaceRepo.logOperation(
                "INSPECT",
                File(apkPath).name,
                apkPath,
                if (report.valid) "SUCCESS" else "WARNING_FAIL",
                if (report.valid) "Pkg: ${report.manifest?.packageName ?: "unknown"} | ${report.totalEntries} entries" else report.errorMessage
            )
        }
    }

    fun openApkEntryInEditor(apkPath: String, entryName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            val sessionRes = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = ZipArchiveEngine.readArchiveEntryBytes(apkPath, entryName, 16 * 1024 * 1024)
                    val lower = entryName.lowercase(Locale.US)
                    when {
                        lower == "androidmanifest.xml" || lower.endsWith(".xml") -> {
                            val axml = AxmlParser.parse(bytes)
                            EditorSession(entryName, File(apkPath).name, EditorKind.AXML,
                                if (axml.valid) axml.xmlText else formatHexDump(bytes), null, false)
                        }
                        lower.endsWith(".dex") -> {
                            val dex = DexInspector.inspect(bytes, 300)
                            EditorSession(entryName, "DEX v${dex.dexVersion} • ${dex.methodCount} methods", EditorKind.DEX_SMALI,
                                if (dex.valid) dex.smaliOutline else dex.errorMessage, null, false)
                        }
                        lower == "resources.arsc" -> {
                            val arsc = ArscParser.parse(bytes, 250)
                            EditorSession(entryName, "ARSC • ${arsc.globalStringCount} strings", EditorKind.ARSC,
                                if (arsc.valid) arsc.formattedReport else arsc.errorMessage, null, false)
                        }
                        lower.endsWith(".txt") || lower.endsWith(".json") || lower.endsWith(".mf") || lower.endsWith(".sf") || lower.endsWith(".properties") -> {
                            EditorSession(entryName, "${bytes.size} bytes", EditorKind.CODE, String(bytes, Charsets.UTF_8), null, false)
                        }
                        else -> {
                            EditorSession(entryName, "Hex (${bytes.size} bytes)", EditorKind.HEX, formatHexDump(bytes), null, false)
                        }
                    }
                }
            }
            sessionRes.onSuccess { s ->
                _uiState.update { it.copy(taskState = TaskVisualState.IDLE, editorSession = s) }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        taskState = TaskVisualState.WARNING_FAIL,
                        glassPopup = GlassPopupState("Entry Read Failed", e.message ?: "Error", TaskVisualState.WARNING_FAIL)
                    )
                }
            }
        }
    }

    fun signApkFile(apkPath: String) {
        val suiteSt = apkSplitSuite.state.value
        signApkFileWithOptions(apkPath, suiteSt.selectedKeyProfileId, suiteSt.selectedScheme, null)
    }

    fun signApkFileWithOptions(
        apkPath: String,
        keyProfileId: String,
        scheme: ApkSignerEngine.SignScheme,
        customV1Name: String?
    ) {
        val prefs = preferences.value
        val signedDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Signed").absolutePath
        val keystoreDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "keystore").absolutePath
        val outName = File(apkPath).nameWithoutExtension + "_signed.apk"
        val outPath = WorkspaceStorageEngine.uniqueTargetFile(File(signedDir, outName)).absolutePath

        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            showProgress("Signing APK", "Signing ${File(apkPath).name} (${scheme.label})...")
            val start = System.currentTimeMillis()
            val (res, scanReport) = withContext(Dispatchers.IO) {
                val sr = ApkSignerEngine.signApk(
                    apkPath, outPath, keystoreDir, scheme, keyProfileId, customV1Name
                )
                val targetFile = if (sr.success) File(sr.outputPath) else File(apkPath)
                val scan = AtomicBuildPipeline.scanApk(
                    "APK Sign (${scheme.label})",
                    targetFile,
                    File(apkPath).length(),
                    if (sr.success) AtomicBuildPipeline.PipelineStage.COMPLETE else AtomicBuildPipeline.PipelineStage.SIGNING,
                    "Original preserved untouched",
                    listOf(sr.message) + (if (!customV1Name.isNullOrBlank()) listOf("Custom V1 name: $customV1Name") else emptyList()),
                    System.currentTimeMillis() - start
                )
                sr to scan
            }
            hideProgress()
            _uiState.update { it.copy(taskState = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL) }
            apkSplitSuite.showDiagnosticReport(scanReport)
            workspaceRepo.logOperation(
                "SIGN",
                "Sign APK (${scheme.label})",
                res.outputPath.ifEmpty { apkPath },
                if (res.success) "SUCCESS" else "WARNING_FAIL",
                res.message
            )
            refreshBothPanes()
        }
    }

    // ---- Split APK Merger ----

    fun loadSplitsFromPaths(paths: List<String>, switchToTab: Boolean = true) {
        if (paths.isEmpty()) return
        val tempDir = WorkspaceStorageEngine.getSubfolder(preferences.value.customWorkspaceDir, "Temp").absolutePath
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    taskState = TaskVisualState.RUNNING,
                    splitInputPaths = paths,
                    selectedBottomTab = if (switchToTab) 1 else it.selectedBottomTab,
                    apkSplitSegment = if (switchToTab) 0 else it.apkSplitSegment
                )
            }
            showProgress("Analyzing Split APK", "Scanning ${paths.size} package(s)...")
            val analysis = withContext(Dispatchers.IO) {
                ApkSplitMerger.analyzeInputs(paths, tempDir)
            }
            hideProgress()
            val defaultIds = analysis.splits.filter { it.selectedByDefault }.map { it.id }.toSet()
            val outName = if (analysis.detectedPackage.isNotEmpty()) {
                "${analysis.detectedPackage}_merged.apk"
            } else {
                File(paths.first()).nameWithoutExtension + "_merged.apk"
            }
            _uiState.update {
                it.copy(
                    taskState = if (analysis.valid) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL,
                    bundleAnalysis = analysis,
                    selectedSplitIds = defaultIds,
                    mergeOutputName = outName,
                    glassPopup = if (!analysis.valid) {
                        GlassPopupState("Split Analysis Failed", analysis.errorMessage, TaskVisualState.WARNING_FAIL)
                    } else null
                )
            }
            if (paths.size == 1 && paths.first().endsWith(".apk", ignoreCase = true)) {
                apkSplitSuite.setFunctionTargetApk(paths.first())
            }
        }
    }

    fun toggleSplitItem(id: String) {
        _uiState.update { st ->
            val next = if (id in st.selectedSplitIds) st.selectedSplitIds - id else st.selectedSplitIds + id
            st.copy(selectedSplitIds = next)
        }
    }

    fun updateMergeOutputName(name: String) {
        _uiState.update { it.copy(mergeOutputName = name) }
    }

    fun toggleAutoSignMerged(enabled: Boolean) {
        _uiState.update { it.copy(autoSignMerged = enabled) }
    }

    fun runSplitMerge() {
        val st = _uiState.value
        val analysis = st.bundleAnalysis ?: return
        val chosen = analysis.splits.filter { it.id in st.selectedSplitIds }
        val prefs = preferences.value
        val suiteSt = apkSplitSuite.state.value
        val mergedDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Merged").absolutePath
        val tempDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Temp").absolutePath
        val keystoreDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "keystore").absolutePath

        val rawName = st.mergeOutputName.trim().ifEmpty { "merged_output.apk" }
        val finalName = if (rawName.endsWith(".apk", true)) rawName else "$rawName.apk"
        val outFile = WorkspaceStorageEngine.uniqueTargetFile(File(mergedDir, finalName))

        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            apkSplitSuite.setMergeRunning(true, 0.05f)
            val totalInputBytes = chosen.sumOf { it.sizeBytes }
            val (result, report) = withContext(Dispatchers.IO) {
                val res = ApkSplitMerger.mergeSplitsToApk(
                    chosen,
                    outFile.absolutePath,
                    tempDir,
                    keystoreDir,
                    st.autoSignMerged,
                    suiteSt.selectedScheme,
                    suiteSt.selectedKeyProfileId,
                    suiteSt.zipCompressionLevel,
                    suiteSt.cleanSplitAttributes,
                    ApkSplitMerger.ConsoleListener { line, progress ->
                        apkSplitSuite.appendConsole(line, progress)
                    }
                )
                val targetFile = if (res.success) File(res.outputApkPath) else outFile
                val scan = AtomicBuildPipeline.scanApk(
                    "Split APK Merger (${res.schemeUsed})",
                    targetFile,
                    totalInputBytes,
                    if (res.success) AtomicBuildPipeline.PipelineStage.COMPLETE else AtomicBuildPipeline.PipelineStage.ROLLED_BACK,
                    if (res.success) "Clean (Temp cleaned)" else "Rolled back Temp staging",
                    res.consoleLogs,
                    res.elapsedMs
                )
                val finalReport = if (!res.success) {
                    AtomicBuildPipeline.PipelineDiagnosticReport(
                        false,
                        scan.operationTitle,
                        outFile.absolutePath,
                        AtomicBuildPipeline.PipelineStage.ROLLED_BACK,
                        false,
                        0L,
                        totalInputBytes,
                        false,
                        0,
                        false,
                        analysis.detectedPackage,
                        0L,
                        0,
                        0,
                        res.totalDexCount,
                        false,
                        scan.arscStatus,
                        "Unsigned",
                        false,
                        "Rolled back staged Temp chunks",
                        res.message,
                        scan.detectedLimitations,
                        res.consoleLogs,
                        res.elapsedMs
                    )
                } else scan
                res to finalReport
            }
            _uiState.update {
                it.copy(
                    taskState = if (result.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL,
                    lastMergeResult = result
                )
            }
            if (result.success) {
                apkSplitSuite.setFunctionTargetApk(result.outputApkPath)
            }
            apkSplitSuite.showDiagnosticReport(report)
            workspaceRepo.logOperation(
                "MERGE_SPLIT",
                finalName,
                result.outputApkPath,
                if (result.success) "SUCCESS" else "WARNING_FAIL",
                result.message
            )
            refreshBothPanes()
        }
    }

    fun runDirectAntiSplit(paths: List<String>, outputBaseName: String? = null, switchToTab: Boolean = true) {
        if (paths.isEmpty()) return
        val prefs = preferences.value
        val suiteSt = apkSplitSuite.state.value
        val st = _uiState.value
        val mergedDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Merged").absolutePath
        val tempDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "Temp").absolutePath
        val keystoreDir = WorkspaceStorageEngine.getSubfolder(prefs.customWorkspaceDir, "keystore").absolutePath

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    taskState = TaskVisualState.RUNNING,
                    splitInputPaths = paths,
                    selectedBottomTab = if (switchToTab) 1 else it.selectedBottomTab,
                    apkSplitSegment = if (switchToTab) 0 else it.apkSplitSegment,
                    lastMergeResult = null
                )
            }
            apkSplitSuite.clearConsole()
            apkSplitSuite.setMergeRunning(true, 0.04f)

            val analysis = withContext(Dispatchers.IO) {
                ApkSplitMerger.analyzeInputs(paths, tempDir)
            }
            if (!analysis.valid || analysis.splits.isEmpty()) {
                apkSplitSuite.appendConsole("ERROR: ${analysis.errorMessage.ifEmpty { "No valid APK splits found" }}", 1f)
                apkSplitSuite.setMergeRunning(false, 0f)
                _uiState.update {
                    it.copy(
                        taskState = TaskVisualState.WARNING_FAIL,
                        bundleAnalysis = analysis
                    )
                }
                return@launch
            }

            val baseName = when {
                !outputBaseName.isNullOrBlank() -> outputBaseName
                paths.size == 1 -> File(paths.first()).nameWithoutExtension
                analysis.detectedPackage.isNotEmpty() && analysis.detectedVersion.isNotEmpty() ->
                    "${analysis.detectedPackage}_${analysis.detectedVersion}"
                analysis.detectedPackage.isNotEmpty() -> analysis.detectedPackage
                else -> "antisplit_output"
            }.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().ifEmpty { "antisplit_output" }
            val finalName = if (baseName.endsWith(".apk", true)) baseName else "$baseName.apk"
            val outFile = WorkspaceStorageEngine.uniqueTargetFile(File(mergedDir, finalName))

            _uiState.update {
                it.copy(
                    bundleAnalysis = analysis,
                    selectedSplitIds = analysis.splits.map { s -> s.id }.toSet(),
                    mergeOutputName = finalName
                )
            }

            val result = withContext(Dispatchers.IO) {
                ApkSplitMerger.mergeSplitsToApk(
                    analysis.splits,
                    outFile.absolutePath,
                    tempDir,
                    keystoreDir,
                    st.autoSignMerged,
                    suiteSt.selectedScheme,
                    suiteSt.selectedKeyProfileId,
                    6, // Balanced default compression without bloating APKs
                    true,
                    ApkSplitMerger.ConsoleListener { line, progress ->
                        apkSplitSuite.appendConsole(line, progress)
                    }
                )
            }

            if (result.success) {
                val inputBytes = if (paths.size == 1) File(paths.first()).length()
                else analysis.splits.sumOf { it.compressedSizeBytes.coerceAtLeast(0L) }
                if (inputBytes > 0L) {
                    val inMb = String.format(java.util.Locale.US, "%.2f MB", inputBytes / (1024.0 * 1024.0))
                    val outMb = String.format(java.util.Locale.US, "%.2f MB", result.outputSizeBytes / (1024.0 * 1024.0))
                    apkSplitSuite.appendConsole("Output: ${File(result.outputApkPath).name} ($inMb -> $outMb)", 1f)
                }
                apkSplitSuite.setFunctionTargetApk(result.outputApkPath)
            }
            apkSplitSuite.setMergeRunning(false, if (result.success) 1f else 0f)
            _uiState.update {
                it.copy(
                    taskState = if (result.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL,
                    lastMergeResult = result
                )
            }
            workspaceRepo.logOperation(
                "ANTISPLIT",
                finalName,
                result.outputApkPath,
                if (result.success) "SUCCESS" else "WARNING_FAIL",
                result.message
            )
            refreshBothPanes()
        }
    }

    // ---- SAF Import ----

    fun importDocumentsViaSaf(uris: List<Uri>, openInSplitAfter: Boolean) {
        if (uris.isEmpty()) return
        val ctx = getApplication<Application>()
        val prefs = preferences.value
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            val importedPaths = mutableListOf<String>()
            var lastError = ""
            withContext(Dispatchers.IO) {
                for (uri in uris) {
                    val name = queryDisplayName(ctx, uri)
                    val res = WorkspaceStorageEngine.copyUriToWorkspaceTemp(ctx, uri, name, prefs.customWorkspaceDir)
                    if (res.success && res.outputPath.isNotEmpty()) {
                        importedPaths.add(res.outputPath)
                    } else if (lastError.isEmpty()) {
                        lastError = res.message
                    }
                }
            }
            if (importedPaths.isNotEmpty()) {
                if (openInSplitAfter) {
                    runDirectAntiSplit(importedPaths, switchToTab = true)
                } else {
                    finishTask(
                        "SAF_IMPORT",
                        "SAF Import",
                        importedPaths.first(),
                        true,
                        "Imported ${importedPaths.size} file(s) to Temp/"
                    )
                }
                refreshBothPanes()
            } else {
                finishTask("SAF_IMPORT", "SAF Import", "", false, lastError.ifEmpty { "Failed to import selected file(s)" })
            }
        }
    }

    // ---- Installation (Root > System Installer) ----

    fun requestInstallPackages(paths: List<String>, displayTitle: String) {
        if (preferences.value.doubleConfirmationInstall) {
            _uiState.update { it.copy(pendingInstall = PendingInstallConfirmation(paths, displayTitle)) }
        } else {
            executeInstallPackages(paths, displayTitle)
        }
    }

    fun dismissInstallConfirmation() {
        _uiState.update { it.copy(pendingInstall = null) }
    }

    fun confirmInstallAndExecute() {
        val pending = _uiState.value.pendingInstall ?: return
        _uiState.update { it.copy(pendingInstall = null) }
        executeInstallPackages(pending.paths, pending.displayTitle)
    }

    private fun executeInstallPackages(paths: List<String>, displayTitle: String) {
        val ctx = getApplication<Application>()
        val prefs = preferences.value
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            showProgress("Installing Package", "Installing $displayTitle...")
            val outcome = withContext(Dispatchers.IO) {
                RootAndInstallerEngine.installPackageWithPriority(
                    ctx,
                    paths,
                    prefs.rootInstallEnabled,
                    prefs.apkVerificationBeforeInstall
                )
            }
            hideProgress()
            val state = if (outcome.launchedOrSucceeded) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            _uiState.update {
                it.copy(
                    taskState = state,
                    glassPopup = GlassPopupState(
                        title = "Install: $displayTitle",
                        message = outcome.message,
                        taskState = state,
                        details = listOf("Method: ${outcome.methodUsed}")
                    )
                )
            }
            workspaceRepo.logOperation(
                "INSTALL",
                displayTitle,
                paths.firstOrNull() ?: "",
                if (outcome.launchedOrSucceeded) "SUCCESS" else "WARNING_FAIL",
                "${outcome.methodUsed}: ${outcome.message}"
            )
        }
    }

    // ---- Installed Apps ----

    fun loadInstalledApps() {
        if (_uiState.value.isLoadingApps) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val list = withContext(Dispatchers.IO) {
                val pm = ctx.packageManager
                val apps = pm.getInstalledApplications(0)
                apps.mapNotNull { info ->
                    runCatching {
                        val pkgInfo = pm.getPackageInfo(info.packageName, 0)
                        val label = pm.getApplicationLabel(info).toString()
                        val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        val splits = info.splitSourceDirs?.size ?: 0
                        var size = info.sourceDir?.let { File(it).length() } ?: 0L
                        info.splitSourceDirs?.forEach { s -> size += File(s).length() }
                        val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode else @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
                        InstalledAppItem(
                            label = label,
                            packageName = info.packageName,
                            versionName = pkgInfo.versionName ?: "1.0",
                            versionCode = verCode,
                            isSystem = isSys,
                            splitCount = splits,
                            totalSizeBytes = size,
                            appInfo = info,
                            // Loaded lazily per visible row inside AppPreviewIcon to save RAM & startup time
                            icon = null
                        )
                    }.getOrNull()
                }.sortedBy { it.label.lowercase(Locale.US) }
            }
            _uiState.update { it.copy(installedApps = list, isLoadingApps = false) }
        }
    }

    fun updateAppSearchQuery(query: String) {
        _uiState.update { it.copy(appSearchQuery = query) }
    }

    fun toggleIncludeSystemApps(include: Boolean) {
        _uiState.update { it.copy(includeSystemApps = include) }
    }

    fun exportInstalledApp(app: InstalledAppItem) {
        val apksDir = WorkspaceStorageEngine.getSubfolder(preferences.value.customWorkspaceDir, "apks").absolutePath
        runWorkspaceTask("EXPORT_APP", "Export ${app.label}") {
            RootAndInstallerEngine.exportInstalledApp(app.appInfo, app.label, apksDir)
        }
    }

    // ---- Preferences, Themes, Language, History ----

    fun setThemeMode(mode: ThemeMode) {
        PreferencesRepository.saveBootCache(getApplication(), mode)
        viewModelScope.launch { prefsRepo.update { it.copy(themeMode = mode, followSystemTheme = false) } }
    }

    fun toggleDarkLightTheme(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        PreferencesRepository.saveBootCache(getApplication(), next)
        viewModelScope.launch { prefsRepo.update { it.copy(themeMode = next, followSystemTheme = false) } }
    }

    fun toggleFollowSystemTheme() {
        viewModelScope.launch {
            prefsRepo.update { it.copy(followSystemTheme = !it.followSystemTheme) }
        }
    }

    fun addCustomLocalPath(rawPath: String) {
        val cleaned = rawPath.trim()
        if (cleaned.isEmpty()) return
        val dir = File(cleaned)
        if (!dir.exists() || !dir.isDirectory) {
            postNotice("Folder not found", cleaned, InAppNoticeKind.WARNING)
            return
        }
        viewModelScope.launch {
            prefsRepo.update { cur ->
                val list = cur.customLocalPaths.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                if (dir.absolutePath !in list) list.add(dir.absolutePath)
                cur.copy(customLocalPaths = list.joinToString("\n"))
            }
        }
        postNotice("Local folder pinned", dir.name.ifEmpty { dir.absolutePath }, InAppNoticeKind.SUCCESS)
    }

    fun removeCustomLocalPath(path: String) {
        viewModelScope.launch {
            prefsRepo.update { cur ->
                val list = cur.customLocalPaths.split('\n').map { it.trim() }.filter { it.isNotEmpty() && it != path }
                cur.copy(customLocalPaths = list.joinToString("\n"))
            }
        }
    }

    fun setLanguage(lang: AppLanguage) {
        PreferencesRepository.saveBootCache(getApplication(), preferences.value.themeMode, lang)
        viewModelScope.launch { prefsRepo.update { it.copy(language = lang) } }
    }

    fun setPreferencesOpen(open: Boolean) {
        _uiState.update { it.copy(showPreferencesSheet = open) }
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch { prefsRepo.update(transform) }
    }

    fun cycleLogoPreviewState() {
        _uiState.update { st ->
            val next = when (st.logoSlotPreviewState) {
                TaskVisualState.IDLE -> TaskVisualState.RUNNING
                TaskVisualState.RUNNING -> TaskVisualState.SUCCESS
                TaskVisualState.SUCCESS -> TaskVisualState.WARNING_FAIL
                TaskVisualState.WARNING_FAIL -> TaskVisualState.IDLE
            }
            st.copy(logoSlotPreviewState = next)
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { workspaceRepo.deleteHistoryItem(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { workspaceRepo.clearHistory() }
    }

    fun dismissGlassPopup() {
        _uiState.update { it.copy(glassPopup = null) }
    }

    private fun runWorkspaceTask(
        opType: String,
        title: String,
        block: () -> WorkspaceStorageEngine.OperationResult
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(taskState = TaskVisualState.RUNNING) }
            showProgress(title, "Processing...")
            val res = withContext(Dispatchers.IO) { block() }
            hideProgress()
            finishTask(opType, title, res.outputPath, res.success, res.message)
            refreshBothPanes()
        }
    }

    private suspend fun finishTask(
        opType: String,
        title: String,
        path: String,
        success: Boolean,
        message: String,
        details: List<String> = emptyList()
    ) {
        val state = if (success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
        _uiState.update {
            it.copy(
                taskState = state,
                statusBannerText = message,
                glassPopup = GlassPopupState(
                    title = title,
                    message = message,
                    taskState = state,
                    details = details.ifEmpty { if (path.isNotEmpty()) listOf(path) else emptyList() }
                )
            )
        }
        postNotice(
            title = title,
            message = message,
            kind = if (success) InAppNoticeKind.SUCCESS else InAppNoticeKind.ERROR,
            sendSystem = true
        )
        workspaceRepo.logOperation(
            opType,
            title,
            path,
            if (success) "SUCCESS" else "WARNING_FAIL",
            message
        )
    }

    private fun queryDisplayName(context: android.content.Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx) ?: "document"
            }
        }
        return uri.lastPathSegment ?: "document"
    }

    private fun formatHexDump(bytes: ByteArray): String {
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
        if (bytes.size > limit) {
            sb.append("\n... truncated at ").append(limit).append(" bytes ...")
        }
        return sb.toString()
    }

    override fun onCleared() {
        super.onCleared()
        cancelRecursiveSearch()
        tkTools.release()
    }

    private data class BootstrapLoadResult(
        val hasStorage: Boolean,
        val initRes: WorkspaceStorageEngine.WorkspaceInitResult,
        val leftStart: String,
        val rightStart: String,
        val leftEntries: List<WorkspaceStorageEngine.FileEntry>,
        val rightEntries: List<WorkspaceStorageEngine.FileEntry>
    )
}
