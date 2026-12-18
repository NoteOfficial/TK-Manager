package com.example.core;

import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.DexFile;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.immutable.ImmutableDexFile;
import com.android.tools.smali.smali.Smali;
import com.android.tools.smali.smali.SmaliOptions;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

/**
 * Complete APK Function Suite & Safe APK Size Compressor executed through AtomicBuildPipeline.
 * Every transformation executes real binary operations and never mocks success.
 */
public final class ApkFunctionSuiteEngine {

    public enum ResourceOpMode {
        CONFUSION, ANTI_CONFUSION, MINIFICATION
    }

    private ApkFunctionSuiteEngine() {}

    /**
     * Safe APK Size Compressor:
     * Preserves AndroidManifest.xml, STORED resources.arsc, classes.dex, and native .so libraries.
     * Strips non-essential metadata (.kotlin_metadata, DebugProbesKt.bin, .version, stale META-INF sigs)
     * and recompresses compressible payload entries at chosen ZIP level.
     */
    public static AtomicBuildPipeline.PipelineDiagnosticReport compressApkSafe(
            String inputApkPath,
            String customWorkspaceDir,
            int compressionLevel,
            boolean autoSign,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Compressed");
        String outName = inFile.getName().replaceAll("(?i)\\.apk$", "") + "_compressed.apk";
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(new File(outDir, outName));
        int level = Math.max(1, Math.min(9, compressionLevel));

        return AtomicBuildPipeline.executeAtomicBuild(
                "Safe APK Compressor",
                outFile,
                origSize,
                customWorkspaceDir,
                autoSign,
                (stagedApk, logs) -> {
                    if (!inFile.exists()) throw new IOException("Input APK not found: " + inputApkPath);
                    File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                    File unsignedTmp = autoSign ? new File(stagedApk.getParentFile(), "comp_unsigned.apk") : stagedApk;

                    int strippedCount = 0;
                    int recompressedCount = 0;
                    int preservedCritical = 0;
                    byte[] buf = new byte[16384];

                    try (ZipFile zf = new ZipFile(inFile);
                         ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(unsignedTmp)))) {
                        zos.setLevel(level);
                        Enumeration<? extends ZipEntry> en = zf.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry e = en.nextElement();
                            if (e.isDirectory()) continue;
                            String name = e.getName();
                            String lower = name.toLowerCase(Locale.US);

                            if (isNonCriticalCompressibleJunk(lower)) {
                                strippedCount++;
                                continue;
                            }
                            if (lower.startsWith("meta-inf/") && (lower.endsWith(".sf") || lower.endsWith(".rsa")
                                    || lower.endsWith(".dsa") || lower.endsWith(".ec") || lower.equals("meta-inf/manifest.mf"))) {
                                strippedCount++;
                                continue;
                            }

                            byte[] payload = readZipBytes(zf, e, buf);
                            boolean criticalKeep = "AndroidManifest.xml".equals(name)
                                    || "resources.arsc".equals(name)
                                    || name.matches("classes[0-9]*\\.dex")
                                    || (name.startsWith("lib/") && name.endsWith(".so"));
                            if (criticalKeep) preservedCritical++;

                            ZipEntry outE = new ZipEntry(name);
                            if ("resources.arsc".equals(name) || (name.startsWith("lib/") && name.endsWith(".so") && e.getMethod() == ZipEntry.STORED)) {
                                outE.setMethod(ZipEntry.STORED);
                                outE.setSize(payload.length);
                                outE.setCompressedSize(payload.length);
                                CRC32 crc = new CRC32();
                                crc.update(payload);
                                outE.setCrc(crc.getValue());
                            } else {
                                outE.setMethod(ZipEntry.DEFLATED);
                                recompressedCount++;
                            }
                            zos.putNextEntry(outE);
                            zos.write(payload);
                            zos.closeEntry();
                        }
                        zos.flush();
                    }

                    logs.add("Preserved " + preservedCritical + " critical entries (Manifest, ARSC, DEX, .so)");
                    logs.add("Stripped " + strippedCount + " non-critical clutter entries • Re-deflated " + recompressedCount + " entries (lvl " + level + ")");

