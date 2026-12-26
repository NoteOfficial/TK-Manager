package com.example.viewmodel

import android.graphics.drawable.Drawable
import com.example.core.ArscEditorEngine
import com.example.core.SmaliDexEngine
import com.example.core.ZipArchiveEngine

data class TextBufferTab(
    val id: String,
    val title: String,
    val subtitle: String,
    val kind: EditorKind,
    val content: String,
    val filePath: String? = null,
    val apkPath: String? = null,
    val apkEntryName: String? = null,
    val editable: Boolean = true,
    val cursorIndex: Int = 0,
    val softWrap: Boolean = true,
    val readOnlyMode: Boolean = false,
    val smoothMode: Boolean = true,
    val dirty: Boolean = false
)

data class VirtualApkState(
    val apkPath: String,
    val currentFolderPrefix: String = "",
    val allEntries: List<ZipArchiveEngine.ArchiveEntryInfo> = emptyList(),
    val dexFiles: List<String> = emptyList(),
    val updatedDexEntries: Set<String> = emptySet()
)

enum class DexOpenMode {
    DEX_EDITOR_PLUS, DEX_EDITOR, REPAIR_DEX, DEX_PROPERTY, DEX2JAR, DEX2SMALI, DECRYPT_DEX_STRINGS, TRANSLATION_MODE
}

data class PendingDexApkUpdate(
    val apkPath: String,
    val dexEntry: String,
    val dexBytes: ByteArray,
    val autoSign: Boolean,
    val signScheme: com.example.core.ApkSignerEngine.SignScheme,
    val selectedKeyProfileId: String,
    val totalReplaced: Int,
    val affectedClassCount: Int
)

data class ExtractProgressState(
    val appLabel: String,
    val packageName: String,
    val statusText: String = "Copying..."
)

data class ExtractFinishedState(
    val appLabel: String,
    val success: Boolean,
    val outputPath: String,
    val message: String
)

enum class DexEditorTab {
    EXPLORER, HISTORY, SEARCH, STRINGS
}

data class SmaliOpenTab(
    val classDescriptor: String,
    val simpleName: String,
    val smaliContent: String,
    val syntaxCheck: SmaliDexEngine.SyntaxCheckResult
)

data class DexEditorState(
    val sourceApkPath: String?, // null if standalone .dex
    val standaloneDexPath: String?,
    val availableDexEntries: List<String>,
    val selectedDexEntries: Set<String>,
    val activeDexEntry: String,
    val dexBytes: ByteArray = ByteArray(0),
    val modelInfo: SmaliDexEngine.DexModelInfo? = null,
    val activeTab: DexEditorTab = DexEditorTab.EXPLORER,
    val openSmaliTabs: List<SmaliOpenTab> = emptyList(),
    val activeSmaliIndex: Int = -1,
    val classHistory: List<String> = emptyList(),
    val searchQuery: String = "",
    val searchScope: SmaliDexEngine.SearchScope = SmaliDexEngine.SearchScope.SMALI,
    val searchMatchCase: Boolean = false,
    val searchRegex: Boolean = false,
    val searchExact: Boolean = false,
    val searchHits: List<SmaliDexEngine.SearchHit> = emptyList(),
    val dexVersionTarget: String = "039", // 035..039
    val stripSource: Boolean = false,
    val stripLine: Boolean = false,
    val stripParam: Boolean = false,
    val stripPrologue: Boolean = false,
    val stripLocal: Boolean = false,
    val translationMode: Boolean = false,
    val stringEdits: Map<String, String> = emptyMap(),
    val modifiedStrings: Set<String> = emptySet(),
    val totalReplacedCount: Int = 0,
    val autoSignOnSave: Boolean = true,
    val signScheme: com.example.core.ApkSignerEngine.SignScheme = com.example.core.ApkSignerEngine.SignScheme.V1_V2_V3,
    val selectedKeyProfileId: String = "default",
    val lastBackupPath: String = "",
    val searchHistory: List<String> = emptyList(),
    val showMultiDexPicker: Boolean = false,
    val compilingStatus: String? = null,
    // Real MultiDex merged state
    val dexBytesByEntry: Map<String, ByteArray> = emptyMap(),
    val dexModelsByEntry: Map<String, SmaliDexEngine.DexModelInfo> = emptyMap(),
    val classOriginMap: Map<String, String> = emptyMap(),
    val mergedClasses: List<SmaliDexEngine.DexClassInfo> = emptyList(),
    val mergedStrings: List<String> = emptyList(),
    val totalMethodCount: Int = 0,
    val totalStringCount: Int = 0,
    val searchHitOriginMap: Map<String, String> = emptyMap()
) {
    val isMultiDexActive: Boolean
        get() = selectedDexEntries.size > 1

    val effectiveClasses: List<SmaliDexEngine.DexClassInfo>
        get() = if (mergedClasses.isNotEmpty()) mergedClasses else modelInfo?.classes.orEmpty()

    val effectiveStrings: List<String>
        get() = if (mergedStrings.isNotEmpty()) mergedStrings else modelInfo?.strings.orEmpty()

    val effectiveMethodCount: Int
        get() = if (totalMethodCount > 0) totalMethodCount else (modelInfo?.methodCount ?: 0)

    val effectiveStringCount: Int
        get() = if (totalStringCount > 0) totalStringCount else (modelInfo?.stringCount ?: 0)
}

