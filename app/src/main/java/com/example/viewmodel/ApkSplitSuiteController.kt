package com.example.viewmodel

import android.app.Application
import com.example.core.ApkFunctionSuiteEngine
import com.example.core.ApkSignerEngine
import com.example.core.ApkSplitMerger
import com.example.core.AtomicBuildPipeline
import com.example.core.WorkspaceStorageEngine
import com.example.data.AppPreferences
import com.example.data.WorkspaceRepository
import com.example.ui.components.GlassPopupState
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ApkSplitSuiteState(
    val mergeProgress: Float = 0f,
    val isRunning: Boolean = false,
    val liveConsoleLogs: List<String> = emptyList(),
    val zipCompressionLevel: Int = 6,
    val cleanSplitAttributes: Boolean = true,
    val selectedScheme: ApkSignerEngine.SignScheme = ApkSignerEngine.SignScheme.V1_V2_V3,
    val keyProfiles: List<ApkSignerEngine.KeyProfile> = emptyList(),
    val selectedKeyProfileId: String = "default",
    val showKeystoreManager: Boolean = false,
    val functionTargetApkPath: String = "",
    val compressorLevel: Int = 9,
    val compressorAutoSign: Boolean = true,
    val showCloneDialog: Boolean = false,
    val showDexRedivDialog: Boolean = false,
    val showXmlBatchDialog: Boolean = false,
    val injectDialogKind: String? = null, // "DOC_PROVIDER" | "LOGGING"
    val showKillSigDialog: Boolean = false,
    val diagnosticReport: AtomicBuildPipeline.PipelineDiagnosticReport? = null
)

