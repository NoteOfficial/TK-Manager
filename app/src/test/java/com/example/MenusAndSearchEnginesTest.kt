package com.example

import com.example.core.FileSearchEngine
import com.example.core.TerminalSessionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class MenusAndSearchEnginesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `file search finds nested files by name and text content`() {
        val root = tempFolder.newFolder("search_root")
        val sub = File(root, "alpha/beta").apply { mkdirs() }
        val hiddenDir = File(root, ".hidden").apply { mkdirs() }

        File(sub, "MyConfig.json").writeText("""{"token":"TkSecretValue99"}""")
        File(root, "readme.txt").writeText("Welcome to ApkSplit dev")
        File(hiddenDir, "secret_file.txt").writeText("hidden content")

        // Recursive name search (case-insensitive)
        val byName = FileSearchEngine.search(
            root.absolutePath, "myconfig", true, false, false, false, 50, 10, null
        )
        assertFalse(byName.cancelled)
        assertEquals(1, byName.results.size)
        assertEquals("MyConfig.json", byName.results.first().name)
        assertEquals("alpha/beta/MyConfig.json", byName.results.first().relativePath)

        // Non-recursive should skip alpha/beta
        val shallow = FileSearchEngine.search(
            root.absolutePath, "myconfig", false, false, false, false, 50, 10, null
        )
        assertTrue(shallow.results.isEmpty())

        // Text content search
        val byContent = FileSearchEngine.search(
            root.absolutePath, "TkSecretValue99", true, true, false, false, 50, 10, null
        )
        assertEquals(1, byContent.results.size)
        assertTrue(byContent.results.first().matchHint.startsWith("Text:"))

        // Hidden file toggle respected
        val noHidden = FileSearchEngine.search(
            root.absolutePath, "secret_file", true, false, false, false, 50, 10, null
        )
        assertTrue(noHidden.results.isEmpty())

        val withHidden = FileSearchEngine.search(
            root.absolutePath, "secret_file", true, false, true, false, 50, 10, null
        )
        assertEquals(1, withHidden.results.size)

        // Cancellation stops immediately
        val cancelFlag = AtomicBoolean(true)
        val cancelled = FileSearchEngine.search(
            root.absolutePath, "readme", true, true, true, false, 50, 10, cancelFlag
        )
        assertTrue(cancelled.cancelled)
        assertTrue(cancelled.results.isEmpty())
    }

    @Test
    fun `terminal session persists cwd across cd and pwd commands`() {
        val home = tempFolder.newFolder("term_home")
        val sub = File(home, "sub_dir").apply { mkdirs() }

        val session = TerminalSessionEngine(home.absolutePath, home.absolutePath)
        assertEquals(home.canonicalPath, session.currentDir)

        val cdRes = session.execute("cd sub_dir", false, false)
        assertEquals(0, cdRes.exitCode)
        assertEquals(sub.canonicalPath, cdRes.cwd)
        assertEquals(sub.canonicalPath, session.currentDir)

        val pwdRes = session.execute("pwd", false, false)
        assertEquals(0, pwdRes.exitCode)
        assertEquals(sub.canonicalPath, pwdRes.output)

        val backRes = session.execute("cd -", false, false)
        assertEquals(0, backRes.exitCode)
        assertEquals(home.canonicalPath, session.currentDir)

        val badRes = session.execute("cd does_not_exist_xyz", false, false)
        assertEquals(1, badRes.exitCode)
        assertTrue(badRes.output.contains("no such file or directory"))
        assertEquals(home.canonicalPath, session.currentDir)
    }

    @Test
    fun `terminal session executes real shell command in current directory`() {
        val home = tempFolder.newFolder("term_exec")
        File(home, "marker_file.txt").writeText("ok")

        val session = TerminalSessionEngine(home.absolutePath, home.absolutePath)
        val lsRes = session.execute("ls", false, false)
        assertEquals(0, lsRes.exitCode)
        assertTrue(lsRes.output.contains("marker_file.txt"))
    }
}
