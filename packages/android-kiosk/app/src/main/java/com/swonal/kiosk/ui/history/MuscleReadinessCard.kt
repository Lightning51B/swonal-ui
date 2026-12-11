package com.swonal.kiosk.ui.history

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.swonal.kiosk.db.history.muscleReadiness
import com.swonal.kiosk.history.MuscleReadiness
import com.swonal.kiosk.model.ColorMath
import com.swonal.kiosk.model.Units
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The same absolute exposure bands used by the Companion dashboard. */
internal enum class ReadinessLoad(val label: String) {
    NONE("No mapped load"),
    LOWER("Lower load"),
    MODERATE("Moderate load"),
    HIGHER("Higher load");

    fun color(palette: SwonalPalette): Int = when (this) {
        NONE -> ColorMath.withAlpha(palette.textMuted, 0.52f)
        LOWER -> palette.successText
        MODERATE -> palette.warningText
        HIGHER -> palette.criticalText
    }

    companion object {
        fun from(exposure: Double): ReadinessLoad = when {
            exposure >= 3 -> HIGHER
            exposure >= 1 -> MODERATE
            exposure > 0 -> LOWER
            else -> NONE
        }
    }
}

internal class ReadinessDashboard(val estimate: MuscleReadiness.Estimate) {
    val recent = estimate.muscles.filter { it.recentExposure > 0 }.sortedByDescending { it.recentExposure }
    val byGroup = estimate.muscles.associateBy { it.group }
    val loads = recent.associate { it.group to ReadinessLoad.from(it.recentExposure) }
    val weightedSets = estimate.muscles.sumOf { it.weightedSets }
    val mostTrained = estimate.muscles.maxByOrNull { it.weightedSets }
    val higher = recent.firstOrNull { loads[it.group] == ReadinessLoad.HIGHER }
    val lighter = recent.lastOrNull { it.group in RECOMMENDABLE && loads[it.group] == ReadinessLoad.LOWER }

    private companion object {
        val RECOMMENDABLE = setOf(
            "Pecs", "Lats", "Quads", "Glutes", "Hamstrings", "Calves", "Chest", "Back", "Legs", "Legs / Posterior"
        )
    }
}

