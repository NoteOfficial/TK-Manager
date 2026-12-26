package com.example.core;

import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MT Manager-style Storage Analyzer engine for TK Manager:
 *   - Category breakdown (APK, Archives, Video, Audio, Images, Code/DEX, Other)
 *   - Largest files & largest folders ranking
 *   - Fast size-bucketed + partial-hash + SHA-256 duplicate file finder
 *   - Empty folder detector with safe batch cleanup
 */
public final class StorageAnalyzerEngine {

    private StorageAnalyzerEngine() {}

    public static final class CategoryBucket {
        public final String label;
        public final long bytes;
        public final int count;
        public final int colorHex;

        public CategoryBucket(String label, long bytes, int count, int colorHex) {
            this.label = label;
            this.bytes = bytes;
            this.count = count;
            this.colorHex = colorHex;
        }
    }

    public static final class SizedItem {
        public final String name;
        public final String path;
        public final long sizeBytes;
        public final boolean isDirectory;
        public final String hint;

        public SizedItem(String name, String path, long sizeBytes, boolean isDirectory, String hint) {
            this.name = name;
            this.path = path;
            this.sizeBytes = sizeBytes;
            this.isDirectory = isDirectory;
            this.hint = hint;
        }
    }

    public static final class DuplicateGroup {
        public final String sha256Short;
        public final long fileSize;
        public final List<String> paths;

        public DuplicateGroup(String sha256Short, long fileSize, List<String> paths) {
            this.sha256Short = sha256Short;
            this.fileSize = fileSize;
            this.paths = paths;
        }

        public long reclaimableBytes() {
            return Math.max(0L, fileSize * Math.max(0, paths.size() - 1));
        }
    }

    public static final class AnalysisReport {
        public final String rootPath;
        public final long totalBytes;
        public final int totalFiles;
        public final int totalFolders;
        public final boolean truncated;
        public final boolean cancelled;
        public final List<CategoryBucket> categories;
        public final List<SizedItem> largestFiles;
        public final List<SizedItem> largestFolders;
        public final List<DuplicateGroup> duplicateGroups;
        public final List<String> emptyFolders;

        public AnalysisReport(
                String rootPath,
                long totalBytes,
                int totalFiles,
                int totalFolders,
                boolean truncated,
                boolean cancelled,
                List<CategoryBucket> categories,
                List<SizedItem> largestFiles,
                List<SizedItem> largestFolders,
                List<DuplicateGroup> duplicateGroups,
                List<String> emptyFolders
        ) {
            this.rootPath = rootPath;
            this.totalBytes = totalBytes;
            this.totalFiles = totalFiles;
            this.totalFolders = totalFolders;
            this.truncated = truncated;
            this.cancelled = cancelled;
            this.categories = categories;
            this.largestFiles = largestFiles;
            this.largestFolders = largestFolders;
            this.duplicateGroups = duplicateGroups;
            this.emptyFolders = emptyFolders;
        }

        public long totalDuplicateWasteBytes() {
            long sum = 0L;
            for (DuplicateGroup g : duplicateGroups) sum += g.reclaimableBytes();
            return sum;
        }
    }

