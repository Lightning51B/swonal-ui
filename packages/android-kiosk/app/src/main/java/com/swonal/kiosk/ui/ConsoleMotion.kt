package com.swonal.kiosk.ui

import android.animation.ValueAnimator
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.animation.PathInterpolator

/** Presentation only. A transition never owns a navigation or hardware callback. */
internal enum class ConsoleMotion(val millis: Long, val x: Float = 0f, val y: Float = 0f, val scale: Float = 1f) {
    WAKE(350), PROFILE(250), FORWARD(240, x = 32f), BACK(220, x = -32f),
    TRAINING(200), MODE(180, scale = .96f), PRECISION(180, scale = .98f), QUICK(220, y = -32f);

    fun enter(view: View) {
        view.animate().cancel()
        val enabled = enabled(view)
        view.alpha = if (enabled) 0f else 1f
        view.translationX = if (enabled) x else 0f
        view.translationY = if (enabled) y else 0f
        view.scaleX = if (enabled) scale else 1f
        view.scaleY = view.scaleX
        if (enabled) view.animate().alpha(1f).translationX(0f).translationY(0f)
            .scaleX(1f).scaleY(1f).setInterpolator(standard).setDuration(millis).start()
    }

    companion object {
        private val standard by lazy { PathInterpolator(.2f, .75f, .25f, 1f) }
        private val exit by lazy { PathInterpolator(.4f, 0f, 1f, 1f) }

        private fun enabled(view: View) = if (Build.VERSION.SDK_INT >= 26) ValueAnimator.areAnimatorsEnabled()
            else Settings.Global.getFloat(view.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

        fun press(view: View, down: Boolean) {
            val opacity = if (down) .84f else 1f
            if (enabled(view)) view.animate().alpha(opacity).setDuration(90)
                .setInterpolator(if (down) exit else standard).start()
            else view.alpha = opacity
        }
    }
}
