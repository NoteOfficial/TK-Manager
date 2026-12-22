package com.example.core;

import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;

/**
 * APK Signing & Verification Engine powered by Google apksig (V1, V2, V3)
 * with named built-in & custom keystore profile management.
 */
public final class ApkSignerEngine {

    public enum SignScheme {
        V1_V2_V3("V1+V2+V3", true, true, true),
        V1_V2("V1+V2", true, true, false),
        V1_V3("V1+V3", true, false, true),
        V1("V1", true, false, false),
        V2_V3("V2+V3", false, true, true),
        V2("V2", false, true, false),
        V3("V3", false, false, true);

        public final String label;
        public final boolean v1;
        public final boolean v2;
        public final boolean v3;

        SignScheme(String label, boolean v1, boolean v2, boolean v3) {
            this.label = label;
            this.v1 = v1;
            this.v2 = v2;
            this.v3 = v3;
        }
    }

    public static final class KeyProfile {
        public final String id;
        public final String displayName;
        public final String distinguishedName;
        public final boolean builtIn;
        public final boolean hasFiles;
        public final String sha256Fingerprint;

        public KeyProfile(
                String id,
                String displayName,
                String distinguishedName,
                boolean builtIn,
                boolean hasFiles,
                String sha256Fingerprint
        ) {
            this.id = id;
            this.displayName = displayName;
            this.distinguishedName = distinguishedName;
            this.builtIn = builtIn;
            this.hasFiles = hasFiles;
            this.sha256Fingerprint = sha256Fingerprint;
        }
    }

    public static final class SignatureInfo {
        public final boolean isSigned;
        public final boolean verified;
        public final boolean hasV1;
        public final boolean hasV2;
        public final boolean hasV3;
        public final boolean hasV2OrV3;
        public final String schemeSummary;
        public final String subject;
        public final String issuer;
        public final String sha256Fingerprint;
        public final String errorMessage;

        public SignatureInfo(
                boolean isSigned,
                boolean verified,
                boolean hasV1,
                boolean hasV2,
                boolean hasV3,
                String schemeSummary,
                String subject,
                String issuer,
                String sha256Fingerprint,
                String errorMessage
        ) {
            this.isSigned = isSigned;
            this.verified = verified;
            this.hasV1 = hasV1;
            this.hasV2 = hasV2;
            this.hasV3 = hasV3;
            this.hasV2OrV3 = hasV2 || hasV3;
            this.schemeSummary = schemeSummary;
            this.subject = subject;
            this.issuer = issuer;
            this.sha256Fingerprint = sha256Fingerprint;
            this.errorMessage = errorMessage;
        }
    }

    public static final class SignResult {
        public final boolean success;
        public final String outputPath;
        public final String schemeLabel;
        public final String keyProfileName;
        public final String certFingerprint;
        public final boolean verifiedAfterSign;
        public final String message;

        public SignResult(
                boolean success,
                String outputPath,
                String schemeLabel,
                String keyProfileName,
                String certFingerprint,
                boolean verifiedAfterSign,
                String message
        ) {
            this.success = success;
            this.outputPath = outputPath;
            this.schemeLabel = schemeLabel;
            this.keyProfileName = keyProfileName;
            this.certFingerprint = certFingerprint;
            this.verifiedAfterSign = verifiedAfterSign;
            this.message = message;
        }
    }

    private static final String[][] BUILTIN_KEYS = new String[][]{
            {"default", "Default", "CN=ApkSplit Default, O=ApkSplit dev, C=BD"},
            {"tk_official", "TK OFFICIAL", "CN=TK OFFICIAL, O=TK Official Dev, C=BD"}
    };

    private static final ConcurrentHashMap<String, CachedKeyMaterial> KEY_CACHE = new ConcurrentHashMap<>();

    private static final class CachedKeyMaterial {
        final long privMod;
        final long certMod;
        final long metaMod;
        final KeyMaterial material;

        CachedKeyMaterial(long privMod, long certMod, long metaMod, KeyMaterial material) {
            this.privMod = privMod;
            this.certMod = certMod;
            this.metaMod = metaMod;
            this.material = material;
        }
    }

    private ApkSignerEngine() {}

