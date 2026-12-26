package com.example.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Exports directory listings or compressed archive contents (.apk/.zip/.jar/.aab/.tar/.tar.*)
 * in Tree-View, Flat Path, or Markdown formats.
 */
public final class FileListExportEngine {

    public enum ExportFormat {
        TREE_VIEW,
        FLAT_LIST,
        MARKDOWN_TREE
    }

    private static final SimpleDateFormat DATE_FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);

    private static final class TreeNode {
        final String name;
        boolean isDir;
        long size;
        long mtime;
        final Map<String, TreeNode> children = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        TreeNode(String name, boolean isDir) {
            this.name = name;
            this.isDir = isDir;
        }
    }

    private FileListExportEngine() {}

    public static String exportDirectory(
            File rootDir, ExportFormat format, boolean includeHidden, boolean includeSize, int maxDepth
    ) {
        if (rootDir == null || !rootDir.isDirectory()) return "Directory not found.";
        StringBuilder sb = new StringBuilder();
        int[] stats = new int[2]; // [dirs, files]
        long[] totalBytes = new long[1];

        if (format == ExportFormat.MARKDOWN_TREE) {
            sb.append("# File List: ").append(rootDir.getName()).append("\n```\n");
        }
        if (format == ExportFormat.FLAT_LIST) {
            walkFlat(rootDir, rootDir, includeHidden, includeSize, maxDepth, 0, sb, stats, totalBytes);
        } else {
            sb.append(rootDir.getName()).append("/\n");
            walkTree(rootDir, "", includeHidden, includeSize, maxDepth, 0, sb, stats, totalBytes);
        }
        sb.append("\nSummary: ").append(stats[0]).append(" folders, ").append(stats[1]).append(" files");
        if (includeSize) sb.append(", ").append(formatBytes(totalBytes[0]));
        sb.append('\n');
        if (format == ExportFormat.MARKDOWN_TREE) sb.append("```\n");
        return sb.toString();
    }

    public static String exportArchive(File archiveFile, ExportFormat format, boolean includeSize) {
        if (archiveFile == null || !archiveFile.isFile()) return "Archive file not found.";
        try {
            TreeNode root = new TreeNode(archiveFile.getName(), true);
            List<String> flatLines = new ArrayList<>();
            int dirs = 0;
            int files = 0;
            long totalBytes = 0L;

            if (TarArchiveEngine.isTarOrMultiPart(archiveFile.getName())) {
                List<TarArchiveEngine.TarEntryInfo> entries = TarArchiveEngine.listEntries(archiveFile);
                for (TarArchiveEngine.TarEntryInfo e : entries) {
                    insertNode(root, e.name, e.isDirectory, e.size, e.modTimeMillis);
                    if (e.isDirectory) dirs++;
                    else {
                        files++;
                        totalBytes += Math.max(0L, e.size);
                    }
                    flatLines.add(formatFlatEntry(e.name, e.isDirectory, e.size, includeSize));
                }
            } else {
                try (ZipFile zf = new ZipFile(archiveFile)) {
                    Enumeration<? extends ZipEntry> en = zf.entries();
                    while (en.hasMoreElements()) {
                        ZipEntry ze = en.nextElement();
                        long sz = Math.max(0L, ze.getSize());
                        insertNode(root, ze.getName(), ze.isDirectory(), sz, ze.getTime());
                        if (ze.isDirectory()) dirs++;
                        else {
                            files++;
                            totalBytes += sz;
                        }
                        flatLines.add(formatFlatEntry(ze.getName(), ze.isDirectory(), sz, includeSize));
                    }
                }
            }

            StringBuilder sb = new StringBuilder();
            if (format == ExportFormat.MARKDOWN_TREE) {
                sb.append("# Archive List: ").append(archiveFile.getName()).append("\n```\n");
            }
            if (format == ExportFormat.FLAT_LIST) {
                Collections.sort(flatLines, String.CASE_INSENSITIVE_ORDER);
                for (String line : flatLines) sb.append(line).append('\n');
            } else {
                sb.append(root.name).append("/\n");
                renderTreeNode(root, "", includeSize, sb);
            }
            sb.append("\nSummary: ").append(dirs).append(" folders, ").append(files).append(" files");
            if (includeSize) sb.append(", ").append(formatBytes(totalBytes));
            sb.append('\n');
            if (format == ExportFormat.MARKDOWN_TREE) sb.append("```\n");
            return sb.toString();
        } catch (Throwable t) {
            return "Failed to read archive: " + t.getMessage();
        }
    }

    public static WorkspaceStorageEngine.OperationResult saveToFile(File outFile, String content) {
        try {
            File parent = outFile.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
                fos.write(bytes);
                fos.flush();
                return new WorkspaceStorageEngine.OperationResult(
                        true, outFile.getAbsolutePath(),
                        "Exported list to " + outFile.getName(), 1, bytes.length
                );
            }
        } catch (IOException e) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Export failed: " + e.getMessage(), 0, 0L);
        }
    }

    private static void walkTree(
            File dir, String prefix, boolean includeHidden, boolean includeSize,
            int maxDepth, int depth, StringBuilder sb, int[] stats, long[] totalBytes
    ) {
        if (depth >= maxDepth) return;
        File[] raw = dir.listFiles();
        if (raw == null || raw.length == 0) return;
        List<File> list = new ArrayList<>();
        for (File f : raw) {
            if (!includeHidden && f.isHidden()) continue;
            list.add(f);
        }
        list.sort(Comparator.comparing((File f) -> !f.isDirectory())
                .thenComparing(f -> f.getName().toLowerCase(Locale.US)));

        for (int i = 0; i < list.size(); i++) {
            File f = list.get(i);
            boolean last = (i == list.size() - 1);
            String connector = last ? "└── " : "├── ";
            sb.append(prefix).append(connector).append(f.getName());
            if (f.isDirectory()) {
                sb.append("/\n");
                stats[0]++;
                walkTree(f, prefix + (last ? "    " : "│   "), includeHidden, includeSize, maxDepth, depth + 1, sb, stats, totalBytes);
            } else {
                long len = f.length();
                if (includeSize) sb.append("  (").append(formatBytes(len)).append(")");
                sb.append('\n');
                stats[1]++;
                totalBytes[0] += len;
            }
        }
    }

    private static void walkFlat(
            File root, File dir, boolean includeHidden, boolean includeSize,
            int maxDepth, int depth, StringBuilder sb, int[] stats, long[] totalBytes
    ) {
        if (depth >= maxDepth) return;
        File[] raw = dir.listFiles();
        if (raw == null) return;
        List<File> list = new ArrayList<>();
        for (File f : raw) {
            if (!includeHidden && f.isHidden()) continue;
            list.add(f);
        }
        list.sort(Comparator.comparing(f -> f.getName().toLowerCase(Locale.US)));
        String rootPath = root.getAbsolutePath();
        for (File f : list) {
            String rel = f.getAbsolutePath();
            if (rel.startsWith(rootPath + File.separator)) rel = rel.substring(rootPath.length() + 1);
            sb.append(formatFlatEntry(rel, f.isDirectory(), f.isDirectory() ? 0L : f.length(), includeSize)).append('\n');
            if (f.isDirectory()) {
                stats[0]++;
                walkFlat(root, f, includeHidden, includeSize, maxDepth, depth + 1, sb, stats, totalBytes);
            } else {
                stats[1]++;
                totalBytes[0] += f.length();
            }
        }
    }

    private static void insertNode(TreeNode root, String path, boolean isDir, long size, long mtime) {
        String clean = path.replace('\\', '/');
        while (clean.startsWith("/")) clean = clean.substring(1);
        if (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
            isDir = true;
        }
        if (clean.isEmpty()) return;
        String[] parts = clean.split("/");
        TreeNode cur = root;
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) continue;
            boolean last = (i == parts.length - 1);
            TreeNode next = cur.children.get(part);
            if (next == null) {
                next = new TreeNode(part, !last || isDir);
                cur.children.put(part, next);
            }
            if (last) {
                next.isDir = isDir;
                next.size = size;
                next.mtime = mtime;
            }
            cur = next;
        }
    }

    private static void renderTreeNode(TreeNode node, String prefix, boolean includeSize, StringBuilder sb) {
        List<TreeNode> kids = new ArrayList<>(node.children.values());
        kids.sort(Comparator.comparing((TreeNode n) -> !n.isDir)
                .thenComparing(n -> n.name.toLowerCase(Locale.US)));
        for (int i = 0; i < kids.size(); i++) {
            TreeNode child = kids.get(i);
            boolean last = (i == kids.size() - 1);
            sb.append(prefix).append(last ? "└── " : "├── ").append(child.name);
            if (child.isDir) {
                sb.append("/\n");
                renderTreeNode(child, prefix + (last ? "    " : "│   "), includeSize, sb);
            } else {
                if (includeSize) sb.append("  (").append(formatBytes(child.size)).append(")");
                sb.append('\n');
            }
        }
    }

    private static String formatFlatEntry(String path, boolean isDir, long size, boolean includeSize) {
        if (isDir) return path.endsWith("/") ? path : path + "/";
        return includeSize ? path + "\t" + formatBytes(size) : path;
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.2f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    public static String timestampSuffix() {
        return DATE_FMT.format(new Date()).replace(':', '-').replace(' ', '_');
    }
}
