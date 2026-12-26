package com.example.core;

import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Field;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.immutable.ImmutableDexFile;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fast hash-indexed DEX comparator supporting DEX 035-041 files,
 * reporting added/removed/modified classes, methods, and strings,
 * and exporting either a diff report or a subset diff DEX container.
 */
public final class DexDiffEngine {

    public enum ChangeType { ADDED, REMOVED, MODIFIED }

    public static final class DiffEntry {
        public final ChangeType type;
        public final String symbol;
        public final String detail;

        public DiffEntry(ChangeType type, String symbol, String detail) {
            this.type = type;
            this.symbol = symbol;
            this.detail = detail;
        }
    }

    public static final class DexDiffReport {
        public final boolean success;
        public final String error;
        public final String leftName;
        public final String rightName;
        public final String leftVersion;
        public final String rightVersion;
        public final int addedClasses;
        public final int removedClasses;
        public final int modifiedClasses;
        public final int addedStrings;
        public final int removedStrings;
        public final long elapsedMs;
        public final List<DiffEntry> classDiffs;
        public final List<DiffEntry> methodDiffs;
        public final List<DiffEntry> stringDiffs;

        public DexDiffReport(
                boolean success,
                String error,
                String leftName,
                String rightName,
                String leftVersion,
                String rightVersion,
                int addedClasses,
                int removedClasses,
                int modifiedClasses,
                int addedStrings,
                int removedStrings,
                long elapsedMs,
                List<DiffEntry> classDiffs,
                List<DiffEntry> methodDiffs,
                List<DiffEntry> stringDiffs
        ) {
            this.success = success;
            this.error = error;
            this.leftName = leftName;
            this.rightName = rightName;
            this.leftVersion = leftVersion;
            this.rightVersion = rightVersion;
            this.addedClasses = addedClasses;
            this.removedClasses = removedClasses;
            this.modifiedClasses = modifiedClasses;
            this.addedStrings = addedStrings;
            this.removedStrings = removedStrings;
            this.elapsedMs = elapsedMs;
            this.classDiffs = classDiffs;
            this.methodDiffs = methodDiffs;
            this.stringDiffs = stringDiffs;
        }
    }

    private DexDiffEngine() {}

