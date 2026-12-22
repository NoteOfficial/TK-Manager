package com.example.core;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;

import androidx.core.content.FileProvider;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Installation and extraction engine enforcing strict priority:
 * Root (su) > System Installer (FileProvider + PackageInstaller).
 * Completely free of Shizuku or Terminal Simulator.
 */
public final class RootAndInstallerEngine {

    public static final class InstallOutcome {
        public final boolean launchedOrSucceeded;
        public final String methodUsed; // "ROOT_SU", "PACKAGE_INSTALLER", "FILE_PROVIDER", "NONE"
        public final String message;

        public InstallOutcome(boolean launchedOrSucceeded, String methodUsed, String message) {
            this.launchedOrSucceeded = launchedOrSucceeded;
            this.methodUsed = methodUsed;
            this.message = message;
        }
    }

    private static volatile Boolean cachedRootAvailable = null;

    private static final String[] SU_CANDIDATE_PATHS = new String[]{
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/vendor/bin/su",
            "/su/bin/su",
            "/data/adb/magisk/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su"
    };

    private RootAndInstallerEngine() {}

    public static boolean isRootAvailable() {
        return isRootAvailable(false);
    }

    public static boolean isRootAvailable(boolean forceRefresh) {
        Boolean cached = cachedRootAvailable;
        if (!forceRefresh && cached != null) {
            return cached;
        }
        boolean foundBinary = false;
        for (String path : SU_CANDIDATE_PATHS) {
            if (new File(path).exists()) {
                foundBinary = true;
                break;
            }
        }
        if (!foundBinary) {
            cachedRootAvailable = Boolean.FALSE;
            return false;
        }
        try {
            ProcessResult res = runSuCommand("id", 1500L);
            boolean ok = res.exitCode == 0 && res.output != null && res.output.contains("uid=0");
            cachedRootAvailable = ok;
            return ok;
        } catch (Throwable t) {
            cachedRootAvailable = Boolean.FALSE;
            return false;
        }
    }

