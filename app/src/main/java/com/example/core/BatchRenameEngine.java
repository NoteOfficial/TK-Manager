package com.example.core;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Multi-file batch rename engine with conflict resolution for swapped names (A<->B)
 * and cyclic renames (A->B->C->A) using two-phase UUID temporary staging.
 */
public final class BatchRenameEngine {

    public static final class RenamePair {
        public final String sourcePath;
        public final String oldName;
        public final String newName;
        public final boolean conflict; // true if collides with an external non-participating file
        public final boolean swapOrCycle; // true if target belongs to another item in the same batch

        public RenamePair(String sourcePath, String oldName, String newName, boolean conflict, boolean swapOrCycle) {
            this.sourcePath = sourcePath;
            this.oldName = oldName;
            this.newName = newName;
            this.conflict = conflict;
            this.swapOrCycle = swapOrCycle;
        }
    }

    public static final class BatchResult {
        public final boolean success;
        public final int renamedCount;
        public final int swapStages;
        public final String message;

        public BatchResult(boolean success, int renamedCount, int swapStages, String message) {
            this.success = success;
            this.renamedCount = renamedCount;
            this.swapStages = swapStages;
            this.message = message;
        }
    }

    private BatchRenameEngine() {}

    public static List<RenamePair> previewPattern(
            List<File> files,
            String pattern,
            String findText,
            String replaceText,
            int startIndex
    ) {
        List<RenamePair> out = new ArrayList<>();
        if (files == null || files.isEmpty()) return out;

        Set<String> sourceLowerNames = new HashSet<>();
        Map<String, Integer> targetCounts = new HashMap<>();
        List<String> proposedNames = new ArrayList<>(files.size());

        for (File f : files) {
            sourceLowerNames.add(f.getName().toLowerCase(Locale.US));
        }

        for (int i = 0; i < files.size(); i++) {
            File f = files.get(i);
            String fullName = f.getName();
            String base = fullName;
            String ext = "";
            if (f.isFile()) {
                int dot = fullName.lastIndexOf('.');
                if (dot > 0) {
                    base = fullName.substring(0, dot);
                    ext = fullName.substring(dot + 1);
                }
            }
            String next;
            if (pattern != null && !pattern.trim().isEmpty()) {
                int num = startIndex + i;
                next = pattern.trim()
                        .replace("{name}", base)
                        .replace("{ext}", ext)
                        .replace("{index}", String.valueOf(num))
                        .replace("{index2}", String.format(Locale.US, "%02d", num))
                        .replace("{index3}", String.format(Locale.US, "%03d", num));
                if (next.endsWith(".")) next = next.substring(0, next.length() - 1);
            } else {
                next = fullName;
            }
            if (findText != null && !findText.isEmpty()) {
                next = next.replace(findText, replaceText == null ? "" : replaceText);
            }
            next = next.replaceAll("[\\\\/:*?\"<>|\\0]", "_").trim();
            if (next.isEmpty()) next = fullName;
            proposedNames.add(next);
            targetCounts.put(next.toLowerCase(Locale.US), targetCounts.getOrDefault(next.toLowerCase(Locale.US), 0) + 1);
        }

        for (int i = 0; i < files.size(); i++) {
            File f = files.get(i);
            String targetName = proposedNames.get(i);
            String lowerTarget = targetName.toLowerCase(Locale.US);
            String lowerOld = f.getName().toLowerCase(Locale.US);
            boolean dupInBatch = targetCounts.getOrDefault(lowerTarget, 0) > 1;
            File parent = f.getParentFile();
            boolean existsExternal = parent != null
                    && new File(parent, targetName).exists()
                    && !sourceLowerNames.contains(lowerTarget);
            boolean swapOrCycle = !lowerTarget.equals(lowerOld) && sourceLowerNames.contains(lowerTarget);
            out.add(new RenamePair(f.getAbsolutePath(), f.getName(), targetName, dupInBatch || existsExternal, swapOrCycle));
        }
        return out;
    }

    public static BatchResult executeSwapSafe(List<RenamePair> pairs) {
        if (pairs == null || pairs.isEmpty()) {
            return new BatchResult(false, 0, 0, "No items to rename");
        }
        List<RenamePair> active = new ArrayList<>();
        for (RenamePair p : pairs) {
            if (p.conflict) {
                return new BatchResult(false, 0, 0, "Resolve naming conflict for: " + p.newName);
            }
            if (!p.oldName.equals(p.newName)) {
                active.add(p);
            }
        }
        if (active.isEmpty()) {
            return new BatchResult(true, 0, 0, "No names changed");
        }

        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        List<File[]> staged = new ArrayList<>(); // [tempFile, originalFile, finalFile]
        try {
            // Phase 1: Stage every participating file to a unique temporary UUID name
            for (int i = 0; i < active.size(); i++) {
                RenamePair p = active.get(i);
                File src = new File(p.sourcePath);
                File parent = src.getParentFile();
                if (!src.exists() || parent == null) {
                    throw new IllegalStateException("Missing file: " + p.oldName);
                }
                File tmp = new File(parent, ".tkrn_" + token + "_" + i);
                if (!src.renameTo(tmp)) {
                    throw new IllegalStateException("Failed staging " + p.oldName);
                }
                staged.add(new File[]{tmp, src, new File(parent, p.newName)});
            }

            // Phase 2: Move from temporary UUID names to final target names
            int done = 0;
            for (File[] trio : staged) {
                File tmp = trio[0];
                File dst = trio[2];
                if (!tmp.renameTo(dst)) {
                    throw new IllegalStateException("Failed finalizing " + dst.getName());
                }
                done++;
            }
            // Invalidate directory cache for affected parents
            Set<String> parents = new HashSet<>();
            for (RenamePair p : active) {
                File pf = new File(p.sourcePath).getParentFile();
                if (pf != null && parents.add(pf.getAbsolutePath())) {
                    TkTurboEngine.invalidateDirectory(pf.getAbsolutePath());
                }
            }
            int cycles = 0;
            for (RenamePair p : active) if (p.swapOrCycle) cycles++;
            String msg = cycles > 0
                    ? "Renamed " + done + " file(s) (" + cycles + " swap/cycle conflict(s) resolved)"
                    : "Renamed " + done + " file(s)";
            return new BatchResult(true, done, cycles, msg);
        } catch (Exception e) {
            // Best-effort rollback of any staged temp files back to original names
            for (File[] trio : staged) {
                if (trio[0].exists() && !trio[1].exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    trio[0].renameTo(trio[1]);
                }
            }
            return new BatchResult(false, 0, 0, "Batch rename failed (rolled back): " + e.getMessage());
        }
    }
}
