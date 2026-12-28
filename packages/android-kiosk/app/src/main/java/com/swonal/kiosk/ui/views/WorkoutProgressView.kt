package com.swonal.kiosk.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.View
import com.swonal.kiosk.model.ColorMath
import com.swonal.kiosk.model.ProgressMove
import com.swonal.kiosk.model.WorkoutProgress
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette

/** Fixed 1024 × 198 artwork. A step change redraws the strip without measuring the dial. */
class WorkoutProgressView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val ink = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private var progress: WorkoutProgress? = null
    private lateinit var palette: SwonalPalette
    private var titles = emptyList<String>()

    fun bind(value: WorkoutProgress?, names: List<String>, colors: SwonalPalette) {
        if (::palette.isInitialized && palette == colors && progress == value && titles == names) return
        progress = value
        titles = names
        palette = colors
        contentDescription = value?.let {
            "Block ${it.block+1} of ${it.segments.size}, ${it.type}, round ${it.round} of ${it.rounds}, step ${it.step} of ${it.total}. " +
                names.joinToString(", ")
        }
        invalidate()
    }

    private fun Canvas.box(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int, border: Float = 0f) {
        ink.style = if (border > 0) Paint.Style.STROKE else Paint.Style.FILL
        ink.strokeWidth = border
        ink.color = color
        drawRoundRect(x, y, x+w, y+h, radius, radius, ink)
    }

    private fun Canvas.label(text: String, x: Float, y: Float, size: Float, color: Int, font: Typeface,
                             right: Boolean = false, limit: Float = 1024f): Float {
        ink.style = Paint.Style.FILL
        ink.typeface = font
        ink.textSize = size
        ink.textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
        ink.color = color
        val shown = TextUtils.ellipsize(text, ink, limit, TextUtils.TruncateAt.END).toString()
        drawText(shown, x, y, ink)
        return ink.measureText(shown)
    }

    override fun onDraw(canvas: Canvas) {
        val data = progress ?: return
        val p = palette
        val bold = SwonalFonts.sansExtraBold(context)
        val mono = SwonalFonts.monoBold(context)
        canvas.save()
        canvas.scale(width/1024f, height/198f)
        with(canvas) {
            box(0f, 0f, 1024f, 198f, 25f, p.bgSurfaceSolid)
            box(1f, 1f, 1022f, 196f, 24f, p.borderSubtle, 1f)
            val title = label("BLOCK ${data.block+1} OF ${data.segments.size}", 23f, 40f, 23f, p.textPrimary, bold)
            label("·  ${data.type}", 36f+title, 40f, 23f, p.accentInk, bold)
            label("ROUND ${data.round} OF ${data.rounds}", 1001f, 40f, 25f, p.accentInk, mono, true)
            val step = label("STEP ${data.step} / ${data.total}", 1001f, 77f, 19f, p.textMuted, mono, true)
            val gap = minOf(7f, 200f/data.segments.size)
            val unit = (959f-step-gap*(data.segments.size-1))/data.total
            var x = 23f
            data.segments.forEachIndexed { i, (count, filled) ->
                val current = i == data.block
                box(x, 64f, unit*count, 12f, 6f, if (current) p.accentMuted else p.borderSubtle)
                if (filled > 0) box(x, 64f, unit*filled, 12f, 6f, ColorMath.withAlpha(p.accentPrimary, if (current) 1f else .55f))
                x += unit*count+gap
            }
            val cardWidth = (978f-14f*(data.moves.size-1))/data.moves.size
            data.moves.forEachIndexed { i, move ->
                save()
                translate(23f + i*(cardWidth+14f), 93f)
                movement(move, titles[i], cardWidth)
                restore()
            }
        }
        canvas.restore()
    }

    private fun Canvas.movement(move: ProgressMove, name: String, w: Float) {
        val p = palette
        box(0f, 0f, w, 90f, 17f, if (move.active) p.accentMuted else p.bgElevated)
        if (move.active) box(1.5f, 1.5f, w-3, 87f, 16f, p.accentInk, 3f)
        label(name, 16f, 34f, 22f, p.textPrimary, SwonalFonts.sansBold(context), limit = w-32)
        val n = move.sets.size
        val caption = if (n > 5) "${move.sets.count { it }}/$n · ${move.target}" else "$n×${move.target}"
        val used = label(caption, w-16, 71f, 19f, p.textMuted, SwonalFonts.monoBold(context), true)
        val slots = ((w-used-34)/36).toInt().coerceIn(1,5)
        val start = (move.current-2).coerceIn(0, (n-slots).coerceAtLeast(0))
        for (i in start until minOf(start+slots,n)) {
            val x = 29f+(i-start)*36
            val done = move.sets[i]
            val active = i == move.current
            box(x-13,51f,26f,26f,13f,if (done || active) p.accentInk else p.textMuted,if (done) 0f else 2.5f)
            if (done) {
                ink.color = p.accentTextColor
                ink.strokeWidth = 3.5f
                drawLine(x-6,63f,x-1,69f,ink)
                drawLine(x-2,69f,x+7,59f,ink)
            } else if (active) box(x-6,58f,12f,12f,6f,p.accentPrimary)
        }
    }
}
