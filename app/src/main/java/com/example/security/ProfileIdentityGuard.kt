package com.example.security

import android.content.Context
import com.example.R
import java.security.MessageDigest

/**
 * Compile-time locked developer identity and runtime SHA-256 integrity verifier
 * for the bundled TK OFFICIAL profile logo asset.
 */
object ProfileIdentityGuard {
    // Locked stylized display name shown under the Profile logo
    const val LOCKED_PROFILE_DISPLAY_NAME: String = "＞━╬٨-ﮩﮩT♡ᴋ٨ـﮩﮩـ╬━＜"
    const val LOCKED_DEV_NAME: String = "Mr TK"
    const val LOCKED_DEV_ORIGIN: String = "Bangladeshi Developer"
    const val LOCKED_DEV_EMAIL: String = "tkofficial68@gmail.com"
    const val LOCKED_DEV_TELEGRAM_URL: String = "https://t.me/tkParsonalChatBot"

    // AntiSplit system & UI design planner credit
    const val PLANNER_NAME: String = "MD Mahadi islam"
    const val PLANNER_ORIGIN: String = "Bangladeshi"
    const val PLANNER_TELEGRAM_HANDLE: String = "@Mahedi_lm10"
    const val PLANNER_TELEGRAM_URL: String = "https://t.me/Mahedi_lm10"

    // Expected SHA-256 fingerprint of res/raw/tk_official_logo.png (untouched by aapt2 PNG crunching)
    private const val EXPECTED_LOGO_SHA256: String =
        "5333c3e95caf8fd5edfff3012431e5ece2cd4b7f7e7b61b934a81fb6e6d7d036"

    val OTHER_APPS: List<Pair<String, String>> = listOf(
        "1/ Ai Universe" to "AI tools & productivity suite",
        "2/ VD Player" to "High-performance video player"
    )

    /**
     * Checks whether the bundled logo bytes still match the locked SHA-256 hash.
     * Uses res/raw/ so aapt2 PNG optimization cannot alter the byte stream.
     */
    fun verifyLogoIntegrity(context: Context): Boolean {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            context.resources.openRawResource(R.raw.tk_official_logo).use { input ->
                val buf = ByteArray(8192)
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    md.update(buf, 0, read)
                }
            }
            val actual = md.digest().joinToString("") { "%02x".format(it) }
            actual.equals(EXPECTED_LOGO_SHA256, ignoreCase = true)
        } catch (_: Throwable) {
            false
        }
    }
}
