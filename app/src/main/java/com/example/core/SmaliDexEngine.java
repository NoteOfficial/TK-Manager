package com.example.core;

import com.android.tools.smali.baksmali.Adaptors.ClassDefinition;
import com.android.tools.smali.baksmali.Baksmali;
import com.android.tools.smali.baksmali.BaksmaliOptions;
import com.android.tools.smali.baksmali.formatter.BaksmaliWriter;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.DexFile;
import com.android.tools.smali.dexlib2.iface.Field;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction21c;
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction31c;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.iface.reference.StringReference;
import com.android.tools.smali.dexlib2.iface.value.EncodedValue;
import com.android.tools.smali.dexlib2.iface.value.StringEncodedValue;
import com.android.tools.smali.dexlib2.immutable.ImmutableDexFile;
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21c;
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction31c;
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference;
import com.android.tools.smali.dexlib2.immutable.value.ImmutableStringEncodedValue;
import com.android.tools.smali.dexlib2.rewriter.DexRewriter;
import com.android.tools.smali.dexlib2.rewriter.InstructionRewriter;
import com.android.tools.smali.dexlib2.rewriter.Rewriter;
import com.android.tools.smali.dexlib2.rewriter.RewriterModule;
import com.android.tools.smali.dexlib2.rewriter.Rewriters;
import com.android.tools.smali.smali.Smali;
import com.android.tools.smali.smali.SmaliOptions;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.Adler32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Full DEX & Smali engine backed by Google Android Tools dexlib2, smali, and baksmali.
 */
public final class SmaliDexEngine {

    public static final int DEX_METHOD_LIMIT = 65535;

    public enum SearchScope {
        SMALI, CLASS, FIELD, METHOD, STRING, INTEGER
    }

    public static final class CompilationOpts {
        public final int apiLevel; // e.g. 21..35 mapped from dex 035-039
        public final boolean stripSource;
        public final boolean stripLine;
        public final boolean stripParam;
        public final boolean stripPrologue;
        public final boolean stripLocal;

        public CompilationOpts(int apiLevel, boolean stripSource, boolean stripLine,
                               boolean stripParam, boolean stripPrologue, boolean stripLocal) {
            this.apiLevel = apiLevel;
            this.stripSource = stripSource;
            this.stripLine = stripLine;
            this.stripParam = stripParam;
            this.stripPrologue = stripPrologue;
            this.stripLocal = stripLocal;
        }
    }

    public static final class DexClassInfo {
        public final String descriptor;
        public final String packageName;
        public final String simpleName;
        public final int methodCount;
        public final int fieldCount;

        public DexClassInfo(String descriptor, String packageName, String simpleName, int methodCount, int fieldCount) {
            this.descriptor = descriptor;
            this.packageName = packageName;
            this.simpleName = simpleName;
            this.methodCount = methodCount;
            this.fieldCount = fieldCount;
        }
    }

    public static final class DexModelInfo {
        public final boolean valid;
        public final String errorMessage;
        public final String dexVersion;
        public final int classCount;
        public final int methodCount;
        public final int fieldCount;
        public final int stringCount;
        public final List<DexClassInfo> classes;
        public final List<String> strings;
        public final Map<String, Integer> poolStats;

