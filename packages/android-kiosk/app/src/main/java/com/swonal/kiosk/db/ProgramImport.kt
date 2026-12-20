package com.swonal.kiosk.db

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.swonal.kiosk.model.SwonalJson
import com.swonal.kiosk.util.CryptoCompat
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
internal data class ProgramImport(
    val demoUpgrades: Map<String, DemoUpgrade>,
    val programKeys: Set<String>, val schema: List<String>, val merge: List<String>,
    val validate: String, val keys: String, val workouts: String, val animationKeys: String
) {
    companion object {
        const val MAX_BYTES = 128L * 1024 * 1024
        val rules by lazy {
            val stream = checkNotNull(ProgramImport::class.java.getResourceAsStream("/program-import.json"))
            SwonalJson.decodeFromString<ProgramImport>(stream.bufferedReader().use { it.readText() })
        }
    }
}

@Serializable
internal data class CatalogResult(val programs: Int, val workouts: Int, val movementsAdded: Int)

private fun SQLiteConnection.validatePackage() {
    execSQL("PRAGMA trusted_schema=OFF")
    execSQL("PRAGMA query_only=ON")
    fun scalar(sql: String) = prepare(sql).useStmt { if (it.step()) it.getText(0) else null }
    require(scalar("PRAGMA user_version") == "3")
    // Check every object before using any view supplied in an uploaded file.
    val ddl = prepare("SELECT sql FROM sqlite_master WHERE sql IS NOT NULL LIMIT 18").useStmt { s ->
        buildList { while (s.step()) add(s.getText(0)) }
    }
    require(ddl.sorted() == ProgramImport.rules.schema.sorted())
    require(scalar("PRAGMA quick_check(1)") == "ok" && scalar("PRAGMA foreign_key_check") == null)
    prepare(ProgramImport.rules.validate).useStmt { s ->
        require(s.step() && s.getInt(0) in 1..5000 && s.getInt(1) in 1..50000)
    }
}

internal suspend fun SwonalDatabase.addProgramMovements(entries: List<CatalogExercise>, dirty: Boolean, animation: (String, String?) -> String? = { _, _ -> null }, validateKeys: Boolean = false, afterCommit: () -> Unit = {}, publish: () -> Unit = {}): Int {
    if (entries.isEmpty()) {
        publish()
        afterCommit()
        return 0
    }
    return withTx(afterCommit = { afterCommit() }) { c ->
        val result = reconcileExerciseCatalogUnlocked(c, BuiltInExerciseCatalog(entries), dirty, insertOnly = true, animation = animation)
        require(result.errors.isEmpty())
        if (validateKeys) {
            c.prepare("SELECT 1 FROM exercises WHERE catalog_key = ? LIMIT 1").useStmt { stmt ->
                for (entry in entries) {
                    stmt.bindText(1, entry.key)
                    // A keyed soft deletion must remain authoritative. A name collision without a key is not resolvable.
                    require(stmt.step()) { "Unresolved movement: ${entry.name}" }
                    stmt.reset()
                }
            }
        }
        publish()
        result.inserted
    }
}

// Only generated destinations are used. All staged files disappear on rejection.
internal val animationKey = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
internal const val MAX_ANIMATIONS = 256
internal const val MAX_CLIP = 4L * 1024 * 1024

