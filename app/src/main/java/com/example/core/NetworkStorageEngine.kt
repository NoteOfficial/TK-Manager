package com.example.core

import android.content.Context
import android.util.Base64
import com.example.security.SecureVaultCrypto
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import java.util.EnumSet
import org.w3c.dom.Element
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Properties
import java.util.UUID
import java.util.Vector
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Real Network Storage Engine supporting:
 * - WebDAV (HTTPS/HTTP PROPFIND, GET, PUT, MKCOL, DELETE with Basic Auth)
 * - FTP (RFC 959 over raw Socket + PASV data channel)
 * - SFTP + SSH Command Execution (via JSch)
 *
 * Passwords are never written to logs. Connection profiles are stored locally in private SharedPreferences.
 */
object NetworkStorageEngine {

    enum class Protocol(val label: String, val defaultPort: Int) {
        SFTP("SFTP / SSH", 22),
        SMB("SMB (NAS)", 445),
        WEBDAV("WebDAV", 443),
        FTP("FTP", 21)
    }

    data class ConnectionProfile(
        val id: String = UUID.randomUUID().toString(),
        val name: String,
        val protocol: Protocol,
        val host: String, // Hostname or full URL for WebDAV
        val port: Int = protocol.defaultPort,
        val username: String,
        val password: String,
        val remotePath: String = "/"
    )

    data class RemoteEntry(
        val name: String,
        val fullPath: String,
        val isDirectory: Boolean,
        val sizeBytes: Long
    )

    data class NetResult<T>(
        val success: Boolean,
        val data: T? = null,
        val message: String = ""
    )

    private const val PREF_NAME = "tk_network_profiles"
    private const val KEY_PROFILES = "profiles_v1"
    private const val PREF_KNOWN_HOSTS = "tk_ssh_known_hosts"

    @Volatile
    private var appContextRef: Context? = null

    fun bindAppContext(context: Context) {
        appContextRef = context.applicationContext
    }

    fun clearKnownHosts(context: Context): Int {
        val sp = context.getSharedPreferences(PREF_KNOWN_HOSTS, Context.MODE_PRIVATE)
        val count = sp.all.size
        sp.edit().clear().apply()
        return count
    }

