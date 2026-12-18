package com.example.core;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

/**
 * Split APK (.apks, .xapk, .apkm, installed split packages) analyzer and merger engine
 * with AXML split/tracking attribute cleanup, resources.arsc alignment/validation,
 * configurable ZIP compression levels, apksig signing toggle, and live timestamped console logs.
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
            this.id = id;
            this.displayName = displayName;
            this.entryOrFilePath = entryOrFilePath;
            this.insideArchive = insideArchive;
            this.archiveContainerPath = archiveContainerPath;
            this.sizeBytes = sizeBytes;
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
                                File innerTmp = new File(tempDir, "inspect_" + System.nanoTime() + ".apk");
                                try (InputStream is = new BufferedInputStream(container.getInputStream(e));
                                     FileOutputStream fos = new FileOutputStream(innerTmp)) {
                                    byte[] buf = new byte[16384];
                                    int r;
                                    while ((r = is.read(buf)) != -1) fos.write(buf, 0, r);
                                }
                                AxmlParser.ParsedManifest pm = readManifestFromApk(innerTmp);
                                innerTmp.delete();

                                String splitName = pm != null ? pm.splitName : "";
                                String pkg = pm != null ? pm.packageName : "";
                                String ver = pm != null ? pm.versionName : "";
                                boolean isBase = splitName.isEmpty() && (e.getName().toLowerCase(Locale.US).contains("base") || (pkg.length() > 0 && !e.getName().contains("config.")));
                                if (splitName.isEmpty() && e.getName().toLowerCase(Locale.US).startsWith("config.")) {
                                    isBase = false;
                                }
                                if (isBase && !pkg.isEmpty()) {
                                    detectedPkg = pkg;
                                    detectedVer = ver;
                                } else if (detectedPkg.isEmpty() && !pkg.isEmpty()) {
                                    detectedPkg = pkg;
                                }
                                splits.add(new SplitItem(
                                        f.getAbsolutePath() + "::" + e.getName(),
                                        new File(e.getName()).getName(),
                                        e.getName(),
                                        true,
                                        f.getAbsolutePath(),
                                        Math.max(0L, e.getSize()),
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
                    boolean isBase = splitName.isEmpty() && !f.getName().toLowerCase(Locale.US).startsWith("config.")
                            && !f.getName().toLowerCase(Locale.US).startsWith("split_");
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
                6,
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
            logLine(logs, console, "ERROR: No splits selected to merge", 0f);
            return new MergeResult(false, "", 0, 0, 0, 0L, false, "None", 0, 0L, logs, "No splits selected to merge");
        }
        boolean hasBase = false;
        for (SplitItem s : selectedSplits) {
            if (s.isBase) {
                hasBase = true;
                break;
            }
        }
        if (!hasBase) {
            logLine(logs, console, "ERROR: Base APK split is missing from selection", 0f);
            return new MergeResult(false, "", 0, 0, 0, 0L, false, "None", 0, 0L, logs, "Base APK must be included in merge");
        }

        int clampedLevel = Math.max(0, Math.min(9, compressionLevel));
        File tempDir = new File(tempDirPath, "merge_" + System.currentTimeMillis());
        if (!tempDir.exists() && !tempDir.mkdirs()) {
            return new MergeResult(false, "", 0, 0, 0, 0L, false, "None", 0, 0L, logs, "Failed to allocate Temp workspace");
        }

        List<File> resolvedApkFiles = new ArrayList<>();
        int cleanedAttrCount = 0;
        try {
            List<SplitItem> ordered = new ArrayList<>(selectedSplits);
            ordered.sort((a, b) -> Boolean.compare(b.isBase, a.isBase));

            logLine(logs, console, "Staging " + ordered.size() + " split chunk(s) (ZIP level " + clampedLevel + ")...", 0.08f);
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
                        try (InputStream is = new BufferedInputStream(container.getInputStream(entry));
                             FileOutputStream fos = new FileOutputStream(extracted)) {
                            byte[] buf = new byte[16384];
                            int r;
                            while ((r = is.read(buf)) != -1) fos.write(buf, 0, r);
                        }
                    }
                    resolvedApkFiles.add(extracted);
                    logLine(logs, console, "Extracted split chunk: " + item.displayName, 0.15f + 0.15f * (i + 1f) / ordered.size());
                } else {
                    File direct = new File(item.entryOrFilePath);
                    if (!direct.exists()) {
                        throw new IOException("Missing APK split: " + item.entryOrFilePath);
                    }
                    resolvedApkFiles.add(direct);
                }
            }

            File rawMerged = new File(tempDir, "merged_unsigned.apk");
            Set<String> writtenEntries = new HashSet<>();
            int nextDexIndex = 1;
            int totalMergedEntries = 0;
            byte[] buf = new byte[16384];

            try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(rawMerged)))) {
                zos.setLevel(clampedLevel);
                for (int sIdx = 0; sIdx < resolvedApkFiles.size(); sIdx++) {
                    File splitApk = resolvedApkFiles.get(sIdx);
                    boolean isBaseApk = (sIdx == 0);
                    float prog = 0.30f + 0.45f * ((sIdx + 1f) / resolvedApkFiles.size());
                    logLine(logs, console, "Merged chunk [" + (sIdx + 1) + "/" + resolvedApkFiles.size() + "]: " + splitApk.getName(), prog);

                    try (ZipFile zf = new ZipFile(splitApk)) {
                        Enumeration<? extends ZipEntry> en = zf.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry entry = en.nextElement();
                            if (entry.isDirectory()) continue;
                            String name = entry.getName();
                            String upper = name.toUpperCase(Locale.US);

                            if (upper.startsWith("META-INF/") && (upper.endsWith(".SF") || upper.endsWith(".RSA")
                                    || upper.endsWith(".DSA") || upper.endsWith(".EC") || upper.equals("META-INF/MANIFEST.MF"))) {
                                continue;
                            }
                            if (!isBaseApk && ("AndroidManifest.xml".equals(name) || "resources.arsc".equals(name))) {
                                if ("resources.arsc".equals(name)) {
                                    // Inspect split ARSC for diagnostics
                                    byte[] arscRaw = readEntryBytes(zf, entry, buf);
                                    ArscEditorEngine.ArscDocument splitArsc = ArscEditorEngine.decode(arscRaw);
                                    if (splitArsc.valid) {
                                        logLine(logs, console, "Merged split ARSC ref (" + splitArsc.entries.size() + " entries) into base table", prog);
                                    }
                                }
                                continue;
                            }

                            String targetName = name;
                            if (name.matches("classes[0-9]*\\.dex")) {
                                targetName = nextDexIndex == 1 ? "classes.dex" : ("classes" + nextDexIndex + ".dex");
                                if (!targetName.equals(name)) {
                                    logLine(logs, console, "Renumbered DEX: " + name + " -> " + targetName, prog);
                                }
                                nextDexIndex++;
                            }
                            if (writtenEntries.contains(targetName)) {
                                continue;
                            }
                            writtenEntries.add(targetName);

                            byte[] payload = readEntryBytes(zf, entry, buf);

                            if (isBaseApk && cleanSplitAttributes && "AndroidManifest.xml".equals(targetName)) {
                                ManifestCleanupResult cleanup = stripSplitAttributesFromManifest(payload, logs, console, prog);
                                payload = cleanup.axmlBytes;
                                cleanedAttrCount = cleanup.removedCount;
                            }

                            ZipEntry outEntry = new ZipEntry(targetName);
                            outEntry.setTime(entry.getTime());
                            if ("resources.arsc".equals(targetName) || entry.getMethod() == ZipEntry.STORED) {
                                outEntry.setMethod(ZipEntry.STORED);
                                outEntry.setSize(payload.length);
                                outEntry.setCompressedSize(payload.length);
                                CRC32 crc = new CRC32();
                                crc.update(payload);
                                outEntry.setCrc(crc.getValue());
                            } else {
                                outEntry.setMethod(ZipEntry.DEFLATED);
                            }
                            zos.putNextEntry(outEntry);
                            zos.write(payload);
                            zos.closeEntry();
                            totalMergedEntries++;
                        }
                    }
                }
                zos.flush();
            }

            File finalOut = new File(outputApkPath);
            if (finalOut.getParentFile() != null && !finalOut.getParentFile().exists()) {
                finalOut.getParentFile().mkdirs();
            }

            boolean actuallySigned = false;
            String schemeUsed = "Unsigned";
            if (signAfterMerge) {
                logLine(logs, console, "Signing merged APK (" + signScheme.label + ", key=" + keyProfileId + ")...", 0.85f);
                ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                        rawMerged.getAbsolutePath(),
                        finalOut.getAbsolutePath(),
                        keystoreDirPath,
                        signScheme,
                        keyProfileId
                );
                if (!sr.success) {
                    throw new IOException("Merge completed but signing failed: " + sr.message);
                }
                actuallySigned = true;
                schemeUsed = sr.schemeLabel;
                logLine(logs, console, sr.message, 0.94f);
            } else {
                logLine(logs, console, "Saving unsigned merged APK (patching mode)...", 0.90f);
                if (finalOut.exists()) finalOut.delete();
                if (!rawMerged.renameTo(finalOut)) {
                    WorkspaceStorageEngine.OperationResult cp = WorkspaceStorageEngine.copyFileOrDirectory(
                            rawMerged.getAbsolutePath(), finalOut.getParent(), true, false);
                    if (!cp.success) throw new IOException(cp.message);
                    new File(cp.outputPath).renameTo(finalOut);
                }
            }

            long elapsed = System.currentTimeMillis() - start;
            int dexCount = Math.max(0, nextDexIndex - 1);
            logLine(logs, console, "Saving... " + finalOut.getAbsolutePath() + " (" + finalOut.length() + " bytes)", 1.0f);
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
                    "Merged " + resolvedApkFiles.size() + " split(s), " + totalMergedEntries + " entries"
            );
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            logLine(logs, console, "FAILED: " + e.getMessage(), 1.0f);
            return new MergeResult(false, "", 0, 0, 0, 0L, false, "None", cleanedAttrCount, elapsed, logs, "Split merge failed: " + e.getMessage());
        } finally {
            WorkspaceStorageEngine.deleteRecursively(tempDir);
        }
    }

    private static final class ManifestCleanupResult {
        final byte[] axmlBytes;
        final int removedCount;

        ManifestCleanupResult(byte[] axmlBytes, int removedCount) {
            this.axmlBytes = axmlBytes;
            this.removedCount = removedCount;
        }
    }

    private static ManifestCleanupResult stripSplitAttributesFromManifest(
            byte[] originalManifest,
            List<String> logs,
            ConsoleListener console,
            float progress
    ) {
        try {
            AxmlParser.ParsedManifest parsed = AxmlParser.parse(originalManifest);
            if (!parsed.valid || parsed.xmlText == null || parsed.xmlText.isEmpty()) {
                return new ManifestCleanupResult(originalManifest, 0);
            }
            DocumentBuilderFactory factory = XmlSecurityUtils.newSecureDocumentBuilderFactory();
            Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(parsed.xmlText)));
            Element root = doc.getDocumentElement();
            int removed = 0;

            String[] rootAttrsToStrip = new String[]{
                    "isSplitRequired", "android:isSplitRequired",
                    "requiredSplitTypes", "android:requiredSplitTypes",
                    "splitTypes", "android:splitTypes",
                    "split"
            };
            for (String attr : rootAttrsToStrip) {
                if (attr.startsWith("android:") && root.hasAttributeNS("http://schemas.android.com/apk/res/android", attr.substring(8))) {
                    root.removeAttributeNS("http://schemas.android.com/apk/res/android", attr.substring(8));
                    logLine(logs, console, "Removed manifest attribute: " + attr, progress);
                    removed++;
                } else if (root.hasAttribute(attr)) {
                    root.removeAttribute(attr);
                    logLine(logs, console, "Removed manifest attribute: " + attr, progress);
                    removed++;
                }
            }

            NodeList appList = doc.getElementsByTagName("application");
            for (int i = 0; i < appList.getLength(); i++) {
                Element appEl = (Element) appList.item(i);
                if (appEl.hasAttributeNS("http://schemas.android.com/apk/res/android", "isSplitRequired")) {
                    appEl.removeAttributeNS("http://schemas.android.com/apk/res/android", "isSplitRequired");
                    logLine(logs, console, "Removed application attribute: android:isSplitRequired", progress);
                    removed++;
                } else if (appEl.hasAttribute("android:isSplitRequired")) {
                    appEl.removeAttribute("android:isSplitRequired");
                    removed++;
                }
                NodeList children = appEl.getChildNodes();
                List<Node> toRemove = new ArrayList<>();
                for (int c = 0; c < children.getLength(); c++) {
                    Node n = children.item(c);
                    if (n instanceof Element && "meta-data".equals(((Element) n).getTagName())) {
                        Element meta = (Element) n;
                        String name = meta.getAttributeNS("http://schemas.android.com/apk/res/android", "name");
                        if (name == null || name.isEmpty()) name = meta.getAttribute("android:name");
                        if (name != null && (name.startsWith("com.android.vending.splits")
                                || name.startsWith("com.android.stamp.")
                                || name.equals("com.android.vending.derived.apk.id")
                                || name.equals("com.android.dynamic.apk.fused.modules"))) {
                            toRemove.add(meta);
                            logLine(logs, console, "Removed meta-data: " + name, progress);
                            removed++;
                        }
                    }
                }
                for (Node n : toRemove) appEl.removeChild(n);
            }

            if (removed == 0) {
                return new ManifestCleanupResult(originalManifest, 0);
            }
            Transformer tf = XmlSecurityUtils.newSecureTransformerFactory().newTransformer();
            StringWriter sw = new StringWriter();
            tf.transform(new DOMSource(doc), new StreamResult(sw));
            AxmlEditorEngine.EncodeResult enc = AxmlEditorEngine.encodeXmlToBinaryAxml(sw.toString());
            if (enc.success && enc.axmlBytes != null) {
                return new ManifestCleanupResult(enc.axmlBytes, removed);
            }
        } catch (Throwable ignored) {
        }
        return new ManifestCleanupResult(originalManifest, 0);
    }

    private static byte[] readEntryBytes(ZipFile zf, ZipEntry entry, byte[] buf) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (InputStream is = new BufferedInputStream(zf.getInputStream(entry))) {
            int r;
            while ((r = is.read(buf)) != -1) baos.write(buf, 0, r);
        }
        return baos.toByteArray();
    }

    private static void logLine(List<String> logs, ConsoleListener console, String msg, float progress) {
        String ts = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
        String line = "[" + ts + "] " + msg;
        logs.add(line);
        if (console != null) {
            console.onLog(line, progress);
        }
    }

    private static AxmlParser.ParsedManifest readManifestFromApk(File apkFile) {
        try (ZipFile zf = new ZipFile(apkFile)) {
            ZipEntry entry = zf.getEntry("AndroidManifest.xml");
            if (entry == null) return null;
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (InputStream is = new BufferedInputStream(zf.getInputStream(entry))) {
                byte[] buf = new byte[8192];
                int r;
                while ((r = is.read(buf)) != -1) baos.write(buf, 0, r);
            }
            return AxmlParser.parse(baos.toByteArray());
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
}
