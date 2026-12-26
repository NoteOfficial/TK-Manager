package com.example.security

import android.content.Context
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Local App Security Lock backed by salted PBKDF2-HMAC-SHA256 hashing,
 * constant-time comparison, and progressive brute-force lockout backoff.
 */
object AppLockGuard {

    private const val PREF_NAME = "tk_app_lock_vault"
    private const val KEY_HASH = "pin_hash_v1"
    private const val KEY_FAILED = "failed_attempts"
    private const val KEY_LOCK_UNTIL = "lock_until_ms"

    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LEN_BITS = 256
    private const val SALT_LEN_BYTES = 16
    private const val MAX_ATTEMPTS_BEFORE_LOCK = 5

    data class VerifyResult(
        val unlocked: Boolean,
        val remainingLockSeconds: Int = 0,
        val message: String = ""
    )

    fun isPinEnabled(context: Context): Boolean {
        val stored = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HASH, "")
        return !stored.isNullOrBlank()
    }

    fun getRemainingLockSeconds(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        val lockUntil = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LOCK_UNTIL, 0L)
        val diff = lockUntil - nowMs
        return if (diff > 0L) ((diff + 999L) / 1000L).toInt() else 0
    }

    fun setPin(context: Context, pin: String): Boolean {
        if (pin.length < 4 || pin.length > 12) return false
        val encoded = hashPin(pin)
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HASH, encoded)
            .putInt(KEY_FAILED, 0)
            .putLong(KEY_LOCK_UNTIL, 0L)
            .apply()
        return true
    }

    fun clearPin(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_HASH)
            .putInt(KEY_FAILED, 0)
            .putLong(KEY_LOCK_UNTIL, 0L)
            .apply()
    }

    fun verifyPin(context: Context, pin: String, nowMs: Long = System.currentTimeMillis()): VerifyResult {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val remaining = getRemainingLockSeconds(context, nowMs)
        if (remaining > 0) {
            return VerifyResult(false, remaining, "Too many attempts. Try again in ${remaining}s.")
        }
        val stored = sp.getString(KEY_HASH, "") ?: ""
        if (stored.isBlank()) return VerifyResult(true, 0, "Unlocked")

        return if (verifyPinHash(pin, stored)) {
            sp.edit().putInt(KEY_FAILED, 0).putLong(KEY_LOCK_UNTIL, 0L).apply()
            VerifyResult(true, 0, "Unlocked")
        } else {
            val attempts = sp.getInt(KEY_FAILED, 0) + 1
            val lockSec = if (attempts >= MAX_ATTEMPTS_BEFORE_LOCK) {
                (30 * (attempts - MAX_ATTEMPTS_BEFORE_LOCK + 1)).coerceAtMost(300)
            } else 0
            sp.edit()
                .putInt(KEY_FAILED, attempts)
                .putLong(KEY_LOCK_UNTIL, if (lockSec > 0) nowMs + lockSec * 1000L else 0L)
                .apply()
            val msg = if (lockSec > 0) "Wrong PIN. Locked for ${lockSec}s."
            else "Wrong PIN (${MAX_ATTEMPTS_BEFORE_LOCK - attempts} attempt(s) left)."
            VerifyResult(false, lockSec, msg)
        }
    }

    @JvmStatic
    internal fun hashPin(pin: String, saltOverride: ByteArray? = null): String {
        val salt = saltOverride ?: ByteArray(SALT_LEN_BYTES).also { SecureRandom().nextBytes(it) }
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LEN_BITS)
        val hash = SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
        spec.clearPassword()
        return "$PBKDF2_ITERATIONS:${toHex(salt)}:${toHex(hash)}"
    }

    @JvmStatic
    internal fun verifyPinHash(pin: String, stored: String): Boolean {
        val parts = stored.split(':')
        if (parts.size != 3) return false
        val iterations = parts[0].toIntOrNull() ?: return false
        if (iterations < 10_000) return false
        return runCatching {
            val salt = fromHex(parts[1])
            val expected = fromHex(parts[2])
            val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, expected.size * 8)
            val actual = SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
            spec.clearPassword()
            SecureVaultCrypto.constantTimeEquals(expected, actual)
        }.getOrDefault(false)
    }

    private fun toHex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        val hex = "0123456789abcdef"
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            append(hex[v ushr 4])
            append(hex[v and 0x0F])
        }
    }

    private fun fromHex(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex length" }
        return ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