    fun loadProfiles(context: Context): List<ConnectionProfile> {
        bindAppContext(context)
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROFILES, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 8) return@mapNotNull null
            runCatching {
                ConnectionProfile(
                    id = p[0],
                    name = decode(p[1]),
                    protocol = Protocol.valueOf(p[2]),
                    host = decode(p[3]),
                    port = p[4].toIntOrNull() ?: 22,
                    username = decode(p[5]),
                    password = SecureVaultCrypto.decryptCompat(p[6]),
                    remotePath = decode(p[7]).ifBlank { "/" }
                )
            }.getOrNull()
        }
    }

    fun saveProfiles(context: Context, profiles: List<ConnectionProfile>) {
        bindAppContext(context)
        val encoded = profiles.joinToString("\n") { p ->
            val encPass = runCatching { SecureVaultCrypto.encrypt(p.password) }.getOrElse { "" }
            listOf(
                p.id,
                encode(p.name),
                p.protocol.name,
                encode(p.host),
                p.port.toString(),
                encode(p.username),
                encPass,
                encode(p.remotePath)
            ).joinToString("\t")
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROFILES, encoded)
            .apply()
    }

    private fun encode(s: String): String =
        Base64.encodeToString(s.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)

    private fun decode(s: String): String =
        String(Base64.decode(s, Base64.NO_WRAP), StandardCharsets.UTF_8)

    fun listDirectory(profile: ConnectionProfile, path: String): NetResult<List<RemoteEntry>> = when (profile.protocol) {
        Protocol.SFTP -> sftpList(profile, path)
        Protocol.SMB -> smbList(profile, path)
        Protocol.WEBDAV -> webDavList(profile, path)
        Protocol.FTP -> ftpList(profile, path)
    }

    fun downloadFile(profile: ConnectionProfile, remotePath: String, localDest: File): NetResult<File> = when (profile.protocol) {
        Protocol.SFTP -> sftpDownload(profile, remotePath, localDest)
        Protocol.SMB -> smbDownload(profile, remotePath, localDest)
        Protocol.WEBDAV -> webDavDownload(profile, remotePath, localDest)
        Protocol.FTP -> ftpDownload(profile, remotePath, localDest)
    }

    fun uploadFile(profile: ConnectionProfile, localFile: File, remoteDir: String): NetResult<String> = when (profile.protocol) {
        Protocol.SFTP -> sftpUpload(profile, localFile, remoteDir)
        Protocol.SMB -> smbUpload(profile, localFile, remoteDir)
        Protocol.WEBDAV -> webDavUpload(profile, localFile, remoteDir)
        Protocol.FTP -> ftpUpload(profile, localFile, remoteDir)
    }

    fun deleteEntry(profile: ConnectionProfile, entry: RemoteEntry): NetResult<Unit> = when (profile.protocol) {
        Protocol.SFTP -> sftpDelete(profile, entry)
        Protocol.SMB -> smbDelete(profile, entry)
        Protocol.WEBDAV -> webDavDelete(profile, entry)
        Protocol.FTP -> ftpDelete(profile, entry)
    }

    fun execSshCommand(profile: ConnectionProfile, command: String): NetResult<String> {
        if (profile.protocol != Protocol.SFTP) {
            return NetResult(false, message = "SSH terminal execution requires an SFTP / SSH connection.")
        }
        return runCatching {
            val session = openSshSession(profile)
            try {
                val channel = session.openChannel("exec") as ChannelExec
                channel.setCommand(command)
                channel.inputStream = null
                val outStream = channel.inputStream
                val errStream = channel.errStream
                channel.connect(12_000)

                val outBuf = java.io.ByteArrayOutputStream()
                val errBuf = java.io.ByteArrayOutputStream()
                val tmpOut = ByteArray(8192)
                val tmpErr = ByteArray(8192)
                while (true) {
                    var readAny = false
                    while (outStream.available() > 0) {
                        val n = outStream.read(tmpOut, 0, tmpOut.size)
                        if (n <= 0) break
                        outBuf.write(tmpOut, 0, n)
                        readAny = true
                    }
                    while (errStream.available() > 0) {
                        val n = errStream.read(tmpErr, 0, tmpErr.size)
                        if (n <= 0) break
                        errBuf.write(tmpErr, 0, n)
                        readAny = true
                    }
                    if (channel.isClosed && outStream.available() == 0 && errStream.available() == 0) break
                    if (!readAny) Thread.sleep(20)
                }
                val out = outBuf.toString(StandardCharsets.UTF_8.name())
                val err = errBuf.toString(StandardCharsets.UTF_8.name())
                val exit = channel.exitStatus
                val combined = buildString {
                    if (out.isNotEmpty()) append(out)
                    if (err.isNotEmpty()) {
                        if (isNotEmpty()) append("\n")
                        append("[stderr] ").append(err)
                    }
                }.ifBlank { "(exit $exit)" }
                channel.disconnect()
                NetResult(exit == 0, data = combined, message = "Exit $exit")
            } finally {
                session.disconnect()
            }
        }.getOrElse { ex ->
            NetResult(false, message = "SSH error: ${ex.message ?: ex.javaClass.simpleName}")
        }
    }

    // -------------------------------------------------------------------------
    // SFTP / SSH (JSch)
    // -------------------------------------------------------------------------

    private fun openSshSession(profile: ConnectionProfile): Session {
        val jsch = JSch()
        val ctx = appContextRef
        val cleanHost = profile.host.trim()
        val hostPortKey = "$cleanHost:${profile.port}"
        if (ctx != null) {
            val sp = ctx.getSharedPreferences(PREF_KNOWN_HOSTS, Context.MODE_PRIVATE)
            jsch.hostKeyRepository = object : HostKeyRepository {
                override fun check(host: String, key: ByteArray): Int {
                    val fp = SecureVaultCrypto.sha256Base64(key)
                    val pinned = sp.getString(hostPortKey, null)
                    return when {
                        pinned == null -> HostKeyRepository.NOT_INCLUDED
                        SecureVaultCrypto.constantTimeEquals(pinned.toByteArray(), fp.toByteArray()) -> HostKeyRepository.OK
                        else -> HostKeyRepository.CHANGED
                    }
                }
                override fun add(hostkey: HostKey, ui: UserInfo?) {
                    val fp = SecureVaultCrypto.sha256Base64(Base64.decode(hostkey.key, Base64.DEFAULT))
                    sp.edit().putString(hostPortKey, fp).apply()
                }
                override fun remove(host: String, type: String?) {
                    sp.edit().remove(hostPortKey).apply()
                }
                override fun remove(host: String, type: String?, key: ByteArray?) {
                    sp.edit().remove(hostPortKey).apply()
                }
                override fun getKnownHostsRepositoryID(): String = PREF_KNOWN_HOSTS
                override fun getHostKey(): Array<HostKey> = emptyArray()
                override fun getHostKey(host: String, type: String?): Array<HostKey> = emptyArray()
            }
        }
        val session = jsch.getSession(profile.username.trim(), cleanHost, profile.port)
        session.setPassword(profile.password)
        val cfg = Properties()
        cfg["StrictHostKeyChecking"] = if (ctx != null) "yes" else "ask"
        session.setConfig(cfg)
        // TOFU: Automatically pin new server keys on first connect, reject changed keys (MITM protection)
        if (ctx != null) {
            session.userInfo = object : UserInfo {
                override fun getPassphrase(): String? = null
                override fun getPassword(): String = profile.password
                override fun promptPassword(message: String?): Boolean = true
                override fun promptPassphrase(message: String?): Boolean = false
                override fun promptYesNo(message: String?): Boolean {
                    val msg = message.orEmpty()
                    // Accept unknown host on first connect; reject explicit key-change warnings
                    return msg.contains("authenticity of host", ignoreCase = true) &&
                        !msg.contains("CHANGED", ignoreCase = true)
                }
                override fun showMessage(message: String?) {}
            }
        }
        session.timeout = 12_000
        session.connect(12_000)
        return session
    }

    private fun sftpList(profile: ConnectionProfile, path: String): NetResult<List<RemoteEntry>> = runCatching {
        val session = openSshSession(profile)
        try {
            val ch = session.openChannel("sftp") as ChannelSftp
            ch.connect(12_000)
            try {
                val target = path.ifBlank { "/" }
                @Suppress("UNCHECKED_CAST")
                val raw = ch.ls(target) as Vector<ChannelSftp.LsEntry>
                val items = raw
                    .filter { it.filename != "." && it.filename != ".." }
                    .map { e ->
                        val full = if (target.endsWith("/")) "$target${e.filename}" else "$target/${e.filename}"
                        RemoteEntry(e.filename, full, e.attrs.isDir, e.attrs.size.coerceAtLeast(0L))
                    }
                    .sortedWith(compareBy<RemoteEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
                NetResult(true, data = items)
            } finally {
                ch.disconnect()
            }
        } finally {
            session.disconnect()
        }
    }.getOrElse { NetResult(false, message = "SFTP list failed: ${it.message ?: it.javaClass.simpleName}") }

    private fun sftpDownload(profile: ConnectionProfile, remotePath: String, localDest: File): NetResult<File> = runCatching {
        localDest.parentFile?.mkdirs()
        val session = openSshSession(profile)
        try {
            val ch = session.openChannel("sftp") as ChannelSftp
            ch.connect(12_000)
            try {
                FileOutputStream(localDest).use { fos -> ch.get(remotePath, fos) }
                NetResult(true, data = localDest, message = "Downloaded ${localDest.name}")
            } finally {
                ch.disconnect()
            }
        } finally {
            session.disconnect()
        }
    }.getOrElse { NetResult(false, message = "SFTP download failed: ${it.message ?: it.javaClass.simpleName}") }

    private fun sftpUpload(profile: ConnectionProfile, localFile: File, remoteDir: String): NetResult<String> = runCatching {
        val session = openSshSession(profile)
        try {
            val ch = session.openChannel("sftp") as ChannelSftp
            ch.connect(12_000)
            try {
                val target = if (remoteDir.endsWith("/")) "$remoteDir${localFile.name}" else "$remoteDir/${localFile.name}"
                FileInputStream(localFile).use { fis -> ch.put(fis, target) }
                NetResult(true, data = target, message = "Uploaded ${localFile.name}")
            } finally {
                ch.disconnect()
            }
        } finally {
            session.disconnect()
        }
    }.getOrElse { NetResult(false, message = "SFTP upload failed: ${it.message ?: it.javaClass.simpleName}") }

    private fun sftpDelete(profile: ConnectionProfile, entry: RemoteEntry): NetResult<Unit> = runCatching {
        val session = openSshSession(profile)
        try {
            val ch = session.openChannel("sftp") as ChannelSftp
            ch.connect(12_000)
            try {
                if (entry.isDirectory) ch.rmdir(entry.fullPath) else ch.rm(entry.fullPath)
                NetResult(true, data = Unit, message = "Deleted ${entry.name}")
            } finally {
                ch.disconnect()
            }
        } finally {
            session.disconnect()
        }
    }.getOrElse { NetResult(false, message = "SFTP delete failed: ${it.message ?: it.javaClass.simpleName}") }

    // -------------------------------------------------------------------------
    // WebDAV (HTTPS/HTTP HttpURLConnection + Basic Auth + XML PROPFIND)
    // -------------------------------------------------------------------------

    internal fun buildWebDavUrl(profile: ConnectionProfile, path: String): URL {
        val base = profile.host.trim().trimEnd('/')
        if (base.startsWith("http://", ignoreCase = true)) {
            throw SecurityException("Insecure http:// WebDAV blocked. Use https:// for encrypted transfer.")
        }
        val root = if (base.startsWith("https://", ignoreCase = true)) base else "https://$base:${profile.port}"
        val rawPath = if (path.startsWith("/")) path else "/$path"
        val encodedPath = rawPath.split('/').joinToString("/") { seg ->
            if (seg.isEmpty()) "" else java.net.URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
        }
        return URL(root + encodedPath)
    }

    private fun applyBasicAuth(conn: HttpURLConnection, profile: ConnectionProfile) {
        if (profile.username.isNotEmpty() || profile.password.isNotEmpty()) {
            val token = Base64.encodeToString("${profile.username}:${profile.password}".toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
            conn.setRequestProperty("Authorization", "Basic $token")
        }
    }

    private fun webDavList(profile: ConnectionProfile, path: String): NetResult<List<RemoteEntry>> = runCatching {
        val targetUrl = buildWebDavUrl(profile, path)
        val conn = (targetUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "PROPFIND"
            setRequestProperty("Depth", "1")
            connectTimeout = 12_000
            readTimeout = 12_000
            applyBasicAuth(this, profile)
        }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader(StandardCharsets.UTF_8)?.readText().orEmpty()
        conn.disconnect()
        if (code !in 200..299) {
            return NetResult(false, message = "WebDAV HTTP $code: ${body.take(120)}")
        }
        val parsed = parseWebDavPropfindXml(body, path)
        NetResult(true, data = parsed)
    }.getOrElse { NetResult(false, message = "WebDAV list failed: ${it.message ?: it.javaClass.simpleName}") }

    internal fun parseWebDavPropfindXml(xml: String, currentPath: String): List<RemoteEntry> {
        val out = mutableListOf<RemoteEntry>()
        val normCurrent = currentPath.trimEnd('/').ifEmpty { "/" }
        val doc = XmlSecurityUtils.newSecureDocumentBuilderFactory()
            .newDocumentBuilder()
            .parse(ByteArrayInputStream(xml.toByteArray(StandardCharsets.UTF_8)))
        val responses = doc.getElementsByTagNameNS("*", "response")
        for (i in 0 until responses.length) {
            val el = responses.item(i) as? Element ?: continue
            val href = el.getElementsByTagNameNS("*", "href").item(0)?.textContent?.trim() ?: continue
            val decoded = runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)
            val normHref = decoded.trimEnd('/').ifEmpty { "/" }
            if (normHref == normCurrent) continue
            val isDir = el.getElementsByTagNameNS("*", "collection").length > 0 || decoded.endsWith("/")
            val sizeText = el.getElementsByTagNameNS("*", "getcontentlength").item(0)?.textContent?.trim()
            val name = normHref.substringAfterLast('/').ifEmpty { normHref }
            out.add(RemoteEntry(name, normHref, isDir, sizeText?.toLongOrNull() ?: 0L))
        }
        return out.sortedWith(compareBy<RemoteEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
    }

    private fun webDavDownload(profile: ConnectionProfile, remotePath: String, localDest: File): NetResult<File> = runCatching {
        localDest.parentFile?.mkdirs()
        val conn = (buildWebDavUrl(profile, remotePath).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 20_000
            applyBasicAuth(this, profile)
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            return NetResult(false, message = "WebDAV download HTTP $code")
        }
        conn.inputStream.use { inp -> FileOutputStream(localDest).use { out -> inp.copyTo(out, 65536) } }
        conn.disconnect()
        NetResult(true, data = localDest, message = "Downloaded ${localDest.name}")
    }.getOrElse { NetResult(false, message = "WebDAV download failed: ${it.message}") }

    private fun webDavUpload(profile: ConnectionProfile, localFile: File, remoteDir: String): NetResult<String> = runCatching {
        val target = if (remoteDir.endsWith("/")) "$remoteDir${localFile.name}" else "$remoteDir/${localFile.name}"
        val conn = (buildWebDavUrl(profile, target).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            doOutput = true
            connectTimeout = 12_000
            readTimeout = 20_000
            applyBasicAuth(this, profile)
        }
        conn.outputStream.use { out -> FileInputStream(localFile).use { inp -> inp.copyTo(out, 65536) } }
        val code = conn.responseCode
        conn.disconnect()
        if (code !in 200..299) NetResult(false, message = "WebDAV upload HTTP $code")
        else NetResult(true, data = target, message = "Uploaded ${localFile.name}")
    }.getOrElse { NetResult(false, message = "WebDAV upload failed: ${it.message}") }

    private fun webDavDelete(profile: ConnectionProfile, entry: RemoteEntry): NetResult<Unit> = runCatching {
        val conn = (buildWebDavUrl(profile, entry.fullPath).openConnection() as HttpURLConnection).apply {
            requestMethod = "DELETE"
            connectTimeout = 12_000
            applyBasicAuth(this, profile)
        }
        val code = conn.responseCode
        conn.disconnect()
        if (code !in 200..299) NetResult(false, message = "WebDAV delete HTTP $code")
        else NetResult(true, data = Unit, message = "Deleted ${entry.name}")
    }.getOrElse { NetResult(false, message = "WebDAV delete failed: ${it.message}") }

    // -------------------------------------------------------------------------
    // FTP (RFC 959 raw Socket + PASV)
    // -------------------------------------------------------------------------

    private fun ftpSession(
        profile: ConnectionProfile,
        block: (BufferedWriter, (String) -> Pair<String, Int>, (String) -> String, () -> String) -> Unit
    ) {
        val socket = Socket()
        socket.connect(InetSocketAddress(profile.host.trim(), profile.port), 12_000)
        socket.soTimeout = 15_000
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))
            fun readResp(): String {
                var line = reader.readLine() ?: return ""
                if (line.length >= 4 && line[3] == '-') {
                    val code = line.substring(0, 3)
                    while (true) {
                        val next = reader.readLine() ?: break
                        line = next
                        if (next.startsWith("$code ")) break
                    }
                }
                return line
            }
            fun cmd(c: String): String {
                writer.write("$c\r\n")
                writer.flush()
                return readResp()
            }
            readResp() // welcome banner
            val userResp = cmd("USER ${sanitizeFtpArg(profile.username.ifBlank { "anonymous" })}")
            if (userResp.startsWith("5") || userResp.startsWith("4")) {
                throw IllegalStateException("FTP user rejected: $userResp")
            }
            if (userResp.startsWith("3")) {
                val passResp = cmd("PASS ${sanitizeFtpArg(profile.password.ifBlank { "guest@" })}")
                if (passResp.startsWith("5") || passResp.startsWith("4")) {
                    throw IllegalStateException("FTP auth failed: $passResp")
                }
            }
            cmd("TYPE I")
            block(writer, { resp ->
                val pasvResp = cmd(resp)
                parsePasvEndpoint(pasvResp)
            }, ::cmd, ::readResp)
            runCatching { cmd("QUIT") }
        }
    }

    internal fun sanitizeFtpArg(raw: String): String {
        if (raw.contains('\r') || raw.contains('\n') || raw.contains('\u0000')) {
            throw SecurityException("Blocked invalid control characters in FTP argument.")
        }
        return raw
    }

    internal fun parsePasvEndpoint(resp: String): Pair<String, Int> {
        val start = resp.indexOf('(')
        val end = resp.indexOf(')')
        if (start < 0 || end <= start) throw IllegalStateException("FTP PASV failed: $resp")
        val nums = try {
            resp.substring(start + 1, end).split(',').map { it.trim().toInt() }
        } catch (ex: NumberFormatException) {
            throw IllegalStateException("Malformed PASV numbers: $resp", ex)
        }
        if (nums.size != 6 || nums.any { it !in 0..255 }) {
            throw IllegalStateException("Malformed PASV response: $resp")
        }
        return "${nums[0]}.${nums[1]}.${nums[2]}.${nums[3]}" to (nums[4] * 256 + nums[5])
    }

    internal fun parseFtpListLine(line: String, parentDir: String): RemoteEntry? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split(Regex("\\s+"), limit = 9)
        if (parts.size < 9) return null
        val name = parts[8]
        if (name == "." || name == "..") return null
        val isDir = parts[0].startsWith("d")
        val size = parts[4].toLongOrNull() ?: 0L
        val full = if (parentDir.endsWith("/")) "$parentDir$name" else "$parentDir/$name"
        return RemoteEntry(name, full, isDir, size)
    }

    private fun ftpList(profile: ConnectionProfile, path: String): NetResult<List<RemoteEntry>> = runCatching {
        val items = mutableListOf<RemoteEntry>()
        val target = sanitizeFtpArg(path.ifBlank { "/" })
        ftpSession(profile) { writer, pasv, cmd, readResp ->
            val cwdResp = cmd("CWD $target")
            if (cwdResp.startsWith("5") || cwdResp.startsWith("4")) {
                throw IllegalStateException("FTP CWD failed: $cwdResp")
            }
            val (ip, port) = pasv("PASV")
            val dataSock = Socket()
            dataSock.connect(InetSocketAddress(ip, port), 12_000)
            dataSock.soTimeout = 15_000
            writer.write("LIST\r\n")
            writer.flush()
            val listResp = readResp()
            if (listResp.startsWith("5") || listResp.startsWith("4")) {
                dataSock.close()
                throw IllegalStateException("FTP LIST failed: $listResp")
            }
            dataSock.use { ds ->
                ds.getInputStream().bufferedReader(StandardCharsets.UTF_8).forEachLine { ln ->
                    parseFtpListLine(ln, target)?.let { items.add(it) }
                }
            }
            runCatching { readResp() } // consume 226 Transfer complete (multiline-safe)
        }
        NetResult(true, data = items.sortedWith(compareBy<RemoteEntry> { !it.isDirectory }.thenBy { it.name.lowercase() }))
    }.getOrElse { NetResult(false, message = "FTP list failed: ${it.message ?: it.javaClass.simpleName}") }

    private fun ftpDownload(profile: ConnectionProfile, remotePath: String, localDest: File): NetResult<File> = runCatching {
        localDest.parentFile?.mkdirs()
        ftpSession(profile) { writer, pasv, _, readResp ->
            val (ip, port) = pasv("PASV")
            val dataSock = Socket()
            dataSock.connect(InetSocketAddress(ip, port), 12_000)
            dataSock.soTimeout = 20_000
            writer.write("RETR ${sanitizeFtpArg(remotePath)}\r\n")
            writer.flush()
            val retrResp = readResp()
            if (retrResp.startsWith("5") || retrResp.startsWith("4")) {
                dataSock.close()
                throw IllegalStateException("FTP RETR failed: $retrResp")
            }
            dataSock.use { ds ->
                BufferedInputStream(ds.getInputStream(), 65536).use { inp ->
                    FileOutputStream(localDest).use { out -> inp.copyTo(out, 65536) }
                }
            }
            runCatching { readResp() } // 226 Transfer complete
        }
        NetResult(true, data = localDest, message = "Downloaded ${localDest.name}")
    }.getOrElse { NetResult(false, message = "FTP download failed: ${it.message}") }

    private fun ftpUpload(profile: ConnectionProfile, localFile: File, remoteDir: String): NetResult<String> = runCatching {
        val target = sanitizeFtpArg(if (remoteDir.endsWith("/")) "$remoteDir${localFile.name}" else "$remoteDir/${localFile.name}")
        ftpSession(profile) { writer, pasv, _, readResp ->
            val (ip, port) = pasv("PASV")
            val dataSock = Socket()
            dataSock.connect(InetSocketAddress(ip, port), 12_000)
            dataSock.soTimeout = 20_000
            writer.write("STOR $target\r\n")
            writer.flush()
            val storResp = readResp()
            if (storResp.startsWith("5") || storResp.startsWith("4")) {
                dataSock.close()
                throw IllegalStateException("FTP STOR failed: $storResp")
            }
            dataSock.use { ds ->
                FileInputStream(localFile).use { inp ->
                    BufferedOutputStream(ds.getOutputStream(), 65536).use { out -> inp.copyTo(out, 65536) }
                }
            }
            runCatching { readResp() } // 226 Transfer complete
        }
        NetResult(true, data = target, message = "Uploaded ${localFile.name}")
    }.getOrElse { NetResult(false, message = "FTP upload failed: ${it.message}") }

    private fun ftpDelete(profile: ConnectionProfile, entry: RemoteEntry): NetResult<Unit> = runCatching {
        ftpSession(profile) { _, _, cmd, _ ->
            val resp = cmd("${if (entry.isDirectory) "RMD" else "DELE"} ${sanitizeFtpArg(entry.fullPath)}")
            if (resp.startsWith("5") || resp.startsWith("4")) {
                throw IllegalStateException("FTP delete failed: $resp")
            }
        }
        NetResult(true, data = Unit, message = "Deleted ${entry.name}")
    }.getOrElse { NetResult(false, message = "FTP delete failed: ${it.message}") }

    // -------------------------------------------------------------------------
    // SMB2 / SMB3 (smbj) — host supports "server" or "server/share"
    // -------------------------------------------------------------------------

    private fun parseSmbHostAndShare(hostRaw: String): Pair<String, String> {
        val clean = hostRaw.trim().removePrefix("smb://").trimEnd('/')
        val slash = clean.indexOf('/')
        return if (slash > 0) clean.substring(0, slash) to clean.substring(slash + 1)
        else clean to "shared"
    }

    private fun <T> withSmbShare(profile: ConnectionProfile, block: (DiskShare) -> T): T {
        val (server, shareName) = parseSmbHostAndShare(profile.host)
        SMBClient().use { client ->
            client.connect(server, profile.port).use { conn ->
                val auth = AuthenticationContext(profile.username.trim(), profile.password.toCharArray(), "")
                conn.authenticate(auth).use { session ->
                    (session.connectShare(shareName) as DiskShare).use { share ->
                        return block(share)
                    }
                }
            }
        }
    }

    private fun smbList(profile: ConnectionProfile, path: String): NetResult<List<RemoteEntry>> = runCatching {
        val rel = path.trim('/').replace('/', '\\')
        val entries = withSmbShare(profile) { share ->
            share.list(rel)
                .filter { it.fileName != "." && it.fileName != ".." }
                .map { info ->
                    val isDir = (info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                    val nextPath = if (rel.isEmpty()) "/${info.fileName}" else "/${rel.replace('\\', '/')}/${info.fileName}"
                    RemoteEntry(info.fileName, nextPath, isDir, info.endOfFile.coerceAtLeast(0L))
                }
                .sortedWith(compareBy<RemoteEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
        }
        NetResult(true, data = entries)
    }.getOrElse { NetResult(false, message = "SMB list failed: ${it.message ?: it.javaClass.simpleName}") }

    private fun smbDownload(profile: ConnectionProfile, remotePath: String, localDest: File): NetResult<File> = runCatching {
        localDest.parentFile?.mkdirs()
        val rel = remotePath.trim('/').replace('/', '\\')
        withSmbShare(profile) { share ->
            share.openFile(
                rel,
                EnumSet.of(AccessMask.GENERIC_READ),
                null,
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null
            ).use { rf ->
                rf.inputStream.use { inp -> FileOutputStream(localDest).use { out -> inp.copyTo(out, 65536) } }
            }
        }
        NetResult(true, data = localDest, message = "Downloaded ${localDest.name}")
    }.getOrElse { NetResult(false, message = "SMB download failed: ${it.message}") }

    private fun smbUpload(profile: ConnectionProfile, localFile: File, remoteDir: String): NetResult<String> = runCatching {
        val cleanDir = remoteDir.trim('/').replace('/', '\\')
        val rel = if (cleanDir.isEmpty()) localFile.name else "$cleanDir\\${localFile.name}"
        withSmbShare(profile) { share ->
            share.openFile(
                rel,
                EnumSet.of(AccessMask.GENERIC_WRITE),
                null,
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OVERWRITE_IF,
                null
            ).use { rf ->
                FileInputStream(localFile).use { inp -> rf.outputStream.use { out -> inp.copyTo(out, 65536) } }
            }
        }
        NetResult(true, data = "/${rel.replace('\\', '/')}", message = "Uploaded ${localFile.name}")
    }.getOrElse { NetResult(false, message = "SMB upload failed: ${it.message}") }

    private fun smbDelete(profile: ConnectionProfile, entry: RemoteEntry): NetResult<Unit> = runCatching {
        val rel = entry.fullPath.trim('/').replace('/', '\\')
        withSmbShare(profile) { share ->
            if (entry.isDirectory) share.rmdir(rel, true) else share.rm(rel)
        }
        NetResult(true, data = Unit, message = "Deleted ${entry.name}")
    }.getOrElse { NetResult(false, message = "SMB delete failed: ${it.message}") }
}
