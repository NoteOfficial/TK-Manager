package com.example.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * Real Shizuku Binder integration powered by dev.rikka.shizuku:api & provider (13.1.5).
 * Never executes privileged commands silently; all commands require explicit user action and granted Shizuku permission.
 */
object ShizukuEngine {

    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE_PERMISSION = 4201

    enum class Status(val title: String, val detail: String) {
        NOT_INSTALLED(
            "Shizuku Not Installed",
            "Install the official Shizuku app from Play Store or GitHub to access protected directories without root."
        ),
        STOPPED(
            "Shizuku Service Stopped",
            "Open Shizuku and start the service via Wireless Debugging (ADB) or Root."
        ),
        PRE_V11(
            "Outdated Shizuku",
            "Please update Shizuku to v11 or newer."
        ),
        NO_PERMISSION(
            "Permission Required",
            "Shizuku is running. Tap Request Permission to authorize ApkSplit dev."
        ),
        READY_SHELL(
            "Active — ADB Shell (UID 2000)",
            "Shizuku Binder is connected and authorized with ADB shell privileges."
        ),
        READY_ROOT(
            "Active — Root (UID 0)",
            "Shizuku Binder is connected and authorized with Root privileges."
        )
    }

    data class Snapshot(
        val status: Status,
        val isInstalled: Boolean,
        val binderAlive: Boolean,
        val apiVersion: Int,
        val uid: Int
    )

    data class ExecResult(
        val success: Boolean,
        val exitCode: Int,
        val output: String,
        val error: String = ""
    )

    fun isShizukuAppInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun openShizukuApp(context: Context): Boolean = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun getSnapshot(context: Context): Snapshot {
        val installed = isShizukuAppInstalled(context)
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) {
            return Snapshot(
                status = if (installed) Status.STOPPED else Status.NOT_INSTALLED,
                isInstalled = installed,
                binderAlive = false,
                apiVersion = -1,
                uid = -1
            )
        }
        val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
        if (preV11) {
            return Snapshot(Status.PRE_V11, installed, true, -1, -1)
        }
        val version = runCatching { Shizuku.getVersion() }.getOrDefault(-1)
        val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        val status = when {
            !granted -> Status.NO_PERMISSION
            uid == 0 -> Status.READY_ROOT
            else -> Status.READY_SHELL
        }
        return Snapshot(status, installed, true, version, uid)
    }

    fun requestPermission(requestCode: Int = REQUEST_CODE_PERMISSION): Boolean = runCatching {
        if (!Shizuku.pingBinder()) return false
        if (Shizuku.isPreV11()) return false
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
        Shizuku.requestPermission(requestCode)
        true
    }.getOrDefault(false)

    /**
     * Executes an explicit user-initiated shell command via Shizuku's remote process binder.
     */
    fun execShellCommand(command: String): ExecResult {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) return ExecResult(false, -1, "", "Shizuku service is not running.")
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) return ExecResult(false, -1, "", "Shizuku permission has not been granted.")

        return runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val proc = method.invoke(null, arrayOf("sh", "-c", command), null, null) as ShizukuRemoteProcess
            try {
                val errBuilder = StringBuilder()
                val errThread = Thread({
                    runCatching {
                        BufferedReader(InputStreamReader(proc.errorStream, StandardCharsets.UTF_8)).use { br ->
                            errBuilder.append(br.readText())
                        }
                    }
                }, "shizuku-stderr").apply { isDaemon = true; start() }
                val stdout = BufferedReader(InputStreamReader(proc.inputStream, StandardCharsets.UTF_8)).use { it.readText() }
                val exit = proc.waitFor()
                errThread.join(1500L)
                ExecResult(exit == 0, exit, stdout, errBuilder.toString())
            } finally {
                runCatching { proc.destroy() }
            }
        }.getOrElse { ex ->
            ExecResult(
                success = false,
                exitCode = -1,
                output = "",
                error = "Shizuku exec failed: ${ex.cause?.message ?: ex.message ?: ex.javaClass.simpleName}"
            )
        }
    }

    /**
     * Parses `ls -1p <dir>` lines cleanly into (name, isDirectory) pairs for protected directory inspection.
     */
    internal fun parseLsEntries(output: String): List<Pair<String, Boolean>> = output
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && it != "." && it != ".." }
        .map { line ->
            val isDir = line.endsWith("/")
            val clean = if (isDir) line.dropLast(1) else line
            clean to isDir
        }
        .sortedWith(compareBy<Pair<String, Boolean>> { !it.second }.thenBy { it.first.lowercase() })

    fun listProtectedDirectory(dirPath: String): Pair<List<Pair<String, Boolean>>, String?> {
        val escaped = "'" + dirPath.replace("'", "'\\''") + "'"
        val res = execShellCommand("ls -1p $escaped")
        return if (res.success || res.output.isNotBlank()) {
            parseLsEntries(res.output) to res.error.takeIf { it.isNotBlank() && !res.success }
        } else {
            emptyList<Pair<String, Boolean>>() to res.error.ifBlank { "Unable to list directory (exit ${res.exitCode})" }
        }
    }

    /**
     * Copies a protected file (e.g., inside Android/data) directly to a local destination via Shizuku binder stream.
     */
    fun pullProtectedFile(remotePath: String, destFile: java.io.File): ExecResult {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) return ExecResult(false, -1, "", "Shizuku service is not running.")
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) return ExecResult(false, -1, "", "Shizuku permission has not been granted.")

        destFile.parentFile?.mkdirs()
        val escaped = "'" + remotePath.replace("'", "'\\''") + "'"
        return runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val proc = method.invoke(null, arrayOf("sh", "-c", "cat $escaped"), null, null) as ShizukuRemoteProcess
            try {
                val errBuilder = StringBuilder()
                val errThread = Thread({
                    runCatching {
                        BufferedReader(InputStreamReader(proc.errorStream, StandardCharsets.UTF_8)).use { br ->
                            errBuilder.append(br.readText())
                        }
                    }
                }, "shizuku-pull-stderr").apply { isDaemon = true; start() }
                java.io.FileOutputStream(destFile).use { out ->
                    proc.inputStream.copyTo(out, 65536)
                }
                val exit = proc.waitFor()
                errThread.join(1500L)
                if (exit != 0) destFile.delete()
                ExecResult(exit == 0, exit, if (exit == 0) "Pulled ${destFile.name}" else "", errBuilder.toString())
            } finally {
                runCatching { proc.destroy() }
            }
        }.getOrElse { ex ->
            destFile.delete()
            ExecResult(false, -1, "", "Shizuku pull failed: ${ex.cause?.message ?: ex.message}")
        }
    }
}
