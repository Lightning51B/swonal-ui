package com.swonal.kiosk.ui.views

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import com.swonal.kiosk.model.ArmGuide
import com.swonal.kiosk.model.ArmGuideState
import com.swonal.kiosk.model.Exercise
import com.swonal.kiosk.model.TelemetryFrame
import com.swonal.kiosk.theme.SwonalPalette

/** Same guides as the cable bars, laid out across the shorter setup and rest surfaces. */
class ArmGuidePair @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {
    private val guides = listOf(true, false).map { left ->
        ArmGuideView(context).apply {
            horizontal = true
            isLeft = left
            this@ArmGuidePair.addView(this, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
    }
    private var previous: ArmGuideState? = null

    fun applyPalette(palette: SwonalPalette) = guides.forEach { it.applyPalette(palette) }

    fun bind(frame: TelemetryFrame, exercise: Exercise, allowed: Boolean = true) {
        val live = allowed && !frame.placeholder && !frame.snapshot && !frame.linkLost && !frame.weightEnabled
        val state = ArmGuide.build(frame, exercise, previous)
        previous = state.takeIf { live }
        update(state, live)
    }

    fun update(state: ArmGuideState?, live: Boolean) {
        visibility = if (state == null) INVISIBLE else VISIBLE
        if (state != null) guides.forEach { it.update(state, live) }
    }
}