    private static final Set<String> APK_EXTS = new HashSet<>(Arrays.asList("apk", "apks", "xapk", "apkm", "aab"));
    private static final Set<String> ARCHIVE_EXTS = new HashSet<>(Arrays.asList("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "jar", "aar"));
    private static final Set<String> VIDEO_EXTS = new HashSet<>(Arrays.asList("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v"));
    private static final Set<String> AUDIO_EXTS = new HashSet<>(Arrays.asList("mp3", "wav", "ogg", "m4a", "flac", "aac", "opus"));
    private static final Set<String> IMAGE_EXTS = new HashSet<>(Arrays.asList("png", "jpg", "jpeg", "webp", "bmp", "gif", "svg", "heic"));
    private static final Set<String> CODE_EXTS = new HashSet<>(Arrays.asList(
            "dex", "arsc", "so", "xml", "axml", "json", "smali", "java", "kt", "py", "php", "lua", "js", "ts", "html", "css", "md", "txt", "db", "sqlite"
    ));

    private static final int MAX_SCAN_ITEMS = 30000;

    public static AnalysisReport analyze(String rootPath, AtomicBoolean cancelFlag) {
        File root = new File(rootPath);
        if (!root.exists() || !root.isDirectory()) {
            return new AnalysisReport(
                    rootPath, 0L, 0, 0, false, false,
                    new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()
            );
        }

        long[] catBytes = new long[7];
        int[] catCount = new int[7];
        String[] catNames = {"APKs & Bundles", "Archives", "Videos", "Audio", "Images", "Code / DEX / DB", "Other"};
        int[] catColors = {0xFF4CAF50, 0xFFFFB300, 0xFF9C27B0, 0xFF00BCD4, 0xFF2196F3, 0xFFFF7043, 0xFF78909C};

        long totalBytes = 0L;
        int totalFiles = 0;
        int totalFolders = 0;
        boolean truncated = false;
        boolean cancelled = false;

        List<SizedItem> allFiles = new ArrayList<>();
        Map<String, Long> folderDirectPlusSub = new HashMap<>();
        List<String> emptyFolders = new ArrayList<>();
        Map<Long, List<File>> sizeBuckets = new HashMap<>();

        Deque<File> stack = new ArrayDeque<>();
        stack.push(root);
        int scanned = 0;
        String rootAbs = root.getAbsolutePath();

        while (!stack.isEmpty()) {
            if (cancelFlag != null && cancelFlag.get()) {
                cancelled = true;
                break;
            }
            if (scanned >= MAX_SCAN_ITEMS) {
                truncated = true;
                break;
            }
            File cur = stack.pop();
            File[] kids = cur.listFiles();
            if (kids == null) continue;
            if (kids.length == 0 && !cur.getAbsolutePath().equals(rootAbs)) {
                emptyFolders.add(cur.getAbsolutePath());
                continue;
            }
            long directBytes = 0L;
            for (File k : kids) {
                scanned++;
                if (k.isDirectory()) {
                    totalFolders++;
                    stack.push(k);
                } else {
                    totalFiles++;
                    long sz = Math.max(0L, k.length());
                    totalBytes += sz;
                    directBytes += sz;
                    int cat = categorize(k.getName());
                    catBytes[cat] += sz;
                    catCount[cat]++;

                    if (allFiles.size() < 4000 || sz >= 256 * 1024) {
                        String rel = k.getAbsolutePath().startsWith(rootAbs)
                                ? k.getAbsolutePath().substring(rootAbs.length())
                                : k.getAbsolutePath();
                        if (rel.startsWith("/")) rel = rel.substring(1);
                        allFiles.add(new SizedItem(k.getName(), k.getAbsolutePath(), sz, false, rel));
                    }
                    if (sz >= 1024L && sz <= 80L * 1024L * 1024L) {
                        sizeBuckets.computeIfAbsent(sz, key -> new ArrayList<>()).add(k);
                    }
                }
                if (scanned >= MAX_SCAN_ITEMS) {
                    truncated = true;
                    break;
                }
            }
            if (directBytes > 0L) {
                File p = cur;
                while (p != null && p.getAbsolutePath().startsWith(rootAbs) && !p.getAbsolutePath().equals(rootAbs)) {
                    String key = p.getAbsolutePath();
                    folderDirectPlusSub.put(key, folderDirectPlusSub.getOrDefault(key, 0L) + directBytes);
                    p = p.getParentFile();
                }
            }
        }

        // Category buckets sorted descending by bytes
        List<CategoryBucket> buckets = new ArrayList<>();
        for (int i = 0; i < catNames.length; i++) {
            if (catCount[i] > 0) {
                buckets.add(new CategoryBucket(catNames[i], catBytes[i], catCount[i], catColors[i]));
            }
        }
        buckets.sort((a, b) -> Long.compare(b.bytes, a.bytes));

        // Top 30 largest files
        allFiles.sort((a, b) -> Long.compare(b.sizeBytes, a.sizeBytes));
        List<SizedItem> topFiles = allFiles.size() > 30 ? new ArrayList<>(allFiles.subList(0, 30)) : allFiles;

        // Top 20 largest folders
        List<SizedItem> allFolders = new ArrayList<>();
        for (Map.Entry<String, Long> e : folderDirectPlusSub.entrySet()) {
            File f = new File(e.getKey());
            String rel = e.getKey().startsWith(rootAbs) ? e.getKey().substring(rootAbs.length()) : e.getKey();
            if (rel.startsWith("/")) rel = rel.substring(1);
            allFolders.add(new SizedItem(f.getName(), e.getKey(), e.getValue(), true, rel));
        }
        allFolders.sort((a, b) -> Long.compare(b.sizeBytes, a.sizeBytes));
        List<SizedItem> topFolders = allFolders.size() > 20 ? new ArrayList<>(allFolders.subList(0, 20)) : allFolders;

        // Duplicate detection: size bucket -> SHA-256
        List<DuplicateGroup> dupGroups = new ArrayList<>();
        if (!cancelled) {
            for (Map.Entry<Long, List<File>> entry : sizeBuckets.entrySet()) {
                if (cancelFlag != null && cancelFlag.get()) {
                    cancelled = true;
                    break;
                }
                List<File> sameSize = entry.getValue();
                if (sameSize.size() < 2) continue;
                Map<String, List<String>> byHash = new HashMap<>();
                for (File f : sameSize) {
                    String h = quickSha256(f);
                    if (h == null) continue;
                    byHash.computeIfAbsent(h, key -> new ArrayList<>()).add(f.getAbsolutePath());
                }
                for (Map.Entry<String, List<String>> he : byHash.entrySet()) {
                    if (he.getValue().size() >= 2) {
                        dupGroups.add(new DuplicateGroup(he.getKey().substring(0, 12), entry.getKey(), he.getValue()));
                    }
                }
                if (dupGroups.size() >= 60) break;
            }
            dupGroups.sort(Comparator.comparingLong(DuplicateGroup::reclaimableBytes).reversed());
        }

        emptyFolders.sort(String::compareToIgnoreCase);

        return new AnalysisReport(
                rootPath,
                totalBytes,
                totalFiles,
                totalFolders,
                truncated,
                cancelled,
                buckets,
                topFiles,
                topFolders,
                dupGroups,
                emptyFolders
        );
    }

    public static int deleteEmptyFolders(List<String> folders) {
        int removed = 0;
        for (String p : folders) {
            File f = new File(p);
            if (f.isDirectory()) {
                File[] kids = f.listFiles();
                if (kids != null && kids.length == 0 && f.delete()) {
                    removed++;
                }
            }
        }
        return removed;
    }

    private static int categorize(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String ext = dot >= 0 ? fileName.substring(dot + 1).toLowerCase(Locale.US) : "";
        if (APK_EXTS.contains(ext)) return 0;
        if (ARCHIVE_EXTS.contains(ext)) return 1;
        if (VIDEO_EXTS.contains(ext)) return 2;
        if (AUDIO_EXTS.contains(ext)) return 3;
        if (IMAGE_EXTS.contains(ext)) return 4;
        if (CODE_EXTS.contains(ext)) return 5;
        return 6;
    }

    private static String quickSha256(File f) {
        try (FileInputStream fis = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[32 * 1024];
            int n;
            long read = 0L;
            // Hash full file up to 4 MB, otherwise first 1 MB for speed
            long limit = f.length() <= 4L * 1024L * 1024L ? f.length() : 1024L * 1024L;
            while (read < limit && (n = fis.read(buf, 0, (int) Math.min(buf.length, limit - read))) > 0) {
                md.update(buf, 0, n);
                read += n;
            }
            byte[] d = md.digest();
            char[] hex = "0123456789abcdef".toCharArray();
            char[] out = new char[d.length * 2];
            for (int i = 0; i < d.length; i++) {
                int v = d[i] & 0xFF;
                out[i * 2] = hex[v >>> 4];
                out[i * 2 + 1] = hex[v & 0x0F];
            }
            return new String(out);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
