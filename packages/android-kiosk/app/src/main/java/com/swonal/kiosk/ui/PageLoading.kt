package com.swonal.kiosk.ui

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.doOnPreDraw
import com.swonal.kiosk.theme.SwonalPalette
import com.swonal.kiosk.ui.views.LoadingIndicator

internal fun loadingDelayMs(visibleMs: Long) = (500L - visibleMs).coerceAtLeast(0L)

/** An opaque cover for browsing only. Safety controls live outside this container. */
internal class PageLoading(private val page: ViewGroup, private val palette: SwonalPalette) {
    val surface = FrameLayout(page.context).apply { addView(page, -1, -1) }
    private var cover: View? = null
    private var firstFrameAt = 0L
    private var reveal: Runnable? = null
    val waiting get() = cover != null

    fun begin(status: String) {
        if (waiting) return
        val ring = LoadingIndicator(page.context, palette, status).apply {
            setBackgroundColor(palette.bgCanvas)
            isClickable = true
        }
        cover = ring
        page.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        surface.addView(ring, -1, -1)
        // Count from first paint, not the tap. Slow reads consume the same interval.
        surface.doOnPreDraw {
            if (cover === ring) firstFrameAt = SystemClock.uptimeMillis()
        }
    }

    fun ready(valid: () -> Boolean) {
        val ring = cover ?: return
        reveal?.let { surface.removeCallbacks(it) }
        val task = object : Runnable {
            override fun run() {
                if (cover === ring && reveal === this && surface.isAttachedToWindow && valid()) clear()
            }
        }
        reveal = task
        surface.doOnPreDraw {
            if (cover === ring && reveal === task) {
                surface.postDelayed(task, loadingDelayMs(SystemClock.uptimeMillis() - firstFrameAt))
            }
        }
        surface.invalidate()
    }

    fun clear() {
        reveal?.let { surface.removeCallbacks(it) }
        reveal = null
        cover?.let { surface.removeView(it) }
        cover = null
        page.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
    }
}
