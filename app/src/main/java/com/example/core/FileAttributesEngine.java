package com.example.core;

import android.system.Os;
import android.system.StructStat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.zip.CRC32;

/**
 * MT Manager-grade file attributes, POSIX permissions (chmod), symlink,
 * recursive folder stats, multi-checksum properties, and root remount engine.
 */
public final class FileAttributesEngine {

    private FileAttributesEngine() {}

    public static final class FileProperties {
        public final String name;
        public final String path;
        public final boolean exists;
        public final boolean isDirectory;
        public final boolean isSymlink;
        public final String symlinkTarget;
        public final long sizeBytes;
        public final long folderRecursiveBytes;
        public final int folderFilesCount;
        public final int folderDirsCount;
        public final long lastModified;
        public final int modeOctal;
        public final String modeString;
        public final String rwxString;
        public final int uid;
        public final int gid;
        public final boolean readable;
        public final boolean writable;
        public final boolean executable;
        public final String mimeHint;

        public FileProperties(
                String name,
                String path,
                boolean exists,
                boolean isDirectory,
                boolean isSymlink,
                String symlinkTarget,
                long sizeBytes,
                long folderRecursiveBytes,
                int folderFilesCount,
                int folderDirsCount,
                long lastModified,
                int modeOctal,
                String modeString,
                String rwxString,
                int uid,
                int gid,
                boolean readable,
                boolean writable,
                boolean executable,
                String mimeHint
        ) {
            this.name = name;
            this.path = path;
            this.exists = exists;
            this.isDirectory = isDirectory;
            this.isSymlink = isSymlink;
            this.symlinkTarget = symlinkTarget;
            this.sizeBytes = sizeBytes;
            this.folderRecursiveBytes = folderRecursiveBytes;
            this.folderFilesCount = folderFilesCount;
            this.folderDirsCount = folderDirsCount;
            this.lastModified = lastModified;
            this.modeOctal = modeOctal;
            this.modeString = modeString;
            this.rwxString = rwxString;
            this.uid = uid;
            this.gid = gid;
            this.readable = readable;
            this.writable = writable;
            this.executable = executable;
            this.mimeHint = mimeHint;
        }
    }

    public static final class FullChecksumDigest {
        public final String md5;
        public final String sha1;
        public final String sha256;
        public final String crc32;
        public final String error;

        public FullChecksumDigest(String md5, String sha1, String sha256, String crc32, String error) {
            this.md5 = md5;
            this.sha1 = sha1;
            this.sha256 = sha256;
            this.crc32 = crc32;
            this.error = error;
        }
    }

    public static final class ActionResult {
        public final boolean success;
        public final String message;
        public final boolean usedRoot;

        public ActionResult(boolean success, String message, boolean usedRoot) {
            this.success = success;
            this.message = message;
            this.usedRoot = usedRoot;
        }
    }