    public static List<KeyProfile> listKeyProfiles(String keystoreDirPath) {
        File dir = new File(keystoreDirPath);
        if (!dir.exists()) dir.mkdirs();

        List<KeyProfile> list = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        for (String[] spec : BUILTIN_KEYS) {
            String id = spec[0];
            String display = spec[1];
            String dn = spec[2];
            File pk8 = new File(dir, id + ".pk8");
            File der = new File(dir, id + ".der");
            String fp = "";
            if (der.exists()) {
                fp = computeCertSha256(der);
            }
            list.add(new KeyProfile(id, display, dn, true, pk8.exists() && der.exists(), fp));
            seenIds.add(id);
        }

        File[] files = dir.listFiles();
        if (files != null) {
            List<KeyProfile> customProfiles = new ArrayList<>();
            for (File f : files) {
                if (!f.isFile()) continue;
                String name = f.getName();
                String id = null;
                if (name.endsWith(".meta")) {
                    id = name.substring(0, name.length() - 5);
                } else if (name.endsWith(".pk8")) {
                    id = name.substring(0, name.length() - 4);
                }
                if (id == null || id.isEmpty() || seenIds.contains(id)) continue;
                File pk8 = new File(dir, id + ".pk8");
                File der = new File(dir, id + ".der");
                if (!pk8.exists() || !der.exists()) continue;

                seenIds.add(id);
                String display = id;
                String dn = "CN=" + id + ", O=ApkSplit Custom, C=BD";
                File metaFile = new File(dir, id + ".meta");
                if (metaFile.exists()) {
                    try (FileInputStream fis = new FileInputStream(metaFile)) {
                        Properties p = new Properties();
                        p.load(fis);
                        display = p.getProperty("displayName", display);
                        dn = p.getProperty("dn", dn);
                    } catch (Throwable ignored) {
                    }
                }
                String fp = computeCertSha256(der);
                customProfiles.add(new KeyProfile(id, display, dn, false, true, fp));
            }
            customProfiles.sort(Comparator.comparing(kp -> kp.displayName.toLowerCase(Locale.US)));
            list.addAll(customProfiles);
        }
        return list;
    }

