package com.swonal.kiosk.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.view.View
import android.view.ViewGroup
import androidx.core.view.doOnPreDraw

/**
 * Keep one non-interactive, viewport-sized frame over an in-place page replacement.
 * A new window can use the actual window underneath instead. No outgoing player,
 * observer or touch handler stays alive for the animation.
 */
internal class PageCrossfade(private val viewport: ViewGroup) {
    private var frame: BitmapDrawable? = null
    private var blend: ValueAnimator? = null
    private var generation = 0
    private var pending: ConsoleMotion? = null
    val waiting get() = pending != null

    fun begin(motion: ConsoleMotion) {
        if (waiting) return
        clear()
        pending = motion
        if (viewport.width <= 0 || viewport.height <= 0) return
        // Bound the allocation on high-density devices. Keep the original text resolution on Tonal.
        val scale = minOf(1f, 1080f / viewport.width, 1920f / viewport.height)
        val image = try {
            Bitmap.createBitmap((viewport.width * scale).toInt().coerceAtLeast(1),
                (viewport.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
                viewport.draw(Canvas(it).apply { scale(scale, scale) })
            }
        } catch (_: IllegalArgumentException) {
            // A hardware-only drawable cannot be copied to a software canvas.
            return
        } catch (_: OutOfMemoryError) {
            // A transition is optional on a memory-constrained trainer.
            return
        }
        frame = BitmapDrawable(viewport.resources, image).apply {
            setBounds(0, 0, viewport.width, viewport.height)
            viewport.overlay.add(this)
        }
    }

    fun overPreviousWindow(motion: ConsoleMotion) {
        clear()
        pending = motion
        viewport.alpha = 0f
    }

    fun ready(incoming: View, allowed: () -> Boolean) {
        val motion = pending ?: return
        val ticket = ++generation
        viewport.doOnPreDraw {
            if (ticket != generation) return@doOnPreDraw
            pending = null
            if (!allowed() || !ConsoleMotion.enabled(viewport)) {
                clear()
                return@doOnPreDraw
            }
            val previous = frame
            if (previous == null) {
                motion.enter(viewport)
                return@doOnPreDraw
            }
            // The new surface is opaque underneath. Fading only the old surface gives
            // complementary weights, without a dip to black at the midpoint.
            val distance = if (incoming === viewport) 0f else motion.x
            incoming.translationX = distance
            blend = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = motion.millis
                interpolator = ConsoleMotion.standard
                addUpdateListener {
                    val remaining = 1f - it.animatedFraction
                    previous.alpha = (255 * remaining).toInt()
                    incoming.translationX = distance * remaining
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        incoming.translationX = 0f
                        viewport.overlay.remove(previous)
                        if (frame === previous) frame = null
                        blend = null
                    }
                })
                start()
            }
        }
        viewport.invalidate()
    }

    fun clear() {
        generation++
        pending = null
        blend?.cancel()
        frame?.let { viewport.overlay.remove(it) }
        frame = null
        viewport.animate().cancel()
        viewport.alpha = 1f
        viewport.translationX = 0f
    }
}
