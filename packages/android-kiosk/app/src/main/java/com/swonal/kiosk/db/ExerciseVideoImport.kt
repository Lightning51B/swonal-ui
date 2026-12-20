package com.swonal.kiosk.db

import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

internal const val MAX_VIDEO_PACK_BYTES = 128L * 1024 * 1024
private const val MAX_CLIPS = 256
private const val MAX_CLIP_BYTES = 4L * 1024 * 1024
private val clipPath = Regex("animations/([a-z0-9]+(?:-[a-z0-9]+)*)\\.mp4")

@Serializable
internal data class ExerciseVideoImportResult(val imported: Int, val skipped: List<String>)

internal fun videoDestination(key: String, bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    return "form-demo-$key-$digest.mp4"
}

internal fun isVideoPackMedia(url: String?): Boolean =
    url?.matches(Regex("/media/form-demo-[a-z0-9]+(?:-[a-z0-9]+)*-[a-f0-9]{64}\\.mp4")) == true

internal fun canImportVideo(key: String, current: String?, stock: String?): Boolean =
    current.isNullOrBlank() || (stock != null && current == stock && stock.endsWith(".svg")) ||
        current == "/media/program-$key.mp4" ||
        current?.matches(Regex("/media/form-demo-${Regex.escape(key)}-[a-f0-9]{64}\\.mp4")) == true

/** Validate all entries before publishing media or changing exercise rows. */
internal fun readVideoPack(archive: File, staging: File): Map<String, File> = ZipFile(archive).use { zip ->
    require(zip.size() in 1..MAX_CLIPS) { "Choose a ZIP with 1–256 animations." }
    val clips = linkedMapOf<String, File>()
    var total = 0L
    for (entry in zip.entries()) {
        val key = clipPath.matchEntire(entry.name)?.groupValues?.get(1)
        require(key != null && key.length <= 128 && key !in clips && entry.size in 32..MAX_CLIP_BYTES) {
            "Invalid or duplicate animation entry."
        }
        total += entry.size
        require(total <= MAX_VIDEO_PACK_BYTES) { "Animations exceed 128 MiB." }
        val file = File(staging, "clip-${clips.size}")
        var written = 0L
        val crc = CRC32()
        zip.getInputStream(entry).use { input ->
            file.outputStream().use { out ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    written += count
                    require(written <= entry.size) { "Invalid animation size." }
                    crc.update(buffer, 0, count)
                    out.write(buffer, 0, count)
                }
            }
        }
        require(written == entry.size && crc.value == entry.crc) { "Corrupt animation." }
        DataInputStream(file.inputStream()).use {
            it.readInt()
            require(it.readInt() == 0x66747970) { "Expected MP4 animation." }
        }
        clips[key] = file
    }
    clips
}

internal suspend fun SwonalDatabase.importExerciseVideos(
    input: InputStream, size: Long, mediaDir: File, catalog: BuiltInExerciseCatalog?,
    unlocked: () -> Boolean, overwriteExistingMedia: Boolean = false,
    onCommitted: () -> Unit = {}, authorized: suspend () -> Boolean
): ExerciseVideoImportResult = withContext(Dispatchers.IO) {
    require(size in 1..MAX_VIDEO_PACK_BYTES)
    val staging = File.createTempFile("video-import-", ".tmp", mediaDir.parentFile).apply {
        check(delete() && mkdir())
    }
    val created = mutableListOf<File>()
    var committed = false
    try {
        val archive = File(staging, "pack.zip")
        archive.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var left = size
            while (left > 0) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                require(count > 0) { "Incomplete video pack." }
                out.write(buffer, 0, count)
                left -= count
            }
        }
        val clips = readVideoPack(archive, staging)
        val stock = catalog?.entries.orEmpty().associate { it.key to it.mediaUrl }
        require(authorized()) { "Authentication required." }
        val result = withTx(afterCommit = {
            committed = true
            onCommitted()
        }) { db ->
            require(unlocked()) { "Kiosk is locked." }
            val skipped = mutableListOf<String>()
            var imported = 0
            for ((key, clip) in clips) {
                val candidates = db.prepare("SELECT id, COALESCE(video_pack_media_url, media_url) FROM exercises WHERE catalog_key = ? AND deleted_at_ms IS NULL").useStmt { s ->
                    s.bindText(1, key)
                    buildList {
                        while (s.step()) add(s.getText(0) to if (s.isNull(1)) null else s.getText(1))
                    }
                }
                val match = candidates.singleOrNull()
                if (match == null || (!overwriteExistingMedia && !canImportVideo(key, match.second, stock[key]))) {
                    skipped.add(key)
                    continue
                }
                val dest = File(mediaDir, videoDestination(key, clip.readBytes()))
                if (!dest.exists()) {
                    check(clip.renameTo(dest))
                    created.add(dest)
                } else {
                    require(dest.isFile) { "Conflicting video file." }
                    if (!dest.readBytes().contentEquals(clip.readBytes())) {
                        // A digest filename identifies these exact validated bytes. Repair any
                        // truncated copy atomically without deleting an existing exercise's media.
                        check(clip.renameTo(dest))
                    }
                }
                val url = "/media/${dest.name}"
                if (match.second != url) {
                    // This local media file cannot be played on a peer until it imports its own copy.
                    // Leave the shared URL, timestamp and dirty flag untouched.
                    db.prepare("UPDATE exercises SET video_pack_media_url = ? WHERE id = ?").useStmt { s ->
                        s.bindText(1, url)
                        s.bindText(2, match.first)
                        s.step()
                    }
                }
                imported++
            }
            require(unlocked()) { "Kiosk is locked." }
            ExerciseVideoImportResult(imported, skipped)
        }
        result
    } finally {
        if (!committed) created.forEach { it.delete() }
        staging.deleteRecursively()
    }
}
