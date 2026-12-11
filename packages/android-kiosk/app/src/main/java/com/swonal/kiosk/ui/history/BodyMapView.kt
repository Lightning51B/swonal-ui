package com.swonal.kiosk.ui.history

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Region
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.PathParser
import com.swonal.kiosk.model.ColorMath
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette
import kotlin.math.ceil

/** Native canvas for the same front and back anatomy paths used by Companion. */
@SuppressLint("ViewConstructor") // Built in code only, with its palette.
internal class BodyMapView(
    context: Context,
    private val palette: SwonalPalette,
    private val select: (String) -> Unit
) : View(context) {

    private val density = context.resources.displayMetrics.density

    private val outlineSrc = UNIT.outline
    private val neutralSrc = UNIT.neutral
    private val regionSrc = UNIT.regions

    // The scaled copies, filled by onSizeChanged. Outline: per figure. Neutral and regions: per figure,
    // then mirrored, in the order of the source lists.
    private val outlinePaths = Array(outlineSrc.size) { Path() }
    private val neutralPaths = Array(neutralSrc.size * 2) { Path() }
    private val regionPaths = Array(regionSrc.size * 2) { Path() }

    private val regionShade = IntArray(regionSrc.size)
    private val hitRegions = Array(regionPaths.size) { Region() }
    private val hitBounds = Region()
    private var selected: String? = null

    private val figureMatrix = Matrix()
    private val mirror = Matrix()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textMuted
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, CAPTION_SP, context.resources.displayMetrics)
        typeface = SwonalFonts.interBold(context)
        textAlign = Paint.Align.CENTER
    }
    private val captionAscent = captionPaint.fontMetrics.ascent
    private val captionHeight = captionPaint.fontMetrics.let { it.descent - it.ascent }
    private val gap = GAP_DP * density
    private val figureLeft = FloatArray(BodyMapPaths.FIGURES.size)
    private var figureWidth = 0f
    private var figureHeight = 0f
    private var bodyStroke = 1f
    private var muscleStroke = 1f
    private var captionBaseline = 0f
    private var pressedRegion: String? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = "Front and back muscle heatmaps. Use Inspect a muscle to choose a region."
    }

    fun showLoads(loads: Map<String, ReadinessLoad>, group: String?) {
        selected = group
        regionSrc.forEachIndexed { i, region ->
            regionShade[i] = loads[region.muscle]?.color(palette) ?: ReadinessLoad.NONE.color(palette)
        }
        invalidate()
    }

    override fun performClick(): Boolean {
        super.performClick()
        val group = pressedRegion ?: return false
        select(group)
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        fun regionAtTouch(): String? = hitRegions.indexOfLast {
            it.contains(event.x.toInt(), event.y.toInt())
        }.takeIf { it >= 0 }?.let { regionSrc[it / 2].muscle }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedRegion = regionAtTouch()
                return pressedRegion != null
            }
            MotionEvent.ACTION_UP -> {
                if (pressedRegion != null && pressedRegion == regionAtTouch()) performClick()
                pressedRegion = null
            }
            MotionEvent.ACTION_CANCEL -> pressedRegion = null
        }
        return true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val figure = minOf(MAX_FIGURE_HEIGHT_DP * density, figureHeightFor(width))
        val height = figure + belowFigures()
        setMeasuredDimension(width, resolveSize(ceil(height).toInt(), heightMeasureSpec))
    }

    /** The tallest the figures can be side by side in [width]. */
    private fun figureHeightFor(width: Int): Float =
        ((width - gap) / 2f).coerceAtLeast(0f) * BodyMapPaths.VIEW_HEIGHT / BodyMapPaths.VIEW_WIDTH

    /** The height reserved for the figure captions. */
    private fun belowFigures(): Float = gap / 2f + captionHeight

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        figureHeight = minOf((h - belowFigures()).coerceAtLeast(0f), figureHeightFor(w))
        val scale = figureHeight / BodyMapPaths.VIEW_HEIGHT
        figureWidth = BodyMapPaths.VIEW_WIDTH * scale
        val start = (w - (2 * figureWidth + gap)) / 2f
        bodyStroke = (BODY_STROKE_UNITS * scale).coerceAtLeast(1f)
        muscleStroke = (MUSCLE_STROKE_UNITS * scale).coerceAtLeast(1f)
        for (f in figureLeft.indices) {
            val left = start + f * (figureWidth + gap)
            figureLeft[f] = left
            figureMatrix.setScale(scale, scale)
            figureMatrix.postTranslate(left - BodyMapPaths.VIEW_LEFT * scale, -BodyMapPaths.VIEW_TOP * scale)
            mirror.setScale(-1f, 1f)
            mirror.postTranslate(BodyMapPaths.MIRROR_X, 0f)
            mirror.postConcat(figureMatrix)
            outlineSrc.forEachIndexed { i, src -> if (src.figure == f) src.path.transform(figureMatrix, outlinePaths[i]) }
            neutralSrc.forEachIndexed { i, src ->
                if (src.figure == f) {
                    src.path.transform(figureMatrix, neutralPaths[2 * i])
                    src.path.transform(mirror, neutralPaths[2 * i + 1])
                }
            }
            regionSrc.forEachIndexed { i, src ->
                if (src.figure == f) {
                    src.path.transform(figureMatrix, regionPaths[2 * i])
                    src.path.transform(mirror, regionPaths[2 * i + 1])
                }
            }
        }
        captionBaseline = figureHeight + gap / 2f - captionAscent
        hitBounds.set(0, 0, w, h)
        hitRegions.forEachIndexed { index, region -> region.setPath(regionPaths[index], hitBounds) }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (figureHeight <= 0f) return
        // Silhouettes.
        fill.color = palette.bgElevated
        for (p in outlinePaths) canvas.drawPath(p, fill)
        stroke.color = ColorMath.withAlpha(palette.textMuted, 0.5f)
        stroke.strokeWidth = bodyStroke
        for (p in outlinePaths) canvas.drawPath(p, stroke)
        // Neutral anatomy and the recent load color of each mapped muscle.
        fill.color = ColorMath.withAlpha(palette.textMuted, 0.3f)
        for (p in neutralPaths) canvas.drawPath(p, fill)
        for (i in regionShade.indices) {
            val shade = regionShade[i]
            fill.color = shade
            canvas.drawPath(regionPaths[2 * i], fill)
            canvas.drawPath(regionPaths[2 * i + 1], fill)
        }
        stroke.color = palette.bgSurfaceSolid
        stroke.strokeWidth = muscleStroke
        for (p in neutralPaths) canvas.drawPath(p, stroke)
        for (p in regionPaths) canvas.drawPath(p, stroke)
        stroke.color = palette.textPrimary
        stroke.strokeWidth = muscleStroke * 2
        regionSrc.forEachIndexed { i, region ->
            if (region.muscle == selected) {
                canvas.drawPath(regionPaths[2 * i], stroke)
                canvas.drawPath(regionPaths[2 * i + 1], stroke)
            }
        }
        // Captions.
        for (f in figureLeft.indices) {
            canvas.drawText(BodyMapPaths.FIGURES[f].label, figureLeft[f] + figureWidth / 2f, captionBaseline, captionPaint)
        }
    }

    /** A parsed path in viewBox units, on figure 0 (front) or 1 (back). */
    private class UnitPath(val figure: Int, val path: Path, val muscle: String = "")

    /** Every path of [BodyMapPaths], parsed once. */
    private class UnitPaths(val outline: List<UnitPath>, val neutral: List<UnitPath>, val regions: List<UnitPath>)

    private companion object {
        /** The tallest a figure gets, so the map doesn't push the bars far down the 24" portrait screen. */
        const val MAX_FIGURE_HEIGHT_DP = 280f
        const val GAP_DP = 16f
        const val CAPTION_SP = 13f

        /** Stroke widths in viewBox units, as the web map draws them. */
        const val BODY_STROKE_UNITS = 1f
        const val MUSCLE_STROKE_UNITS = 0.85f

        /** Parsed on first use, then shared: the views only ever read these and transform copies. */
        val UNIT: UnitPaths by lazy {
            fun parse(d: String): Path = PathParser.createPathFromPathData(d)
            val figures = BodyMapPaths.FIGURES
            UnitPaths(
                outline = figures.indices.flatMap { f -> BodyMapPaths.OUTLINE.map { UnitPath(f, parse(it)) } },
                neutral = figures.indices.flatMap { f -> figures[f].neutral.map { UnitPath(f, parse(it)) } },
                regions = figures.indices.flatMap { f ->
                    figures[f].regions.flatMap { r -> r.paths.map { UnitPath(f, parse(it), r.muscle) } }
                }
            )
        }
    }
}
