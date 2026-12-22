package com.example.core;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pure-Java recursive file & content search engine for TK Manager.
 * Uses iterative BFS traversal (zero stack overflow risk on deep trees),
 * skips unreadable/virtual pseudo-filesystems, supports instant cancellation,
 * and caps results/file sizes so large storage trees stay fast and responsive.
 */
public final class FileSearchEngine {

    public static final int DEFAULT_MAX_RESULTS = 250;
    public static final int DEFAULT_MAX_DEPTH = 10;
    private static final long MAX_CONTENT_FILE_BYTES = 2L * 1024L * 1024L;

    public static final class SearchResult {
        public final String path;
        public final String name;
        public final String relativePath;
        public final boolean isDirectory;
        public final long sizeBytes;
        public final long lastModified;
        public final String matchHint;

        public SearchResult(
                String path,
                String name,
                String relativePath,
                boolean isDirectory,
                long sizeBytes,
                long lastModified,
                String matchHint
        ) {
            this.path = path;
            this.name = name;
            this.relativePath = relativePath;
            this.isDirectory = isDirectory;
            this.sizeBytes = sizeBytes;
            this.lastModified = lastModified;
            this.matchHint = matchHint;
        }
    }

    public static final class SearchReport {
        public final List<SearchResult> results;
        public final int scannedCount;
        public final boolean truncated;
        public final boolean cancelled;

        public SearchReport(List<SearchResult> results, int scannedCount, boolean truncated, boolean cancelled) {
            this.results = results;
            this.scannedCount = scannedCount;
            this.truncated = truncated;
            this.cancelled = cancelled;
        }
    }

    private FileSearchEngine() {}

    public static SearchReport search(
            String rootDirPath,
            String query,
            boolean includeSubfolders,
            boolean searchContent,
            boolean showHidden,
            boolean caseSensitive,
            int maxResults,
            int maxDepth,
            AtomicBoolean cancelledFlag
    ) {
        if (rootDirPath == null || rootDirPath.trim().isEmpty() || query == null || query.trim().isEmpty()) {
            return new SearchReport(Collections.emptyList(), 0, false, false);
        }
        File root = new File(rootDirPath);
        if (!root.exists() || !root.isDirectory()) {
            return new SearchReport(Collections.emptyList(), 0, false, false);
        }

        final String needle = caseSensitive ? query.trim() : query.trim().toLowerCase(Locale.US);
        final int resultLimit = maxResults > 0 ? maxResults : DEFAULT_MAX_RESULTS;
        final int depthLimit = includeSubfolders ? Math.max(1, maxDepth) : 0;
        final String rootPrefix = normalizeRootPrefix(root.getAbsolutePath());

        List<SearchResult> results = new ArrayList<>();
        Deque<Node> queue = new ArrayDeque<>();
        queue.add(new Node(root, 0));

        int scanned = 0;
        boolean truncated = false;
        boolean cancelled = false;

        while (!queue.isEmpty()) {
            if (cancelledFlag != null && cancelledFlag.get()) {
                cancelled = true;
                break;
            }
            Node current = queue.poll();
            if (current == null) continue;
            File[] children = current.dir.listFiles();
            if (children == null) continue;

            for (File f : children) {
                if (cancelledFlag != null && cancelledFlag.get()) {
                    cancelled = true;
                    break;
                }
                String name = f.getName();
                if (!showHidden && (name.startsWith(".") || f.isHidden())) {
                    continue;
                }
                boolean isDir = f.isDirectory();
                String absPath = f.getAbsolutePath();
                if (isDir && shouldSkipSystemDir(absPath)) {
                    continue;
                }

                scanned++;
                String rel = absPath.startsWith(rootPrefix) ? absPath.substring(rootPrefix.length()) : name;
                if (rel.startsWith("/")) {
                    rel = rel.substring(1);
                }

                String hayName = caseSensitive ? name : name.toLowerCase(Locale.US);
                boolean matched = hayName.contains(needle);
                String matchHint = matched ? "Name match" : "";

                if (!matched && searchContent && !isDir && isProbablyTextFile(f)) {
                    String snippet = findTextSnippet(f, needle, caseSensitive, cancelledFlag);
                    if (snippet != null) {
                        matched = true;
                        matchHint = snippet;
                    }
                }

                if (matched) {
                    results.add(new SearchResult(
                            absPath,
                            name,
                            rel,
                            isDir,
                            isDir ? 0L : f.length(),
                            f.lastModified(),
                            matchHint
                    ));
                    if (results.size() >= resultLimit) {
                        truncated = true;
                        break;
                    }
                }

                if (isDir && current.depth < depthLimit) {
                    queue.add(new Node(f, current.depth + 1));
                }
            }
            if (truncated || cancelled) break;
        }

        return new SearchReport(Collections.unmodifiableList(results), scanned, truncated, cancelled);
    }

    private static String normalizeRootPrefix(String path) {
        if (path.endsWith("/")) return path;
        return path + "/";
    }

    private static boolean shouldSkipSystemDir(String absPath) {
        return absPath.equals("/proc")
                || absPath.equals("/sys")
                || absPath.equals("/dev")
                || absPath.startsWith("/proc/")
                || absPath.startsWith("/sys/")
                || absPath.startsWith("/dev/");
    }

    private static boolean isProbablyTextFile(File file) {
        long len = file.length();
        if (len <= 0L || len > MAX_CONTENT_FILE_BYTES) return false;
        String lower = file.getName().toLowerCase(Locale.US);
        return lower.endsWith(".txt") || lower.endsWith(".json") || lower.endsWith(".xml")
                || lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".css")
                || lower.endsWith(".js") || lower.endsWith(".ts") || lower.endsWith(".py")
                || lower.endsWith(".php") || lower.endsWith(".java") || lower.endsWith(".kt")
                || lower.endsWith(".kts") || lower.endsWith(".smali") || lower.endsWith(".md")
                || lower.endsWith(".log") || lower.endsWith(".csv") || lower.endsWith(".ini")
                || lower.endsWith(".cfg") || lower.endsWith(".properties") || lower.endsWith(".gradle")
                || lower.endsWith(".yml") || lower.endsWith(".yaml") || lower.endsWith(".toml")
                || lower.endsWith(".sh") || lower.endsWith(".c") || lower.endsWith(".cpp")
                || lower.endsWith(".h") || lower.endsWith(".sql");
    }

    private static String findTextSnippet(
            File file,
            String needle,
            boolean caseSensitive,
            AtomicBoolean cancelledFlag
    ) {
        byte[] buf = new byte[16 * 1024];
        try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(file), 16 * 1024)) {
            int n;
            while ((n = in.read(buf)) != -1) {
                if (cancelledFlag != null && cancelledFlag.get()) return null;
                String chunk = new String(buf, 0, n, StandardCharsets.UTF_8);
                String hay = caseSensitive ? chunk : chunk.toLowerCase(Locale.US);
                int idx = hay.indexOf(needle);
                if (idx >= 0) {
                    int start = Math.max(0, idx - 18);
                    int end = Math.min(chunk.length(), idx + needle.length() + 26);
                    String snip = chunk.substring(start, end).replace('\n', ' ').replace('\r', ' ').trim();
                    return "Text: ..." + snip + "...";
                }
            }
        } catch (Throwable ignored) {
            return null;
        }
        return null;
    }

    private static final class Node {
        final File dir;
        final int depth;

        Node(File dir, int depth) {
            this.dir = dir;
            this.depth = depth;
        }
    }
}
