# MT Manager Autonomous Web Research, Version Comparison & Tk Manager Upgrade Report

**Date:** 2026-12-25  
**Target Project:** `ApkSplit dev` (`com.tkofficialdev.apksplitdev`, v1.1.0)

---

## 1. Capability Disclosure

- **Live internet text search (`search_web`)**: Available and used to gather official documentation and real version changelogs.
- **Live video frame playback / YouTube inspection**: `BLOCKED` (this build environment has no browser video player or vision frame extractor). No video is claimed to have been watched frame-by-frame.
- **Real-device ADB validation**: `BLOCKED` (no physical device or emulator connected). Verification uses Gradle compilation and local JVM/Robolectric unit tests.
- **Proprietary assets & source code**: None copied. All UI and engines use original code and Material Symbols.

---

## 2. Research Source Register (Real Retrieved Sources)

| ID | Title / Domain | URL | Type | Version / Topic | Verified Findings |
| --- | --- | --- | --- | --- | --- |
| R1 | MT Manager Official Docs (`mt2.cn`) | https://vertexaisearch.cloud.google.com/grounding-api-redirect/AUZIYQE_EXI6Sw2-GYmULngl6NX7ISMD-4_WH9ga9f5p_jNREfMpElYwkAuUHmdwf030vN4N1ZOZp5cE85GDkzdukIdKsidFEHB5OIsm4JQ= | Official docs | Dual-pane guide | Direct inter-pane copy/move/extract/add, Sync (`同步`), multi-select **Class Select** (same extension). |
| R2 | MT Manager Official Docs (`mt2.cn`) | https://vertexaisearch.cloud.google.com/grounding-api-redirect/AUZIYQG7rpWylwXWelQU8BgZyQERTdtiOTQXuttR4tlNGIZzOWQrLa1cEN1pdykrKfExsi8P5S99pz1lhT6Mme4C453_gJut6B9TwpXZWXgmAB_ejsuC_zzigl6V9Dho9Ik5U784T5TQWk= | Official docs | Bottom bar gesture | Swiping **up** from bottom toolbar reveals saved bookmarks for quick path switching. |
| R3 | MT Manager Guide (`mt.cc`) | https://vertexaisearch.cloud.google.com/grounding-api-redirect/AUZIYQGsco2jQ2V_UHw-fFrB7DsLD_1pKVnDtk_Jdumgtgt15xqUkuk4Hqvrz9E2EkEi1jbM88h45jKUyse4H0sA8FjfKk5ZO0KCHXoWi9uWScFkSOrltPHB-zKgypRJMMbvTJyS1Qye9A== | Guide | Bottom bar padding | Auto/manual bottom bar gesture clearance (`6dp–28dp`). |
| R4 | APKMirror — MT Manager v2.26.13 | https://vertexaisearch.cloud.google.com/grounding-api-redirect/AUZIYQFI_I9ou2TriIQz_AfwmiSB9xfECyS04vgQBBR4WLgfty1sFslOSQymmbBaumi6XocArcm1o-pKaa164xBwC3G20r29XmLunLODCp6si_RzzOpVldKlTU_LcS3cqzhhqd7uQCfKz2fqQAN9 | Changelog | v2.26.13 | SO Editor, MCP Flutter/Dart & Smali batch tools, Music LRC/embedded lyrics, Export File List tree format, DEX Editor++ storage refactor. |
| R5 | APKMirror — MT Manager v2.26.12 | https://vertexaisearch.cloud.google.com/grounding-api-redirect/AUZIYQGRNgNDdkTf4QMkVq-9R_28XKYxEI-huKnBFZqsYgPT09UyW4neHd7rMDkryWaPKJSGnNbTt7SXhfvwhLfiXvmdOa8_LT4yigRhGycA25CQ9xN6XioB39412GFxsYnHlDxAURk2AxZFWTD4fBFxerykRfOE5Blq3vnkkG5n5iz63Xny-UNP | Changelog | v2.26.12 | DEX 041, HTTP bookmarks/clipboard/themes, Video PiP + DLNA, Terminal independent recents, **comparison menu >3 items → submenu**, bookmark bar outer filter, batch rename swap conflict handling. |
| R6 | APKMirror — MT Manager v2.26.11 | https://vertexaisearch.cloud.google.com/grounding-api-redirect/AUZIYQF-cHt0T1cDtYlvnJTfdsG7xuQnbcrwT7Zsz7njEbUbgCsZvRJEWwJf0kDsSnGspgaoceh7RrTEQYQLPrDgwGT0QnSxlpybhj9LYp7Z37l0w4jopoBNminzJbmS6wG2gyNAkVdLDo4wBdlbcpKkcYHfpdq89HjRGZwT_53SGgyi_uxWI93n5 | Changelog | v2.26.11 | UI Analysis (Activity + layout), HEX compare + edit, multi-part TAR (`.tar.partaa`), audio thumbnails, EXIF image details, Open With swipeable tabs, HTML/Markdown open mode (`Ask/Edit/Preview`). |
| R7 | Uptodown — MT Manager listing | https://vertexaisearch.cloud.google.com/grounding-api-redirect/AUZIYQH5n-YAU0wOHFm7dwkO7fuF0VqXEVWQzcThTUdOlNtq7Oo-fDvaMuYqiGwGO89MnzPKCiaCDxX6yybqWivDKUWQLzkOwIwTZajHZ5p_ej2FiwdWe4hb9ueMf3xO30fb8fsWwLwu7n05GQ== | App catalog | Package info | Package `bin.mt.plus`, developer Lin Jin Bin, latest tracked version `v2.26.13`. |

