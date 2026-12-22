package com.example.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Real ZIP/APK archive reader, extractor, compressor, and full APK inspection coordinator.
 */
public final class ZipArchiveEngine {

    public interface ProgressListener {
        void onProgress(int processed, int total, String currentItem);
    }

    public static final class ArchiveEntryInfo {
        public final String name;
        public final long sizeBytes;
        public final long compressedBytes;
        public final long crc32;
        public final int method;
        public final long time;
        public final boolean isDirectory;
        public final String badge; // C, F, M, S

        public ArchiveEntryInfo(
                String name,
                long sizeBytes,
                long compressedBytes,
                long crc32,
                int method,
                long time,
                boolean isDirectory,
                String badge
        ) {
            this.name = name;
            this.sizeBytes = sizeBytes;
            this.compressedBytes = compressedBytes;
            this.crc32 = crc32;
            this.method = method;
            this.time = time;
            this.isDirectory = isDirectory;
            this.badge = badge;
        }
    }

    public static final class ArchiveListing {
        public final boolean valid;
        public final String errorMessage;
        public final String archivePath;
        public final long totalUncompressedBytes;
        public final long totalCompressedBytes;
        public final List<ArchiveEntryInfo> entries;

        public ArchiveListing(
                boolean valid,
                String errorMessage,
                String archivePath,
                long totalUncompressedBytes,
                long totalCompressedBytes,
                List<ArchiveEntryInfo> entries
        ) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.archivePath = archivePath;
            this.totalUncompressedBytes = totalUncompressedBytes;
            this.totalCompressedBytes = totalCompressedBytes;
            this.entries = entries;
        }
    }

    public static final class ApkFullReport {
        public final boolean valid;
        public final String errorMessage;
        public final String apkPath;
        public final long fileSize;
        public final AxmlParser.ParsedManifest manifest;
        public final ApkSignerEngine.SignatureInfo signature;
        public final List<String> dexFiles;
        public final DexInspector.DexSummary primaryDex;
        public final ArscParser.ArscInfo arscInfo;
        public final List<String> abiLibs;
        public final int totalEntries;

        public ApkFullReport(
                boolean valid,
                String errorMessage,
                String apkPath,
                long fileSize,
                AxmlParser.ParsedManifest manifest,
                ApkSignerEngine.SignatureInfo signature,
                List<String> dexFiles,
                DexInspector.DexSummary primaryDex,
                ArscParser.ArscInfo arscInfo,
                List<String> abiLibs,
                int totalEntries
        ) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.apkPath = apkPath;
            this.fileSize = fileSize;
            this.manifest = manifest;
            this.signature = signature;
            this.dexFiles = dexFiles;
            this.primaryDex = primaryDex;
            this.arscInfo = arscInfo;
            this.abiLibs = abiLibs;
            this.totalEntries = totalEntries;
        }
    }

    private ZipArchiveEngine() {}

    public static ArchiveListing listArchiveEntries(String archivePath) {
        File file = new File(archivePath);
        if (!file.exists() || !file.isFile()) {
            return new ArchiveListing(false, "Archive not found: " + archivePath, archivePath, 0L, 0L, Collections.emptyList());
        }
        List<ArchiveEntryInfo> entries = new ArrayList<>();
        long totalUncomp = 0L;
        long totalComp = 0L;
        try (ZipFile zf = new ZipFile(file)) {
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                long sz = Math.max(0L, e.getSize());
                long csz = Math.max(0L, e.getCompressedSize());
                totalUncomp += sz;
                totalComp += csz;
                entries.add(new ArchiveEntryInfo(
                        e.getName(),
                        sz,
                        csz,
                        e.getCrc(),
                        e.getMethod(),
                        e.getTime(),
                        e.isDirectory(),
                        classifyEntryBadge(e.getName())
                ));
            }
            Collections.sort(entries, new Comparator<ArchiveEntryInfo>() {
                @Override
                public int compare(ArchiveEntryInfo a, ArchiveEntryInfo b) {
                    return a.name.compareToIgnoreCase(b.name);
                }
            });
            return new ArchiveListing(true, "", archivePath, totalUncomp, totalComp, entries);
        } catch (Exception e) {
            return new ArchiveListing(false, "Failed to read archive: " + e.getMessage(), archivePath, 0L, 0L, Collections.emptyList());
        }
    }

    public static String classifyEntryBadge(String entryName) {
        String lower = entryName.toLowerCase(Locale.US);
        if (lower.endsWith(".dex") || lower.endsWith(".so") || lower.endsWith(".smali")) return "C";
        if (lower.contains("androidmanifest.xml") || lower.endsWith(".xml")) return "M";
        if (lower.startsWith("meta-inf/") || lower.endsWith(".arsc") || lower.endsWith(".rsa") || lower.endsWith(".sf")) return "S";
        return "F";
    }

    public static byte[] readArchiveEntryBytes(String archivePath, String entryName, int maxBytes) throws IOException {
        try (ZipFile zf = new ZipFile(archivePath)) {
            ZipEntry entry = zf.getEntry(entryName);
            if (entry == null) {
                throw new IOException("Entry not found: " + entryName);
            }
            return readEntryBytes(zf, entry, maxBytes);
        }
    }

    private static byte[] readEntryBytes(ZipFile zf, ZipEntry entry, int maxBytes) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (InputStream is = new BufferedInputStream(zf.getInputStream(entry), 65536)) {
            byte[] buf = new byte[65536];
            int total = 0;
            int r;
            while (total < maxBytes && (r = is.read(buf, 0, Math.min(buf.length, maxBytes - total))) != -1) {
                baos.write(buf, 0, r);
                total += r;
            }
        }
        return baos.toByteArray();
    }

    public static WorkspaceStorageEngine.OperationResult extractArchive(
            String archivePath,
            String destDirPath,
            ProgressListener listener
    ) {
        File src = new File(archivePath);
        if (!src.exists() || !src.isFile()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Archive not found", 0, 0L);
        }
        File destDir = new File(destDirPath);
        if (!destDir.exists() && !destDir.mkdirs()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Cannot create extraction directory", 0, 0L);
        }
        try (ZipFile zf = new ZipFile(src)) {
            int total = zf.size();
            int count = 0;
            long bytes = 0L;
            String canonicalDestDir = destDir.getCanonicalPath();
            String canonicalRoot = canonicalDestDir + File.separator;
            Enumeration<? extends ZipEntry> en = zf.entries();
            byte[] buf = new byte[65536];
            while (en.hasMoreElements()) {
                ZipEntry entry = en.nextElement();
                File outFile = new File(destDir, entry.getName());
                // Prevent Zip Slip traversal
                String canonicalOut = outFile.getCanonicalPath();
                if (!canonicalOut.startsWith(canonicalRoot) && !canonicalOut.equals(canonicalDestDir)) {
                    throw new SecurityException("Blocked unsafe zip entry path: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    if (outFile.getParentFile() != null && !outFile.getParentFile().exists()) {
                        outFile.getParentFile().mkdirs();
                    }
                    try (InputStream is = new BufferedInputStream(zf.getInputStream(entry), 65536);
                         OutputStream os = new BufferedOutputStream(new FileOutputStream(outFile), 65536)) {
                        int r;
                        while ((r = is.read(buf)) != -1) {
                            os.write(buf, 0, r);
                            bytes += r;
                        }
                        os.flush();
                    }
                    if (entry.getTime() > 0) {
                        outFile.setLastModified(entry.getTime());
                    }
                }
                count++;
                if (listener != null) {
                    listener.onProgress(count, total, entry.getName());
                }
            }
            return new WorkspaceStorageEngine.OperationResult(true, destDir.getAbsolutePath(),
                    "Extracted " + count + " entries (" + bytes + " bytes)", count, bytes);
        } catch (Exception e) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Extraction failed: " + e.getMessage(), 0, 0L);
        }
    }

    public static WorkspaceStorageEngine.OperationResult compressToZip(
            List<String> sourcePaths,
            String destZipPath,
            int compressionLevel,
            ProgressListener listener
    ) {
        if (sourcePaths == null || sourcePaths.isEmpty()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "No source files selected", 0, 0L);
        }
        File outFile = new File(destZipPath);
        if (outFile.getParentFile() != null && !outFile.getParentFile().exists()) {
            outFile.getParentFile().mkdirs();
        }
        List<File> inputs = new ArrayList<>();
        for (String p : sourcePaths) {
            File f = new File(p);
            if (f.exists()) inputs.add(f);
        }
        if (inputs.isEmpty()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Selected inputs do not exist", 0, 0L);
        }
        int level = Math.max(0, Math.min(9, compressionLevel));
        int[] stats = new int[1]; // files packed
        long[] bytesIn = new long[1];

        try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(outFile)))) {
            zos.setLevel(level);
            for (File f : inputs) {
                addFileToZip(zos, f, f.getName(), level == 0, stats, bytesIn, listener);
            }
            zos.flush();
            long outSize = outFile.length();
            return new WorkspaceStorageEngine.OperationResult(
                    true,
                    outFile.getAbsolutePath(),
                    "Compressed " + stats[0] + " file(s): " + bytesIn[0] + "B -> " + outSize + "B",
                    stats[0],
                    outSize
            );
        } catch (Exception e) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Compression failed: " + e.getMessage(), 0, 0L);
        }
    }

    public enum UpdateMode {
        REPLACE_ALL("Replace All"),
        UPDATE_AND_REPLACE("Update and replace"),
        SKIP_ALL("Skip All");

        public final String label;

        UpdateMode(String label) {
            this.label = label;
        }
    }

    /**
     * Adds or updates file(s) inside an existing ZIP/APK archive (or creates it if missing).
     * compressionLevel: 0=Store, 1=Fastest, 3=Fast, 5=Normal, 7=Maximum, 9=Ultra, -1=APK mode
     * (4-byte aligned STORED resources.arsc + already-compressed media, DEFLATED everything else).
     */
    public static WorkspaceStorageEngine.OperationResult addEntriesToArchive(
            String archivePath,
            List<String> sourcePaths,
            String targetPrefix,
            String renameSingleEntry,
            int compressionLevel,
            UpdateMode updateMode,
            boolean deleteSourceAfter,
            boolean createBackup,
            ProgressListener listener
    ) {
        if (sourcePaths == null || sourcePaths.isEmpty()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "No source files selected", 0, 0L);
        }
        File archiveFile = new File(archivePath);
        if (!archiveFile.exists()) {
            int lvl = compressionLevel < 0 ? 6 : compressionLevel;
            WorkspaceStorageEngine.OperationResult created = compressToZip(sourcePaths, archivePath, lvl, listener);
            if (created.success && deleteSourceAfter) {
                for (String p : sourcePaths) {
                    WorkspaceStorageEngine.deleteRecursively(new File(p));
                }
            }
            return created;
        }

        File backupFile = new File(archiveFile.getParentFile(), archiveFile.getName() + ".bak");
        File tempOut = new File(archiveFile.getParentFile(), archiveFile.getName() + ".add.tmp");
        if (tempOut.exists()) tempOut.delete();

        String cleanPrefix = (targetPrefix == null || targetPrefix.isEmpty()) ? "" :
                (targetPrefix.endsWith("/") ? targetPrefix : targetPrefix + "/");
        if (cleanPrefix.startsWith("/")) cleanPrefix = cleanPrefix.substring(1);

        java.util.LinkedHashMap<String, File> toAdd = new java.util.LinkedHashMap<>();
        boolean single = sourcePaths.size() == 1;
        for (String sp : sourcePaths) {
            File f = new File(sp);
            if (!f.exists()) continue;
            if (f.isFile()) {
                String entryName = (single && renameSingleEntry != null && !renameSingleEntry.trim().isEmpty())
                        ? cleanPrefix + renameSingleEntry.trim()
                        : cleanPrefix + f.getName();
                toAdd.put(entryName, f);
            } else {
                collectFilesForAdd(f, cleanPrefix + f.getName(), toAdd);
            }
        }
        if (toAdd.isEmpty()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Selected source file(s) not found", 0, 0L);
        }

        boolean apkMode = compressionLevel < 0;
        int effectiveLevel = apkMode ? 6 : Math.max(0, Math.min(9, compressionLevel));
        int addedCount = 0;
        int skippedCount = 0;

        try {
            if (createBackup) {
                WorkspaceStorageEngine.createBackupFile(archiveFile);
            }
            java.util.Set<String> handled = new java.util.HashSet<>();
            byte[] buf = new byte[65536];
            try (ZipFile zf = new ZipFile(archiveFile);
                 ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(tempOut), 65536))) {
                zos.setLevel(effectiveLevel);
                Enumeration<? extends ZipEntry> en = zf.entries();
                while (en.hasMoreElements()) {
                    ZipEntry existing = en.nextElement();
                    String name = existing.getName();
                    if (apkMode && name.startsWith("META-INF/") &&
                            (name.endsWith(".RSA") || name.endsWith(".DSA") || name.endsWith(".EC")
                                    || name.endsWith(".SF") || name.equals("META-INF/MANIFEST.MF"))) {
                        continue; // strip stale V1 sig before re-sign
                    }
                    File replacement = toAdd.get(name);
                    if (replacement != null) {
                        handled.add(name);
                        boolean shouldReplace = updateMode == UpdateMode.REPLACE_ALL
                                || (updateMode == UpdateMode.UPDATE_AND_REPLACE && replacement.lastModified() > existing.getTime());
                        if (shouldReplace) {
                            writeAddEntry(zos, name, replacement, apkMode, compressionLevel == 0, buf);
                            addedCount++;
                        } else {
                            copyExistingZipEntry(zf, existing, zos, apkMode, buf);
                            skippedCount++;
                        }
                    } else {
                        copyExistingZipEntry(zf, existing, zos, apkMode, buf);
                    }
                }
                for (java.util.Map.Entry<String, File> entry : toAdd.entrySet()) {
                    if (!handled.contains(entry.getKey())) {
                        writeAddEntry(zos, entry.getKey(), entry.getValue(), apkMode, compressionLevel == 0, buf);
                        addedCount++;
                        if (listener != null) {
                            listener.onProgress(addedCount, toAdd.size(), entry.getKey());
                        }
                    }
                }
                zos.flush();
            }

            if (tempOut.length() == 0L) {
                tempOut.delete();
                return new WorkspaceStorageEngine.OperationResult(false, "", "Archive rewrite produced empty output", 0, 0L);
            }
            if (!archiveFile.delete()) {
                tempOut.delete();
                return new WorkspaceStorageEngine.OperationResult(false, "", "Could not replace target archive (file locked)", 0, 0L);
            }
            if (!tempOut.renameTo(archiveFile)) {
                boolean restored = false;
                if (backupFile.exists()) {
                    restored = backupFile.renameTo(archiveFile);
                }
                if (tempOut.exists()) tempOut.delete();
                return new WorkspaceStorageEngine.OperationResult(
                        false, "",
                        restored ? "Atomic finalize failed; restored backup" : "Atomic finalize failed",
                        0, 0L
                );
            }
            if (deleteSourceAfter) {
                for (String p : sourcePaths) {
                    WorkspaceStorageEngine.deleteRecursively(new File(p));
                }
            }
            String modeLabel = apkMode ? "APK mode" : ("Level " + effectiveLevel);
            return new WorkspaceStorageEngine.OperationResult(
                    true,
                    archiveFile.getAbsolutePath(),
                    "Added/updated " + addedCount + " entry(s)" + (skippedCount > 0 ? ", skipped " + skippedCount : "")
                            + " (" + modeLabel + ")",
                    addedCount,
                    archiveFile.length()
            );
        } catch (Exception e) {
            if (tempOut.exists()) tempOut.delete();
            return new WorkspaceStorageEngine.OperationResult(false, "", "Add to archive failed: " + e.getMessage(), 0, 0L);
        }
    }

    private static void collectFilesForAdd(File dir, String prefix, java.util.Map<String, File> out) {
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File c : children) {
            if (c.isDirectory()) {
                collectFilesForAdd(c, prefix + "/" + c.getName(), out);
            } else {
                out.put(prefix + "/" + c.getName(), c);
            }
        }
    }

    private static void writeAddEntry(ZipOutputStream zos, String entryName, File file,
                                      boolean apkMode, boolean storeOnly, byte[] buf) throws IOException {
        boolean forceStore = storeOnly || (apkMode && "resources.arsc".equals(entryName));
        ZipEntry entry = new ZipEntry(entryName);
        entry.setTime(file.lastModified());
        if (forceStore) {
            byte[] data = WorkspaceStorageEngine.readFileBytes(file.getAbsolutePath(), (int) Math.min(file.length(), 64L * 1024 * 1024));
            entry.setMethod(ZipEntry.STORED);
            entry.setSize(data.length);
            entry.setCompressedSize(data.length);
            CRC32 crc = new CRC32();
            crc.update(data);
            entry.setCrc(crc.getValue());
            zos.putNextEntry(entry);
            zos.write(data);
            zos.closeEntry();
        } else {
            entry.setMethod(ZipEntry.DEFLATED);
            zos.putNextEntry(entry);
            try (InputStream is = new BufferedInputStream(new FileInputStream(file))) {
                int r;
                while ((r = is.read(buf)) != -1) zos.write(buf, 0, r);
            }
            zos.closeEntry();
        }
    }

    private static void copyExistingZipEntry(ZipFile zf, ZipEntry existing, ZipOutputStream zos,
                                             boolean apkMode, byte[] buf) throws IOException {
        if (existing.isDirectory()) {
            ZipEntry d = new ZipEntry(existing.getName());
            d.setTime(existing.getTime());
            zos.putNextEntry(d);
            zos.closeEntry();
            return;
        }
        boolean keepStore = (apkMode && "resources.arsc".equals(existing.getName()))
                || existing.getMethod() == ZipEntry.STORED;
        if (keepStore && existing.getSize() >= 0L && existing.getCrc() >= 0L) {
            ZipEntry out = new ZipEntry(existing.getName());
            if (existing.getTime() > 0) out.setTime(existing.getTime());
            out.setMethod(ZipEntry.STORED);
            out.setSize(existing.getSize());
            out.setCompressedSize(existing.getSize());
            out.setCrc(existing.getCrc());
            zos.putNextEntry(out);
            try (InputStream is = new BufferedInputStream(zf.getInputStream(existing), 65536)) {
                int r;
                while ((r = is.read(buf)) != -1) zos.write(buf, 0, r);
            }
            zos.closeEntry();
        } else if (keepStore && existing.getSize() >= 0 && existing.getSize() <= 64L * 1024 * 1024) {
            byte[] data;
            try (InputStream is = new BufferedInputStream(zf.getInputStream(existing), 65536)) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream((int) Math.max(256, existing.getSize()));
                int r;
                while ((r = is.read(buf)) != -1) baos.write(buf, 0, r);
                data = baos.toByteArray();
            }
            ZipEntry out = new ZipEntry(existing.getName());
            if (existing.getTime() > 0) out.setTime(existing.getTime());
            out.setMethod(ZipEntry.STORED);
            out.setSize(data.length);
            out.setCompressedSize(data.length);
            CRC32 crc = new CRC32();
            crc.update(data);
            out.setCrc(crc.getValue());
            zos.putNextEntry(out);
            zos.write(data);
            zos.closeEntry();
        } else {
            ZipEntry out = new ZipEntry(existing.getName());
            if (existing.getTime() > 0) out.setTime(existing.getTime());
            out.setMethod(ZipEntry.DEFLATED);
            zos.putNextEntry(out);
            try (InputStream is = new BufferedInputStream(zf.getInputStream(existing), 65536)) {
                int r;
                while ((r = is.read(buf)) != -1) zos.write(buf, 0, r);
            }
            zos.closeEntry();
        }
    }

    private static void addFileToZip(
            ZipOutputStream zos,
            File file,
            String entryPath,
            boolean storeOnly,
            int[] stats,
            long[] bytesIn,
            ProgressListener listener
    ) throws IOException {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null || children.length == 0) {
                ZipEntry dirEntry = new ZipEntry(entryPath.endsWith("/") ? entryPath : entryPath + "/");
                zos.putNextEntry(dirEntry);
                zos.closeEntry();
                return;
            }
            for (File child : children) {
                addFileToZip(zos, child, entryPath + "/" + child.getName(), storeOnly, stats, bytesIn, listener);
            }
        } else {
            ZipEntry entry = new ZipEntry(entryPath);
            entry.setTime(file.lastModified());
            if (storeOnly || "resources.arsc".equals(file.getName())) {
                byte[] data = WorkspaceStorageEngine.readFileBytes(file.getAbsolutePath(), (int) Math.min(file.length(), 64 * 1024 * 1024));
                entry.setMethod(ZipEntry.STORED);
                entry.setSize(data.length);
                entry.setCompressedSize(data.length);
                CRC32 crc = new CRC32();
                crc.update(data);
                entry.setCrc(crc.getValue());
                zos.putNextEntry(entry);
                zos.write(data);
                zos.closeEntry();
                bytesIn[0] += data.length;
            } else {
                entry.setMethod(ZipEntry.DEFLATED);
                zos.putNextEntry(entry);
                byte[] buf = new byte[65536];
                try (InputStream is = new BufferedInputStream(new FileInputStream(file), 65536)) {
                    int r;
                    while ((r = is.read(buf)) != -1) {
                        zos.write(buf, 0, r);
                        bytesIn[0] += r;
                    }
                }
                zos.closeEntry();
            }
            stats[0]++;
            if (listener != null) {
                listener.onProgress(stats[0], stats[0], entryPath);
            }
        }
    }

    public static ApkFullReport inspectApkFull(String apkPath) {
        File file = new File(apkPath);
        if (!file.exists() || !file.isFile()) {
            return new ApkFullReport(false, "APK file does not exist", apkPath, 0L, null, null,
                    Collections.emptyList(), null, null, Collections.emptyList(), 0);
        }
        try (ZipFile zf = new ZipFile(file)) {
            int totalEntries = zf.size();
            List<String> dexFiles = new ArrayList<>();
            List<String> abiLibs = new ArrayList<>();
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String name = e.getName();
                if (name.matches("classes[0-9]*\\.dex")) {
                    dexFiles.add(name);
                } else if (name.startsWith("lib/") && !e.isDirectory()) {
                    String[] parts = name.split("/");
                    if (parts.length >= 2 && !abiLibs.contains(parts[1])) {
                        abiLibs.add(parts[1]);
                    }
                }
            }
            Collections.sort(dexFiles);
            Collections.sort(abiLibs);

            AxmlParser.ParsedManifest manifest = null;
            ZipEntry manifestEntry = zf.getEntry("AndroidManifest.xml");
            if (manifestEntry != null) {
                byte[] bytes = readEntryBytes(zf, manifestEntry, 4 * 1024 * 1024);
                manifest = AxmlParser.parse(bytes);
            }

            DexInspector.DexSummary primaryDex = null;
            if (!dexFiles.isEmpty()) {
                ZipEntry dexEntry = zf.getEntry(dexFiles.get(0));
                if (dexEntry != null) {
                    byte[] dexBytes = readEntryBytes(zf, dexEntry, 24 * 1024 * 1024);
                    primaryDex = DexInspector.inspect(dexBytes, 250);
                }
            }

            ArscParser.ArscInfo arscInfo = null;
            ZipEntry arscEntry = zf.getEntry("resources.arsc");
            if (arscEntry != null) {
                byte[] arscBytes = readEntryBytes(zf, arscEntry, 16 * 1024 * 1024);
                arscInfo = ArscParser.parse(arscBytes, 150);
            }

            ApkSignerEngine.SignatureInfo sig = ApkSignerEngine.inspectSignature(apkPath);

            return new ApkFullReport(
                    true,
                    "",
                    apkPath,
                    file.length(),
                    manifest,
                    sig,
                    dexFiles,
                    primaryDex,
                    arscInfo,
                    abiLibs,
                    totalEntries
            );
        } catch (Exception e) {
            return new ApkFullReport(false, "APK inspection error: " + e.getMessage(), apkPath, file.length(),
                    null, null, Collections.emptyList(), null, null, Collections.emptyList(), 0);
        }
    }

    public static ApkFullReport inspectApkQuickInfo(String apkPath) {
        File file = new File(apkPath);
        if (!file.exists() || !file.isFile()) {
            return new ApkFullReport(false, "APK file does not exist", apkPath, 0L, null, null,
                    Collections.emptyList(), null, null, Collections.emptyList(), 0);
        }
        try (ZipFile zf = new ZipFile(file)) {
            int totalEntries = zf.size();
            List<String> dexFiles = new ArrayList<>();
            List<String> abiLibs = new ArrayList<>();
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String name = e.getName();
                if (name.matches("classes[0-9]*\\.dex")) {
                    dexFiles.add(name);
                } else if (name.startsWith("lib/") && !e.isDirectory()) {
                    String[] parts = name.split("/");
                    if (parts.length >= 2 && !abiLibs.contains(parts[1])) {
                        abiLibs.add(parts[1]);
                    }
                }
            }
            Collections.sort(dexFiles);
            Collections.sort(abiLibs);

            AxmlParser.ParsedManifest manifest = null;
            ZipEntry manifestEntry = zf.getEntry("AndroidManifest.xml");
            if (manifestEntry != null) {
                byte[] bytes = readEntryBytes(zf, manifestEntry, 4 * 1024 * 1024);
                manifest = AxmlParser.parse(bytes);
            }

            ApkSignerEngine.SignatureInfo sig = ApkSignerEngine.inspectSignature(apkPath);
            return new ApkFullReport(
                    true,
                    "",
                    apkPath,
                    file.length(),
                    manifest,
                    sig,
                    dexFiles,
                    null,
                    null,
                    abiLibs,
                    totalEntries
            );
        } catch (Exception e) {
            return new ApkFullReport(false, "APK quick inspect error: " + e.getMessage(), apkPath, file.length(),
                    null, null, Collections.emptyList(), null, null, Collections.emptyList(), 0);
        }
    }
}