        public DexModelInfo(
                boolean valid,
                String errorMessage,
                String dexVersion,
                int classCount,
                int methodCount,
                int fieldCount,
                int stringCount,
                List<DexClassInfo> classes,
                List<String> strings,
                Map<String, Integer> poolStats
        ) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.dexVersion = dexVersion;
            this.classCount = classCount;
            this.methodCount = methodCount;
            this.fieldCount = fieldCount;
            this.stringCount = stringCount;
            this.classes = classes;
            this.strings = strings;
            this.poolStats = poolStats;
        }
    }

    public static final class SearchHit {
        public final String classDescriptor;
        public final String location;
        public final String preview;

        public SearchHit(String classDescriptor, String location, String preview) {
            this.classDescriptor = classDescriptor;
            this.location = location;
            this.preview = preview;
        }
    }

    public static final class SyntaxCheckResult {
        public final boolean valid;
        public final int methodOpenCount;
        public final int methodCloseCount;
        public final List<String> diagnostics;

        public SyntaxCheckResult(boolean valid, int methodOpenCount, int methodCloseCount, List<String> diagnostics) {
            this.valid = valid;
            this.methodOpenCount = methodOpenCount;
            this.methodCloseCount = methodCloseCount;
            this.diagnostics = diagnostics;
        }
    }

    public static final class DexWriteResult {
        public final boolean success;
        public final byte[] dexBytes;
        public final int totalMethodRefs;
        public final String message;

        public DexWriteResult(boolean success, byte[] dexBytes, int totalMethodRefs, String message) {
            this.success = success;
            this.dexBytes = dexBytes;
            this.totalMethodRefs = totalMethodRefs;
            this.message = message;
        }
    }

    private SmaliDexEngine() {}

    private static volatile long sCachedDexFingerprint = 0L;
    private static volatile int sCachedDexLength = -1;
    private static volatile int sCachedDexApi = -1;
    private static volatile java.lang.ref.SoftReference<DexBackedDexFile> sCachedDexRef = null;
    private static final Object DEX_CACHE_LOCK = new Object();

    private static long computeQuickFingerprint(byte[] dexBytes) {
        long h = dexBytes.length;
        int sigOffset = Math.min(dexBytes.length, 32);
        for (int i = 0; i < sigOffset; i++) {
            h = h * 31L + (dexBytes[i] & 0xFF);
        }
        int step = Math.max(1, dexBytes.length / 64);
        for (int i = 32; i < dexBytes.length; i += step) {
            h = h * 131L + (dexBytes[i] & 0xFF);
        }
        return h;
    }

    private static DexBackedDexFile getOrParseDex(byte[] dexBytes, int apiLevel) throws Exception {
        long fp = computeQuickFingerprint(dexBytes);
        synchronized (DEX_CACHE_LOCK) {
            DexBackedDexFile cached = sCachedDexRef != null ? sCachedDexRef.get() : null;
            if (cached != null && sCachedDexLength == dexBytes.length
                    && sCachedDexFingerprint == fp && sCachedDexApi == apiLevel) {
                return cached;
            }
        }
        DexBackedDexFile parsed = DexBackedDexFile.fromInputStream(
                Opcodes.forApi(apiLevel),
                new BufferedInputStream(new ByteArrayInputStream(dexBytes))
        );
        synchronized (DEX_CACHE_LOCK) {
            sCachedDexFingerprint = fp;
            sCachedDexLength = dexBytes.length;
            sCachedDexApi = apiLevel;
            sCachedDexRef = new java.lang.ref.SoftReference<>(parsed);
        }
        return parsed;
    }

    public static int apiLevelForDexVersion(String dexVer) {
        if ("035".equals(dexVer)) return 21;
        if ("037".equals(dexVer)) return 24;
        if ("038".equals(dexVer)) return 26;
        if ("039".equals(dexVer)) return 28;
        if ("040".equals(dexVer)) return 30;
        if ("041".equals(dexVer)) return 35;
        return 28;
    }

    public static List<DexInspector.MultiDexSegment> inspectDex041Container(byte[] dexBytes) {
        return DexInspector.listMultiDexSegments(dexBytes);
    }

    public static DexModelInfo loadDexModel(byte[] dexBytes) {
        if (dexBytes == null || dexBytes.length < 112) {
            return new DexModelInfo(false, "Truncated DEX file", "", 0, 0, 0, 0,
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyMap());
        }
        try {
            String ver = new String(dexBytes, 4, 3, StandardCharsets.US_ASCII);
            byte[] primaryBytes = "041".equals(ver) ? DexInspector.extractDexSegment(dexBytes, 0) : dexBytes;
            DexBackedDexFile dex = getOrParseDex(primaryBytes, apiLevelForDexVersion(ver));
            List<DexClassInfo> classList = new ArrayList<>(dex.getClassSection().size());
            for (ClassDef cd : dex.getClasses()) {
                String desc = cd.getType();
                String clean = desc.startsWith("L") && desc.endsWith(";")
                        ? desc.substring(1, desc.length() - 1) : desc;
                int slash = clean.lastIndexOf('/');
                String pkg = slash > 0 ? clean.substring(0, slash).replace('/', '.') : "(default)";
                String simple = slash >= 0 ? clean.substring(slash + 1) : clean;
                int mCount = 0;
                for (Method ignored : cd.getMethods()) mCount++;
                int fCount = 0;
                for (Field ignored : cd.getFields()) fCount++;
                classList.add(new DexClassInfo(desc, pkg, simple, mCount, fCount));
            }
            classList.sort((a, b) -> a.descriptor.compareToIgnoreCase(b.descriptor));

            int strSectionCount = dex.getStringSection().size();
            int limit = Math.min(strSectionCount, 10000);
            List<String> strings = new ArrayList<>(limit);
            for (int i = 0; i < limit; i++) {
                strings.add(dex.getStringSection().get(i));
            }

            Map<String, Integer> stats = new HashMap<>();
            stats.put("strings", dex.getStringSection().size());
            stats.put("types", dex.getTypeSection().size());
            stats.put("protos", dex.getProtoSection().size());
            stats.put("fields", dex.getFieldSection().size());
            stats.put("methods", dex.getMethodSection().size());
            stats.put("classes", dex.getClassSection().size());

            return new DexModelInfo(
                    true,
                    "",
                    ver,
                    dex.getClassSection().size(),
                    dex.getMethodSection().size(),
                    dex.getFieldSection().size(),
                    dex.getStringSection().size(),
                    classList,
                    strings,
                    stats
            );
        } catch (Throwable t) {
            return new DexModelInfo(false, "DEX load error: " + t.getMessage(), "", 0, 0, 0, 0,
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyMap());
        }
    }

    public static String disassembleClassToSmali(byte[] dexBytes, String classDescriptor, CompilationOpts opts) {
        try {
            int api = opts != null ? opts.apiLevel : 28;
            DexBackedDexFile dex = getOrParseDex(dexBytes, api);
            BaksmaliOptions bOpts = new BaksmaliOptions();
            bOpts.apiLevel = api;
            bOpts.parameterRegisters = true;
            bOpts.localsDirective = true;
            bOpts.debugInfo = opts == null || !opts.stripLine;

            for (ClassDef cd : dex.getClasses()) {
                if (cd.getType().equals(classDescriptor)) {
                    StringWriter sw = new StringWriter();
                    ClassDefinition def = new ClassDefinition(bOpts, cd);
                    BaksmaliWriter writer = new BaksmaliWriter(sw);
                    def.writeTo(writer);
                    writer.flush();
                    String result = sw.toString();
                    if (opts != null) {
                        result = applyStripDirectives(result, opts);
                    }
                    return result;
                }
            }
            return "# Class not found in DEX: " + classDescriptor;
        } catch (Throwable t) {
            return "# Baksmali error: " + t.getMessage();
        }
    }

    public static WorkspaceStorageEngine.OperationResult disassembleDexToFolder(
            String dexPath, String outDirPath, int apiLevel
    ) {
        try {
            File dexFile = new File(dexPath);
            if (!dexFile.exists()) {
                return new WorkspaceStorageEngine.OperationResult(false, "", "DEX file not found", 0, 0L);
            }
            File outDir = new File(outDirPath);
            if (!outDir.exists() && !outDir.mkdirs()) {
                return new WorkspaceStorageEngine.OperationResult(false, "", "Cannot create output directory", 0, 0L);
            }
            DexFile loaded = DexFileFactory.loadDexFile(dexFile, Opcodes.forApi(apiLevel));
            BaksmaliOptions opts = new BaksmaliOptions();
            opts.apiLevel = apiLevel;
            boolean ok = Baksmali.disassembleDexFile(loaded, outDir, 2, opts);
            if (!ok) {
                return new WorkspaceStorageEngine.OperationResult(false, "", "Baksmali reported disassembly errors", 0, 0L);
            }
            int count = countSmaliFiles(outDir);
            return new WorkspaceStorageEngine.OperationResult(true, outDir.getAbsolutePath(),
                    "Disassembled " + count + " .smali file(s)", count, WorkspaceStorageEngine.computeDirectorySize(outDir));
        } catch (Throwable t) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Dex2Smali failed: " + t.getMessage(), 0, 0L);
        }
    }

    /**
     * Disassembles a DEX into a DexProjectStorage (flat SHA-256 sharded keys + LRU cache)
     * to prevent path-length failures on deeply nested or long obfuscated class names.
     */
    public static WorkspaceStorageEngine.OperationResult disassembleDexToProjectStorage(
            byte[] dexBytes, File projectsRoot, String projectId, CompilationOpts opts
    ) {
        try {
            DexModelInfo model = loadDexModel(dexBytes);
            if (!model.valid) {
                return new WorkspaceStorageEngine.OperationResult(false, "", model.errorMessage, 0, 0L);
            }
            DexProjectStorage storage = new DexProjectStorage(projectsRoot, projectId);
            int count = 0;
            for (DexClassInfo cls : model.classes) {
                String smali = disassembleClassToSmali(dexBytes, cls.descriptor, opts);
                if (smali != null && !smali.isEmpty()) {
                    storage.putClassSmali(cls.descriptor, smali);
                    count++;
                }
            }
            storage.flushIndex();
            return new WorkspaceStorageEngine.OperationResult(
                    true, storage.getProjectDir().getAbsolutePath(),
                    "Indexed " + count + " classes in sharded project cache", count,
                    WorkspaceStorageEngine.computeDirectorySize(storage.getProjectDir())
            );
        } catch (Throwable t) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Project cache failed: " + t.getMessage(), 0, 0L);
        }
    }

    public static SyntaxCheckResult checkSmaliSyntax(String smaliText) {
        List<String> diagnostics = new ArrayList<>();
        if (smaliText == null || smaliText.trim().isEmpty()) {
            diagnostics.add("Empty Smali buffer");
            return new SyntaxCheckResult(false, 0, 0, diagnostics);
        }
        String[] lines = smaliText.split("\n");
        boolean hasClass = false;
        int openMethods = 0;
        int closeMethods = 0;
        for (int i = 0; i < lines.length; i++) {
            String t = lines[i].trim();
            if (t.startsWith(".class ")) hasClass = true;
            if (t.startsWith(".method ")) openMethods++;
            if (t.equals(".end method")) closeMethods++;
            if (t.startsWith(".end method") && closeMethods > openMethods) {
                diagnostics.add("Line " + (i + 1) + ": unmatched .end method");
            }
        }
        if (!hasClass) diagnostics.add("Missing .class header directive");
        if (openMethods != closeMethods) {
            diagnostics.add("Unbalanced .method (" + openMethods + ") vs .end method (" + closeMethods + ")");
        }
        return new SyntaxCheckResult(diagnostics.isEmpty(), openMethods, closeMethods, diagnostics);
    }

    public static DexWriteResult compileSmaliIntoDex(
            byte[] originalDexBytes,
            String targetClassDescriptor,
            String editedSmali,
            CompilationOpts opts,
            File tempDir
    ) {
        SyntaxCheckResult syntax = checkSmaliSyntax(editedSmali);
        if (!syntax.valid) {
            return new DexWriteResult(false, null, 0, "Syntax error: " + String.join("; ", syntax.diagnostics));
        }
        File workDir = new File(tempDir, "smali_compile_" + System.nanoTime());
        workDir.mkdirs();
        try {
            String cleanedSmali = opts != null ? applyStripDirectives(editedSmali, opts) : editedSmali;
            File smaliFile = new File(workDir, "EditTarget.smali");
            try (FileOutputStream fos = new FileOutputStream(smaliFile)) {
                fos.write(cleanedSmali.getBytes(StandardCharsets.UTF_8));
            }
            File singleClassDex = new File(workDir, "single.dex");
            SmaliOptions sOpts = new SmaliOptions();
            sOpts.apiLevel = opts != null ? opts.apiLevel : 28;
            sOpts.outputDexFile = singleClassDex.getAbsolutePath();
            sOpts.jobs = 1;
            sOpts.verboseErrors = true;

            boolean assembled = Smali.assemble(sOpts, Collections.singletonList(smaliFile.getAbsolutePath()));
            if (!assembled || !singleClassDex.exists()) {
                return new DexWriteResult(false, null, 0, "Smali assembler rejected the edited class");
            }

            Opcodes opcodes = Opcodes.forApi(sOpts.apiLevel);
            DexFile compiledSingle = DexFileFactory.loadDexFile(singleClassDex, opcodes);
            Map<String, ClassDef> replacementMap = new HashMap<>();
            for (ClassDef cd : compiledSingle.getClasses()) {
                replacementMap.put(cd.getType(), cd);
            }
            if (replacementMap.isEmpty()) {
                return new DexWriteResult(false, null, 0, "No compiled class produced");
            }

            DexBackedDexFile origDex = DexBackedDexFile.fromInputStream(
                    opcodes,
                    new BufferedInputStream(new ByteArrayInputStream(originalDexBytes))
            );

            List<ClassDef> mergedClasses = new ArrayList<>();
            boolean replaced = false;
            for (ClassDef origCd : origDex.getClasses()) {
                if (origCd.getType().equals(targetClassDescriptor) && replacementMap.containsKey(origCd.getType())) {
                    mergedClasses.add(replacementMap.get(origCd.getType()));
                    replaced = true;
                } else {
                    mergedClasses.add(origCd);
                }
            }
            if (!replaced) {
                mergedClasses.addAll(replacementMap.values());
            }

            // 65,536-method limit guard
            Set<String> distinctMethodRefs = new HashSet<>();
            for (MethodReference mr : origDex.getMethodSection()) {
                distinctMethodRefs.add(mr.getDefiningClass() + "->" + mr.getName() + mr.getParameterTypes() + mr.getReturnType());
            }
            for (ClassDef cd : replacementMap.values()) {
                for (Method m : cd.getMethods()) {
                    distinctMethodRefs.add(cd.getType() + "->" + m.getName() + m.getParameterTypes() + m.getReturnType());
                }
            }
            if (distinctMethodRefs.size() > DEX_METHOD_LIMIT) {
                return new DexWriteResult(false, null, distinctMethodRefs.size(),
                        "Blocked by 65,536-method DEX limit (" + distinctMethodRefs.size() + " methods)");
            }

            File outDex = new File(workDir, "rebuilt.dex");
            ImmutableDexFile newDex = new ImmutableDexFile(opcodes, mergedClasses);
            DexFileFactory.writeDexFile(outDex.getAbsolutePath(), newDex);

            byte[] outBytes = WorkspaceStorageEngine.readFileBytes(outDex.getAbsolutePath(), (int) Math.min(outDex.length(), 64 * 1024 * 1024));
            DexModelInfo check = loadDexModel(outBytes);
            if (check.methodCount > DEX_METHOD_LIMIT) {
                return new DexWriteResult(false, null, check.methodCount,
                        "Blocked: compiled DEX exceeds 65,536 methods (" + check.methodCount + ")");
            }
            return new DexWriteResult(true, outBytes, check.methodCount,
                    "Compiled Smali into DEX (" + check.methodCount + " methods)");
        } catch (Throwable t) {
            return new DexWriteResult(false, null, 0, "Compilation failed: " + t.getMessage());
        } finally {
            WorkspaceStorageEngine.deleteRecursively(workDir);
        }
    }

    public static List<SearchHit> searchDex(
            byte[] dexBytes,
            String query,
            SearchScope scope,
            boolean matchCase,
            boolean useRegex,
            boolean exactMatch,
            int maxHits
    ) {
        List<SearchHit> hits = new ArrayList<>();
        if (query == null || query.isEmpty()) return hits;
        try {
            DexBackedDexFile dex = DexBackedDexFile.fromInputStream(
                    Opcodes.getDefault(),
                    new BufferedInputStream(new ByteArrayInputStream(dexBytes))
            );
            Pattern pattern = useRegex ? Pattern.compile(query, matchCase ? 0 : Pattern.CASE_INSENSITIVE) : null;

            if (scope == SearchScope.STRING) {
                int count = dex.getStringSection().size();
                for (int i = 0; i < count && hits.size() < maxHits; i++) {
                    String s = dex.getStringSection().get(i);
                    if (matches(s, query, matchCase, exactMatch, pattern)) {
                        hits.add(new SearchHit("", "String#" + i, s));
                    }
                }
                return hits;
            }

            BaksmaliOptions bOpts = new BaksmaliOptions();
            bOpts.apiLevel = 28;
            for (ClassDef cd : dex.getClasses()) {
                if (hits.size() >= maxHits) break;
                String desc = cd.getType();
                if (scope == SearchScope.CLASS) {
                    if (matches(desc, query, matchCase, exactMatch, pattern)) {
                        hits.add(new SearchHit(desc, "ClassDef", desc));
                    }
                } else if (scope == SearchScope.FIELD) {
                    for (Field f : cd.getFields()) {
                        String sig = f.getName() + ":" + f.getType();
                        if (matches(sig, query, matchCase, exactMatch, pattern)) {
                            hits.add(new SearchHit(desc, "Field", desc + "->" + sig));
                            if (hits.size() >= maxHits) break;
                        }
                    }
                } else if (scope == SearchScope.METHOD) {
                    for (Method m : cd.getMethods()) {
                        String sig = m.getName() + "(" + m.getParameterTypes().size() + ")" + m.getReturnType();
                        if (matches(sig, query, matchCase, exactMatch, pattern)) {
                            hits.add(new SearchHit(desc, "Method", desc + "->" + m.getName()));
                            if (hits.size() >= maxHits) break;
                        }
                    }
                } else {
                    // SMALI or INTEGER: inspect disassembled class text
                    StringWriter sw = new StringWriter();
                    ClassDefinition def = new ClassDefinition(bOpts, cd);
                    BaksmaliWriter bw = new BaksmaliWriter(sw);
                    def.writeTo(bw);
                    bw.flush();
                    String[] lines = sw.toString().split("\n");
                    for (int ln = 0; ln < lines.length && hits.size() < maxHits; ln++) {
                        if (matches(lines[ln], query, matchCase, exactMatch, pattern)) {
                            hits.add(new SearchHit(desc, "Line " + (ln + 1), lines[ln].trim()));
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return hits;
    }

    public static DexWriteResult bulkReplaceDexStrings(
            byte[] dexBytes,
            Map<String, String> exactReplacements,
            int apiLevel,
            File tempDir
    ) {
        if (exactReplacements == null || exactReplacements.isEmpty()) {
            return new DexWriteResult(false, null, 0, "No string replacements provided");
        }
        File workDir = new File(tempDir, "dex_rewrite_" + System.nanoTime());
        workDir.mkdirs();
        try {
            Opcodes opcodes = Opcodes.forApi(apiLevel);
            DexBackedDexFile orig = DexBackedDexFile.fromInputStream(
                    opcodes,
                    new BufferedInputStream(new ByteArrayInputStream(dexBytes))
            );
            DexRewriter rewriter = new DexRewriter(new RewriterModule() {
                @Override
                public Rewriter<Instruction> getInstructionRewriter(Rewriters rewriters) {
                    InstructionRewriter base = new InstructionRewriter(rewriters);
                    return value -> {
                        if (value instanceof Instruction21c) {
                            Instruction21c i21 = (Instruction21c) value;
                            if (i21.getReference() instanceof StringReference) {
                                String cur = ((StringReference) i21.getReference()).getString();
                                String rep = exactReplacements.getOrDefault(cur, cur);
                                if (!rep.equals(cur)) {
                                    return new ImmutableInstruction21c(
                                            i21.getOpcode(),
                                            i21.getRegisterA(),
                                            new ImmutableStringReference(rep)
                                    );
                                }
                            }
                        } else if (value instanceof Instruction31c) {
                            Instruction31c i31 = (Instruction31c) value;
                            if (i31.getReference() instanceof StringReference) {
                                String cur = ((StringReference) i31.getReference()).getString();
                                String rep = exactReplacements.getOrDefault(cur, cur);
                                if (!rep.equals(cur)) {
                                    return new ImmutableInstruction31c(
                                            i31.getOpcode(),
                                            i31.getRegisterA(),
                                            new ImmutableStringReference(rep)
                                    );
                                }
                            }
                        }
                        return base.rewrite(value);
                    };
                }

                @Override
                public Rewriter<EncodedValue> getEncodedValueRewriter(Rewriters rewriters) {
                    return value -> {
                        if (value instanceof StringEncodedValue) {
                            String cur = ((StringEncodedValue) value).getValue();
                            String rep = exactReplacements.getOrDefault(cur, cur);
                            return new ImmutableStringEncodedValue(rep);
                        }
                        return value;
                    };
                }
            });

            DexFile rewritten = rewriter.getDexFileRewriter().rewrite(orig);
            File outDex = new File(workDir, "rewritten.dex");
            DexFileFactory.writeDexFile(outDex.getAbsolutePath(), rewritten);
            byte[] outBytes = WorkspaceStorageEngine.readFileBytes(outDex.getAbsolutePath(), (int) Math.min(outDex.length(), 64 * 1024 * 1024));
            DexModelInfo check = loadDexModel(outBytes);
            if (check.methodCount > DEX_METHOD_LIMIT) {
                return new DexWriteResult(false, null, check.methodCount, "Exceeds 65,536 method limit");
            }
            return new DexWriteResult(true, outBytes, check.methodCount, "Replaced DEX strings cleanly");
        } catch (Throwable t) {
            return new DexWriteResult(false, null, 0, "DEX string rewrite failed: " + t.getMessage());
        } finally {
            WorkspaceStorageEngine.deleteRecursively(workDir);
        }
    }

    public static DexWriteResult repairDexHeader(byte[] dexBytes) {
        if (dexBytes == null || dexBytes.length < 112) {
            return new DexWriteResult(false, null, 0, "DEX file is smaller than 112-byte header");
        }
        try {
            byte[] repaired = dexBytes.clone();
            if (repaired[0] != 'd' || repaired[1] != 'e' || repaired[2] != 'x' || repaired[3] != '\n') {
                return new DexWriteResult(false, null, 0, "Unrecoverable DEX magic header");
            }
            ByteBuffer bb = ByteBuffer.wrap(repaired).order(ByteOrder.LITTLE_ENDIAN);
            bb.putInt(32, repaired.length); // fix file_size
            bb.putInt(36, 112);             // fix header_size
            bb.putInt(40, 0x12345678);      // fix endian_tag

            // Recompute SHA-1 signature (bytes 12..31 over bytes 32..end)
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            sha1.update(repaired, 32, repaired.length - 32);
            byte[] sig = sha1.digest();
            System.arraycopy(sig, 0, repaired, 12, 20);

            // Recompute Adler32 checksum (bytes 8..11 over bytes 12..end)
            Adler32 adler = new Adler32();
            adler.update(repaired, 12, repaired.length - 12);
            bb.putInt(8, (int) adler.getValue());

            DexModelInfo info = loadDexModel(repaired);
            return new DexWriteResult(true, repaired, info.methodCount,
                    "Repaired DEX SHA-1 + Adler32 checksum (" + repaired.length + " bytes)");
        } catch (Throwable t) {
            return new DexWriteResult(false, null, 0, "Repair failed: " + t.getMessage());
        }
    }

    public static WorkspaceStorageEngine.OperationResult exportDexMetadataJar(
            byte[] dexBytes, String outJarPath
    ) {
        try {
            DexModelInfo info = loadDexModel(dexBytes);
            if (!info.valid) {
                return new WorkspaceStorageEngine.OperationResult(false, "", info.errorMessage, 0, 0L);
            }
            File out = new File(outJarPath);
            if (out.getParentFile() != null && !out.getParentFile().exists()) {
                out.getParentFile().mkdirs();
            }
            try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(out)))) {
                zos.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
                zos.write(("Manifest-Version: 1.0\r\nCreated-By: ApkSplit dev Dex2Jar Exporter\r\nDEX-Version: "
                        + info.dexVersion + "\r\n").getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();

                StringBuilder index = new StringBuilder();
                for (DexClassInfo cls : info.classes) {
                    index.append(cls.descriptor).append(" | methods=").append(cls.methodCount)
                            .append(" | fields=").append(cls.fieldCount).append('\n');
                }
                zos.putNextEntry(new ZipEntry("DEX-CLASSES-INDEX.txt"));
                zos.write(index.toString().getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
            return new WorkspaceStorageEngine.OperationResult(true, out.getAbsolutePath(),
                    "Exported DEX class index JAR (" + info.classCount + " classes)", info.classCount, out.length());
        } catch (IOException e) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Dex2Jar export failed: " + e.getMessage(), 0, 0L);
        }
    }

    private static String applyStripDirectives(String smali, CompilationOpts opts) {
        StringBuilder sb = new StringBuilder();
        for (String line : smali.split("\n")) {
            String t = line.trim();
            if (opts.stripSource && t.startsWith(".source ")) continue;
            if (opts.stripLine && t.startsWith(".line ")) continue;
            if (opts.stripParam && t.startsWith(".param ")) continue;
            if (opts.stripPrologue && t.equals(".prologue")) continue;
            if (opts.stripLocal && t.startsWith(".local ")) continue;
            sb.append(line).append('\n');
        }
        return sb.toString();
    }

    private static boolean matches(String text, String query, boolean matchCase, boolean exact, Pattern regex) {
        if (text == null) return false;
        if (regex != null) return regex.matcher(text).find();
        if (exact) return matchCase ? text.equals(query) : text.equalsIgnoreCase(query);
        if (matchCase) return text.contains(query);
        return text.toLowerCase(Locale.US).contains(query.toLowerCase(Locale.US));
    }

    private static int countSmaliFiles(File dir) {
        File[] list = dir.listFiles();
        if (list == null) return 0;
        int c = 0;
        for (File f : list) {
            c += f.isDirectory() ? countSmaliFiles(f) : (f.getName().endsWith(".smali") ? 1 : 0);
        }
        return c;
    }
}