/** Current readiness for the History lifter. Period filters and workout start times belong to the summary below. */
internal class MuscleReadinessCard(private val host: HistoryHost, private val lifterId: String) {
    private val ctx = host.context
    private val p = host.palette
    private val density = ctx.resources.displayMetrics.density
    private val dates = SimpleDateFormat("MMM d", Locale.getDefault())
    private val numbers = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }
    private val detail = text("", 14, p.textMuted)
    private val status = text("Loading muscle recovery…", 14, p.textMuted).apply {
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val stats = column()
    private val table = column()
    private val insight = column()
    private val choices = LinearLayout(ctx)
    private val picker = HorizontalScrollView(ctx).apply {
        isFillViewport = false
        visibility = View.GONE
        addView(choices)
    }
    private val map = BodyMapView(ctx, p, ::choose)
    private val dashboardContent = column().apply { visibility = View.GONE }
    private val rowSelection = mutableListOf<Pair<String, TextView>>()
    private var dashboard: ReadinessDashboard? = null
    private var selection: String? = null

    val view: View = column().apply {
        background = p.surfaceCardDrawable(density, 16f)
        setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(16))
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = host.dp(16) }
        addView(text("Muscle Recovery & Readiness", 22, bold = true).apply {
            ViewCompat.setAccessibilityHeading(this, true)
        })
        addView(text("Muscle load from the last 72 hours, with a seven-day training summary.", 14, p.textMuted))
        addView(status)
        addView(dashboardContent)
    }

    init {
        dashboardContent.append(stats)
        dashboardContent.append(action("Inspect a muscle") {
            picker.visibility = if (picker.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        })
        BodyMapPaths.MUSCLES.sorted().forEach { muscle ->
            choices.addView(action(muscle) {
                choose(muscle)
                picker.visibility = View.GONE
            })
        }
        dashboardContent.addView(picker)
        dashboardContent.addView(detail)
        dashboardContent.append(map)
        dashboardContent.append(legend())
        dashboardContent.append(table)
        dashboardContent.append(insight)
        dashboardContent.append(text(
            "Recent load fades over 72 hours. Broad tags on custom exercises stay in the table.",
            13, p.textMuted
        ))
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            private var refreshJob: Job? = null

            override fun onViewAttachedToWindow(v: View) {
                val owner = v.findViewTreeLifecycleOwner() ?: return
                refreshJob = host.scope.launch {
                    owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while (true) {
                            refresh()
                            delay(60_000L)
                        }
                    }
                }
            }

            override fun onViewDetachedFromWindow(v: View) {
                refreshJob?.cancel()
                refreshJob = null
            }
        })
    }

    private suspend fun refresh() {
        val data = try {
            withContext(Dispatchers.IO) {
                ReadinessDashboard(host.repo.localDb.muscleReadiness(lifterId, System.currentTimeMillis()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            status.text = if (dashboard == null) "Couldn’t load muscle recovery. Retrying shortly."
                else "Couldn’t refresh muscle recovery. Showing the last result."
            status.visibility = View.VISIBLE
            return
        }
        dashboard = data
        status.visibility = View.GONE
        dashboardContent.visibility = View.VISIBLE
        renderStats(data)
        renderTable(data)
        renderRecommendation(data)
        selectGroup(selection ?: data.recent.firstOrNull()?.group)
    }

    private fun renderStats(data: ReadinessDashboard) {
        val ui = host.repo.uiStateFlow.value
        val unit = ui.users.firstOrNull { it.id == lifterId }?.weightUnit ?: ui.activeUnit
        val volume = numbers.format(Units.formatDisplayWeight(data.estimate.volumeLb, unit))
        val values = listOf(
            "Recent muscle load" to "${data.recent.size} groups",
            "Training load (7D)" to "${numbers.format(data.weightedSets)} weighted sets",
            "Volume (7D)" to "$volume ${if (Units.isKg(unit)) "kg" else "lb"}",
            "Most trained (7D)" to (data.mostTrained?.group ?: "—")
        )
        stats.removeAllViews()
        values.chunked(2).forEach { pair ->
            val row = LinearLayout(ctx)
            pair.forEach { (label, value) ->
                row.addView(column().apply {
                    background = p.elevatedPillDrawable(density, 10f, interactive = false)
                    setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8))
                    addView(text(label, 13, p.textMuted))
                    addView(text(value, 17, bold = true))
                }, LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(host.dp(3), host.dp(3), host.dp(3), host.dp(3)) })
            }
            stats.addView(row)
        }
    }

    private fun renderTable(data: ReadinessDashboard) {
        table.removeAllViews()
        rowSelection.clear()
        table.addView(text("Recent muscle load · last 72 hours", 16, bold = true))
        if (data.recent.isEmpty()) table.addView(text("No recent muscle load.", 14, p.textMuted))
        data.recent.forEach { muscle ->
            val load = data.loads.getValue(muscle.group)
            val label = text(
                "${muscle.group} · ${numbers.format(muscle.recentWeightedSets)} sets · ${load.label}\n" +
                    "Last trained ${dates.format(Date(muscle.lastTrainedMs))}",
                14
            ).apply {
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = host.dp(48)
                setPadding(host.dp(12), 0, host.dp(12), 0)
                isFocusable = true
                setOnClickListener { choose(muscle.group) }
            }
            table.append(label, gap = 4)
            rowSelection += muscle.group to label
        }
    }

    private fun renderRecommendation(data: ReadinessDashboard) {
        val lighter = data.lighter
        insight.removeAllViews()
        insight.addView(text("Training recommendation", 16, bold = true))
        if (lighter != null) {
            val higher = data.higher?.let { "${it.group} has higher recent load. " }.orEmpty()
            insight.addView(text("$higher${lighter.group} has lower recent load in your logged sets.", 14, p.textMuted))
            insight.addView(action("Review ${lighter.group}") { choose(lighter.group) })
        } else {
            val message = if (data.recent.isEmpty()) "Muscle load appears here after a set is logged."
                else "Use the muscle map to compare recent load before planning your next session."
            insight.addView(text(message, 14, p.textMuted))
        }
    }

    private fun choose(group: String) {
        selection = group
        selectGroup(group)
    }

    private fun selectGroup(group: String?) {
        val data = dashboard ?: return
        val muscle = data.byGroup[group]
        detail.text = when {
            group == null -> ""
            muscle == null -> "$group · No mapped load in the last 72 hours"
            else -> "$group · Last trained ${dates.format(Date(muscle.lastTrainedMs))}" +
                if (muscle.inferredSets > 0) " · Includes sets attributed from the workout owner" else ""
        }
        detail.visibility = if (group == null) View.GONE else View.VISIBLE
        map.showLoads(data.loads, group)
        rowSelection.forEach { (name, row) ->
            row.isSelected = name == group
            row.background = p.elevatedPillDrawable(
                density, 8f, strokeColor = if (row.isSelected) p.accentInk else p.borderSubtle
            )
            row.setTextColor(if (row.isSelected) p.accentInk else p.textPrimary)
        }
    }

    private fun legend() = column().apply {
        ReadinessLoad.values().toList().chunked(2).forEach { pair ->
            addView(LinearLayout(ctx).apply {
                pair.forEach { load ->
                    addView(text(load.label, 13, p.textMuted).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        val dot = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(load.color(p))
                            setBounds(0, 0, host.dp(10), host.dp(10))
                        }
                        setCompoundDrawablesRelative(dot, null, null, null)
                        compoundDrawablePadding = host.dp(8)
                    }, LinearLayout.LayoutParams(0, WRAP, 1f))
                }
            })
        }
    }

    private fun action(label: String, run: () -> Unit) = text(label, 14, p.accentInk, bold = true).apply {
        minimumHeight = host.dp(48)
        gravity = Gravity.CENTER_VERTICAL
        setPadding(host.dp(12), 0, host.dp(12), 0)
        background = p.elevatedPillDrawable(density, 8f)
        isFocusable = true
        setOnClickListener { run() }
    }

    private fun text(label: String, size: Int, color: Int = p.textPrimary, bold: Boolean = false) =
        TextView(ctx).apply {
            text = label
            textSize = size.toFloat()
            setTextColor(color)
            typeface = if (bold) SwonalFonts.interBold(ctx) else SwonalFonts.interSemiBold(ctx)
        }

    private fun column() = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

    private fun LinearLayout.append(child: View, gap: Int = 10) {
        addView(child, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = host.dp(gap) })
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
