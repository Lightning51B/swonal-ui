package com.swonal.kiosk.ui.dialogs

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.swonal.kiosk.model.BarWeight
import com.swonal.kiosk.model.Units
import com.swonal.kiosk.model.ArmPositionSets
import com.swonal.kiosk.net.KioskUiState
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.ui.currentSetLogs
import kotlinx.coroutines.launch

internal data class StageKey(val owner: String?, val session: String?, val step: Int, val exercise: String?, val accessory: String?) {
    companion object {
        fun of(ui: KioskUiState) = StageKey(ui.activeUser?.id,ui.sessionState.activeSessionId,ui.currentStepIdx,
            ui.activeExercise?.id,ui.currentStep?.accessory ?: ui.activeExercise?.accessory)
    }
    fun newMovement(previous: StageKey?) = previous != null && session != null && previous.session == session &&
        previous.owner == owner && step != previous.step && (previous.exercise != exercise || previous.accessory != accessory)
}

/** Read-only between-set and session pages. Revalidate the session before every action. */
class SessionPageDialog : BaseSwonalDialog() {
    override val isFullScreen = true
    private lateinit var body: LinearLayout
    private var timer: TextView? = null
    private var remaining: android.widget.ProgressBar? = null
    private var pause: TextView? = null
    private var selected: String? = null
    private var confirming = false
    private var lastUi: KioskUiState? = null
    private val rest get() = requireArguments().getBoolean("rest")
    private fun valid(ui: KioskUiState): Boolean {
        val args = requireArguments()
        return !ui.authChecking && !ui.authRequired && ui.safetyEvent == null &&
            ui.activeUser?.id == args.getString("owner") && ui.sessionState.activeSessionId == args.getString("session") &&
            (!rest || (ui.restSecondsRemaining > 0 && ui.currentStepIdx == args.getInt("index") &&
                ui.activeExercise?.id == args.getString("exercise"))) && !repo.isWeightCurrentlyEngaged()
    }

    private fun label(text: String, size: Int, muted: Boolean = false) = TextView(requireContext()).apply {
        this.text = text
        textSize = size.toFloat()
        typeface = SwonalFonts.sansBold(context)
        setTextColor(if (muted) palette.textMuted else palette.textPrimary)
    }

