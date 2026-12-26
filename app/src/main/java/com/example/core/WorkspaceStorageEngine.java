package com.example.core;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;

import androidx.documentfile.provider.DocumentFile;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class WorkspaceStorageEngine {

    public static final String WORKSPACE_FOLDER_NAME = "TK Managerv0";

    public static final String[] REQUIRED_SUBFOLDERS = new String[]{
            ".recycle",
            "apks",
            "Merged",
            "Compressed",
            "Signed",
            "Extracted",
            "Projects",
            "keys",
            "keystore",
            "injectionSchemes",
            "Temp"
    };

    public static final class WorkspaceInitResult {
        public final boolean success;
        public final boolean permissionRequired;
        public final String rootPath;
        public final List<String> verifiedFolders;
        public final List<String> failedFolders;
        public final long freeBytes;
        public final long totalBytes;
        public final String message;

        public WorkspaceInitResult(
                boolean success,
                boolean permissionRequired,
                String rootPath,
                List<String> verifiedFolders,
                List<String> failedFolders,
                long freeBytes,
                long totalBytes,
                String message
        ) {
            this.success = success;
            this.permissionRequired = permissionRequired;
            this.rootPath = rootPath;
            this.verifiedFolders = verifiedFolders;
            this.failedFolders = failedFolders;
            this.freeBytes = freeBytes;
            this.totalBytes = totalBytes;
            this.message = message;
        }
    }

    public static final class FileEntry {
        public final String name;
        public final String path;
        public final boolean isDirectory;
        public final long sizeBytes;
        public final long lastModified;
        public final String extension;
        public final boolean isHidden;
        public final boolean canWrite;
        public final int childCount;

        public FileEntry(
                String name,
                String path,
                boolean isDirectory,
                long sizeBytes,
                long lastModified,
                String extension,
                boolean isHidden,
                boolean canWrite,
                int childCount
        ) {
            this.name = name;
            this.path = path;
            this.isDirectory = isDirectory;
            this.sizeBytes = sizeBytes;
            this.lastModified = lastModified;
            this.extension = extension;
            this.isHidden = isHidden;
            this.canWrite = canWrite;
            this.childCount = childCount;
        }
    }

    public static final class OperationResult {
        public final boolean success;
        public final String outputPath;
        public final String message;
        public final int itemsAffected;
        public final long bytesAffected;

        public OperationResult(boolean success, String outputPath, String message, int itemsAffected, long bytesAffected) {
            this.success = success;
            this.outputPath = outputPath;
            this.message = message;
            this.itemsAffected = itemsAffected;
            this.bytesAffected = bytesAffected;
        }
    }

    public static final class HashDigest {
        public final String md5;
        public final String sha1;
        public final String sha256;

        public HashDigest(String md5, String sha1, String sha256) {
            this.md5 = md5;
            this.sha1 = sha1;
            this.sha256 = sha256;
        }
    }

    private WorkspaceStorageEngine() {}

    public static boolean hasAllFilesPermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    public static File resolveWorkspaceRoot(String customBaseDir) {
        if (customBaseDir != null && !customBaseDir.trim().isEmpty()) {
            File custom = new File(customBaseDir.trim());
            if (custom.getName().equals(WORKSPACE_FOLDER_NAME)) {
                return custom;
            }
            return new File(custom, WORKSPACE_FOLDER_NAME);
        }
        File extRoot = Environment.getExternalStorageDirectory();
        if (extRoot == null) {
            extRoot = new File("/storage/emulated/0");
        }
        return new File(extRoot, WORKSPACE_FOLDER_NAME);
    }

    public static File getSubfolder(String customBaseDir, String subfolder) {
        return new File(resolveWorkspaceRoot(customBaseDir), subfolder);
    }

    public static WorkspaceInitResult initializeWorkspace(Context context, String customBaseDir) {
        boolean hasPerm = hasAllFilesPermission(context);
        File root = resolveWorkspaceRoot(customBaseDir);
        List<String> verified = new ArrayList<>();
        List<String> failed = new ArrayList<>();

        if (!hasPerm && !root.exists()) {
            return new WorkspaceInitResult(
                    false,
                    true,
                    root.getAbsolutePath(),
                    verified,
                    Arrays.asList(REQUIRED_SUBFOLDERS),
                    0L,
                    0L,
                    "All-files storage permission required to create " + root.getAbsolutePath()
            );
        }

        if (!root.exists() && !root.mkdirs()) {
            return new WorkspaceInitResult(
                    false,
                    !hasPerm,
                    root.getAbsolutePath(),
                    verified,
                    Arrays.asList(REQUIRED_SUBFOLDERS),
                    0L,
                    0L,
                    "Failed to create root workspace directory: " + root.getAbsolutePath()
            );
        }

        ensureNoMediaFile(root);
        for (String sub : REQUIRED_SUBFOLDERS) {
            File dir = new File(root, sub);
            if (dir.exists()) {
                if (dir.isDirectory()) {
                    verified.add(sub);
                    ensureNoMediaFile(dir);
                } else {
                    failed.add(sub);
                }
            } else if (dir.mkdirs()) {
                verified.add(sub);
                ensureNoMediaFile(dir);
            } else {
                failed.add(sub);
            }
        }

        long free = 0L;
        long total = 0L;
        try {
            StatFs statFs = new StatFs(root.getAbsolutePath());
            free = statFs.getAvailableBytes();
            total = statFs.getTotalBytes();
        } catch (Throwable ignored) {
        }

        boolean ok = failed.isEmpty();
        String msg = ok
                ? "Workspace ready (" + verified.size() + " folders)"
                : "Partial workspace init: failed " + failed.size() + " folder(s)";
        return new WorkspaceInitResult(ok, !hasPerm && !ok, root.getAbsolutePath(), verified, failed, free, total, msg);
    }

    /**
     * Places a .nomedia marker so Android MediaScanner / Gallery never indexes extracted APK images or videos.
     */
    public static void ensureNoMediaFile(File dir) {
        if (dir == null || !dir.isDirectory()) return;
        try {
            File marker = new File(dir, ".nomedia");
            if (!marker.exists()) {
                marker.createNewFile();
            }
        } catch (Throwable ignored) {
        }
    }

    public static List<FileEntry> listDirectory(String dirPath, boolean showHidden) {
        return TkTurboEngine.readDirectoryFast(dirPath, showHidden, false);
    }

    public static boolean isAndroidDataPath(String path) {
        if (path == null) return false;
        String norm = path.replace('\\', '/').toLowerCase(Locale.US);
        return norm.contains("/android/data") || norm.contains("/android/obb");
    }

    /**
     * Builds a dedicated SAF OpenDocumentTree intent targeting Android/data for ColorOS 17 / Android 14+.
     */
    public static android.content.Intent createAndroidDataSafIntent(boolean obb) {
        String encoded = obb ? "primary%3AAndroid%2Fobb" : "primary%3AAndroid%2Fdata";
        Uri initialUri = Uri.parse("content://com.android.externalstorage.documents/document/" + encoded);
        android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                | android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | android.content.Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, initialUri);
        }
        return intent;
    }

    public static final class AndroidDataAccessResult {
        public final String mode; // "LEGACY_DIRECT", "PERSISTED_SAF", "LAUNCH_SAF", "UNAVAILABLE"
        public final android.content.Intent safIntent;
        public final String message;

        public AndroidDataAccessResult(String mode, android.content.Intent safIntent, String message) {
            this.mode = mode;
            this.safIntent = safIntent;
            this.message = message;
        }
    }

    /**
     * Checks Android/data (or obb) access: prefers SAF when supported by the system,
     * and automatically falls back to existing persisted SAF grants or legacy direct read
     * authorization if the device firmware restricts SAF for Android/data.
     */
    public static AndroidDataAccessResult resolveAndroidDataAccess(Context context, boolean obb) {
        String rel = obb ? "Android/obb" : "Android/data";
        File direct = new File(Environment.getExternalStorageDirectory(), rel);
        // 1. Check already persisted SAF grant
        try {
            List<android.content.UriPermission> perms = context.getContentResolver().getPersistedUriPermissions();
            String match = obb ? "android%2fobb" : "android%2fdata";
            for (android.content.UriPermission p : perms) {
                if (p.isReadPermission() && p.getUri().toString().toLowerCase(Locale.US).contains(match)) {
                    return new AndroidDataAccessResult("PERSISTED_SAF", null, "Using existing SAF grant for " + rel);
                }
            }
        } catch (Throwable ignored) {}

        // 2. Check if system supports SAF picker for Android/data
        android.content.Intent intent = createAndroidDataSafIntent(obb);
        boolean safSupported = intent.resolveActivity(context.getPackageManager()) != null;
        if (safSupported) {
            return new AndroidDataAccessResult("LAUNCH_SAF", intent, "Launching SAF authorization for " + rel);
        }

        // 3. Fallback to legacy direct authorization if readable
        if (direct.exists() && direct.canRead() && direct.listFiles() != null) {
            return new AndroidDataAccessResult("LEGACY_DIRECT", null, "SAF unsupported — using existing legacy access for " + rel);
        }
        if (hasAllFilesPermission(context)) {
            return new AndroidDataAccessResult("LEGACY_DIRECT", null, "SAF unsupported — using existing All-Files legacy grant for " + rel);
        }
        return new AndroidDataAccessResult("UNAVAILABLE", null, "System does not support SAF for " + rel + " and no legacy grant is active.");
    }

    public static List<FileEntry> listSafTree(Context context, Uri treeUri) {
        DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
        if (root == null || !root.exists()) {
            return Collections.emptyList();
        }
        DocumentFile[] files = root.listFiles();
        List<FileEntry> result = new ArrayList<>(files.length);
        for (DocumentFile df : files) {
            String name = df.getName() != null ? df.getName() : "unknown";
            String ext = "";
            if (!df.isDirectory()) {
                int dot = name.lastIndexOf('.');
                if (dot >= 0 && dot < name.length() - 1) {
                    ext = name.substring(dot + 1).toLowerCase(Locale.US);
                }
            }
            result.add(new FileEntry(
                    name,
                    df.getUri().toString(),
                    df.isDirectory(),
                    df.isDirectory() ? 0L : df.length(),
                    df.lastModified(),
                    ext,
                    name.startsWith("."),
                    df.canWrite(),
                    0
            ));
        }
        return result;
    }

    public static OperationResult copyUriToWorkspaceTemp(Context context, Uri sourceUri, String desiredName, String customBaseDir) {
        try {
            File tempDir = getSubfolder(customBaseDir, "Temp");
            if (!tempDir.exists() && !tempDir.mkdirs()) {
                tempDir = new File(context.getCacheDir(), "tk_temp");
                tempDir.mkdirs();
            }
            String safeName = (desiredName == null || desiredName.trim().isEmpty())
                    ? "imported_" + System.currentTimeMillis()
                    : desiredName.replaceAll("[\\\\/:*?\"<>|]", "_");
            File target = uniqueTargetFile(new File(tempDir, safeName));
            long copied = 0L;
            try (InputStream in = context.getContentResolver().openInputStream(sourceUri);
                 OutputStream out = new BufferedOutputStream(new FileOutputStream(target), 65536)) {
                if (in == null) {
                    return new OperationResult(false, "", "Unable to open selected document stream", 0, 0L);
                }
                byte[] buf = new byte[65536];
                int read;
                while ((read = in.read(buf)) != -1) {
                    out.write(buf, 0, read);
                    copied += read;
                }
                out.flush();
            }
            return new OperationResult(true, target.getAbsolutePath(), "Imported via SAF (" + copied + " bytes)", 1, copied);
        } catch (Exception e) {
            return new OperationResult(false, "", "SAF import failed: " + e.getMessage(), 0, 0L);
        }
    }

    private static String validateSafeChildName(String rawName) {
        if (rawName == null) return null;
        String trimmed = rawName.trim();
        if (trimmed.isEmpty() || ".".equals(trimmed) || "..".equals(trimmed)
                || trimmed.indexOf('/') >= 0 || trimmed.indexOf('\\') >= 0
                || trimmed.indexOf('\0') >= 0) {
            return null;
        }
        return trimmed;
    }

    private static boolean isStrictlyInsideParent(File parent, File child) {
        try {
            String pCanon = parent.getCanonicalPath();
            String cCanon = child.getCanonicalPath();
            String prefix = pCanon.endsWith(File.separator) ? pCanon : (pCanon + File.separator);
            return cCanon.startsWith(prefix);
        } catch (IOException e) {
            return false;
        }
    }

    public static OperationResult createDirectory(String parentPath, String folderName) {
        String safeName = validateSafeChildName(folderName);
        if (safeName == null) {
            return new OperationResult(false, "", "Invalid folder name (path separators or '..' not allowed)", 0, 0L);
        }
        File parent = new File(parentPath);
        File target = new File(parent, safeName);
        if (!isStrictlyInsideParent(parent, target)) {
            return new OperationResult(false, "", "Blocked unsafe folder path", 0, 0L);
        }
        if (target.exists()) {
            return new OperationResult(false, target.getAbsolutePath(), "Already exists: " + target.getName(), 0, 0L);
        }
        if (target.mkdirs()) {
            TkTurboEngine.invalidateDirectory(parentPath);
            return new OperationResult(true, target.getAbsolutePath(), "Created folder " + target.getName(), 1, 0L);
        }
        return new OperationResult(false, "", "Permission denied creating " + target.getAbsolutePath(), 0, 0L);
    }

    public static OperationResult createEmptyFile(String parentPath, String fileName) {
        String safeName = validateSafeChildName(fileName);
        if (safeName == null) {
            return new OperationResult(false, "", "Invalid file name (path separators or '..' not allowed)", 0, 0L);
        }
        File parent = new File(parentPath);
        File target = new File(parent, safeName);
        if (!isStrictlyInsideParent(parent, target)) {
            return new OperationResult(false, "", "Blocked unsafe file path", 0, 0L);
        }
        try {
            if (target.exists()) {
                return new OperationResult(false, target.getAbsolutePath(), "File already exists", 0, 0L);
            }
            if (target.createNewFile()) {
                TkTurboEngine.invalidateDirectory(parentPath);
                return new OperationResult(true, target.getAbsolutePath(), "Created file " + target.getName(), 1, 0L);
            }
            return new OperationResult(false, "", "Failed to create file", 0, 0L);
        } catch (IOException e) {
            return new OperationResult(false, "", "Error creating file: " + e.getMessage(), 0, 0L);
        }
    }

    public static OperationResult renameFile(String sourcePath, String newName, boolean createBak) {
        File src = new File(sourcePath);
        if (!src.exists()) {
            return new OperationResult(false, "", "Source does not exist", 0, 0L);
        }
        String safeName = validateSafeChildName(newName);
        File parent = src.getParentFile();
        if (safeName == null || parent == null) {
            return new OperationResult(false, "", "Invalid new name", 0, 0L);
        }
        File dest = new File(parent, safeName);
        if (!isStrictlyInsideParent(parent, dest)) {
            return new OperationResult(false, "", "Blocked unsafe rename target", 0, 0L);
        }
        if (dest.exists()) {
            return new OperationResult(false, dest.getAbsolutePath(), "Target name already exists", 0, 0L);
        }
        if (createBak && src.isFile()) {
            createBackupFile(src);
        }
        if (src.renameTo(dest)) {
            TkTurboEngine.invalidateDirectory(parent.getPath());
            return new OperationResult(true, dest.getAbsolutePath(), "Renamed to " + dest.getName(), 1, dest.length());
        }
        return new OperationResult(false, "", "Rename failed for " + src.getName(), 0, 0L);
    }

    public static OperationResult copyFileOrDirectory(String sourcePath, String targetDirPath, boolean preserveTime, boolean createBak) {
        File src = new File(sourcePath);
        File targetDir = new File(targetDirPath);
        if (!src.exists()) {
            return new OperationResult(false, "", "Source not found: " + sourcePath, 0, 0L);
        }
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return new OperationResult(false, "", "Cannot access target folder: " + targetDirPath, 0, 0L);
        }
        if (src.isDirectory() && isStrictlyInsideParent(src, targetDir)) {
            return new OperationResult(false, "", "Cannot copy a folder into its own subfolder", 0, 0L);
        }
        try {
            if (src.isDirectory() && src.getCanonicalPath().equals(targetDir.getCanonicalPath())) {
                return new OperationResult(false, "", "Cannot copy a folder into itself", 0, 0L);
            }
        } catch (IOException ignored) {
        }
        File dest = new File(targetDir, src.getName());
        if (dest.getAbsolutePath().equals(src.getAbsolutePath())) {
            dest = uniqueTargetFile(dest);
        } else if (dest.exists() && createBak && dest.isFile()) {
            createBackupFile(dest);
        }
        try {
            long[] stats = new long[2]; // [count, bytes]
            String[] digestHolder = new String[]{""};
            copyRecursive(src, dest, preserveTime, stats, digestHolder);
            String msg = "Copied " + stats[0] + " item(s) • " + stats[1] + " B";
            if (!digestHolder[0].isEmpty()) {
                msg += " • SHA256:" + digestHolder[0].substring(0, Math.min(10, digestHolder[0].length())) + " ✓";
            } else {
                msg += " • Size verified ✓";
            }
            TkTurboEngine.invalidateDirectory(targetDirPath);
            return new OperationResult(true, dest.getAbsolutePath(), msg, (int) stats[0], stats[1]);
        } catch (IOException e) {
            return new OperationResult(false, "", "Copy failed (rolled back .part): " + e.getMessage(), 0, 0L);
        }
    }

    public static OperationResult moveFileOrDirectory(String sourcePath, String targetDirPath, boolean preserveTime, boolean createBak) {
        File src = new File(sourcePath);
        File targetDir = new File(targetDirPath);
        if (!src.exists()) {
            return new OperationResult(false, "", "Source not found", 0, 0L);
        }
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return new OperationResult(false, "", "Target folder unavailable", 0, 0L);
        }
        if (src.isDirectory() && isStrictlyInsideParent(src, targetDir)) {
            return new OperationResult(false, "", "Cannot move a folder into its own subfolder", 0, 0L);
        }
        try {
            if (src.isDirectory() && src.getCanonicalPath().equals(targetDir.getCanonicalPath())) {
                return new OperationResult(false, "", "Cannot move a folder into itself", 0, 0L);
            }
        } catch (IOException ignored) {
        }
        File dest = uniqueTargetFile(new File(targetDir, src.getName()));
        long origTime = src.lastModified();
        long size = src.isFile() ? src.length() : computeDirectorySize(src);
        if (src.renameTo(dest)) {
            if (preserveTime) {
                dest.setLastModified(origTime);
            }
            TkTurboEngine.invalidateParentOf(sourcePath);
            TkTurboEngine.invalidateDirectory(targetDirPath);
            return new OperationResult(true, dest.getAbsolutePath(), "Moved to " + dest.getName(), 1, size);
        }
        OperationResult copied = copyFileOrDirectory(sourcePath, targetDirPath, preserveTime, createBak);
        if (!copied.success) {
            return copied;
        }
        deleteRecursively(src);
        TkTurboEngine.invalidateParentOf(sourcePath);
        TkTurboEngine.invalidateDirectory(targetDirPath);
        return new OperationResult(true, copied.outputPath, "Moved " + copied.itemsAffected + " item(s)", copied.itemsAffected, copied.bytesAffected);
    }

    public static OperationResult deleteFileOrMoveToRecycle(
            String path,
            String customBaseDir,
            boolean preventDeletion,
            boolean moveToRecycle
    ) {
        File target = new File(path);
        if (!target.exists()) {
            return new OperationResult(false, "", "File does not exist", 0, 0L);
        }
        if (preventDeletion) {
            return new OperationResult(false, "", "Deletion blocked by 'Prevent accidental deletion' preference", 0, 0L);
        }
        try {
            File wsRoot = resolveWorkspaceRoot(customBaseDir);
            String targetCanon = target.getCanonicalPath();
            String wsCanon = wsRoot.getCanonicalPath();
            if ("/".equals(targetCanon)
                    || "/storage/emulated/0".equals(targetCanon)
                    || targetCanon.equals(wsCanon)
                    || wsCanon.startsWith(targetCanon + File.separator)) {
                return new OperationResult(false, "", "Blocked deletion of protected root directory", 0, 0L);
            }
            File recycleDir = getSubfolder(customBaseDir, ".recycle");
            String recycleCanon = recycleDir.getCanonicalPath();
            boolean alreadyInRecycle = targetCanon.equals(recycleCanon)
                    || targetCanon.startsWith(recycleCanon + File.separator);
            if (moveToRecycle && !alreadyInRecycle) {
                if (!recycleDir.exists()) {
                    recycleDir.mkdirs();
                }
                OperationResult moved = moveFileOrDirectory(path, recycleDir.getAbsolutePath(), true, false);
                if (moved.success) {
                    return new OperationResult(true, moved.outputPath, "Moved to .recycle/", moved.itemsAffected, moved.bytesAffected);
                }
            }
        } catch (IOException e) {
            return new OperationResult(false, "", "Path validation failed: " + e.getMessage(), 0, 0L);
        }
        long bytes = target.isFile() ? target.length() : computeDirectorySize(target);
        int count = deleteRecursively(target);
        if (count > 0) {
            TkTurboEngine.invalidateParentOf(path);
            return new OperationResult(true, "", "Permanently deleted " + count + " item(s)", count, bytes);
        }
        return new OperationResult(false, "", "Failed to delete " + target.getName(), 0, 0L);
    }

    public static OperationResult cleanTempDirectory(String customBaseDir) {
        File tempDir = getSubfolder(customBaseDir, "Temp");
        if (!tempDir.exists() || !tempDir.isDirectory()) {
            return new OperationResult(true, tempDir.getAbsolutePath(), "Temp folder is already clean", 0, 0L);
        }
        File[] children = tempDir.listFiles();
        if (children == null || children.length == 0) {
            return new OperationResult(true, tempDir.getAbsolutePath(), "Temp folder is empty", 0, 0L);
        }
        int deleted = 0;
        long reclaimed = 0L;
        for (File f : children) {
            reclaimed += f.isFile() ? f.length() : computeDirectorySize(f);
            deleted += deleteRecursively(f);
        }
        TkTurboEngine.invalidateDirectory(tempDir.getAbsolutePath());
        return new OperationResult(true, tempDir.getAbsolutePath(), "Cleaned " + deleted + " temp item(s)", deleted, reclaimed);
    }

    public static void createBackupFile(File target) {
        if (!target.exists() || !target.isFile()) return;
        File bak = new File(target.getAbsolutePath() + ".bak");
        try (InputStream in = new BufferedInputStream(new FileInputStream(target), 65536);
             OutputStream out = new BufferedOutputStream(new FileOutputStream(bak), 65536)) {
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) != -1) {
                out.write(buf, 0, r);
            }
            out.flush();
            bak.setLastModified(target.lastModified());
        } catch (IOException ignored) {
        }
    }

    public static String readTextFile(String path, int maxBytes) throws IOException {
        File file = new File(path);
        if (!file.exists() || !file.isFile()) {
            throw new IOException("File not found: " + path);
        }
        int limit = (int) Math.min(file.length(), maxBytes);
        ByteArrayOutputStream baos = new ByteArrayOutputStream(Math.max(limit, 256));
        try (InputStream in = new BufferedInputStream(new FileInputStream(file), 65536)) {
            byte[] buf = new byte[65536];
            int total = 0;
            while (total < limit) {
                int toRead = Math.min(buf.length, limit - total);
                int r = in.read(buf, 0, toRead);
                if (r <= 0) break;
                baos.write(buf, 0, r);
                total += r;
            }
        }
        return baos.toString(StandardCharsets.UTF_8.name());
    }

    public static byte[] readFileBytes(String path, int maxBytes) throws IOException {
        File file = new File(path);
        if (!file.exists() || !file.isFile()) {
            throw new IOException("File not found: " + path);
        }
        int limit = (int) Math.min(file.length(), maxBytes);
        byte[] out = new byte[limit];
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            int offset = 0;
            while (offset < limit) {
                int r = in.read(out, offset, limit - offset);
                if (r <= 0) break;
                offset += r;
            }
            if (offset < limit) {
                return Arrays.copyOf(out, offset);
            }
        }
        return out;
    }

    public static OperationResult writeTextFile(String path, String content, boolean createBak, boolean preserveTime) {
        File file = new File(path);
        long oldTime = file.exists() ? file.lastModified() : System.currentTimeMillis();
        if (createBak && file.exists()) {
            createBackupFile(file);
        }
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(file))) {
            byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
            out.write(bytes);
            out.flush();
            if (preserveTime && file.exists()) {
                file.setLastModified(oldTime);
            }
            return new OperationResult(true, file.getAbsolutePath(), "Saved " + bytes.length + " bytes", 1, bytes.length);
        } catch (IOException e) {
            return new OperationResult(false, "", "Write failed: " + e.getMessage(), 0, 0L);
        }
    }

    public static HashDigest computeFileHashes(String path) throws Exception {
        MessageDigest md5 = MessageDigest.getInstance("MD5");
        MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new BufferedInputStream(new FileInputStream(path), 65536)) {
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) != -1) {
                md5.update(buf, 0, r);
                sha1.update(buf, 0, r);
                sha256.update(buf, 0, r);
            }
        }
        return new HashDigest(toHex(md5.digest()), toHex(sha1.digest()), toHex(sha256.digest()));
    }

    public static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.US, "%02x", b & 0xFF));
        }
        return sb.toString();
    }

    public static File uniqueTargetFile(File candidate) {
        if (!candidate.exists()) {
            return candidate;
        }
        String name = candidate.getName();
        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            ext = name.substring(dot);
        }
        File parent = candidate.getParentFile();
        for (int i = 1; i < 1000; i++) {
            File next = new File(parent, base + "_" + i + ext);
            if (!next.exists()) {
                return next;
            }
        }
        return new File(parent, base + "_" + System.currentTimeMillis() + ext);
    }

    private static void copyRecursive(File src, File dest, boolean preserveTime, long[] stats, String[] singleDigestOut) throws IOException {
        if (src.isDirectory()) {
            if (!dest.exists() && !dest.mkdirs()) {
                throw new IOException("Cannot create directory " + dest.getAbsolutePath());
            }
            stats[0]++;
            File[] children = src.listFiles();
            if (children != null) {
                for (File child : children) {
                    copyRecursive(child, new File(dest, child.getName()), preserveTime, stats, null);
                }
            }
            if (preserveTime) {
                dest.setLastModified(src.lastModified());
            }
        } else {
            long expectedSize = src.length();
            File partFile = new File(dest.getParentFile(), dest.getName() + ".part");
            if (partFile.exists()) {
                partFile.delete();
            }
            MessageDigest srcSha;
            MessageDigest dstSha;
            try {
                srcSha = MessageDigest.getInstance("SHA-256");
                dstSha = MessageDigest.getInstance("SHA-256");
            } catch (Exception e) {
                throw new IOException("SHA-256 unavailable", e);
            }
            long copied = 0L;
            try {
                try (InputStream in = new BufferedInputStream(new FileInputStream(src), 65536);
                     OutputStream out = new BufferedOutputStream(new FileOutputStream(partFile), 65536)) {
                    byte[] buf = new byte[65536];
                    int r;
                    while ((r = in.read(buf)) != -1) {
                        srcSha.update(buf, 0, r);
                        out.write(buf, 0, r);
                        copied += r;
                    }
                    out.flush();
                }
                if (copied != expectedSize || partFile.length() != expectedSize) {
                    throw new IOException("Size mismatch: expected " + expectedSize + " B, got " + partFile.length() + " B");
                }
                try (InputStream verifyIn = new BufferedInputStream(new FileInputStream(partFile), 65536)) {
                    byte[] buf = new byte[65536];
                    int r;
                    while ((r = verifyIn.read(buf)) != -1) {
                        dstSha.update(buf, 0, r);
                    }
                }
                String srcHex = toHex(srcSha.digest());
                String dstHex = toHex(dstSha.digest());
                if (!srcHex.equals(dstHex)) {
                    throw new IOException("Checksum mismatch after write");
                }
                if (dest.exists() && !dest.delete()) {
                    throw new IOException("Unable to replace existing target: " + dest.getName());
                }
                if (!partFile.renameTo(dest)) {
                    throw new IOException("Atomic rename from .part failed for " + dest.getName());
                }
                if (singleDigestOut != null) {
                    singleDigestOut[0] = dstHex;
                }
                stats[0]++;
                stats[1] += copied;
                if (preserveTime) {
                    dest.setLastModified(src.lastModified());
                }
            } catch (IOException ex) {
                if (partFile.exists()) {
                    partFile.delete();
                }
                throw ex;
            }
        }
    }

    public static int deleteRecursively(File target) {
        int count = 0;
        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File child : children) {
                    count += deleteRecursively(child);
                }
            }
        }
        if (target.delete()) {
            count++;
        }
        return count;
    }

    public static long computeDirectorySize(File dir) {
        if (dir == null || !dir.exists()) return 0L;
        if (dir.isFile()) return dir.length();
        long total = 0L;
        File[] children = dir.listFiles();
        if (children != null) {
            for (File f : children) {
                total += f.isFile() ? f.length() : computeDirectorySize(f);
            }
        }
        return total;
    }
}
