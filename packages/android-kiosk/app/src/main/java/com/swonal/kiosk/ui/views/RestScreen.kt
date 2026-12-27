package com.swonal.kiosk.ui.views

import com.swonal.kiosk.ui.ConsoleMotion
import com.swonal.kiosk.ui.PressFeedback
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.widget.TextViewCompat
import com.swonal.kiosk.model.ArmSetupDiagram
import com.swonal.kiosk.model.ArmSetupDiagramState
import com.swonal.kiosk.model.TelemetryFrame
import com.swonal.kiosk.model.BarWeight
import com.swonal.kiosk.model.SetLog
import com.swonal.kiosk.model.Units
import com.swonal.kiosk.net.KioskUiState
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette

/** All coordinates share the portrait artwork's aspect ratio. The parent fits the complete
 * composition into the available window without scrolling the weight-off control away. */
internal class RestScreen(context: Context, private val p: SwonalPalette, private val immediate: Boolean, destination: String) :
    FrameLayout(context) {
    private val controls = FrameLayout(context)
    private val surface = FrameLayout(context)
    private val sheet = FrameLayout(context)
    private val art = RestArtwork(context,p)
    private val progress = RestProgress()
    private val offset = if (immediate) -425 else 0
    private val number: TextView
    private val pause: TextView
    private val summary = FrameLayout(context)
    private val demo = FrameLayout(context)
    private var expanded = false
    private val demoWidth = 518
    private val demoTop = 1131 + offset

    enum class Action { BACK, OFF, EXTEND, PAUSE, SKIP, SETUP, PLAY, EXPAND, RESULT }
    var onAction: (Action) -> Unit = {}
    val media = FrameLayout(context)
    val play: TextView
    private val expand: TextView
    private val resultName: TextView
    private val resultReps: TextView
    private val resultWeight: TextView
    private val resultStatus: TextView

    private fun panel(color: Int = p.bgSurfaceSolid, border: Int = p.borderTopHighlight) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = 20f
            setStroke(2,border)
        }

    private fun FrameLayout.put(child: View, x: Int, y: Int, w: Int, h: Int) {
        addView(child, LayoutParams(w,h,Gravity.TOP or Gravity.LEFT).apply { leftMargin=x; topMargin=y })
    }

    private fun FrameLayout.textAt(value: String, x: Int, y: Int, w: Int, h: Int, size: Int,
                                   color: Int = p.textPrimary, center: Boolean = false): TextView =
        androidx.appcompat.widget.AppCompatTextView(context).apply {
            text = value
            includeFontPadding = false
            gravity = if (center) Gravity.CENTER else Gravity.CENTER_VERTICAL
            typeface = SwonalFonts.interExtraBold(context)
            setTextColor(color)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_PX,size.toFloat())
            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this,(size*0.65f).toInt(),size,1,TypedValue.COMPLEX_UNIT_PX)
            this@textAt.put(this,x,y,w,h)
        }

    private fun View.action(event: Action) {
        isFocusable = true
        setOnClickListener { onAction(event) }
        PressFeedback.attachSingle(this)
    }

    private fun control(title: String, event: Action, x: Int, y: Int, w: Int, size: Int, primary: Boolean = false) =
        sheet.textAt(title,x,y,w,90,size,if (primary) p.accentTextColor else p.textPrimary,true).apply {
            background = if (primary) panel(p.accentPrimary,p.accentPrimary) else panel()
            action(event)
        }

    init {
        // Only the content crossfades over lifting. Back and WEIGHT OFF stay live.
        addView(surface,LayoutParams(-1,-1))
        surface.setBackgroundColor(p.bgCanvas)
        surface.addView(sheet,LayoutParams(941,1672,Gravity.CENTER))
        sheet.put(art,0,0,941,1672)
        addView(controls,LayoutParams(941,1672,Gravity.CENTER))
        controls.put(consoleBack(context, p, destination, 1.12f) { onAction(Action.BACK) },24,16,205,80)
        sheet.textAt(if (immediate) "Workout" else "Workout / Rest",236,18,469,74,34,center=true)
        controls.textAt("WEIGHT OFF",710,22,207,70,22,p.criticalText,true).apply {
            background = panel(0x33722032,0xffff6172.toInt())
            action(Action.OFF)
        }
        sheet.textAt("✓  SET LOGGED",45,119,800,50,27,p.accentInk)
        sheet.textAt(if (immediate) "Up next" else "Take a breath",44,158,850,74,56).typeface = SwonalFonts.interBlack(context)
        val title = sheet.textAt("REST REMAINING",287,348,367,56,24,p.textMuted,true)
        number = sheet.textAt("",308,391,325,150,124,center=true).apply { fontFeatureSettings = "tnum" }
        val extra = control("+15 seconds",Action.EXTEND,45,724,270,30)
        pause = control("Pause",Action.PAUSE,332,724,280,31)
        if (immediate) {
            listOf(title,number,extra,pause).forEach { it.visibility = GONE }
            control("Ready",Action.SKIP,45,273,858,32,true)
        } else control("Skip rest",Action.SKIP,629,724,274,32,true)
        sheet.put(summary,45,845+offset,858,83)
        summary.background = panel()
        summary.action(Action.RESULT)
        for (x in intArrayOf(268,468,638)) summary.put(View(context).apply {
            setBackgroundColor(p.borderTopHighlight)
        },x,24,2,35)
        resultName = summary.textAt("",12,4,244,75,31,center=true).apply { maxLines = 2 }
        resultReps = summary.textAt("",278,4,180,75,31,center=true)
        resultWeight = summary.textAt("",476,4,154,75,31,center=true)
        resultStatus = summary.textAt("✓  Set logged",644,4,208,75,24,p.accentInk,true)
        control("Review setup  ›",Action.SETUP,45,1524+offset,858,38)
        sheet.put(demo,45,demoTop,demoWidth,353)
        demo.addView(media,LayoutParams(-1,-1))
        play = demo.textAt("▶  Form demo",16,290,174,50,19,0xffffffff.toInt(),true).apply {
            background = panel(0xb3090d14.toInt(),0)
            action(Action.PLAY)
        }
        expand = demo.textAt("⛶",449,290,56,50,29,0xffffffff.toInt(),true).apply {
            background = panel(0xb3090d14.toInt(),0)
            contentDescription = "Expand demo"
            action(Action.EXPAND)
        }
    }

    internal fun enter() = ConsoleMotion.TRAINING.enter(surface)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w,h,oldw,oldh)
        val scale = minOf(w/941f,h/1672f)
        controls.scaleX = scale
        controls.scaleY = scale
        sheet.scaleX = scale
        sheet.scaleY = scale
    }

    var updateArms: ((TelemetryFrame) -> Unit)? = null
        private set

    fun showTarget(ui: KioskUiState) {
        val ex = ui.activeExercise ?: run { demo.visibility = GONE; return }
        val step = ui.currentStep
        val attachment = ui.accessoryFor(ex,step)
        val cable = ex.place != "off-tonal" && attachment != "BODYWEIGHT"
        sheet.textAt("UP NEXT",63,958+offset,810,46,25,p.textMuted)
        sheet.textAt(ex.name,63,997+offset,840,70,54).typeface = SwonalFonts.interBlack(context)
        if (step != null) sheet.textAt("Set ${step.setNumber} of ${step.totalSetsInItem}  ·  ${step.targetLabel()}",63,1063+offset,836,49,29)
        val showMedia = ui.showDemoPip && !ex.mediaUrl.isNullOrBlank()
        demo.visibility = if (showMedia) VISIBLE else GONE
        val x = if (showMedia) 595 else 45
        val w = if (showMedia) 310 else 858
        sheet.textAt(attachment,x,demoTop,w,40,23,p.textMuted,true)
        if (cable) {
            val target = ex.copy(accessory = attachment)
            val diagram = ArmSetupDiagramView(context).apply {
                applyPalette(p)
            }
            // The setup view measures in dp, while the rest sheet uses fixed artwork coordinates.
            val width = maxOf(w, (228 * resources.displayMetrics.density).toInt())
            val scale = w.toFloat() / width
            diagram.pivotX = 0f
            diagram.pivotY = 0f
            diagram.scaleX = scale
            diagram.scaleY = scale
            sheet.put(diagram, x, demoTop + 60, width, (212 / scale).toInt())
            var previous: ArmSetupDiagramState? = null
            updateArms = { frame ->
                val state = ArmSetupDiagram.build(frame, target, previous)
                previous = state
                diagram.update(state)
            }
        }
        sheet.textAt(step?.note ?: ex.notes.orEmpty(),x,demoTop+300,w,55,20,p.textMuted,true).maxLines = 2
        demo.bringToFront()
    }

    fun toggleDemo() {
        expanded = !expanded
        demo.setBackgroundColor(if (expanded) p.bgCanvas else android.graphics.Color.TRANSPARENT)
        val w = if (expanded) 858 else demoWidth
        val h = if (expanded) 1240 else 353
        demo.layoutParams = LayoutParams(w,h).apply { leftMargin=45; topMargin=if (expanded) 244 else demoTop }
        play.y = h-63f
        expand.x = w-69f
        expand.y = h-63f
        expand.contentDescription = if (expanded) "Reduce demo" else "Expand demo"
    }

    fun tick(seconds: Int, paused: Boolean) {
        if (immediate) return
        art.fraction = progress.update(seconds)
        number.text = Units.formatCountdown(seconds)
        pause.text = if (paused) "Resume" else "Pause"
    }

    private fun metric(value: String, suffix: String) = SpannableString("$value $suffix").apply {
        setSpan(RelativeSizeSpan(.76f),value.length,length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        setSpan(ForegroundColorSpan(p.textMuted),value.length,length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    fun result(ui: KioskUiState, log: SetLog?, detail: Boolean) {
        summary.visibility = if (log == null) INVISIBLE else VISIBLE
        if (log == null) return
        val bar = BarWeight.isBarMove(log.exerciseId,ui.exercises)
        resultName.text = log.exercise?.name ?: ui.exercises.find { it.id == log.exerciseId }?.name ?: "Set ${log.setNumber}"
        resultReps.text = metric((log.repsCompleted + (log.assistedReps ?: 0)).toString(),"reps")
        resultWeight.text = metric(BarWeight.compact(log.weightLb,ui.activeUnit,bar),BarWeight.unitLabel(ui.activeUnit,bar).lowercase())
        resultStatus.text = if (detail) "Set ${log.setNumber} · ${log.mode}" else "✓  Set logged"
    }
}
