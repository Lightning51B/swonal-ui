package com.swonal.kiosk.ui

import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.swonal.kiosk.db.DAY_MS
import com.swonal.kiosk.db.TrainingProgram
import com.swonal.kiosk.db.calendarDays
import com.swonal.kiosk.db.libraryPlanId
import com.swonal.kiosk.db.listPrograms
import com.swonal.kiosk.db.localDay
import com.swonal.kiosk.history.HistoryCalendar
import com.swonal.kiosk.model.WorkoutTemplate
import com.swonal.kiosk.net.SwonalRepository
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** The calendar and the dashboard use the same session-derived dates. */
internal class ProgramStrip(
    private val host: LinearLayout,
    private val repo: SwonalRepository,
    private val palette: () -> SwonalPalette,
    private val open: (String, Long?) -> Unit
) {
    private val context = host.context
    private val scale = context.resources.displayMetrics.density
    private fun dp(n: Int) = (n * scale).toInt()
    private val refresh = MutableStateFlow(0)
    fun invalidate() { refresh.value++ }

    private data class State(val user: String?, val weekStart: Int?, val active: Boolean, val theme: String, val accent: String)
    private data class Model(val state: State, val plan: TrainingProgram, val minutes: Int?, val dates: List<Long>,
                             val today: Long, val first: Long)
    private var current: Model? = null
    private var offset = 0
    private var deferred: Model? = null
    var pending = false
        private set

    suspend fun observe() {
        val states = repo.uiStateFlow.map { ui ->
            State(ui.activeUser?.id?.takeUnless { ui.authRequired }, ui.activeUser?.weekStart,
                ui.sessionState.activeSessionId != null || ui.routineSteps.isNotEmpty(), ui.activeThemeMode, ui.activeAccentHex)
        }.distinctUntilChanged()
        combine(states, repo.setsLoggedFlow, StreakFlame.dayTicks(), refresh) { state, _, _, _ -> state }
            .collectLatest { state ->
                if (state.user != current?.state?.user) {
                    current = null
                    host.visibility = View.GONE
                }
                val result = try {
                    withContext(Dispatchers.IO) { load(state) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (repo.isWeightCurrentlyEngaged()) {
                    pending = true
                    deferred = result
                } else applyModel(result)
            }
    }

    fun applyDeferred() {
        if (pending && repo.workoutScreenMayChange()) applyModel(deferred)
    }

    private suspend fun load(state: State): Model? {
        val user = state.user ?: return null
        val db = repo.localEngine.db
        val plan = db.listPrograms(user).firstOrNull { p -> p.run?.status == "active" && p.completed < p.weeks.sumOf { it.size } } ?: return null
        val now = System.currentTimeMillis()
        val today = localDay(now)
        val first = localDay(HistoryCalendar.startOfWeek(now, TimeZone.getDefault(), HistoryCalendar.resolveWeekStart(state.weekStart)))
        val minutes = if (state.active) null else try {
            val library = db.programLibrary
            val source = library.list().find { libraryPlanId(user, it.id) == (plan.run?.root ?: plan.id) }
            source?.let { library.days(it.id).getOrNull(plan.completed)?.seconds }?.let { (it + 30) / 60 }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) { null }
        return Model(state, plan, minutes, plan.calendarDays(today), today, first)
    }

    private fun applyModel(model: Model?) {
        deferred = null
        pending = false
        if (model?.plan?.id != current?.plan?.id || model?.today != current?.today) offset = 0
        current = model
        host.removeAllViews()
        host.visibility = if (model == null) View.GONE else View.VISIBLE
        if (model != null) draw(model)
    }

    private fun ready(m: Model): Boolean {
        val ui = repo.uiStateFlow.value
        return current === m && !ui.authRequired && ui.activeUser?.id == m.plan.userId && !repo.isWeightCurrentlyEngaged()
    }

    private fun draw(m: Model) {
        val p = palette()
        val plan = m.plan
        val day = plan.completed
        val id = plan.weeks.flatten()[day]
        val week = plan.weeks.runningFold(0) { n, w -> n + w.size }.indexOfFirst { it > day }
        host.removeAllViews()
        host.background = p.surfaceCardDrawable(scale)
        host.setPadding(dp(18), dp(6), dp(18), dp(6))
        fun row() = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            host.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
        fun label(value: String, size: Float, color: Int = p.textPrimary) = TextView(context).apply {
            text = value
            textSize = size
            typeface = SwonalFonts.interBold(context)
            setTextColor(color)
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        fun button(value: String, primary: Boolean = false, action: () -> Unit) =
            label(value, 15f, if (primary) p.accentTextColor else p.textPrimary).apply {
                gravity = Gravity.CENTER
                setPadding(dp(16), 0, dp(16), 0)
                minimumHeight = dp(48)
                background = if (primary) p.accentPillDrawable(scale) else p.elevatedPillDrawable(scale)
                setOnClickListener { if (ready(m)) action() }
            }
        val top = row()
        top.addView(label(plan.name, 21f), LinearLayout.LayoutParams(0, dp(48), 1f))
        top.addView(label("Week $week of ${plan.weeks.size}   ·   ${plan.history.count { !it.skipped }}/${m.dates.size} complete", 15f, p.textMuted))
        if (m.state.active) return
        val first = m.first + 7 * offset
        val previous = first > localDay(plan.createdAtMs)
        val next = first + 7 <= maxOf(m.dates.last(),plan.run?.extras?.values?.maxOrNull() ?: 0L)
        fun move(direction: Int) {
            if (!ready(m) || (direction < 0 && !previous) || (direction > 0 && !next)) return
            offset += direction
            draw(m)
        }
        val strip = object : LinearLayout(context) {
            var down = 0f
            override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) down = event.x
                return event.actionMasked == MotionEvent.ACTION_MOVE && abs(event.x - down) > dp(16)
            }
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_UP && abs(event.x - down) > dp(42))
                    move(if (event.x < down) 1 else -1)
                return true
            }
        }
        host.addView(strip, LinearLayout.LayoutParams(-1, dp(74)))
        fun arrow(direction: Int, enabled: Boolean) {
            strip.addView(label(if (direction < 0) "‹" else "›", 30f).apply {
                gravity = Gravity.CENTER
                contentDescription = if (direction < 0) "Previous week" else "Next week"
                alpha = if (enabled) 1f else 0.25f
                setOnClickListener { move(direction) }
                isEnabled = enabled
            }, LinearLayout.LayoutParams(dp(48), -1))
        }
        arrow(-1, previous)
        val fmt = SimpleDateFormat("EEE d", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }
        for (date in first..first + 6) {
            val slots = m.dates.indices.filter { m.dates[it] == date }
            val done = slots.any { it < day && !plan.history[it].skipped }
            val today = date == m.today
            val status = when {
                done -> "✓ Done"
                slots.any { it < day } -> "Skipped"
                plan.run?.extras?.containsValue(date)==true -> "Extra"
                day in slots -> "Up next"
                slots.isNotEmpty() -> "Workout"
                date < localDay(plan.createdAtMs) || date > m.dates.last() -> "—"
                else -> "Rest"
            }
            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = when {
                    today -> p.accentPillDrawable(scale)
                    done -> p.elevatedPillDrawable(scale, 12f, p.successText)
                    else -> p.elevatedPillDrawable(scale)
                }
                val title = fmt.format(Date(date * DAY_MS))
                addView(label(title, 15f, if (today) p.accentTextColor else p.textPrimary).apply { gravity = Gravity.CENTER })
                addView(label(status, 13f, when {
                    today -> p.accentTextColor
                    done -> p.successText
                    slots.isNotEmpty() -> p.accentInk
                    else -> p.textMuted
                }).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
                contentDescription = "$title, $status"
                if (slots.isNotEmpty() || plan.run?.extras?.containsValue(date)==true) setOnClickListener { if (ready(m)) open(plan.id, date) }
            }
            strip.addView(cell, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        arrow(1, next)
        val ui = repo.uiStateFlow.value
        val tpl = ui.templates.find { it.id == id && it.userId == plan.userId }
        val bottom = row().apply { setPadding(0, dp(6), 0, dp(4)) }
        val summary = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val whenDue = if (m.dates[day] == m.today) (if (plan.run?.remind==true) "Due today" else "Today") else fmt.format(Date(m.dates[day] * DAY_MS))
        if(plan.run?.remind==true && m.dates[day]==m.today+1)
            summary.addView(label("Tomorrow · Workout ${day+1}",14f,p.accentInk))
        summary.addView(label("$whenDue · ${title(tpl, plan.name)}", 18f))
        val items = tpl?.blocks.orEmpty().flatMap { it.items }
        val duration = m.minutes?.let { "   ·   $it min" }.orEmpty()
        summary.addView(label("${items.distinctBy { it.exerciseId }.size} exercises   ·   ${items.sumOf { it.sets }} sets$duration", 14f, p.textMuted))
        bottom.addView(summary, LinearLayout.LayoutParams(0, -2, 1f))
        bottom.addView(button("View program") { open(plan.id, null) })
        bottom.addView(button("Start workout", true) {
            val live = repo.uiStateFlow.value
            if (live.sessionState.activeSessionId == null && live.routineSteps.isEmpty())
                live.templates.find { it.id == id && it.userId == plan.userId }?.let(repo::startWorkoutTemplate)
        }.apply { isEnabled = tpl != null }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(10) })
    }

    private fun title(tpl: WorkoutTemplate?, program: String): String {
        if (tpl == null) return "Workout unavailable"
        if (tpl.description != program || !tpl.name.contains(" · SL")) return tpl.name
        val names = repo.uiStateFlow.value.exercises.associateBy { it.id }
        val groups = tpl.blocks.flatMap { it.items }.mapNotNull { names[it.exerciseId]?.muscleGroup }
            .map { it.substringBefore(" /") }.groupingBy { it }.eachCount()
        return groups.entries.sortedByDescending { it.value }.take(2).joinToString(" & ") { it.key }.ifBlank { tpl.name }
    }
}
