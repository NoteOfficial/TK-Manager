# ApkSplit dev — Architecture, Implementation Audit & Delivery Report

**Package ID:** `com.tkofficialdev.apksplitdev`  
**Namespace:** `com.example`  
**Version:** `1.1.0` (`versionCode = 110`)  
**Build Tooling:** Android Gradle Plugin `9.1.1`, Kotlin `2.4.21`, Jetpack Compose BOM `2024.09.00`, `minSdk = 24`, `targetSdk = 37`, `compileSdk = 37`

---

## 1. Reference Inspection & Transparency Note

No proprietary MT Manager APK binary, screen recording, or licensed icon pack was supplied in this build workspace. Therefore:

- All UI dimensions (`48–56dp` top bar, `48dp` minimum touch targets, compact file rows, `RoundedCornerShape(4.dp)` surfaces, and 4 theme schemes: Dark, Light, Blue, Golden) are explicitly documented as **implementation decisions**, not claims of verified pixel-for-pixel measurements from proprietary binaries.
- All code and icons use original implementation and Material Symbols (`material-icons-extended`). No proprietary source code, trademarks, or copyrighted assets were copied.
- The codebase combines **Kotlin** (Jetpack Compose UI, ViewModels, Room entities, preferences, security helpers, services) with pre-existing **Java** binary/file engines in `app/src/main/java/com/example/core/`. These existing Java engines are preserved because they implement working, tested binary parsers and signers.
- **No physical Android device or ADB emulator is available in this cloud build environment.** Verification is performed via Gradle compilation (`compile_applet`) and local JVM/Robolectric unit tests (`:app:testDebugUnitTest`). Real-device validation on target Android versions remains required after exporting the project.

---

## 2. Active Dependency Inventory (`gradle/libs.versions.toml` & `app/build.gradle.kts`)

| Dependency | Version | Purpose |
| --- | --- | --- |
| `androidx.core:core-ktx` | `1.18.0` | Android core extensions |
| `androidx.activity:activity-compose` | `1.10.1` | Edge-to-edge Activity & Compose host |
| `androidx.compose:compose-bom` | `2024.09.00` | Material 3, UI, Graphics, Extended Icons |
| `androidx.lifecycle:*` | `2.8.7` | ViewModel & lifecycle-aware Compose state |
| `androidx.datastore:datastore-preferences` | `1.1.7` | App preferences & theme persistence |
| `androidx.documentfile:documentfile` | `1.0.1` | SAF tree/document operations |
| `androidx.room:room-runtime` / `room-ktx` / `room-compiler` | `2.7.0` | Bookmarks, history, and workspace metadata |
| `org.jetbrains.kotlinx:kotlinx-coroutines-*` | `1.10.2` | Background IO & structured concurrency |
| `com.android.tools.smali:smali-dexlib2` | `3.0.9` | Real DEX reading/writing |
| `com.android.tools.smali:smali` | `3.0.9` | Real Smali assembler |
| `com.android.tools.smali:smali-baksmali` | `3.0.9` | Real DEX disassembler |
| `com.android.tools.build:apksig` | `9.1.1` | Real APK v1/v2/v3 signing & verification |
| `org.apache.commons:commons-compress` | `1.27.1` | `7Z`, `TAR.*`, `GZ`, `BZ2`, `XZ`, `LZ4`, `CPIO` archives |
| `org.tukaani:xz` | `1.10` | Pure-Java `XZ` / `LZMA2` stream codec |
| `com.github.mwiede:jsch` | `0.2.21` | `SFTP` & `SSH` command execution |
| `dev.rikka.shizuku:api` & `provider` | `13.1.5` | Official Shizuku Binder API & Provider |
| `com.github.junrar:junrar` | `7.5.5` | Pure-Java `RAR4` list & extract (with optional password) |
| `io.airlift:aircompressor` | `0.27` | Pure-Java `ZSTD` stream decompression (`zst`, `tar.zst`, `tzst`) |
| `com.hierynomus:smbj` | `0.13.0` | `SMB` (`CIFS` / NAS) browse, upload, download, delete |
| `junit:junit` | `4.13.2` | JVM unit testing |
| `org.robolectric:robolectric` | `4.16.1` | Local Android framework unit testing |
| `kotlinx-coroutines-test` | `1.10.2` | Coroutine unit testing |

