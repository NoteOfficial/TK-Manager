package com.example.security

import android.content.Context
import com.example.R
import java.security.MessageDigest

data class LinkedAppItem(
    val title: String,
    val description: String,
    val url: String
)

/**
 * Locked brand identity and SHA-256 verification for the bundled TK OFFICIAL logo.
 */
object ProfileIdentityGuard {
    const val LOCKED_PROFILE_DISPLAY_NAME: String = "＞━╬٨-ﮩﮩT♡ᴋ٨ـﮩﮩـ╬━＜"
    const val LOCKED_DEV_NAME: String = "Mr TK"
    const val LOCKED_DEV_ORIGIN: String = "Developer From Bangladesh"
    const val LOCKED_DEV_EMAIL: String = "tkofficial68@gmail.com"
    const val LOCKED_DEV_TELEGRAM_URL: String = "https://t.me/tkParsonalChatBot"

    const val PLANNER_NAME: String = "Md Mehedi Hasan"
    const val PLANNER_ORIGIN: String = "Bangladesh"
    const val PLANNER_TELEGRAM_HANDLE: String = "@Mahedi_lm10"
    const val PLANNER_TELEGRAM_URL: String = "https://t.me/Mahedi_lm10"

    // SHA-256 fingerprint of res/raw/tk_official_logo.png
    private const val EXPECTED_LOGO_SHA256: String =
        "5333c3e95caf8fd5edfff3012431e5ece2cd4b7f7e7b61b934a81fb6e6d7d036"

    val OTHER_APPS: List<LinkedAppItem> = listOf(
        LinkedAppItem(
            title = "1/ Ai Universe",
            description = "Everyday smart utilities & tools",
            url = "https://t.me/Aicors/52"
        ),
        LinkedAppItem(
            title = "2/ VD Player",
            description = "Fast video player app",
            url = "https://t.me/Aicors/63"
        )
    )

    @Volatile
    private var cachedLogoVerified: Boolean? = null

    fun verifyLogoIntegrity(context: Context): Boolean {
        cachedLogoVerified?.let { return it }
        val result = try {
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
        cachedLogoVerified = result
        return result
    }
}
