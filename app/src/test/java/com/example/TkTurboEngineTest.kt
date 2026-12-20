package com.example

import com.example.core.TkTurboEngine
import com.example.core.WorkspaceStorageEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Callable

class TkTurboEngineTest {

    @Test
    fun cpuAndIoPoolsReflectDeviceCores() {
        assertTrue(TkTurboEngine.getCpuCoreCount() >= 2)
        assertTrue(TkTurboEngine.getIoThreadCount() >= 2)
    }

    @Test
    fun directoryCacheReturnsSnapshotAndInvalidatesOnMutation() {
        val tempDir = java.nio.file.Files.createTempDirectory("tk_turbo_test_").toFile()
        try {
            val fileA = File(tempDir, "alpha.txt").apply { writeText("hello") }
            val subDir = File(tempDir, "sub").apply { mkdirs() }

            TkTurboEngine.invalidateDirectory(tempDir.absolutePath)
            assertNull(TkTurboEngine.getCachedDirectory(tempDir.absolutePath, true))

            val firstRead = TkTurboEngine.readDirectoryFast(tempDir.absolutePath, true, false)
            assertEquals(2, firstRead.size)
            assertEquals("sub", firstRead[0].name)
            assertTrue(firstRead[0].isDirectory)
            assertEquals("alpha.txt", firstRead[1].name)

            val cached = TkTurboEngine.getCachedDirectory(tempDir.absolutePath, true)
            assertNotNull(cached)
            assertEquals(2, cached!!.size)

            val res = WorkspaceStorageEngine.createEmptyFile(tempDir.absolutePath, "beta.txt")
            assertTrue(res.success)
            assertNull(TkTurboEngine.getCachedDirectory(tempDir.absolutePath, true))

            val afterCreate = TkTurboEngine.readDirectoryFast(tempDir.absolutePath, true, false)
            assertEquals(3, afterCreate.size)

            fileA.delete()
            subDir.delete()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun runParallelCpuPreservesOrder() {
        val tasks = (0 until 12).map { i ->
            Callable {
                i * i
            }
        }
        val results = TkTurboEngine.runParallelCpu(tasks)
        assertEquals((0 until 12).map { it * it }, results)
    }

    @Test
    fun ensureNoMediaFileCreatesHiddenMarker() {
        val tempDir = java.nio.file.Files.createTempDirectory("tk_nomedia_test_").toFile()
        try {
            val marker = File(tempDir, ".nomedia")
            assertTrue(!marker.exists())
            WorkspaceStorageEngine.ensureNoMediaFile(tempDir)
            assertTrue(marker.exists())
            assertTrue(marker.isFile)
            // Idempotent repeat call
            WorkspaceStorageEngine.ensureNoMediaFile(tempDir)
            assertTrue(marker.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}