    public static InstallOutcome installPackageWithPriority(
            Context context,
            List<String> apkPaths,
            boolean preferRoot,
            boolean verifyApkFirst
    ) {
        if (apkPaths == null || apkPaths.isEmpty()) {
            return new InstallOutcome(false, "NONE", "No APK path provided for installation");
        }

        cleanupStaleTempExtractDirs(context.getCacheDir());
        List<File> filesToInstall = new ArrayList<>();
        File tempExtractDir = null;
        boolean keepTempForFileProvider = false;
        try {
            for (String path : apkPaths) {
                File f = new File(path);
                if (!f.exists() || !f.isFile()) {
                    return new InstallOutcome(false, "NONE", "Missing package file: " + path);
                }
                String lower = f.getName().toLowerCase(Locale.US);
                if (lower.endsWith(".apks") || lower.endsWith(".xapk") || lower.endsWith(".apkm")) {
                    if (tempExtractDir == null) {
                        tempExtractDir = new File(context.getCacheDir(), "split_install_" + System.currentTimeMillis());
                        tempExtractDir.mkdirs();
                    }
                    String canonicalExtractRoot = tempExtractDir.getCanonicalPath() + File.separator;
                    byte[] buf = new byte[65536];
                    try (ZipFile zf = new ZipFile(f)) {
                        var en = zf.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry e = en.nextElement();
                            if (!e.isDirectory() && e.getName().toLowerCase(Locale.US).endsWith(".apk")) {
                                String baseApkName = new File(e.getName()).getName().replaceAll("[^a-zA-Z0-9._-]", "_");
                                if (baseApkName.isEmpty() || ".".equals(baseApkName) || "..".equals(baseApkName)) {
                                    baseApkName = "split_" + filesToInstall.size() + ".apk";
                                }
                                File outApk = new File(tempExtractDir, baseApkName);
                                if (!outApk.getCanonicalPath().startsWith(canonicalExtractRoot)) {
                                    throw new SecurityException("Blocked unsafe zip entry path: " + e.getName());
                                }
                                try (InputStream is = new BufferedInputStream(zf.getInputStream(e), 65536);
                                     OutputStream os = new BufferedOutputStream(new FileOutputStream(outApk), 65536)) {
                                    int r;
                                    while ((r = is.read(buf)) != -1) os.write(buf, 0, r);
                                }
                                filesToInstall.add(outApk);
                            }
                        }
                    }
                } else {
                    filesToInstall.add(f);
                }
            }

            if (filesToInstall.isEmpty()) {
                return new InstallOutcome(false, "NONE", "No installable .apk entries found");
            }

            if (verifyApkFirst) {
                for (File apk : filesToInstall) {
                    ZipArchiveEngine.ApkFullReport report = ZipArchiveEngine.inspectApkFull(apk.getAbsolutePath());
                    if (!report.valid || report.manifest == null || !report.manifest.valid) {
                        return new InstallOutcome(false, "NONE", "APK verification failed for " + apk.getName());
                    }
                }
            }

            // Priority 1: Root (su)
            if (preferRoot && isRootAvailable()) {
                InstallOutcome rootRes = installViaRootSu(filesToInstall);
                if (rootRes.launchedOrSucceeded) {
                    return rootRes;
                }
            }

            // Priority 2: System Installer (PackageInstaller for splits or FileProvider ACTION_VIEW for single)
            if (filesToInstall.size() == 1) {
                try {
                    PackageInstaller installer = context.getPackageManager().getPackageInstaller();
                    InstallOutcome res = installViaPackageInstallerSession(context, installer, filesToInstall);
                    if ("FILE_PROVIDER".equals(res.methodUsed)) {
                        keepTempForFileProvider = true;
                    }
                    return res;
                } catch (Throwable t) {
                    keepTempForFileProvider = true;
                    return launchFileProviderInstaller(context, filesToInstall.get(0));
                }
            } else {
                PackageInstaller installer = context.getPackageManager().getPackageInstaller();
                return installViaPackageInstallerSession(context, installer, filesToInstall);
            }
        } catch (Exception e) {
            return new InstallOutcome(false, "NONE", "Installation error: " + e.getMessage());
        } finally {
            if (tempExtractDir != null && !keepTempForFileProvider) {
                WorkspaceStorageEngine.deleteRecursively(tempExtractDir);
            }
        }
    }

    private static void cleanupStaleTempExtractDirs(File cacheDir) {
        if (cacheDir == null || !cacheDir.isDirectory()) return;
        File[] children = cacheDir.listFiles();
        if (children == null) return;
        long cutoff = System.currentTimeMillis() - 10L * 60L * 1000L;
        for (File c : children) {
            if (c.isDirectory() && c.getName().startsWith("split_install_") && c.lastModified() < cutoff) {
                WorkspaceStorageEngine.deleteRecursively(c);
            }
        }
    }

    private static String shellSingleQuote(String value) {
        return "'" + value.replace("'", "'\"'\"'") + "'";
    }

    private static InstallOutcome installViaRootSu(List<File> apkFiles) {
        try {
            if (apkFiles.size() == 1) {
                File single = apkFiles.get(0).getCanonicalFile();
                if (!single.isFile()) {
                    return new InstallOutcome(false, "ROOT_SU", "Invalid APK file target");
                }
                String cmd = "pm install -r -d " + shellSingleQuote(single.getAbsolutePath());
                ProcessResult res = runSuCommand(cmd, 60_000);
                if (res.exitCode == 0 && res.output.toLowerCase(Locale.US).contains("success")) {
                    return new InstallOutcome(true, "ROOT_SU", "Root install succeeded: " + res.output.trim());
                }
                return new InstallOutcome(false, "ROOT_SU", "Root install returned (" + res.exitCode + "): " + res.output.trim());
            } else {
                long totalBytes = 0L;
                for (File f : apkFiles) totalBytes += f.length();
                ProcessResult create = runSuCommand("pm install-create -r -d -S " + totalBytes, 15_000);
                String sessionId = extractSessionId(create.output);
                if (create.exitCode != 0 || !sessionId.matches("^[0-9]+$")) {
                    return new InstallOutcome(false, "ROOT_SU", "Root install-create failed: " + create.output);
                }
                for (int i = 0; i < apkFiles.size(); i++) {
                    File f = apkFiles.get(i).getCanonicalFile();
                    String writeCmd = String.format(Locale.US,
                            "cat %s | pm install-write -S %d %s split_%d.apk",
                            shellSingleQuote(f.getAbsolutePath()), f.length(), sessionId, i);
                    ProcessResult wr = runSuCommand(writeCmd, 60_000);
                    if (wr.exitCode != 0) {
                        runSuCommand("pm install-abandon " + sessionId, 5_000);
                        return new InstallOutcome(false, "ROOT_SU", "Root install-write failed: " + wr.output);
                    }
                }
                ProcessResult commit = runSuCommand("pm install-commit " + sessionId, 60_000);
                if (commit.exitCode == 0 && commit.output.toLowerCase(Locale.US).contains("success")) {
                    return new InstallOutcome(true, "ROOT_SU", "Root split install succeeded");
                }
                return new InstallOutcome(false, "ROOT_SU", "Root install-commit failed: " + commit.output);
            }
        } catch (Exception e) {
            return new InstallOutcome(false, "ROOT_SU", "Root execution error: " + e.getMessage());
        }
    }

    private static InstallOutcome installViaPackageInstallerSession(
            Context context,
            PackageInstaller packageInstaller,
            List<File> apkFiles
    ) {
        PackageInstaller.Session session = null;
        try {
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            long totalBytes = 0L;
            for (File f : apkFiles) totalBytes += f.length();
            if (totalBytes > 0L) {
                params.setSize(totalBytes);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            }
            int sessionId = packageInstaller.createSession(params);
            session = packageInstaller.openSession(sessionId);

            byte[] buf = new byte[65536];
            for (int i = 0; i < apkFiles.size(); i++) {
                File f = apkFiles.get(i);
                try (InputStream is = new BufferedInputStream(new FileInputStream(f), 65536);
                     OutputStream os = session.openWrite("apk_" + i + "_" + f.getName(), 0, f.length())) {
                    int r;
                    while ((r = is.read(buf)) != -1) {
                        os.write(buf, 0, r);
                    }
                    session.fsync(os);
                }
            }

            Intent intent = new Intent(context, InstallResultReceiver.class);
            intent.setAction(InstallResultReceiver.ACTION_INSTALL_RESULT);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags |= PendingIntent.FLAG_MUTABLE;
            }
            PendingIntent statusIntent = PendingIntent.getBroadcast(context, sessionId, intent, flags);
            session.commit(statusIntent.getIntentSender());
            session.close();
            return new InstallOutcome(true, "PACKAGE_INSTALLER",
                    "Submitted " + apkFiles.size() + " APK(s) to Android PackageInstaller");
        } catch (Exception e) {
            if (session != null) {
                try { session.abandon(); } catch (Throwable ignored) {}
            }
            if (apkFiles.size() == 1) {
                return launchFileProviderInstaller(context, apkFiles.get(0));
            }
            return new InstallOutcome(false, "PACKAGE_INSTALLER", "PackageInstaller failed: " + e.getMessage());
        }
    }

    public static InstallOutcome launchFileProviderInstaller(Context context, File apkFile) {
        try {
            Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", apkFile);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(intent);
            return new InstallOutcome(true, "FILE_PROVIDER", "Opened System Package Installer for " + apkFile.getName());
        } catch (Exception e) {
            return new InstallOutcome(false, "FILE_PROVIDER", "FileProvider install failed: " + e.getMessage());
        }
    }

    public static WorkspaceStorageEngine.OperationResult exportInstalledApp(
            ApplicationInfo appInfo,
            String appLabel,
            String outputApksDir
    ) {
        if (appInfo == null || appInfo.sourceDir == null) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Application source APK path unavailable", 0, 0L);
        }
        File outDir = new File(outputApksDir);
        if (!outDir.exists() && !outDir.mkdirs()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Cannot access output directory: " + outputApksDir, 0, 0L);
        }
        String safeLabel = (appLabel == null || appLabel.isEmpty() ? appInfo.packageName : appLabel)
                .replaceAll("[^a-zA-Z0-9._-]", "_");
        File baseApk = new File(appInfo.sourceDir);
        if (!baseApk.exists()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Base APK cannot be read", 0, 0L);
        }

        String[] splitDirs = appInfo.splitSourceDirs;
        if (splitDirs == null || splitDirs.length == 0) {
            File target = WorkspaceStorageEngine.uniqueTargetFile(new File(outDir, safeLabel + ".apk"));
            try (InputStream is = new BufferedInputStream(new FileInputStream(baseApk), 65536);
                 OutputStream os = new BufferedOutputStream(new FileOutputStream(target), 65536)) {
                byte[] buf = new byte[65536];
                int r;
                long total = 0L;
                while ((r = is.read(buf)) != -1) {
                    os.write(buf, 0, r);
                    total += r;
                }
                os.flush();
                return new WorkspaceStorageEngine.OperationResult(true, target.getAbsolutePath(),
                        "Exported APK (" + total + " bytes)", 1, total);
            } catch (Exception e) {
                return new WorkspaceStorageEngine.OperationResult(false, "", "Export failed: " + e.getMessage(), 0, 0L);
            }
        } else {
            File bundleOut = WorkspaceStorageEngine.uniqueTargetFile(new File(outDir, safeLabel + "_splits.apks"));
            List<File> allSplits = new ArrayList<>();
            allSplits.add(baseApk);
            for (String s : splitDirs) {
                File sf = new File(s);
                if (sf.exists()) allSplits.add(sf);
            }
            try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(bundleOut), 65536))) {
                byte[] buf = new byte[65536];
                CRC32 crc = new CRC32();
                for (int i = 0; i < allSplits.size(); i++) {
                    File f = allSplits.get(i);
                    String entryName = (i == 0) ? "base.apk" : f.getName();
                    crc.reset();
                    long fileSize = 0L;
                    try (InputStream crcIn = new BufferedInputStream(new FileInputStream(f), 65536)) {
                        int r;
                        while ((r = crcIn.read(buf)) != -1) {
                            crc.update(buf, 0, r);
                            fileSize += r;
                        }
                    }
                    ZipEntry entry = new ZipEntry(entryName);
                    entry.setMethod(ZipEntry.STORED);
                    entry.setSize(fileSize);
                    entry.setCompressedSize(fileSize);
                    entry.setCrc(crc.getValue());
                    entry.setTime(f.lastModified());
                    zos.putNextEntry(entry);
                    try (InputStream is = new BufferedInputStream(new FileInputStream(f), 65536)) {
                        int r;
                        while ((r = is.read(buf)) != -1) zos.write(buf, 0, r);
                    }
                    zos.closeEntry();
                }
                zos.flush();
                return new WorkspaceStorageEngine.OperationResult(true, bundleOut.getAbsolutePath(),
                        "Exported split bundle (" + allSplits.size() + " APKs)", allSplits.size(), bundleOut.length());
            } catch (Exception e) {
                return new WorkspaceStorageEngine.OperationResult(false, "", "Split export failed: " + e.getMessage(), 0, 0L);
            }
        }
    }

    private static final class ProcessResult {
        final int exitCode;
        final String output;
        ProcessResult(int exitCode, String output) {
            this.exitCode = exitCode;
            this.output = output;
        }
    }

    private static ProcessResult runSuCommand(String cmd, long timeoutMs) throws Exception {
        final Process p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
        final StringBuilder sb = new StringBuilder();
        Thread reader = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            } catch (Throwable ignored) {
            }
        }, "su-stdout-drain");
        reader.setDaemon(true);
        reader.start();

        boolean done = waitForProcessWithTimeout(p, timeoutMs);
        if (!done) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    p.destroyForcibly();
                } else {
                    p.destroy();
                }
            } catch (Throwable ignored) {
            }
            return new ProcessResult(-1, "Command timed out");
        }
        try {
            reader.join(500L);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
        return new ProcessResult(p.exitValue(), sb.toString());
    }

    private static boolean waitForProcessWithTimeout(Process process, long timeoutMs) {
        long safeMs = Math.max(100L, timeoutMs);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                return process.waitFor(safeMs, TimeUnit.MILLISECONDS);
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return false;
        }
        long deadline = System.currentTimeMillis() + safeMs;
        while (true) {
            try {
                process.exitValue();
                return true;
            } catch (IllegalThreadStateException notFinished) {
                if (System.currentTimeMillis() >= deadline) {
                    return false;
                }
                try {
                    Thread.sleep(20L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
    }

    private static String extractSessionId(String out) {
        int l = out.indexOf('[');
        int r = out.indexOf(']');
        if (l >= 0 && r > l) {
            return out.substring(l + 1, r).trim();
        }
        return "";
    }
}
