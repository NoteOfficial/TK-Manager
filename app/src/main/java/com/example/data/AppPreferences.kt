package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "apksplit_prefs")

enum class ThemeMode {
    DARK, LIGHT, BLUE, GOLDEN
}

enum class AppLanguage {
    ENGLISH, BANGLA
}

enum class AnimationMode {
    FULL, REDUCED, MINIMAL
}

enum class StorageAccessMode {
    ALL_FILES_FIRST, SAF_PREFERRED
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
    // Installation
    val apkVerificationBeforeInstall: Boolean = true,
    val preventAccidentalDeletion: Boolean = false,
    val rootInstallEnabled: Boolean = true,
    val doubleConfirmationInstall: Boolean = true,
    // Bookmarks & Bottom Bar
    val showBottomQuickBar: Boolean = true,
    val rememberLastPaths: Boolean = true,
    val autoOpenSplitOnSelect: Boolean = true,
    val lastLeftPath: String = "",
    val lastRightPath: String = "",
    // General
    val createBakBackup: Boolean = true,
    val preserveFileTimestamp: Boolean = true,
    val storageAccessMode: StorageAccessMode = StorageAccessMode.ALL_FILES_FIRST,
    val customWorkspaceDir: String = "",
    val safTreeUri: String = "",
    // Customize
    val uiScale: Float = 1.0f,
    val highlightIntensity: Float = 0.78f,
    val animationSmoothness: Float = 1.0f,
    val animationMode: AnimationMode = AnimationMode.FULL,
    val dualPaneSplitRatio: Float = 0.5f,
    val dualPaneEnabled: Boolean = true,
    // MT Drawer & Overflow
    val followSystemTheme: Boolean = false,
    val homePath: String = "",
    val customLocalPaths: String = "",
    val showHiddenFiles: Boolean = true,
    val sortModeName: String = "NAME_ASC",
    val showLocalSection: Boolean = true,
    val showToolsSection: Boolean = true
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val APK_VERIFY = booleanPreferencesKey("apk_verify")
        val PREVENT_DELETE = booleanPreferencesKey("prevent_delete")
        val ROOT_INSTALL = booleanPreferencesKey("root_install")
        val DOUBLE_CONFIRM = booleanPreferencesKey("double_confirm")
        val SHOW_BOTTOM_BAR = booleanPreferencesKey("show_bottom_bar")
        val REMEMBER_PATHS = booleanPreferencesKey("remember_paths")
        val AUTO_OPEN_SPLIT = booleanPreferencesKey("auto_open_split")
        val LAST_LEFT_PATH = stringPreferencesKey("last_left_path")
        val LAST_RIGHT_PATH = stringPreferencesKey("last_right_path")
        val CREATE_BAK = booleanPreferencesKey("create_bak")
        val PRESERVE_TIME = booleanPreferencesKey("preserve_time")
        val STORAGE_MODE = stringPreferencesKey("storage_mode")
        val CUSTOM_DIR = stringPreferencesKey("custom_dir")
        val SAF_URI = stringPreferencesKey("saf_uri")
        val UI_SCALE = floatPreferencesKey("ui_scale")
        val HIGHLIGHT_INTENSITY = floatPreferencesKey("highlight_intensity")
        val ANIM_SMOOTHNESS = floatPreferencesKey("anim_smoothness")
        val ANIM_MODE = stringPreferencesKey("anim_mode")
        val DUAL_PANE_RATIO = floatPreferencesKey("dual_pane_ratio")
        val DUAL_PANE_ENABLED = booleanPreferencesKey("dual_pane_enabled")
        val FOLLOW_SYSTEM_THEME = booleanPreferencesKey("follow_system_theme")
        val HOME_PATH = stringPreferencesKey("home_path")
        val CUSTOM_LOCAL_PATHS = stringPreferencesKey("custom_local_paths")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val SORT_MODE_NAME = stringPreferencesKey("sort_mode_name")
        val SHOW_LOCAL_SECTION = booleanPreferencesKey("show_local_section")
        val SHOW_TOOLS_SECTION = booleanPreferencesKey("show_tools_section")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "DARK") }.getOrDefault(ThemeMode.DARK),
            language = runCatching { AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: "ENGLISH") }.getOrDefault(AppLanguage.ENGLISH),
            apkVerificationBeforeInstall = prefs[Keys.APK_VERIFY] ?: true,
            preventAccidentalDeletion = prefs[Keys.PREVENT_DELETE] ?: false,
            rootInstallEnabled = prefs[Keys.ROOT_INSTALL] ?: true,
            doubleConfirmationInstall = prefs[Keys.DOUBLE_CONFIRM] ?: true,
            showBottomQuickBar = prefs[Keys.SHOW_BOTTOM_BAR] ?: true,
            rememberLastPaths = prefs[Keys.REMEMBER_PATHS] ?: true,
            autoOpenSplitOnSelect = prefs[Keys.AUTO_OPEN_SPLIT] ?: true,
            lastLeftPath = prefs[Keys.LAST_LEFT_PATH] ?: "",
            lastRightPath = prefs[Keys.LAST_RIGHT_PATH] ?: "",
            createBakBackup = prefs[Keys.CREATE_BAK] ?: true,
            preserveFileTimestamp = prefs[Keys.PRESERVE_TIME] ?: true,
            storageAccessMode = runCatching { StorageAccessMode.valueOf(prefs[Keys.STORAGE_MODE] ?: "ALL_FILES_FIRST") }
                .getOrDefault(StorageAccessMode.ALL_FILES_FIRST),
            customWorkspaceDir = prefs[Keys.CUSTOM_DIR] ?: "",
            safTreeUri = prefs[Keys.SAF_URI] ?: "",
            uiScale = (prefs[Keys.UI_SCALE] ?: 1.0f).coerceIn(0.85f, 1.2f),
            highlightIntensity = (prefs[Keys.HIGHLIGHT_INTENSITY] ?: 0.78f).coerceIn(0.2f, 1.0f),
            animationSmoothness = (prefs[Keys.ANIM_SMOOTHNESS] ?: 1.0f).coerceIn(0.5f, 1.5f),
            animationMode = runCatching { AnimationMode.valueOf(prefs[Keys.ANIM_MODE] ?: "FULL") }.getOrDefault(AnimationMode.FULL),
            dualPaneSplitRatio = (prefs[Keys.DUAL_PANE_RATIO] ?: 0.5f).coerceIn(0.35f, 0.65f),
            dualPaneEnabled = prefs[Keys.DUAL_PANE_ENABLED] ?: true,
            followSystemTheme = prefs[Keys.FOLLOW_SYSTEM_THEME] ?: false,
            homePath = prefs[Keys.HOME_PATH] ?: "",
            customLocalPaths = prefs[Keys.CUSTOM_LOCAL_PATHS] ?: "",
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: true,
            sortModeName = prefs[Keys.SORT_MODE_NAME] ?: "NAME_ASC",
            showLocalSection = prefs[Keys.SHOW_LOCAL_SECTION] ?: true,
            showToolsSection = prefs[Keys.SHOW_TOOLS_SECTION] ?: true
        )
    }

    suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        context.dataStore.edit { prefs ->
            val current = AppPreferences(
                themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "DARK") }.getOrDefault(ThemeMode.DARK),
                language = runCatching { AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: "ENGLISH") }.getOrDefault(AppLanguage.ENGLISH),
                apkVerificationBeforeInstall = prefs[Keys.APK_VERIFY] ?: true,
                preventAccidentalDeletion = prefs[Keys.PREVENT_DELETE] ?: false,
                rootInstallEnabled = prefs[Keys.ROOT_INSTALL] ?: true,
                doubleConfirmationInstall = prefs[Keys.DOUBLE_CONFIRM] ?: true,
                showBottomQuickBar = prefs[Keys.SHOW_BOTTOM_BAR] ?: true,
                rememberLastPaths = prefs[Keys.REMEMBER_PATHS] ?: true,
                autoOpenSplitOnSelect = prefs[Keys.AUTO_OPEN_SPLIT] ?: true,
                lastLeftPath = prefs[Keys.LAST_LEFT_PATH] ?: "",
                lastRightPath = prefs[Keys.LAST_RIGHT_PATH] ?: "",
                createBakBackup = prefs[Keys.CREATE_BAK] ?: true,
                preserveFileTimestamp = prefs[Keys.PRESERVE_TIME] ?: true,
                storageAccessMode = runCatching { StorageAccessMode.valueOf(prefs[Keys.STORAGE_MODE] ?: "ALL_FILES_FIRST") }
                    .getOrDefault(StorageAccessMode.ALL_FILES_FIRST),
                customWorkspaceDir = prefs[Keys.CUSTOM_DIR] ?: "",
                safTreeUri = prefs[Keys.SAF_URI] ?: "",
                uiScale = (prefs[Keys.UI_SCALE] ?: 1.0f).coerceIn(0.85f, 1.2f),
                highlightIntensity = (prefs[Keys.HIGHLIGHT_INTENSITY] ?: 0.78f).coerceIn(0.2f, 1.0f),
                animationSmoothness = (prefs[Keys.ANIM_SMOOTHNESS] ?: 1.0f).coerceIn(0.5f, 1.5f),
                animationMode = runCatching { AnimationMode.valueOf(prefs[Keys.ANIM_MODE] ?: "FULL") }.getOrDefault(AnimationMode.FULL),
                dualPaneSplitRatio = (prefs[Keys.DUAL_PANE_RATIO] ?: 0.5f).coerceIn(0.35f, 0.65f),
                dualPaneEnabled = prefs[Keys.DUAL_PANE_ENABLED] ?: true,
                followSystemTheme = prefs[Keys.FOLLOW_SYSTEM_THEME] ?: false,
                homePath = prefs[Keys.HOME_PATH] ?: "",
                customLocalPaths = prefs[Keys.CUSTOM_LOCAL_PATHS] ?: "",
                showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: true,
                sortModeName = prefs[Keys.SORT_MODE_NAME] ?: "NAME_ASC",
                showLocalSection = prefs[Keys.SHOW_LOCAL_SECTION] ?: true,
                showToolsSection = prefs[Keys.SHOW_TOOLS_SECTION] ?: true
            )
            val next = transform(current)
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.LANGUAGE] = next.language.name
            prefs[Keys.APK_VERIFY] = next.apkVerificationBeforeInstall
            prefs[Keys.PREVENT_DELETE] = next.preventAccidentalDeletion
            prefs[Keys.ROOT_INSTALL] = next.rootInstallEnabled
            prefs[Keys.DOUBLE_CONFIRM] = next.doubleConfirmationInstall
            prefs[Keys.SHOW_BOTTOM_BAR] = next.showBottomQuickBar
            prefs[Keys.REMEMBER_PATHS] = next.rememberLastPaths
            prefs[Keys.AUTO_OPEN_SPLIT] = next.autoOpenSplitOnSelect
            prefs[Keys.LAST_LEFT_PATH] = next.lastLeftPath
            prefs[Keys.LAST_RIGHT_PATH] = next.lastRightPath
            prefs[Keys.CREATE_BAK] = next.createBakBackup
            prefs[Keys.PRESERVE_TIME] = next.preserveFileTimestamp
            prefs[Keys.STORAGE_MODE] = next.storageAccessMode.name
            prefs[Keys.CUSTOM_DIR] = next.customWorkspaceDir
            prefs[Keys.SAF_URI] = next.safTreeUri
            prefs[Keys.UI_SCALE] = next.uiScale
            prefs[Keys.HIGHLIGHT_INTENSITY] = next.highlightIntensity
            prefs[Keys.ANIM_SMOOTHNESS] = next.animationSmoothness
            prefs[Keys.ANIM_MODE] = next.animationMode.name
            prefs[Keys.DUAL_PANE_RATIO] = next.dualPaneSplitRatio
            prefs[Keys.DUAL_PANE_ENABLED] = next.dualPaneEnabled
            prefs[Keys.FOLLOW_SYSTEM_THEME] = next.followSystemTheme
            prefs[Keys.HOME_PATH] = next.homePath
            prefs[Keys.CUSTOM_LOCAL_PATHS] = next.customLocalPaths
            prefs[Keys.SHOW_HIDDEN_FILES] = next.showHiddenFiles
            prefs[Keys.SORT_MODE_NAME] = next.sortModeName
            prefs[Keys.SHOW_LOCAL_SECTION] = next.showLocalSection
            prefs[Keys.SHOW_TOOLS_SECTION] = next.showToolsSection
            saveBootCache(context, next.themeMode, next.language)
        }
    }

    companion object {
        private const val BOOT_PREFS_NAME = "tk_boot_prefs"
        private const val BOOT_KEY_THEME = "theme_mode"
        private const val BOOT_KEY_LANG = "language"

        fun readBootThemeMode(context: Context): ThemeMode {
            val sp = context.getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE)
            val raw = sp.getString(BOOT_KEY_THEME, ThemeMode.DARK.name) ?: ThemeMode.DARK.name
            return runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
        }

        fun readBootLanguage(context: Context): AppLanguage {
            val sp = context.getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE)
            val raw = sp.getString(BOOT_KEY_LANG, AppLanguage.ENGLISH.name) ?: AppLanguage.ENGLISH.name
            return runCatching { AppLanguage.valueOf(raw) }.getOrDefault(AppLanguage.ENGLISH)
        }

        fun readInitialPrefs(context: Context): AppPreferences {
            return AppPreferences(
                themeMode = readBootThemeMode(context),
                language = readBootLanguage(context)
            )
        }

        fun saveBootCache(context: Context, themeMode: ThemeMode, language: AppLanguage? = null) {
            val editor = context.getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE).edit()
            editor.putString(BOOT_KEY_THEME, themeMode.name)
            if (language != null) {
                editor.putString(BOOT_KEY_LANG, language.name)
            }
            editor.apply()
        }
    }
}
