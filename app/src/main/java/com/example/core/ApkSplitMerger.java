package com.example.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Pure Java AntiSplit / Split APK (.apks, .xapk, .apkm, installed split packages) merger engine.
 *
 * Core guarantees:
 * - Chunk-level binary AndroidManifest.xml sanitization via BinaryAxmlSanitizer
 *   (preserves all non-split attributes, resource IDs, styles, and typed values).
 * - Same-package resources.arsc config-chunk merging via ArscMerger.
 * - Zero size bloat: only resources.arsc (4-byte aligned for Android 11-16) and already-compressed
 *   STORED media keep STORED; .so libs (when extractNativeLibs is stripped), DEX, XML, fonts,
 *   and assets are DEFLATED cleanly using streaming I/O.
 * - Removes split XML descriptors (e.g. res/xml/splits0.xml) referenced by Play metadata.
 * - Real apksig signing & verification with live AntiSplit-style console streaming.
 */
public final class ApkSplitMerger {

    public interface ConsoleListener {
        void onLog(String line, float progress);
    }

    public static final class SplitItem {
        public final String id;
        public final String displayName;
        public final String entryOrFilePath;
        public final boolean insideArchive;
        public final String archiveContainerPath;
        public final long sizeBytes;
        public final long compressedSizeBytes;
        public final String category; // BASE, ABI, DENSITY, LANG, FEATURE
        public final String packageName;
        public final String splitName;
        public final boolean isBase;
        public final boolean selectedByDefault;

        public SplitItem(
                String id,
                String displayName,
                String entryOrFilePath,
                boolean insideArchive,
                String archiveContainerPath,
                long sizeBytes,
                String category,
                String packageName,
                String splitName,
                boolean isBase,
                boolean selectedByDefault
        ) {
            this(id, displayName, entryOrFilePath, insideArchive, archiveContainerPath,
                    sizeBytes, sizeBytes, category, packageName, splitName, isBase, selectedByDefault);
        }

        public SplitItem(
                String id,
                String displayName,
                String entryOrFilePath,
                boolean insideArchive,
                String archiveContainerPath,
                long sizeBytes,
                long compressedSizeBytes,
                String category,
                String packageName,
                String splitName,
                boolean isBase,
                boolean selectedByDefault
        ) {
            this.id = id;
            this.displayName = displayName;
            this.entryOrFilePath = entryOrFilePath;
            this.insideArchive = insideArchive;
            this.archiveContainerPath = archiveContainerPath;
            this.sizeBytes = sizeBytes;
            this.compressedSizeBytes = compressedSizeBytes;
            this.category = category;
            this.packageName = packageName;
            this.splitName = splitName;
            this.isBase = isBase;
            this.selectedByDefault = selectedByDefault;
        }
    }

    public static final class BundleAnalysis {
        public final boolean valid;
        public final String errorMessage;
        public final String sourceDescription;
        public final String detectedPackage;
        public final String detectedVersion;
        public final List<SplitItem> splits;

