package com.swonal.kiosk.ui.dialogs

import com.swonal.kiosk.ui.PageCrossfade
import com.swonal.kiosk.ui.ConsoleMotion
import com.swonal.kiosk.ui.PressFeedback
import android.os.Bundle
import androidx.core.widget.doAfterTextChanged
import com.swonal.kiosk.model.User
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
import com.swonal.kiosk.ui.StrengthBadge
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
        fun forOwner(id: String, profiles: Boolean = false, switch: Boolean = false) = TrainingHomeDialog().apply {
            arguments = Bundle().apply { putString("owner", id); putBoolean("profiles", profiles); putBoolean("switch", switch) }
        }
    }

    override val isFullScreen = true
    internal var overTraining = false
        private set
    private val owner get() = requireArguments().getString("owner")
    private val host get() = requireActivity() as MainActivity
    private val scale get() = resources.displayMetrics.density
    private val refresh = MutableStateFlow(0)

    private lateinit var profileSlot: android.widget.HorizontalScrollView
    private lateinit var transition: PageCrossfade
    private lateinit var content: LinearLayout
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
        val page = column().apply { setPadding(dp(28), dp(22), dp(28), dp(90)) }
        frame.addView(page, -1, -1)
        transition = PageCrossfade(frame)
        content = column()
        page.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        profileSlot = android.widget.HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        header = row()
        header.addView(FrameLayout(context), LinearLayout.LayoutParams(0,dp(56),1f))
        header.addView(label("Home", 23).apply { gravity = Gravity.CENTER }, dp(110), dp(56))
        header.addView(row().apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL },
            LinearLayout.LayoutParams(0,dp(56),1f))
        content.addView(header)
        body = column()
        content.addView(ScrollView(context).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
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
        // The stop control stays live outside the surface that blends over training.
        return FrameLayout(context).apply {
            addView(frame, -1, -1)
            addView(footer, FrameLayout.LayoutParams(-1, dp(58), Gravity.BOTTOM).apply {
                setMargins(dp(28), 0, dp(28), dp(22))
            })
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        section = when {
            savedInstanceState == null && requireArguments().getBoolean("switch") -> Section.SWITCH
            savedInstanceState?.getBoolean("profiles") ?: requireArguments().getBoolean("profiles") -> Section.WAKE
            else -> Section.HOME
        }
        overTraining = section == Section.HOME && savedInstanceState == null
        if (overTraining) transition.overPreviousWindow(ConsoleMotion.TRAINING)
        dialog?.setOnKeyListener { _,code,event ->
            if (code != android.view.KeyEvent.KEYCODE_BACK) false else {
                if (event.action == android.view.KeyEvent.ACTION_UP) back()
                true
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { host.homeScore.collect { StrengthBadge.show(profileSlot, it, palette) } }
                launch { host.homeStreak.collect { StreakFlame.show(profileSlot, it, palette) } }
                launch { repo.telemetryFlow.collect { if (it.weightEnabled) dismissAllowingStateLoss() } }
                launch { repo.localDaemon.localTelemetry.collect { if (it.weightEnabled) dismissAllowingStateLoss() } }
                launch {
                    repo.uiStateFlow.map { it.hardwareConnected }.distinctUntilChanged().collect {
                        status.text = if (it) "Trainer connected" else "Trainer disconnected"
                    }
                }
                val states = repo.uiStateFlow.map { Triple(state(), it.users, it.sessionState.activeSessionId to it.hardwareConnected) }.distinctUntilChanged()
                combine(states, repo.setsLoggedFlow, StreakFlame.dayTicks(), refresh) { state, _, _, _ -> state.first }
                    .collectLatest { mode ->
                        if (mode == TrainingHome.CLOSED) {
                            transition.clear()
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
        outState.putBoolean("profiles", section != Section.HOME)
    }

    private enum class Section { WAKE, SWITCH, MANAGE, EDIT, HOME }
    private var shownSection: Section? = null
    private var section = Section.HOME

    override fun onDestroyView() {
        transition.clear()
        shownSection = null
        super.onDestroyView()
    }

    private var manageOrigin = Section.WAKE
    private var editOrigin = Section.WAKE
    private var editing: User? = null
    private var name = ""
    private var color = "#00E7EF"
    private var saving = false

    private fun toast(message: String) {
        if (isAdded) Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }
    private fun go(next: Section) {
        if (saving || !state().canBrowse) return
        section = next
        refreshPrograms()
    }
    private fun back() {
        when (section) {
            Section.EDIT -> go(editOrigin)
            Section.MANAGE -> go(manageOrigin)
            Section.SWITCH -> go(Section.HOME)
            Section.HOME -> when {
                overTraining && shownSection == null -> dismiss()
                state().canBrowse -> go(Section.WAKE)
                else -> dismiss()
            }
            Section.WAKE -> Unit
        }
    }
    private fun edit(user: User?) {
        editOrigin = section
        editing = user
        name = user?.name.orEmpty()
        color = user?.accentColor ?: "#00E7EF"
        go(Section.EDIT)
    }
    private fun select(id: String) {
        val mode = state()
        if (!valid(mode) || !mode.canBrowse || saving) return
        if (id == owner) go(Section.HOME) else repo.switchUser(id)
    }

    private fun avatar(user: User, side: Int): View {
        val accent = ColorMath.parseHexColor(user.accentColor)
        val frame = FrameLayout(requireContext()).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
            clipToOutline = true
        }
        frame.addView(label(user.name.trim().take(1).uppercase().ifEmpty { "+" }, side / 2,
            ColorMath.getContrastTextColor(accent)).apply { gravity = Gravity.CENTER }, -1, -1)
        return frame
    }

    private fun showProfiles() {
        val users = repo.uiStateFlow.value.users
        val wake = section == Section.WAKE
        if (wake) {
            body.block(label("Swonal", 34).apply { gravity = Gravity.CENTER }, 0)
            fun clock(pattern: String, size: Int) = android.widget.TextClock(requireContext()).apply {
                format12Hour = pattern
                format24Hour = if (pattern == "h:mm") "HH:mm" else pattern
                textSize = size.toFloat()
                gravity = Gravity.CENTER
                typeface = SwonalFonts.sansBlack(context)
                setTextColor(palette.textPrimary)
            }
            body.block(clock("h:mm", 96), if (users.size <= 2) 62 else 25)
            body.block(clock("EEEE   MMMM  d", 23), 0)
        }
        val columns = if (users.size > 4) 3 else 2
        val side = if (columns == 3) 208 else if (users.size <= 2) 296 else 242
        body.block(label(if (wake) "Who’s training?" else "Switch profile", 49).apply {
            gravity = if (wake) Gravity.CENTER else Gravity.START
        }, if (users.size <= 2) 84 else 38)
        val choices: List<User?> = if (columns == 3) users + listOf(null) else users
        choices.chunked(columns).forEach { group ->
            val line = row().apply { gravity = Gravity.CENTER }
            group.forEach { user ->
                val tile = column().apply {
                    gravity = Gravity.CENTER
                    if (user == null) addView(addCircle(side), dp(side), dp(side))
                    else addView(avatar(user,side),dp(side),dp(side))
                    block(label(user?.name ?: "Add profile", 32).apply { gravity = Gravity.CENTER; maxLines = 2 }, 10)
                    isFocusable = true
                    setOnClickListener { if (user == null) edit(null) else select(user.id) }
                    PressFeedback.attachSingle(this)
                }
                line.addView(tile, LinearLayout.LayoutParams(0,-2,1f))
            }
            body.block(line,36)
        }
        if (columns == 2) body.block(column().apply {
            gravity = Gravity.CENTER
            addView(addCircle(112), dp(112),dp(112))
            block(label("Add profile",25).apply { gravity = Gravity.CENTER },8)
            isFocusable = true
            setOnClickListener { edit(null) }
        },44)
        val links = row().apply { gravity = Gravity.CENTER }
        links.addView(makePillButton("Manage profiles") { manageOrigin = section; go(Section.MANAGE) }.apply { textSize = 23f }, dp(290),dp(72))
        if (!wake) links.addView(makePillButton("Return to selector") { go(Section.WAKE) }.apply {
            textSize = 23f
            setTextColor(palette.accentInk)
        },dp(272),dp(72))
        body.block(links,48)
    }

    private fun addCircle(size: Int) = label("+",size/2,palette.accentInk).apply {
        gravity = Gravity.CENTER
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2),palette.accentInk) }
    }

    private fun profileList() {
        body.block(label("Manage profiles",44),36)
        body.block(label("Choose a profile to edit its name or color.",23,palette.textMuted))
        repo.uiStateFlow.value.users.forEach { user ->
            val item = row().apply {
                background = palette.elevatedPillDrawable(scale,18f)
                setPadding(dp(24),dp(18),dp(24),dp(18))
                addView(avatar(user,112),dp(112),dp(112))
                val copy = column().apply {
                    addView(label(user.name,32))
                    block(label("Edit profile",21,palette.textMuted),4)
                }
                addView(copy,LinearLayout.LayoutParams(0,-2,1f).apply { marginStart = dp(24) })
                addView(label("›",38,palette.accentInk))
                isFocusable = true
                setOnClickListener { edit(user) }
            }
            body.block(item,22)
        }
        body.block(primary("+  Add profile") { edit(null) },26)
    }

    private fun editor() {
        val user = User(editing?.id.orEmpty(),name,accentColor=color)
        body.block(label(if (editing == null) "Make it yours" else "Edit profile",46),38)
        body.block(label("A profile keeps your history and preferences separate.",24,palette.textMuted))
        body.block(column().apply {
            gravity = Gravity.CENTER
            addView(avatar(user,236),dp(236),dp(236))
        },52)
        body.block(label("Display name",22),42)
        body.block(makeInput("Display name",name).apply {
            textSize = 28f
            minimumHeight = dp(76)
            filters = arrayOf(android.text.InputFilter.LengthFilter(40))
            doAfterTextChanged { name = it.toString() }
        })
        body.block(label("Accent color",24),32)
        val colors = row()
        listOf("#00E7EF","#EC0074","#44D6B0","#FFC54A","#B366FA").forEach { value ->
            colors.addView(View(requireContext()).apply {
                contentDescription = "Color $value"
                isFocusable = true
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ColorMath.parseHexColor(value))
                    if (value.equals(this@TrainingHomeDialog.color,true)) setStroke(dp(4),palette.textPrimary)
                }
                setOnClickListener { color = value; refreshPrograms() }
            }, LinearLayout.LayoutParams(dp(75),dp(75)).apply { marginEnd = dp(50) })
        }
        body.block(colors,26)
        body.block(primary(if (editing == null) "Create profile" else "Save changes") { saveProfile() },64)
    }

    private fun saveProfile() {
        if (saving || !state().canBrowse || !isResumed) return
        if (name.isBlank()) return toast("Enter a display name.")
        val selected = editing
        saving = true
        repo.saveConsoleUser(owner,selected,name,color) { saved ->
            saving = false
            if (!isResumed || view == null || !state().canBrowse) return@saveConsoleUser
            if (saved == null) return@saveConsoleUser toast("Could not save. Check the profile and retry.")
            if (selected == null) select(saved.id) else go(Section.MANAGE)
        }
    }

    private fun LinearLayout.tool(name: String, icon: Int = 0, caption: Boolean = false, action: () -> Unit) {
        val button = row().apply {
            gravity = Gravity.CENTER
            contentDescription = name
            isFocusable = true
            background = palette.elevatedPillDrawable(scale, 12f)
            setPadding(dp(10),0,dp(10),0)
            if (icon != 0) addView(ImageView(context).apply {
                setImageResource(icon)
                setColorFilter(palette.accentInk)
            },dp(18),dp(18))
            if (caption) addView(label(name,13).apply {
                if (icon != 0) setPadding(dp(6),0,0,0)
            })
            setOnClickListener { if (isResumed && state() != TrainingHome.CLOSED) action() }
            PressFeedback.attachSingle(this)
        }
        addView(button, LinearLayout.LayoutParams(if (caption) -2 else dp(40),dp(40)).apply {
            if (childCount > 0) marginStart = dp(8)
        })
    }

    private fun homeTools(profile: View, left: FrameLayout, right: LinearLayout, mode: TrainingHome) {
        val ui = repo.uiStateFlow.value
        val actions = row()
        actions.tool("Calendar", caption = true) { host.openHomeTool(R.id.btnCalendar) }
        if (ui.users.size > 1) actions.tool("Work In", R.drawable.ic_users, true) {
            if (repo.workoutScreenMayChange()) {
                dismiss()
                host.openHomeWorkIn()
            }
        }
        val group = row()
        (profileSlot.parent as? ViewGroup)?.removeView(profileSlot)
        profileSlot.removeAllViews()
        if (mode.canBrowse || ui.sessionState.activeSessionId != null) profileSlot.addView(profile, -2, dp(48))
        // Home always has a single active pill, even for a two-person household.
        val single = ui.copy(users = listOfNotNull(ui.activeUser))
        StreakFlame.onPillsRebuilt(profileSlot, single, palette)
        StrengthBadge.onPillsRebuilt(profileSlot, single, palette)
        group.addView(profileSlot, LinearLayout.LayoutParams(0,-2,1f))
        group.addView(actions)
        left.addView(group,-1,-1)
        right.removeAllViews()
        right.tool("Phone",R.drawable.ic_qr_code,true) { host.openHomeTool(R.id.btnCompanionQr) }
        right.tool("Swocial",R.drawable.ic_users) { host.openHomeTool(R.id.btnSwocial) }
        right.tool("History",R.drawable.ic_trophy) { host.openHomeTool(R.id.btnHistory) }
        right.tool("Settings",R.drawable.ic_settings) { host.openHomeSettings() }
        right.tool("Hardware diagnostics") { host.openHomeTool(R.id.btnHardwareStatus) }
        (right.getChildAt(right.childCount - 1) as LinearLayout).addView(View(requireContext()).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (ui.hardwareConnected) palette.accentPrimary else palette.warningText)
            }
        },dp(12),dp(12))
    }

    private suspend fun render(mode: TrainingHome) {
        val ui = repo.uiStateFlow.value
        val user = ui.activeUser ?: return
        if (!mode.canBrowse) section = Section.HOME
        val destination = section
        val session = ui.sessionState.activeSessionId
        val active = mode == TrainingHome.RESUME && session != null
        val hero = column().apply {
            background = palette.solidSurfaceDrawable(scale, 22f, palette.accentInk)
            setPadding(dp(22), dp(22), dp(22), dp(22))
        }
        if (destination == Section.HOME && mode.canBrowse && !active) {
            loadProgram(hero, user.id, mode)
            val live = repo.uiStateFlow.value
            if (section != destination || state() != mode || live.activeUser?.id != user.id ||
                live.sessionState.activeSessionId != session || live.authRequired) return
        }
        val previous = shownSection
        shownSection = section
        if (previous == null && overTraining) {
            // Keep the live workout visible through the program read and first layout.
            transition.ready(content) { state() == mode && repo.workoutScreenMayChange() }
        } else if (previous != section && repo.workoutScreenMayChange()) {
            val motion = when {
                section == Section.WAKE && previous == null -> ConsoleMotion.WAKE
                section == Section.HOME && (previous == null || previous == Section.WAKE || previous == Section.SWITCH) -> ConsoleMotion.PROFILE
                previous == Section.EDIT || previous == Section.MANAGE && section != Section.EDIT || section == Section.WAKE -> ConsoleMotion.BACK
                else -> ConsoleMotion.FORWARD
            }
            if (previous == null) motion.enter(content) else {
                transition.begin(motion)
                transition.ready(content) { state() == mode && repo.workoutScreenMayChange() }
            }
        }
        body.removeAllViews()
        header.visibility = if (section == Section.WAKE) View.GONE else View.VISIBLE
        val top = header.getChildAt(0) as FrameLayout
        fun finish() {
            val live = repo.uiStateFlow.value
            if (!active || !valid(mode) || live.sessionState.activeSessionId != session || !repo.workoutScreenMayChange()) return
            dismiss()
            host.openSessionPage(live, exit = true)
        }
        val tools = header.getChildAt(2) as LinearLayout
        val home = section == Section.HOME
        for (side in listOf<View>(top, tools)) {
            side.layoutParams = LinearLayout.LayoutParams(if (home) 0 else dp(182), dp(56), if (home) 1f else 0f)
        }
        header.getChildAt(1).layoutParams = LinearLayout.LayoutParams(if (home) dp(110) else 0,dp(56),if (home) 0f else 1f)
        top.removeAllViews()
        val control = when (section) {
            Section.HOME -> host.profilePill(user, isActive = true, isTrigger = !active) { go(Section.SWITCH) }
                .apply { isEnabled = !active }
            Section.SWITCH -> makeBackButton("Home", ::back)
            Section.EDIT -> makeBackButton(if (editOrigin == Section.MANAGE) "Manage profiles" else "Profiles", ::back)
            else -> makeBackButton("Profiles", ::back)
        }
        if (home) homeTools(control, top, tools, mode)
        else top.addView(control, -1, -1)
        (header.getChildAt(1) as TextView).text = when (section) {
            Section.SWITCH -> "Profiles"
            Section.MANAGE -> "Manage profiles"
            Section.EDIT -> if (editing == null) "Create profile" else "Edit profile"
            else -> "Home"
        }
        header.getChildAt(2).visibility = if (section == Section.HOME) View.VISIBLE else View.INVISIBLE
        when (section) {
            Section.WAKE, Section.SWITCH -> return showProfiles()
            Section.MANAGE -> return profileList()
            Section.EDIT -> return editor()
            Section.HOME -> Unit
        }
        body.block(label("Welcome back, ${user.name}", 39), 30)
        if (mode == TrainingHome.RESUME && !active) {
            body.block(label(ui.activeTemplateName ?: ui.activeExercise?.name ?: "Training in progress", 26))
            body.block(primary("Return to training") { dismiss() })
            body.block(label("Finish the current workout or leave Work In before choosing another workout.", 18, palette.textMuted))
            return
        }
        body.block(hero, 24)
        if (active) {
            hero.addView(label("IN PROGRESS", 16, palette.accentInk))
            hero.block(label(ui.activeTemplateName ?: ui.activeExercise?.name ?: "Free Lift", 26))
            hero.block(primary("Return to training") { dismiss() })
            hero.block(makePillButton("Finish session", onClick = ::finish).apply {
                minimumHeight = dp(66)
                textSize = 21f
            })
            hero.block(label("Finish this session before starting another workout or switching profiles.", 18, palette.textMuted))
        }
        body.block(label("Train your way", 28), 26)
        fun rowOf(vararg cards: View) {
            val line = row()
            cards.forEachIndexed { i, card ->
                line.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) marginStart = dp(14) })
            }
            body.block(line, 14)
        }
        fun trainingTile(title: String, subtitle: String, icon: Int, action: () -> Unit) =
            tile(title, subtitle, icon) { if (active) finish() else action() }
        rowOf(trainingTile("Free Lift", "Open session · Full control", R.drawable.ic_dumbbell) {
            if (mode == TrainingHome.FREE_LIFT) dismiss() else library(HomeLibrary.EXERCISES)
        }, trainingTile("Saved routines", "Your custom sessions", R.drawable.ic_star) { library(HomeLibrary.ROUTINES) })
        rowOf(trainingTile("Programs", "Browse training plans", R.drawable.ic_apps) { library(HomeLibrary.PROGRAMS) },
            trainingTile("Workouts", "Choose a session", R.drawable.ic_play) { library(HomeLibrary.WORKOUTS) })
        rowOf(trainingTile("Exercises", "Choose an individual movement", R.drawable.ic_program_dumbbell) { library(HomeLibrary.EXERCISES) })
        val progress = tile("Progress", "Strength and activity", R.drawable.ic_activity) {
            HistoryEntry.show(parentFragmentManager, app)
        }
        if (ui.users.size > 1) rowOf(progress, trainingTile("Work In", "Train with a partner", R.drawable.ic_users) {
            if (repo.workoutScreenMayChange() && repo.uiStateFlow.value.users.size > 1) {
                dismiss()
                host.openHomeWorkIn()
            } else Toast.makeText(context, "Wait for the trainer to confirm weight off", Toast.LENGTH_SHORT).show()
        }) else rowOf(progress)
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
        PressFeedback.attachSingle(this)
    }
}