class ApkSplitSuiteController(
    private val app: Application,
    private val scope: CoroutineScope,
    private val workspaceRepo: WorkspaceRepository,
    private val getPrefs: () -> AppPreferences,
    private val onPopup: (GlassPopupState) -> Unit,
    private val onTaskState: (TaskVisualState) -> Unit,
    private val onRefreshPanes: () -> Unit
) {
    private val _state = MutableStateFlow(ApkSplitSuiteState())
    val state: StateFlow<ApkSplitSuiteState> = _state.asStateFlow()

    fun refreshKeyProfiles() {
        val ksDir = WorkspaceStorageEngine.getSubfolder(getPrefs().customWorkspaceDir, "keystore").absolutePath
        scope.launch {
            val profiles = withContext(Dispatchers.IO) {
                ApkSignerEngine.listKeyProfiles(ksDir)
            }
            _state.update { st ->
                val activeValid = profiles.any { it.id == st.selectedKeyProfileId }
                st.copy(
                    keyProfiles = profiles,
                    selectedKeyProfileId = if (activeValid) st.selectedKeyProfileId else (profiles.firstOrNull()?.id ?: "default")
                )
            }
        }
    }

    fun selectSignScheme(scheme: ApkSignerEngine.SignScheme) {
        _state.update { it.copy(selectedScheme = scheme) }
    }

    fun selectKeyProfile(profileId: String) {
        _state.update { it.copy(selectedKeyProfileId = profileId) }
    }

    fun setCompressionLevel(level: Int) {
        _state.update { it.copy(zipCompressionLevel = level.coerceIn(0, 9)) }
    }

    fun setCleanSplitAttributes(clean: Boolean) {
        _state.update { it.copy(cleanSplitAttributes = clean) }
    }

    fun setCompressorLevel(level: Int) {
        _state.update { it.copy(compressorLevel = level.coerceIn(1, 9)) }
    }

    fun setCompressorAutoSign(autoSign: Boolean) {
        _state.update { it.copy(compressorAutoSign = autoSign) }
    }

    fun setFunctionTargetApk(path: String) {
        _state.update { it.copy(functionTargetApkPath = path) }
    }

    fun setKeystoreManagerVisible(visible: Boolean) {
        if (visible) refreshKeyProfiles()
        _state.update { it.copy(showKeystoreManager = visible) }
    }

    fun createCustomKey(displayName: String, cn: String, org: String, country: String, years: Int) {
        val ksDir = WorkspaceStorageEngine.getSubfolder(getPrefs().customWorkspaceDir, "keystore").absolutePath
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                ApkSignerEngine.createCustomKeyProfile(ksDir, displayName, cn, org, country, years)
            }
            refreshKeyProfiles()
            onPopup(
                GlassPopupState(
                    title = if (res.success) "Key Created" else "Key Generation Failed",
                    message = res.message,
                    taskState = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
                )
            )
        }
    }

    fun importKeystore(displayName: String, path: String, storePass: String, alias: String, keyPass: String) {
        val ksDir = WorkspaceStorageEngine.getSubfolder(getPrefs().customWorkspaceDir, "keystore").absolutePath
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                ApkSignerEngine.importKeystoreFile(ksDir, displayName, path, storePass, alias, keyPass)
            }
            refreshKeyProfiles()
            onPopup(
                GlassPopupState(
                    title = if (res.success) "Keystore Imported" else "Import Failed",
                    message = res.message,
                    taskState = if (res.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
                )
            )
        }
    }

    fun deleteCustomKey(profileId: String) {
        val ksDir = WorkspaceStorageEngine.getSubfolder(getPrefs().customWorkspaceDir, "keystore").absolutePath
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                ApkSignerEngine.deleteCustomKeyProfile(ksDir, profileId)
            }
            refreshKeyProfiles()
            appendConsole(res.message)
        }
    }

    fun appendConsole(line: String, progress: Float? = null) {
        _state.update { st ->
            val updated = if (line.isNotEmpty()) {
                (st.liveConsoleLogs + line).takeLast(200)
            } else {
                st.liveConsoleLogs
            }
            st.copy(
                liveConsoleLogs = updated,
                mergeProgress = progress ?: st.mergeProgress
            )
        }
    }

    fun clearConsole() {
        _state.update { it.copy(liveConsoleLogs = emptyList(), mergeProgress = 0f) }
    }

    fun setMergeRunning(running: Boolean, progress: Float = _state.value.mergeProgress) {
        _state.update { it.copy(isRunning = running, mergeProgress = progress) }
    }

    fun showDiagnosticReport(report: AtomicBuildPipeline.PipelineDiagnosticReport) {
        _state.update { st ->
            val mergedLogs = if (st.liveConsoleLogs.isEmpty() && report.consoleLogs.isNotEmpty()) {
                report.consoleLogs.takeLast(200)
            } else {
                st.liveConsoleLogs
            }
            st.copy(
                diagnosticReport = report,
                liveConsoleLogs = mergedLogs,
                isRunning = false,
                mergeProgress = if (report.success) 1f else st.mergeProgress
            )
        }
    }

    fun dismissDiagnosticReport() {
        _state.update { it.copy(diagnosticReport = null) }
    }

    fun openCloneDialog(show: Boolean) { _state.update { it.copy(showCloneDialog = show) } }
    fun openDexRedivDialog(show: Boolean) { _state.update { it.copy(showDexRedivDialog = show) } }
    fun openXmlBatchDialog(show: Boolean) { _state.update { it.copy(showXmlBatchDialog = show) } }
    fun openInjectDialog(kind: String?) { _state.update { it.copy(injectDialogKind = kind) } }
    fun openKillSigDialog(show: Boolean) { _state.update { it.copy(showKillSigDialog = show) } }

    fun runSafeCompressor(inputPath: String) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        runPipelineFunction("SAFE_COMPRESS") {
            ApkFunctionSuiteEngine.compressApkSafe(
                inputPath, wsDir, st.compressorLevel, st.compressorAutoSign, st.selectedScheme, st.selectedKeyProfileId
            )
        }
    }

    fun runCloneApk(inputPath: String, newPkg: String, newLabel: String) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        _state.update { it.copy(showCloneDialog = false) }
        runPipelineFunction("CLONE_APK") {
            ApkFunctionSuiteEngine.cloneApk(inputPath, newPkg, newLabel, wsDir, st.selectedScheme, st.selectedKeyProfileId)
        }
    }

    fun runOptimizeApk(inputPath: String) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        runPipelineFunction("OPTIMIZE_APK") {
            ApkFunctionSuiteEngine.optimizeApk(inputPath, wsDir, st.selectedScheme, st.selectedKeyProfileId)
        }
    }

    fun runDexRedivision(inputPath: String, maxMethods: Int) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        _state.update { it.copy(showDexRedivDialog = false) }
        runPipelineFunction("DEX_REDIVISION") {
            ApkFunctionSuiteEngine.dexRedivision(inputPath, maxMethods, wsDir, st.selectedScheme, st.selectedKeyProfileId)
        }
    }

    fun runDexAntiConfusion(inputPath: String, antiConfusion: Boolean, decryptStrings: Boolean) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        runPipelineFunction("DEX_DEOBF") {
            ApkFunctionSuiteEngine.dexAntiConfusionAndDecryptStrings(
                inputPath, antiConfusion, decryptStrings, wsDir, st.selectedScheme, st.selectedKeyProfileId
            )
        }
    }

    fun runResourcesOp(inputPath: String, mode: ApkFunctionSuiteEngine.ResourceOpMode) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        runPipelineFunction("RES_" + mode.name) {
            ApkFunctionSuiteEngine.resourcesOperation(inputPath, mode, wsDir, st.selectedScheme, st.selectedKeyProfileId)
        }
    }

    fun runXmlBatchReplace(inputPath: String, find: String, replace: String) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        _state.update { it.copy(showXmlBatchDialog = false) }
        runPipelineFunction("XML_BATCH") {
            ApkFunctionSuiteEngine.xmlBatchReplace(inputPath, find, replace, wsDir, st.selectedScheme, st.selectedKeyProfileId)
        }
    }

    fun runApkDataMultiplexing(inputPath: String) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        runPipelineFunction("DATA_MULTIPLEX") {
            ApkFunctionSuiteEngine.apkDataMultiplexing(inputPath, wsDir, st.selectedScheme, st.selectedKeyProfileId)
        }
    }

    fun runInjectDocumentsProvider(inputPath: String, authoritySuffix: String) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        _state.update { it.copy(injectDialogKind = null) }
        runPipelineFunction("INJECT_DOC_PROV") {
            ApkFunctionSuiteEngine.injectDocumentsProvider(inputPath, authoritySuffix, wsDir, st.selectedScheme, st.selectedKeyProfileId)
        }
    }

    fun runInjectLogging(inputPath: String, logTag: String) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        _state.update { it.copy(injectDialogKind = null) }
        runPipelineFunction("INJECT_LOGGING") {
            ApkFunctionSuiteEngine.injectLogging(inputPath, logTag, wsDir, st.selectedScheme, st.selectedKeyProfileId)
        }
    }

    fun runKillSigTest(
        inputPath: String,
        disclaimerAccepted: Boolean,
        injectedClass: String,
        injectedLib: String,
        injectedAsset: String,
        autoSign: Boolean
    ) {
        val st = _state.value
        val wsDir = getPrefs().customWorkspaceDir
        _state.update { it.copy(showKillSigDialog = false) }
        runPipelineFunction("KILL_SIG_TEST") {
            ApkFunctionSuiteEngine.runKillSignatureVerificationTest(
                inputPath, disclaimerAccepted, injectedClass, injectedLib, injectedAsset, autoSign,
                wsDir, st.selectedScheme, st.selectedKeyProfileId
            )
        }
    }

    private fun runPipelineFunction(
        opType: String,
        block: () -> AtomicBuildPipeline.PipelineDiagnosticReport
    ) {
        scope.launch {
            onTaskState(TaskVisualState.RUNNING)
            val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
            _state.update {
                it.copy(
                    isRunning = true,
                    mergeProgress = 0.25f,
                    liveConsoleLogs = (it.liveConsoleLogs + "[$ts] Starting $opType via AtomicBuildPipeline...").takeLast(200)
                )
            }
            val report = withContext(Dispatchers.IO) { block() }
            val state = if (report.success) TaskVisualState.SUCCESS else TaskVisualState.WARNING_FAIL
            onTaskState(state)
            showDiagnosticReport(report)
            workspaceRepo.logOperation(
                opType,
                report.operationTitle,
                report.targetPath,
                if (report.success) "SUCCESS" else "WARNING_FAIL",
                if (report.success) "Stage=${report.stageReached} • ${report.fileSizeBytes} bytes" else report.rootCause
            )
            onRefreshPanes()
        }
    }
}