*(Note: `compileOptions` in `app/build.gradle.kts` currently sets `JavaVersion.VERSION_11` for bytecode compatibility with AGP/AndroidIDE; JDK 17+ can build the project cleanly.)*

---

## 3. Permissions Inventory (`app/src/main/AndroidManifest.xml`)

- `MANAGE_EXTERNAL_STORAGE` — Full file manager access on Android 11+ (user-granted via system settings).
- `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) — Legacy storage support on Android 7–12.
- `REQUEST_INSTALL_PACKAGES` — Installing rebuilt/signed APKs via Android PackageInstaller.
- `QUERY_ALL_PACKAGES` — Listing installed apps and split APKs for anti-split merging and inspection.
- `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` — Local HTTP remote management, LAN quick transfer, and DLNA discovery.
- `POST_NOTIFICATIONS` — Progress and task completion notifications on Android 13+.
- Security posture: `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`, `FileProvider` (`exported="false"`).

---

## 4. Module Status Matrix (38 Master Prompt Modules)

### Implemented (Real Engines + UI)
| Module | Primary Implementation Files | Status |
| --- | --- | --- |
| Main / Dual Pane / Single Pane File Manager | `TkManagerScreen.kt`, `MainViewModel.kt`, `WorkspaceStorageEngine.java` | Implemented |
| File Navigation & Breadcrumbs | `TkManagerScreen.kt` (history stacks, clickable breadcrumbs, direct path GO) | Implemented |
| File Operations (Copy/Move/Delete/Rename/New/Props/Recycle Bin/Permissions) | `WorkspaceStorageEngine.java`, `FileAttributesEngine.java`, `TkBlueprintUpgradesModal.kt` | Implemented |
| Batch Rename | `BatchRenameEngine.java`, `BatchRenameModal.kt` | Implemented |
| Search Engine (Filename & Text content) | `FileSearchEngine.java`, `TkManagerScreen.kt` | Implemented |
| Bookmark Manager (with search) | `WorkspaceEntities.kt`, `TkManagerScreen.kt` | Implemented |
| Folder Compare & Sync | `TkBlueprintUpgradesModal.kt` (`TkFolderCompareModal`) | Implemented |
| Archive Manager (ZIP, TAR/multi-part TAR, Integrity Test, Entry Rename/Delete/Extract) | `ZipArchiveEngine.java`, `TarArchiveEngine.java`, `TkBlueprintUpgradesModal.kt` | Implemented & Unit-Tested |
| APK Browser & Virtual Entry Flow | `TkEngineController.kt`, `VirtualApkAndEditorsModals.kt`, `TkManagerScreen.kt` | Implemented |
| APK Editor & Function Suite (Clone, Kill Sig, AntiSplit, Sign v1/v2/v3) | `ApkFunctionSuiteEngine.java`, `ApkSplitMerger.java`, `ApkSignerEngine.java`, `AtomicBuildPipeline.java` | Implemented & Unit-Tested |
| AndroidManifest & Binary AXML Editor | `AxmlParser.java`, `AxmlEditorEngine.java`, `BinaryAxmlSanitizer.java` | Implemented & Unit-Tested |
| DEX Browser, Smali Editor, DEX Diff & Project Storage | `DexInspector.java`, `SmaliDexEngine.java`, `DexDiffEngine.java`, `DexProjectStorage.java`, `DexEditorMtDialogs.kt` | Implemented & Unit-Tested |
| ARSC Resource Parser, Merger & Editor | `ArscParser.java`, `ArscMerger.java`, `ArscEditorEngine.java`, `ArscHtmlBulkOverlays.kt` | Implemented & Unit-Tested |
| Text / Code Editor (Multi-buffer, Syntax Highlight, Find/Replace, Auto-Indent, Jump-to-Line, Unicode/বাংলা) | `MtTextEditorOverlay.kt`, `MtTextEditorChrome.kt`, `CodeFormatEngine.java` | Implemented |
| HEX Editor & HEX Comparator | `HexCompareEngine.java`, `HexCompareModal.kt` | Implemented |
| Font Preview Viewer (`.ttf`/`.otf`, English + বাংলা) | `TkBlueprintUpgradesModal.kt` (`TkFontPreviewModal`) | Implemented |
| Image Viewer (metadata/EXIF) | `ImageViewerModal.kt` | Implemented |
| Audio Player (thumbnail/lyrics/playlist) | `MusicPlayerModal.kt` | Implemented |
| Video Player (PiP, orientation lock, DLNA helper) | `VideoPlayerActivity.kt`, `DlnaCastEngine.java` | Implemented |
| SQLite Database Editor | `SqliteEditorEngine.java`, `SqliteEditorModal.kt` | Implemented |
| SO Native Binary Inspector / Editor | `SoEditorEngine.java`, `SoEditorModal.kt` | Implemented |
| Root Helper & Terminal Emulator | `RootAndInstallerEngine.java`, `TerminalSessionEngine.java`, `TerminalActivity.kt` | Implemented |
| HTTP Remote Management & LAN Quick Transfer | `LanWebServerEngine.java`, `LanQuickTransferEngine.java`, `LanToolsBodies.kt` | Implemented & Unit-Tested |
| Storage Analyzer & Export File List | `StorageAnalyzerEngine.java`, `FileListExportEngine.java`, `FileListExportModal.kt` | Implemented |
| UI Analysis / Activity Logger | `UiAnalysisEngine.kt`, `ActivityRecordTracker.kt` | Implemented |
| Settings & Appearance (4 Themes, Density, Editor prefs) | `AppPreferences.kt`, `PreferencesModal.kt`, `Theme.kt` | Implemented |

| Multi-Tab Directory Strip (per pane) | `TkManagerScreen.kt` | Implemented |
| Multi-Format Archive Engine (`7Z`, `RAR4`, `TAR.*`, `GZ`, `BZ2`, `XZ`, `ZSTD`, `LZ4`, `CPIO`) | `ExtraArchiveEngine.kt`, `TkManagerScreen.kt` | Implemented & Unit-Tested |
| Network Storage (`SFTP / SSH`, `WebDAV`, `FTP`, `SMB / CIFS`) | `NetworkStorageEngine.kt`, `NetworkStorageModal.kt` | Implemented & Parser-Tested |
| Android OTA `payload.bin` Protobuf Parser & Partition Extractor (`REPLACE`, `REPLACE_BZ`, `REPLACE_XZ`, `ZERO`, `ZSTD`) | `PayloadBinInspector.kt`, `TkManagerScreen.kt` | Implemented & Unit-Tested |
| Enhanced Smali → Java Decompiler (imports, `invoke+move-result` folding, arithmetic, arrays, `.catch`) | `SmaliToJavaDecompiler.kt`, `VirtualApkAndEditorsModals.kt` | Implemented & Unit-Tested |
| Security Hardening (`AndroidKeyStore` AES-256-GCM vault, SSH TOFU pinning, HTTPS WebDAV + XXE guard, FTP CRLF guard, PBKDF2 App PIN Lock, `FLAG_SECURE`) | `SecureVaultCrypto.kt`, `AppLockGuard.kt`, `NetworkStorageEngine.kt`, `PreferencesModal.kt`, `MainActivity.kt` | Implemented & Unit-Tested |
| Live Photos / Motion Photo MP4 Playback | `ImageViewerModal.kt` | Implemented |
| Shizuku Binder Integration (`13.1.5`) + Pull-to-Active-Pane | `ShizukuEngine.kt`, `ShizukuManagerModal.kt`, `AndroidManifest.xml` | Implemented & Parser-Tested |

### Remaining External / Policy-Excluded Items (Honest Disclosure)
1. **RAR5 / Native `unrar`:** `junrar:7.5.5` handles `RAR4` listing/extraction (with optional password); `RAR5` magic bytes are detected upfront with a clear message (requires native `unrar`).
2. **Full Jadx/CFR-grade Java AST Decompiler:** `SmaliToJavaDecompiler` folds `invoke+move-result`, generates imports, and translates arithmetic/array/cast/catch opcodes; full CFG loop-reconstruction AST decompilation requires bundling Jadx/CFR.
3. **Incremental OTA Delta Ops (`BSDIFF`/`SOURCE_COPY`):** Full-OTA `payload.bin` partitions extract cleanly; differential/incremental ops are detected and skipped safely.
4. **Dynamic Plugin Center (`.dex`/`.jar`/`.so` loading):** Intentionally omitted due to strict platform/Google Play Dynamic Code Loading policy.
5. **Account / VIP Billing Server:** No fake VIP status or mock subscription bypass is implemented.
6. **Real-Device Instrumented Validation:** Cannot be executed in this headless cloud container (no emulator/ADB). Shizuku Binder handshake, Keystore hardware enrollment, and live SMB/SFTP/WebDAV/FTP flows must be verified on a physical phone.

---

## 5. Build Instructions

```bash
# Requires JDK 17+ and Android SDK matching compileSdk 37
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