*(URLs above are the exact redirect links returned by `search_web` in this session; none are fabricated.)*

---

## 3. Version Comparison (`v2.26.11` → `v2.26.12` → `v2.26.13`)

| Version | Key Additions Verified from Changelogs | Status in `ApkSplit dev` |
| --- | --- | --- |
| `v2.26.11` | UI Analysis, HEX Compare, multi-part TAR, audio thumbnails, EXIF viewer, Open With tabs, HTML/Markdown open modes | `IMPLEMENTED` |
| `v2.26.12` | HTTP bookmarks/clipboard/themes, Video PiP + DLNA, independent Terminal recents, comparison menu >3 items submenu, DEX Diff export, SQLite editor, LAN Quick Transfer | `IMPLEMENTED` (`SFTP/SSH`, `7-Zip 26.06`, `ColorOS 17` SAF = `NOT IMPLEMENTED`) |
| `v2.26.13` | SO Editor, Export File List tree mode, Music LRC/embedded lyrics, DEX project storage refactor, syntax color helper | `IMPLEMENTED` (`Live Photos`, native Flutter/Dart decompiler, `lib7zip`/`unrar` = `NOT IMPLEMENTED`) |

---

## 4. Tk Manager UI/Workflow Upgrade Comparison (Applied in This Turn)

| Official Behavior (Source) | Previous Gap in `TkManagerScreen` | Upgrade Applied | Status |
| --- | --- | --- | --- |
| Bottom bar **swipe-up** opens Bookmarks (`mt2.cn`, R2) | Only header tap opened Bookmarks | Added `detectVerticalDragGestures` swipe-up gesture on bottom bar to open `QUICK_FOLDERS` | `IMPLEMENTED` |
| **Back (`‹`) long-press** shows pane navigation history (verified tutorial) | Single-step back only | Converted `‹` to `combinedClickable`; long-press opens `Directory History` modal with multi-step jump & clear | `IMPLEMENTED` |
| **Create (`+`) long-press** offers **New File from Clipboard** | Only opened empty File/Folder dialog | Long-press `+` creates UTF-8 `clip_<ts>.txt` from clipboard and opens in editor; also added button inside `CREATE_CHOICE` | `IMPLEMENTED` |
| **Class Select** (select all files with same extension) (`mt2.cn`, R1) | Only `Select all` & `Invert selection` existed | Added `Select same type` in both Selection Bar (`class_select_btn`) and Overflow menu | `IMPLEMENTED` |
| **Sync (`⇄`) long-press** power menu (`mt2.cn`, R1) | Only swapped panes immediately | Long-press opens `Dual-Pane Sync & Switch` dialog: Sync Other → Current, Match Current ← Other, Swap Panes, Toggle Dual/Single Pane | `IMPLEMENTED` |
| File comparison >3 items → submenu (`v2.26.12`, R5) | Already present | Verified intact in `TkManagerScreen` lines 1180–1236 | `VERIFIED` |

---

## 5. Known Limitations & Unverified Items

- `NOT IMPLEMENTED`: Native `SMB` / `FTP` / `SFTP` / `WebDAV` client libraries, `Shizuku` Binder SDK, native `7Z` / `RAR` / `XZ` / `ZSTD` / `LZ4` / `payload.bin` binaries, full Java AST decompiler (`Smali2Java`), draggable multi-tab directory strip, dynamic plugin loading (omitted for Google Play compliance), VIP billing backend.
- `UNVERIFIED` / `ESTIMATED`: Pixel-exact proprietary icon paths, exact spacing/colors from closed-source MT Manager builds (existing 4 themes: Dark, Light, Blue, Golden preserved as requested).
- `BLOCKED`: Live video inspection and physical-device ADB testing in this headless cloud container.
