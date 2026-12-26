package com.swonal.kiosk.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.os.SystemClock
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import androidx.lifecycle.LifecycleCoroutineScope
import coil.dispose
import coil.load
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** The nine shipped diagrams share a 240 x 180 viewBox and a linear out-and-back motion.
 * Keep the artwork and labels in Coil. Draw only the animated cables and grips ourselves,
 * since the Android SVG decoder ignores SMIL. Never parse uploaded or remote media here. */
internal data class CableMotion(val background: ByteArray, val grips: List<Grip>, val periodMs: Long) {
    data class Grip(val x: Float, val y: Float, val dx: Float, val dy: Float, val ink: String)

    fun fraction(ms: Long) = 1f - abs(1f - 2f * (ms % periodMs) / periodMs)

    companion object {
        private val cable = Regex("""<line [^>]*stroke-dasharray=[^>]*>.*?</line>""", RegexOption.DOT_MATCHES_ALL)
        private val circle = Regex("""<circle [^>]*>.*?</circle>""", RegexOption.DOT_MATCHES_ALL)
        private val motion = Regex("""attributeName="c([xy])" values="(\d+);(\d+);\2" dur="([\d.]+)s" """)
        fun parse(svg: String): CableMotion? {
            if (cable.findAll(svg).count() != 2) return null
            val periods = mutableSetOf<Long>()
            val grips = circle.findAll(svg).map { circleMatch ->
                val points = motion.findAll(circleMatch.value).associate {
                    val (axis, from, to, seconds) = it.destructured
                    periods.add((seconds.toDouble() * 1000).toLong())
                    axis to (from.toFloat() to to.toFloat() - from.toFloat())
                }
                val (x, dx) = points["x"] ?: return@map null
                val (y, dy) = points["y"] ?: return@map null
                Grip(x, y, dx, dy, circleMatch.value.substringAfter("fill=\"").substringBefore('"'))
            }.filterNotNull().toList()
            val period = periods.singleOrNull() ?: return null
            if (grips.size != 2 || period <= 0) return null
            return CableMotion(svg.replace(cable, "").replace(circle, "").toByteArray(), grips, period)
        }
    }
}

class FormDemoImage @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AppCompatImageView(context, attrs) {
    private var job: Job? = null
    private var motion: CableMotion? = null
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2.5f }
    private val dashes = DashPathEffect(floatArrayOf(4f, 3f), 0f)
    private var started = 0L
    private var pausedAt: Long? = null

    fun showDemo(url: String, scope: LifecycleCoroutineScope) {
        job?.cancel()
        dispose()
        setImageDrawable(null)
        motion = null
        pausedAt = null
        val asset = url.removePrefix("file:///android_asset/")
        if (asset == url || !asset.matches(Regex("media/[a-z-]+\\.svg"))) {
            load(url)
            return
        }
        job = scope.launch {
            val demo = withContext(Dispatchers.IO) {
                runCatching { context.assets.open(asset).bufferedReader().use { CableMotion.parse(it.readText()) } }.getOrNull()
            }
            if (demo == null) load(url)
            else load(demo.background) {
                listener(onSuccess = { _, _ ->
                    started = SystemClock.uptimeMillis()
                    motion = demo
                    invalidate()
                }, onError = { _, _ -> load(url) })
            }
        }
    }

    fun togglePlayback(): Boolean? {
        if (motion == null) return null
        val now = SystemClock.uptimeMillis()
        val paused = pausedAt
        if (paused == null) pausedAt = now else {
            started += now - paused
            pausedAt = null
        }
        invalidate()
        return pausedAt == null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val demo = motion ?: return
        val art = drawable ?: return
        val t = demo.fraction((pausedAt ?: SystemClock.uptimeMillis()) - started)
        val saved = canvas.save()
        canvas.translate(paddingLeft.toFloat(), paddingTop.toFloat())
        canvas.concat(imageMatrix)
        canvas.scale(art.bounds.width() / 240f, art.bounds.height() / 180f)
        for (grip in demo.grips) {
            val x = grip.x + t * grip.dx
            val y = grip.y + t * grip.dy
            pen.color = Color.parseColor(grip.ink)
            pen.pathEffect = dashes
            canvas.drawLine(grip.x, grip.y, x, y, pen)
            pen.pathEffect = null
            canvas.drawCircle(x, y, 7f, pen)
        }
        canvas.restoreToCount(saved)
        if (pausedAt == null && isShown) postInvalidateOnAnimation()
    }
}