### AndroidIDE Notes
- Ensure JDK 17 is selected in AndroidIDE build preferences.
- Keep `signingConfigs` untouched when building inside AI Studio; configure your own upload keystore via environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) for external release builds.

---

## 6. Automated JVM / Robolectric Test Report

Executed via `./gradlew :app:testDebugUnitTest --console=plain`:

| Test Suite | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| `com.example.CoreEnginesUnitTest` | 16 | 0 | 0 | 0 |
| `com.example.ExampleRobolectricTest` | 1 | 0 | 0 | 0 |
| `com.example.ExampleUnitTest` | 1 | 0 | 0 | 0 |
| `com.example.MenusAndSearchEnginesTest` | 3 | 0 | 0 | 0 |
| `com.example.NewEnginesUnitTest` | 9 | 0 | 0 | 0 |
| `com.example.ProfileIdentityAndSafetyTest` | 3 | 0 | 0 | 0 |
| `com.example.TkTurboEngineTest` | 4 | 0 | 0 | 0 |
| **TOTAL** | **37** | **0** | **0** | **0** |

Newly added tests in `NewEnginesUnitTest`:
- `7z create list and extract round trip works cleanly`
- `gzip bzip2 and xz streams decompress cleanly`
- `smali to java decompiler parses class fields methods and opcodes`
- `smali decompiler handles imports arithmetic arrays and catch directives`
- `network storage parsers handle webdav xml ftp pasv and ftp list lines`
- `shizuku protected directory parser sorts directories before files`
- `payload bin inspector parses real AOSP protobuf and extracts REPLACE BZ2 and ZERO partitions`
- `lz4 stream decompresses and rar magic detection distinguishes RAR4 vs RAR5`
- `security guards enforce PBKDF2 pin verification https webdav and ftp crlf rejection`

---

## 7. Troubleshooting

- **Missing `MANAGE_EXTERNAL_STORAGE` on Android 11+:** Grant *All Files Access* from system settings when prompted so dual-pane browsing outside app-scoped folders works.
- **APK installation blocked:** Allow *Install unknown apps* for `ApkSplit dev` in Android settings before installing signed outputs.
- **Corrupt / invalid XML or DEX errors:** Always keep backup enabled (`.bak`) and run *Test Archive* from the overflow menu when inside an open APK/ZIP archive.
- **LAN HTTP / Quick Transfer unavailable:** Ensure both devices share the same Wi-Fi network and explicitly start the service inside the app (disabled by default for security).