        public BundleAnalysis(
                boolean valid,
                String errorMessage,
                String sourceDescription,
                String detectedPackage,
                String detectedVersion,
                List<SplitItem> splits
        ) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.sourceDescription = sourceDescription;
            this.detectedPackage = detectedPackage;
            this.detectedVersion = detectedVersion;
            this.splits = splits;
        }
    }

    public static final class MergeResult {
        public final boolean success;
        public final String outputApkPath;
        public final int mergedSplitCount;
        public final int mergedEntryCount;
        public final int totalDexCount;
        public final long outputSizeBytes;
        public final boolean signed;
        public final String schemeUsed;
        public final int cleanedManifestTags;
        public final long elapsedMs;
        public final List<String> consoleLogs;
        public final String message;

        public MergeResult(
                boolean success,
                String outputApkPath,
                int mergedSplitCount,
                int mergedEntryCount,
                int totalDexCount,
                long outputSizeBytes,
                boolean signed,
                String schemeUsed,
                int cleanedManifestTags,
                long elapsedMs,
                List<String> consoleLogs,
                String message
        ) {
            this.success = success;
            this.outputApkPath = outputApkPath;
            this.mergedSplitCount = mergedSplitCount;
            this.mergedEntryCount = mergedEntryCount;
            this.totalDexCount = totalDexCount;
            this.outputSizeBytes = outputSizeBytes;
            this.signed = signed;
            this.schemeUsed = schemeUsed;
            this.cleanedManifestTags = cleanedManifestTags;
            this.elapsedMs = elapsedMs;
            this.consoleLogs = consoleLogs;
            this.message = message;
        }
    }

    private static final String[] ALREADY_COMPRESSED_EXTS = new String[]{
            ".png", ".jpg", ".jpeg", ".webp", ".gif",
            ".mp3", ".mp4", ".m4a", ".ogg", ".wav", ".flac", ".mkv", ".avi", ".webm",
            ".zip", ".gz", ".br", ".xz", ".7z", ".woff2"
    };

    private static final int ZIP_ALIGN_EXTRA_ID = 0xD935;

    private ApkSplitMerger() {}

    public static BundleAnalysis analyzeInputs(List<String> paths, String tempDirPath) {
        if (paths == null || paths.isEmpty()) {
            return new BundleAnalysis(false, "No APK or split bundle selected", "", "", "", new ArrayList<>());
        }
        List<SplitItem> splits = new ArrayList<>();
        String detectedPkg = "";
        String detectedVer = "";
        String desc = paths.size() == 1 ? new File(paths.get(0)).getName() : paths.size() + " files";

        File tempDir = new File(tempDirPath);
        if (!tempDir.exists()) tempDir.mkdirs();

        try {
            for (String path : paths) {
                File f = new File(path);
                if (!f.exists()) continue;
                String lower = f.getName().toLowerCase(Locale.US);
                if (lower.endsWith(".apks") || lower.endsWith(".xapk") || lower.endsWith(".apkm") || lower.endsWith(".zip")) {
                    try (ZipFile container = new ZipFile(f)) {
                        Enumeration<? extends ZipEntry> en = container.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry e = en.nextElement();
                            if (!e.isDirectory() && e.getName().toLowerCase(Locale.US).endsWith(".apk")) {
                                AxmlParser.ParsedManifest pm = readManifestFromNestedApk(container, e, tempDir);

                                String splitName = pm != null ? pm.splitName : "";
                                String pkg = pm != null ? pm.packageName : "";
                                String ver = pm != null ? pm.versionName : "";
                                String entryLower = e.getName().toLowerCase(Locale.US);
                                boolean isBase = splitName.isEmpty()
                                        && !entryLower.contains("config.")
                                        && !entryLower.contains("split_");
                                if (entryLower.endsWith("base.apk") || entryLower.equals("base.apk")) {
                                    isBase = true;
                                }
                                if (isBase && !pkg.isEmpty()) {
                                    detectedPkg = pkg;
                                    detectedVer = ver;
                                } else if (detectedPkg.isEmpty() && !pkg.isEmpty()) {
                                    detectedPkg = pkg;
                                }
                                long rawSize = Math.max(0L, e.getSize());
                                long compSize = e.getCompressedSize() >= 0L ? e.getCompressedSize() : rawSize;
                                splits.add(new SplitItem(
                                        f.getAbsolutePath() + "::" + e.getName(),
                                        new File(e.getName()).getName(),
                                        e.getName(),
                                        true,
                                        f.getAbsolutePath(),
                                        rawSize,
                                        compSize,
                                        classifySplit(e.getName(), splitName, isBase),
                                        pkg,
                                        splitName,
                                        isBase,
                                        true
                                ));
                            }
                        }
                    }
                } else if (lower.endsWith(".apk")) {
                    AxmlParser.ParsedManifest pm = readManifestFromApk(f);
                    String splitName = pm != null ? pm.splitName : "";
                    String pkg = pm != null ? pm.packageName : "";
                    String ver = pm != null ? pm.versionName : "";
                    String nameLower = f.getName().toLowerCase(Locale.US);
                    boolean isBase = splitName.isEmpty()
                            && !nameLower.startsWith("config.")
                            && !nameLower.startsWith("split_");
                    if (nameLower.equals("base.apk")) {
                        isBase = true;
                    }
                    if (isBase && !pkg.isEmpty()) {
                        detectedPkg = pkg;
                        detectedVer = ver;
                    } else if (detectedPkg.isEmpty() && !pkg.isEmpty()) {
                        detectedPkg = pkg;
                    }
                    splits.add(new SplitItem(
                            f.getAbsolutePath(),
                            f.getName(),
                            f.getAbsolutePath(),
                            false,
                            "",
                            f.length(),
                            f.length(),
                            classifySplit(f.getName(), splitName, isBase),
                            pkg,
                            splitName,
                            isBase,
                            true
                    ));
                }
            }
            if (splits.isEmpty()) {
                return new BundleAnalysis(false, "No valid APK split entries found in selection", desc, "", "", splits);
            }
            splits.sort((a, b) -> {
                if (a.isBase != b.isBase) return a.isBase ? -1 : 1;
                return a.displayName.compareToIgnoreCase(b.displayName);
            });
            return new BundleAnalysis(true, "", desc, detectedPkg, detectedVer, splits);
        } catch (Exception e) {
            return new BundleAnalysis(false, "Bundle analysis failed: " + e.getMessage(), desc, "", "", splits);
        }
    }

    public static MergeResult mergeSplitsToApk(
            List<SplitItem> selectedSplits,
            String outputApkPath,
            String tempDirPath,
            String keystoreDirPath,
            boolean signAfterMerge,
            ZipArchiveEngine.ProgressListener listener
    ) {
        return mergeSplitsToApk(
                selectedSplits,
                outputApkPath,
                tempDirPath,
                keystoreDirPath,
                signAfterMerge,
                ApkSignerEngine.SignScheme.V1_V2_V3,
                "default",
                Deflater.DEFAULT_COMPRESSION,
                true,
                null
        );
    }

    public static MergeResult mergeSplitsToApk(
            List<SplitItem> selectedSplits,
            String outputApkPath,
            String tempDirPath,
            String keystoreDirPath,
            boolean signAfterMerge,
            ApkSignerEngine.SignScheme signScheme,
            String keyProfileId,
            int compressionLevel,
            boolean cleanSplitAttributes,
            ConsoleListener console
    ) {
        long start = System.currentTimeMillis();
        List<String> logs = new ArrayList<>();
        if (selectedSplits == null || selectedSplits.isEmpty()) {
            logLine(logs, console, "ERROR: No splits selected", 0f);
            return new MergeResult(false, "", 0, 0, 0, 0L, false, "None", 0, 0L, logs, "No splits selected");
        }
        boolean hasBase = false;
        for (SplitItem s : selectedSplits) {
            if (s.isBase) {
                hasBase = true;
                break;
            }
        }
        if (!hasBase) {
            logLine(logs, console, "ERROR: Base APK missing", 0f);
            return new MergeResult(false, "", 0, 0, 0, 0L, false, "None", 0, 0L, logs, "Base APK must be included");
        }

        int deflateLevel = (compressionLevel < 1 || compressionLevel > 9)
                ? Deflater.DEFAULT_COMPRESSION
                : compressionLevel;

        File tempDir = new File(tempDirPath, "antisplit_" + System.currentTimeMillis());
        if (!tempDir.exists() && !tempDir.mkdirs()) {
            return new MergeResult(false, "", 0, 0, 0, 0L, false, "None", 0, 0L, logs, "Failed to allocate Temp workspace");
        }

        List<File> resolvedApkFiles = new ArrayList<>();
        int cleanedAttrCount = 0;
        try {
            List<SplitItem> ordered = new ArrayList<>(selectedSplits);
            ordered.sort((a, b) -> {
                if (a.isBase != b.isBase) return a.isBase ? -1 : 1;
                return a.displayName.compareToIgnoreCase(b.displayName);
            });

            logLine(logs, console, "Searching apk files...", 0.05f);
            String containerHint = ordered.get(0).insideArchive
                    ? ordered.get(0).archiveContainerPath
                    : new File(ordered.get(0).entryOrFilePath).getParent();
            if (containerHint != null && !containerHint.isEmpty()) {
                logLine(logs, console, containerHint, 0.08f);
            }

            for (int i = 0; i < ordered.size(); i++) {
                SplitItem item = ordered.get(i);
                if (item.insideArchive) {
                    String safeSplitName = new File(item.displayName).getName().replaceAll("[^a-zA-Z0-9._-]", "_");
                    if (safeSplitName.isEmpty()) safeSplitName = "chunk.apk";
                    File extracted = new File(tempDir, "split_" + i + "_" + safeSplitName);
                    if (!extracted.getCanonicalPath().startsWith(tempDir.getCanonicalPath() + File.separator)) {
                        throw new SecurityException("Blocked unsafe split filename: " + item.displayName);
                    }
                    try (ZipFile container = new ZipFile(item.archiveContainerPath)) {
                        ZipEntry entry = container.getEntry(item.entryOrFilePath);
                        if (entry == null) {
                            throw new IOException("Missing archive split: " + item.entryOrFilePath);
                        }
                        try (InputStream is = new BufferedInputStream(container.getInputStream(entry), 65536);
                             OutputStream os = new BufferedOutputStream(new FileOutputStream(extracted), 65536)) {
                            copyStream(is, os);
                        }
                    }
                    resolvedApkFiles.add(extracted);
                    logLine(logs, console, "Extracted " + item.displayName, 0.10f + 0.18f * (i + 1f) / ordered.size());
                } else {
                    File direct = new File(item.entryOrFilePath);
                    if (!direct.exists()) {
                        throw new IOException("Missing APK split: " + item.entryOrFilePath);
                    }
                    resolvedApkFiles.add(direct);
                    logLine(logs, console, "Loaded " + item.displayName, 0.10f + 0.18f * (i + 1f) / ordered.size());
                }
            }
            logLine(logs, console, "Found modules: " + resolvedApkFiles.size(), 0.30f);

            // Step 1: Read & sanitize base AndroidManifest.xml (binary chunk-level)
            byte[] baseManifestRaw = null;
            byte[] baseArscRaw = null;
            try (ZipFile baseZip = new ZipFile(resolvedApkFiles.get(0))) {
                ZipEntry mEntry = baseZip.getEntry("AndroidManifest.xml");
                if (mEntry != null) {
                    baseManifestRaw = readEntryBytes(baseZip, mEntry);
                }
                ZipEntry aEntry = baseZip.getEntry("resources.arsc");
                if (aEntry != null) {
                    baseArscRaw = readEntryBytes(baseZip, aEntry);
                }
            }

            byte[] finalManifest = baseManifestRaw;
            boolean allowCompressNativeLibs = false;
            Set<String> splitXmlNamesToDrop = new HashSet<>();
            List<Integer> splitXmlResIds = new ArrayList<>();

            if (cleanSplitAttributes && baseManifestRaw != null) {
                logLine(logs, console, "Sanitizing manifest...", 0.34f);
                BinaryAxmlSanitizer.SanitizeResult san = BinaryAxmlSanitizer.sanitize(baseManifestRaw, true);
                finalManifest = san.axmlBytes;
                cleanedAttrCount = san.removedCount;
                allowCompressNativeLibs = san.removedExtractNativeLibs;
                splitXmlResIds.addAll(san.splitXmlResourceIds);
                for (String sLog : san.logs) {
                    logLine(logs, console, sLog, 0.38f);
                }
                // Check if manifest still explicitly keeps extractNativeLibs="false"
                if (!allowCompressNativeLibs) {
                    AxmlParser.ParsedManifest pm = AxmlParser.parse(finalManifest);
                    if (pm.valid && pm.xmlText != null && !pm.xmlText.contains("extractNativeLibs=\"false\"")) {
                        allowCompressNativeLibs = true;
                    }
                }
            }

            // Step 2: Merge split resources.arsc config chunks cleanly
            byte[] finalArsc = baseArscRaw;
            if (baseArscRaw != null && resolvedApkFiles.size() > 1) {
                List<byte[]> splitArscs = new ArrayList<>();
                for (int sIdx = 1; sIdx < resolvedApkFiles.size(); sIdx++) {
                    try (ZipFile sz = new ZipFile(resolvedApkFiles.get(sIdx))) {
                        ZipEntry sa = sz.getEntry("resources.arsc");
                        if (sa != null) {
                            splitArscs.add(readEntryBytes(sz, sa));
                        }
                    }
                }
                if (!splitArscs.isEmpty()) {
                    ArscMerger.MergeArscResult arscRes = ArscMerger.mergeSplitArsc(baseArscRaw, splitArscs);
                    finalArsc = arscRes.arscBytes;
                    if (arscRes.note != null && !arscRes.note.isEmpty()) {
                        logLine(logs, console, arscRes.note, 0.44f);
                    }
                }
            }

            // Step 3: Detect res/xml/splits*.xml paths to remove when split metadata was stripped
            if (cleanSplitAttributes && !splitXmlResIds.isEmpty()) {
                try (ZipFile baseZip = new ZipFile(resolvedApkFiles.get(0))) {
                    Enumeration<? extends ZipEntry> en = baseZip.entries();
                    while (en.hasMoreElements()) {
                        ZipEntry e = en.nextElement();
                        String enName = e.getName();
                        if (enName.startsWith("res/xml/splits") && enName.endsWith(".xml")) {
                            splitXmlNamesToDrop.add(enName);
                            int resId = splitXmlResIds.get(0);
                            logLine(logs, console, (resId & 0xFFFFFFFFL) + " " + enName, 0.46f);
                        }
                    }
                }
            }

            // Step 4: Write merged APK with exact 4-byte aligned STORED resources.arsc and compact DEFLATED payload
            File rawMerged = new File(tempDir, "merged_unsigned.apk");
            Set<String> writtenEntries = new HashSet<>();
            int nextDexIndex = 1;
            int totalMergedEntries = 0;
            byte[] streamBuf = new byte[65536];

            logLine(logs, console, "Saving...", 0.50f);

            try (CountingOutputStream counter = new CountingOutputStream(
                    new BufferedOutputStream(new FileOutputStream(rawMerged), 131072));
                 ZipOutputStream zos = new ZipOutputStream(counter)) {
                zos.setLevel(deflateLevel);

                // Write sanitized AndroidManifest.xml first
                if (finalManifest != null) {
                    writeDeflatedBytes(zos, "AndroidManifest.xml", finalManifest, System.currentTimeMillis());
                    writtenEntries.add("AndroidManifest.xml");
                    totalMergedEntries++;
                }

                // Write merged resources.arsc STORED & 4-byte aligned
                if (finalArsc != null) {
                    writeAlignedStoredBytes(zos, counter, "resources.arsc", finalArsc, System.currentTimeMillis(), 4);
                    writtenEntries.add("resources.arsc");
                    totalMergedEntries++;
                }

                for (int sIdx = 0; sIdx < resolvedApkFiles.size(); sIdx++) {
                    File splitApk = resolvedApkFiles.get(sIdx);
                    boolean isBaseApk = (sIdx == 0);
                    float prog = 0.52f + 0.30f * ((sIdx + 1f) / resolvedApkFiles.size());

                    try (ZipFile zf = new ZipFile(splitApk)) {
                        Enumeration<? extends ZipEntry> en = zf.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry entry = en.nextElement();
                            if (entry.isDirectory()) continue;
                            String name = entry.getName();
                            String upper = name.toUpperCase(Locale.US);

                            // Strip old v1 signature files
                            if (upper.startsWith("META-INF/") && (upper.endsWith(".SF") || upper.endsWith(".RSA")
                                    || upper.endsWith(".DSA") || upper.endsWith(".EC") || upper.equals("META-INF/MANIFEST.MF"))) {
                                continue;
                            }
                            if ("AndroidManifest.xml".equals(name) || "resources.arsc".equals(name)) {
                                continue;
                            }
                            if (cleanSplitAttributes && splitXmlNamesToDrop.contains(name)) {
                                continue;
                            }
                            // Drop split-only META-INF stamp/bundletool files
                            if (cleanSplitAttributes && (name.equals("stamp-cert-sha256")
                                    || name.startsWith("META-INF/services/com.android.vending")
                                    || (!isBaseApk && name.equals("META-INF/BNDLTOOL.SF")))) {
                                continue;
                            }

                            String targetName = name;
                            if (name.matches("classes[0-9]*\\.dex")) {
                                targetName = nextDexIndex == 1 ? "classes.dex" : ("classes" + nextDexIndex + ".dex");
                                nextDexIndex++;
                            }
                            if (writtenEntries.contains(targetName)) {
                                continue;
                            }
                            writtenEntries.add(targetName);

                            boolean keepStored = shouldKeepStored(targetName, entry.getMethod(), allowCompressNativeLibs);

                            if (keepStored) {
                                int align = targetName.endsWith(".so") ? 16384 : 4;
                                writeAlignedStoredFromZip(zos, counter, zf, entry, targetName, tempDir, align, streamBuf);
                            } else {
                                ZipEntry outEntry = new ZipEntry(targetName);
                                if (entry.getTime() > 0) outEntry.setTime(entry.getTime());
                                outEntry.setMethod(ZipEntry.DEFLATED);
                                zos.putNextEntry(outEntry);
                                try (InputStream is = new BufferedInputStream(zf.getInputStream(entry), 65536)) {
                                    int r;
                                    while ((r = is.read(streamBuf)) != -1) {
                                        zos.write(streamBuf, 0, r);
                                    }
                                }
                                zos.closeEntry();
                            }
                            totalMergedEntries++;
                        }
                    }
                    if (console != null) {
                        console.onLog("", prog); // silent progress tick avoided below
                    }
                }
                zos.finish();
                zos.flush();
            }

            File finalOut = new File(outputApkPath);
            if (finalOut.getParentFile() != null && !finalOut.getParentFile().exists()) {
                finalOut.getParentFile().mkdirs();
            }

            boolean actuallySigned = false;
            String schemeUsed = "Unsigned";
            if (signAfterMerge) {
                logLine(logs, console, "Signing APK...", 0.88f);
                ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                        rawMerged.getAbsolutePath(),
                        finalOut.getAbsolutePath(),
                        keystoreDirPath,
                        signScheme,
                        keyProfileId
                );
                if (!sr.success) {
                    throw new IOException("Signing failed: " + sr.message);
                }
                actuallySigned = true;
                schemeUsed = sr.schemeLabel;
            } else {
                if (finalOut.exists()) finalOut.delete();
                if (!rawMerged.renameTo(finalOut)) {
                    File siblingTmp = new File(finalOut.getParentFile(), finalOut.getName() + ".commit.tmp");
                    if (siblingTmp.exists()) siblingTmp.delete();
                    try (InputStream is = new BufferedInputStream(new FileInputStream(rawMerged), 65536);
                         OutputStream os = new BufferedOutputStream(new FileOutputStream(siblingTmp), 65536)) {
                        copyStream(is, os);
                        os.flush();
                    }
                    if (finalOut.exists()) finalOut.delete();
                    if (!siblingTmp.renameTo(finalOut)) {
                        siblingTmp.delete();
                        throw new IOException("Failed to commit merged APK to " + finalOut.getAbsolutePath());
                    }
                }
            }

            long elapsed = System.currentTimeMillis() - start;
            int dexCount = Math.max(0, nextDexIndex - 1);
            logLine(logs, console, "File saved successfully", 1.0f);
            return new MergeResult(
                    true,
                    finalOut.getAbsolutePath(),
                    resolvedApkFiles.size(),
                    totalMergedEntries,
                    dexCount,
                    finalOut.length(),
                    actuallySigned,
                    schemeUsed,
                    cleanedAttrCount,
                    elapsed,
                    logs,
                    "File saved successfully (" + formatSizeMb(finalOut.length()) + ")"
            );
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            logLine(logs, console, "ERROR: " + e.getMessage(), 1.0f);
            return new MergeResult(false, "", 0, 0, 0, 0L, false, "None", cleanedAttrCount, elapsed, logs, "AntiSplit failed: " + e.getMessage());
        } finally {
            WorkspaceStorageEngine.deleteRecursively(tempDir);
        }
    }

    private static boolean shouldKeepStored(String entryName, int originalMethod, boolean allowCompressNativeLibs) {
        if ("resources.arsc".equals(entryName)) {
            return true;
        }
        String lower = entryName.toLowerCase(Locale.US);
        // Only keep native .so STORED if manifest strictly requires extractNativeLibs="false"
        if (lower.endsWith(".so")) {
            return !allowCompressNativeLibs && originalMethod == ZipEntry.STORED;
        }
        // Only keep already-compressed binary/media formats STORED if they were already STORED
        if (originalMethod == ZipEntry.STORED) {
            for (String ext : ALREADY_COMPRESSED_EXTS) {
                if (lower.endsWith(ext)) {
                    return true;
                }
            }
        }
        // Deflate everything else (dex, xml, json, fonts, html, js, assets, kotlin) to eliminate size bloat!
        return false;
    }

    private static void writeDeflatedBytes(ZipOutputStream zos, String name, byte[] data, long timeMs) throws IOException {
        ZipEntry e = new ZipEntry(name);
        if (timeMs > 0) e.setTime(timeMs);
        e.setMethod(ZipEntry.DEFLATED);
        zos.putNextEntry(e);
        zos.write(data);
        zos.closeEntry();
    }

    private static void writeAlignedStoredBytes(
            ZipOutputStream zos,
            CountingOutputStream counter,
            String name,
            byte[] data,
            long timeMs,
            int alignment
    ) throws IOException {
        ZipEntry e = new ZipEntry(name);
        if (timeMs > 0) e.setTime(timeMs);
        e.setMethod(ZipEntry.STORED);
        e.setSize(data.length);
        e.setCompressedSize(data.length);
        CRC32 crc = new CRC32();
        crc.update(data);
        e.setCrc(crc.getValue());

        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        long basePos = counter.getCount() + 30L + nameBytes.length;
        int mod = (int) (basePos % alignment);
        if (mod != 0) {
            int dataLen = (alignment - ((mod + 4) % alignment)) % alignment;
            byte[] extra = new byte[4 + dataLen];
            extra[0] = (byte) (ZIP_ALIGN_EXTRA_ID & 0xFF);
            extra[1] = (byte) ((ZIP_ALIGN_EXTRA_ID >>> 8) & 0xFF);
            extra[2] = (byte) (dataLen & 0xFF);
            extra[3] = (byte) ((dataLen >>> 8) & 0xFF);
            e.setExtra(extra);
        }

        zos.putNextEntry(e);
        zos.write(data);
        zos.closeEntry();
    }

    private static void writeAlignedStoredFromZip(
            ZipOutputStream zos,
            CountingOutputStream counter,
            ZipFile zf,
            ZipEntry srcEntry,
            String targetName,
            File tempDir,
            int alignment,
            byte[] streamBuf
    ) throws IOException {
        long size = srcEntry.getSize();
        long crcVal = srcEntry.getCrc();
        File tmpFile = null;
        try {
            if (size < 0L || crcVal < 0L) {
                tmpFile = new File(tempDir, "stored_" + System.nanoTime() + ".tmp");
                CRC32 crc = new CRC32();
                size = 0L;
                try (InputStream is = new BufferedInputStream(zf.getInputStream(srcEntry), 65536);
                     OutputStream os = new BufferedOutputStream(new FileOutputStream(tmpFile), 65536)) {
                    int r;
                    while ((r = is.read(streamBuf)) != -1) {
                        crc.update(streamBuf, 0, r);
                        os.write(streamBuf, 0, r);
                        size += r;
                    }
                    os.flush();
                }
                crcVal = crc.getValue();
            }

            ZipEntry e = new ZipEntry(targetName);
            if (srcEntry.getTime() > 0) e.setTime(srcEntry.getTime());
            e.setMethod(ZipEntry.STORED);
            e.setSize(size);
            e.setCompressedSize(size);
            e.setCrc(crcVal);

            byte[] nameBytes = targetName.getBytes(StandardCharsets.UTF_8);
            long basePos = counter.getCount() + 30L + nameBytes.length;
            int mod = (int) (basePos % alignment);
            if (mod != 0) {
                int dataLen = (alignment - ((mod + 4) % alignment)) % alignment;
                byte[] extra = new byte[4 + dataLen];
                extra[0] = (byte) (ZIP_ALIGN_EXTRA_ID & 0xFF);
                extra[1] = (byte) ((ZIP_ALIGN_EXTRA_ID >>> 8) & 0xFF);
                extra[2] = (byte) (dataLen & 0xFF);
                extra[3] = (byte) ((dataLen >>> 8) & 0xFF);
                e.setExtra(extra);
            }

            zos.putNextEntry(e);
            if (tmpFile != null) {
                try (InputStream is = new BufferedInputStream(new FileInputStream(tmpFile), 65536)) {
                    int r;
                    while ((r = is.read(streamBuf)) != -1) {
                        zos.write(streamBuf, 0, r);
                    }
                }
            } else {
                try (InputStream is = new BufferedInputStream(zf.getInputStream(srcEntry), 65536)) {
                    int r;
                    while ((r = is.read(streamBuf)) != -1) {
                        zos.write(streamBuf, 0, r);
                    }
                }
            }
            zos.closeEntry();
        } finally {
            if (tmpFile != null && tmpFile.exists()) {
                tmpFile.delete();
            }
        }
    }

    private static final class CountingOutputStream extends FilterOutputStream {
        private long count = 0L;

        CountingOutputStream(OutputStream out) {
            super(out);
        }

        @Override
        public void write(int b) throws IOException {
            out.write(b);
            count++;
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            out.write(b, off, len);
            count += len;
        }

        long getCount() {
            return count;
        }
    }

    private static void copyStream(InputStream is, OutputStream os) throws IOException {
        byte[] buf = new byte[65536];
        int r;
        while ((r = is.read(buf)) != -1) {
            os.write(buf, 0, r);
        }
    }

    private static byte[] readEntryBytes(ZipFile zf, ZipEntry entry) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (InputStream is = new BufferedInputStream(zf.getInputStream(entry), 65536)) {
            byte[] buf = new byte[65536];
            int r;
            while ((r = is.read(buf)) != -1) baos.write(buf, 0, r);
        }
        return baos.toByteArray();
    }

    private static void logLine(List<String> logs, ConsoleListener console, String msg, float progress) {
        logs.add(msg);
        if (console != null) {
            console.onLog(msg, progress);
        }
    }

    private static AxmlParser.ParsedManifest readManifestFromNestedApk(ZipFile container, ZipEntry apkEntry, File tempDir) {
        try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(container.getInputStream(apkEntry), 65536))) {
            ZipEntry inner;
            while ((inner = zis.getNextEntry()) != null) {
                if ("AndroidManifest.xml".equals(inner.getName())) {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    byte[] buf = new byte[65536];
                    int r;
                    while ((r = zis.read(buf)) != -1) {
                        baos.write(buf, 0, r);
                    }
                    return AxmlParser.parse(baos.toByteArray());
                }
            }
        } catch (Throwable ignored) {
        }
        File innerTmp = new File(tempDir, "inspect_" + System.nanoTime() + ".apk");
        try {
            try (InputStream is = new BufferedInputStream(container.getInputStream(apkEntry), 65536);
                 OutputStream os = new BufferedOutputStream(new FileOutputStream(innerTmp), 65536)) {
                copyStream(is, os);
            }
            return readManifestFromApk(innerTmp);
        } catch (Exception e) {
            return null;
        } finally {
            innerTmp.delete();
        }
    }

    private static AxmlParser.ParsedManifest readManifestFromApk(File apkFile) {
        try (ZipFile zf = new ZipFile(apkFile)) {
            ZipEntry entry = zf.getEntry("AndroidManifest.xml");
            if (entry == null) return null;
            return AxmlParser.parse(readEntryBytes(zf, entry));
        } catch (Exception e) {
            return null;
        }
    }

    private static String classifySplit(String name, String splitName, boolean isBase) {
        if (isBase) return "BASE";
        String combined = (name + " " + splitName).toLowerCase(Locale.US);
        if (combined.contains("arm64") || combined.contains("armeabi") || combined.contains("x86")) return "ABI";
        if (combined.contains("dpi")) return "DENSITY";
        if (combined.matches(".*config\\.[a-z]{2}(\\.apk)?$") || combined.contains("lang")) return "LANG";
        return "FEATURE";
    }

    private static String formatSizeMb(long bytes) {
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }
}