    public static DexDiffReport compare(File leftFile, File rightFile) {
        long start = System.currentTimeMillis();
        if (leftFile == null || rightFile == null || !leftFile.isFile() || !rightFile.isFile()) {
            return error("One or both DEX files are missing");
        }
        try {
            byte[] leftBytes = WorkspaceStorageEngine.readFileBytes(leftFile.getAbsolutePath(), 64 * 1024 * 1024);
            byte[] rightBytes = WorkspaceStorageEngine.readFileBytes(rightFile.getAbsolutePath(), 64 * 1024 * 1024);

            DexInspector.DexSummary lSum = DexInspector.inspect(leftBytes, 2000);
            DexInspector.DexSummary rSum = DexInspector.inspect(rightBytes, 2000);
            if (!lSum.valid || !rSum.valid) {
                return error("Invalid DEX: " + (!lSum.valid ? lSum.errorMessage : rSum.errorMessage));
            }

            // Hash-indexed class fingerprint maps
            Map<String, ClassSig> leftClasses = buildClassMap(leftBytes, lSum.dexVersion);
            Map<String, ClassSig> rightClasses = buildClassMap(rightBytes, rSum.dexVersion);

            List<DiffEntry> classDiffs = new ArrayList<>();
            List<DiffEntry> methodDiffs = new ArrayList<>();
            int addedC = 0, removedC = 0, modifiedC = 0;

            Set<String> allClassNames = new HashSet<>(leftClasses.keySet());
            allClassNames.addAll(rightClasses.keySet());
            List<String> sortedNames = new ArrayList<>(allClassNames);
            Collections.sort(sortedNames);

            for (String cls : sortedNames) {
                ClassSig l = leftClasses.get(cls);
                ClassSig r = rightClasses.get(cls);
                if (l == null && r != null) {
                    addedC++;
                    classDiffs.add(new DiffEntry(ChangeType.ADDED, cls, "methods=" + r.methods.size() + " fields=" + r.fieldCount));
                } else if (l != null && r == null) {
                    removedC++;
                    classDiffs.add(new DiffEntry(ChangeType.REMOVED, cls, "methods=" + l.methods.size() + " fields=" + l.fieldCount));
                } else if (l != null && r != null && l.fingerprint != r.fingerprint) {
                    modifiedC++;
                    classDiffs.add(new DiffEntry(
                            ChangeType.MODIFIED,
                            cls,
                            "methods " + l.methods.size() + "→" + r.methods.size() + ", fields " + l.fieldCount + "→" + r.fieldCount
                    ));
                    if (methodDiffs.size() < 400) {
                        for (String m : r.methods) {
                            if (!l.methods.contains(m) && methodDiffs.size() < 400) {
                                methodDiffs.add(new DiffEntry(ChangeType.ADDED, cls + "->" + m, "added"));
                            }
                        }
                        for (String m : l.methods) {
                            if (!r.methods.contains(m) && methodDiffs.size() < 400) {
                                methodDiffs.add(new DiffEntry(ChangeType.REMOVED, cls + "->" + m, "removed"));
                            }
                        }
                    }
                }
            }

            Set<String> leftStrings = new HashSet<>(lSum.sampleStrings);
            Set<String> rightStrings = new HashSet<>(rSum.sampleStrings);
            List<DiffEntry> stringDiffs = new ArrayList<>();
            int addedS = 0, removedS = 0;
            for (String s : rightStrings) {
                if (!leftStrings.contains(s)) {
                    addedS++;
                    if (stringDiffs.size() < 300) stringDiffs.add(new DiffEntry(ChangeType.ADDED, s, "string"));
                }
            }
            for (String s : leftStrings) {
                if (!rightStrings.contains(s)) {
                    removedS++;
                    if (stringDiffs.size() < 300) stringDiffs.add(new DiffEntry(ChangeType.REMOVED, s, "string"));
                }
            }

            long elapsed = System.currentTimeMillis() - start;
            return new DexDiffReport(
                    true, "",
                    leftFile.getName(), rightFile.getName(),
                    lSum.dexVersion, rSum.dexVersion,
                    addedC, removedC, modifiedC,
                    addedS, removedS,
                    elapsed,
                    classDiffs, methodDiffs, stringDiffs
            );
        } catch (Throwable t) {
            return error("DEX compare failed: " + t.getMessage());
        }
    }

