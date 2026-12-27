package com.swonal.kiosk.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import com.swonal.kiosk.model.ArmSetupDiagram
import com.swonal.kiosk.model.Exercise
import com.swonal.kiosk.theme.SwonalPalette

/** Elapsed time stays elapsed when the lifter extends the interval. */
internal class RestProgress {
    private var previous = 0
    private var duration = 0
    fun update(seconds: Int): Float {
        duration += (seconds - previous).coerceAtLeast(0)
        previous = seconds
        return seconds.toFloat() / duration.coerceAtLeast(1)
    }
}

internal class RestArtwork(context: Context, private val p: SwonalPalette) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val radius = 310f
    private val glow = RadialGradient(0f, 0f, radius, p.accentGlow, Color.TRANSPARENT, Shader.TileMode.CLAMP)
    var fraction = 0f
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        ink.style = Paint.Style.FILL
        ink.shader = glow
        for ((x,y) in listOf(1020f to 30f, -50f to 1660f)) {
            canvas.save()
            canvas.translate(x,y)
            canvas.drawCircle(0f,0f,radius,ink)
            canvas.restore()
        }
        ink.shader = null
        if (fraction <= 0f) return
        ink.color = p.textMuted
        ink.alpha = 17
        ink.strokeWidth = 1f
        for (i in -5..5) canvas.drawLine(470f+i*110,245f,470f+i*218,667f,ink)
        for (y in intArrayOf(272,334,405,486,588)) canvas.drawLine(0f,y.toFloat(),941f,y.toFloat(),ink)
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 4f
        ink.alpha = 125
        ink.strokeCap = Paint.Cap.BUTT
        canvas.save()
        canvas.translate(470.5f,468f)
        repeat(4) {
            canvas.drawLine(0f,164f,0f,190f,ink)
            canvas.rotate(90f)
        }
        ink.strokeWidth = 11f
        ink.alpha = 45
        canvas.drawCircle(0f,0f,210f,ink)
        ink.color = p.accentPrimary
        ink.strokeCap = Paint.Cap.ROUND
        canvas.drawArc(-210f,-210f,210f,210f,-90f,360f*fraction,false,ink)
        canvas.restore()
    }
}

/** Target schematic only. Actual alignment and lock status remain in Review setup. */
internal class RestArmTarget(context: Context, private val p: SwonalPalette, ex: Exercise) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val y = 161f - 115f * ArmSetupDiagram.heightFraction(ex.recommendedHeight)
    private val tip = y + (3 - ex.recommendedAngle.coerceIn(0,5)) * 10f
    private val cableDirection = if (tip < 70f) 1 else -1
    private val reach = 101f - ex.recommendedRotation.coerceIn(1,6) * 6f

    override fun onDraw(canvas: Canvas) {
        canvas.translate(width/2f,0f)
        ink.style = Paint.Style.STROKE
        ink.color = p.textMuted
        ink.alpha = 130
        ink.strokeWidth = 3f
        canvas.drawRoundRect(-19f,10f,19f,199f,6f,6f,ink)
        for (side in intArrayOf(-1,1)) {
            val x = side * reach
            ink.color = p.textMuted
            ink.alpha = 150
            ink.strokeWidth = 7f
            canvas.drawLine(side*19f,y,x,tip,ink)
            ink.color = p.accentPrimary
            ink.strokeWidth = 5f
            repeat(4) {
                val start = tip + cableDirection * it * 12f
                canvas.drawLine(x, start, x, start + cableDirection * 7f, ink)
            }
            ink.style = Paint.Style.FILL
            canvas.drawCircle(x, tip + cableDirection * 54f, 13f, ink)
        }
    }
}
