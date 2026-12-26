package com.example

import com.android.tools.smali.smali.Smali
import com.android.tools.smali.smali.SmaliOptions
import com.example.core.ApkFunctionSuiteEngine
import com.example.core.ApkSignerEngine
import com.example.core.ApkSplitMerger
import com.example.core.ArscEditorEngine
import com.example.core.AtomicBuildPipeline
import com.example.core.AxmlEditorEngine
import com.example.core.AxmlParser
import com.example.core.DexInspector
import com.example.core.LanWebServerEngine
import com.example.core.SmaliDexEngine
import com.example.core.WorkspaceStorageEngine
import com.example.core.ZipArchiveEngine
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CoreEnginesUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `workspace required subfolders match specification`() {
        val expected = listOf(
            ".recycle", "apks", "Merged", "Compressed", "Signed",
            "Extracted", "Projects", "keys", "keystore", "injectionSchemes", "Temp"
        )
        assertEquals(expected, WorkspaceStorageEngine.REQUIRED_SUBFOLDERS.toList())
    }

    @Test
    fun `compress list extract and clean temp work cleanly`() {
        val srcDir = tempFolder.newFolder("sample_src")
        val txtFile = File(srcDir, "hello.txt")
        txtFile.writeText("ApkSplit dev test payload")

        val zipOut = File(tempFolder.root, "bundle.zip")
        val compRes = ZipArchiveEngine.compressToZip(listOf(srcDir.absolutePath), zipOut.absolutePath, 6, null)
        assertTrue(compRes.success)
        assertTrue(zipOut.exists())

        val listing = ZipArchiveEngine.listArchiveEntries(zipOut.absolutePath)
        assertTrue(listing.valid)
        assertTrue(listing.entries.any { it.name.endsWith("hello.txt") })

        val extractDir = tempFolder.newFolder("extracted")
        val extRes = ZipArchiveEngine.extractArchive(zipOut.absolutePath, extractDir.absolutePath, null)
        assertTrue(extRes.success)
        assertTrue(File(extractDir, "sample_src/hello.txt").readText() == "ApkSplit dev test payload")
    }

    @Test
    fun `apk signer creates valid v1 v2 v3 apksig signatures and manages named key profiles`() {
        val missingSig = ApkSignerEngine.inspectSignature(File(tempFolder.root, "missing.apk").absolutePath)
        assertFalse(missingSig.isSigned)

        val unsignedApk = createSyntheticApkWithValidAxml(File(tempFolder.root, "unsigned.apk"))
        assertFalse(ApkSignerEngine.inspectSignature(unsignedApk.absolutePath).isSigned)

        val keystoreDir = tempFolder.newFolder("keystore")
        val profiles = ApkSignerEngine.listKeyProfiles(keystoreDir.absolutePath)
        assertEquals(listOf("Default", "TK OFFICIAL"), profiles.map { it.displayName })

        val signedAll = File(tempFolder.root, "signed_v123.apk")
        val resAll = ApkSignerEngine.signApk(
            unsignedApk.absolutePath,
            signedAll.absolutePath,
            keystoreDir.absolutePath,
            ApkSignerEngine.SignScheme.V1_V2_V3,
            "default"
        )
        assertTrue(resAll.message, resAll.success)
        assertTrue(resAll.verifiedAfterSign)
        assertEquals("Default", resAll.keyProfileName)

        val sigInfo = ApkSignerEngine.inspectSignature(signedAll.absolutePath)
        val entriesDebug = ZipArchiveEngine.listArchiveEntries(signedAll.absolutePath).entries.map { it.name }
        assertTrue(sigInfo.isSigned)
        assertTrue(sigInfo.verified)
        assertTrue("Expected V1 in ${sigInfo.schemeSummary} | err=${sigInfo.errorMessage} | entries=$entriesDebug", sigInfo.hasV1)
        assertTrue(sigInfo.hasV2)
        assertTrue(sigInfo.hasV3)
        assertTrue(sigInfo.sha256Fingerprint.isNotEmpty())

        val signedV2Only = File(tempFolder.root, "signed_v2.apk")
        val resV2 = ApkSignerEngine.signApk(
            unsignedApk.absolutePath,
            signedV2Only.absolutePath,
            keystoreDir.absolutePath,
            ApkSignerEngine.SignScheme.V2,
            "tk_official"
        )
        assertTrue(resV2.message, resV2.success)
        assertEquals("TK OFFICIAL", resV2.keyProfileName)
        val infoV2 = ApkSignerEngine.inspectSignature(signedV2Only.absolutePath)
        assertFalse(infoV2.hasV1)
        assertTrue(infoV2.hasV2)

        val updatedProfiles = ApkSignerEngine.listKeyProfiles(keystoreDir.absolutePath)
        assertEquals(listOf("Default", "TK OFFICIAL"), updatedProfiles.map { it.displayName })

        val customRes = ApkSignerEngine.createCustomKeyProfile(
            keystoreDir.absolutePath, "MyCustomKey", "Mr TK", "TK Lab", "BD", 10
        )
        assertTrue(customRes.message, customRes.success)
        val withCustom = ApkSignerEngine.listKeyProfiles(keystoreDir.absolutePath)
        val created = withCustom.find { it.displayName == "MyCustomKey" }
        assertNotNull("Custom key profile must be returned by listKeyProfiles()", created)
        assertFalse(created!!.builtIn)
        assertTrue(created.hasFiles && created.sha256Fingerprint.isNotEmpty())
        assertTrue(ApkSignerEngine.deleteCustomKeyProfile(keystoreDir.absolutePath, created.id).success)
        assertFalse(ApkSignerEngine.listKeyProfiles(keystoreDir.absolutePath).any { it.id == created.id })
    }

    @Test
    fun `split merger merges apks bundle and renumbers dex files`() {
        val baseApk = createSyntheticApkWithValidAxml(File(tempFolder.root, "base.apk"))
        val abiApk = createSyntheticSplitAbiApk(File(tempFolder.root, "config.arm64_v8a.apk"))

        val bundleApks = File(tempFolder.root, "test_bundle.apks")
        ZipOutputStream(FileOutputStream(bundleApks)).use { zos ->
            listOf(baseApk, abiApk).forEach { f ->
                zos.putNextEntry(ZipEntry(f.name))
                zos.write(f.readBytes())
                zos.closeEntry()
            }
        }

        val workTemp = tempFolder.newFolder("work_temp")
        val keystoreDir = tempFolder.newFolder("ks")
        val analysis = ApkSplitMerger.analyzeInputs(listOf(bundleApks.absolutePath), workTemp.absolutePath)
        assertTrue(analysis.errorMessage, analysis.valid)
        assertEquals(2, analysis.splits.size)

        val mergedOut = File(tempFolder.root, "merged_universal.apk")
        val mergeRes = ApkSplitMerger.mergeSplitsToApk(
            analysis.splits,
            mergedOut.absolutePath,
            workTemp.absolutePath,
            keystoreDir.absolutePath,
            true,
            null
        )
        assertTrue(mergeRes.message, mergeRes.success)
        assertEquals(2, mergeRes.mergedSplitCount)
        assertTrue(mergeRes.signed)

        val listing = ZipArchiveEngine.listArchiveEntries(mergedOut.absolutePath)
        assertTrue(listing.entries.any { it.name == "classes.dex" })
        assertTrue(listing.entries.any { it.name == "lib/arm64-v8a/libnative.so" })
        assertTrue(ApkSignerEngine.inspectSignature(mergedOut.absolutePath).isSigned)
    }

    @Test
    fun `axml and dex parsers report real errors on invalid bytes`() {
        val badAxml = AxmlParser.parse(byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08))
        assertFalse(badAxml.valid)

        val badDex = DexInspector.inspect(ByteArray(128) { 0 }, 10)
        assertFalse(badDex.valid)

        val dexHeader = ByteArray(112)
        "dex\n035\u0000".toByteArray(StandardCharsets.US_ASCII).copyInto(dexHeader, 0)
        ByteBuffer.wrap(dexHeader).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(32, 112) // file_size
            putInt(36, 112) // header_size
            putInt(40, 0x12345678) // endian_tag
        }
        val validDex = DexInspector.inspect(dexHeader, 10)
        assertTrue(validDex.valid)
        assertEquals("035", validDex.dexVersion)
    }

    @Test
    fun `prevent deletion preference blocks deletion`() {
        val file = File(tempFolder.root, "protected.txt").apply { writeText("keep me") }
        val res = WorkspaceStorageEngine.deleteFileOrMoveToRecycle(
            file.absolutePath,
            tempFolder.root.absolutePath,
            true,
            true
        )
        assertFalse(res.success)
        assertTrue(file.exists())
    }

    @Test
    fun `smali dex engine disassembles compiles repairs and replaces strings cleanly`() {
        val smaliFile = File(tempFolder.root, "Hello.smali")
        smaliFile.writeText(
            """
            .class public Lcom/tk/Hello;
            .super Ljava/lang/Object;

            .method public static greet()Ljava/lang/String;
                .registers 1
                const-string v0, "HelloOriginal"
                return-object v0
            .end method
            """.trimIndent()
        )
        val builtDex = File(tempFolder.root, "hello.dex")
        val opts = SmaliOptions().apply {
            apiLevel = 28
            outputDexFile = builtDex.absolutePath
            jobs = 1
        }
        assertTrue(Smali.assemble(opts, listOf(smaliFile.absolutePath)))
        val dexBytes = builtDex.readBytes()

        val model = SmaliDexEngine.loadDexModel(dexBytes)
        assertTrue(model.errorMessage, model.valid)
        assertEquals(1, model.classCount)
        assertTrue(model.strings.contains("HelloOriginal"))

        val disasm = SmaliDexEngine.disassembleClassToSmali(
            dexBytes,
            "Lcom/tk/Hello;",
            SmaliDexEngine.CompilationOpts(28, false, false, false, false, false)
        )
        assertTrue(disasm.contains("HelloOriginal"))
        assertTrue(SmaliDexEngine.checkSmaliSyntax(disasm).valid)
        assertFalse(SmaliDexEngine.checkSmaliSyntax(disasm.replace(".end method", "")).valid)

        val edited = disasm.replace("HelloOriginal", "HelloCompiled")
        val compileRes = SmaliDexEngine.compileSmaliIntoDex(
            dexBytes,
            "Lcom/tk/Hello;",
            edited,
            SmaliDexEngine.CompilationOpts(28, false, false, false, false, false),
            tempFolder.newFolder("smali_work")
        )
        assertTrue(compileRes.message, compileRes.success)
        val updatedModel = SmaliDexEngine.loadDexModel(compileRes.dexBytes)
        assertTrue(updatedModel.strings.contains("HelloCompiled"))

        val bulkRes = SmaliDexEngine.bulkReplaceDexStrings(
            compileRes.dexBytes,
            mapOf("HelloCompiled" to "HelloReplaced"),
            28,
            tempFolder.newFolder("bulk_work")
        )
        assertTrue(bulkRes.message, bulkRes.success)
        assertTrue(SmaliDexEngine.loadDexModel(bulkRes.dexBytes).strings.contains("HelloReplaced"))

        val repaired = SmaliDexEngine.repairDexHeader(bulkRes.dexBytes)
        assertTrue(repaired.message, repaired.success)
    }

    @Test
    fun `axml encoder produces valid binary manifest and apk patch creates bak`() {
        val manifestXml = """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="com.tkofficialdev.sample"
                android:versionCode="110"
                android:versionName="1.1.0">
                <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="35" />
                <uses-permission android:name="android.permission.INTERNET" />
                <application android:label="SampleApp" />
            </manifest>
        """.trimIndent()
        val enc = AxmlEditorEngine.encodeXmlToBinaryAxml(manifestXml)
        assertTrue(enc.message, enc.success)

        val parsed = AxmlParser.parse(enc.axmlBytes)
        assertTrue(parsed.errorMessage, parsed.valid)
        assertEquals("com.tkofficialdev.sample", parsed.packageName)
        assertEquals("1.1.0", parsed.versionName)
        assertTrue(parsed.permissions.contains("android.permission.INTERNET"))

        val apkFile = createSyntheticApk(File(tempFolder.root, "patch_target.apk"), withDex = true)
        val patchRes = AxmlEditorEngine.patchEntryInApkWithRollback(
            apkFile.absolutePath,
            "AndroidManifest.xml",
            enc.axmlBytes,
            true
        )
        assertTrue(patchRes.message, patchRes.success)
        assertTrue(File(apkFile.absolutePath + ".bak").exists())

        val readBack = ZipArchiveEngine.readArchiveEntryBytes(apkFile.absolutePath, "AndroidManifest.xml", 1024 * 1024)
        assertEquals("com.tkofficialdev.sample", AxmlParser.parse(readBack).packageName)
    }

    @Test
    fun `arsc editor rewrites and appends global strings cleanly`() {
        val arscBytes = buildMinimalSyntheticArsc(listOf("app_title", "hello_world"))
        val rewrite = ArscEditorEngine.rewriteGlobalStrings(arscBytes, mapOf(1 to "hello_apksplit"))
        assertTrue(rewrite.message, rewrite.success)
        val decoded = ArscEditorEngine.decode(rewrite.arscBytes)
        assertTrue(decoded.errorMessage, decoded.valid)
        assertEquals(listOf("app_title", "hello_apksplit"), decoded.globalStrings)

        val appended = ArscEditorEngine.appendPoolString(rewrite.arscBytes, "extra_string")
        assertTrue(appended.message, appended.success)
        val decoded2 = ArscEditorEngine.decode(appended.arscBytes)
        assertEquals(listOf("app_title", "hello_apksplit", "extra_string"), decoded2.globalStrings)
    }

    @Test
    fun `split merger cleans tracking meta-data and streams live console logs`() {
        val baseXml = """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="com.example.splitapp"
                android:isSplitRequired="true">
                <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="35" />
                <application android:label="SplitApp" android:isSplitRequired="true">
                    <meta-data android:name="com.android.vending.splits.required" android:value="true" />
                    <meta-data android:name="com.android.stamp.source" android:value="play" />
                </application>
            </manifest>
        """.trimIndent()
        val baseManifest = AxmlEditorEngine.encodeXmlToBinaryAxml(baseXml).axmlBytes
        val baseApk = createSyntheticApkWithManifest(File(tempFolder.root, "base_split.apk"), baseManifest)
        val abiApk = createSyntheticSplitAbiApk(File(tempFolder.root, "config.arm64_v8a.apk"))

        val workTemp = tempFolder.newFolder("merge_clean_temp")
        val ksDir = tempFolder.newFolder("merge_clean_ks")
        val analysis = ApkSplitMerger.analyzeInputs(listOf(baseApk.absolutePath, abiApk.absolutePath), workTemp.absolutePath)
        assertTrue(analysis.valid)

        val liveLogs = mutableListOf<String>()
        val mergedOut = File(tempFolder.root, "cleaned_merged.apk")
        val res = ApkSplitMerger.mergeSplitsToApk(
            analysis.splits,
            mergedOut.absolutePath,
            workTemp.absolutePath,
            ksDir.absolutePath,
            true,
            ApkSignerEngine.SignScheme.V1_V2,
            "default",
            6,
            true
        ) { line, _ -> liveLogs.add(line) }

        assertTrue(res.message, res.success)
        assertTrue(res.cleanedManifestTags > 0)
        assertTrue(liveLogs.any { it.contains("com.android.vending.splits.required") })
        assertTrue(liveLogs.any { it.contains("File saved successfully") })
        val mergedManifestBytes = ZipArchiveEngine.readArchiveEntryBytes(mergedOut.absolutePath, "AndroidManifest.xml", 1024 * 1024)
        val parsed = AxmlParser.parse(mergedManifestBytes)
        assertFalse(parsed.xmlText.contains("com.android.vending.splits.required"))
        assertEquals("com.example.splitapp", parsed.packageName)

        // Verify zero-bloat compression: STORED compressible entries (.so / .ttf / .json) get DEFLATED
        val bigStoredBase = createSyntheticApkWithManifest(File(tempFolder.root, "bloated_base.apk"), baseManifest)
        val bigStoredZip = File(tempFolder.root, "bloated_bundle.apks")
        val bigPayload = ByteArray(256 * 1024) { 'A'.code.toByte() }
        val bigBaseApk = File(tempFolder.root, "big_base.apk")
        ZipOutputStream(FileOutputStream(bigBaseApk)).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write(baseManifest)
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("resources.arsc"))
            zos.write(buildMinimalSyntheticArsc(listOf("app_name", "ok")))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("res/xml/splits0.xml"))
            zos.write("<splits/>".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
            val storedFont = ZipEntry("assets/big_font.ttf").apply {
                method = ZipEntry.STORED
                size = bigPayload.size.toLong()
                compressedSize = bigPayload.size.toLong()
                crc = java.util.zip.CRC32().apply { update(bigPayload) }.value
            }
            zos.putNextEntry(storedFont)
            zos.write(bigPayload)
            zos.closeEntry()
            val storedSo = ZipEntry("lib/arm64-v8a/libbig.so").apply {
                method = ZipEntry.STORED
                size = bigPayload.size.toLong()
                compressedSize = bigPayload.size.toLong()
                crc = java.util.zip.CRC32().apply { update(bigPayload) }.value
            }
            zos.putNextEntry(storedSo)
            zos.write(bigPayload)
            zos.closeEntry()
        }
        ZipOutputStream(FileOutputStream(bigStoredZip)).use { zos ->
            zos.putNextEntry(ZipEntry("base.apk"))
            zos.write(bigBaseApk.readBytes())
            zos.closeEntry()
        }
        val bloatAnalysis = ApkSplitMerger.analyzeInputs(listOf(bigStoredZip.absolutePath), workTemp.absolutePath)
        assertTrue(bloatAnalysis.valid)
        val compactOut = File(tempFolder.root, "compact_merged.apk")
        val compactRes = ApkSplitMerger.mergeSplitsToApk(
            bloatAnalysis.splits,
            compactOut.absolutePath,
            workTemp.absolutePath,
            ksDir.absolutePath,
            true,
            ApkSignerEngine.SignScheme.V1_V2_V3,
            "default",
            6,
            true
        ) { _, _ -> }
        assertTrue(compactRes.message, compactRes.success)
        assertTrue(
            "Merged APK (${compactOut.length()}) should be far smaller than uncompressed base (${bigBaseApk.length()})",
            compactOut.length() < bigBaseApk.length() / 4
        )
        java.util.zip.ZipFile(compactOut).use { zf ->
            assertEquals(ZipEntry.STORED, zf.getEntry("resources.arsc").method)
            assertEquals(ZipEntry.DEFLATED, zf.getEntry("assets/big_font.ttf").method)
            assertEquals(ZipEntry.DEFLATED, zf.getEntry("lib/arm64-v8a/libbig.so").method)
        }
        assertTrue(bigStoredBase.exists())
    }

    @Test
    fun `safe compressor dex redivision clone and kill sig enforce atomic pipeline and limitations`() {
        val wsDir = tempFolder.newFolder("ws_root").absolutePath
        val inputApk = createSyntheticApkWithValidAxml(File(tempFolder.root, "func_input.apk"), includeJunk = true, includeRealDex = true)

        val compReport = ApkFunctionSuiteEngine.compressApkSafe(
            inputApk.absolutePath, wsDir, 9, true, ApkSignerEngine.SignScheme.V1_V2_V3, "default"
        )
        assertTrue(compReport.rootCause, compReport.success)
        assertTrue(compReport.targetPath.contains("Compressed"))
        assertTrue(compReport.fileExists && compReport.sigVerified)
        val compressedListing = ZipArchiveEngine.listArchiveEntries(compReport.targetPath)
        assertFalse(compressedListing.entries.any { it.name.endsWith(".kotlin_metadata") })
        assertTrue(compressedListing.entries.any { it.name == "AndroidManifest.xml" })
        assertTrue(compressedListing.entries.any { it.name == "classes.dex" })

        val cloneReport = ApkFunctionSuiteEngine.cloneApk(
            inputApk.absolutePath, "com.tkofficialdev.cloned", "ClonedApp", wsDir, ApkSignerEngine.SignScheme.V1_V2_V3, "tk_official"
        )
        assertTrue(cloneReport.rootCause, cloneReport.success)
        assertEquals("com.tkofficialdev.cloned", cloneReport.packageName)

        val redivReport = ApkFunctionSuiteEngine.dexRedivision(
            inputApk.absolutePath, 50000, wsDir, ApkSignerEngine.SignScheme.V2_V3, "default"
        )
        assertTrue(redivReport.rootCause, redivReport.success)
        assertTrue(redivReport.dexValid && redivReport.dexCount >= 1)

        // Kill sig MUST fail if disclaimer not accepted
        val blockedKill = ApkFunctionSuiteEngine.runKillSignatureVerificationTest(
            inputApk.absolutePath, false, "com.hook.Test", "libhook.so", "assets/hook.json", true,
            wsDir, ApkSignerEngine.SignScheme.V1_V2_V3, "default"
        )
        assertFalse(blockedKill.success)
        assertEquals(AtomicBuildPipeline.PipelineStage.ROLLED_BACK, blockedKill.stageReached)

        val allowedKill = ApkFunctionSuiteEngine.runKillSignatureVerificationTest(
            inputApk.absolutePath, true, "com.hook.Test", "libhook.so", "assets/hook.json", true,
            wsDir, ApkSignerEngine.SignScheme.V1_V2_V3, "default"
        )
        assertTrue(allowedKill.rootCause, allowedKill.success)
        assertNotNull(allowedKill.formatCopyableReport())
    }

    @Test
    fun `lan web server enforces session token path confinement and keystore blocking`() {
        val ws = tempFolder.newFolder("tk_ws")
        val siblingSecret = tempFolder.newFolder("tk_ws_secret")
        File(siblingSecret, "outside.txt").writeText("OUTSIDE_SECRET")
        File(ws, "apks").mkdirs()
        File(ws, "apks/demo.apk").writeText("APK_BYTES")
        File(ws, "keystore").mkdirs()
        File(ws, "keystore/default.pk8").writeText("PRIVATE_KEY_MATERIAL")
        File(ws, ".recycle").mkdirs()
        File(ws, ".recycle/trashed.txt").writeText("TRASH")

        val server = LanWebServerEngine()
        assertTrue(server.start(ws, 0, null))
        try {
            val port = server.localPort
            val token = server.sessionToken
            assertTrue(port > 0)
            assertTrue(token.length >= 32)

            // 1. Unauthenticated request blocked with 401
            val unauth = (URL("http://127.0.0.1:$port/").openConnection() as HttpURLConnection)
            assertEquals(401, unauth.responseCode)

            // 2. Keystore and .recycle blocked even with valid token (403)
            val ksConn = (URL("http://127.0.0.1:$port/keystore/default.pk8?token=$token").openConnection() as HttpURLConnection)
            assertEquals(403, ksConn.responseCode)
            val recycleConn = (URL("http://127.0.0.1:$port/.recycle/trashed.txt?token=$token").openConnection() as HttpURLConnection)
            assertEquals(403, recycleConn.responseCode)

            // 3. Sibling-prefix path traversal blocked (403)
            val travConn = (URL("http://127.0.0.1:$port/../tk_ws_secret/outside.txt?token=$token").openConnection() as HttpURLConnection)
            assertEquals(403, travConn.responseCode)

            // 4. Authenticated root listing returns 200, sets HttpOnly cookie, omits sensitive dirs
            val okConn = (URL("http://127.0.0.1:$port/?token=$token").openConnection() as HttpURLConnection)
            assertEquals(200, okConn.responseCode)
            val setCookie = okConn.getHeaderField("Set-Cookie") ?: ""
            assertTrue(setCookie.contains("tk_remote_session=$token"))
            assertTrue(setCookie.contains("HttpOnly"))
            val html = okConn.inputStream.bufferedReader().readText()
            assertTrue(html.contains("apks"))
            assertFalse(html.contains("keystore"))
            assertFalse(html.contains(".recycle"))

            // 5. Cookie-authenticated file download returns exact payload & nosniff header
            val dlConn = (URL("http://127.0.0.1:$port/apks/demo.apk").openConnection() as HttpURLConnection).apply {
                setRequestProperty("Cookie", "tk_remote_session=$token")
            }
            assertEquals(200, dlConn.responseCode)
            assertEquals("nosniff", dlConn.getHeaderField("X-Content-Type-Options"))
            assertEquals("APK_BYTES", dlConn.inputStream.bufferedReader().readText())
        } finally {
            server.stop()
        }
    }

    @Test
    fun `xml security utils rejects doctype and xxe payloads`() {
        val xxeXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <!DOCTYPE manifest [
              <!ENTITY xxe SYSTEM "file:///etc/passwd">
            ]>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="com.example.xxe">
                <application android:label="&xxe;" />
            </manifest>
        """.trimIndent()
        val res = AxmlEditorEngine.encodeXmlToBinaryAxml(xxeXml)
        assertFalse("DOCTYPE/XXE payload must be rejected", res.success)
    }

    @Test
    fun `workspace path guards reject traversal names and root deletion`() {
        val dir = tempFolder.newFolder("safe_ws")
        val targetFile = File(dir, "sample.txt").apply { writeText("hi") }

        assertFalse(WorkspaceStorageEngine.createDirectory(dir.absolutePath, "../escape").success)
        assertFalse(WorkspaceStorageEngine.createDirectory(dir.absolutePath, "a/b").success)
        assertFalse(WorkspaceStorageEngine.createEmptyFile(dir.absolutePath, "../evil.txt").success)
        assertFalse(WorkspaceStorageEngine.renameFile(targetFile.absolutePath, "../renamed.txt", false).success)
        assertFalse(
            WorkspaceStorageEngine.deleteFileOrMoveToRecycle(
                dir.absolutePath,
                dir.absolutePath,
                false,
                false
            ).success
        )
        val parentDir = tempFolder.newFolder("nest_parent")
        val childDir = File(parentDir, "nest_child").apply { mkdirs() }
        assertFalse(WorkspaceStorageEngine.copyFileOrDirectory(parentDir.absolutePath, childDir.absolutePath, false, false).success)
        assertFalse(WorkspaceStorageEngine.moveFileOrDirectory(parentDir.absolutePath, childDir.absolutePath, false, false).success)
        assertTrue(targetFile.exists())
    }

    private fun buildMinimalSyntheticArsc(strings: List<String>): ByteArray {
        val strData = ByteArrayOutputStream()
        val offsets = IntArray(strings.size)
        for (i in strings.indices) {
            offsets[i] = strData.size()
            val utf8 = strings[i].toByteArray(StandardCharsets.UTF_8)
            strData.write(strings[i].length)
            strData.write(utf8.size)
            strData.write(utf8)
            strData.write(0)
        }
        while (strData.size() % 4 != 0) strData.write(0)
        val payload = strData.toByteArray()
        val stringsStart = 28 + offsets.size * 4
        val poolSize = stringsStart + payload.size
        val totalSize = 12 + poolSize

        val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0x0002) // RES_TABLE_TYPE
        buf.putShort(12)
        buf.putInt(totalSize)
        buf.putInt(0) // packageCount

        buf.putShort(0x0001) // RES_STRING_POOL_TYPE
        buf.putShort(28)
        buf.putInt(poolSize)
        buf.putInt(strings.size)
        buf.putInt(0)
        buf.putInt(1 shl 8) // UTF-8
        buf.putInt(stringsStart)
        buf.putInt(0)
        offsets.forEach { buf.putInt(it) }
        buf.put(payload)
        return buf.array()
    }

    private fun createSyntheticApk(dest: File, withDex: Boolean): File {
        ZipOutputStream(FileOutputStream(dest)).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write("<manifest package=\"com.example.test\" />".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            if (withDex) {
                zos.putNextEntry(ZipEntry("classes.dex"))
                val dex = ByteArray(112)
                "dex\n035\u0000".toByteArray(StandardCharsets.US_ASCII).copyInto(dex, 0)
                ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN).apply {
                    putInt(32, 112)
                    putInt(36, 112)
                    putInt(40, 0x12345678)
                }
                zos.write(dex)
                zos.closeEntry()
            }
        }
        return dest
    }

    private fun createSyntheticSplitAbiApk(dest: File): File {
        ZipOutputStream(FileOutputStream(dest)).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write("<manifest package=\"com.example.test\" split=\"config.arm64_v8a\" />".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("lib/arm64-v8a/libnative.so"))
            zos.write(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
            zos.closeEntry()
        }
        return dest
    }

    private fun createSyntheticApkWithValidAxml(
        dest: File,
        includeJunk: Boolean = false,
        includeRealDex: Boolean = false
    ): File {
        val xml = """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="com.example.test"
                android:versionCode="10"
                android:versionName="1.0">
                <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="35" />
                <application android:label="TestApp" />
            </manifest>
        """.trimIndent()
        val axml = AxmlEditorEngine.encodeXmlToBinaryAxml(xml).axmlBytes
        return createSyntheticApkWithManifest(dest, axml, includeJunk, includeRealDex)
    }

    private fun createSyntheticApkWithManifest(
        dest: File,
        manifestBytes: ByteArray,
        includeJunk: Boolean = false,
        includeRealDex: Boolean = false
    ): File {
        val dexBytes: ByteArray = if (includeRealDex) {
            val smali = File(tempFolder.root, "Sample_${System.nanoTime()}.smali")
            smali.writeText(".class public Lcom/example/TestStub;\n.super Ljava/lang/Object;\n.method public static ping()I\n.registers 1\nconst/4 v0, 0x1\nreturn v0\n.end method\n")
            val outDex = File(tempFolder.root, "sample_${System.nanoTime()}.dex")
            val opts = SmaliOptions().apply { apiLevel = 28; outputDexFile = outDex.absolutePath; jobs = 1 }
            Smali.assemble(opts, listOf(smali.absolutePath))
            outDex.readBytes()
        } else {
            ByteArray(112).also { dex ->
                "dex\n035\u0000".toByteArray(StandardCharsets.US_ASCII).copyInto(dex, 0)
                ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN).apply {
                    putInt(32, 112); putInt(36, 112); putInt(40, 0x12345678)
                }
            }
        }
        ZipOutputStream(FileOutputStream(dest)).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write(manifestBytes)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("classes.dex"))
            zos.write(dexBytes)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("resources.arsc"))
            zos.write(buildMinimalSyntheticArsc(listOf("app_name", "ok")))
            zos.closeEntry()

            if (includeJunk) {
                zos.putNextEntry(ZipEntry("kotlin/internal/Unused.kotlin_metadata"))
                zos.write(ByteArray(2048) { 0x41 })
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("DebugProbesKt.bin"))
                zos.write(ByteArray(1024) { 0x42 })
                zos.closeEntry()
            }
        }
        return dest
    }

    @Test
    fun `testArchiveIntegrity validates healthy corrupted and missing archives`() {
        val missing = ZipArchiveEngine.testArchiveIntegrity(File(tempFolder.root, "nonexistent.zip").absolutePath)
        assertFalse(missing.valid)
        assertTrue(missing.summary.contains("not found", ignoreCase = true))

        val goodZip = File(tempFolder.root, "healthy.zip")
        ZipOutputStream(FileOutputStream(goodZip)).use { zos ->
            zos.putNextEntry(ZipEntry("alpha.txt"))
            zos.write("ApkSplit integrity payload 123".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("nested/beta.txt"))
            zos.write("বাংলা ইউনিকোড পরীক্ষা".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        val goodReport = ZipArchiveEngine.testArchiveIntegrity(goodZip.absolutePath)
        assertTrue(goodReport.valid)
        assertEquals(2, goodReport.checkedFiles)
        assertTrue(goodReport.corruptedEntries.isEmpty())

        // Corrupt a byte inside a STORED zip entry to deterministically verify CRC32 detection
        val storedZip = File(tempFolder.root, "corrupt.zip")
        val payload = "ApkSplit integrity payload 123".toByteArray(StandardCharsets.UTF_8)
        val crc = java.util.zip.CRC32().apply { update(payload) }.value
        ZipOutputStream(FileOutputStream(storedZip)).use { zos ->
            val e = ZipEntry("payload.txt").apply {
                method = ZipEntry.STORED
                size = payload.size.toLong()
                compressedSize = payload.size.toLong()
                this.crc = crc
            }
            zos.putNextEntry(e)
            zos.write(payload)
            zos.closeEntry()
        }
        val raw = storedZip.readBytes()
        val idx = raw.indices.first { i ->
            i + payload.size <= raw.size && payload.indices.all { raw[i + it] == payload[it] }
        }
        raw[idx] = 'X'.code.toByte()
        storedZip.writeBytes(raw)
        val badReport = ZipArchiveEngine.testArchiveIntegrity(storedZip.absolutePath)
        assertFalse(badReport.valid)
        assertTrue(badReport.corruptedEntries.any { it.contains("CRC mismatch") })
    }

    @Test
    fun `renameEntryOrFolder renames real zip entry and preserves content`() {
        val zipFile = File(tempFolder.root, "rename_test.zip")
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            zos.putNextEntry(ZipEntry("dir/old_name.txt"))
            zos.write("hello rename".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        val res = ZipArchiveEngine.renameEntryOrFolder(
            zipFile.absolutePath,
            "dir/old_name.txt",
            "new_name.txt",
            false,
            false
        )
        assertTrue(res.success)
        val entries = ZipArchiveEngine.listArchiveEntries(zipFile.absolutePath)
        assertTrue(entries.valid)
        assertFalse(entries.entries.any { it.name == "dir/old_name.txt" })
        assertTrue(entries.entries.any { it.name == "dir/new_name.txt" })
    }
}