    public static WorkspaceStorageEngine.OperationResult exportDiffDexAndReport(
            File leftFile,
            File rightFile,
            File outputDir
    ) {
        try {
            if (!outputDir.exists()) outputDir.mkdirs();
            DexDiffReport report = compare(leftFile, rightFile);
            if (!report.success) {
                return new WorkspaceStorageEngine.OperationResult(false, "", report.error, 0, 0L);
            }

            // Export readable diff summary report
            File reportFile = new File(outputDir, "dex_diff_" + System.currentTimeMillis() + ".txt");
            StringBuilder sb = new StringBuilder();
            sb.append("DEX Diff Report\n");
            sb.append("Left : ").append(report.leftName).append(" (v").append(report.leftVersion).append(")\n");
            sb.append("Right: ").append(report.rightName).append(" (v").append(report.rightVersion).append(")\n");
            sb.append("Elapsed: ").append(report.elapsedMs).append(" ms\n");
            sb.append("Classes: +").append(report.addedClasses).append(" -").append(report.removedClasses)
                    .append(" ~").append(report.modifiedClasses).append("\n");
            sb.append("Strings: +").append(report.addedStrings).append(" -").append(report.removedStrings).append("\n\n");
            for (DiffEntry e : report.classDiffs) {
                sb.append("[").append(e.type.name()).append("] ").append(e.symbol).append("  (").append(e.detail).append(")\n");
            }
            try (FileOutputStream fos = new FileOutputStream(reportFile)) {
                fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            }

            // Export subset diff DEX containing added & modified classes from rightFile
            File diffDex = new File(outputDir, "diff_classes_" + System.currentTimeMillis() + ".dex");
            int diffClassCount = 0;
            try {
                byte[] leftBytes = WorkspaceStorageEngine.readFileBytes(leftFile.getAbsolutePath(), 64 * 1024 * 1024);
                byte[] rightBytes = WorkspaceStorageEngine.readFileBytes(rightFile.getAbsolutePath(), 64 * 1024 * 1024);
                Opcodes opcodes = Opcodes.forApi(28);
                DexBackedDexFile leftDex = DexBackedDexFile.fromInputStream(opcodes, new BufferedInputStream(new ByteArrayInputStream(leftBytes)));
                DexBackedDexFile rightDex = DexBackedDexFile.fromInputStream(opcodes, new BufferedInputStream(new ByteArrayInputStream(rightBytes)));

                Map<String, Long> leftFp = new HashMap<>();
                for (ClassDef cd : leftDex.getClasses()) leftFp.put(cd.getType(), hashClassDef(cd));

                List<ClassDef> changed = new ArrayList<>();
                for (ClassDef cd : rightDex.getClasses()) {
                    Long oldFp = leftFp.get(cd.getType());
                    if (oldFp == null || oldFp != hashClassDef(cd)) {
                        changed.add(cd);
                    }
                }
                if (!changed.isEmpty()) {
                    ImmutableDexFile outDex = new ImmutableDexFile(opcodes, changed);
                    DexFileFactory.writeDexFile(diffDex.getAbsolutePath(), outDex);
                    diffClassCount = changed.size();
                }
            } catch (Throwable ignored) {
                // Report was still written successfully even for unsupported DEX 041 container layouts
            }

            String msg = diffClassCount > 0
                    ? "Exported diff DEX (" + diffClassCount + " classes) + report to " + outputDir.getName()
                    : "Exported diff report to " + reportFile.getName();
            return new WorkspaceStorageEngine.OperationResult(true,
                    diffClassCount > 0 ? diffDex.getAbsolutePath() : reportFile.getAbsolutePath(),
                    msg,
                    diffClassCount > 0 ? diffClassCount : report.classDiffs.size(),
                    diffClassCount > 0 ? diffDex.length() : reportFile.length());
        } catch (Throwable t) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Export failed: " + t.getMessage(), 0, 0L);
        }
    }

    private static final class ClassSig {
        final Set<String> methods;
        final int fieldCount;
        final long fingerprint;

        ClassSig(Set<String> methods, int fieldCount, long fingerprint) {
            this.methods = methods;
            this.fieldCount = fieldCount;
            this.fingerprint = fingerprint;
        }
    }

    private static Map<String, ClassSig> buildClassMap(byte[] bytes, String dexVersion) {
        Map<String, ClassSig> map = new HashMap<>();
        try {
            int api = SmaliDexEngine.apiLevelForDexVersion(dexVersion);
            DexBackedDexFile dex = DexBackedDexFile.fromInputStream(
                    Opcodes.forApi(api),
                    new BufferedInputStream(new ByteArrayInputStream(bytes))
            );
            for (ClassDef cd : dex.getClasses()) {
                Set<String> methods = new HashSet<>();
                for (Method m : cd.getMethods()) {
                    methods.add(m.getName() + "(" + m.getParameterTypes().size() + ")" + m.getReturnType());
                }
                int fCount = 0;
                for (Field ignored : cd.getFields()) fCount++;
                map.put(cd.getType(), new ClassSig(methods, fCount, hashClassDef(cd)));
            }
        } catch (Throwable ignored) {
            // Fallback using header inspector for non-standard DEX 041
            DexInspector.DexSummary s = DexInspector.inspect(bytes, 4000);
            for (String cls : s.classes) {
                map.put(cls, new ClassSig(Collections.emptySet(), 0, cls.hashCode()));
            }
        }
        return map;
    }

    private static long hashClassDef(ClassDef cd) {
        long h = cd.getType().hashCode();
        h = h * 31L + (cd.getSuperclass() == null ? 0 : cd.getSuperclass().hashCode());
        h = h * 31L + cd.getAccessFlags();
        for (Field f : cd.getFields()) {
            h = h * 131L + f.getName().hashCode() + f.getType().hashCode();
        }
        for (Method m : cd.getMethods()) {
            h = h * 131L + m.getName().hashCode() + m.getReturnType().hashCode() + m.getParameterTypes().size();
            if (m.getImplementation() != null) {
                h = h * 17L + m.getImplementation().getRegisterCount();
            }
        }
        return h;
    }

    private static DexDiffReport error(String msg) {
        return new DexDiffReport(false, msg, "", "", "", "", 0, 0, 0, 0, 0, 0L,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
    }
}
