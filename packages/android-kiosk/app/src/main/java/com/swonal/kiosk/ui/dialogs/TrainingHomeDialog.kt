package com.swonal.kiosk.ui.dialogs

import android.os.Bundle
import android.graphics.drawable.GradientDrawable
import com.swonal.kiosk.model.ColorMath
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.swonal.kiosk.R
import com.swonal.kiosk.db.listPrograms
import com.swonal.kiosk.db.localDay
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.ui.MainActivity
import com.swonal.kiosk.ui.ProgramWeekView
import com.swonal.kiosk.ui.StreakFlame
import com.swonal.kiosk.ui.history.HistoryEntry
import com.swonal.kiosk.ui.views.AtmosphericBackdropView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class TrainingHomeDialog : BaseSwonalDialog() {
    companion object {
        const val TAG = "training_home"
        fun forOwner(id: String, profiles: Boolean = false) = TrainingHomeDialog().apply {
            arguments = Bundle().apply { putString("owner", id); putBoolean("profiles", profiles) }
        }
    }

    override val isFullScreen = true
    private val owner get() = requireArguments().getString("owner")
    private val host get() = requireActivity() as MainActivity
    private val scale get() = resources.displayMetrics.density
    private val refresh = MutableStateFlow(0)
    private val profiles by lazy { MutableStateFlow(requireArguments().getBoolean("profiles")) }
    private lateinit var header: LinearLayout
    private lateinit var body: LinearLayout
    private lateinit var status: TextView

    fun refreshPrograms() { refresh.value++ }

    private fun state() = TrainingHome.forLifter(repo.uiStateFlow.value, owner, repo.isWeightCurrentlyEngaged())

    private fun label(value: String, size: Int, color: Int = palette.textPrimary) = TextView(requireContext()).apply {
        text = value
        textSize = size.toFloat()
        typeface = SwonalFonts.sansBold(context)
        setTextColor(color)
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun primary(title: String, action: () -> Unit) = makeAccentButton(title, action).apply {
        minimumHeight = dp(66)
        textSize = 21f
    }

    private fun row() = LinearLayout(requireContext()).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun column() = row().apply { orientation = LinearLayout.VERTICAL }
    private fun LinearLayout.block(child: View, gap: Int = 16) {
        addView(child, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(gap) })
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = requireContext()
        val frame = FrameLayout(context)
        frame.addView(AtmosphericBackdropView(context).apply { applyPalette(palette) })
        val page = column().apply { setPadding(dp(28), dp(22), dp(28), dp(22)) }
        frame.addView(page, -1, -1)
        header = row()
        header.addView(makePillButton("Profiles") { if (state().canBrowse) profiles.value = true }, dp(124), dp(58))
        header.addView(label("Home", 23).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(makePillButton("Settings") {
            if (state() != TrainingHome.CLOSED) host.openHomeSettings()
        }, dp(124), dp(58))
        page.addView(header)
        body = column()
        page.addView(ScrollView(context).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        val footer = row()
        status = label("", 17, palette.textMuted)
        footer.addView(status, LinearLayout.LayoutParams(0, -2, 1f))
        val p = palette
        footer.addView(makePillButton("WEIGHT OFF") {
            repo.disableWeight(reportIfUnanswered = true)
            dismissAllowingStateLoss()
        }.apply {
            textSize = 17f
            typeface = SwonalFonts.interExtraBold(requireContext())
            setTextColor(p.criticalText)
            background = p.criticalBannerDrawable(scale, 12f, interactive = true)
        }, dp(180), dp(58))
        page.block(footer, 10)
        return frame
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        profiles.value = savedInstanceState?.getBoolean("profiles") ?: profiles.value
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { repo.telemetryFlow.collect { if (it.weightEnabled) dismissAllowingStateLoss() } }
                launch { repo.localDaemon.localTelemetry.collect { if (it.weightEnabled) dismissAllowingStateLoss() } }
                launch {
                    repo.uiStateFlow.map { it.hardwareConnected }.distinctUntilChanged().collect {
                        status.text = if (it) "Trainer connected" else "Trainer disconnected"
                    }
                }
                val states = repo.uiStateFlow.map { state() to it.users }.distinctUntilChanged()
                combine(states, repo.setsLoggedFlow, StreakFlame.dayTicks(), refresh, profiles) { state, _, _, _, _ -> state.first }
                    .collectLatest { mode ->
                        if (mode == TrainingHome.CLOSED) {
                            body.removeAllViews()
                            dismissAllowingStateLoss()
                        } else render(mode)
                    }
            }
        }
    }

    private fun valid(mode: TrainingHome) = isResumed && !parentFragmentManager.isStateSaved && state() == mode

    private fun library(route: HomeLibrary, program: HomeProgram? = null, date: Long? = null) {
        if (!isResumed || !state().canBrowse) return
        host.openHomeLibrary(Bundle().apply {
            putString("homeOwner", owner)
            putString("entry", route.name)
            putString("planId", program?.plan?.id)
            if (date != null) putLong("date", date)
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("profiles", profiles.value)
    }

    private fun showProfiles() {
        val users = repo.uiStateFlow.value.users
        val columns = if (users.size > 4) 3 else 2
        body.block(label("Who’s training?", 42).apply { gravity = Gravity.CENTER }, 100)
        users.chunked(columns).forEach { group ->
            val line = row().apply { gravity = Gravity.CENTER }
            group.forEach { user ->
                val accent = ColorMath.parseHexColor(user.accentColor)
                val tile = column().apply {
                    gravity = Gravity.CENTER
                    addView(label(user.name.take(1).uppercase(), 62, ColorMath.getContrastTextColor(accent)).apply {
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
                    }, dp(134), dp(134))
                    block(label(user.name, 24).apply { gravity = Gravity.CENTER }, 14)
                    isFocusable = true
                    setOnClickListener {
                        if (!valid(state()) || !state().canBrowse) return@setOnClickListener
                        if (user.id == owner) profiles.value = false else repo.switchUser(user.id)
                    }
                }
                line.addView(tile, LinearLayout.LayoutParams(0, -2, 1f))
            }
            body.block(line, 50)
        }
    }

    private suspend fun render(mode: TrainingHome) {
        val ui = repo.uiStateFlow.value
        val user = ui.activeUser ?: return
        body.removeAllViews()
        val selecting = profiles.value && mode.canBrowse
        header.visibility = if (selecting) View.GONE else View.VISIBLE
        header.getChildAt(0).visibility = if (mode.canBrowse) View.VISIBLE else View.INVISIBLE
        if (selecting) return showProfiles()
        body.block(label("Welcome back, ${user.name}", 39), 30)
        if (mode == TrainingHome.RESUME) {
            body.block(label(ui.activeTemplateName ?: ui.activeExercise?.name ?: "Training in progress", 26))
            body.block(primary("Return to training") { dismiss() })
            body.block(label("Finish the current workout or leave Work In before choosing another workout.", 18, palette.textMuted))
            return
        }
        val hero = column().apply {
            background = palette.solidSurfaceDrawable(scale, 22f, palette.accentInk)
            setPadding(dp(22), dp(22), dp(22), dp(22))
        }
        body.block(hero, 24)
        hero.addView(label("Loading program…", 20))
        body.block(label("Train your way", 28), 26)
        fun rowOf(vararg cards: View) {
            val line = row()
            cards.forEachIndexed { i, card ->
                line.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) marginStart = dp(14) })
            }
            body.block(line, 14)
        }
        rowOf(tile("Free Lift", "Open session · Full control", R.drawable.ic_dumbbell) {
            if (mode == TrainingHome.FREE_LIFT) dismiss() else library(HomeLibrary.EXERCISES)
        }, tile("Saved routines", "Your custom sessions", R.drawable.ic_star) { library(HomeLibrary.ROUTINES) })
        rowOf(tile("Programs", "Browse training plans", R.drawable.ic_apps) { library(HomeLibrary.PROGRAMS) },
            tile("Workouts", "Choose a session", R.drawable.ic_play) { library(HomeLibrary.WORKOUTS) })
        rowOf(tile("Exercises", "Choose an individual movement", R.drawable.ic_program_dumbbell) { library(HomeLibrary.EXERCISES) })
        val progress = tile("Progress", "Strength and activity", R.drawable.ic_activity) {
            HistoryEntry.show(parentFragmentManager, app)
        }
        if (ui.users.size > 1) rowOf(progress, tile("Work In", "Train with a partner", R.drawable.ic_users) {
            if (repo.workoutScreenMayChange() && repo.uiStateFlow.value.users.size > 1) {
                dismiss()
                host.openHomeWorkIn()
            } else Toast.makeText(context, "Wait for the trainer to confirm weight off", Toast.LENGTH_SHORT).show()
        }) else rowOf(progress)
        loadProgram(hero, user.id, mode)
    }

    private suspend fun loadProgram(hero: LinearLayout, userId: String, mode: TrainingHome) {
        val repository = repo
        val today = localDay(System.currentTimeMillis())
        val program = try {
            withContext(Dispatchers.IO) { HomeProgram.next(repository.localEngine.db.listPrograms(userId), userId, today) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (state() == mode) {
                hero.removeAllViews()
                hero.addView(primary("Could not load program · Retry") { refreshPrograms() })
            }
            return
        }
        if (state() != mode) return
        hero.removeAllViews()
        if (program == null) {
            hero.addView(label("Find your next program", 30))
            hero.block(label("Choose a training plan or start a session below.", 19, palette.textMuted))
            hero.block(primary("Browse programs") { library(HomeLibrary.PROGRAMS) })
            return
        }
        val plan = program.plan
        val live = repo.uiStateFlow.value
        hero.addView(label("YOUR CURRENT PROGRAM", 15, palette.accentInk))
        hero.block(ProgramWeekView(requireContext(), palette, plan, program.dates, today,
            live.templates.filter { it.userId == userId }.associateBy { it.id },
            live.exercises.associate { it.id to it.muscleGroup },
            openProgram = { library(HomeLibrary.PROGRAMS, program) }
        ) { library(HomeLibrary.PROGRAMS, program, it) })
        hero.block(primary("Continue program") { library(HomeLibrary.PROGRAMS, program, program.nextDay) })
    }

    private fun tile(title: String, subtitle: String, icon: Int, action: () -> Unit) = row().apply {
        val mode = state()
        background = palette.elevatedPillDrawable(scale, 18f)
        minimumHeight = dp(132)
        setPadding(dp(18), dp(18), dp(18), dp(18))
        addView(ImageView(context).apply {
            setImageResource(icon)
            setColorFilter(palette.accentInk)
            background = palette.accentMutedDrawable(scale, 14f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }, dp(58), dp(58))
        addView(column().apply {
            setPadding(dp(16), 0, 0, 0)
            addView(label(title, 23))
            block(label(subtitle, 16, palette.textMuted), 5)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        isFocusable = true
        setOnClickListener { if (valid(mode)) action() }
    }
}
