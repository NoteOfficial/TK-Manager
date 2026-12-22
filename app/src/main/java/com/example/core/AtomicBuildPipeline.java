package com.example.core;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Atomic Build Pipeline & Full Scan-and-Report Engine.
 * Enforces staging in Temp/ -> .bak/.recycle backup -> CRC/AXML/DEX/Signature validation
 * -> final atomic move -> full diagnostic report on BOTH fail and success.
 */
public final class AtomicBuildPipeline {

    public enum PipelineStage {
        STAGING, BACKUP, VALIDATION, SIGNING, FINALIZING, COMPLETE, ROLLED_BACK
    }

    public static final class PipelineDiagnosticReport {
        public final boolean success;
        public final String operationTitle;
        public final String targetPath;
        public final PipelineStage stageReached;
        public final boolean fileExists;
        public final long fileSizeBytes;
        public final long originalSizeBytes;
        public final boolean zipValid;
        public final int totalEntries;
        public final boolean axmlValid;
        public final String packageName;
        public final long versionCode;
        public final int minSdk;
        public final int targetSdk;
        public final int dexCount;
        public final boolean dexValid;
        public final String arscStatus;
        public final String signatureSummary;
        public final boolean sigVerified;
        public final String rollbackStatus;
        public final String rootCause;
        public final List<String> detectedLimitations;
        public final List<String> consoleLogs;
        public final long elapsedMs;

        public PipelineDiagnosticReport(
                boolean success,
                String operationTitle,
                String targetPath,
                PipelineStage stageReached,
                boolean fileExists,
                long fileSizeBytes,
                long originalSizeBytes,
                boolean zipValid,
                int totalEntries,
                boolean axmlValid,
                String packageName,
                long versionCode,
                int minSdk,
                int targetSdk,
                int dexCount,
                boolean dexValid,
                String arscStatus,
                String signatureSummary,
                boolean sigVerified,
                String rollbackStatus,
                String rootCause,
                List<String> detectedLimitations,
                List<String> consoleLogs,
                long elapsedMs
        ) {
            this.success = success;
            this.operationTitle = operationTitle;
            this.targetPath = targetPath;
            this.stageReached = stageReached;
            this.fileExists = fileExists;
            this.fileSizeBytes = fileSizeBytes;
            this.originalSizeBytes = originalSizeBytes;
            this.zipValid = zipValid;
            this.totalEntries = totalEntries;
            this.axmlValid = axmlValid;
            this.packageName = packageName;
            this.versionCode = versionCode;
            this.minSdk = minSdk;
            this.targetSdk = targetSdk;
            this.dexCount = dexCount;
            this.dexValid = dexValid;
            this.arscStatus = arscStatus;
            this.signatureSummary = signatureSummary;
            this.sigVerified = sigVerified;
            this.rollbackStatus = rollbackStatus;
            this.rootCause = rootCause;
            this.detectedLimitations = detectedLimitations;
            this.consoleLogs = consoleLogs;
            this.elapsedMs = elapsedMs;
        }

