package com.swonal.kiosk.ui

import android.view.View
import com.swonal.kiosk.databinding.ActivityKioskBinding
import com.swonal.kiosk.model.BarWeight
import com.swonal.kiosk.model.ModeCombos
import com.swonal.kiosk.model.ModePills
import com.swonal.kiosk.model.SetRepsPolicy
import com.swonal.kiosk.model.Units
import com.swonal.kiosk.net.SwonalRepository
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette

/** One transient edit, scoped to the lifter and the set that opened it. */
internal class TrainingPanel(private val views: ActivityKioskBinding, private val repo: SwonalRepository) {
    private enum class Page(val title: String) {
        MODE("Resistance & assist"), SETUP("Exercise setup"), PRECISION("Adjust resistance"),
        REPS("Edit reps"), QUICK("Quick controls")
    }

    private fun contextKey() = with(repo.uiStateFlow.value) {
        listOf(activeUser?.id, sessionState.activeSessionId, currentStepIdx, repo.exerciseSelectionGeneration(),
            activeUnit, activeBarMove, weightLimits, compositeModesSupported)
    }

    private var page: Page? = null
    private var origin = contextKey()
    private var owner = repo.uiStateFlow.value.activeUser?.id
    private var bar = repo.uiStateFlow.value.activeBarMove
    private var initial = repo.telemetryFlow.value
    private var weight = initial.targetWeightLb
    private var mode = initial.profileMode
    private var initialReps = 0
    private var reps = 0
    private lateinit var palette: SwonalPalette
    private val choices = with(views) {
        listOf(btnModeStandard, btnModeEccentric, btnModeChains, btnModeSmartFlex, btnModeSpotter, btnModeBurnout)
            .zip(ModeCombos.WEIGHT_MODES + ModeCombos.ASSISTS)
    }

    init {
        with(views) {
            modeSelector.setOnClickListener { open(Page.MODE) }
            assistSelector.setOnClickListener { open(Page.MODE) }
            setupSelector.setOnClickListener { open(Page.SETUP) }
            quickToolsButton.setOnClickListener { open(Page.QUICK) }
            tvCompletedReps.setOnClickListener { open(Page.REPS) }
            panelBackdrop.setOnClickListener { close() }
            dismissSheet.setOnClickListener { close() }
            applySheet.setOnClickListener { applyDraft() }
            btnRepMinus.setOnClickListener { updateReps(-1) }
            btnRepPlus.setOnClickListener { updateReps(1) }
            btnStepMinusLarge.setOnClickListener { step(-5) }
            btnStepMinusSmall.setOnClickListener { step(-1) }
            btnStepPlusSmall.setOnClickListener { step(1) }
            btnStepPlusLarge.setOnClickListener { step(5) }
            choices.forEach { (button, id) ->
                button.setOnClickListener {
                    mode = draftMode(mode, id, canCombine())
                    paintChoices()
                }
            }
        }
    }

    fun precision() = open(Page.PRECISION)

    fun style(p: SwonalPalette) = with(views) {
        palette = p
        val context = root.context
        val scale = context.resources.displayMetrics.density
        trainingPanel.background = p.solidSurfaceDrawable(scale, 24f)
        for (text in listOf(trainingContext, closeTrainingPanel, draftWeight, targetUnits, repDraft,
            weightRange, guidedSet, deviceLabel, modeLabel)) {
            text.typeface = SwonalFonts.sansExtraBold(context)
            text.setTextColor(p.textPrimary)
        }
        for (button in listOf(modeSelector, setupSelector, assistSelector, quickToolsButton,
            dismissSheet, moreTools, chooseExercise, demoPlayback, expandDemo, btnHome)) {
            button.background = p.elevatedPillDrawable(scale, 16f)
            button.setTextColor(p.accentInk)
            button.typeface = SwonalFonts.sansBold(context)
        }
        applySheet.background = p.accentPillDrawable(scale, 16f)
        applySheet.setTextColor(p.accentTextColor)
        if (page == Page.MODE) paintChoices()
    }

    fun close(): Boolean {
        if (page == null) return false
        page = null
        views.panelBackdrop.visibility = View.GONE
        views.mainColumn.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        return true
    }

    private fun blocked() = with(repo.uiStateFlow.value) {
        authRequired || authChecking || safetyEvent != null || repo.isWeightCurrentlyEngaged()
    }

    fun invalidateIfStale() {
        if (page == null) return
        if (blocked() || origin != contextKey()) close()
    }

