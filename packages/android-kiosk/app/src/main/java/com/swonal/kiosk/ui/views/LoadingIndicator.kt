package com.swonal.kiosk.ui.views

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette
import com.swonal.kiosk.ui.ConsoleMotion

/** Display pixels match the 1080 × 1920 console design. Only the arc rotates. */
internal class LoadingIndicator(
    context: Context, palette: SwonalPalette, status: String, inline: Boolean = false,
) : LinearLayout(context) {
    private val ring = object : View(context) {
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = if (inline) 3f else 7f
        }

        override fun onDraw(canvas: Canvas) {
            val inset = stroke.strokeWidth / 2f
            stroke.color = 0xFF202C3D.toInt()
            canvas.drawCircle(width / 2f, height / 2f, width / 2f - inset, stroke)
            stroke.color = palette.accentPrimary
            canvas.drawArc(inset, inset, width - inset, height - inset, -90f, 90f, false, stroke)
        }
    }
    private val spin = ObjectAnimator.ofFloat(ring, View.ROTATION, 0f, 360f).apply {
        duration = 1600
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
    }

    init {
        orientation = if (inline) HORIZONTAL else VERTICAL
        gravity = Gravity.CENTER
        val size = if (inline) 40 else 144
        addView(ring, size, size)
        addView(TextView(context).apply {
            text = status
            gravity = Gravity.CENTER
            typeface = SwonalFonts.sansBold(context)
            textSize = if (inline) 16f else 21f
            setTextColor(palette.textMuted)
            setPadding(if (inline) 16 else 0, if (inline) 0 else 28, 0, 0)
        })
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (isShown && ConsoleMotion.enabled(this)) spin.start()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (!isAttachedToWindow) return
        if (!isShown) spin.cancel()
        else if (!spin.isStarted && ConsoleMotion.enabled(this)) spin.start()
    }

    override fun onDetachedFromWindow() {
        spin.cancel()
        super.onDetachedFromWindow()
    }
}