    public static FileProperties inspect(String path, boolean computeRecursiveFolderStats) {
        File file = new File(path);
        boolean exists = file.exists();
        boolean isDir = file.isDirectory();
        boolean isSymlink = false;
        String target = "";
        int modeOctal = isDir ? 0755 : 0644;
        int uid = -1;
        int gid = -1;

        try {
            StructStat st = Os.lstat(path);
            int rawMode = st.st_mode;
            isSymlink = (rawMode & 0170000) == 0120000;
            modeOctal = rawMode & 07777;
            uid = st.st_uid;
            gid = st.st_gid;
            if (isSymlink) {
                try {
                    String link = Os.readlink(path);
                    if (link != null) target = link;
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {
            // Fallback mode inference from java.io.File flags
            int m = 0;
            if (file.canRead()) m |= 0444;
            if (file.canWrite()) m |= 0200;
            if (file.canExecute()) m |= 0111;
            if (m != 0) modeOctal = m;
        }

        long recBytes = 0L;
        int fCount = 0;
        int dCount = 0;
        if (computeRecursiveFolderStats && isDir && !isSymlink) {
            Deque<File> stack = new ArrayDeque<>();
            stack.push(file);
            int safety = 0;
            while (!stack.isEmpty() && safety < 25000) {
                File cur = stack.pop();
                File[] kids = cur.listFiles();
                if (kids == null) continue;
                for (File k : kids) {
                    safety++;
                    if (k.isDirectory()) {
                        dCount++;
                        stack.push(k);
                    } else {
                        fCount++;
                        recBytes += Math.max(0L, k.length());
                    }
                    if (safety >= 25000) break;
                }
            }
        }

        String modeStr = String.format(Locale.US, "%04o", modeOctal & 07777);
        String rwx = formatRwx(modeOctal, isDir, isSymlink);
        String mime = guessMimeHint(file.getName(), isDir, isSymlink);

        return new FileProperties(
                file.getName(),
                file.getAbsolutePath(),
                exists || isSymlink,
                isDir,
                isSymlink,
                target,
                isDir ? recBytes : Math.max(0L, file.length()),
                recBytes,
                fCount,
                dCount,
                file.lastModified(),
                modeOctal,
                modeStr,
                rwx,
                uid,
                gid,
                file.canRead(),
                file.canWrite(),
                file.canExecute(),
                mime
        );
    }

    public static String formatRwx(int mode, boolean isDir, boolean isSymlink) {
        StringBuilder sb = new StringBuilder(10);
        sb.append(isSymlink ? 'l' : (isDir ? 'd' : '-'));
        sb.append((mode & 0400) != 0 ? 'r' : '-');
        sb.append((mode & 0200) != 0 ? 'w' : '-');
        sb.append((mode & 0100) != 0 ? 'x' : '-');
        sb.append((mode & 0040) != 0 ? 'r' : '-');
        sb.append((mode & 0020) != 0 ? 'w' : '-');
        sb.append((mode & 0010) != 0 ? 'x' : '-');
        sb.append((mode & 0004) != 0 ? 'r' : '-');
        sb.append((mode & 0002) != 0 ? 'w' : '-');
        sb.append((mode & 0001) != 0 ? 'x' : '-');
        return sb.toString();
    }

    public static String formatOctal(int mode) {
        return String.format(Locale.US, "%03o", mode & 0777);
    }

    public static String formatShortRwxForRow(String path, boolean isDir) {
        try {
            StructStat st = Os.lstat(path);
            boolean isLink = (st.st_mode & 0170000) == 0120000;
            return formatRwx(st.st_mode & 0777, isDir, isLink);
        } catch (Throwable ignored) {
            return isDir ? "drwxr-xr-x" : "-rw-r--r--";
        }
    }

    public static boolean isSymlinkPath(String path) {
        try {
            StructStat st = Os.lstat(path);
            return (st.st_mode & 0170000) == 0120000;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static FullChecksumDigest computeChecksums(String path) {
        File f = new File(path);
        if (!f.exists() || f.isDirectory()) {
            return new FullChecksumDigest("", "", "", "", "Not a regular file");
        }
        try (FileInputStream fis = new FileInputStream(f)) {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            CRC32 crc32 = new CRC32();
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = fis.read(buf)) > 0) {
                md5.update(buf, 0, n);
                sha1.update(buf, 0, n);
                sha256.update(buf, 0, n);
                crc32.update(buf, 0, n);
            }
            return new FullChecksumDigest(
                    toHex(md5.digest()),
                    toHex(sha1.digest()),
                    toHex(sha256.digest()),
                    String.format(Locale.US, "%08X", crc32.getValue()),
                    null
            );
        } catch (Throwable t) {
            return new FullChecksumDigest("", "", "", "", t.getMessage() != null ? t.getMessage() : "Read error");
        }
    }

    public static ActionResult applyPermissions(String path, int modeOctal, boolean recursive) {
        int masked = modeOctal & 0777;
        String oct = String.format(Locale.US, "%03o", masked);
        File target = new File(path);
        if (!target.exists()) {
            return new ActionResult(false, "Target not found: " + target.getName(), false);
        }

        // First try direct POSIX Os.chmod
        try {
            if (recursive && target.isDirectory()) {
                Deque<File> stack = new ArrayDeque<>();
                stack.push(target);
                int count = 0;
                while (!stack.isEmpty() && count < 10000) {
                    File cur = stack.pop();
                    Os.chmod(cur.getAbsolutePath(), masked);
                    count++;
                    File[] kids = cur.listFiles();
                    if (kids != null) {
                        for (File k : kids) {
                            if (k.isDirectory()) stack.push(k);
                            else {
                                Os.chmod(k.getAbsolutePath(), masked);
                                count++;
                            }
                        }
                    }
                }
                return new ActionResult(true, "Applied chmod " + oct + " to " + count + " item(s).", false);
            } else {
                Os.chmod(path, masked);
                return new ActionResult(true, "Permissions updated to " + oct + " (" + formatRwx(masked, target.isDirectory(), false) + ").", false);
            }
        } catch (Throwable directErr) {
            // Fallback to root `su -c chmod` if available
            if (RootAndInstallerEngine.isRootAvailable()) {
                String escaped = shellQuote(path);
                String cmd = (recursive && target.isDirectory())
                        ? ("chmod -R " + oct + " " + escaped)
                        : ("chmod " + oct + " " + escaped);
                ActionResult r = runSuCommand(cmd);
                if (r.success) {
                    return new ActionResult(true, "Applied via Root: chmod " + oct, true);
                }
                return new ActionResult(false, "Root chmod failed: " + r.message, true);
            }
            return new ActionResult(
                    false,
                    "Unable to change permissions on this storage (Android restricts chmod on shared storage without Root).",
                    false
            );
        }
    }

    public static ActionResult createSymlink(String targetPath, String linkPath) {
        if (targetPath == null || targetPath.trim().isEmpty() || linkPath == null || linkPath.trim().isEmpty()) {
            return new ActionResult(false, "Target and link paths are required.", false);
        }
        File dst = new File(linkPath);
        if (dst.exists() || isSymlinkPath(linkPath)) {
            return new ActionResult(false, "A file or link already exists at: " + dst.getName(), false);
        }
        try {
            Os.symlink(targetPath, linkPath);
            return new ActionResult(true, "Created symlink: " + dst.getName() + " → " + new File(targetPath).getName(), false);
        } catch (Throwable directErr) {
            if (RootAndInstallerEngine.isRootAvailable()) {
                String cmd = "ln -s " + shellQuote(targetPath) + " " + shellQuote(linkPath);
                ActionResult r = runSuCommand(cmd);
                if (r.success) {
                    return new ActionResult(true, "Created symlink via Root: " + dst.getName(), true);
                }
                return new ActionResult(false, "Root ln -s failed: " + r.message, true);
            }
            return new ActionResult(
                    false,
                    "Symlinks are blocked by Android on FAT/emulated storage (/sdcard). Use app-private storage or Root.",
                    false
            );
        }
    }

    public static ActionResult remountPath(String mountPoint, boolean readWrite) {
        if (!RootAndInstallerEngine.isRootAvailable()) {
            return new ActionResult(false, "Root access is required to remount " + mountPoint + ".", false);
        }
        String mode = readWrite ? "rw" : "ro";
        String cmd = "mount -o remount," + mode + " " + shellQuote(mountPoint);
        ActionResult r = runSuCommand(cmd);
        if (r.success) {
            return new ActionResult(true, "Remounted " + mountPoint + " as " + mode.toUpperCase(Locale.US) + ".", true);
        }
        return new ActionResult(false, "Remount failed: " + r.message, true);
    }

    private static ActionResult runSuCommand(String cmd) {
        java.lang.Process proc = null;
        try {
            proc = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null && out.length() < 600) {
                    if (out.length() > 0) out.append(' ');
                    out.append(line.trim());
                }
            }
            int code = proc.waitFor();
            return new ActionResult(code == 0, out.length() > 0 ? out.toString() : ("exit " + code), true);
        } catch (Throwable t) {
            return new ActionResult(false, t.getMessage() != null ? t.getMessage() : "su error", true);
        } finally {
            if (proc != null) proc.destroy();
        }
    }

    private static String shellQuote(String s) {
        return "'" + s.replace("'", "'\"'\"'") + "'";
    }

    private static String toHex(byte[] bytes) {
        char[] hex = "0123456789abcdef".toCharArray();
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            out[i * 2] = hex[v >>> 4];
            out[i * 2 + 1] = hex[v & 0x0F];
        }
        return new String(out);
    }

    private static String guessMimeHint(String name, boolean isDir, boolean isSymlink) {
        if (isSymlink) return "Symbolic link";
        if (isDir) return "Directory";
        int dot = name.lastIndexOf('.');
        String ext = dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.US) : "";
        switch (ext) {
            case "apk": case "apks": case "xapk": case "apkm": return "Android Package";
            case "dex": return "Dalvik Executable";
            case "arsc": return "Compiled Android Resources";
            case "so": return "ELF Native Shared Library";
            case "xml": case "axml": return "XML Document";
            case "json": return "JSON Data";
            case "zip": case "jar": case "7z": case "rar": case "tar": case "gz": return "Compressed Archive";
            case "png": case "jpg": case "jpeg": case "webp": case "gif": case "svg": return "Image";
            case "mp3": case "wav": case "flac": case "ogg": case "m4a": case "aac": return "Audio";
            case "mp4": case "mkv": case "webm": case "mov": case "avi": return "Video";
            case "db": case "sqlite": case "sqlite3": return "SQLite Database";
            case "smali": case "java": case "kt": case "py": case "lua": case "js": return "Source Code";
            default: return ext.isEmpty() ? "Binary / File" : ext.toUpperCase(Locale.US) + " File";
        }
    }
}
