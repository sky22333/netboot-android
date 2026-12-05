package com.sky22333.netboot.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CancellationException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DriverFilesTest {
    @TempDir lateinit var temporary: File

    private fun directory(): File = Files.createTempDirectory(temporary.toPath(), "files-").toFile()

    @Test fun arbitraryFilesArePreservedAndHashDoesNotDependOnOrder() {
        val entries = arrayOf("Storage/driver.inf" to "[Version]", "setup.exe" to "installer", "notes/readme.txt" to "offline")
        fun extract(order: Array<Pair<String, String>>): String {
            val root = directory()
            val progress = mutableListOf<Long>()
            val files = DriverFiles(root, {}, progress::add)
            order.forEach { (path, content) -> files.add(path, content.byteInputStream()) }
            entries.forEach { (path, content) -> assertEquals(content, File(root, path).readText()) }
            assertEquals(entries.sumOf { it.second.length }.toLong(), progress.last())
            return files.finish()
        }
        assertEquals(extract(entries), extract(entries.reversedArray()))
    }

    @Test fun changedContentsOrRelativePathsInvalidateCache() {
        fun hash(path: String, content: String): String = DriverFiles(directory(), {}, {}).apply {
            add(path, content.byteInputStream())
        }.finish()
        assertNotEquals(hash("setup.exe", "a"), hash("setup.exe", "b"))
        assertNotEquals(hash("setup.exe", "a"), hash("nested/setup.exe", "a"))
    }

    @Test fun rejectsTraversalAndFatNameCollisions() {
        for (path in listOf("../outside.exe", "/outside.exe", "C:/outside.exe", "folder/../outside.exe", "setup.exe.", "setup.exe ")) {
            val files = DriverFiles(directory(), {}, {})
            assertEquals("drivers_invalid", assertThrows(IOException::class.java) { files.add(path, "x".byteInputStream()) }.message)
        }
        for (pair in listOf("a.exe" to "A.EXE", "setup.exe" to "setup.exe/child.sys", "folder/a.exe" to "folder")) {
            val files = DriverFiles(directory(), {}, {})
            files.add(pair.first, "x".byteInputStream())
            assertThrows(IOException::class.java) { files.add(pair.second, "y".byteInputStream()) }
        }
    }

    @Test fun emptyFolderIsNotPublished() {
        val files = DriverFiles(directory(), {}, {})
        assertEquals("empty_source", assertThrows(IOException::class.java, files::finish).message)
    }

    @Test fun cancellationInterruptsStreamingCopy() {
        var checks = 0
        val files = DriverFiles(directory(), { if (++checks == 3) throw CancellationException() }, {})
        assertThrows(CancellationException::class.java) { files.add("setup.exe", ByteArray(1024 * 1024).inputStream()) }
        assertTrue(files.bytes < 1024 * 1024)
    }
}