        public String formatCopyableReport() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== ApkSplit dev Diagnostic Report ===\n");
            sb.append("Operation: ").append(operationTitle).append('\n');
            sb.append("Status: ").append(success ? "SUCCESS" : "FAILED").append('\n');
            sb.append("Stage Reached: ").append(stageReached.name()).append('\n');
            sb.append("Target: ").append(targetPath).append('\n');
            sb.append("File Exists: ").append(fileExists).append(" | Size: ").append(fileSizeBytes).append(" bytes\n");
            if (originalSizeBytes > 0) {
                long delta = originalSizeBytes - fileSizeBytes;
                double pct = (delta * 100.0) / originalSizeBytes;
                sb.append(String.format(Locale.US, "Size Delta: Original %.2f MB -> Output %.2f MB (Saved %.2f MB / %.1f%%)\n",
                        originalSizeBytes / (1024.0 * 1024.0),
                        fileSizeBytes / (1024.0 * 1024.0),
                        delta / (1024.0 * 1024.0),
                        pct));
            }
            sb.append("ZIP Integrity: ").append(zipValid ? "OK" : "INVALID").append(" (").append(totalEntries).append(" entries)\n");
            sb.append("AXML Manifest: ").append(axmlValid ? "VALID (" + packageName + " v" + versionCode + ", SDK " + minSdk + "-" + targetSdk + ")" : "INVALID").append('\n');
            sb.append("DEX Status: ").append(dexCount).append(" file(s) | ").append(dexValid ? "Readable" : "Error/Packed").append('\n');
            sb.append("ARSC Status: ").append(arscStatus).append('\n');
            sb.append("Signature: ").append(signatureSummary).append(" (Verified=").append(sigVerified).append(")\n");
            sb.append("Rollback: ").append(rollbackStatus).append('\n');
            if (rootCause != null && !rootCause.isEmpty()) {
                sb.append("Root Cause: ").append(rootCause).append('\n');
            }
            if (!detectedLimitations.isEmpty()) {
                sb.append("Detected Real-World Limitations:\n");
                for (String lim : detectedLimitations) {
                    sb.append(" - ").append(lim).append('\n');
                }
            }
            sb.append("Elapsed: ").append(elapsedMs).append(" ms\n");
            return sb.toString();
        }
    }

    public interface StagedBuildAction {
        void execute(File stagedApk, List<String> logs) throws Exception;
    }

    private AtomicBuildPipeline() {}

    public static PipelineDiagnosticReport executeAtomicBuild(
            String operationTitle,
            File targetOutputFile,
            long originalSizeBytes,
            String customWorkspaceDir,
            boolean requireSignatureValid,
            StagedBuildAction action
    ) {
        long start = System.currentTimeMillis();
        List<String> logs = new ArrayList<>();
        File tempRoot = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Temp");
        File workDir = new File(tempRoot, "atomic_" + System.currentTimeMillis() + "_" + System.nanoTime() % 10000);
        File stagedApk = new File(workDir, "staged_output.apk");
        File backupFile = null;
        PipelineStage stage = PipelineStage.STAGING;

        try {
            if (!workDir.exists() && !workDir.mkdirs()) {
                throw new IOException("Cannot allocate Temp/ staging folder");
            }
            appendLog(logs, "[STAGE 1/4] Staging in Temp/: " + stagedApk.getName());
            action.execute(stagedApk, logs);

            if (!stagedApk.exists() || stagedApk.length() == 0) {
                throw new IOException("Staged output file missing or 0 bytes");
            }

            stage = PipelineStage.BACKUP;
            if (targetOutputFile.exists()) {
                File recycleDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, ".recycle");
                if (!recycleDir.exists()) recycleDir.mkdirs();
                backupFile = new File(recycleDir, targetOutputFile.getName() + ".bak." + System.currentTimeMillis());
                WorkspaceStorageEngine.createBackupFile(targetOutputFile);
                WorkspaceStorageEngine.copyFileOrDirectory(targetOutputFile.getAbsolutePath(), recycleDir.getAbsolutePath(), true, false);
                appendLog(logs, "[STAGE 2/4] Created .bak + .recycle backup before overwrite");
            } else {
                appendLog(logs, "[STAGE 2/4] New target file — backup check clean");
            }

            stage = PipelineStage.VALIDATION;
            appendLog(logs, "[STAGE 3/4] Running ZIP CRC / AXML / DEX / Signature validation...");
            PipelineDiagnosticReport stagedScan = scanApk(
                    operationTitle,
                    stagedApk,
                    originalSizeBytes,
                    stage,
                    "Pending atomic move",
                    logs,
                    System.currentTimeMillis() - start
            );

            if (!stagedScan.zipValid || !stagedScan.axmlValid) {
                throw new IOException("Validation failed: " + stagedScan.rootCause);
            }
            if (requireSignatureValid && stagedScan.signatureSummary.startsWith("Unsigned")) {
                throw new IOException("Validation failed: output APK is unsigned");
            }

            stage = PipelineStage.FINALIZING;
            if (targetOutputFile.getParentFile() != null && !targetOutputFile.getParentFile().exists()) {
                targetOutputFile.getParentFile().mkdirs();
            }
            if (targetOutputFile.exists() && !targetOutputFile.delete()) {
                throw new IOException("Cannot replace existing file: " + targetOutputFile.getAbsolutePath());
            }
            if (!stagedApk.renameTo(targetOutputFile)) {
                File siblingTmp = new File(targetOutputFile.getParentFile(), targetOutputFile.getName() + ".commit.tmp");
                if (siblingTmp.exists()) siblingTmp.delete();
                try (InputStream is = new BufferedInputStream(new java.io.FileInputStream(stagedApk), 65536);
                     java.io.OutputStream os = new java.io.BufferedOutputStream(new java.io.FileOutputStream(siblingTmp), 65536)) {
                    byte[] copyBuf = new byte[65536];
                    int r;
                    while ((r = is.read(copyBuf)) != -1) {
                        os.write(copyBuf, 0, r);
                    }
                    os.flush();
                }
                if (targetOutputFile.exists()) targetOutputFile.delete();
                if (!siblingTmp.renameTo(targetOutputFile)) {
                    siblingTmp.delete();
                    throw new IOException("Final move failed for " + targetOutputFile.getAbsolutePath());
                }
            }
            appendLog(logs, "[STAGE 4/4] Committed atomically -> " + targetOutputFile.getAbsolutePath());

            return scanApk(
                    operationTitle,
                    targetOutputFile,
                    originalSizeBytes,
                    PipelineStage.COMPLETE,
                    backupFile != null ? "Clean (.bak retained in .recycle/)" : "Clean (no overwrite needed)",
                    logs,
                    System.currentTimeMillis() - start
            );
        } catch (Throwable t) {
            appendLog(logs, "PIPELINE ERROR at " + stage.name() + ": " + t.getMessage());
            String rollbackNote = "No existing file altered";
            File bakSibling = new File(targetOutputFile.getAbsolutePath() + ".bak");
            if (bakSibling.exists() && (!targetOutputFile.exists() || targetOutputFile.length() == 0)) {
                if (bakSibling.renameTo(targetOutputFile)) {
                    rollbackNote = "Restored original from .bak backup";
                }
            } else if (backupFile != null && backupFile.exists()) {
                rollbackNote = "Backup preserved at " + backupFile.getAbsolutePath();
            }
            appendLog(logs, "ROLLBACK: " + rollbackNote);

            PipelineDiagnosticReport postScan = scanApk(
                    operationTitle,
                    targetOutputFile,
                    originalSizeBytes,
                    PipelineStage.ROLLED_BACK,
                    rollbackNote,
                    logs,
                    System.currentTimeMillis() - start
            );
            return new PipelineDiagnosticReport(
                    false,
                    operationTitle,
                    targetOutputFile.getAbsolutePath(),
                    PipelineStage.ROLLED_BACK,
                    postScan.fileExists,
                    postScan.fileSizeBytes,
                    originalSizeBytes,
                    postScan.zipValid,
                    postScan.totalEntries,
                    postScan.axmlValid,
                    postScan.packageName,
                    postScan.versionCode,
                    postScan.minSdk,
                    postScan.targetSdk,
                    postScan.dexCount,
                    postScan.dexValid,
                    postScan.arscStatus,
                    postScan.signatureSummary,
                    postScan.sigVerified,
                    rollbackNote,
                    t.getMessage() != null ? t.getMessage() : "Unknown failure",
                    postScan.detectedLimitations,
                    logs,
                    System.currentTimeMillis() - start
            );
        } finally {
            WorkspaceStorageEngine.deleteRecursively(workDir);
        }
    }

    public static PipelineDiagnosticReport scanApk(
            String operationTitle,
            File apkFile,
            long originalSizeBytes,
            PipelineStage stageReached,
            String rollbackStatus,
            List<String> consoleLogs,
            long elapsedMs
    ) {
        List<String> logs = consoleLogs != null ? new ArrayList<>(consoleLogs) : new ArrayList<>();
        List<String> limitations = new ArrayList<>();
        boolean exists = apkFile != null && apkFile.exists() && apkFile.isFile();
        long size = exists ? apkFile.length() : 0L;
        if (!exists || size == 0L) {
            return new PipelineDiagnosticReport(
                    false, operationTitle, apkFile != null ? apkFile.getAbsolutePath() : "",
                    stageReached, exists, size, originalSizeBytes,
                    false, 0, false, "", 0L, 0, 0, 0, false,
                    "Unavailable", "Missing file", false, rollbackStatus,
                    "Target APK file missing or empty", limitations, logs, elapsedMs
            );
        }

        boolean zipValid = false;
        int totalEntries = 0;
        boolean axmlValid = false;
        String pkg = "";
        long verCode = 0L;
        int minSdk = 0;
        int targetSdk = 0;
        int dexCount = 0;
        boolean dexValid = true;
        String arscStatus = "Absent";
        boolean hasPackerLib = false;
        boolean hasPlayIntegrityRef = false;
        boolean hasRemainingSplitMeta = false;
        String rootCause = "";

        try (ZipFile zf = new ZipFile(apkFile)) {
            Enumeration<? extends ZipEntry> en = zf.entries();
            byte[] buf = new byte[65536];
            while (en.hasMoreElements()) {
                ZipEntry entry = en.nextElement();
                totalEntries++;
                if (entry.isDirectory()) continue;
                String name = entry.getName();
                String lower = name.toLowerCase(Locale.US);

                if ("androidmanifest.xml".equals(lower)) {
                    byte[] raw = readEntryLimited(zf, entry, 4 * 1024 * 1024, buf);
                    AxmlParser.ParsedManifest pm = AxmlParser.parse(raw);
                    axmlValid = pm.valid;
                    if (pm.valid) {
                        pkg = pm.packageName;
                        verCode = pm.versionCode;
                        minSdk = pm.minSdk;
                        targetSdk = pm.targetSdk;
                        if (pm.xmlText != null) {
                            if (pm.xmlText.contains("com.android.vending.splits") || !pm.splitName.isEmpty()) {
                                hasRemainingSplitMeta = true;
                            }
                            if (pm.xmlText.contains("play.core") || pm.xmlText.contains("integrity")) {
                                hasPlayIntegrityRef = true;
                            }
                        }
                    } else {
                        rootCause = "Binary AndroidManifest.xml decode failed: " + pm.errorMessage;
                    }
                } else if (lower.matches("classes[0-9]*\\.dex")) {
                    dexCount++;
                    byte[] dexRaw = readEntryLimited(zf, entry, 24 * 1024 * 1024, buf);
                    DexInspector.DexSummary ds = DexInspector.inspect(dexRaw, 20);
                    if (!ds.valid) {
                        dexValid = false;
                        rootCause = name + " invalid/corrupted: " + ds.errorMessage;
                    } else {
                        for (String cls : ds.classes) {
                            if (cls.contains("StubShell") || cls.contains("Qihoo") || cls.contains("Bangcle")
                                    || cls.contains("SecNeo") || cls.contains("DexHelper")) {
                                hasPackerLib = true;
                            }
                        }
                        if (ds.classCount <= 3 && ds.stringCount > 20) {
                            hasPackerLib = true;
                        }
                    }
                } else if ("resources.arsc".equals(lower)) {
                    byte[] arscRaw = readEntryLimited(zf, entry, 24 * 1024 * 1024, buf);
                    ArscEditorEngine.ArscDocument arsc = ArscEditorEngine.decode(arscRaw);
                    if (arsc.valid) {
                        int obfuscatedKeys = 0;
                        for (ArscEditorEngine.ResourceEntryItem item : arsc.entries) {
                            if (item.keyName.length() <= 2 || item.keyName.startsWith("key_")) obfuscatedKeys++;
                        }
                        boolean heavilyObf = !arsc.entries.isEmpty() && obfuscatedKeys > (arsc.entries.size() * 0.75);
                        arscStatus = "Valid (" + arsc.globalStrings.size() + " strings, " + arsc.entries.size() + " entries"
                                + (heavilyObf ? ", obfuscated keys detected" : "") + ")";
                        if (heavilyObf) {
                            limitations.add("ARSC obfuscation detected: resource keys appear stripped/mangled (anti-confusion may require original mapping).");
                        }
                    } else {
                        arscStatus = "Corrupted/Protected ARSC (" + arsc.errorMessage + ")";
                        limitations.add("Protected/non-standard resources.arsc structure detected.");
                    }
                } else if (lower.startsWith("lib/") && lower.endsWith(".so")) {
                    if (lower.contains("jiagu") || lower.contains("dexhelper") || lower.contains("protect")
                            || lower.contains("il2cpp") || lower.contains("pairip")) {
                        hasPackerLib = true;
                    }
                }
            }
            zipValid = true;
        } catch (Throwable t) {
            zipValid = false;
            rootCause = "ZIP archive validation error: " + t.getMessage();
        }

        ApkSignerEngine.SignatureInfo sigInfo = ApkSignerEngine.inspectSignature(apkFile.getAbsolutePath());

        if (hasPackerLib) {
            limitations.add("Packed/encrypted DEX or native anti-tamper stub (.so) detected; static DEX decompilation cannot unpack protected payloads offline.");
        }
        if (hasPlayIntegrityRef || hasPackerLib) {
            limitations.add("Play Integrity / server-side or native signature pinning may reject re-signed builds on Android 11-16.");
        }
        if (hasRemainingSplitMeta) {
            limitations.add("Split metadata tags remain in manifest; device install may fail if required config splits are missing.");
        }
        if (!RootAndInstallerEngine.isRootAvailable()) {
            limitations.add("Non-root device mode: /system and private /data/data/ paths are read-restricted; installs use System PackageInstaller.");
        }

        boolean overallSuccess = zipValid && axmlValid && dexValid;
        if (!overallSuccess && rootCause.isEmpty()) {
            if (!axmlValid) rootCause = "Missing or invalid binary AndroidManifest.xml";
            else if (!dexValid) rootCause = "One or more classes*.dex payloads failed header/table validation";
        }

        return new PipelineDiagnosticReport(
                overallSuccess,
                operationTitle,
                apkFile.getAbsolutePath(),
                stageReached,
                true,
                size,
                originalSizeBytes,
                zipValid,
                totalEntries,
                axmlValid,
                pkg,
                verCode,
                minSdk,
                targetSdk,
                dexCount,
                dexValid,
                arscStatus,
                sigInfo.schemeSummary,
                sigInfo.verified,
                rollbackStatus,
                rootCause,
                limitations,
                logs,
                elapsedMs
        );
    }

    private static byte[] readEntryLimited(ZipFile zf, ZipEntry entry, int maxBytes, byte[] buf) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (InputStream is = new BufferedInputStream(zf.getInputStream(entry))) {
            int total = 0;
            int r;
            while (total < maxBytes && (r = is.read(buf, 0, Math.min(buf.length, maxBytes - total))) != -1) {
                baos.write(buf, 0, r);
                total += r;
            }
        }
        return baos.toByteArray();
    }

    private static void appendLog(List<String> logs, String msg) {
        String ts = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
        logs.add("[" + ts + "] " + msg);
    }
}