data class ArscEditorState(
    val sourceApkPath: String?,
    val standaloneArscPath: String?,
    val arscBytes: ByteArray = ByteArray(0),
    val document: ArscEditorEngine.ArscDocument? = null,
    val selectedTypeFilter: String = "ALL",
    val valueSearchQuery: String = "",
    val idSearchQuery: String = "",
    val translationMode: Boolean = false,
    val editedStringsByIndex: Map<Int, String> = emptyMap()
)

data class HtmlPreviewState(
    val filePath: String,
    val rootDir: String,
    val htmlContent: String
)

enum class BulkReplaceTarget {
    TEXT_BUFFER, DEX_STRINGS, ARSC_STRINGS
}

data class BulkMatchItem(
    val id: String,
    val location: String,
    val before: String,
    val after: String,
    val stringPoolIndex: Int = -1,
    val selected: Boolean = true
)

data class BulkReplaceState(
    val target: BulkReplaceTarget,
    val findQuery: String = "",
    val replaceWith: String = "",
    val matchCase: Boolean = false,
    val useRegex: Boolean = false,
    val matches: List<BulkMatchItem> = emptyList(),
    val statusNote: String = ""
)

data class ExtendedAppDetail(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val fileSizeBytes: Long,
    val signatureSummary: String,
    val certFingerprint: String,
    val protectionSummary: String,
    val targetSdk: Int,
    val minSdk: Int,
    val isInstalled: Boolean,
    val dataDir: String,
    val apkPath: String,
    val firstInstallTimeMs: Long,
    val lastUpdateTimeMs: Long,
    val uid: Int,
    val isSystem: Boolean,
    val splitCount: Int,
    val icon: Drawable?
)

data class PluginSchemeItem(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val enabled: Boolean
)

data class RemoteServerState(
    val isRunning: Boolean = false,
    val url: String = "",
    val requestCount: Int = 0,
    val lastLog: String = "Stopped",
    val recentLogs: List<String> = emptyList(),
    val compactMode: Boolean = true
)

enum class TkSidebarTool {
    NONE,
    PLUGIN_MANAGER,
    REMOTE_MANAGEMENT,
    QUICK_TRANSFER,
    SFTP_SSH,
    SCREEN_COLOR_PICKER,
    EXTRACT_APK,
    ACTIVITY_RECORD,
    SMALI_INSTRUCTIONS
}