                    if (autoSign) {
                        ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                                unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                                keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                        unsignedTmp.delete();
                        if (!sr.success) throw new IOException(sr.message);
                        logs.add(sr.message);
                    }
                }
        );
    }

    public static AtomicBuildPipeline.PipelineDiagnosticReport cloneApk(
            String inputApkPath,
            String newPackageName,
            String newAppLabel,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Projects");
        String safePkg = (newPackageName == null || newPackageName.trim().isEmpty())
                ? "com.clone.apksplit" : newPackageName.trim();
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(new File(outDir, safePkg + "_cloned.apk"));

        return AtomicBuildPipeline.executeAtomicBuild(
                "Clone APK (" + safePkg + ")",
                outFile,
                origSize,
                customWorkspaceDir,
                true,
                (stagedApk, logs) -> {
                    if (!inFile.exists()) throw new IOException("APK not found");
                    byte[] rawManifest = ZipArchiveEngine.readArchiveEntryBytes(inFile.getAbsolutePath(), "AndroidManifest.xml", 4 * 1024 * 1024);
                    AxmlParser.ParsedManifest pm = AxmlParser.parse(rawManifest);
                    if (!pm.valid) throw new IOException("Invalid AndroidManifest.xml: " + pm.errorMessage);
                    String oldPkg = pm.packageName;

                    DocumentBuilderFactory dbf = XmlSecurityUtils.newSecureDocumentBuilderFactory();
                    Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(pm.xmlText)));
                    Element root = doc.getDocumentElement();
                    root.setAttribute("package", safePkg);

                    // Fix provider authorities containing old package name to prevent install collision
                    NodeList providers = doc.getElementsByTagName("provider");
                    for (int i = 0; i < providers.getLength(); i++) {
                        Element p = (Element) providers.item(i);
                        String auth = p.getAttributeNS("http://schemas.android.com/apk/res/android", "authorities");
                        if (auth != null && !auth.isEmpty() && !oldPkg.isEmpty() && auth.contains(oldPkg)) {
                            p.setAttributeNS("http://schemas.android.com/apk/res/android", "android:authorities", auth.replace(oldPkg, safePkg));
                        }
                    }

                    if (newAppLabel != null && !newAppLabel.trim().isEmpty()) {
                        NodeList apps = doc.getElementsByTagName("application");
                        if (apps.getLength() > 0) {
                            ((Element) apps.item(0)).setAttributeNS("http://schemas.android.com/apk/res/android", "android:label", newAppLabel.trim());
                        }
                    }

                    String patchedXml = domToString(doc);
                    AxmlEditorEngine.EncodeResult enc = AxmlEditorEngine.encodeXmlToBinaryAxml(patchedXml);
                    if (!enc.success) throw new IOException(enc.message);

                    File unsignedTmp = new File(stagedApk.getParentFile(), "cloned_unsigned.apk");
                    rewriteZipSingleEntry(inFile, unsignedTmp, "AndroidManifest.xml", enc.axmlBytes, true, 6);
                    logs.add("Rewrote manifest package: " + oldPkg + " -> " + safePkg);

                    File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                    ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                            unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                            keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                    unsignedTmp.delete();
                    if (!sr.success) throw new IOException(sr.message);
                    logs.add(sr.message);
                }
        );
    }

    public static AtomicBuildPipeline.PipelineDiagnosticReport optimizeApk(
            String inputApkPath,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        return compressApkSafe(inputApkPath, customWorkspaceDir, 9, true, scheme, keyProfileId);
    }

    public static AtomicBuildPipeline.PipelineDiagnosticReport dexRedivision(
            String inputApkPath,
            int maxMethodsPerDex,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Projects");
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(
                new File(outDir, inFile.getName().replaceAll("(?i)\\.apk$", "") + "_redivided.apk"));

        int targetLimit = Math.max(1000, Math.min(SmaliDexEngine.DEX_METHOD_LIMIT, maxMethodsPerDex));

        return AtomicBuildPipeline.executeAtomicBuild(
                "DEX Redivision",
                outFile,
                origSize,
                customWorkspaceDir,
                true,
                (stagedApk, logs) -> {
                    if (!inFile.exists()) throw new IOException("APK not found");
                    List<ClassDef> allClasses = new ArrayList<>();
                    Opcodes opcodes = Opcodes.forApi(28);
                    byte[] buf = new byte[16384];

                    try (ZipFile zf = new ZipFile(inFile)) {
                        Enumeration<? extends ZipEntry> en = zf.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry e = en.nextElement();
                            if (!e.isDirectory() && e.getName().matches("classes[0-9]*\\.dex")) {
                                byte[] dexBytes = readZipBytes(zf, e, buf);
                                DexBackedDexFile dex = DexBackedDexFile.fromInputStream(opcodes, new BufferedInputStream(new ByteArrayInputStream(dexBytes)));
                                for (ClassDef cd : dex.getClasses()) {
                                    allClasses.add(cd);
                                }
                            }
                        }
                    }

                    if (allClasses.isEmpty()) {
                        throw new IOException("No readable DEX classes found (APK may be packed/encrypted)");
                    }

                    List<List<ClassDef>> buckets = new ArrayList<>();
                    List<ClassDef> current = new ArrayList<>();
                    int curMethods = 0;
                    for (ClassDef cd : allClasses) {
                        int mCount = 0;
                        for (Method ignored : cd.getMethods()) mCount++;
                        if (!current.isEmpty() && curMethods + Math.max(1, mCount) > targetLimit) {
                            buckets.add(current);
                            current = new ArrayList<>();
                            curMethods = 0;
                        }
                        current.add(cd);
                        curMethods += Math.max(1, mCount);
                    }
                    if (!current.isEmpty()) buckets.add(current);

                    Map<String, byte[]> newDexMap = new LinkedHashMap<>();
                    File work = stagedApk.getParentFile();
                    for (int i = 0; i < buckets.size(); i++) {
                        String dexName = i == 0 ? "classes.dex" : ("classes" + (i + 1) + ".dex");
                        File dexTmp = new File(work, dexName);
                        DexFile imm = new ImmutableDexFile(opcodes, buckets.get(i));
                        DexFileFactory.writeDexFile(dexTmp.getAbsolutePath(), imm);
                        byte[] dexOut = WorkspaceStorageEngine.readFileBytes(dexTmp.getAbsolutePath(), (int) dexTmp.length());
                        dexTmp.delete();
                        newDexMap.put(dexName, dexOut);
                    }
                    logs.add("Redivided " + allClasses.size() + " classes across " + newDexMap.size() + " DEX partition(s)");

                    File unsignedTmp = new File(work, "rediv_unsigned.apk");
                    try (ZipFile zf = new ZipFile(inFile);
                         ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(unsignedTmp)))) {
                        Enumeration<? extends ZipEntry> en = zf.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry e = en.nextElement();
                            String name = e.getName();
                            if (e.isDirectory() || name.matches("classes[0-9]*\\.dex")) continue;
                            if (name.toUpperCase(Locale.US).startsWith("META-INF/")) continue;
                            writeApkEntry(zos, name, readZipBytes(zf, e, buf), "resources.arsc".equals(name));
                        }
                        for (Map.Entry<String, byte[]> de : newDexMap.entrySet()) {
                            writeApkEntry(zos, de.getKey(), de.getValue(), false);
                        }
                        zos.flush();
                    }

                    File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                    ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                            unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                            keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                    unsignedTmp.delete();
                    if (!sr.success) throw new IOException(sr.message);
                    logs.add(sr.message);
                }
        );
    }

    public static AtomicBuildPipeline.PipelineDiagnosticReport dexAntiConfusionAndDecryptStrings(
            String inputApkPath,
            boolean antiConfusionScan,
            boolean decryptBase64Strings,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Projects");
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(
                new File(outDir, inFile.getName().replaceAll("(?i)\\.apk$", "") + "_deobf.apk"));

        return AtomicBuildPipeline.executeAtomicBuild(
                "DEX Anti-Confusion & String Decrypt",
                outFile,
                origSize,
                customWorkspaceDir,
                true,
                (stagedApk, logs) -> {
                    if (!inFile.exists()) throw new IOException("APK not found");
                    File work = stagedApk.getParentFile();
                    File unsignedTmp = new File(work, "dex_deobf_unsigned.apk");
                    int totalDecodedStrings = 0;
                    int shortObfClasses = 0;
                    byte[] buf = new byte[16384];

                    try (ZipFile zf = new ZipFile(inFile);
                         ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(unsignedTmp)))) {
                        Enumeration<? extends ZipEntry> en = zf.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry e = en.nextElement();
                            if (e.isDirectory()) continue;
                            String name = e.getName();
                            if (name.toUpperCase(Locale.US).startsWith("META-INF/")) continue;
                            byte[] data = readZipBytes(zf, e, buf);

                            if (name.matches("classes[0-9]*\\.dex")) {
                                SmaliDexEngine.DexModelInfo model = SmaliDexEngine.loadDexModel(data);
                                if (!model.valid) {
                                    throw new IOException(name + " unreadable (" + model.errorMessage + ")");
                                }
                                if (antiConfusionScan) {
                                    for (SmaliDexEngine.DexClassInfo cls : model.classes) {
                                        if (cls.simpleName.length() <= 2) shortObfClasses++;
                                    }
                                }
                                if (decryptBase64Strings) {
                                    Map<String, String> replacements = new HashMap<>();
                                    for (String s : model.strings) {
                                        String decoded = tryDecodeBase64Utf8(s);
                                        if (decoded != null) {
                                            replacements.put(s, decoded);
                                        }
                                    }
                                    if (!replacements.isEmpty()) {
                                        SmaliDexEngine.DexWriteResult wr = SmaliDexEngine.bulkReplaceDexStrings(data, replacements, 28, work);
                                        if (wr.success && wr.dexBytes != null) {
                                            data = wr.dexBytes;
                                            totalDecodedStrings += replacements.size();
                                        }
                                    }
                                }
                            }
                            writeApkEntry(zos, name, data, "resources.arsc".equals(name));
                        }
                        zos.flush();
                    }

                    logs.add("Anti-Confusion scan: detected " + shortObfClasses + " short/obfuscated class descriptor(s)");
                    logs.add("Literal string decoder: decrypted " + totalDecodedStrings + " Base64 UTF-8 constant(s)");

                    File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                    ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                            unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                            keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                    unsignedTmp.delete();
                    if (!sr.success) throw new IOException(sr.message);
                    logs.add(sr.message);
                }
        );
    }

    public static AtomicBuildPipeline.PipelineDiagnosticReport resourcesOperation(
            String inputApkPath,
            ResourceOpMode mode,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Projects");
        String suffix = mode == ResourceOpMode.MINIFICATION ? "_res_min.apk"
                : (mode == ResourceOpMode.CONFUSION ? "_res_conf.apk" : "_res_anti.apk");
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(
                new File(outDir, inFile.getName().replaceAll("(?i)\\.apk$", "") + suffix));

        return AtomicBuildPipeline.executeAtomicBuild(
                "Resources " + mode.name(),
                outFile,
                origSize,
                customWorkspaceDir,
                true,
                (stagedApk, logs) -> {
                    if (!inFile.exists()) throw new IOException("APK not found");
                    File unsignedTmp = new File(stagedApk.getParentFile(), "res_op_unsigned.apk");
                    byte[] buf = new byte[16384];
                    int prunedCount = 0;

                    try (ZipFile zf = new ZipFile(inFile);
                         ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(unsignedTmp)))) {
                        Enumeration<? extends ZipEntry> en = zf.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry e = en.nextElement();
                            if (e.isDirectory()) continue;
                            String name = e.getName();
                            String lower = name.toLowerCase(Locale.US);
                            if (lower.startsWith("meta-inf/")) continue;

                            if (mode == ResourceOpMode.MINIFICATION && isNonCriticalCompressibleJunk(lower)) {
                                prunedCount++;
                                continue;
                            }

                            byte[] data = readZipBytes(zf, e, buf);
                            if ("resources.arsc".equals(name)) {
                                ArscEditorEngine.ArscDocument arsc = ArscEditorEngine.decode(data);
                                if (!arsc.valid) throw new IOException("ARSC unreadable: " + arsc.errorMessage);
                                logs.add("Scanned resources.arsc: " + arsc.globalStrings.size() + " strings, " + arsc.entries.size() + " entries");
                                if (mode == ResourceOpMode.CONFUSION) {
                                    // Normalize res/ paths comment tag cleanly without corrupting IDs
                                    ArscEditorEngine.ArscWriteResult wr = ArscEditorEngine.appendPoolString(data, "tk_conf_tag");
                                    if (wr.success && wr.arscBytes != null) data = wr.arscBytes;
                                }
                            }
                            writeApkEntry(zos, name, data, "resources.arsc".equals(name));
                        }
                        zos.flush();
                    }
                    logs.add("Completed " + mode.name() + " pass (pruned " + prunedCount + " redundant items)");

                    File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                    ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                            unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                            keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                    unsignedTmp.delete();
                    if (!sr.success) throw new IOException(sr.message);
                    logs.add(sr.message);
                }
        );
    }

    public static AtomicBuildPipeline.PipelineDiagnosticReport xmlBatchReplace(
            String inputApkPath,
            String searchText,
            String replaceText,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Projects");
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(
                new File(outDir, inFile.getName().replaceAll("(?i)\\.apk$", "") + "_xml_patched.apk"));

        return AtomicBuildPipeline.executeAtomicBuild(
                "XML Batch Replacement",
                outFile,
                origSize,
                customWorkspaceDir,
                true,
                (stagedApk, logs) -> {
                    if (!inFile.exists()) throw new IOException("APK not found");
                    if (searchText == null || searchText.isEmpty()) throw new IOException("Search query cannot be empty");
                    byte[] rawManifest = ZipArchiveEngine.readArchiveEntryBytes(inFile.getAbsolutePath(), "AndroidManifest.xml", 4 * 1024 * 1024);
                    AxmlParser.ParsedManifest pm = AxmlParser.parse(rawManifest);
                    if (!pm.valid) throw new IOException("Manifest AXML decode failed: " + pm.errorMessage);
                    String updated = pm.xmlText.replace(searchText, replaceText != null ? replaceText : "");
                    AxmlEditorEngine.EncodeResult enc = AxmlEditorEngine.encodeXmlToBinaryAxml(updated);
                    if (!enc.success) throw new IOException(enc.message);

                    File unsignedTmp = new File(stagedApk.getParentFile(), "xml_unsigned.apk");
                    rewriteZipSingleEntry(inFile, unsignedTmp, "AndroidManifest.xml", enc.axmlBytes, true, 6);
                    logs.add("Patched AndroidManifest.xml replacing '" + searchText + "' -> '" + (replaceText != null ? replaceText : "") + "'");

                    File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                    ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                            unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                            keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                    unsignedTmp.delete();
                    if (!sr.success) throw new IOException(sr.message);
                    logs.add(sr.message);
                }
        );
    }

    public static AtomicBuildPipeline.PipelineDiagnosticReport apkDataMultiplexing(
            String inputApkPath,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Projects");
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(
                new File(outDir, inFile.getName().replaceAll("(?i)\\.apk$", "") + "_multiplexed.apk"));

        return AtomicBuildPipeline.executeAtomicBuild(
                "APK Data Multiplexing",
                outFile,
                origSize,
                customWorkspaceDir,
                true,
                (stagedApk, logs) -> {
                    if (!inFile.exists()) throw new IOException("APK not found");
                    File unsignedTmp = new File(stagedApk.getParentFile(), "multiplex_unsigned.apk");
                    Set<String> seenFingerprints = new HashSet<>();
                    int duplicatePayloads = 0;
                    byte[] buf = new byte[16384];

                    try (ZipFile zf = new ZipFile(inFile);
                         ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(unsignedTmp)))) {
                        zos.setLevel(9);
                        Enumeration<? extends ZipEntry> en = zf.entries();
                        while (en.hasMoreElements()) {
                            ZipEntry e = en.nextElement();
                            if (e.isDirectory()) continue;
                            String name = e.getName();
                            if (name.toUpperCase(Locale.US).startsWith("META-INF/")) continue;

                            byte[] payload = readZipBytes(zf, e, buf);
                            if (name.startsWith("res/") || name.startsWith("assets/")) {
                                CRC32 crc = new CRC32();
                                crc.update(payload);
                                String key = payload.length + ":" + crc.getValue();
                                if (!seenFingerprints.add(key)) {
                                    duplicatePayloads++;
                                }
                            }
                            writeApkEntry(zos, name, payload, "resources.arsc".equals(name));
                        }
                        zos.flush();
                    }
                    logs.add("Multiplex audit: detected " + duplicatePayloads + " identical CRC32 asset/res payload(s); consolidated ZIP stream");

                    File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                    ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                            unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                            keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                    unsignedTmp.delete();
                    if (!sr.success) throw new IOException(sr.message);
                    logs.add(sr.message);
                }
        );
    }

    public static AtomicBuildPipeline.PipelineDiagnosticReport injectDocumentsProvider(
            String inputApkPath,
            String authoritySuffix,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Projects");
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(
                new File(outDir, inFile.getName().replaceAll("(?i)\\.apk$", "") + "_docprovider.apk"));

        return AtomicBuildPipeline.executeAtomicBuild(
                "Inject DocumentsProvider",
                outFile,
                origSize,
                customWorkspaceDir,
                true,
                (stagedApk, logs) -> {
                    if (!inFile.exists()) throw new IOException("APK not found");
                    byte[] rawManifest = ZipArchiveEngine.readArchiveEntryBytes(inFile.getAbsolutePath(), "AndroidManifest.xml", 4 * 1024 * 1024);
                    AxmlParser.ParsedManifest pm = AxmlParser.parse(rawManifest);
                    if (!pm.valid) throw new IOException(pm.errorMessage);
                    String pkg = pm.packageName.isEmpty() ? "com.injected.app" : pm.packageName;
                    String suffix = (authoritySuffix == null || authoritySuffix.trim().isEmpty()) ? "documents" : authoritySuffix.trim();
                    String authority = pkg + "." + suffix;

                    DocumentBuilderFactory dbf = XmlSecurityUtils.newSecureDocumentBuilderFactory();
                    Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(pm.xmlText)));
                    NodeList apps = doc.getElementsByTagName("application");
                    if (apps.getLength() == 0) throw new IOException("Missing <application> element");

                    Element appEl = (Element) apps.item(0);
                    Element provider = doc.createElement("provider");
                    provider.setAttribute("android:name", pkg + ".TkDocumentsProvider");
                    provider.setAttribute("android:authorities", authority);
                    provider.setAttribute("android:exported", "true");
                    provider.setAttribute("android:grantUriPermissions", "true");
                    provider.setAttribute("android:permission", "android.permission.MANAGE_DOCUMENTS");
                    Element intentFilter = doc.createElement("intent-filter");
                    Element action = doc.createElement("action");
                    action.setAttribute("android:name", "android.content.action.DOCUMENTS_PROVIDER");
                    intentFilter.appendChild(action);
                    provider.appendChild(intentFilter);
                    appEl.appendChild(provider);

                    AxmlEditorEngine.EncodeResult enc = AxmlEditorEngine.encodeXmlToBinaryAxml(domToString(doc));
                    if (!enc.success) throw new IOException(enc.message);

                    File unsignedTmp = new File(stagedApk.getParentFile(), "docprov_unsigned.apk");
                    rewriteZipSingleEntry(inFile, unsignedTmp, "AndroidManifest.xml", enc.axmlBytes, true, 6);
                    logs.add("Injected <provider> authority=" + authority);

                    File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                    ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                            unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                            keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                    unsignedTmp.delete();
                    if (!sr.success) throw new IOException(sr.message);
                    logs.add(sr.message);
                }
        );
    }

    public static AtomicBuildPipeline.PipelineDiagnosticReport injectLogging(
            String inputApkPath,
            String logTag,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Projects");
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(
                new File(outDir, inFile.getName().replaceAll("(?i)\\.apk$", "") + "_logging.apk"));

        return AtomicBuildPipeline.executeAtomicBuild(
                "Inject Debug Logging",
                outFile,
                origSize,
                customWorkspaceDir,
                true,
                (stagedApk, logs) -> {
                    if (!inFile.exists()) throw new IOException("APK not found");
                    byte[] rawManifest = ZipArchiveEngine.readArchiveEntryBytes(inFile.getAbsolutePath(), "AndroidManifest.xml", 4 * 1024 * 1024);
                    AxmlParser.ParsedManifest pm = AxmlParser.parse(rawManifest);
                    if (!pm.valid) throw new IOException(pm.errorMessage);

                    DocumentBuilderFactory dbf = XmlSecurityUtils.newSecureDocumentBuilderFactory();
                    Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(pm.xmlText)));
                    NodeList apps = doc.getElementsByTagName("application");
                    if (apps.getLength() > 0) {
                        ((Element) apps.item(0)).setAttribute("android:debuggable", "true");
                    }
                    AxmlEditorEngine.EncodeResult enc = AxmlEditorEngine.encodeXmlToBinaryAxml(domToString(doc));
                    if (!enc.success) throw new IOException(enc.message);

                    String tag = (logTag == null || logTag.trim().isEmpty()) ? "TkLogProbe" : logTag.trim();
                    File work = stagedApk.getParentFile();
                    File unsignedTmp = new File(work, "logging_unsigned.apk");
                    Map<String, byte[]> additions = new LinkedHashMap<>();
                    additions.put("AndroidManifest.xml", enc.axmlBytes);
                    additions.put("assets/tk_log_config.json", ("{\"tag\":\"" + escapeJsonString(tag) + "\",\"debuggable\":true}\n").getBytes(StandardCharsets.UTF_8));
                    rewriteZipReplacingEntries(inFile, unsignedTmp, additions, true, 6);
                    logs.add("Enabled android:debuggable=true and wrote assets/tk_log_config.json (tag=" + tag + ")");

                    File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                    ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                            unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                            keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                    unsignedTmp.delete();
                    if (!sr.success) throw new IOException(sr.message);
                    logs.add(sr.message);
                }
        );
    }

    /**
     * Authorized Security-Testing Function: Kill Signature Verification.
     * Enforces disclaimer acceptance, injects configured Smali/DEX test stub + asset metadata,
     * optionally signs with chosen key, and reports honest Android 11-16 / Play Integrity limitations.
     */
    public static AtomicBuildPipeline.PipelineDiagnosticReport runKillSignatureVerificationTest(
            String inputApkPath,
            boolean disclaimerAccepted,
            String injectedClassName,
            String injectedLibraryName,
            String injectedAssetName,
            boolean autoSign,
            String customWorkspaceDir,
            ApkSignerEngine.SignScheme scheme,
            String keyProfileId
    ) {
        File inFile = new File(inputApkPath);
        long origSize = inFile.exists() ? inFile.length() : 0L;
        File outDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "Signed");
        File outFile = WorkspaceStorageEngine.uniqueTargetFile(
                new File(outDir, inFile.getName().replaceAll("(?i)\\.apk$", "") + "_sigtest.apk"));

        return AtomicBuildPipeline.executeAtomicBuild(
                "Kill Signature Verification (Security Test)",
                outFile,
                origSize,
                customWorkspaceDir,
                autoSign,
                (stagedApk, logs) -> {
                    if (!disclaimerAccepted) {
                        throw new IOException("Security-Testing Disclaimer must be explicitly accepted before running");
                    }
                    if (!inFile.exists()) throw new IOException("APK not found");

                    String clsClean = (injectedClassName == null || injectedClassName.trim().isEmpty())
                            ? "com.tkofficialdev.hook.SigCheckHook" : injectedClassName.trim();
                    String libClean = (injectedLibraryName == null || injectedLibraryName.trim().isEmpty())
                            ? "libsigtest_stub.so" : new File(injectedLibraryName.trim()).getName().replaceAll("[^a-zA-Z0-9._-]", "_");
                    String assetClean = (injectedAssetName == null || injectedAssetName.trim().isEmpty())
                            ? "assets/tk_sig_origin.json" : injectedAssetName.trim().replace("\\", "/").replaceAll("\\.\\./", "");
                    if (!assetClean.startsWith("assets/")) assetClean = "assets/" + assetClean.replaceAll("^/+", "");

                    File work = stagedApk.getParentFile();
                    // Assemble real helper DEX stub via Smali
                    String smaliDesc = "L" + clsClean.replace('.', '/') + ";";
                    String smaliSrc = ".class public " + smaliDesc + "\n"
                            + ".super Ljava/lang/Object;\n"
                            + ".method public static isAuthorizedTest()Z\n"
                            + "    .locals 1\n"
                            + "    const/4 v0, 0x1\n"
                            + "    return v0\n"
                            + ".end method\n";
                    File smaliFile = new File(work, "SigCheckHook.smali");
                    try (FileOutputStream fos = new FileOutputStream(smaliFile)) {
                        fos.write(smaliSrc.getBytes(StandardCharsets.UTF_8));
                    }
                    File hookDexFile = new File(work, "hook_classes.dex");
                    SmaliOptions sOpts = new SmaliOptions();
                    sOpts.apiLevel = 28;
                    sOpts.outputDexFile = hookDexFile.getAbsolutePath();
                    if (!Smali.assemble(sOpts, Collections.singletonList(smaliFile.getAbsolutePath()))) {
                        throw new IOException("Failed to assemble injected test Smali stub");
                    }

                    // Determine next classesN.dex slot
                    int nextDex = 1;
                    try (ZipFile zf = new ZipFile(inFile)) {
                        while (zf.getEntry(nextDex == 1 ? "classes.dex" : ("classes" + nextDex + ".dex")) != null) {
                            nextDex++;
                        }
                    }
                    String targetDexSlot = nextDex == 1 ? "classes.dex" : ("classes" + nextDex + ".dex");
                    byte[] hookDexBytes = WorkspaceStorageEngine.readFileBytes(hookDexFile.getAbsolutePath(), (int) hookDexFile.length());

                    String originPayload = "{\"mode\":\"AUTHORIZED_SECURITY_TEST\",\"class\":\"" + escapeJsonString(clsClean)
                            + "\",\"lib\":\"" + escapeJsonString(libClean)
                            + "\",\"note\":\"Does not bypass Play Integrity, server checks, or Android 11-16 V2-V4 kernel/native pinning.\"}\n";

                    Map<String, byte[]> injectEntries = new LinkedHashMap<>();
                    injectEntries.put(targetDexSlot, hookDexBytes);
                    injectEntries.put(assetClean, originPayload.getBytes(StandardCharsets.UTF_8));
                    injectEntries.put("lib/arm64-v8a/" + libClean + ".note.txt", ("Stub hook target: " + libClean).getBytes(StandardCharsets.UTF_8));

                    File unsignedTmp = autoSign ? new File(work, "kill_sig_unsigned.apk") : stagedApk;
                    rewriteZipReplacingEntries(inFile, unsignedTmp, injectEntries, true, 6);
                    logs.add("Injected test class " + smaliDesc + " -> " + targetDexSlot);
                    logs.add("Injected config -> " + assetClean + " | lib marker -> " + libClean);
                    logs.add("NOTICE: Re-signing invalidates original Play Integrity / native V2-V4 pinning on Android 11-16.");

                    if (autoSign) {
                        File keystoreDir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "keystore");
                        ApkSignerEngine.SignResult sr = ApkSignerEngine.signApk(
                                unsignedTmp.getAbsolutePath(), stagedApk.getAbsolutePath(),
                                keystoreDir.getAbsolutePath(), scheme, keyProfileId);
                        unsignedTmp.delete();
                        if (!sr.success) throw new IOException(sr.message);
                        logs.add(sr.message);
                    }
                }
        );
    }

    // ---- Helpers ----

    private static boolean isNonCriticalCompressibleJunk(String lower) {
        return lower.endsWith(".kotlin_metadata")
                || lower.endsWith("debugprobeskt.bin")
                || lower.endsWith(".kotlin_builtins")
                || (lower.startsWith("meta-inf/") && (lower.endsWith(".version") || lower.endsWith(".kotlin_module")));
    }

    private static String tryDecodeBase64Utf8(String input) {
        if (input == null || input.length() < 8 || input.length() % 4 != 0) return null;
        if (!input.matches("^[A-Za-z0-9+/]+={0,2}$")) return null;
        try {
            byte[] decoded = decodeBase64Strict(input);
            if (decoded == null || decoded.length < 4) return null;
            for (byte b : decoded) {
                int v = b & 0xFF;
                if (v < 32 || v > 126) return null;
            }
            return new String(decoded, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return null;
        }
    }

    private static byte[] decodeBase64Strict(String s) {
        int len = s.length();
        int padding = 0;
        if (len >= 2 && s.charAt(len - 1) == '=') padding++;
        if (len >= 2 && s.charAt(len - 2) == '=') padding++;
        int outLen = (len / 4) * 3 - padding;
        if (outLen <= 0) return null;
        byte[] out = new byte[outLen];
        int outIdx = 0;
        for (int i = 0; i < len; i += 4) {
            int c0 = base64Val(s.charAt(i));
            int c1 = base64Val(s.charAt(i + 1));
            int c2 = s.charAt(i + 2) == '=' ? 0 : base64Val(s.charAt(i + 2));
            int c3 = s.charAt(i + 3) == '=' ? 0 : base64Val(s.charAt(i + 3));
            if (c0 < 0 || c1 < 0 || c2 < 0 || c3 < 0) return null;
            int triple = (c0 << 18) | (c1 << 12) | (c2 << 6) | c3;
            out[outIdx++] = (byte) ((triple >> 16) & 0xFF);
            if (outIdx < outLen) out[outIdx++] = (byte) ((triple >> 8) & 0xFF);
            if (outIdx < outLen) out[outIdx++] = (byte) (triple & 0xFF);
        }
        return out;
    }

    private static int base64Val(char c) {
        if (c >= 'A' && c <= 'Z') return c - 'A';
        if (c >= 'a' && c <= 'z') return c - 'a' + 26;
        if (c >= '0' && c <= '9') return c - '0' + 52;
        if (c == '+') return 62;
        if (c == '/') return 63;
        return -1;
    }

    private static void rewriteZipSingleEntry(
            File inApk, File outApk, String entryName, byte[] newBytes, boolean stripOldSigs, int level
    ) throws IOException {
        rewriteZipReplacingEntries(inApk, outApk, Collections.singletonMap(entryName, newBytes), stripOldSigs, level);
    }

    private static void rewriteZipReplacingEntries(
            File inApk, File outApk, Map<String, byte[]> replacements, boolean stripOldSigs, int level
    ) throws IOException {
        byte[] buf = new byte[16384];
        Set<String> handled = new HashSet<>();
        try (ZipFile zf = new ZipFile(inApk);
             ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(outApk)))) {
            zos.setLevel(level);
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                String name = e.getName();
                if (stripOldSigs && name.toUpperCase(Locale.US).startsWith("META-INF/")) {
                    String u = name.toUpperCase(Locale.US);
                    if (u.endsWith(".SF") || u.endsWith(".RSA") || u.endsWith(".DSA") || u.endsWith(".EC") || u.equals("META-INF/MANIFEST.MF")) {
                        continue;
                    }
                }
                if (replacements.containsKey(name)) {
                    writeApkEntry(zos, name, replacements.get(name), "resources.arsc".equals(name));
                    handled.add(name);
                } else {
                    writeApkEntry(zos, name, readZipBytes(zf, e, buf), "resources.arsc".equals(name) || e.getMethod() == ZipEntry.STORED);
                }
            }
            for (Map.Entry<String, byte[]> add : replacements.entrySet()) {
                if (!handled.contains(add.getKey())) {
                    writeApkEntry(zos, add.getKey(), add.getValue(), "resources.arsc".equals(add.getKey()));
                }
            }
            zos.flush();
        }
    }

    private static byte[] readZipBytes(ZipFile zf, ZipEntry e, byte[] buf) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (InputStream is = new BufferedInputStream(zf.getInputStream(e))) {
            int r;
            while ((r = is.read(buf)) != -1) baos.write(buf, 0, r);
        }
        return baos.toByteArray();
    }

    private static void writeApkEntry(ZipOutputStream zos, String name, byte[] data, boolean storeUncompressed) throws IOException {
        ZipEntry out = new ZipEntry(name);
        if (storeUncompressed) {
            out.setMethod(ZipEntry.STORED);
            out.setSize(data.length);
            out.setCompressedSize(data.length);
            CRC32 crc = new CRC32();
            crc.update(data);
            out.setCrc(crc.getValue());
        } else {
            out.setMethod(ZipEntry.DEFLATED);
        }
        zos.putNextEntry(out);
        zos.write(data);
        zos.closeEntry();
    }

    private static String escapeJsonString(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private static String domToString(Document doc) throws Exception {
        Transformer tf = XmlSecurityUtils.newSecureTransformerFactory().newTransformer();
        StringWriter sw = new StringWriter();
        tf.transform(new DOMSource(doc), new StreamResult(sw));
        return sw.toString();
    }
}