    public static WorkspaceStorageEngine.OperationResult createCustomKeyProfile(
            String keystoreDirPath,
            String displayName,
            String commonName,
            String organization,
            String country,
            int validityYears
    ) {
        if (displayName == null || displayName.trim().isEmpty()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Key profile name cannot be empty", 0, 0L);
        }
        File dir = new File(keystoreDirPath);
        if (!dir.exists() && !dir.mkdirs()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Cannot create keystore directory", 0, 0L);
        }
        String sanitized = displayName.trim().toLowerCase(Locale.US).replaceAll("[^a-z0-9_]", "_");
        String id = "custom_" + sanitized + "_" + (System.currentTimeMillis() % 10000);
        String cn = (commonName == null || commonName.trim().isEmpty()) ? displayName.trim() : commonName.trim();
        String org = (organization == null || organization.trim().isEmpty()) ? "ApkSplit Custom" : organization.trim();
        String c = (country == null || country.trim().isEmpty()) ? "BD" : country.trim();
        String dn = "CN=" + cn + ", O=" + org + ", C=" + c;

        try {
            KeyMaterial km = generateAndSaveKey(dir, id, dn, Math.max(1, validityYears));
            saveMetaFile(dir, id, displayName.trim(), dn);
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            String fp = WorkspaceStorageEngine.toHex(sha.digest(km.certificate.getEncoded()));
            return new WorkspaceStorageEngine.OperationResult(
                    true,
                    new File(dir, id + ".der").getAbsolutePath(),
                    "Created key profile '" + displayName.trim() + "' (SHA-256: " + fp.substring(0, 16) + "...)",
                    1,
                    0L
            );
        } catch (Exception e) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Key generation failed: " + e.getMessage(), 0, 0L);
        }
    }

    public static WorkspaceStorageEngine.OperationResult importKeystoreFile(
            String keystoreDirPath,
            String displayName,
            String sourceKeystorePath,
            String storePassword,
            String keyAlias,
            String keyPassword
    ) {
        if (displayName == null || displayName.trim().isEmpty()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Display name required", 0, 0L);
        }
        File src = new File(sourceKeystorePath);
        if (!src.exists() || !src.isFile()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Keystore file not found", 0, 0L);
        }
        File dir = new File(keystoreDirPath);
        if (!dir.exists()) dir.mkdirs();

        String[] types = new String[]{"PKCS12", "JKS", "BKS"};
        char[] storePass = storePassword != null ? storePassword.toCharArray() : new char[0];
        char[] keyPass = (keyPassword != null && !keyPassword.isEmpty()) ? keyPassword.toCharArray() : storePass;

        for (String ksType : types) {
            try {
                KeyStore ks = KeyStore.getInstance(ksType);
                try (FileInputStream fis = new FileInputStream(src)) {
                    ks.load(fis, storePass);
                }
                String resolvedAlias = (keyAlias != null && !keyAlias.trim().isEmpty()) ? keyAlias.trim() : null;
                if (resolvedAlias == null) {
                    Enumeration<String> aliases = ks.aliases();
                    while (aliases.hasMoreElements()) {
                        String a = aliases.nextElement();
                        if (ks.isKeyEntry(a)) {
                            resolvedAlias = a;
                            break;
                        }
                    }
                }
                if (resolvedAlias == null || !ks.isKeyEntry(resolvedAlias)) {
                    continue;
                }
                Key key = ks.getKey(resolvedAlias, keyPass);
                Certificate cert = ks.getCertificate(resolvedAlias);
                if (!(key instanceof PrivateKey) || !(cert instanceof X509Certificate)) {
                    continue;
                }
                PrivateKey pk = (PrivateKey) key;
                X509Certificate x509 = (X509Certificate) cert;
                String id = "imported_" + displayName.trim().toLowerCase(Locale.US).replaceAll("[^a-z0-9_]", "_")
                        + "_" + (System.currentTimeMillis() % 10000);
                try (FileOutputStream fos = new FileOutputStream(new File(dir, id + ".pk8"))) {
                    fos.write(pk.getEncoded());
                }
                try (FileOutputStream fos = new FileOutputStream(new File(dir, id + ".der"))) {
                    fos.write(x509.getEncoded());
                }
                String dn = x509.getSubjectX500Principal().getName();
                saveMetaFile(dir, id, displayName.trim(), dn);
                return new WorkspaceStorageEngine.OperationResult(
                        true,
                        new File(dir, id + ".der").getAbsolutePath(),
                        "Imported " + ksType + " key '" + resolvedAlias + "' as " + displayName.trim(),
                        1,
                        src.length()
                );
            } catch (Throwable ignored) {
            }
        }
        return new WorkspaceStorageEngine.OperationResult(
                false, "",
                "Failed to unlock keystore as PKCS12/JKS/BKS. Verify password and key alias.",
                0, 0L
        );
    }

    public static WorkspaceStorageEngine.OperationResult deleteCustomKeyProfile(String keystoreDirPath, String profileId) {
        if (isBuiltInId(profileId)) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Built-in profiles cannot be deleted", 0, 0L);
        }
        File dir = new File(keystoreDirPath);
        boolean a = new File(dir, profileId + ".pk8").delete();
        boolean b = new File(dir, profileId + ".der").delete();
        boolean c = new File(dir, profileId + ".meta").delete();
        invalidateKeyCache(dir, profileId);
        if (a || b || c) {
            return new WorkspaceStorageEngine.OperationResult(true, "", "Removed key profile " + profileId, 1, 0L);
        }
        return new WorkspaceStorageEngine.OperationResult(false, "", "Profile files not found", 0, 0L);
    }

    private static String keyCacheKey(File dir, String profileId) {
        try {
            return dir.getCanonicalPath() + "::" + profileId;
        } catch (IOException e) {
            return dir.getAbsolutePath() + "::" + profileId;
        }
    }

    private static void invalidateKeyCache(File dir, String profileId) {
        KEY_CACHE.remove(keyCacheKey(dir, profileId));
    }

    public static SignatureInfo inspectSignature(String apkPath) {
        File file = new File(apkPath);
        if (!file.exists() || !file.isFile()) {
            return new SignatureInfo(false, false, false, false, false, "Missing file", "", "", "", "File does not exist");
        }
        try {
            ApkVerifier verifier = new ApkVerifier.Builder(file).build();
            ApkVerifier.Result result = verifier.verify();
            boolean verified = result.isVerified();
            boolean v1 = result.isVerifiedUsingV1Scheme();
            boolean v2 = result.isVerifiedUsingV2Scheme();
            boolean v3 = result.isVerifiedUsingV3Scheme();

            boolean hasSigBlock = v2 || v3 || hasApkSigBlockV2(file);
            if (hasSigBlock && !v2) {
                try {
                    ApkVerifier.Result r2 = new ApkVerifier.Builder(file)
                            .setMinCheckedPlatformVersion(24)
                            .setMaxCheckedPlatformVersion(27)
                            .build()
                            .verify();
                    v2 = r2.isVerifiedUsingV2Scheme();
                } catch (Throwable ignored) {
                }
            }
            if (hasSigBlock && !v3) {
                try {
                    ApkVerifier.Result r3 = new ApkVerifier.Builder(file)
                            .setMinCheckedPlatformVersion(28)
                            .setMaxCheckedPlatformVersion(35)
                            .build()
                            .verify();
                    v3 = r3.isVerifiedUsingV3Scheme();
                } catch (Throwable ignored) {
                }
            }
            if (!v1 && hasV1SignatureEntry(file)) {
                try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
                    com.android.apksig.util.DataSource ds =
                            com.android.apksig.util.DataSources.asDataSource(raf, 0, raf.length());
                    com.android.apksig.apk.ApkUtils.ZipSections zipSections =
                            com.android.apksig.apk.ApkUtils.findZipSections(ds);
                    java.util.Map<Integer, String> schemeNames = new java.util.HashMap<>();
                    schemeNames.put(2, "APK Signature Scheme v2");
                    schemeNames.put(3, "APK Signature Scheme v3");
                    java.util.Set<Integer> verifiedIds = new java.util.HashSet<>();
                    if (v2) verifiedIds.add(2);
                    if (v3) verifiedIds.add(3);
                    com.android.apksig.internal.apk.v1.V1SchemeVerifier.Result r1 =
                            com.android.apksig.internal.apk.v1.V1SchemeVerifier.verify(
                                    ds,
                                    zipSections,
                                    schemeNames,
                                    verifiedIds,
                                    23,
                                    23
                            );
                    v1 = r1 != null && r1.verified && !r1.signers.isEmpty();
                } catch (Throwable ignored) {
                }
            }

            String subject = "";
            String issuer = "";
            String sha256 = "";
            List<X509Certificate> certs = result.getSignerCertificates();
            if (certs != null && !certs.isEmpty()) {
                X509Certificate x509 = certs.get(0);
                subject = x509.getSubjectX500Principal().getName();
                issuer = x509.getIssuerX500Principal().getName();
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                sha256 = WorkspaceStorageEngine.toHex(md.digest(x509.getEncoded()));
            }

            List<String> schemes = new ArrayList<>();
            if (v1) schemes.add("V1");
            if (v2) schemes.add("V2");
            if (v3) schemes.add("V3");

            StringBuilder errSb = new StringBuilder();
            if (!result.getAllErrors().isEmpty()) {
                for (ApkVerifier.IssueWithParams issue : result.getAllErrors()) {
                    if (errSb.length() > 0) errSb.append("; ");
                    errSb.append(issue.toString());
                }
            }

            String summary;
            if (!schemes.isEmpty()) {
                summary = String.join("+", schemes) + (verified ? " (Verified)" : " (Tampered/Error)");
            } else if (hasSigBlock) {
                summary = "V2/V3 Block Present (Unverified)";
            } else {
                summary = "Unsigned";
            }

            boolean isSigned = !schemes.isEmpty() || hasSigBlock;
            return new SignatureInfo(isSigned, verified, v1, v2, v3, summary, subject, issuer, sha256, errSb.toString());
        } catch (Throwable t) {
            return new SignatureInfo(false, false, false, false, false, "Verification Error", "", "", "", t.getMessage());
        }
    }

    public static SignResult signApk(String inputApkPath, String outputApkPath, String keystoreDirPath) {
        return signApk(inputApkPath, outputApkPath, keystoreDirPath, SignScheme.V1_V2_V3, "default");
    }

    public static SignResult signApk(
            String inputApkPath,
            String outputApkPath,
            String keystoreDirPath,
            SignScheme scheme,
            String keyProfileId
    ) {
        return signApk(inputApkPath, outputApkPath, keystoreDirPath, scheme, keyProfileId, null);
    }

    public static SignResult signApk(
            String inputApkPath,
            String outputApkPath,
            String keystoreDirPath,
            SignScheme scheme,
            String keyProfileId,
            String customV1Filename
    ) {
        File inFile = new File(inputApkPath);
        if (!inFile.exists() || !inFile.isFile()) {
            return new SignResult(false, "", scheme.label, keyProfileId, "", false, "Input APK not found: " + inputApkPath);
        }
        File tmpOut = null;
        try {
            File ksDir = new File(keystoreDirPath);
            String resolvedId = (keyProfileId == null || keyProfileId.trim().isEmpty()) ? "default" : keyProfileId.trim();
            KeyMaterial km = loadOrCreateKeyMaterial(ksDir, resolvedId);

            File outFile = new File(outputApkPath);
            if (outFile.getParentFile() != null && !outFile.getParentFile().exists()) {
                outFile.getParentFile().mkdirs();
            }
            tmpOut = new File(outFile.getParentFile(), outFile.getName() + ".signing.tmp");
            if (tmpOut.exists()) tmpOut.delete();

            int minSdk = 21;
            try {
                byte[] manifestBytes = ZipArchiveEngine.readArchiveEntryBytes(inFile.getAbsolutePath(), "AndroidManifest.xml", 4 * 1024 * 1024);
                AxmlParser.ParsedManifest pm = AxmlParser.parse(manifestBytes);
                if (pm.valid && pm.minSdk > 0) {
                    minSdk = Math.max(14, pm.minSdk);
                }
            } catch (Throwable ignored) {
            }

            String signerName = km.displayName;
            if (customV1Filename != null && !customV1Filename.trim().isEmpty()) {
                String cleanV1 = customV1Filename.trim().replaceAll("[^A-Za-z0-9._-]", "_");
                if (cleanV1.length() > 8) cleanV1 = cleanV1.substring(0, 8);
                if (!cleanV1.isEmpty()) signerName = cleanV1.toUpperCase(Locale.US);
            }

            ApkSigner.SignerConfig signerConfig = new ApkSigner.SignerConfig.Builder(
                    signerName,
                    km.privateKey,
                    Collections.singletonList(km.certificate)
            ).build();

            ApkSigner.Builder builder = new ApkSigner.Builder(Collections.singletonList(signerConfig))
                    .setInputApk(inFile)
                    .setOutputApk(tmpOut)
                    .setCreatedBy("ApkSplit dev 1.1.0")
                    .setMinSdkVersion(minSdk)
                    .setV1SigningEnabled(scheme.v1)
                    .setV2SigningEnabled(scheme.v2)
                    .setV3SigningEnabled(scheme.v3)
                    .setV4SigningEnabled(false)
                    .setDebuggableApkPermitted(true);

            builder.build().sign();

            ApkVerifier.Result verifyRes = new ApkVerifier.Builder(tmpOut)
                    .setMinCheckedPlatformVersion(Math.max(14, minSdk))
                    .build()
                    .verify();
            boolean verified = verifyRes.isVerified();

            if (outFile.exists()) outFile.delete();
            if (!tmpOut.renameTo(outFile)) {
                try (InputStream is = new java.io.BufferedInputStream(new FileInputStream(tmpOut), 65536);
                     java.io.OutputStream os = new java.io.BufferedOutputStream(new FileOutputStream(outFile), 65536)) {
                    byte[] buf = new byte[65536];
                    int r;
                    while ((r = is.read(buf)) != -1) {
                        os.write(buf, 0, r);
                    }
                    os.flush();
                }
            }

            MessageDigest mdSha256 = MessageDigest.getInstance("SHA-256");
            String fp = WorkspaceStorageEngine.toHex(mdSha256.digest(km.certificate.getEncoded()));
            String msg = "Signed (" + scheme.label + ") with '" + km.displayName + "'"
                    + (verified ? " • Verified OK" : " • Warning: verify reported errors");
            return new SignResult(true, outFile.getAbsolutePath(), scheme.label, km.displayName, fp, verified, msg);
        } catch (Throwable e) {
            return new SignResult(false, "", scheme.label, keyProfileId, "", false, "Signing failed: " + e.getMessage());
        } finally {
            if (tmpOut != null && tmpOut.exists()) {
                tmpOut.delete();
            }
        }
    }

    private static boolean hasApkSigBlockV2(File file) {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            long len = raf.length();
            if (len < 64) return false;
            long searchStart = Math.max(0, len - 65536);
            int tailLen = (int) (len - searchStart);
            byte[] tail = new byte[tailLen];
            raf.seek(searchStart);
            raf.readFully(tail);
            int eocdIdx = -1;
            for (int i = tailLen - 22; i >= 0; i--) {
                if (tail[i] == 0x50 && tail[i + 1] == 0x4b && tail[i + 2] == 0x05 && tail[i + 3] == 0x06) {
                    eocdIdx = i;
                    break;
                }
            }
            if (eocdIdx < 0) return false;
            ByteBuffer bb = ByteBuffer.wrap(tail, eocdIdx, 22).order(ByteOrder.LITTLE_ENDIAN);
            long cdOffset = bb.getInt(16) & 0xFFFFFFFFL;
            if (cdOffset < 24 || cdOffset > len) return false;
            byte[] magic = new byte[16];
            raf.seek(cdOffset - 16);
            raf.readFully(magic);
            return "APK Sig Block 42".equals(new String(magic, StandardCharsets.US_ASCII));
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean isBuiltInId(String id) {
        for (String[] spec : BUILTIN_KEYS) {
            if (spec[0].equals(id)) return true;
        }
        return false;
    }

    private static String computeCertSha256(File certFile) {
        try {
            byte[] certBytes = WorkspaceStorageEngine.readFileBytes(certFile.getAbsolutePath(), 32768);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return WorkspaceStorageEngine.toHex(md.digest(certBytes));
        } catch (Throwable t) {
            return "";
        }
    }

    private static void saveMetaFile(File dir, String id, String displayName, String dn) throws IOException {
        Properties props = new Properties();
        props.setProperty("id", id);
        props.setProperty("displayName", displayName);
        props.setProperty("dn", dn);
        try (FileOutputStream fos = new FileOutputStream(new File(dir, id + ".meta"))) {
            props.store(fos, "ApkSplit dev Key Profile");
        }
    }

    private static final class KeyMaterial {
        final String displayName;
        final PrivateKey privateKey;
        final X509Certificate certificate;

        KeyMaterial(String displayName, PrivateKey privateKey, X509Certificate certificate) {
            this.displayName = displayName;
            this.privateKey = privateKey;
            this.certificate = certificate;
        }
    }

    private static KeyMaterial loadOrCreateKeyMaterial(File keystoreDir, String profileId) throws Exception {
        if (!keystoreDir.exists()) keystoreDir.mkdirs();

        String displayName = profileId;
        String dn = "CN=" + profileId + ", O=ApkSplit dev, C=BD";
        for (String[] spec : BUILTIN_KEYS) {
            if (spec[0].equals(profileId)) {
                displayName = spec[1];
                dn = spec[2];
                break;
            }
        }
        File metaFile = new File(keystoreDir, profileId + ".meta");
        File privFile = new File(keystoreDir, profileId + ".pk8");
        File certFile = new File(keystoreDir, profileId + ".der");
        String cacheKey = keyCacheKey(keystoreDir, profileId);

        if (privFile.exists() && certFile.exists()) {
            long privMod = privFile.lastModified();
            long certMod = certFile.lastModified();
            long metaMod = metaFile.exists() ? metaFile.lastModified() : 0L;
            CachedKeyMaterial cached = KEY_CACHE.get(cacheKey);
            if (cached != null && cached.privMod == privMod && cached.certMod == certMod && cached.metaMod == metaMod) {
                return cached.material;
            }
            if (metaFile.exists()) {
                try (FileInputStream fis = new FileInputStream(metaFile)) {
                    Properties p = new Properties();
                    p.load(fis);
                    displayName = p.getProperty("displayName", displayName);
                    dn = p.getProperty("dn", dn);
                } catch (Throwable ignored) {
                }
            }
            try {
                byte[] privBytes = WorkspaceStorageEngine.readFileBytes(privFile.getAbsolutePath(), 32768);
                byte[] certBytes = WorkspaceStorageEngine.readFileBytes(certFile.getAbsolutePath(), 32768);
                PrivateKey pk = decodePrivateKey(privBytes);
                CertificateFactory cf = CertificateFactory.getInstance("X.509");
                X509Certificate cert = (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(certBytes));
                KeyMaterial km = new KeyMaterial(displayName, pk, cert);
                KEY_CACHE.put(cacheKey, new CachedKeyMaterial(privMod, certMod, metaMod, km));
                return km;
            } catch (Throwable ignored) {
            }
        } else if (metaFile.exists()) {
            try (FileInputStream fis = new FileInputStream(metaFile)) {
                Properties p = new Properties();
                p.load(fis);
                displayName = p.getProperty("displayName", displayName);
                dn = p.getProperty("dn", dn);
            } catch (Throwable ignored) {
            }
        }

        KeyMaterial km = generateAndSaveKey(keystoreDir, profileId, dn, 25);
        KeyMaterial named = new KeyMaterial(displayName, km.privateKey, km.certificate);
        KEY_CACHE.put(cacheKey, new CachedKeyMaterial(
                privFile.lastModified(),
                certFile.lastModified(),
                metaFile.exists() ? metaFile.lastModified() : 0L,
                named
        ));
        return named;
    }

    private static PrivateKey decodePrivateKey(byte[] privBytes) throws Exception {
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(privBytes);
        for (String alg : new String[]{"RSA", "EC", "DSA"}) {
            try {
                return KeyFactory.getInstance(alg).generatePrivate(spec);
            } catch (Exception ignored) {
            }
        }
        throw new IllegalArgumentException("Unsupported private key encoding");
    }

    private static KeyMaterial generateAndSaveKey(File keystoreDir, String id, String dn, int years) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair pair = kpg.generateKeyPair();
        BigInteger serial = BigInteger.valueOf(Math.abs(System.nanoTime()));
        byte[] dnDer = buildDistinguishedName(dn);
        byte[] certDer = buildSelfSignedX509(pair, serial, dnDer, years);

        try (FileOutputStream fos = new FileOutputStream(new File(keystoreDir, id + ".pk8"))) {
            fos.write(pair.getPrivate().getEncoded());
        }
        try (FileOutputStream fos = new FileOutputStream(new File(keystoreDir, id + ".der"))) {
            fos.write(certDer);
        }
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        X509Certificate x509 = (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(certDer));
        return new KeyMaterial(id, pair.getPrivate(), x509);
    }

    // ---- Pure DER/ASN.1 Builder for X.509 v3 ----

    private static final byte[] OID_SHA256_WITH_RSA = oid(1, 2, 840, 113549, 1, 1, 11);

    private static byte[] buildSelfSignedX509(KeyPair pair, BigInteger serial, byte[] dnDer, int years) throws Exception {
        byte[] spki = new X509EncodedKeySpec(pair.getPublic().getEncoded()).getEncoded();
        byte[] algId = derSeq(derObjId(OID_SHA256_WITH_RSA), derNull());

        Date now = new Date(System.currentTimeMillis() - 86400_000L);
        Date exp = new Date(System.currentTimeMillis() + 365L * Math.max(1, years) * 86400_000L);
        byte[] validity = derSeq(derGeneralizedTime(now), derGeneralizedTime(exp));

        byte[] tbs = derSeq(
                derContextExplicit(0, derInteger(BigInteger.valueOf(2))),
                derInteger(serial),
                algId,
                dnDer,
                validity,
                dnDer,
                spki
        );

        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(pair.getPrivate());
        sig.update(tbs);
        byte[] sigBytes = sig.sign();
        return derSeq(tbs, algId, derBitString(sigBytes));
    }

    private static byte[] buildDistinguishedName(String dn) {
        String[] parts = dn.split(",");
        List<byte[]> rdns = new ArrayList<>();
        for (String p : parts) {
            String[] kv = p.trim().split("=", 2);
            if (kv.length != 2) continue;
            byte[] oidBytes;
            String key = kv[0].trim();
            if ("CN".equalsIgnoreCase(key)) oidBytes = oid(2, 5, 4, 3);
            else if ("O".equalsIgnoreCase(key)) oidBytes = oid(2, 5, 4, 10);
            else if ("OU".equalsIgnoreCase(key)) oidBytes = oid(2, 5, 4, 11);
            else if ("L".equalsIgnoreCase(key)) oidBytes = oid(2, 5, 4, 7);
            else if ("ST".equalsIgnoreCase(key)) oidBytes = oid(2, 5, 4, 8);
            else if ("C".equalsIgnoreCase(key)) oidBytes = oid(2, 5, 4, 6);
            else continue;
            byte[] attr = derSeq(derObjId(oidBytes), derUtf8String(kv[1].trim()));
            rdns.add(derSet(attr));
        }
        return derSeq(rdns.toArray(new byte[0][]));
    }

    private static byte[] derSeq(byte[]... items) { return derWrap(0x30, concat(items)); }
    private static byte[] derSet(byte[]... items) { return derWrap(0x31, concat(items)); }
    private static byte[] derContextExplicit(int tagNo, byte[] inner) { return derWrap(0xA0 | tagNo, inner); }
    private static byte[] derInteger(BigInteger val) { return derWrap(0x02, val.toByteArray()); }
    private static byte[] derNull() { return new byte[]{0x05, 0x00}; }
    private static byte[] derObjId(byte[] encodedOid) { return derWrap(0x06, encodedOid); }
    private static byte[] derUtf8String(String s) { return derWrap(0x0C, s.getBytes(StandardCharsets.UTF_8)); }

    private static byte[] derBitString(byte[] data) {
        byte[] content = new byte[data.length + 1];
        content[0] = 0;
        System.arraycopy(data, 0, content, 1, data.length);
        return derWrap(0x03, content);
    }

    private static byte[] derGeneralizedTime(Date date) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return derWrap(0x18, sdf.format(date).getBytes(StandardCharsets.US_ASCII));
    }

    private static byte[] derWrap(int tag, byte[] content) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(content.length + 6);
        out.write(tag);
        int len = content.length;
        if (len < 128) out.write(len);
        else if (len <= 0xFF) { out.write(0x81); out.write(len); }
        else if (len <= 0xFFFF) { out.write(0x82); out.write((len >>> 8) & 0xFF); out.write(len & 0xFF); }
        else { out.write(0x83); out.write((len >>> 16) & 0xFF); out.write((len >>> 8) & 0xFF); out.write(len & 0xFF); }
        out.write(content, 0, content.length);
        return out.toByteArray();
    }

    private static byte[] concat(byte[]... arrays) {
        int total = 0;
        for (byte[] a : arrays) total += a.length;
        byte[] out = new byte[total];
        int pos = 0;
        for (byte[] a : arrays) {
            System.arraycopy(a, 0, out, pos, a.length);
            pos += a.length;
        }
        return out;
    }

    private static byte[] oid(int... arcs) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(arcs[0] * 40 + arcs[1]);
        for (int i = 2; i < arcs.length; i++) {
            int v = arcs[i];
            if (v < 128) {
                out.write(v);
            } else {
                byte[] tmp = new byte[5];
                int idx = 4;
                tmp[idx--] = (byte) (v & 0x7F);
                v >>>= 7;
                while (v > 0) {
                    tmp[idx--] = (byte) ((v & 0x7F) | 0x80);
                    v >>>= 7;
                }
                out.write(tmp, idx + 1, 4 - idx);
            }
        }
        return out.toByteArray();
    }

    private static boolean hasV1SignatureEntry(File file) {
        try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(file)) {
            java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                String name = en.nextElement().getName();
                if (name.startsWith("META-INF/") && name.length() > 12) {
                    String upper = name.toUpperCase(Locale.US);
                    if (upper.endsWith(".SF") && name.indexOf('/', 9) < 0) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
