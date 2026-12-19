package com.example

import com.example.security.ProfileIdentityGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class ProfileIdentityAndSafetyTest {

    @Test
    fun plannerCreditAndOtherAppLinksAreCorrect() {
        assertEquals("Developer From Bangladesh", ProfileIdentityGuard.LOCKED_DEV_ORIGIN)
        assertEquals("Md Mehedi Hasan", ProfileIdentityGuard.PLANNER_NAME)
        assertEquals("https://t.me/Mahedi_lm10", ProfileIdentityGuard.PLANNER_TELEGRAM_URL)
        assertEquals(2, ProfileIdentityGuard.OTHER_APPS.size)
        assertEquals("1/ Ai Universe", ProfileIdentityGuard.OTHER_APPS[0].title)
        assertEquals("https://t.me/Aicors/52", ProfileIdentityGuard.OTHER_APPS[0].url)
        assertEquals("2/ VD Player", ProfileIdentityGuard.OTHER_APPS[1].title)
        assertEquals("https://t.me/Aicors/63", ProfileIdentityGuard.OTHER_APPS[1].url)
    }

    @Test
    fun rawLogoMatchesLockedSha256() {
        val rawLogo = listOf(
            File("src/main/res/raw/tk_official_logo.png"),
            File("app/src/main/res/raw/tk_official_logo.png")
        ).firstOrNull { it.exists() }
        assertTrue("res/raw/tk_official_logo.png must exist", rawLogo != null)
        val md = MessageDigest.getInstance("SHA-256")
        md.update(rawLogo!!.readBytes())
        val hex = md.digest().joinToString("") { "%02x".format(it) }
        assertEquals("5333c3e95caf8fd5edfff3012431e5ece2cd4b7f7e7b61b934a81fb6e6d7d036", hex)
    }

    @Test
    fun manifestExcludesPlayProtectBlockTriggers() {
        val manifest = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() }
        assertTrue("AndroidManifest.xml must exist", manifest != null)
        val xml = manifest!!.readText()
        assertFalse("Must not declare BIND_ACCESSIBILITY_SERVICE", xml.contains("BIND_ACCESSIBILITY_SERVICE"))
        assertFalse("Must not declare AccessibilityService", xml.contains("AccessibilityService"))
        assertFalse("Must not declare SYSTEM_ALERT_WINDOW", xml.contains("SYSTEM_ALERT_WINDOW"))
        assertTrue("Cleartext traffic must be disabled", xml.contains("""android:usesCleartextTraffic="false""""))
        assertTrue("Backup must be disabled", xml.contains("""android:allowBackup="false""""))
    }
}