private fun unpackCatalog(archive: File, output: File, clips: MutableMap<String, File>) {
    ZipFile(archive).use { zip ->
        require(zip.size() in 1..(MAX_ANIMATIONS + 1))
        var database = false
        var total = 0L
        for (entry in zip.entries()) {
            val key = entry.name.removePrefix("animations/").removeSuffix(".mp4")
            val target = if (entry.name.matches(Regex("""[^/\\]+\.(db|sqlite|sqlite3)""", RegexOption.IGNORE_CASE))) {
                require(!database && entry.size in 512..ProgramImport.MAX_BYTES)
                database = true
                output
            } else {
                require(entry.name == "animations/$key.mp4" && key.length <= 128 && animationKey.matches(key))
                require(key !in clips && entry.size in 32..MAX_CLIP)
                File.createTempFile("clip-", ".tmp", output.parentFile).also { clips[key] = it }
            }
            total += entry.size
            require(total <= ProgramImport.MAX_BYTES)
            val crc = CRC32()
            var written = 0L
            zip.getInputStream(entry).use { input ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        written += count
                        require(written <= entry.size)
                        crc.update(buffer, 0, count)
                        out.write(buffer, 0, count)
                    }
                }
            }
            require(written == entry.size && crc.value == entry.crc)
            if (target != output) {
                val header = java.io.DataInputStream(target.inputStream()).use { it.readInt(); it.readInt() }
                require(header == 0x66747970) // MP4 ftyp
            }
        }
        require(database)
    }
}

@Serializable
internal data class DemoUpgrade(val legacy: String, val approved: String) {
    fun matches(key: String, url: String, dir: File, clip: File): Boolean {
        if (url != "/media/swonal-form-20261213/$key.mp4") return false
        val old = File(dir, "swonal-form-20261213/$key.mp4")
        val destination = File(dir, "program-$key.mp4")
        fun matchesFile(file: File, expected: String) = file.isFile && file.length() in 32..MAX_CLIP &&
            CryptoCompat.sha256Hex(file.readBytes()) == expected
        return matchesFile(old, legacy) && matchesFile(clip, approved) &&
            (!destination.exists() || matchesFile(destination, approved))
    }
}

internal fun SQLiteConnection.animationKeys() = prepare(ProgramImport.rules.animationKeys).useStmt { s ->
    buildSet { while (s.step()) add(s.getText(0)) }
}

