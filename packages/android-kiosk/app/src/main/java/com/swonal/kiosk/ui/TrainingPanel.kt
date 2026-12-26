package com.swonal.kiosk.ui

import android.view.View
import com.swonal.kiosk.databinding.ActivityKioskBinding
import com.swonal.kiosk.net.SwonalRepository
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette

/** A sheet confined to the exercise area. The dial and the warning stack are separate siblings. */
internal class TrainingPanel(private val views: ActivityKioskBinding, private val repo: SwonalRepository) {
    private enum class Page(val title: String) {
        SETUP("Resistance, assist & setup"),
        PRECISION("Adjust resistance"),
        QUICK("Quick controls")
    }

    private var page: Page? = null
    private var owner: String? = null
    private var selection = 0L

    init {
        views.modeSelector.setOnClickListener { toggle(Page.SETUP) }
        views.setupSelector.setOnClickListener { toggle(Page.SETUP) }
        views.quickToolsButton.setOnClickListener { toggle(Page.QUICK) }
        views.precisionSelector.setOnClickListener { toggle(Page.PRECISION) }
        views.closeTrainingPanel.setOnClickListener { close() }
    }

    fun style(p: SwonalPalette) {
        val context = views.root.context
        val scale = context.resources.displayMetrics.density
        views.trainingPanel.background = p.solidSurfaceDrawable(scale, 18f)
        views.trainingContext.typeface = SwonalFonts.sansExtraBold(context)
        views.trainingContext.setTextColor(p.textPrimary)
        for (button in listOf(views.modeSelector, views.setupSelector, views.precisionSelector,
            views.quickToolsButton, views.closeTrainingPanel)) {
            button.background = p.elevatedPillDrawable(scale, 14f)
            button.setTextColor(p.accentInk)
            button.typeface = SwonalFonts.sansBold(context)
        }
    }

    fun close(): Boolean {
        if (page == null) return false
        page = null
        views.trainingPanel.visibility = View.GONE
        views.exerciseHeaderCard.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        return true
    }

    fun invalidateIfStale() {
        if (page == null) return
        val ui = repo.uiStateFlow.value
        if (ui.authRequired || ui.authChecking || ui.safetyEvent != null || owner != ui.activeUser?.id ||
            selection != repo.exerciseSelectionGeneration() || repo.isWeightCurrentlyEngaged()) close()
    }

    private fun toggle(next: Page) {
        if (page == next) {
            close()
            return
        }
        val ui = repo.uiStateFlow.value
        if (ui.authRequired || ui.authChecking || ui.safetyEvent != null || repo.isWeightCurrentlyEngaged()) return
        owner = ui.activeUser?.id
        selection = repo.exerciseSelectionGeneration()
        page = next
        views.closeTrainingPanel.text = "${next.title}    ×"
        views.quickTools.visibility = if (next == Page.QUICK) View.VISIBLE else View.GONE
        views.setupCard.visibility = if (next == Page.SETUP) View.VISIBLE else View.GONE
        views.precisionRow.visibility = if (next == Page.PRECISION) View.VISIBLE else View.GONE
        views.exerciseHeaderCard.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        views.trainingPanel.visibility = View.VISIBLE
        views.trainingPanelScroll.scrollTo(0, 0)
    }
}
