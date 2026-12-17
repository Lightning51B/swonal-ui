package com.swonal.kiosk.db

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ProgramImportTest {
    @Test
    fun onlyReferencedMovementsAndWorkoutsAreAddedOnce() = runBlocking {
        val root = Files.createTempDirectory("program-import").toFile()
        val db = SwonalDatabase(File(root, "personal.db").path)
        try {
            db.programLibrary.definitions = ExerciseCatalog.parse(File("../../catalog/exercises.json").readText())
            val file = File(root, "upload.db")
            BundledSQLiteDriver().open(file.path).use { c ->
                ProgramImport.rules.schema.forEach { c.execSQL(it) }
                c.execSQL("PRAGMA user_version=3")
                File("../../catalog/program-import-test.sql").readLines().forEach { c.execSQL(it) }
            }
            suspend fun install() = file.inputStream().use { db.importPrograms(it, file.length()) { true } }
            file.inputStream().use { input ->
                assertTrue(runCatching { db.importPrograms(input, file.length(), unlocked = { false }) { true } }.isFailure)
            }
            assertTrue(db.listExercises().isEmpty())
            assertTrue(db.programLibrary.list().isEmpty())
            suspend fun zipInstall(vararg names: String): CatalogResult {
                val archive = File(root, "package.zip")
                ZipOutputStream(archive.outputStream()).use { zip ->
                    for (name in names) {
                        zip.putNextEntry(ZipEntry(name))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
                return archive.inputStream().use { db.importPrograms(it, archive.length()) { true } }
            }
            assertTrue(runCatching { zipInstall("../unsafe.db") }.isFailure)
            assertTrue(runCatching { zipInstall("one.db", "two.db") }.isFailure)
            assertTrue(db.listExercises().isEmpty())
            assertEquals(CatalogResult(1, 1, 1), zipInstall("program-library.db"))
            assertEquals("bench-press", db.listExercises().single().catalogKey)
            val user = db.createUser("Test")
            val template = db.standaloneWorkout(user.id, "w")
            assertEquals(8, template.blocks.single().items.single().targetReps)
            assertTrue(db.listPrograms(user.id).isEmpty())
            assertEquals(template.id, db.standaloneWorkout(user.id, "w").id)
            val plan = db.enrollLibraryProgram(user.id, "p")
            assertNotEquals(template.id, plan.nextActiveTemplateId())
            assertEquals(plan.nextActiveTemplateId(), db.standaloneWorkout(user.id, "w").id)
            db.withTx { it.execSQL("UPDATE exercises SET name='Edited'") }
            BundledSQLiteDriver().open(file.path).use { it.execSQL("UPDATE workouts SET title='Changed'") }
            assertEquals(CatalogResult(0, 0, 0), install())
            assertEquals("Edited", db.listExercises().single().name)
            assertEquals("Press day", db.programLibrary.workouts().single().title)
            BundledSQLiteDriver().open(file.path).use { it.execSQL("DROP VIEW set_details") }
            assertTrue(runCatching { install() }.isFailure)
            assertEquals("Test plan", db.programLibrary.list().single().name)
        } finally {
            db.close()
            root.deleteRecursively()
        }
    }
}