internal suspend fun SwonalDatabase.importPrograms(
    input: InputStream, size: Long, expectedSha256: String? = null, unlocked: () -> Boolean = { true }, authorized: suspend () -> Boolean
): CatalogResult = withContext(Dispatchers.IO) {
    require(size in 512..ProgramImport.MAX_BYTES)
    val target = requireNotNull(programLibrary.file)
    val upload = File.createTempFile("catalog-", ".db", target.parentFile)
    var extracted: File? = null
    var staged: File? = null
    val clips = mutableMapOf<String, File>()
    val created = mutableListOf<File>()
    var published = false
    var catalogReplaced = false
    var previousCatalog: File? = null
    try {
        val digest = expectedSha256?.let { java.security.MessageDigest.getInstance("SHA-256") }
        upload.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var left = size
            while (left > 0) {
                val n = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                require(n > 0)
                digest?.update(buffer, 0, n)
                out.write(buffer, 0, n)
                left -= n
            }
        }
        if (digest != null) require(digest.digest().joinToString("") { "%02x".format(it) } == expectedSha256)
        val zipped = upload.inputStream().use { it.read() == 0x50 && it.read() == 0x4b }
        val source = if (zipped) {
            File.createTempFile("unpacked-", ".db", target.parentFile).also {
                extracted = it
                unpackCatalog(upload, it, clips)
            }
        } else upload
        val driver = BundledSQLiteDriver()
        driver.open(source.path).use {
            it.validatePackage()
            if (clips.isNotEmpty()) require(it.animationKeys().containsAll(clips.keys))
        }
        val dest = File.createTempFile("merged-", ".db", target.parentFile)
        staged = dest
        if (target.exists()) target.copyTo(dest, overwrite = true)
        val counts = driver.open(dest.path).use { db ->
            db.execSQL("PRAGMA trusted_schema=OFF")
            if (!target.exists()) {
                ProgramImport.rules.schema.forEach { db.execSQL(it) }
                db.execSQL("PRAGMA user_version=3")
            }
            db.prepare("ATTACH DATABASE ? AS incoming").useStmt { it.bindText(1, source.path); it.step() }
            db.execSQL("BEGIN")
            ProgramImport.rules.merge.forEach { db.execSQL(it) }
            db.execSQL("COMMIT")
            db.execSQL("DETACH DATABASE incoming")
            db.validatePackage()
            db.prepare("SELECT (SELECT count(*) FROM new_programs), (SELECT count(*) FROM new_workouts)").useStmt {
                check(it.step())
                it.getInt(0) to it.getInt(1)
            }
        }
        val entries = ProgramLibrary(dest).movementEntries(programLibrary.definitions)
        require(authorized())
        // Roll back movement inserts if the kiosk locks or publication fails.
        fun installClip(key: String, protectedUrl: String?): String? {
            val clip = clips[key] ?: return null
            val dir = requireNotNull(programLibrary.mediaDir)
            if (protectedUrl != null &&
                ProgramImport.rules.demoUpgrades[key]?.matches(key, protectedUrl, dir, clip) != true
            ) return null
            dir.mkdirs()
            val file = File(dir, "program-$key.mp4")
            if (!file.exists()) {
                check(clip.renameTo(file))
                created.add(file)
            }
            return "/media/${file.name}"
        }
        // Keep the previous catalog until the movement transaction has committed. The commit
        // callback runs under the DB lock, including when the caller is cancelled after COMMIT.
        if (target.exists()) {
            previousCatalog = File.createTempFile("previous-catalog-", ".db", target.parentFile)
            target.copyTo(requireNotNull(previousCatalog), overwrite = true)
        }
        val added = addProgramMovements(entries, true, ::installClip, validateKeys = true, afterCommit = { published = true }) {
            require(unlocked())
            check(dest.renameTo(target))
            catalogReplaced = true
        }
        CatalogResult(counts.first, counts.second, added)
    } finally {
        if (!published) {
            if (catalogReplaced) {
                val previous = previousCatalog
                check(if (previous != null) previous.renameTo(target) else target.delete()) {
                    "Could not restore the previous catalog"
                }
            }
            created.forEach { it.delete() }
        }
        previousCatalog?.delete()
        clips.values.forEach { it.delete() }
        upload.delete()
        extracted?.delete()
        staged?.delete()
    }
}

// Reuse the exact next slot for progress credit. Other starts have a separate stable identity.
internal suspend fun SwonalDatabase.standaloneWorkout(userId: String, workoutId: String) = withContext(Dispatchers.IO) {
    val workout = programLibrary.workouts().first { it.id == workoutId }
    for (plan in listPrograms(userId)) {
        val next = plan.nextActiveTemplateId() ?: continue
        val libraryId = plan.state.libraryId ?: continue
        if (plan.completed in plan.state.overrides) continue
        if (programLibrary.days(libraryId).getOrNull(plan.completed)?.workoutId == workoutId) {
            return@withContext requireNotNull(getTemplateById(next)).also { require(it.userId == userId) }
        }
    }
    val id = UUID.nameUUIDFromBytes("swonal:workout:$userId:$workoutId".toByteArray()).toString()
    getTemplateById(id)?.let { return@withContext it.also { require(it.userId == userId) } }
    val exercises = listExercises()
    val blocks = libraryBlocks(programLibrary.sets(workout.id, exercises), exercises.associateBy { it.id })
    withTx { c ->
        liveTemplateUnlocked(c, id)?.let {
            require(it.userId == userId)
            return@withTx it
        }
        require(listUsersUnlocked(c).any { it.id == userId })
        requireKnownExercisesUnlocked(c, blocks)
        val now = System.currentTimeMillis()
        insertTemplateUnlocked(c, id, userId, workout.title.take(120), workout.programs.take(2000),
            SwonalJson.encodeToString(blocks), "[]", now, com.swonal.kiosk.util.IsoTime.formatUtc(now), archived = true)
        requireNotNull(liveTemplateUnlocked(c, id))
    }
}
