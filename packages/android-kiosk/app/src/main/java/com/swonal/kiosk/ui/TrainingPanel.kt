package com.swonal.kiosk.ui

import com.swonal.kiosk.ui.dialogs.weightEditorAvailable
import com.swonal.kiosk.ui.views.MovementPreview
import com.swonal.kiosk.ui.views.styleConsoleBack
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.View
import android.widget.TextView
import android.widget.LinearLayout
import com.swonal.kiosk.R
import com.swonal.kiosk.model.ArmPositionSets
import com.swonal.kiosk.model.ColorMath
import com.swonal.kiosk.net.KioskUiState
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
internal class TrainingPanel(private val host: MainActivity, private val views: ActivityKioskBinding, private val repo: SwonalRepository) {
    private enum class Page(val title: String) {
        MODE("Resistance & assist"), SETUP("Exercise setup"), PRECISION("Adjust resistance"),
        REPS("Edit reps"), PREVIEW("Up next"), QUICK("Quick controls")
    }

    private fun contextKey() = with(repo.uiStateFlow.value) {
        listOf(activeUser?.id, sessionState.activeSessionId, currentStepIdx, repo.exerciseSelectionGeneration(),
            activeUnit, activeBarMove, weightLimits, compositeModesSupported)
    }

    private var page: Page? = null
    private var origin = contextKey()
    private var sheetRequest = repo.engageRequestFlow.value
    private var owner = repo.uiStateFlow.value.activeUser?.id
    private var bar = repo.uiStateFlow.value.activeBarMove
    private var initial = repo.telemetryFlow.value
    private var weight = initial.targetWeightLb
    private var modePick: String? = null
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
            repTile.setOnClickListener { open(Page.REPS) }
            restSummary.reviewSetup.setOnClickListener { open(Page.SETUP) }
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
                    // Preview one main-line pill tap. Apply sends the pill itself, never a
                    // pre-composed mode that the repository would combine a second time.
                    modePick = id.takeUnless { it == modePick }
                    mode = modePick?.let { draftMode(initial.profileMode, it, canCombine()) }
                        ?: initial.profileMode.lowercase()
                    paintChoices()
                }
            }
        }
    }

    // Called only when the weight-off gate has accepted a layout change.
    fun sizeDemo(visible: Boolean, guided: Boolean) = with(views) {
        val res = root.resources
        val slot = formDemoCard.parent as View
        slot.layoutParams = slot.layoutParams.apply {
            height = res.getDimensionPixelSize(if (visible) R.dimen.kiosk_form_demo_height else R.dimen.kiosk_hidden_demo_height)
            if (guided && visible) height -= (87 * res.displayMetrics.density).toInt()
        }
        val dial = loadRow.loadDialView.parent as View
        dial.layoutParams = (dial.layoutParams as LinearLayout.LayoutParams).apply {
            width = if (visible) res.getDimensionPixelSize(R.dimen.kiosk_dial_size) else 0
            weight = if (visible) 0f else 1f
            val margin = if (visible) res.getDimensionPixelSize(R.dimen.kiosk_dial_margin) else 0
            setMargins(margin, 0, margin, 0)
        }
        loadRow.leftCableBar.tallTrack = !visible
        loadRow.rightCableBar.tallTrack = !visible
    }

    fun preview() {
        if (repo.workoutScreenMayChange()) open(Page.PREVIEW)
    }

    fun precision() {
        if (repo.weightEditorAvailable(host)) open(Page.PRECISION)
    }

    fun style(p: SwonalPalette) = with(views) {
        palette = p
        val context = root.context
        val scale = context.resources.displayMetrics.density
        trainingPanel.background = GradientDrawable().apply {
            cornerRadius = 24f * scale
            setColor(if (p.isDark) 0xFF141F2C.toInt() else p.bgSurfaceSolid)
            setStroke((2 * scale).toInt(), p.borderTopHighlight)
        }
        for (text in listOf(closeTrainingPanel, draftWeight, targetUnits, repDraft,
            weightRange, guidedSet, deviceLabel, modeLabel)) {
            text.typeface = SwonalFonts.sansExtraBold(context)
            text.setTextColor(p.textPrimary)
        }
        for (button in listOf(modeSelector, setupSelector, assistSelector, quickToolsButton,
            dismissSheet, moreTools, chooseExercise, demoPlayback, btnHome)) {
            button.background = p.elevatedPillDrawable(scale, 16f)
            button.setTextColor(p.accentInk)
            button.typeface = SwonalFonts.sansBold(context)
        }
        btnLiftHome.styleConsoleBack(p)
        modeLabel.setTextColor(p.textMuted)
        modeSelector.background = p.accentMutedDrawable(scale, 50f)
        modeSelector.setTextColor(p.textPrimary)
        (modeSelector.parent as View).background = p.solidSurfaceDrawable(scale, 50f)
        assistSelector.background = null
        assistSelector.setTextColor(p.textMuted)
        setupSelector.background = p.elevatedPillDrawable(scale, 50f, p.borderTopHighlight)
        setupSelector.setTextColor(p.textPrimary)
        setupSelector.compoundDrawablesRelative.forEach { it?.mutate()?.setTint(p.accentInk) }
        quickToolsButton.background = null
        deviceLabel.setTextColor(p.textMuted)
        weightRange.setTextColor(p.textMuted)
        targetUnits.setTextColor(p.textMuted)
        upcomingPreview.previewSummary.setTextColor(p.textPrimary)
        restSummary.root.background = p.solidSurfaceDrawable(scale, 22f)
        restSummary.restHeading.setTextColor(p.textPrimary)
        restSummary.restTime.setTextColor(p.textPrimary)
        restSummary.previousSet.setTextColor(p.textMuted)
        restSummary.reviewSetup.setTextColor(p.accentInk)
        with(demoPlayback) {
            background = GradientDrawable().apply {
                cornerRadius = 14f * scale
                setColor(0xC008121E.toInt())
                setStroke(scale.toInt(), 0x66FFFFFF)
            }
            setTextColor(android.graphics.Color.WHITE)
        }
        for (icon in listOf(ivNativeMedia, ivVoiceControl, ivCallAgent)) {
            icon.background = p.accentMutedDrawable(scale, 14f, interactive = false)
            icon.setColorFilter(p.accentInk)
        }
        for (row in listOf(btnNativeMedia, btnVoiceControl, btnCallAgent)) {
            row.findViewWithTag<TextView>("quickSubtitle")?.setTextColor(p.textMuted)
        }
        moreTools.setTextColor(p.textPrimary)
        moreTools.compoundDrawablesRelative.forEach { it?.mutate()?.setTint(p.accentInk) }
        dismissSheet.setTextColor(p.textPrimary)
        applySheet.background = p.accentPillDrawable(scale, 16f)
        applySheet.setTextColor(p.accentTextColor)
        if (page == Page.MODE) paintChoices()
    }

    fun close(): Boolean {
        if (page == null) return false
        page = null
        views.upcomingPreview.upcomingMedia.removeAllViews()
        views.panelBackdrop.visibility = View.GONE
        views.mainColumn.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        return true
    }

    private fun blocked() = with(repo.uiStateFlow.value) {
        authRequired || authChecking || safetyEvent != null || repo.loadBlockedNow()
    }

    fun invalidateIfStale() {
        if (page == null) return
        if (blocked() || sheetRequest != repo.engageRequestFlow.value || origin != contextKey()) close()
    }

    private fun open(next: Page) {
        sheetRequest = repo.engageRequestFlow.value
        if (blocked()) return
        origin = contextKey()
        owner = repo.uiStateFlow.value.activeUser?.id
        bar = repo.uiStateFlow.value.activeBarMove
        initial = repo.telemetryFlow.value
        weight = initial.targetWeightLb
        modePick = null
        mode = initial.profileMode.lowercase()
        initialReps = repo.setRepCountFlow.value
        reps = initialReps
        page = next
        with(views) {
            upcomingPreview.upcomingMedia.removeAllViews()
            upcomingPreview.root.visibility = visible(next == Page.PREVIEW)
            if (next == Page.PREVIEW) {
                val ui = repo.uiStateFlow.value
                val step = ui.nextStep
                val exercise = ui.nextExercise
                if (step == null || exercise == null) { close(); return }
                val accessory = ui.accessoryFor(exercise, step, ui.nextLifterId)
                val url = host.resolveMediaUrl(ui.serverUrl, exercise.mediaUrl)
                if (url != null) {
                    val demo = MovementPreview(host, host, palette, ui.serverUrl)
                    upcomingPreview.upcomingMedia.addView(demo, -1, -2)
                    demo.demo(url)
                }
                upcomingPreview.previewSummary.text = listOfNotNull(
                    "${exercise.name} · Set ${step.setNumber} of ${step.totalSetsInItem}",
                    step.targetLabel(),
                    "$accessory · ${ArmPositionSets.targetCoords(exercise)}",
                    if (url == null) "Form demo unavailable" else null,
                    step.note ?: exercise.notes
                ).joinToString("\n")
            }
            extraTools.visibility = View.GONE
            moreTools.text = "Settings"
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
            when (next) {
                Page.MODE -> ConsoleMotion.MODE
                Page.PRECISION -> ConsoleMotion.PRECISION
                Page.QUICK -> ConsoleMotion.QUICK
                else -> ConsoleMotion.TRAINING
            }.enter(trainingPanel)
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
        views.weightRange.text = "Weight off · " + BarWeight.shownLimits(weightLimits, activeBarMove).rangeLabel(activeUnit) + if (activeBarMove) "" else " per side"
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
            val assist = id in ModeCombos.ASSISTS
            val title = ModeCombos.label(id)
            button.text = SpannableString("$title\n${descriptions.getValue(id)}").apply {
                setSpan(RelativeSizeSpan(0.78f), title.length + 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(palette.textMuted), title.length + 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            button.isSelected = selected
            val marker = selectionMarker(d, assist, selected)
            button.setCompoundDrawablesRelative(if (assist) null else marker, null, if (assist) marker else null, null)
            button.background = when {
                assist -> null
                selected -> palette.accentMutedDrawable(d, 14f)
                else -> palette.elevatedPillDrawable(d, 14f)
            }
            button.setTextColor(palette.textPrimary)
        }
        views.applySheet.text = "Apply ${ModeCombos.label(mode)}"
    }

    private fun selectionMarker(density: Float, assist: Boolean, selected: Boolean): LayerDrawable {
        fun px(dp: Int) = (density * dp).toInt()
        val height = if (assist) 44 else 28
        val width = if (assist) 92 else height
        val track = GradientDrawable().apply {
            cornerRadius = px(height).toFloat()
            if (assist) setColor(if (selected) palette.accentPrimary else ColorMath.withAlpha(palette.textMuted, 0.35f))
            else setStroke(px(3), if (selected) palette.accentInk else palette.textMuted)
        }
        val dot = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(when {
                assist -> android.graphics.Color.WHITE
                selected -> palette.accentInk
                else -> android.graphics.Color.TRANSPARENT
            })
        }
        val inset = if (assist) 5 else 7
        val travel = width - height
        return LayerDrawable(arrayOf(track, dot)).apply {
            setLayerInset(1, px(inset + if (selected) travel else 0), px(inset),
                px(inset + if (selected) 0 else travel), px(inset))
            setBounds(0, 0, px(width), px(height))
        }
    }

    private fun applyDraft() {
        invalidateIfStale()
        val action = page ?: return
        val now = repo.telemetryFlow.value
        close()
        when (action) {
            Page.PRECISION -> if (initial.targetWeightLb == now.targetWeightLb && weight != initial.targetWeightLb &&
                repo.weightEditorAvailable(host)) {
                repo.enterWeight(weight, owner, bar)
            }
            Page.PREVIEW -> Unit
            Page.MODE -> if (initial.profileMode == now.profileMode && mode != initial.profileMode.lowercase()) {
                val pick = modePick ?: return
                if (mode == draftMode(now.profileMode, pick, canCombine())) repo.setDynamicMode(pick)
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
            else id
    }
}


/** Only use results for the active session and lifter, including after a partner rotation. */
internal fun KioskUiState.currentSetLogs() = recentSessions.firstOrNull { it.id == sessionState.activeSessionId && it.id.isNotBlank() }
    ?.let { session -> session.setLogs.filter { it.userId.ifBlank { session.userId } == sessionState.activeUserId && sessionState.activeUserId == activeUser?.id } }

internal fun KioskUiState.loggedSetLabel(): String {
    val count = if (sessionState.activeSessionId == null) 0 else currentSetLogs()?.size ?: return "Current session"
    return if (count == 1) "1 logged set" else "$count logged sets"
}