    private fun open(next: Page) {
        if (blocked()) return
        origin = contextKey()
        owner = repo.uiStateFlow.value.activeUser?.id
        bar = repo.uiStateFlow.value.activeBarMove
        initial = repo.telemetryFlow.value
        weight = initial.targetWeightLb
        mode = initial.profileMode.lowercase()
        initialReps = repo.setRepCountFlow.value
        reps = initialReps
        page = next
        with(views) {
            extraTools.visibility = View.GONE
            moreTools.text = "Settings  ›"
            closeTrainingPanel.text = next.title
            quickTools.visibility = visible(next == Page.QUICK)
            setupCard.root.visibility = visible(next == Page.SETUP)
            modeChoices.visibility = visible(next == Page.MODE)
            precisionRow.visibility = visible(next == Page.PRECISION)
            repCorrection.visibility = visible(next == Page.REPS)
            applySheet.text = when (next) {
                Page.PRECISION -> "Set resistance"
                Page.REPS -> "Confirm"
                else -> "Done"
            }
            if (next == Page.MODE) paintChoices()
            if (next == Page.PRECISION) paintWeight()
            if (next == Page.REPS) updateReps(0)
            mainColumn.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            panelBackdrop.visibility = View.VISIBLE
            trainingPanelScroll.scrollTo(0, 0)
            dismissSheet.requestFocus()
        }
    }

    private fun visible(show: Boolean) = if (show) View.VISIBLE else View.GONE

    private fun step(delta: Int) = with(repo.uiStateFlow.value) {
        val amount = if (Units.isKg(activeUnit)) delta * 0.5 else delta.toDouble()
        weight = BarWeight.stepPerArm(weight, amount, activeUnit, activeBarMove, weightLimits)
        paintWeight()
    }

    private fun paintWeight() = with(repo.uiStateFlow.value) {
        views.targetUnits.text = "TARGET " + BarWeight.unitLabel(activeUnit, activeBarMove) + if (activeBarMove) "" else " PER SIDE"
        views.draftWeight.text = BarWeight.compact(weight, activeUnit, activeBarMove)
        views.weightRange.text = "Weight off · " + BarWeight.shownLimits(weightLimits, activeBarMove).rangeLabel(activeUnit)
    }

    private fun updateReps(delta: Int) {
        reps = (reps + delta).coerceIn(0, SetRepsPolicy.MAX_REPS)
        views.repDraft.text = reps.toString()
        views.btnRepMinus.isEnabled = reps > 0
        views.btnRepPlus.isEnabled = reps < SetRepsPolicy.MAX_REPS
    }

    private fun canCombine() = repo.uiStateFlow.value.compositeModesSupported || ModeCombos.isComposite(initial.profileMode)

    fun paintChoices() {
        if (page != Page.MODE) return
        val d = views.root.resources.displayMetrics.density
        views.tvModeHeader.text = "RESISTANCE MODE  ·  CHOOSE ONE"
        views.tvAssistHeader.text = if (canCombine()) "ASSIST MODES" else "ASSIST MODES  ·  REPLACES MODE"
        choices.forEach { (button, id) ->
            val selected = id == ModeCombos.weightPart(mode) || id == ModeCombos.assistPart(mode)
            val mark = if (id in ModeCombos.ASSISTS) {
                if (selected) "ON" else "OFF"
            } else if (selected) "◉" else "○"
            button.text = "$mark    ${ModeCombos.label(id)}\n       ${descriptions.getValue(id)}"
            button.isSelected = selected
            button.background = if (selected) palette.accentMutedDrawable(d, 14f) else palette.elevatedPillDrawable(d, 14f)
            button.setTextColor(if (selected) palette.accentInk else palette.textPrimary)
        }
        views.applySheet.text = "Apply ${ModeCombos.label(mode)}"
    }

    private fun applyDraft() {
        invalidateIfStale()
        val action = page ?: return
        val now = repo.telemetryFlow.value
        close()
        when (action) {
            Page.PRECISION -> if (initial.targetWeightLb == now.targetWeightLb && weight != initial.targetWeightLb) {
                repo.enterWeight(weight, owner, bar)
            }
            Page.MODE -> if (initial.profileMode == now.profileMode && mode != initial.profileMode.lowercase()) {
                repo.applyModeSelection(mode, initial.profileMode)
            }
            Page.REPS -> if (initialReps == repo.setRepCountFlow.value && reps != initialReps) repo.adjustSetReps(reps - initialReps)
            else -> Unit
        }
    }

    companion object {
        private val descriptions = mapOf("standard" to "Constant resistance", "eccentric" to "Heavier on lowering",
            "chains" to "Progressive resistance", "smart_flex" to "Adaptive resistance",
            "spotter" to "Help when needed", "burnout" to "Reduce load as you fatigue")

        internal fun draftMode(current: String, id: String, combine: Boolean): String =
            if (combine) ModePills.next(current, id) ?: id
            else if (current == id && id in ModeCombos.ASSISTS) ModeCombos.STANDARD else id
    }
}
