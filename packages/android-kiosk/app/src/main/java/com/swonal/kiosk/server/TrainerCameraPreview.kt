package com.swonal.kiosk.server

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import com.swonal.kiosk.util.Base64Compat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/** Latest in-memory image only, independent of the motor telemetry and command sockets. */
class TrainerCameraPreview {
    data class Metrics(val reps: String, val timing: String, val joint: String, val cue: String)

    data class Frame(
        val profileId: String,
        val image: Bitmap,
        val metrics: Metrics?,
        val receivedAt: Long
    )

    private val latest = MutableStateFlow<Frame?>(null)
    val frames = latest.asStateFlow()
    private val lastRequest = AtomicLong(-MIN_INTERVAL_MS)

    fun admit(now: Long = SystemClock.elapsedRealtime()): Boolean {
        val previous = lastRequest.get()
        return now - previous >= MIN_INTERVAL_MS && lastRequest.compareAndSet(previous, now)
    }

    fun decode(jpeg: String): Bitmap? {
        val bytes = runCatching { Base64Compat.decode(jpeg) }.getOrNull() ?: return null
        if (bytes.size < 4 || bytes[0] != 0xff.toByte() || bytes[1] != 0xd8.toByte()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..MAX_EDGE || bounds.outHeight !in 1..MAX_EDGE) return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    fun publish(frame: Frame) {
        latest.update { current ->
            if (current == null || frame.receivedAt > current.receivedAt) frame else current
        }
    }

    fun expire(frame: Frame?) {
        latest.compareAndSet(frame, null)
    }

    fun clear() {
        latest.value = null
    }

    companion object {
        const val FRESH_MS = 1_250L
        const val MAX_REQUEST_BYTES = 90_000L
        private const val MAX_EDGE = 480
        private const val MIN_INTERVAL_MS = 145L
    }
}