    private fun LinearLayout.block(child: View, gap: Int = 18) {
        addView(child, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(gap) })
    }

    private fun card() = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        background = palette.elevatedPillDrawable(resources.displayMetrics.density,18f)
        setPadding(dp(26),dp(22),dp(26),dp(22))
        body.block(this,22)
    }

    private fun button(title: String, primary: Boolean = false, action: () -> Unit): TextView {
        val guarded = {
            if (isResumed && !parentFragmentManager.isStateSaved && valid(repo.uiStateFlow.value)) action()
        }
        return (if (primary) makeAccentButton(title,guarded) else makePillButton(title,onClick = guarded)).apply {
            minimumHeight = dp(76)
            textSize = 25f
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        confirming = state?.getBoolean("confirm") ?: requireArguments().getBoolean("exit")
        val root = createCardRoot(32)
        val header = LinearLayout(requireContext()).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(button("‹") { dismiss() },dp(78),dp(68))
        header.addView(label(if (rest) "Workout" else "Training history",25).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(0,-2,1f))
        header.addView(makePillButton("WEIGHT OFF") { repo.disableWeight(reportIfUnanswered = true); dismiss() }
            .apply {
                val p = palette
                typeface = SwonalFonts.interExtraBold(requireContext())
                background = p.criticalBannerDrawable(resources.displayMetrics.density,12f,interactive = true)
                textSize = 17f
                setTextColor(p.criticalText)
            },dp(170),dp(62))
        root.addView(header)
        body = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(requireContext()).apply { addView(body) }, LinearLayout.LayoutParams(-1,0,1f))
        return root
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("confirm",confirming)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        lastUi = null
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { repo.telemetryFlow.collect { if (it.weightEnabled) dismissAllowingStateLoss() } }
                launch { repo.localDaemon.localTelemetry.collect { if (it.weightEnabled) dismissAllowingStateLoss() } }
                repo.uiStateFlow.collect { ui ->
                    if (!valid(ui)) {
                        view.visibility = View.INVISIBLE
                        dismissAllowingStateLoss()
                        return@collect
                    }
                    val previous = lastUi
                    if (previous == null || previous.currentSetLogs() != ui.currentSetLogs() ||
                        previous.activeUnit != ui.activeUnit || previous.currentStep != ui.currentStep) draw(ui)
                    if (rest) {
                        remaining?.let { bar ->
                            bar.max = maxOf(bar.max,ui.restSecondsRemaining)
                            bar.progress = ui.restSecondsRemaining
                        }
                        timer?.text = Units.formatCountdown(ui.restSecondsRemaining)
                        pause?.text = if (ui.restPaused) "Resume" else "Pause"
                    }
                }
            }
        }
    }

    private fun draw(ui: KioskUiState) {
        lastUi = ui
        body.removeAllViews()
        val logs = ui.currentSetLogs()
        val last = logs?.maxByOrNull { it.timestamp.ifBlank { it.createdAt } }
        fun result(log: com.swonal.kiosk.model.SetLog) {
            val bar = BarWeight.isBarMove(log.exerciseId,ui.exercises)
            val name = log.exercise?.name ?: ui.exercises.find { it.id == log.exerciseId }?.name ?: "Set ${log.setNumber}"
            val weight = BarWeight.compact(log.weightLb,ui.activeUnit,bar) + " " + BarWeight.unitLabel(ui.activeUnit,bar)
            val reps = log.repsCompleted + (log.assistedReps ?: 0)
            card().apply {
                if (rest) addView(label("PREVIOUS SET",19,true))
                block(label(name,29),6)
                block(label("$reps reps   ·   $weight",24,true),6)
                if (selected == log.id) block(label("Set ${log.setNumber}   ·   ${log.mode}",22))
                isFocusable = true
                setOnClickListener {
                    if (valid(repo.uiStateFlow.value)) {
                        selected = log.id.takeUnless { it == selected }
                        draw(repo.uiStateFlow.value)
                    }
                }
            }
        }
        if (rest) {
            body.block(label("SET COMPLETE",21).apply { setTextColor(palette.accentInk) },36)
            body.block(label("Take a breath",48))
            card().apply {
                addView(label("REST REMAINING",20,true).apply { gravity = Gravity.CENTER })
                timer = label(Units.formatCountdown(ui.restSecondsRemaining),108).apply { gravity = Gravity.CENTER }
                block(requireNotNull(timer))
                remaining = android.widget.ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal).apply {
                    max = maxOf(1,ui.restSecondsRemaining)
                    progressTintList = android.content.res.ColorStateList.valueOf(palette.accentInk)
                }
                block(requireNotNull(remaining))
                val controls = LinearLayout(context)
                pause = button(if (ui.restPaused) "Resume" else "Pause") { repo.toggleRestPause() }
                listOf(button("+15 seconds") { repo.addRestSeconds(15) },requireNotNull(pause),
                    button("Skip rest",true) { repo.skipRestTimer() }).forEach {
                    controls.addView(it, LinearLayout.LayoutParams(0,dp(76),1f).apply { marginEnd = dp(6) })
                }
                block(controls)
            }
            last?.let { result(it) }
            ui.activeExercise?.let { ex ->
                card().apply {
                    addView(label("UP NEXT",19,true))
                    block(label(ex.name,32))
                    ui.currentStep?.let { block(label("Set ${it.setNumber} of ${it.totalSetsInItem}   ·   ${it.targetLabel()}",24)) }
                    block(label("${ui.accessoryFor(ex,ui.currentStep)}  ·  ${ArmPositionSets.targetCoords(ex)}",24,true))
                }
            }
            body.block(button("Review setup  ›") {
                dismiss()
                (activity as? com.swonal.kiosk.ui.MainActivity)?.reviewCurrentSetup()
            })
            return
        }
        body.block(label(if (confirming) "Finish session?" else "Session history",46),42)
        body.block(label((ui.activeTemplateName ?: "Free Lift") + "   ·   " + ui.activeUser?.name.orEmpty(),25,true))
        if (logs != null) {
            val volume = logs.sumOf { it.volumeLb ?: it.weightLb * it.repsCompleted + (it.assistedVolumeLb ?: 0.0) }
            val reps = logs.sumOf { it.repsCompleted + (it.assistedReps ?: 0) }
            card().apply {
                addView(label("SESSION TOTALS",20,true))
                block(label("${logs.size} sets   ·   $reps reps   ·   ${Units.formatCompactWeight(volume,ui.activeUnit)} ${ui.activeUnit}",26))
            }
            if (!confirming) logs.forEach { result(it) }
        } else body.block(label(if (ui.sessionState.activeSessionId == null) "No sets logged yet" else "Session results unavailable",24,true))
        if (ui.sessionState.activeSessionId != null) body.block(button("Finish session",true) {
            if (!confirming) { confirming = true; draw(repo.uiStateFlow.value) }
            else { dismiss(); repo.finishWorkout() }
        },32)
        body.block(button(if (ui.activeTemplateName == null) "Resume Free Lift" else "Resume workout") { dismiss() })
    }

    companion object {
        const val TAG = "session_page"
        fun create(ui: KioskUiState, rest: Boolean = false, exit: Boolean = false) = SessionPageDialog().apply {
            arguments = Bundle().apply {
                putString("owner",ui.activeUser?.id)
                putString("session",ui.sessionState.activeSessionId)
                putInt("index",ui.currentStepIdx)
                putString("exercise",ui.activeExercise?.id)
                putBoolean("rest",rest)
                putBoolean("exit",exit)
            }
        }
    }
}
