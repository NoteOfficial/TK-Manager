package com.example.core;

import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

/**
 * Pure-Java stateful shell session engine for TK Manager's built-in Terminal Simulator.
 * Preserves current working directory across commands (handles cd, cd .., cd ~, cd -),
 * tracks previous directory, supports optional root (su) execution mode, and enforces
 * API 24+ compatible execution timeouts and output size caps.
 */
public final class TerminalSessionEngine {

    private static final int MAX_OUTPUT_CHARS = 64_000;
    private static final long TIMEOUT_MS = 12_000L;

    public static final class ExecResult {
        public final int exitCode;
        public final String output;
        public final String cwd;
        public final boolean usedRoot;

        public ExecResult(int exitCode, String output, String cwd, boolean usedRoot) {
            this.exitCode = exitCode;
            this.output = output;
            this.cwd = cwd;
            this.usedRoot = usedRoot;
        }
    }

    private final String defaultHomeDir;
    private String currentDir;
    private String previousDir;

    public TerminalSessionEngine(String initialDir, String defaultHomeDir) {
        this.defaultHomeDir = validDirOrFallback(defaultHomeDir, "/storage/emulated/0");
        this.currentDir = validDirOrFallback(initialDir, this.defaultHomeDir);
        this.previousDir = this.currentDir;
    }

    public synchronized String getCurrentDir() {
        return currentDir;
    }

    public synchronized void setCurrentDir(String path) {
        File f = new File(path);
        if (f.exists() && f.isDirectory()) {
            previousDir = currentDir;
            currentDir = safeCanonical(f);
        }
    }

    public ExecResult execute(String rawCommand, boolean useRootMode, boolean rootAvailable) {
        String cmd = rawCommand == null ? "" : rawCommand.trim();
        String cwdSnap;
        synchronized (this) {
            cwdSnap = currentDir;
        }
        if (cmd.isEmpty()) {
            return new ExecResult(0, "", cwdSnap, false);
        }

        // Handle built-in stateful directory changes so cwd persists across commands
        if (cmd.equals("cd") || cmd.startsWith("cd ")) {
            return handleCd(cmd, cwdSnap);
        }
        if (cmd.equals("pwd")) {
            return new ExecResult(0, cwdSnap, cwdSnap, false);
        }

        boolean effectiveRoot = rootAvailable && (useRootMode || cmd.startsWith("su "));
        String actualCmd = cmd.startsWith("su ") ? cmd.substring(3).trim() : cmd;
        if (actualCmd.isEmpty()) {
            return new ExecResult(0, "", cwdSnap, effectiveRoot);
        }

        // Preserve cwd across compound commands that end with `cd`, via marker
        final String marker = "__TK_CWD__";
        String wrapped = actualCmd + "\n__tk_rc=$?\necho " + marker + ":$PWD\nexit $__tk_rc";

        File workDir = new File(cwdSnap);
        if (!workDir.exists() || !workDir.isDirectory()) {
            workDir = new File(defaultHomeDir);
        }

        ProcessBuilder pb = effectiveRoot
                ? new ProcessBuilder("su", "-c", wrapped)
                : new ProcessBuilder("sh", "-c", wrapped);
        pb.directory(workDir);
        pb.redirectErrorStream(true);

        Process proc = null;
        try {
            proc = pb.start();
            final Process pRef = proc;
            final StringBuilder outBuf = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(pRef.getInputStream()))) {
                    char[] buf = new char[4096];
                    int n;
                    while ((n = br.read(buf)) != -1 && outBuf.length() < MAX_OUTPUT_CHARS) {
                        outBuf.append(buf, 0, n);
                    }
                } catch (Throwable ignored) {}
            }, "tk-term-read");
            reader.setDaemon(true);
            reader.start();

            boolean finished = awaitProcess(proc, TIMEOUT_MS);
            if (!finished) {
                killProcess(proc);
                return new ExecResult(-1, outBuf.toString().trim() + "\n[Timed out after 12s]", cwdSnap, effectiveRoot);
            }
            reader.join(1500L);

            String rawOut = outBuf.toString();
            String nextCwd = cwdSnap;
            int markerIdx = rawOut.lastIndexOf(marker + ":");
            if (markerIdx >= 0) {
                String after = rawOut.substring(markerIdx + marker.length() + 1).trim();
                int nl = after.indexOf('\n');
                String candidate = (nl >= 0 ? after.substring(0, nl) : after).trim();
                if (!candidate.isEmpty() && new File(candidate).isDirectory()) {
                    nextCwd = candidate;
                    synchronized (this) {
                        if (!nextCwd.equals(currentDir)) {
                            previousDir = currentDir;
                            currentDir = nextCwd;
                        }
                    }
                }
                rawOut = rawOut.substring(0, markerIdx);
            }
            return new ExecResult(proc.exitValue(), rawOut.trim(), nextCwd, effectiveRoot);
        } catch (Throwable ex) {
            if (proc != null) killProcess(proc);
            return new ExecResult(-1, ex.getMessage() != null ? ex.getMessage() : "Execution error", cwdSnap, effectiveRoot);
        }
    }

    private ExecResult handleCd(String cmd, String cwdSnap) {
        String arg = cmd.equals("cd") ? "~" : cmd.substring(3).trim();
        // Strip matching quotes
        if ((arg.startsWith("\"") && arg.endsWith("\"")) || (arg.startsWith("'") && arg.endsWith("'"))) {
            if (arg.length() >= 2) arg = arg.substring(1, arg.length() - 1);
        }

        File target;
        synchronized (this) {
            if (arg.isEmpty() || arg.equals("~")) {
                target = new File(defaultHomeDir);
            } else if (arg.equals("-")) {
                target = new File(previousDir);
            } else if (arg.startsWith("/")) {
                target = new File(arg);
            } else {
                target = new File(currentDir, arg);
            }
        }

        if (!target.exists()) {
            return new ExecResult(1, "cd: no such file or directory: " + arg, cwdSnap, false);
        }
        if (!target.isDirectory()) {
            return new ExecResult(1, "cd: not a directory: " + arg, cwdSnap, false);
        }

        String resolved = safeCanonical(target);
        synchronized (this) {
            previousDir = currentDir;
            currentDir = resolved;
        }
        return new ExecResult(0, arg.equals("-") ? resolved : "", resolved, false);
    }

    private static boolean awaitProcess(Process proc, long timeoutMs) throws InterruptedException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
        }
        Thread waiter = new Thread(() -> {
            try {
                proc.waitFor();
            } catch (InterruptedException ignored) {}
        }, "tk-term-wait");
        waiter.setDaemon(true);
        waiter.start();
        waiter.join(timeoutMs);
        return !waiter.isAlive();
    }

    private static void killProcess(Process proc) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            proc.destroyForcibly();
        } else {
            proc.destroy();
        }
    }

    private static String validDirOrFallback(String preferred, String fallback) {
        if (preferred != null && !preferred.trim().isEmpty()) {
            File f = new File(preferred.trim());
            if (f.exists() && f.isDirectory()) return safeCanonical(f);
        }
        File fb = new File(fallback);
        if (fb.exists() && fb.isDirectory()) return safeCanonical(fb);
        return "/";
    }

    private static String safeCanonical(File f) {
        try {
            return f.getCanonicalPath();
        } catch (Throwable ignored) {
            return f.getAbsolutePath();
        }
    }
}
