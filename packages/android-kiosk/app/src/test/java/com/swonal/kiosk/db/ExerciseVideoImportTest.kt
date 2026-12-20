package com.swonal.kiosk.db

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ExerciseVideoImportTest {
    @TempDir lateinit var temp: File

    private fun pack(vararg clips: Pair<String, Int>): File = File(temp, "pack.zip").also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((path, marker) in clips) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(byteArrayOf(0, 0, 0, 32) + "ftypisom".toByteArray() + ByteArray(32) { marker.toByte() })
                zip.closeEntry()
            }
        }
    }

    @Test fun `pack imports by stable key and preserves custom media`() = runBlocking {
        val catalog = ExerciseCatalogTest.builtIn()
        val entry = catalog.entries.first { it.key == "barbell-bicep-curl" }
        val custom = catalog.entries.first { it.key != entry.key }
        val mediaDir = File(temp, "media").apply { mkdir() }
        SwonalDatabase(File(temp, "test.db").path).use { db ->
            db.seedIfEmpty("{}", false, catalog)
            db.updateExercise(custom.id, mediaUrl = "/media/custom.mp4", updateMediaUrl = true)
            suspend fun install(marker: Int, overwrite: Boolean = false): ExerciseVideoImportResult {
                val archive = pack("animations/${entry.key}.mp4" to marker, "animations/${custom.key}.mp4" to marker,
                    "animations/unknown.mp4" to marker)
                return archive.inputStream().use { db.importExerciseVideos(it, archive.length(), mediaDir, catalog, { true }, overwrite) { true } }
            }
            assertEquals(ExerciseVideoImportResult(1, listOf(custom.key, "unknown")), install(1))
            val first = db.getExerciseById(entry.id)!!.mediaUrl!!
            assertTrue(File(mediaDir, first.substringAfterLast('/')).isFile)
            assertEquals("/media/custom.mp4", db.getExerciseById(custom.id)!!.mediaUrl)
            install(1)
            assertEquals(1, mediaDir.listFiles()!!.size)
            val original = File(mediaDir, first.substringAfterLast('/'))
            val bytes = original.readBytes()
            original.writeBytes(bytes.copyOf(12))
            assertEquals(ExerciseVideoImportResult(1, listOf(custom.key, "unknown")), install(1))
            assertTrue(original.readBytes().contentEquals(bytes))
            install(2)
            assertNotEquals(first, db.getExerciseById(entry.id)!!.mediaUrl)
            assertEquals(2, mediaDir.listFiles()!!.size)
            assertEquals(ExerciseVideoImportResult(2, listOf("unknown")), install(2, overwrite = true))
            val overwritten = db.getExerciseById(custom.id)!!.mediaUrl!!
            assertNotEquals("/media/custom.mp4", overwritten)
            assertTrue(File(mediaDir, overwritten.substringAfterLast('/')).isFile)
            assertEquals(3, mediaDir.listFiles()!!.size)
        }
    }

    @Test fun `invalid archive paths are rejected`() {
        val staging = File(temp, "staging").apply { mkdir() }
        assertThrows(IllegalArgumentException::class.java) {
            readVideoPack(pack("animations/../escape.mp4" to 1), staging)
        }
    }
}
