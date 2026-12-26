package com.swonal.kiosk.ui.dialogs

import android.os.Bundle
import android.graphics.Bitmap
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import coil.load
import com.swonal.kiosk.model.ProfilePortraits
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
    private val owner get() = requireArguments().getString("owner")
    private val host get() = requireActivity() as MainActivity
    private val scale get() = resources.displayMetrics.density
    private val refresh = MutableStateFlow(0)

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
        header.addView(makePillButton("Profiles") { if (section == Section.HOME) go(Section.SWITCH) else back() }, dp(176), dp(64))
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
        section = when {
            savedInstanceState == null && requireArguments().getBoolean("switch") -> Section.SWITCH
            savedInstanceState?.getBoolean("profiles") ?: requireArguments().getBoolean("profiles") -> Section.WAKE
            else -> Section.HOME
        }
        dialog?.setOnKeyListener { _,code,event ->
            if (code != android.view.KeyEvent.KEYCODE_BACK) false else {
                if (event.action == android.view.KeyEvent.ACTION_UP) back()
                true
            }
        }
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
                combine(states, repo.setsLoggedFlow, StreakFlame.dayTicks(), refresh) { state, _, _, _ -> state.first }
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
        outState.putBoolean("profiles", section != Section.HOME)
    }

    private enum class Section { WAKE, SWITCH, MANAGE, SIGN_IN, EDIT, PHOTO, HOME }
    private var section = Section.HOME
    private var origin = Section.WAKE
    private var editing: User? = null
    private var name = ""
    private var color = "#00E7EF"
    private var portrait: Bitmap? = null
    private var changedPhoto = false
    private var pendingPhoto: Bitmap? = null
    private var pickedPhoto = false
    private var saving = false
    private val portraits by lazy { ProfilePortraits(requireContext()) }
    private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && section == Section.PHOTO && view != null) {
            val selected = editing
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val bitmap = portraits.read(uri)
                    if (section == Section.PHOTO && editing === selected && state().canBrowse) {
                        pendingPhoto = bitmap
                        pickedPhoto = true
                        refreshPrograms()
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { toast("Could not open that image. Choose another photo.") }
            }
        }
    }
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
            Section.PHOTO -> go(Section.EDIT)
            Section.EDIT -> go(if (editing != null) Section.MANAGE else origin)
            Section.SIGN_IN, Section.MANAGE -> go(origin)
            Section.SWITCH -> go(Section.HOME)
            Section.HOME -> if (state().canBrowse) go(Section.WAKE) else dismiss()
            Section.WAKE -> Unit
        }
    }
    private fun edit(user: User?) {
        if (user == null && section != Section.MANAGE && section != Section.SIGN_IN) origin = section
        editing = user
        name = user?.name.orEmpty()
        color = user?.accentColor ?: "#00E7EF"
        changedPhoto = false
        portrait = null
        go(Section.EDIT)
    }
    private fun select(id: String) {
        val mode = state()
        if (!valid(mode) || !mode.canBrowse || saving) return
        if (id == owner) go(Section.HOME) else repo.switchUser(id)
    }

    private fun avatar(user: User, side: Int, image: Bitmap? = null, changed: Boolean = false): View {
        val accent = ColorMath.parseHexColor(user.accentColor)
        val frame = FrameLayout(requireContext()).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
            clipToOutline = true
        }
        frame.addView(label(user.name.trim().take(1).uppercase().ifEmpty { "+" }, side / 2,
            ColorMath.getContrastTextColor(accent)).apply { gravity = Gravity.CENTER }, -1, -1)
        val photo = ImageView(requireContext()).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        if (changed) photo.setImageBitmap(image)
        else if (user.id.isNotEmpty()) photo.load(portraits.file(user.id)) {
            memoryCachePolicy(coil.request.CachePolicy.DISABLED)
            diskCachePolicy(coil.request.CachePolicy.DISABLED)
        }
        frame.addView(photo, -1, -1)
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
        links.addView(makePillButton("Manage profiles") { origin = section; go(Section.MANAGE) }.apply { textSize = 23f }, dp(290),dp(72))
        links.addView(makePillButton(if (wake) "Sign in" else "Return to selector") {
            origin = section
            go(if (wake) Section.SIGN_IN else Section.WAKE)
        }.apply { textSize = 23f; setTextColor(palette.accentInk) },dp(272),dp(72))
        body.block(links,48)
    }

    private fun addCircle(size: Int) = label("+",size/2,palette.accentInk).apply {
        gravity = Gravity.CENTER
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2),palette.accentInk) }
    }

    private fun profileList() {
        val manage = section == Section.MANAGE
        body.block(label(if (manage) "Manage profiles" else "Welcome back",44),36)
        body.block(label(if (manage) "Choose a profile to edit its name, photo or color." else
            "This gym is unlocked. Choose your household profile to continue.",23,palette.textMuted))
        repo.uiStateFlow.value.users.forEach { user ->
            val item = row().apply {
                background = palette.elevatedPillDrawable(scale,18f)
                setPadding(dp(24),dp(18),dp(24),dp(18))
                addView(avatar(user,112),dp(112),dp(112))
                val copy = column().apply {
                    addView(label(user.name,32))
                    block(label(if (manage) "Edit profile · Change photo" else "Sign in",21,palette.textMuted),4)
                }
                addView(copy,LinearLayout.LayoutParams(0,-2,1f).apply { marginStart = dp(24) })
                addView(label("›",38,palette.accentInk))
                isFocusable = true
                setOnClickListener { if (manage) edit(user) else select(user.id) }
            }
            body.block(item,22)
        }
        body.block(primary("+  Add profile") { edit(null) },26)
    }

    private fun editor() {
        val photoPage = section == Section.PHOTO
        val user = User(editing?.id.orEmpty(),name,accentColor=color)
        body.block(label(if (photoPage) "Choose your photo" else if (editing == null) "Make it yours" else "Edit profile",46),38)
        body.block(label(if (photoPage) "Stored on this console for this profile only." else
            "A profile keeps your history and preferences separate.",24,palette.textMuted))
        body.block(column().apply {
            gravity = Gravity.CENTER
            addView(avatar(user,236,if (photoPage) pendingPhoto else portrait,
                if (photoPage) pickedPhoto else changedPhoto),dp(236),dp(236))
        },52)
        if (photoPage) {
            body.block(makePillButton("Choose an existing photo") {
                try { picker.launch("image/*") }
                catch (_: android.content.ActivityNotFoundException) { toast("No photo picker is installed on this console.") }
            }.apply { minimumHeight = dp(94); textSize = 26f },56)
            body.block(makePillButton("Use initials instead") {
                pendingPhoto = null; pickedPhoto = true; refreshPrograms()
            }.apply { minimumHeight = dp(94); textSize = 26f })
            body.block(primary("Save photo") {
                portrait = pendingPhoto; changedPhoto = pickedPhoto; go(Section.EDIT)
            },52)
            return
        }
        body.block(makePillButton("Change photo") {
            pendingPhoto = portrait; pickedPhoto = changedPhoto; go(Section.PHOTO)
        }.apply { minimumHeight = dp(62); textSize = 23f })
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
        val selectedPhoto = portrait
        val updatePhoto = changedPhoto
        val store = portraits
        val repository = repo
        saving = true
        repository.saveConsoleUser(owner,selected,name,color) { saved ->
            if (!isAdded || view == null) return@saveConsoleUser
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    if (saved == null) return@launch toast("Could not save. Check the profile and retry.")
                    if (updatePhoto) store.save(saved.id,selectedPhoto)
                    saving = false
                    if (!isResumed || !state().canBrowse) return@launch
                    if (selected == null) select(saved.id) else go(Section.MANAGE)
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { editing = saved; toast("Profile saved. Could not save the photo.") }
                finally { saving = false }
            }
        }
    }

    private suspend fun render(mode: TrainingHome) {
        val ui = repo.uiStateFlow.value
        val user = ui.activeUser ?: return
        body.removeAllViews()
        if (!mode.canBrowse) section = Section.HOME
        header.visibility = if (section == Section.WAKE) View.GONE else View.VISIBLE
        val top = header.getChildAt(0) as TextView
        top.visibility = if (mode.canBrowse) View.VISIBLE else View.INVISIBLE
        top.text = if (section == Section.HOME) user.name + "  ⌄" else "‹  Back"
        (header.getChildAt(1) as TextView).text = when (section) {
            Section.SWITCH -> "Profiles"
            Section.MANAGE -> "Manage profiles"
            Section.SIGN_IN -> "Sign in"
            Section.EDIT -> if (editing == null) "Create profile" else "Edit profile"
            Section.PHOTO -> "Profile photo"
            else -> "Home"
        }
        header.getChildAt(2).visibility = if (section == Section.HOME) View.VISIBLE else View.INVISIBLE
        when (section) {
            Section.WAKE, Section.SWITCH -> return showProfiles()
            Section.SIGN_IN, Section.MANAGE -> return profileList()
            Section.EDIT, Section.PHOTO -> return editor()
            Section.HOME -> Unit
        }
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
