package com.swonal.kiosk.ui.dialogs

import com.swonal.kiosk.ui.PageLoading
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import com.swonal.kiosk.ui.views.LoadingIndicator
import com.swonal.kiosk.ui.views.ExerciseBrowser
import com.swonal.kiosk.ui.views.FormDemoImage
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.swonal.kiosk.ui.MainActivity
import com.swonal.kiosk.ui.views.ArmGuidePair
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.lifecycleScope
import com.swonal.kiosk.R
import com.swonal.kiosk.ui.ProgramWeekView
import com.swonal.kiosk.ui.ProgramWeek
import com.swonal.kiosk.ui.programWorkoutName
import com.swonal.kiosk.db.ProgramRun
import com.swonal.kiosk.db.ShelfEdit
import com.swonal.kiosk.db.ProgramShelf
import com.swonal.kiosk.db.shelfFilters
import com.swonal.kiosk.db.shelfFilterKey
import com.swonal.kiosk.db.DAY_MS
import com.swonal.kiosk.db.calendarDays
import com.swonal.kiosk.db.localDay
import com.swonal.kiosk.db.LibraryWorkout
import com.swonal.kiosk.ui.views.MovementPreview
import com.swonal.kiosk.ui.views.PreviewMove
import com.swonal.kiosk.ui.views.WorkoutBrowser
import com.swonal.kiosk.ui.views.WorkoutCard
import com.swonal.kiosk.db.LibraryDay
import com.swonal.kiosk.db.LibraryProgram
import com.swonal.kiosk.db.standaloneWorkout
import com.swonal.kiosk.db.TrainingProgram
import com.swonal.kiosk.db.createProgram
import com.swonal.kiosk.db.currentProgramTemplate
import com.swonal.kiosk.db.enrollLibraryProgram
import com.swonal.kiosk.db.libraryPlanId
import com.swonal.kiosk.db.history.strengthReportFor
import com.swonal.kiosk.db.history.muscleReadiness
import com.swonal.kiosk.db.interruptedSession
import com.swonal.kiosk.db.ProgramChange
import com.swonal.kiosk.db.changeProgram
import com.swonal.kiosk.db.deleteProgram
import com.swonal.kiosk.db.state
import com.swonal.kiosk.db.compatibleWith
import com.swonal.kiosk.db.listPrograms
import com.swonal.kiosk.model.AccessoryCatalog
import com.swonal.kiosk.model.ArmPositionSets
import com.swonal.kiosk.model.BarWeight
import com.swonal.kiosk.model.ColorMath
import com.swonal.kiosk.model.Exercise
import com.swonal.kiosk.model.RoutineCopy
import com.swonal.kiosk.model.RoutineListOrder
import com.swonal.kiosk.model.RoutineSort
import com.swonal.kiosk.model.SwonalJson
import com.swonal.kiosk.model.Units
import com.swonal.kiosk.model.UnknownExerciseException
import com.swonal.kiosk.model.WorkoutBlock
import com.swonal.kiosk.model.WorkoutTemplate
import com.swonal.kiosk.model.RoutineStep
import com.swonal.kiosk.net.KioskUiState
import com.swonal.kiosk.theme.SwonalFonts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Native Routines & Exercises Workout Library Dialog matching `KioskView.tsx`:
 * - Supports filtering routines by Active Lifter, All Lifters, or any individual household member
 * - Uses `elevatedPillDrawable` cards for crisp Light Mode contrast and matched row heights
 * - Sorts routines (Newest, Recently done, Name A-Z; remembered on this device) and archives them:
 *   archived routines leave the main list for the Archived view, where they can still be started
 *   or restored (their history is untouched)
 * - Copies a routine to another lifter, or duplicates it for its own lifter, from an inline panel:
 *   the steps and weights as they are, without the schedule or history
 */
class WorkoutLibraryDialog : BaseSwonalDialog() {

    private val fromLift get() = arguments?.getBoolean("fromLift") == true
    private val homeOwner get() = arguments?.getString("homeOwner")
    override val isFullScreen get() = homeOwner != null
    private var initialEntry: String? = null
    private var catalogParent = CatalogParent.MY_PROGRAMS

    private fun returnToLift() {
        if (homeOwner != null) {
            (parentFragmentManager.findFragmentByTag(TrainingHomeDialog.TAG) as? TrainingHomeDialog)
                ?.dismissAllowingStateLoss()
        }
        dismiss()
    }

    override val maxDialogWidthDp: Int = 680
    override val dismissKeyboardOnOutsideTap = true

    private fun searchInput(hint: String, initial: String = "") = makeInput(hint, initial).apply {
        imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        setOnEditorActionListener { _, action, event ->
            val enter = event?.keyCode == android.view.KeyEvent.KEYCODE_ENTER
            if (enter || action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH ||
                action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                dismissKeyboard(this)
                true
            } else false
        }
    }


    private var showingDay = false
    private var renderedProgramUserId: String? = null
    private var renderedProgramLocked = false
    private var recoveryAction: Pair<String, View>? = null
    private var highLoad = emptyList<String>()
    private var scores = emptyList<com.swonal.kiosk.strength.StrengthPoint>()
    private var shelfMode="Recommended"
    private var shelfUser=""
    private var libraryStars=emptySet<String>()
    private var recentPrograms=emptyList<String>()
    private var enrollmentHistory=emptyList<TrainingProgram>()

    private var shelfSave: kotlinx.coroutines.Job? = null
    private var shelfWatch: kotlinx.coroutines.Job? = null

    private fun saveShelf(edit: ShelfEdit) {
        shelfSave = repo.saveProgramShelf(shelfUser, edit, shelfSave)
    }

    private fun watchShelf(anchor: View, redraw: () -> Unit) {
        shelfWatch?.cancel()
        val user = shelfUser
        shelfWatch = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    kotlinx.coroutines.delay(1500)
                    if (!anchor.isAttachedToWindow || repo.uiStateFlow.value.activeUser?.id != user) break
                    if (repo.uiStateFlow.value.authRequired) continue
                    val pending = shelfSave
                    pending?.join()
                    val shelf = try {
                        repo.programShelf(user)
                    } catch (e: CancellationException) { throw e } catch (_: Exception) { continue }
                    if (!anchor.isAttachedToWindow || user != shelfUser || pending !== shelfSave ||
                        repo.uiStateFlow.value.activeUser?.id != user || repo.uiStateFlow.value.authRequired) continue
                    val labels = shelf.labels()
                    if (libraryStars != shelf.stars.toSet() || recentPrograms != shelf.recent || !programFilters.contentEquals(labels)) {
                        applyShelf(shelf)
                        redraw()
                    }
                }
            }
        }
    }

    private fun applyShelf(shelf: ProgramShelf) {
        shelf.labels().copyInto(programFilters)
        libraryStars = shelf.stars.toSet()
        recentPrograms = shelf.recent
    }

    private var programQuery = ""
    private var programInitial: String? = null
    private var listMode = false
    private var sortMode = ""
    private var resultPosition = 0
    private var resultOffset = 0
    private var searchIndex: ProgramSearch? = null
    private var workoutBack: (() -> Unit)? = null
    private var libraryHeading: TextView? = null
    private var libraryBack: TextView? = null
    private lateinit var transition: PageLoading
    override val preparingPage get() = isFullScreen && ::transition.isInitialized && transition.waiting

    private fun beginPage(status: String) {
        if (isFullScreen && repo.workoutScreenMayChange()) transition.begin(status)
    }

    private fun pageReady() {
        if (preparingPage) transition.ready { isAdded && canBrowse(repo.uiStateFlow.value) }
    }

    private lateinit var libraryFrame: FrameLayout
    private var catalogJob: kotlinx.coroutines.Job? = null

    private fun closeCatalog() {
        (dialog?.currentFocus as? android.widget.EditText)?.let { dismissKeyboard(it) }
        catalogJob?.cancel()
        if (libraryFrame.childCount < 2) return
        restorePreview = null
        previewOrigin = 0
        libraryFrame.removeViews(1,libraryFrame.childCount-1)
        libraryFrame.getChildAt(0).visibility = View.VISIBLE
        if (isFullScreen) return
        val metrics = resources.displayMetrics
        dialog?.window?.setLayout(dp(maxDialogWidthDp).coerceAtMost((metrics.widthPixels * .92f).toInt()), -2)
    }

    private val programFilters = Array(8) { "" }
    private var selectedTab = 0 // 0 = Routines, 1 = Exercises, 2 = Programs
    private var selectedLifterFilter: String = "ACTIVE" // "ACTIVE", "ALL", or specific userId
    private var showArchived = false
    private var searchQuery = ""
    private var selectedMuscle = "ALL"
    private var selectedAccessory = "ALL"
    private val expandedGroups = mutableSetOf<String>()
    /** The routine whose copy panel shows in the Routines tab; null = the routine list. */
    private var copySourceId: String? = null
    /** A copy is being written: further copy taps are ignored until it finishes. */
    private var copyInFlight = false

    private lateinit var tabPrograms: TextView
    private lateinit var tabRoutines: TextView
    private lateinit var tabExercises: TextView
    private lateinit var contentContainer: LinearLayout

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ui = repo.uiStateFlow.value
        initialEntry = arguments?.getString("entry")
        selectedTab = when (initialEntry) {
            HomeLibrary.EXERCISES.name -> 1
            HomeLibrary.WORKOUTS.name, HomeLibrary.PROGRAMS.name -> 2
            else -> if (arguments?.getBoolean("calendar") == true) 2 else 0
        }
        showingDay = arguments?.containsKey("date") == true
        val root = createCardRoot(18)
        if (!isFullScreen) root.addView(createDialogHeader("Workout Library"))

        val tabRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        tabRoutines = makePillButton(routinesTabLabel(), active = true) {
            selectedTab = 0
            copySourceId = null
            renderContent()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) }
        }
        tabExercises = makePillButton("Free Lift Catalog (${ui.exercises.size})", active = false) {
            selectedTab = 1
            copySourceId = null
            renderContent()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
        }
        tabRow.addView(tabRoutines)
        tabRow.addView(tabExercises)
        tabPrograms = makePillButton("Programs") {
            selectedTab = 2
            renderContent()
        }
        tabRow.addView(tabPrograms, LinearLayout.LayoutParams(0, dp(48), 0.75f).apply { marginStart = dp(8) })
        if (isFullScreen) {
            libraryBack = makeBackButton(if (fromLift) "Free Lift" else "Home") {
                workoutBack?.invoke() ?: dismiss()
            }
            root.addView(libraryBack, -2, dp(64))
            if (arguments?.getString("planId") == null) {
                libraryHeading = pageTitle(when(initialEntry) {
                    HomeLibrary.EXERCISES.name -> "Exercise library"
                    HomeLibrary.WORKOUTS.name -> "Choose a workout"
                    HomeLibrary.PROGRAMS.name -> "Explore programs"
                    else -> "Your routines"
                },40)
                root.addView(libraryHeading)
            }
        } else root.addView(tabRow)

        contentContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        if (isFullScreen) {
            root.addView(android.widget.ScrollView(requireContext()).apply { addView(contentContainer) },
                LinearLayout.LayoutParams(-1, 0, 1f))
        } else root.addView(wrapScrollable(contentContainer, 720))

        libraryFrame = FrameLayout(requireContext()).apply { addView(root, -1, if (isFullScreen) -1 else -2) }
        if (isFullScreen) {
            transition = PageLoading(libraryFrame, palette)
            transition.begin(when (initialEntry) {
                HomeLibrary.EXERCISES.name -> "Loading exercises…"
                HomeLibrary.PROGRAMS.name -> "Loading programs…"
                HomeLibrary.WORKOUTS.name -> "Loading workouts…"
                else -> "Loading routines…"
            })
        }
        renderContent()
        if (selectedTab != 2) pageReady()
        return if (isFullScreen) transition.surface else libraryFrame
    }

    private fun renderContent() {
        clearWorkoutNavigation()
        browser?.stopDemo()
        browser = null
        recoveryAction = null
        closeCatalog()
        searchIndex = null
        val p = palette
        val d = resources.displayMetrics.density
        tabRoutines.text = routinesTabLabel()
        tabRoutines.background = if (selectedTab == 0) p.accentPillDrawable(d, 10f) else p.elevatedPillDrawable(d, 10f)
        tabRoutines.setTextColor(if (selectedTab == 0) p.accentTextColor else p.textPrimary)
        tabExercises.background = if (selectedTab == 1) p.accentPillDrawable(d, 10f) else p.elevatedPillDrawable(d, 10f)
        tabExercises.setTextColor(if (selectedTab == 1) p.accentTextColor else p.textPrimary)

        contentContainer.removeAllViews()
        tabPrograms.background = if (selectedTab == 2) p.accentPillDrawable(d, 10f) else p.elevatedPillDrawable(d, 10f)
        tabPrograms.setTextColor(if (selectedTab == 2) p.accentTextColor else p.textPrimary)
        when (selectedTab) {
            0 -> renderRoutinesTab()
            1 -> renderExercisesTab()
            else -> renderPrograms()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        dialog?.setOnKeyListener { _,key,event ->
            val inCatalog = libraryFrame.childCount == 2 && previewOrigin == 0 && selectedTab == 2 && workoutBack == null
            if (key != android.view.KeyEvent.KEYCODE_BACK || (!isFullScreen && !inCatalog)) false
            else if (inCatalog) {
                // Calendar hosts the same catalog in a regular dialog.
                if (event.action == android.view.KeyEvent.ACTION_UP) backFromCatalog()
                true
            } else if (preparingPage) {
                if (event.action == android.view.KeyEvent.ACTION_UP) dismiss()
                true
            } else if (libraryFrame.childCount == 1) {
                if (workoutBack != null) {
                    if (event.action == android.view.KeyEvent.ACTION_UP) workoutBack?.invoke()
                    true
                } else if (browser?.inGroup != true) {
                    if (event.action == android.view.KeyEvent.ACTION_UP) dismiss()
                    true
                } else {
                    if (event.action == android.view.KeyEvent.ACTION_UP) browser?.allGroups()
                    true
                }
            } else {
                if (event.action == android.view.KeyEvent.ACTION_UP) closePage()
                true
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { repo.telemetryFlow.collect {
                    if (it.weightEnabled) dismissAllowingStateLoss() else refreshRecoveryAction()
                } }
                launch { repo.localDaemon.localTelemetry.collect {
                    if (it.weightEnabled) dismissAllowingStateLoss() else refreshRecoveryAction()
                } }
                launch { repo.uiStateFlow.collect {
                    if (isFullScreen && (!canBrowse(it) || it.safetyEvent != null)) {
                        transition.clear()
                        dismissAllowingStateLoss()
                        return@collect
                    }
                    refreshRecoveryAction()
                    refreshProgramOwner()
                } }
                launch { repo.localDaemon.connected.collect { refreshRecoveryAction() } }
                // Freshness can expire or recover without a distinct UI/telemetry value.
                launch {
                    while (isActive) {
                        refreshRecoveryAction()
                        delay(250L)
                    }
                }
                if (repo.isWeightCurrentlyEngaged()) dismissAllowingStateLoss()
            }
        }
    }

    private fun clearWorkoutNavigation() {
        workoutBack = null
        libraryHeading?.visibility = View.VISIBLE
        libraryBack?.text = if (fromLift) "Free Lift" else "Home"
        libraryBack?.setPadding(0,0,0,0)
    }

    override fun onDestroyView() {
        if (::transition.isInitialized) transition.clear()
        restorePreview = null
        libraryBack = null
        libraryHeading = null
        clearWorkoutNavigation()
        browser?.stopDemo()
        browser = null
        recoveryAction = null
        if (isFullScreen) {
            (parentFragmentManager.findFragmentByTag(TrainingHomeDialog.TAG) as? TrainingHomeDialog)?.refreshPrograms()
        }
        super.onDestroyView()
    }

    private fun refreshProgramOwner() {
        if (selectedTab != 2 || !isAdded || repo.isWeightCurrentlyEngaged()) return
        val state = repo.uiStateFlow.value
        if (renderedProgramUserId != state.activeUser?.id || renderedProgramLocked != state.authRequired) {
            // Replacing the host also invalidates in-flight callbacks for the old lifter.
            shelfWatch?.cancel()
            if (renderedProgramUserId != state.activeUser?.id) showingDay = false
            renderContent()
        }
    }

    private fun canRecover(userId: String): Boolean {
        val state = repo.uiStateFlow.value
        return state.activeUser?.id == userId && !state.authRequired && !state.authChecking &&
            !state.sessionState.partnerModeEnabled && state.sessionState.activeSessionId == null &&
            state.routineSteps.isEmpty() && repo.workoutScreenMayChange()
    }

    private fun refreshRecoveryAction() {
        val (userId, button) = recoveryAction ?: return
        // A weight-on frame dismisses the dialog; don't relayout it on that transition.
        if (!button.isAttachedToWindow || repo.isWeightCurrentlyEngaged()) return
        val eligible = canRecover(userId)
        if (button.isEnabled != eligible) {
            button.isEnabled = eligible
            button.alpha = if (eligible) 1f else 0.5f
        }
    }

    private fun LinearLayout.programRow(child: View) {
        child.minimumHeight = maxOf(child.minimumHeight,dp(if (isFullScreen) 64 else 48))
        addView(child, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    }

    private fun programCalendar(
        plan: TrainingProgram,
        templates: Map<String, WorkoutTemplate>,
        initialDay: Long? = null,
        resumeId: String? = null,
        bindPicker: (ProgramWeekView) -> Unit = {}
    ): LinearLayout {
        val panel = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        val preview = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        val today = localDay(System.currentTimeMillis())
        val dates = plan.calendarDays(today)
        val ids = plan.weeks.flatten()
        val exercises = repo.uiStateFlow.value.exercises.associateBy { it.id }
        val picker = ProgramWeekView(requireContext(), palette, plan, dates, today, templates,
            exercises.mapValues { it.value.muscleGroup }, initialDay,
            onSelection = { preview.removeAllViews() }
        ) { day ->
            val next = templates[plan.nextActiveTemplateId()]
            if (isFullScreen && initialDay == null && next != null && dates.getOrNull(plan.completed) == day) {
                preview(next, plan, resumeId)
            } else if (preview.childCount > 0) {
                preview.removeAllViews()
            } else {
                fun show(id: String?, history: List<String>?) {
                    val tpl = templates[id]
                    val steps = history ?: tpl?.blocks.orEmpty().flatMap { it.items }.map {
                        exercises[it.exerciseId]?.name ?: "Unavailable"
                    }.distinct()
                    preview.addView(makeCardHeading(tpl?.name ?: "Unavailable", steps.joinToString(" · ")))
                }
                for ((key, date) in plan.state.extras) if (date == day) show(plan.state.extraTemplates[key], null)
                for (i in dates.indices) if (dates[i] == day) show(ids[i], plan.history.getOrNull(i)?.exercises)
            }
        }
        bindPicker(picker)
        panel.addView(picker)
        panel.addView(preview)
        return panel
    }

    private fun LinearLayout.actions(vararg buttons: Pair<String, () -> Unit>) {
        buttons.toList().chunked(3).forEach { group ->
            val row = LinearLayout(requireContext())
            for ((label,action) in group) row.addView(makePillButton(label,onClick=action),
                LinearLayout.LayoutParams(0,dp(52),1f).apply { marginEnd=dp(4) })
            programRow(row)
        }
    }

    private fun LinearLayout.weekdays(selected: MutableSet<Int>, large: Boolean = false, changed: () -> Unit = {}) {
        val row = LinearLayout(requireContext())
        fun draw() {
            row.removeAllViews()
            listOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat").forEachIndexed { i,name ->
                row.addView(makePillButton(name,i in selected) {
                    if (!selected.add(i)) selected.remove(i)
                    draw()
                    changed()
                }.apply { if (large) textSize = 20f }, LinearLayout.LayoutParams(0,dp(52),1f).apply {
                    if (large && i > 0) marginStart = dp(6)
                })
            }
        }
        if (large) addView(pageTitle("Training days  ·  Leave blank for the suggested schedule", 21))
        else addView(makeSectionLabel("Training days · Leave empty for recommended cadence"))
        draw()
        programRow(row)
    }

    private fun LinearLayout.runControls(plan: TrainingProgram, plans: List<TrainingProgram>, templates: Map<String,WorkoutTemplate>) {
        val run = plan.state
        val days = plan.weeks.flatten()
        val done = plan.completed == days.size
        val active = !done && run.status=="active"
        val ui = repo.uiStateFlow.value
        val history = plan.history.filterNot { it.skipped }
        if (plan.completed > 0) {
            fun volume(p: TrainingProgram) = p.history.sumOf { it.volumeLb }.toLong()
            val previous = plans.firstOrNull { it.state.root==run.root && it.createdAtMs<plan.createdAtMs &&
                it.completed==it.weeks.flatten().size }
            val first = mutableMapOf<String,Double>()
            val best = mutableMapOf<String,Double>()
            var records = 0
            for (h in history) for ((name,load) in h.loads) if (load>0) {
                first.getOrPut(name) { load }
                if (load > (best[name] ?: load)) records++
                best[name] = maxOf(load,best[name] ?: 0.0)
            }
            val report = buildString {
                append("${volume(plan)} lb · ${history.sumOf { it.seconds }/60} min · $records new run bests")
                append("\n${history.sumOf { it.records }} personal records")
                val baseline=scores.lastOrNull { it.startedMs<plan.createdAtMs }?.score?.overall
                val end=scores.lastOrNull { it.startedMs <= (history.lastOrNull()?.completedAtMs ?: 0L) }?.score?.overall
                if(end!=null && baseline!=null) append("\nStrength Score · $baseline → $end (${end-baseline})")
                else if(end!=null) append("\nStrength Score · $end")
                append("\n${history.size*100/plan.completed}% of processed days trained")
                if (previous!=null) append("\nPrevious run · ${volume(previous)} lb · Change ${volume(plan)-volume(previous)} lb")
                if (best.isNotEmpty()) append("\nFirst → best load")
                for ((name,load) in best) append("\n$name · ${first[name]} → $load lb")
            }
            val card = makeCardHeading(if (history.size==days.size) "★ All workouts complete" else "Run summary",report)
            if (!done) card.visibility=View.GONE
            programRow(makePillButton("Progress & records") { card.visibility=if(card.visibility==View.GONE) View.VISIBLE else View.GONE })
            addView(card)
        }
        var pending=false
        val request=ProgramChange(plan.userId,plan.id,"",run.revision)
        fun change(action: String, fields:ProgramChange=request) {
            val live=repo.uiStateFlow.value
            if (pending || live.authRequired || live.authChecking || live.activeUser?.id!=plan.userId || repo.isWeightCurrentlyEngaged()) return
            pending=true
            val r=repo
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    withContext(NonCancellable) {
                        val allowed = { r.canEditProgramForActiveLifter(plan.userId) }
                        if (action == "delete") r.localEngine.db.deleteProgram(fields, allowed)
                        else r.localEngine.db.changeProgram(fields.copy(action=action), allowed)
                        r.notifyDirtySync()
                        r.refreshAppState()
                        r.emitLocalBroadcast("templates_updated")
                    }
                    if (isAdded && isAttachedToWindow) renderContent()
                } catch(e:CancellationException){throw e}
                catch(_:Exception){
                    if(isAdded && isAttachedToWindow) addView(makeSectionLabel("Could not update. Refresh this program."))
                } finally { pending=false }
            }
        }
        val options = mutableListOf<Pair<String,()->Unit>>()
        if (!done && run.status!="left") {
            if(active) options.add("Pause" to {change("pause")}) else options.add("Resume" to {change("resume")})
            options.add("Leave" to {change("leave")})
        }
        options.add((if(done) "Repeat" else "Restart") to {change("repeat")})
        options.add((if(run.favorite) "★ Favorite" else "☆ Favorite") to {change("favorite")})
        if(active) options.add((if(run.remind) "Reminder on" else "Remind me") to {change("remind")})
        // Asked in place, not in a second dialog: this one closes itself when the weight comes on.
        val confirmDelete=LinearLayout(requireContext()).apply { orientation=LinearLayout.VERTICAL;visibility=View.GONE }
        confirmDelete.addView(makeCardHeading(getString(R.string.program_delete_title,plan.name),getString(R.string.program_delete_detail)))
        confirmDelete.actions(getString(R.string.program_delete_keep) to {confirmDelete.visibility=View.GONE},
            getString(R.string.program_delete_confirm) to {change("delete")})
        options.add(getString(R.string.program_delete) to {
            confirmDelete.visibility=if(confirmDelete.visibility==View.GONE) View.VISIBLE else View.GONE
        })
        actions(*options.toTypedArray())
        addView(confirmDelete)
        if(!active) return
        val today=localDay(System.currentTimeMillis())
        val fmt=java.text.SimpleDateFormat("EEE, MMM d",java.util.Locale.getDefault()).apply { timeZone=java.util.TimeZone.getTimeZone("UTC") }
        fun date(day:Long)=fmt.format(java.util.Date(day*DAY_MS))
        for ((i,day) in run.extras) {
            val tpl=templates[run.extraTemplates[i]] ?: continue
            programRow(makePillButton("${date(day)} · Start ${tpl.name}") {
                val r = repo
                if (r.canEditProgramForActiveLifter(plan.userId)) {
                    val current = r.uiStateFlow.value.templates.firstOrNull { it.id == tpl.id && it.userId == plan.userId }
                    if (current == null) renderContent()
                    else {
                        preview(current)
                    }
                }
            })
        }
        val editor=LinearLayout(requireContext()).apply { orientation=LinearLayout.VERTICAL;visibility=View.GONE }
        programRow(makePillButton("Schedule & exercise changes") {
            editor.visibility=if(editor.visibility==View.GONE) View.VISIBLE else View.GONE
        })
        addView(editor)
        val preferred=run.weekdays.toMutableSet()
        editor.weekdays(preferred)
        editor.programRow(makePillButton("Apply training days and reset date changes") {
            change("schedule",request.copy(weekdays=preferred.sorted()))
        })
        var slot=plan.completed
        val dates=plan.calendarDays(today)
        var selected=dates[slot]
        val settings=LinearLayout(requireContext()).apply { orientation=LinearLayout.VERTICAL }
        editor.addView(settings)
        fun draw() {
            settings.removeAllViews()
            val tpl=templates[days[slot]]
            settings.addView(makeSectionLabel("Workout ${slot+1} · ${tpl?.name} · ${date(selected)}"))
            settings.actions("Previous workout" to { if(slot>plan.completed) {selected=dates[slot-1];slot--;draw()} },
                "Next workout" to { if(slot<days.lastIndex) {selected=dates[slot+1];slot++;draw()} })
            settings.actions("− Day" to {selected=maxOf(today,selected-1);draw()},
                "Move here" to {change("move",request.copy(index=slot,day=selected))},
                "+ Day" to {selected++;draw()})
            if(slot==plan.completed) settings.programRow(makePillButton("Skip this workout") {change("skip",request.copy(index=slot))})
            val choices=LinearLayout(requireContext()).apply {orientation=LinearLayout.VERTICAL}
            settings.actions("Add standalone workout" to {
                choices.removeAllViews()
                choices.addView(makeSectionLabel("Saved routines · ${date(selected)}"))
                for(t in templates.values.filter { it.archivedAt==null }) choices.programRow(makePillButton(t.name) {
                    change("extra",request.copy(day=selected,templateId=t.id))
                })
            }, "Replace exercise" to {
                choices.removeAllViews()
                val ids=tpl?.blocks.orEmpty().flatMap { it.items }.map { it.exerciseId }.toSet()
                for(from in ui.exercises.filter { it.id in ids }) choices.programRow(makePillButton(from.name) {
                    choices.removeAllViews()
                    choices.addView(makeSectionLabel("Matches for ${from.name} · ${from.accessory} · ${from.muscleGroup}"))
                    val matches=ui.exercises.filter { from.compatibleWith(it) }
                    if(matches.isEmpty()) choices.addView(makeSectionLabel("No compatible exercises"))
                    for(to in matches) {
                        val fields=request.copy(index=slot,exerciseId=from.id,replacementId=to.id)
                        choices.addView(makeSectionLabel(to.name))
                        choices.actions("This workout" to {change("replace",fields)},
                            "From here onward" to {change("replace",fields.copy(remaining=true))})
                    }
                })
            })
            settings.addView(choices)
        }
        draw()
    }

    private fun renderPrograms() {
        val entry = initialEntry
        catalogParent = CatalogParent.forEntry(entry, arguments?.getString("planId"))
        initialEntry = null
        val r = repo
        val state = r.uiStateFlow.value
        renderedProgramUserId = state.activeUser?.id
        renderedProgramLocked = state.authRequired
        if (state.authRequired) {
            contentContainer.addView(makeSectionLabel("Unlock to view programs"))
            return
        }
        val user = state.activeUser ?: return
        val host = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        contentContainer.addView(host)
        fun current() = isAdded && host.parent == contentContainer &&
            r.uiStateFlow.value.activeUser?.id == user.id && !r.uiStateFlow.value.authRequired &&
            !r.isWeightCurrentlyEngaged()
        host.addView(makeSectionLabel("Loading programs…"))
        viewLifecycleOwner.lifecycleScope.launch {
            val plans = try {
                r.localEngine.db.listPrograms(user.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (current()) {
                    host.removeAllViews()
                    host.addView(makeSectionLabel("Could not load programs"))
                    pageReady()
                }
                return@launch
            }
            if (!current()) return@launch
            host.removeAllViews()
            val loadedHighLoad = try {
                r.localEngine.db.muscleReadiness(user.id,System.currentTimeMillis()).muscles
                    .filter { it.recentExposure>=3 }.sortedByDescending { it.recentExposure }.map { it.group }
            } catch(e:CancellationException) { throw e } catch(_:Exception) { emptyList() }
            val loadedScores = try {
                if (plans.any { it.completed > 0 }) r.localEngine.db.strengthReportFor(user.id)?.history.orEmpty() else emptyList()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            if (!current()) return@launch
            val activePlan=plans.firstOrNull { it.state.status=="active" }
            val resumeId = try {
                activePlan?.let { r.localEngine.db.interruptedSession(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (current() && isFullScreen && arguments?.getString("planId") == activePlan?.id) {
                    host.programRow(makePillButton("Could not check saved progress. Retry") { renderContent() })
                    pageReady()
                    return@launch
                }
                null
            }
            if (!current()) return@launch
            shelfSave?.join()
            if (!current()) return@launch
            val shelf = try {
                r.programShelf(user.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (current()) {
                    host.programRow(makePillButton("Could not load program preferences · Retry") { renderContent() })
                    pageReady()
                }
                return@launch
            }
            if (!current()) return@launch
            if (shelfUser != user.id) {
                programQuery = ""
                programInitial = null
                shelfMode = "Recommended"
                sortMode = ""
                resultPosition = 0
                resultOffset = 0
            }
            shelfUser=user.id
            highLoad = loadedHighLoad
            scores = loadedScores
            applyShelf(shelf)
            enrollmentHistory=plans
            if (entry == HomeLibrary.WORKOUTS.name) {
                showWorkouts(host, fromHome = true)
                return@launch
            }
            if (catalogParent == CatalogParent.HOME) {
                host.post { if (current()) loadLibrary(host) }
                return@launch
            }
            val focus = plans.find { it.id == arguments?.getString("planId") }
            if (showingDay && focus != null) {
                val templates = r.uiStateFlow.value.templates.filter { it.userId == user.id }.associateBy { it.id }
                val date = requireArguments().getLong("date")
                val next = templates[focus.nextActiveTemplateId()]
                val interrupted = resumeId.takeIf { focus.id == activePlan?.id }
                if (isFullScreen && next != null &&
                    focus.calendarDays(localDay(System.currentTimeMillis())).getOrNull(focus.completed) == date) {
                    showingDay = false
                    host.addView(pageTitle(focus.name,38))
                    host.addView(programCard(focus, plans, templates, true, interrupted))
                    host.post {
                        if (current() && host.isShown) {
                            preview(next,focus,interrupted)
                            pageReady()
                        }
                    }
                    return@launch
                }
                renderProgramDay(host, focus, date, templates,
                    resumeId.takeIf { focus.id == activePlan?.id })
                pageReady()
                return@launch
            }
            if (isFullScreen && focus != null) {
                val templates = r.uiStateFlow.value.templates.filter { it.userId == user.id }.associateBy { it.id }
                host.addView(pageTitle(focus.name,38))
                host.addView(programCard(focus,plans,templates,true,resumeId.takeIf { focus.id == activePlan?.id }))
                host.programRow(makePillButton("Explore programs") { loadLibrary(host) })
                pageReady()
                return@launch
            }
            if (plans.isNotEmpty()) host.addView(makeSectionLabel("${user.name} · Training calendar"))
            programChoices(host, makeAccentButton(getString(R.string.choose_program)) {
                loadLibrary(host)
            })
            if (plans.isEmpty()) host.addView(makeCardHeading("Build your first week",
                "Choose saved routines in training order. Repeat a week or change the workouts as you go."))
            val cards = mutableListOf<Pair<TrainingProgram, LinearLayout>>()
            if (plans.isNotEmpty()) {
                host.programRow(searchInput("Search name, level or length (e.g. 4 wk)").apply {
                    doAfterTextChanged { text ->
                        val query = text.toString().trim()
                        for ((plan, card) in cards) {
                            val label = "${plan.name} ${plan.level} ${plan.weeks.size} wk ${plan.description}"
                            card.visibility = if (label.contains(query, ignoreCase = true)) View.VISIBLE else View.GONE
                        }
                    }
                })
            }
            val templates = r.uiStateFlow.value.templates.filter { it.userId == user.id }.associateBy { it.id }
            val selected = focus ?: plans.firstOrNull { it.nextActiveTemplateId() != null } ?: plans.firstOrNull()
            for (plan in plans.sortedByDescending { if (it.id == focus?.id) 3 else if (it.state.status == "active") 2 else if (it.state.favorite) 1 else 0 }) {
                val card = programCard(plan, plans, templates, plan == selected, resumeId.takeIf { plan.id == activePlan?.id })
                cards.add(plan to card)
                host.addView(card)
            }
            pageReady()
        }
    }

    private fun renderProgramDay(host: LinearLayout, focus: TrainingProgram, date: Long, templates: Map<String, WorkoutTemplate>, resumeId: String?) {
        val r = repo
        val label = java.text.SimpleDateFormat("EEEE, MMM d", java.util.Locale.getDefault()).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date(date * DAY_MS))
        host.programRow(makePillButton("View program") { showingDay = false; renderContent() })
        host.addView(makeCardHeading(label, focus.name))
        val exercises = r.uiStateFlow.value.exercises.associateBy { it.id }
        for ((i,extraDate) in focus.state.extras) if (extraDate==date) {
            val tpl=templates[focus.state.extraTemplates[i]] ?: continue
            host.programRow(makePillButton("Standalone · ${tpl.name}") {
                if (r.canEditProgramForActiveLifter(focus.userId)) {
                    val current = r.uiStateFlow.value.templates.firstOrNull { it.id == tpl.id && it.userId == focus.userId }
                    if (current == null) renderContent()
                    else {
                        preview(current)
                    }
                }
            })
        }
        val ids = focus.weeks.flatten()
        focus.calendarDays(localDay(System.currentTimeMillis())).forEachIndexed { index, slot ->
            if (slot == date) {
                val done = focus.history.getOrNull(index)
                val template = templates[ids[index]]
                val steps = done?.exercises ?: Units.flattenTemplateBlocks(template?.blocks.orEmpty()).map { item ->
                    val exercise = exercises[item.exerciseId]
                    listOfNotNull(item.sourceSet, item.note, exercise?.name ?: "Unavailable", item.targetLabel(),
                        exercise?.let { r.uiStateFlow.value.accessoryFor(it, item) } ?: item.accessory, item.mode).joinToString(" · ")
                }
                host.addView(makeCardHeading(if (done == null) "Workout ${index + 1}" else if(done.skipped) "Skipped" else "✓ Completed", template?.name))
                if (isFullScreen && index == focus.completed && template != null && focus.nextActiveTemplateId() == template.id) {
                    host.programStartActions(focus, template, resumeId)
                }
                steps.forEachIndexed { i, step -> host.addView(makeSectionLabel("${i + 1}. $step")) }
            }
        }
    }

    private fun programCard(plan: TrainingProgram, plans: List<TrainingProgram>, templates: Map<String, WorkoutTemplate>,
                            expanded: Boolean, resumeId: String?): LinearLayout {
        val card = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        val days = plan.weeks.flatten()
        val details = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        if (isFullScreen && expanded) {
            card.addView(pageTitle("${plan.level} · ${plan.weeks.size} weeks · ${plan.completed}/${days.size} complete",22))
        } else card.programRow(makePillButton("${plan.name}\n${plan.level} · ${plan.weeks.size} wk · ${plan.history.count { !it.skipped }}/${days.size} complete · ${if(plan.completed==days.size) "Finished" else plan.state.status}") {
            details.visibility = if (details.visibility == View.GONE) View.VISIBLE else View.GONE
        })
        card.addView(details)
        if (expanded) {
            details.visibility = View.VISIBLE
        }
        details.programRow(programCalendar(plan, templates, resumeId = resumeId))
        val compact = isFullScreen && expanded
        val management = if (compact) LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        } else details
        management.runControls(plan,plans,templates)
        val next = templates[days.getOrNull(plan.completed)]
        if (next != null && plan.state.status=="active") {
            details.programStartActions(plan, next, resumeId)
            if (compact && resumeId != null) {
                management.programRow(makePillButton("Start from the beginning") { preview(next, plan) })
            }
        } else details.addView(makeSectionLabel(if (plan.completed == days.size) "Program complete" else plan.state.status))
        if (compact) {
            details.programRow(makePillButton("Manage program and schedule") {
                management.visibility = if (management.visibility == View.GONE) View.VISIBLE else View.GONE
            }.apply { minimumHeight = dp(64); textSize = 20f })
            details.addView(management)
        }
        if (plan.description.isNotEmpty()) management.addView(makeCardHeading("About", plan.description))
        var day = 0
        plan.weeks.forEachIndexed { i, week ->
            val lines = week.mapIndexed { j, id ->
                val status = when {
                    plan.history.getOrNull(day)?.skipped==true -> " · Skipped"
                    day < plan.completed -> " ✓"
                    day == plan.completed -> " · Next"
                    else -> ""
                }
                day++
                "D${j + 1}   ${templates[id]?.name ?: "Unavailable"}$status"
            }
            management.addView(makeCardHeading("Week ${i + 1}", lines.joinToString("\n")))
        }
        return card
    }

    private fun LinearLayout.programStartActions(plan: TrainingProgram, next: WorkoutTemplate, resumeId: String?) {
        if (isFullScreen) {
            programRow(makeAccentButton("Continue workout") { preview(next, plan, resumeId) }.apply {
                minimumHeight = dp(76)
                textSize = 26f
            })
            return
        }
        if (resumeId != null) {
            val button = makeAccentButton("Resume interrupted workout") {
                if (canRecover(plan.userId)) startCurrentProgramWorkout(plan, next.id, resumeId)
            }.apply {
                isEnabled = canRecover(plan.userId)
                alpha = if (isEnabled) 1f else 0.5f
            }
            recoveryAction = plan.userId to button
            programRow(button)
        }
        programRow(makeAccentButton("Start next · ${next.name}") { startCurrentProgramWorkout(plan, next.id) })
    }

    private fun startCurrentProgramWorkout(plan: TrainingProgram, expectedId: String, resumeId: String? = null) {
        val r = repo
        fun ready(): Boolean {
            if (!isAdded || !r.canEditProgramForActiveLifter(plan.userId)) return false
            return if (isFullScreen || resumeId != null) canRecover(plan.userId) else true
        }
        if (!ready()) {
            if (isFullScreen && isAdded) {
                Toast.makeText(context, "Wait for the trainer to confirm weight off", Toast.LENGTH_SHORT).show()
            }
            return
        }
        val origin = contentContainer.getChildAt(0) ?: return
        val generation = r.exerciseSelectionGeneration()
        viewLifecycleOwner.lifecycleScope.launch {
            val template = try {
                r.localEngine.db.currentProgramTemplate(plan.userId, plan.id, expectedId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (!ready() || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                origin !== contentContainer.getChildAt(0) || !origin.isShown) return@launch
            if (template == null) renderContent()
            else if (r.startWorkoutTemplateIfCurrent(template, generation, resumeId)) returnToLift()
        }
    }

    private inner class ProgramRows : BaseAdapter() {
        var items = emptyList<LibraryProgram>()
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        var open: (LibraryProgram) -> Unit = {}
        var favorite: (LibraryProgram) -> Unit = {}
        override fun getViewTypeCount() = 2
        override fun getItemViewType(position: Int) = if (listMode) 1 else 0
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val tile = convertView as? CatalogTile ?: CatalogTile(parent.context, palette, listMode)
            val plan = items[position]
            tile.bind(plan, plan.id in libraryStars, { open(plan) }, { favorite(plan) })
            return tile
        }
    }

    private fun createProgramButton() = makePillButton(getString(R.string.create_program)) {
            val ui = repo.uiStateFlow.value
            if (!ui.authRequired && ui.activeUser?.id == shelfUser && !repo.isWeightCurrentlyEngaged()) {
                val routines = ui.templates.filter { it.userId == shelfUser }.associateBy { it.id }
                closeCatalog()
                buildProgram(shelfUser, routines)
            }
        }

    private fun programChoices(host: LinearLayout, primary: View) {
        val row = LinearLayout(requireContext())
        row.addView(primary, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(8) })
        row.addView(createProgramButton(), LinearLayout.LayoutParams(0, dp(52), 1f))
        host.programRow(row)
    }

    private fun showWorkouts(host: LinearLayout, fromHome: Boolean = false) {
        host.removeAllViews()
        val userId = shelfUser
        if (!isFullScreen) host.programRow(makeBackButton("Program library") { loadLibrary(host) })
        val search = searchInput("Search workout, program, area or level").apply {
            if (isFullScreen) { textSize = 23f; minimumHeight = dp(68) }
        }
        if (isFullScreen) {
            libraryBack?.apply {
                text = if (fromHome) "Home" else "Program library"
                setPadding(dp(28),0,0,0)
            }
            libraryHeading?.visibility = View.GONE
            workoutBack = { if (fromHome) dismiss() else loadLibrary(host) }
        } else {
            host.programRow(search)
            host.addView(makeSectionLabel("Only your next scheduled workout counts toward progress"))
        }
        val results = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        host.addView(results)
        fun ready() = isAdded && results.isAttachedToWindow && repo.uiStateFlow.value.activeUser?.id == userId &&
            !repo.uiStateFlow.value.authRequired && !repo.uiStateFlow.value.authChecking && !repo.isWeightCurrentlyEngaged()
        viewLifecycleOwner.lifecycleScope.launch {
            val workouts = try {
                repo.localEngine.db.programLibrary.workouts()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (isAdded && results.isAttachedToWindow && repo.uiStateFlow.value.activeUser?.id == userId) {
                repo.uiStateFlow.first { state ->
                    !state.authChecking || state.authRequired || state.activeUser?.id != userId
                }
            }
            if (!ready()) return@launch
            if (workouts == null) {
                results.addView(makeSectionLabel("Could not load workouts"))
                results.programRow(makePillButton("Retry catalog") { if (ready()) showWorkouts(host,fromHome) })
                pageReady()
                return@launch
            }
            var starting = false
            fun select(workout: LibraryWorkout) {
                if (starting || !ready() || !isResumed || parentFragmentManager.isStateSaved) return
                dismissKeyboard(search)
                starting = true
                val generation = repo.exerciseSelectionGeneration()
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        val r = repo
                        val tpl = withContext(NonCancellable) {
                            check(ready())
                            val saved = r.localEngine.db.standaloneWorkout(userId, workout.id) {
                                r.canEditProgramForActiveLifter(userId)
                            }
                            r.notifyDirtySync()
                            r.refreshAppState()
                            r.emitLocalBroadcast("templates_updated")
                            saved
                        }
                        if (ready() && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                            generation == r.exerciseSelectionGeneration()) {
                            if (isFullScreen) preview(tpl)
                            else if (r.startWorkoutTemplateIfCurrent(tpl, generation)) returnToLift()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        if (isAdded) Toast.makeText(requireContext(), "Workout unavailable. Check its movements.", Toast.LENGTH_LONG).show()
                    } finally {
                        starting = false
                    }
                }
            }
            if (isFullScreen) {
                val cards = withContext(kotlinx.coroutines.Dispatchers.Default) { workouts.map(::WorkoutCard) }
                repo.uiStateFlow.first { !it.authChecking || it.authRequired || it.activeUser?.id != userId }
                if (!ready()) return@launch
                val saved = repo.uiStateFlow.value.templates.filter { it.userId == userId && it.archivedAt == null }
                val origin = if (fromHome) "Home" else "Program library"
                val page = WorkoutBrowser(requireContext(),palette,search,cards,saved,
                    navigate = { detail -> libraryBack?.text = if (detail) "Workouts" else origin },
                    choose = ::select,
                    preview = { if (ready() && !starting) { dismissKeyboard(search); preview(it) } })
                workoutBack = {
                    dismissKeyboard(search)
                    when {
                        page.inResults -> page.reset()
                        fromHome -> dismiss()
                        else -> loadLibrary(host)
                    }
                }
                results.addView(page,-1,-2)
                pageReady()
                if (cards.isEmpty()) results.programRow(makePillButton("Retry catalog") {
                    if (ready()) showWorkouts(host,fromHome)
                })
                return@launch
            }
            fun render() {
                val query = search.text.toString().trim()
                val matches = workouts.filter {
                    it.title.contains(query, true) || it.programs.contains(query, true) ||
                        it.level.orEmpty().contains(query, true) || it.area.orEmpty().contains(query, true)
                }
                results.removeAllViews()
                results.addView(makeSectionLabel("${matches.size} workouts"))
                if (workouts.isEmpty()) results.programRow(makePillButton("Retry catalog") {
                    if (ready()) showWorkouts(host)
                })
                var shown = 0
                fun more() {
                    for (workout in matches.drop(shown).take(20)) {
                        val row = LinearLayout(requireContext()).apply { gravity = Gravity.CENTER_VERTICAL }
                        val meta = listOfNotNull(workout.area, workout.level,
                            workout.seconds?.let { "${(it + 59) / 60} min" }).joinToString(" · ")
                        row.addView(makeCardHeading(workout.programs, "${workout.title}\n$meta"), LinearLayout.LayoutParams(0,-2,1f))
                        row.addView(makePillButton("Start workout") { select(workout) }, LinearLayout.LayoutParams(dp(144),dp(52)))
                        results.programRow(row)
                        shown++
                    }
                    if (shown < matches.size) results.programRow(makePillButton("Show more") {
                        results.removeViewAt(results.childCount - 1)
                        more()
                    })
                }
                more()
            }
            search.doAfterTextChanged { render() }
            render()
        }
    }

    private fun backFromCatalog() {
        if (catalogParent == CatalogParent.HOME) {
            dismiss()
        } else {
            beginPage("Loading programs…")
            renderContent()
        }
    }

    private fun loadLibrary(host: LinearLayout) {
        val userId = shelfUser
        fun ready() = isAdded && host.isAttachedToWindow && repo.canEditProgramForActiveLifter(userId)
        if (!ready()) return
        beginPage("Loading programs…")
        clearWorkoutNavigation()
        host.removeAllViews()
        host.programRow(makePillButton(catalogParent.label) {
            if (isAdded && host.isAttachedToWindow && !repo.isWeightCurrentlyEngaged()) backFromCatalog()
        })
        val loading = makeSectionLabel("Loading program catalog…")
        host.addView(loading)
        viewLifecycleOwner.lifecycleScope.launch {
            val plans = try {
                repo.localEngine.db.programLibrary.list()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            if (isAdded && loading.parent == host) {
                repo.uiStateFlow.first { state ->
                    !state.authChecking || state.authRequired || state.activeUser?.id != userId
                }
            }
            if (ready() && loading.parent == host) {
                searchIndex = null
                showLibrary(host, plans)
            }
        }
    }

    private fun showLibrary(host: LinearLayout, plans: List<LibraryProgram>) {
        (contentContainer.parent as? android.widget.ScrollView)?.scrollTo(0, 0)
        host.removeAllViews()
        if (plans.isEmpty()) {
            programChoices(host, makePillButton(catalogParent.label) { backFromCatalog() })
            host.addView(makeCardHeading("Program catalog unavailable",
                "Retry after importing a catalog, or create a program from saved routines."))
            host.programRow(makePillButton("Retry catalog") { loadLibrary(host) })
            pageReady()
            return
        }
        val user = shelfUser
        fun cornerGlow(x: Float, y: Float) = GradientDrawable().apply {
            setGradientType(GradientDrawable.RADIAL_GRADIENT)
            setGradientRadius(dp(213).toFloat())
            setGradientCenter(x,y)
            setColors(intArrayOf(ColorMath.withAlpha(palette.accentPrimary,.38f), android.graphics.Color.TRANSPARENT))
        }
        val catalog = createFullScreenRoot().apply {
            setPadding(dp(25), dp(35), dp(25), dp(68))
            background = android.graphics.drawable.LayerDrawable(arrayOf(
                android.graphics.drawable.ColorDrawable(palette.bgCanvas),
                cornerGlow(1f,0f), cornerGlow(0f,1f)))
            isFocusableInTouchMode = true
        }
        libraryFrame.getChildAt(0).visibility = View.GONE
        libraryFrame.addView(catalog, -1, -1)
        dialog?.window?.setLayout(-1, -1)
        catalog.requestFocus()
        fun ready() = isAdded && catalog.isAttachedToWindow && repo.uiStateFlow.value.activeUser?.id == user &&
            !repo.uiStateFlow.value.authRequired && !repo.uiStateFlow.value.authChecking && !repo.isWeightCurrentlyEngaged()
        fun LinearLayout.slot(view: View, weight: Float, gap: Int = 10) {
            addView(view, LinearLayout.LayoutParams(0,-1,weight).apply { if (childCount>0) marginStart = dp(gap) })
            if (view is TextView) {
                view.setPadding(dp(3),0,dp(3),0)
                view.maxLines = 1
                androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                    view,11,view.textSize.div(resources.displayMetrics.scaledDensity).toInt().coerceAtLeast(14),1,
                    android.util.TypedValue.COMPLEX_UNIT_SP)
            }
        }
        fun LinearLayout.band(child: View, height: Int, gap: Int) {
            addView(child, LinearLayout.LayoutParams(-1,dp(height)).apply { bottomMargin = dp(gap) })
        }
        fun button(title: String, active: Boolean = false, click: () -> Unit) =
            makePillButton(title,active,onClick=click).apply { textSize = 20f }
        val header = LinearLayout(requireContext())
        header.slot(makeBackButton(catalogParent.label) {
            if (ready()) backFromCatalog()
        },196f)
        header.slot(TextView(requireContext()).apply {
            text = "Program library"
            gravity = Gravity.CENTER
            textSize = 33f
            setTextColor(palette.textPrimary)
            typeface = SwonalFonts.interBlack(context)
        },352f)
        header.slot(button("Workouts") {
            if (ready()) {
                beginPage("Loading workouts…")
                closeCatalog()
                showWorkouts(host)
            }
        },116f)
        header.slot(createProgramButton().apply {
            text = "+ Create"
            textSize = 20f
            background = palette.accentPillDrawable(resources.displayMetrics.density,10f)
            setTextColor(palette.accentTextColor)
        },118f)
        header.slot(button("×") { dismiss() }.apply { textSize=34f; contentDescription="Close" },54f)
        catalog.band(header,52,24)
        val search = searchInput("Search programs, exercises or goals", programQuery).apply {
            textSize = 23f
            setPadding(dp(24),0,dp(12),0)
            compoundDrawablePadding = dp(18)
            setCompoundDrawablesWithIntrinsicBounds(CatalogIcon("search",palette.textPrimary,dp(32)),null,null,null)
        }
        val searchRow = LinearLayout(requireContext())
        searchRow.addView(search, LinearLayout.LayoutParams(0,-1,1f))
        val done = button("Done") { dismissKeyboard(search) }.apply { visibility = View.GONE }
        searchRow.addView(done, LinearLayout.LayoutParams(dp(92),-1).apply { marginStart = dp(8) })
        search.setOnFocusChangeListener { _, focused -> done.visibility = if (focused) View.VISIBLE else View.GONE }
        val index = button("A–Z") {}
        val clear = button("Reset") {}
        catalog.band(searchRow,66,22)
        val controls = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        catalog.addView(controls)
        val chooser = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        catalog.addView(wrapScrollable(chooser, 260))
        val summary = LinearLayout(requireContext()).apply { gravity = Gravity.CENTER_VERTICAL }
        val count = TextView(requireContext()).apply {
            textSize = 34f
            typeface = SwonalFonts.interBlack(context)
            setTextColor(palette.textPrimary)
            gravity = Gravity.CENTER_VERTICAL
        }
        val sort = button("Name A–Z ▾") {}
        val jump = button("Jump to ▾") {}
        summary.slot(count,284f)
        summary.slot(sort,170f)
        fun separator() {
            summary.addView(View(requireContext()).apply { setBackgroundColor(palette.textMuted) },
                LinearLayout.LayoutParams(1,dp(39)).apply { marginStart=dp(24);marginEnd=dp(14) })
        }
        separator()
        summary.slot(jump,150f)
        separator()
        val list = button("☰") {}.apply { contentDescription="List view"; textSize=26f }
        val tiles = button("⊞") {}.apply { contentDescription="Grid view"; textSize=33f }
        summary.slot(list,63f,2)
        summary.slot(tiles,63f,2)
        catalog.band(summary,49,31)
        val rows = ProgramRows()
        val results = GridView(requireContext()).apply {
            horizontalSpacing = dp(18)
            verticalSpacing = dp(18)
            adapter = rows
            isVerticalScrollBarEnabled = true
        }
        fun remember() {
            resultPosition = results.firstVisiblePosition
            resultOffset = results.getChildAt(0)?.top ?: 0
        }
        rows.open = { plan ->
            if (ready() && plan in rows.items) {
                remember()
                beginPage("Loading program…")
                closeCatalog()
                showLibraryDetail(host,plan)
            }
        }
        fun layoutResults(single: Boolean) {
            listMode = single
            results.numColumns = if (single) 1 else 2
            for (control in listOf(list,tiles)) {
                val selected = (control === list) == single
                control.isSelected = selected
                control.background = if (selected) palette.accentPillDrawable(resources.displayMetrics.density,10f)
                    else palette.elevatedPillDrawable(resources.displayMetrics.density,10f)
                control.setTextColor(if (selected) palette.accentTextColor else palette.textPrimary)
            }
            results.adapter = rows
            results.setSelection(resultPosition)
        }
        layoutResults(listMode)
        list.setOnClickListener { remember(); layoutResults(true) }
        tiles.setOnClickListener { remember(); layoutResults(false) }
        catalog.addView(results, LinearLayout.LayoutParams(-1,0,1f))
        val options = listOf(
            listOf("Beginner", "Intermediate", "Advanced", "All levels"),
            plans.map { it.weeks }.distinct().sorted().map { "$it wk" },
            plans.map { it.workoutsPerWeek }.distinct().sorted().map { "$it/wk" },
            plans.mapNotNull { it.trainingType }.distinct().sorted(),
            plans.flatMap { it.goals.orEmpty().split(",") }.filter { it.isNotBlank() }.distinct().sorted(),
            listOf("20 min", "30 min", "45 min", "60 min"),
            listOf("Full Body", "Upper Body", "Lower Body", "Core"),
            listOf("No bar", "No rope", "No bench", "No roller", "No straps")
        )
        val labels = listOf("Level", "Length", "Days/week", "Type", "Goal", "Max time", "Includes", "Exclude")

        fun grid(parent: LinearLayout, values: List<String>, selected: String?, select: (String) -> Unit) {
            val columns = ((resources.displayMetrics.widthPixels / resources.displayMetrics.density - 96) / 56)
                .toInt().coerceIn(4, 9)
            for (group in values.chunked(columns)) {
                val row = LinearLayout(requireContext())
                for (value in group) {
                    row.addView(makePillButton(value, selected == value) { select(value) },
                        LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(4) })
                }
                if (group.size < columns) row.addView(Space(requireContext()),
                    LinearLayout.LayoutParams(0, 1, (columns - group.size).toFloat()))
                parent.programRow(row)
            }
        }
        var panel = ""
        var queryJob: kotlinx.coroutines.Job? = null
        fun toggle(name: String, build: () -> Unit) {
            chooser.removeAllViews()
            panel = if (panel == name) "" else name
            if (panel.isNotEmpty()) {
                build()
                (chooser.parent as android.widget.ScrollView).scrollTo(0, 0)
            }
        }

        fun filter(query: String, restore: Boolean = false) {
            chooser.removeAllViews()
            panel = ""
            if (!restore) { resultPosition=0; resultOffset=0 }
            programQuery = query
            index.text = programInitial?.let { "Starts: $it" } ?: "A–Z"
            queryJob?.cancel()
            val engine = searchIndex ?: return
            val criteria = ProgramCriteria(programFilters.copyOf())
            val mode = shelfMode
            val stars = libraryStars
            val recent = recentPrograms
            queryJob = viewLifecycleOwner.lifecycleScope.launch {
                if (query.isNotBlank() && !restore) kotlinx.coroutines.delay(120)
                val filtered = withContext(kotlinx.coroutines.Dispatchers.Default) {
                    engine.find(query).filter { plan ->
                        (mode != "Favorites" || plan.id in stars) &&
                            (mode != "Recent" || plan.id in recent) &&
                            criteria.matches(plan)
                    }
                }
                if (isAdded && catalog.isAttachedToWindow) {
                    repo.uiStateFlow.first { !it.authChecking || it.authRequired || it.activeUser?.id != user }
                }
                if (!ready()) return@launch
                index.setOnClickListener {
                    toggle("letters") {
                        val initials = filtered.map { programInitialOf(it.name) }.distinct().sorted()
                        grid(chooser, listOf("All") + initials, programInitial ?: "All") { value ->
                            programInitial = value.takeUnless { it == "All" }
                            filter(query)
                        }
                    }
                }
                val ranked = when(shelfMode) {
                    "Recent" -> filtered.sortedBy { recentPrograms.indexOf(it.id) }
                    "Recommended" -> {
                        val previous=enrollmentHistory.map { it.name }.toSet()
                        val level=enrollmentHistory.firstOrNull()?.level ?: "Beginner"
                        val improving=scores.size>1 && scores.last().score.overall>scores.first().score.overall
                        val yesterday=System.currentTimeMillis()-DAY_MS
                        val recentlyTrained=enrollmentHistory.any { p -> p.history.any { !it.skipped && it.completedAtMs>yesterday } }
                        filtered.sortedByDescending { p ->
                            (if(p.name !in previous) 4 else 0) + (if(p.level==level) 3 else 0) +
                            (if(p.id in libraryStars) 2 else 0) +
                            (if(recentlyTrained && p.workoutsPerWeek<=3) 1 else 0) +
                            (if(highLoad.isNotEmpty() && p.trainingType?.contains("recovery",true)==true) 3 else 0) +
                            (if(highLoad.isNotEmpty() && p.workoutsPerWeek<=3) 2 else 0) +
                            (if(improving && p.goals?.contains("Build Muscle")==true) 1 else 0)
                        }
                    }
                    else -> filtered
                }
                val matches = ranked.filter { programInitial == null || programInitialOf(it.name) == programInitial }
                val visible = when (sortMode) {
                    "Name A–Z" -> matches.sortedBy { it.name.lowercase() }
                    "Name Z–A" -> matches.sortedByDescending { it.name.lowercase() }
                    "Length" -> matches.sortedBy { it.weeks }
                    else -> matches
                }
                count.text = when (visible.size) {
                    0 -> "No matches"
                    1 -> "1 program"
                    else -> "${visible.size} programs"
                }
                val defaultOrder = when {
                    query.isNotBlank() -> "Best match"
                    mode == "Recommended" -> "Best match"
                    mode == "Recent" -> "Recent"
                    else -> "Default"
                }
                sort.text = sortMode.ifEmpty { defaultOrder } + " ▾"
                sort.setOnClickListener {
                    toggle("sort") {
                        val choices = LinearLayout(requireContext())
                        for (label in listOf(defaultOrder,"Name A–Z","Name Z–A","Length")) {
                            choices.slot(button(label,label == sortMode.ifEmpty { defaultOrder }) {
                                sortMode = if (label==defaultOrder) "" else label
                                filter(search.text.toString())
                            },1f)
                        }
                        chooser.band(choices,54,12)
                    }
                }
                jump.visibility = View.VISIBLE
                jump.isEnabled = visible.isNotEmpty()
                rows.items = visible
                rows.notifyDataSetChanged()
                pageReady()
                if (restore) results.setSelectionFromTop(resultPosition, resultOffset) else results.setSelection(0)
                jump.setOnClickListener {
                    toggle("jump") {
                        val pages = (visible.size + 9) / 10
                        grid(chooser, (0 until pages).map { (it * 10 + 1).toString() }, (results.firstVisiblePosition / 10 * 10 + 1).toString()) {
                            chooser.removeAllViews()
                            panel = ""
                            results.setSelection(it.toInt() - 1)
                        }
                    }
                }
            }
        }
        rows.favorite = { plan ->
            if (ready() && plan in rows.items) {
                remember()
                val enabled = plan.id !in libraryStars
                libraryStars = if (enabled) libraryStars+plan.id else libraryStars-plan.id
                saveShelf(ShelfEdit("favorite",plan.id,enabled))
                filter(search.text.toString(),restore=true)
            }
        }
        val strengthType = "Strength" !in options[4] && "Strength" in options[3]
        val goals = (programsByGoal(plans).keys.filter { it in options[4] } + listOfNotNull("Strength".takeIf { strengthType }))
            .sortedBy { when (it) { "Build Muscle" -> 0; "Get Lean" -> 1; "Strength" -> 2; else -> 3 } }
        var showAll = false
        fun drawControls() {
            controls.removeAllViews()
            fun LinearLayout.cell(view: TextView) {
                view.textSize = 20f
                slot(view,1f)
            }
            val shelves = LinearLayout(requireContext())
            for (mode in listOf("All", "Recommended", "Favorites", "Recent")) {
                shelves.cell(makePillButton(mode, shelfMode == mode) {
                    programInitial = null
                    sortMode = ""
                    shelfMode = mode
                    drawControls()
                    filter(search.text.toString())
                })
            }
            controls.band(shelves,59,19)
            controls.band(TextView(requireContext()).apply {
                text = "GOAL"
                typeface = SwonalFonts.sansExtraBold(context)
                textSize = 16f
                letterSpacing = .1f
                setTextColor(palette.textMuted)
            },24,5)
            val goalRow = LinearLayout(requireContext())
            val scroll = HorizontalScrollView(requireContext()).apply {
                isHorizontalScrollBarEnabled=false
                addView(goalRow,-2,-1)
            }
            for (goal in listOf("") + goals) {
                val isStrength = strengthType && goal == "Strength"
                val selected = if (isStrength) programFilters[3] == goal else goal.isNotEmpty() && goal == programFilters[4]
                val choice = button(goal.ifBlank { "All goals" },selected) {
                    if (!ready()) return@button
                    programFilters[4] = if (isStrength) "" else goal
                    val changes = mutableMapOf(shelfFilterKey(4) to programFilters[4])
                    if (isStrength || (strengthType && programFilters[3] == "Strength")) {
                        programFilters[3] = if (isStrength) "Strength" else ""
                        changes[shelfFilterKey(3)] = programFilters[3]
                    }
                    saveShelf(ShelfEdit("filter",filters=changes))
                    drawControls()
                    filter(search.text.toString())
                }
                if (goal.isNotEmpty()) {
                    choice.compoundDrawablePadding = dp(12)
                    choice.setCompoundDrawablesRelativeWithIntrinsicBounds(
                        catalogGoalIcon(choice.context,goal,if (selected) palette.accentTextColor else palette.textPrimary,dp(29)),null,null,null)
                }
                goalRow.addView(choice,LinearLayout.LayoutParams(-2,-1).apply {
                    choice.minimumWidth = dp(when(goal) { "" -> 172; "Build Muscle" -> 217; "Get Lean" -> 184; else -> 192 })
                    marginEnd=dp(15)
                })
                if (selected) scroll.post { scroll.scrollTo((choice.right-scroll.width).coerceAtLeast(0),0) }
            }
            controls.band(scroll,56,28)
            fun LinearLayout.filterButton(i: Int) {
                cell(makePillButton(programFilters[i].ifEmpty { labels[i] } + " ▾", programFilters[i].isNotEmpty()) {
                        toggle(labels[i]) {
                            for (choices in (listOf("") + options[i]).chunked(4)) {
                                val line = LinearLayout(requireContext())
                                for (choice in choices) {
                                    line.cell(makePillButton(choice.ifEmpty { "Any" }, programFilters[i] == choice) {
                                        programFilters[i] = choice
                                        val key = shelfFilterKey(i)
                                        saveShelf(ShelfEdit("filter", filters = mapOf(key to shelfFilters(programFilters)[key].orEmpty())))
                                        drawControls()
                                        filter(search.text.toString())
                                    })
                                }
                                chooser.band(line,55,6)
                            }
                        }
                    })
            }
            val quick = LinearLayout(requireContext())
            for (i in 0..2) quick.filterButton(i)
            val extra = listOf(3,5,6,7).count { programFilters[it].isNotEmpty() }
            val active = showAll || extra > 0
            val caption = if (extra == 0) "All filters" else "All filters ($extra)"
            quick.cell(makePillButton(caption, active) {
                showAll = !showAll
                panel = ""
                chooser.removeAllViews()
                drawControls()
            }.apply {
                compoundDrawablePadding = dp(6)
                setCompoundDrawablesRelativeWithIntrinsicBounds(
                    context.getDrawable(R.drawable.ic_program_filters)?.mutate()?.apply {
                        setTint(if (active) palette.accentTextColor else palette.textPrimary)
                    }, null, null, null)
            })
            controls.band(quick,58,32)
            if (showAll) {
                for (group in listOf(3,5,6,7).chunked(4)) {
                    val row = LinearLayout(requireContext())
                    for (i in group) row.filterButton(i)
                    controls.band(row,54,8)
                }
                (clear.parent as? ViewGroup)?.removeView(clear)
                (index.parent as? ViewGroup)?.removeView(index)
                val actions = LinearLayout(requireContext())
                actions.cell(index)
                actions.cell(clear)
                controls.band(actions,54,14)
            }
        }
        clear.setOnClickListener {
            programInitial = null
            showAll = false
            programFilters.fill("")
            shelfMode = "All"
            sortMode = ""
            search.setText("")
            saveShelf(ShelfEdit("reset"))
            drawControls()
            filter("")
        }
        search.doAfterTextChanged {
            programInitial = null
            filter(it.toString())
        }
        programFilters.indices.forEach { if (programFilters[it] !in options[it]) programFilters[it] = "" }
        drawControls()
        watchShelf(catalog) {
            if (ready()) {
                drawControls()
                filter(search.text.toString())
            }
        }
        count.text = "Loading programs…"
        jump.visibility = View.GONE
        val library = repo.localEngine.db.programLibrary
        catalogJob = viewLifecycleOwner.lifecycleScope.launch {
            if (searchIndex == null) {
                val movements = try {
                    library.programMovements()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    search.hint = "Search by program or goal"
                    emptyMap()
                }
                searchIndex = withContext(kotlinx.coroutines.Dispatchers.Default) { ProgramSearch(plans, movements) }
            }
            if (isAdded && catalog.isAttachedToWindow && repo.uiStateFlow.value.activeUser?.id == user) {
                repo.uiStateFlow.first { state ->
                    !state.authChecking || state.authRequired || state.activeUser?.id != user
                }
            }
            if (ready()) filter(search.text.toString(), restore = true)
        }
    }

    private fun showLibraryDetail(host: LinearLayout, plan: LibraryProgram) {
        (contentContainer.parent as? android.widget.ScrollView)?.scrollTo(0, 0)
        val library = repo.localEngine.db.programLibrary
        val userId = shelfUser
        host.removeAllViews()
        if (isFullScreen) {
            libraryHeading?.visibility = View.GONE
            libraryBack?.text = "Program library"
            workoutBack = { loadLibrary(host) }
        } else host.programRow(makeBackButton("Program library") { loadLibrary(host) })
        val body = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        host.addView(body)
        fun current() = isAdded && body.isAttachedToWindow &&
            repo.uiStateFlow.value.activeUser?.id == userId && !repo.uiStateFlow.value.authRequired &&
            !repo.isWeightCurrentlyEngaged()
        recentPrograms=(listOf(plan.id)+recentPrograms.filterNot { it==plan.id }).take(20)
        saveShelf(ShelfEdit("view", plan.id))
        val star=makePillButton(if(plan.id in libraryStars) "★ Favorite" else "☆ Favorite") {}
        star.setOnClickListener {
            if (!current() || repo.uiStateFlow.value.authChecking) return@setOnClickListener
            libraryStars=if(plan.id in libraryStars) libraryStars-plan.id else libraryStars+plan.id
            star.text=if(plan.id in libraryStars) "★ Favorite" else "☆ Favorite"
            saveShelf(ShelfEdit("favorite", plan.id, plan.id in libraryStars))
        }
        fun text(value: String, size: Int = 22, muted: Boolean = false) = pageTitle(value, size).apply {
            setPadding(dp(8), dp(7), dp(8), dp(7))
            if (muted) setTextColor(palette.textMuted)
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        val heading = LinearLayout(requireContext()).apply { gravity = Gravity.CENTER_VERTICAL }
        heading.addView(text(plan.name, 40).apply { typeface = SwonalFonts.interBlack(context) },
            LinearLayout.LayoutParams(0,-2,1f))
        heading.addView(star.apply { textSize = 20f },dp(168),dp(60))
        body.addView(heading, -1, -2)
        watchShelf(star) { star.text = if (plan.id in libraryStars) "★ Favorite" else "☆ Favorite" }
        val tags = listOfNotNull(plan.goals, plan.trainingType, plan.level).filter { it.isNotBlank() }.distinct()
        body.addView(text(tags.joinToString("  ·  "), 20).apply { setTextColor(palette.accentInk) })
        body.addView(text("${plan.weeks} weeks   ·   ${plan.workoutsPerWeek} days/week   ·   ${plan.workouts} workouts", 23))
        if (plan.description.isNotBlank()) body.addView(text(plan.description, 21, true))
        viewLifecycleOwner.lifecycleScope.launch {
            val days = try {
                library.days(plan.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            if (!current()) return@launch
            if (days.isEmpty()) {
                body.addView(makeSectionLabel("Schedule unavailable"))
                body.programRow(makePillButton("Retry catalog") {
                    if (body.isAttachedToWindow && repo.canEditProgramForActiveLifter(userId)) loadLibrary(host)
                })
            }
            val previous = try {
                repo.localEngine.db.listPrograms(userId).firstOrNull { it.state.root == libraryPlanId(userId, plan.id) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (current()) {
                    body.programRow(makePillButton("Could not check enrollment · Retry") {
                        if (current()) showLibraryDetail(host, plan)
                    })
                    pageReady()
                }
                return@launch
            }
            if (!current()) return@launch
            if (days.isNotEmpty()) {
                val completed = previous?.completed ?: 0
                val label = when {
                    completed == days.size -> "Program complete"
                    previous == null -> "Start program · Week 1"
                    else -> "Resume · Workout ${completed + 1} of ${days.size}"
                }
                body.addView(text("Personalized weights and V1 modes. New exercises start at 5 lb. Check the load before lifting.", 19, true))
                val preferred = mutableSetOf<Int>()
                if (previous == null) body.weekdays(preferred, large = true)
                val start = makeAccentButton(if(previous?.state?.status=="left") "Restart from history" else label) {}.apply { textSize = 24f; minimumHeight = dp(76) }
                start.isEnabled = completed < days.size && previous?.state?.status!="left"
                body.programRow(start)
                var confirming = false
                start.setOnClickListener {
                    val r = repo
                    fun ready(): Boolean {
                        val ui = r.uiStateFlow.value
                        return isAdded && start.isAttachedToWindow && !ui.authRequired && !ui.authChecking &&
                            ui.activeUser?.id == userId && !r.isWeightCurrentlyEngaged()
                    }
                    if (!ready()) return@setOnClickListener
                    if (isFullScreen && previous == null && !confirming) {
                        confirming = true
                        start.text = "Confirm enrollment · Your current program may pause"
                        return@setOnClickListener
                    }
                    start.isEnabled = false
                    start.text = "Preparing workouts…"
                    val generation = r.exerciseSelectionGeneration()
                    viewLifecycleOwner.lifecycleScope.launch {
                        try {
                            val enrolled = withContext(NonCancellable) {
                                check(ready())
                                val saved = r.localEngine.db.enrollLibraryProgram(userId, plan.id, preferred.sorted()) {
                                    r.canEditProgramForActiveLifter(userId)
                                }
                                r.notifyDirtySync()
                                r.refreshAppState()
                                r.emitLocalBroadcast("templates_updated")
                                saved
                            }
                            if (!ready() || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
                            val today=localDay(System.currentTimeMillis())
                            if(preferred.isNotEmpty() && enrolled.calendarDays(today).getOrNull(enrolled.completed)?.let { it>today }==true)
                                return@launch renderContent()
                            val nextId = enrolled.nextActiveTemplateId() ?: return@launch renderContent()
                            val next = r.localEngine.db.currentProgramTemplate(userId, enrolled.id, nextId)
                            if (!ready() || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
                            if (next == null) return@launch renderContent()
                            if (generation != r.exerciseSelectionGeneration()) return@launch
                            if (isFullScreen) preview(next,enrolled)
                            else if (r.startWorkoutTemplateIfCurrent(next, generation)) returnToLift()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (isAdded) Toast.makeText(requireContext(),
                                (e as? IllegalArgumentException)?.message ?: "Could not prepare program.", Toast.LENGTH_LONG).show()
                        } finally {
                            start.text = label
                            start.isEnabled = true
                        }
                    }
                }
            }
            if (days.isNotEmpty()) body.programRow(makePillButton("Use my saved routines") {
                if (current() && !repo.uiStateFlow.value.authChecking) adaptLibraryProgram(plan, days)
            }.apply { textSize = 21f })
            for ((week, entries) in days.groupBy { it.week }) {
                body.addView(pageTitle("Week $week", 28))
                for (entry in entries) {
                    val time = entry.seconds?.let { seconds -> " · ${(seconds + 30) / 60} min" }.orEmpty()
                    val info = LinearLayout(requireContext()).apply {
                        orientation = LinearLayout.VERTICAL
                        visibility = View.GONE
                    }
                    val day = "Day ${entry.day}"
                    val title = entry.title.takeUnless { it.equals("Week $week - $day", true) || it.equals(day, true) }
                    val name = listOfNotNull(day, title).joinToString("   ·   ") + time
                    val result = makePillButton(name) {}
                    result.textSize = 21f
                    result.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    result.setPadding(dp(20),dp(10),dp(20),dp(10))
                    result.text = "＋   $name"
                    result.setOnClickListener dayClick@{
                        if (!current() || repo.uiStateFlow.value.authChecking) return@dayClick
                        if (info.visibility == View.VISIBLE) {
                            info.visibility = View.GONE
                            result.text = "＋   $name"
                            return@dayClick
                        }
                        info.visibility = View.VISIBLE
                        result.text = "−   $name"
                        if (info.childCount != 0) return@dayClick
                        info.addView(LoadingIndicator(requireContext(), palette, "Loading sets…", inline = true))
                        viewLifecycleOwner.lifecycleScope.launch {
                            val sets = try {
                                library.sets(entry.workoutId, repo.localEngine.listExercises())
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                emptyList()
                            }
                            if (current()) {
                                info.removeAllViews()
                                if (sets.isEmpty()) info.addView(makeSectionLabel("Sets unavailable"))
                                for ((block, steps) in sets.groupBy { it.block }) {
                                    info.addView(text(block?.let { "Block $it" } ?: "Sets", 23))
                                    info.addView(text(steps.joinToString("\n\n") { step ->
                                        listOfNotNull("${step.position}. ${step.movement}", step.side,
                                            when {
                                                step.matchMethod == "rest" -> null
                                                step.exerciseId == null -> "Unmapped"
                                                step.swonalName == step.movement -> "✓ Swonal"
                                                else -> "Swonal · ${step.swonalName}"
                                            },
                                            step.reps?.let { "$it reps" }, step.seconds?.let { "$it sec" },
                                            if (step.warmUp == 1) "Warm-up" else null, step.modes, step.note,
                                            step.repetition?.let { "Set $it of ${step.repetitionTotal ?: it}" },
                                            step.weightPercentage?.let { "${it.toFloat()}%" }).joinToString(" · ")
                                    }, 19, true))
                                }
                            }
                        }
                    }
                    body.programRow(result)
                    body.addView(info)
                }
            }
            pageReady()
        }
    }

    private fun adaptLibraryProgram(plan: LibraryProgram, days: List<LibraryDay>) {
        val state = repo.uiStateFlow.value
        val userId = state.activeUser?.id ?: return
        if (state.authRequired || repo.isWeightCurrentlyEngaged()) return
        val routines = state.templates.filter { it.userId == userId }.associateBy { it.id }
        val chosen = mutableMapOf<String, String>()
        val host = contentContainer
        host.removeAllViews()
        host.programRow(makeBackButton("Programs") { renderContent() })
        host.addView(makeCardHeading(plan.name, "Choose a saved routine for each workout. Repeated workouts use the same routine."))
        if (routines.isEmpty()) {
            host.addView(makeSectionLabel("Save a routine for this lifter first"))
            return
        }
        val selector = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        host.addView(selector)
        val unique = days.distinctBy { it.workoutId }
        fun pick(index: Int) {
            selector.removeAllViews()
            if (index > 0) selector.programRow(makePillButton("Previous workout") { pick(index - 1) })
            if (index == unique.size) {
                selector.programRow(makeAccentButton("Review my version") {
                    val weeks = days.groupBy { it.week }.toSortedMap().values.map { week ->
                        week.map { chosen.getValue(it.workoutId) }
                    }
                    buildProgram(userId, routines, plan, weeks)
                })
                return
            }
            val day = unique[index]
            selector.addView(makeCardHeading("Workout ${index + 1} of ${unique.size}", "Week ${day.week} · D${day.day} · ${day.title}"))
            for (tpl in routines.values) {
                val label = tpl.name + if (tpl.archivedAt == null) "" else " (archived)"
                selector.programRow(makePillButton(label, active = chosen[day.workoutId] == tpl.id) {
                    chosen[day.workoutId] = tpl.id
                    pick(index + 1)
                })
            }
        }
        pick(0)
    }

    private fun buildProgram(
        userId: String,
        routines: Map<String, WorkoutTemplate>,
        source: LibraryProgram? = null,
        initialWeeks: List<List<String>> = listOf(emptyList())
    ) {
        val r = repo
        val host = contentContainer
        host.removeAllViews()
        host.programRow(makeBackButton("Programs") { renderContent() })
        if (routines.isEmpty()) {
            host.addView(makeSectionLabel("Save a routine for this lifter first"))
            return
        }
        val name = makeInput("Program name", source?.name.orEmpty())
        val description = makeInput("About this program (optional)", source?.description.orEmpty())
        val levels = listOf("All levels", "Beginner", "Intermediate", "Advanced")
        var level = levels.indexOf(source?.level).coerceAtLeast(0)
        val difficulty = makePillButton(levels[level]) {}
        difficulty.setOnClickListener {
            level = (level + 1) % levels.size
            difficulty.text = levels[level]
        }
        val preferred = mutableSetOf<Int>()
        val weeks = initialWeeks.map { it.toMutableList() }.toMutableList()
        val schedule = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        val controls = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        val save = makeAccentButton("Save program") {}
        val fields = LinearLayout(requireContext())
        fields.addView(name, LinearLayout.LayoutParams(0, dp(52), 1f))
        fields.addView(difficulty, LinearLayout.LayoutParams(dp(156), dp(52)).apply { marginStart = dp(8) })
        host.programRow(fields)
        host.programRow(schedule)
        lateinit var picker: ProgramWeekView
        fun programTitle() = name.text.toString().trim().ifBlank { "New program" }
        fun renderSchedule() {
            val now = System.currentTimeMillis()
            val plan = TrainingProgram(userId, programTitle(), weeks, createdAtMs = now,
                run = ProgramRun("preview", now, weekdays = preferred.sorted()))
            val dates = plan.calendarDays(localDay(now))
            val day = if (weeks.last().isEmpty()) localDay(now) + weeks.lastIndex * 7 else dates.last()
            schedule.removeAllViews()
            schedule.addView(programCalendar(plan, routines, day) { picker = it })
            controls.removeAllViews()
            val buttons = mutableListOf<Pair<String, () -> Unit>>()
            if (weeks.last().isNotEmpty() && weeks.size < 52) {
                buttons.add("+ Add week" to { weeks.add(mutableListOf()); renderSchedule() })
                buttons.add("Repeat last week" to { weeks.add(weeks.last().toMutableList()); renderSchedule() })
            }
            if (weeks.size > 1 || weeks.last().isNotEmpty()) {
                buttons.add((if (weeks.last().isEmpty()) "Undo week" else "Undo last workout") to {
                    if (weeks.last().isEmpty()) weeks.removeAt(weeks.lastIndex)
                    else weeks.last().removeAt(weeks.last().lastIndex)
                    renderSchedule()
                })
            }
            controls.actions(*buttons.toTypedArray())
            if (weeks.last().size < 7) {
                controls.addView(makeSectionLabel("Week ${weeks.size} · Choose workout ${weeks.last().size + 1}"))
                for (tpl in routines.values) {
                    controls.programRow(makePillButton("+ ${tpl.name}" + if (tpl.archivedAt != null) " (archived)" else "") {
                        weeks.last().add(tpl.id)
                        renderSchedule()
                    })
                }
            }
        }
        name.doAfterTextChanged { picker.rename(programTitle()) }
        host.weekdays(preferred) { renderSchedule() }
        host.programRow(description)
        host.programRow(save)
        host.addView(controls)
        renderSchedule()
        save.setOnClickListener {
            if (r.uiStateFlow.value.authRequired || r.uiStateFlow.value.authChecking || r.uiStateFlow.value.activeUser?.id != userId || r.isWeightCurrentlyEngaged()) return@setOnClickListener
            val plan = TrainingProgram(userId, name.text.toString().trim(), weeks.map { it.toList() },
                description.text.toString().trim(), levels[level],weekdays=preferred.sorted())
            if (runCatching { plan.validate() }.isFailure) {
                Toast.makeText(requireContext(), "Enter a name (1–100 characters), up to 2000 characters about the program and a workout each week.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            save.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    withContext(NonCancellable) {
                        r.localEngine.db.createProgram(plan) {
                            r.canEditProgramForActiveLifter(userId)
                        }
                        r.notifyDirtySync()
                        r.refreshAppState()
                        r.emitLocalBroadcast("templates_updated")
                    }
                    if (isAdded && save.parent != null) renderContent()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (isAdded && save.parent != null) {
                        save.isEnabled = true
                        Toast.makeText(requireContext(), "Could not save. Check the selected routines.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun routinesTabLabel(): String =
        "Saved Routines (${repo.uiStateFlow.value.templates.count { it.archivedAt == null }})"

    /** Sort chips (remembered on this device) and the Archived toggle, under the lifter filter. */
    private fun buildSortRow(archivedCount: Int): LinearLayout {
        val row = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val current = repo.prefs.routineSort
        RoutineSort.values().forEach { option ->
            row.addView(makePillButton(option.label, active = current == option) {
                repo.prefs.routineSort = option
                renderContent()
            }.apply {
                textSize = 11.5f
                contentDescription = "Sort routines: ${option.label}"
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)).apply {
                    marginEnd = dp(6)
                }
            })
        }
        row.addView(View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })
        fun toggleArchive() {
            showArchived = !showArchived
            renderContent()
        }
        val archive = if (showArchived) makeBackButton("Saved routines", ::toggleArchive)
            else makePillButton("Archived ($archivedCount)") { toggleArchive() }.apply { textSize = 11.5f }
        row.addView(archive, -2, dp(48))
        return row
    }

    /** Archive or restore, then refresh the list. History, schedule and blocks are kept either way. */
    private fun setArchived(tpl: WorkoutTemplate, archived: Boolean) {
        // Read now: once the write suspends, the dialog may be closed, and `repo` (requireActivity())
        // would throw then.
        val r = repo
        viewLifecycleOwner.lifecycleScope.launch {
            // Not cancelled by closing the dialog: the write commits either way, and the list and
            // sync have to follow it.
            val updated = withContext(NonCancellable) {
                val result = runCatching { r.localEngine.setTemplateArchived(tpl.id, archived) }.getOrNull()
                r.refreshAppState()
                r.notifyDirtySync()
                r.emitLocalBroadcast("templates_updated")
                result
            }
            if (!isAdded) return@launch
            val msg = when {
                updated == null -> if (archived) "Could not archive \"${tpl.name}\"" else "Could not restore \"${tpl.name}\""
                archived -> "Archived \"${tpl.name}\". Find it under Archived."
                else -> "Restored \"${tpl.name}\" to Saved Routines."
            }
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            renderContent()
        }
    }

    /**
     * Copies [tpl] to [target] (a duplicate for its own lifter), then refreshes the list and sync. The
     * steps are copied as they are (`LocalWorkoutEngine.copyTemplate`); the active lifter and the
     * current workout don't change.
     */
    private fun copyRoutine(tpl: WorkoutTemplate, target: RoutineCopy.Target) {
        if (copyInFlight || repo.uiStateFlow.value.authRequired) return
        copyInFlight = true
        // Read now: once the write suspends, the dialog may be closed, and `repo` (requireActivity())
        // would throw then.
        val r = repo
        renderContent()
        viewLifecycleOwner.lifecycleScope.launch {
            val msg = try {
                // Not cancelled by closing the dialog: the write commits either way, and the list and
                // sync have to follow it.
                withContext(NonCancellable) {
                    val copy = r.localEngine.copyTemplate(tpl.id, target.userId)
                    if (copy != null) {
                        try {
                            r.refreshAppState()
                            r.notifyDirtySync()
                            r.emitLocalBroadcast("templates_updated")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // Defensive (refreshAppState handles its own errors today): the copy is
                            // committed, so it is still reported as copied.
                        }
                    }
                    when {
                        copy == null -> "Could not copy \"${tpl.name}\": the routine or lifter no longer exists."
                        target.duplicate -> "Duplicated \"${tpl.name}\" for ${target.name} as \"${copy.name}\"."
                        // The copy's name differs (shortened past the sync limit, or renamed meanwhile).
                        copy.name != tpl.name -> "Copied \"${tpl.name}\" to ${target.name} as \"${copy.name}\"."
                        else -> "Copied \"${tpl.name}\" to ${target.name}."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UnknownExerciseException) {
                // Its message lists exercise ids, which mean nothing on the kiosk screen.
                "Could not copy \"${tpl.name}\": some of its exercises are missing or deleted. Edit the routine first."
            } catch (e: IllegalArgumentException) {
                "Could not copy \"${tpl.name}\": it has no steps."
            } catch (e: Exception) {
                "Could not copy \"${tpl.name}\"."
            } finally {
                copyInFlight = false
            }
            if (!isAdded) return@launch
            // Closes this routine's panel; one opened for another routine meanwhile stays open.
            if (copySourceId == tpl.id) copySourceId = null
            Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
            renderContent()
        }
    }

    /**
     * The lifter picker for copying [tpl], inline in the Routines tab (no new modal): other lifters
     * first, then a duplicate for its own lifter, with the weight warning and Cancel.
     */
    private fun renderCopyPanel(tpl: WorkoutTemplate) {
        val ui = repo.uiStateFlow.value
        val p = palette
        val owner = ui.users.firstOrNull { it.id == tpl.userId }

        contentContainer.addView(TextView(requireContext()).apply {
            text = "Copy \"${tpl.name}\""
            textSize = 16f
            typeface = SwonalFonts.sansExtraBold(requireContext())
            setTextColor(p.textPrimary)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })
        contentContainer.addView(TextView(requireContext()).apply {
            text = if (owner != null) {
                "Weights are copied from ${owner.name}'s routine — review them before lifting. The schedule and history aren't copied."
            } else {
                "Weights are copied as they are — review them before lifting. The schedule and history aren't copied."
            }
            textSize = 13f
            setTextColor(p.textMuted)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(12)
            }
        })

        val targets = RoutineCopy.targets(ui.users, tpl.userId)
        if (targets.isEmpty()) {
            contentContainer.addView(TextView(requireContext()).apply {
                text = "No lifters to copy to."
                textSize = 13f
                setTextColor(p.textMuted)
                setPadding(0, dp(4), 0, dp(12))
            })
        }
        targets.forEach { target ->
            val label = if (target.duplicate) "Duplicate for ${target.name}" else "Copy to ${target.name}"
            contentContainer.addView(makePillButton(label) {
                copyRoutine(tpl, target)
            }.apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                contentDescription = "$label \"${tpl.name}\""
                isEnabled = !copyInFlight
                alpha = if (copyInFlight) 0.45f else 1f
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
                    bottomMargin = dp(8)
                }
            })
        }

        contentContainer.addView(makePillButton("Cancel") {
            copySourceId = null
            renderContent()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)).apply {
                topMargin = dp(4)
            }
        })
    }

    private fun renderRoutinesTab() {
        val ui = repo.uiStateFlow.value
        val activeUserId = ui.activeUser?.id
        val d = resources.displayMetrics.density
        val p = palette

        // The copy panel replaces the list while it's open; a routine deleted meanwhile closes it.
        copySourceId?.let { id ->
            val source = ui.templates.firstOrNull { it.id == id }
            if (source != null) {
                renderCopyPanel(source)
                return
            }
            copySourceId = null
        }

        val topControls = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        // Horizontal filter chips: Active Lifter, All Lifters, plus individual household profiles
        val filterScroll = HorizontalScrollView(requireContext()).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ).apply { marginEnd = dp(8) }
        }
        val filterRow = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL }
        val filters = mutableListOf("ACTIVE" to "Active Lifter", "ALL" to "All Lifters")
        ui.users.forEach { u -> filters += u.id to u.name }

        filters.forEach { (key, label) ->
            filterRow.addView(makePillButton(label, active = selectedLifterFilter == key) {
                selectedLifterFilter = key
                renderContent()
            }.apply {
                textSize = 11.5f
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)).apply {
                    marginEnd = dp(6)
                }
            })
        }
        filterScroll.addView(filterRow)
        topControls.addView(filterScroll)
        topControls.addView(makeAccentButton("+ New Routine") {
            val fm = parentFragmentManager
            if (!fm.isStateSaved && fm.findFragmentByTag("routine_builder") == null) {
                RoutineBuilderDialog.newInstance(null) { renderContent() }.show(fm, "routine_builder")
            }
        }.apply {
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36))
        })
        contentContainer.addView(topControls)

        val lifterTemplates = ui.templates.filter { tpl ->
            when (selectedLifterFilter) {
                "ALL" -> true
                "ACTIVE" -> activeUserId == null || tpl.userId == activeUserId
                else -> tpl.userId == selectedLifterFilter
            }
        }
        contentContainer.addView(buildSortRow(lifterTemplates.count { it.archivedAt != null }))
        val filtered = RoutineListOrder.visible(lifterTemplates, showArchived, repo.prefs.routineSort)

        if (filtered.isEmpty()) {
            contentContainer.addView(TextView(requireContext()).apply {
                text = if (showArchived) {
                    "No archived routines. Archive one-off workouts you've done to keep the saved list short; they keep their history and can be restored."
                } else {
                    "No saved routines found. Tap '+ New Routine' to create one directly on Tonal!"
                }
                setTextColor(p.textMuted)
                textSize = 13f
                setPadding(dp(8), dp(20), dp(8), dp(20))
            })
            return
        }

        // Today's scheduled routines stay on top in the main list; the chosen sort orders the rest
        // (sortedByDescending is stable).
        val todayDow = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) - 1 // 0=Sun..6=Sat
        val sortedFiltered = if (showArchived) filtered else filtered.sortedByDescending { tpl -> todayDow in tpl.scheduleDays }

        sortedFiltered.chunked(2).forEach { pair ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }
            pair.forEachIndexed { idx, tpl ->
                row.addView(buildRoutineCard(tpl, d).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (idx == 0 && pair.size == 2) marginEnd = dp(10)
                    }
                })
            }
            if (pair.size == 1) {
                // The filler must also be MATCH_PARENT: a WRAP_CONTENT LinearLayout
                // only sizes to its tallest child when every child is MATCH_PARENT,
                // otherwise it uses the fixed-height children and a lone tile collapses.
                row.addView(Space(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                })
            }
            contentContainer.addView(row)
        }
    }

    private fun buildRoutineCard(tpl: WorkoutTemplate, d: Float): LinearLayout {
        val ui = repo.uiStateFlow.value
        val p = palette
        val owner = ui.users.firstOrNull { it.id == tpl.userId }
        val blocks = tpl.blocks.ifEmpty {
            runCatching { SwonalJson.decodeFromString<List<WorkoutBlock>>(tpl.blocksJson) }.getOrDefault(emptyList())
        }
        val totalSets = blocks.sumOf { blk -> blk.items.sumOf { it.sets } }
        val todayDow = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) - 1
        val isArchived = tpl.archivedAt != null
        // An archived routine keeps its schedule (for when it's restored) but isn't today's.
        val isScheduledToday = !isArchived && todayDow in tpl.scheduleDays

        return LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            background = p.elevatedPillDrawable(d, 14f, interactive = false)
            setPadding(dp(14), dp(14), dp(14), dp(14))

            val meta = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            if (owner != null) {
                val ownerColor = ColorMath.parseHexColor(owner.accentColor)
                meta.addView(TextView(requireContext()).apply {
                    text = owner.name
                    textSize = 10.5f
                    typeface = SwonalFonts.sansBold(requireContext())
                    setTextColor(ColorMath.getContrastTextColor(ownerColor))
                    background = GradientDrawable().apply {
                        setColor(ownerColor)
                        cornerRadius = dpf(8f)
                    }
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                })
            }
            if (isArchived) {
                meta.addView(TextView(requireContext()).apply {
                    text = "ARCHIVED"
                    textSize = 9.5f
                    typeface = SwonalFonts.sansExtraBold(requireContext())
                    setTextColor(p.textMuted)
                    background = p.elevatedPillDrawable(d, 7f, interactive = false)
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(6) }
                })
            }
            if (isScheduledToday) {
                meta.addView(TextView(requireContext()).apply {
                    text = "TODAY"
                    textSize = 9.5f
                    typeface = SwonalFonts.sansExtraBold(requireContext())
                    setTextColor(p.successText)
                    background = p.successPillDrawable(d, 7f, interactive = false)
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(6) }
                })
            }
            meta.addView(TextView(requireContext()).apply {
                text = "${blocks.size} blocks • $totalSets sets"
                textSize = 11f
                typeface = SwonalFonts.monoBold(requireContext())
                fontFeatureSettings = "tnum"
                setTextColor(p.textMuted)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(8) }
            })
            addView(meta)

            val nameRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }
            nameRow.addView(TextView(requireContext()).apply {
                text = tpl.name
                textSize = 15f
                typeface = SwonalFonts.sansExtraBold(requireContext())
                setTextColor(p.textPrimary)
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            // In the name row: the action row below has no room for a fourth button.
            nameRow.addView(makePillButton("Copy") {
                if (repo.uiStateFlow.value.authRequired) return@makePillButton
                copySourceId = tpl.id
                renderContent()
            }.apply {
                textSize = 12f
                contentDescription = "Copy ${tpl.name} to a lifter"
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)).apply {
                    marginStart = dp(8)
                }
            })
            addView(nameRow)

            if (!tpl.description.isNullOrBlank()) {
                addView(TextView(requireContext()).apply {
                    text = tpl.description
                    textSize = 12f
                    setTextColor(p.textMuted)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(4) }
                })
            }

            if (blocks.isNotEmpty()) {
                val summary = blocks.joinToString(" • ") { blk ->
                    "${blk.blockType.replace('_', ' ')} (${blk.items.size})"
                }
                addView(TextView(requireContext()).apply {
                    text = summary
                    textSize = 10f
                    typeface = SwonalFonts.monoBold(requireContext())
                    setTextColor(p.accentInk)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8) }
                })
            }

            // Interactive 7-day schedule pill selector (0=Sun..6=Sat)
            val dayLabels = listOf("S", "M", "T", "W", "T", "F", "S")
            val scheduleRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }
            dayLabels.forEachIndexed { dayIdx, letter ->
                val active = dayIdx in tpl.scheduleDays
                scheduleRow.addView(TextView(requireContext()).apply {
                    text = letter
                    textSize = 10.5f
                    gravity = Gravity.CENTER
                    typeface = SwonalFonts.monoBold(requireContext())
                    setTextColor(if (active) p.accentTextColor else p.textMuted)
                    background = if (active) p.accentPillDrawable(d, 8f) else p.elevatedPillDrawable(d, 8f)
                    layoutParams = LinearLayout.LayoutParams(0, dp(28), 1f).apply {
                        if (dayIdx < dayLabels.lastIndex) marginEnd = dp(4)
                    }
                    setOnClickListener {
                        val next = if (active) tpl.scheduleDays - dayIdx else (tpl.scheduleDays + dayIdx).sorted()
                        repo.updateTemplateSchedule(tpl, next)
                        renderContent()
                    }
                })
            }
            addView(scheduleRow)

            addView(View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(1, 0, 1f)
            })

            val actionRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }
            actionRow.addView(makePillButton("Edit") {
                val fm = parentFragmentManager
                if (!fm.isStateSaved && fm.findFragmentByTag("routine_builder") == null) {
                    RoutineBuilderDialog.newInstance(tpl.id) { renderContent() }.show(fm, "routine_builder")
                }
            }.apply {
                textSize = 12f
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(48)
                ).apply { marginEnd = dp(8) }
            })
            actionRow.addView(makePillButton(if (isArchived) "Restore" else "Archive") {
                setArchived(tpl, archived = !isArchived)
            }.apply {
                textSize = 12f
                contentDescription = if (isArchived) "Restore ${tpl.name} to saved routines" else "Archive ${tpl.name}"
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(48)
                ).apply { marginEnd = dp(8) }
            })
            // "Start Today" (not "Start Today's Routine") so the label fits beside Edit and Archive.
            actionRow.addView(makeAccentButton(if (isFullScreen) "Preview routine" else if (isScheduledToday) "Start Today" else "Start Routine") {
                preview(tpl.copy(blocks = blocks))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            })
            addView(actionRow)
        }
    }

    private var browser: ExerciseBrowser? = null

    private fun renderExercisesTab() {
        val ui = repo.uiStateFlow.value
        if (isFullScreen) {
            val search = searchInput("Search movements...")
            val library = ExerciseBrowser(requireActivity() as MainActivity, viewLifecycleOwner, palette, ui, search) { ex ->
                val state = repo.uiStateFlow.value
                if (isResumed && !parentFragmentManager.isStateSaved && canBrowse(state) &&
                    repo.workoutScreenMayChange() && ex in state.exercises) {
                    dismissKeyboard(search)
                    browser?.stopDemo()
                    chooseMovement(ex)
                }
            }
            browser = library
            contentContainer.addView(library,-1,-2)
            return
        }
        val d = resources.displayMetrics.density
        val allMuscles = listOf("ALL") + ui.exercises.map { it.muscleGroup }.distinct().sorted()
        val accessories = listOf("ALL") + AccessoryCatalog.ALL

        val searchRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val searchBox = searchInput("Search movements...", searchQuery).apply {
            layoutParams = LinearLayout.LayoutParams(
                0,
                dp(42),
                1f
            ).apply { marginEnd = dp(8) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    searchQuery = s?.toString().orEmpty()
                    renderExerciseListOnly()
                }
            })
        }
        val diceBtn = makePillButton("🎲", active = true) {
            val currentUi = repo.uiStateFlow.value
            val q = searchQuery.trim().lowercase()
            val pool = currentUi.exercises.filter { ex ->
                (selectedMuscle == "ALL" || ex.muscleGroup == selectedMuscle) &&
                    (selectedAccessory == "ALL" || ex.accessory == selectedAccessory) &&
                    (q.isEmpty() || ex.name.lowercase().contains(q) || ex.muscleGroup.lowercase().contains(q))
            }.ifEmpty { currentUi.exercises }
            if (pool.isNotEmpty()) {
                val currentId = currentUi.activeExercise?.id
                val candidates = pool.filter { it.id != currentId }.ifEmpty { pool }
                val picked = candidates.random()
                chooseMovement(picked)
            }
        }.apply {
            textSize = 18f
            contentDescription = "Random workout"
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(42))
        }
        searchRow.addView(searchBox)
        searchRow.addView(diceBtn)
        contentContainer.addView(searchRow)

        // Scrolls like the muscle row so the accessory chips never clip on a narrow dialog.
        val accScroll = HorizontalScrollView(requireContext()).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val accRow = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL }
        accessories.forEach { acc ->
            accRow.addView(makePillButton(AccessoryCatalog.label(acc), active = selectedAccessory == acc, mono = true) {
                selectedAccessory = acc
                renderContent()
            }.apply {
                textSize = if (isFullScreen) 18f else 10.5f
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(if (isFullScreen) 54 else 32)
                ).apply { marginEnd = dp(6) }
            })
        }
        accScroll.addView(accRow)
        contentContainer.addView(accScroll)

        val muscleScroll = HorizontalScrollView(requireContext()).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val muscleRow = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL }
        allMuscles.forEach { m ->
            muscleRow.addView(makePillButton(m, active = selectedMuscle == m) {
                selectedMuscle = m
                renderContent()
            }.apply {
                textSize = if (isFullScreen) 18f else 11f
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(if (isFullScreen) 54 else 32)
                ).apply { marginEnd = dp(6) }
            })
        }
        muscleScroll.addView(muscleRow)
        contentContainer.addView(muscleScroll)

        val listHost = LinearLayout(requireContext()).apply {
            tag = "exercise_list_host"
            orientation = LinearLayout.VERTICAL
        }
        contentContainer.addView(listHost)
        populateExerciseGroups(listHost, d)
    }

    private fun renderExerciseListOnly() {
        val host = contentContainer.findViewWithTag<LinearLayout>("exercise_list_host") ?: return
        host.removeAllViews()
        populateExerciseGroups(host, resources.displayMetrics.density)
    }

    private fun populateExerciseGroups(host: LinearLayout, d: Float) {
        val ui = repo.uiStateFlow.value
        val p = palette
        val q = searchQuery.trim().lowercase()
        val prByEx = ui.prs.associateBy { it.exerciseId }

        val filtered = ui.exercises.filter { ex ->
            (selectedMuscle == "ALL" || ex.muscleGroup.equals(selectedMuscle, ignoreCase = true)) &&
                (selectedAccessory == "ALL" || ex.accessory.equals(selectedAccessory, ignoreCase = true)) &&
                (q.isEmpty() || ex.name.lowercase().contains(q) || ex.muscleGroup.lowercase().contains(q))
        }

        val grouped = filtered.groupBy { it.muscleGroup }.toSortedMap()
        val forceExpand = q.isNotEmpty() || selectedMuscle != "ALL" || selectedAccessory != "ALL"

        if (grouped.isEmpty()) {
            host.addView(TextView(requireContext()).apply {
                text = "No matching exercises."
                setTextColor(p.textMuted)
                setPadding(dp(8), dp(16), dp(8), dp(16))
            })
            return
        }

        grouped.forEach { (muscle, list) ->
            val isExpanded = forceExpand || expandedGroups.contains(muscle) || grouped.size == 1
            val header = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = p.elevatedPillDrawable(d, 10f)
                setPadding(dp(12), dp(9), dp(12), dp(9))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (expandedGroups.contains(muscle)) expandedGroups.remove(muscle)
                    else expandedGroups.add(muscle)
                    renderExerciseListOnly()
                }
                addView(TextView(requireContext()).apply {
                    text = "$muscle (${list.size})"
                    textSize = 13f
                    typeface = SwonalFonts.sansBold(requireContext())
                    setTextColor(p.textPrimary)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(TextView(requireContext()).apply {
                    text = if (isExpanded) "▾" else "▸"
                    textSize = 14f
                    setTextColor(p.accentInk)
                })
            }
            host.addView(header)

            if (isExpanded) {
                list.chunked(2).forEach { pair ->
                    val row = LinearLayout(requireContext()).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(6) }
                    }
                    pair.forEachIndexed { idx, ex ->
                        row.addView(buildExerciseTile(ex, prByEx[ex.id]?.oneRepMaxEst, ui.activeUnit, d).apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                                if (idx == 0 && pair.size == 2) marginEnd = dp(6)
                            }
                        })
                    }
                    if (pair.size == 1) {
                        // MATCH_PARENT filler keeps a lone tile visible (see renderRoutinesTab).
                        row.addView(Space(requireContext()).apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                        })
                    }
                    host.addView(row)
                }
            }
        }
    }

    private var preparing = false
    private var previewOrigin = 0
    private var restorePreview: (() -> Unit)? = null

    private fun closePage() {
        if (preparing) return
        val last = libraryFrame.childCount - 1
        if (last <= 0) return
        catalogJob?.cancel()
        libraryFrame.removeViewAt(last)
        libraryFrame.getChildAt(last - 1).visibility = View.VISIBLE
        pageReady()
        if (last == 1) browser?.render()
        if (last <= previewOrigin) {
            restorePreview = null
            previewOrigin = 0
        } else if (previewOrigin > 0) restorePreview?.invoke()
    }

    private fun pushPage(page: View) {
        libraryFrame.getChildAt(libraryFrame.childCount - 1).visibility = View.GONE
        libraryFrame.addView(page, -1, -1)
        pageReady()
    }

    private fun pageTitle(text: String, size: Int = 30) = TextView(requireContext()).apply {
        this.text = text
        textSize = size.toFloat()
        typeface = SwonalFonts.sansBold(context)
        setTextColor(palette.textPrimary)
        setPadding(dp(8),dp(12),dp(8),dp(12))
    }

    private fun canBrowse(ui: com.swonal.kiosk.net.KioskUiState): Boolean {
        val mode = TrainingHome.forLifter(ui, homeOwner, repo.isWeightCurrentlyEngaged())
        return mode.canBrowse || (fromLift && mode == TrainingHome.RESUME &&
            ui.routineSteps.isEmpty() && ui.sessionState.activeSessionId == arguments?.getString("session"))
    }

    private fun preview(template: WorkoutTemplate, plan: TrainingProgram? = null, resumeId: String? = null) {
        if (!isFullScreen) {
            repo.startWorkoutTemplate(template)
            returnToLift()
            return
        }
        if (!isResumed || !canBrowse(repo.uiStateFlow.value) || previewOrigin > 0) return
        val steps = Units.flattenTemplateBlocks(template.blocks)
        val shown = repo.uiStateFlow.value
        val exercises = shown.exercises.associateBy { it.id }
        val attachments = steps.associateWith { step ->
            exercises[step.exerciseId]?.let { PreviewAttachment(shown, it, step, template.userId) }
        }
        val page = createCardRoot(30)
        page.addView(LinearLayout(requireContext()).apply {
            gravity = Gravity.CENTER_VERTICAL
            val destination = when {
                plan != null -> "Programs"
                selectedTab == 2 -> "Workouts"
                else -> "Routines"
            }
            addView(makeBackButton(destination) { closePage() }, dp(205), dp(64))
            addView(pageTitle("Workout preview", 25).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0,-2,1f))
            addView(Space(context), dp(205), dp(64))
        })
        val title = plan?.let { programWorkoutName(it, template, exercises.mapValues { entry -> entry.value.muscleGroup }) }
        page.addView(pageTitle(title ?: template.name,40).apply { maxLines=2; ellipsize=TextUtils.TruncateAt.END })
        // Imported rounds can each be a separate item. Only group the preview, never execution.
        val moves = steps.groupBy { it.exerciseId to attachments[it]?.label }.values.toList()
        val count = "${moves.size} ${if (moves.size == 1) "movement" else "movements"}  ·  ${steps.size} ${if (steps.size == 1) "set" else "sets"}"
        page.addView(pageTitle(count,23))
        if (plan != null) {
            val week = ProgramWeek(plan, plan.calendarDays(localDay(System.currentTimeMillis())))
            val day = (week.initial - week.start) % 7 + 1
            page.addView(pageTitle("${plan.name}  ·  Week ${week.page(week.initial)+1}, Day $day",20).apply {
                setTextColor(palette.textMuted)
            })
        }
        val first = steps.firstOrNull()
        val movement = exercises[first?.exerciseId]
        val preview = MovementPreview(requireActivity() as MainActivity,viewLifecycleOwner,palette,repo.uiStateFlow.value.serverUrl)
        val action = if (resumeId != null && plan != null) {
            makeAccentButton("Resume workout") {
                if (page.isShown && canRecover(plan.userId)) startVerified(template, plan, attachments.values, resumeId)
            }.also { recoveryAction = plan.userId to it }
        } else if (first != null && movement != null) {
            makeAccentButton("Start workout") {
                val live = repo.uiStateFlow.value
                if (!page.isShown || !isResumed || parentFragmentManager.isStateSaved || !canBrowse(live)) return@makeAccentButton
                if (movement !in live.exercises) {
                    Toast.makeText(context, "Exercise changed. Reopen the workout.", Toast.LENGTH_LONG).show()
                    return@makeAccentButton
                }
                startVerified(template, plan, attachments.values)
            }
        } else pageTitle("Workout unavailable. Refresh the library.",24)
        action.textSize = 28f
        val entries = moves.map { group ->
            val step = group.first()
            val ex = exercises[step.exerciseId]
            val sets = if (group.size==1) "1 set" else "${group.size} sets"
            PreviewMove(ex,attachments[step]?.label.orEmpty(),step.note ?: ex?.notes,
                "$sets  ·  " + group.map { it.targetLabel() }.distinct().joinToString(" / "),
                ex?.let { "${ArmPositionSets.targetCoords(it)}   ·   ${loadLabel(it, step)}" })
        }
        fun show(index:Int, firstRow:Int) {
            if (resumeId == null && movement != null) {
                action.text = if (index == 0) "Start workout" else "Start workout · ${movement.name}"
            }
            preview.resetContent()
            restorePreview = { show(index,firstRow) }
            preview.showMovement(entries,index,firstRow,action,inspect = { position ->
                val step = moves[position].first()
                val attachment = attachments[step] ?: return@showMovement
                val live = repo.uiStateFlow.value
                if (page.isShown && canBrowse(live)) {
                    if (!attachment.matches(live)) {
                        Toast.makeText(context, "Setup changed. Reopen the workout.", Toast.LENGTH_LONG).show()
                        return@showMovement
                    }
                    preview.stopDemo()
                    chooseMovement(attachment.exercise, attachment)
                }
            },pick = ::show)
        }
        if (entries.isEmpty()) page.addView(action) else {
            page.addView(android.widget.ScrollView(requireContext()).apply { addView(preview,-1,-2) },
                LinearLayout.LayoutParams(-1,0,1f))
            show(0,0)
        }
        previewOrigin = libraryFrame.childCount
        pushPage(page)
    }

    private fun startVerified(
        template: WorkoutTemplate, plan: TrainingProgram?, attachments: Collection<PreviewAttachment?>, resumeId: String? = null
    ) {
        val r = repo
        if (preparing || !canBrowse(r.uiStateFlow.value)) return
        if (!r.workoutScreenMayChange()) {
            Toast.makeText(context,"Wait for the trainer to confirm weight off",Toast.LENGTH_SHORT).show()
            return
        }
        val generation = r.exerciseSelectionGeneration()
        val page = libraryFrame.getChildAt(libraryFrame.childCount - 1)
        preparing = true
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val current = if (plan != null) r.localEngine.db.currentProgramTemplate(plan.userId,plan.id,template.id,plan)
                    else r.localEngine.db.getTemplateById(template.id)
                // Execution reloads this default before the first send. A stale household
                // cache must not let the workout start with a different attachment.
                val lifter = template.userId.ifBlank { r.uiStateFlow.value.activeUser?.id ?: return@launch }
                val savedDefault = r.localEngine.getPreferredAccessory(lifter)
                val stillInterrupted = resumeId == null || (plan != null && r.localEngine.db.interruptedSession(plan) == resumeId)
                if (!isResumed || parentFragmentManager.isStateSaved || !page.isShown ||
                    !canBrowse(r.uiStateFlow.value) || !r.workoutScreenMayChange() || generation != r.exerciseSelectionGeneration()) return@launch
                val live = r.uiStateFlow.value
                if (attachments.any { it == null || !it.matchesStart(live, lifter, savedDefault) } || !stillInterrupted || current == null ||
                    current.userId != template.userId || current.blocks != template.blocks ||
                    current.archivedAt != template.archivedAt) {
                    Toast.makeText(context,"Workout changed. Return to the library to refresh.",Toast.LENGTH_LONG).show()
                } else if ((resumeId == null || canRecover(current.userId)) &&
                    r.startWorkoutTemplateIfCurrent(current, generation, resumeId)) returnToLift()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (isResumed) Toast.makeText(context,"Could not verify workout. Try again.",Toast.LENGTH_LONG).show()
            } finally { preparing = false }
        }
    }

    private fun loadLabel(ex: Exercise, step: com.swonal.kiosk.model.RoutineStep): String {
        if (step.autoWeight || step.programLoadPct != null) return "Personalized at start"
        val unit = repo.uiStateFlow.value.activeUnit
        val bar = BarWeight.isBarMove(ex)
        return BarWeight.compact(step.targetWeightLb,unit,bar) + " " + BarWeight.unitLabel(unit,bar)
    }

    private fun chooseMovement(ex: Exercise, inspection: PreviewAttachment? = null) {
        if (!isFullScreen) {
            repo.selectFreeExercise(ex)
            returnToLift()
            return
        }
        val step = inspection?.step
        if (inspection == null && libraryFrame.childCount != 1) return
        val generation = repo.exerciseSelectionGeneration()
        val shownAttachment = inspection ?: PreviewAttachment(repo.uiStateFlow.value, ex)
        val diagram = ArmGuidePair(requireContext()).apply { applyPalette(palette) }
        val page = createCardRoot(24)
        page.addView(makeBackButton(if (step == null) "Exercise library" else "Workout preview") { closePage() })
        page.addView(makeSectionLabel("Exercise setup"))
        page.addView(pageTitle(ex.name,39))
        if (step != null) page.addView(pageTitle("Set ${step.setNumber} of ${step.totalSetsInItem}  ·  ${step.targetLabel()}",22))
        val host = requireActivity() as MainActivity
        val url = host.resolveMediaUrl(repo.uiStateFlow.value.serverUrl, ex.mediaUrl)
        val video = url?.substringBefore('?')?.substringAfterLast('.')?.lowercase() in listOf("mp4", "webm")
        val playerView = if (video) PlayerView(requireContext()).apply { useController = false } else null
        if (url != null) {
            val media = playerView ?: FormDemoImage(requireContext()).apply {
                showDemo(url, viewLifecycleOwner.lifecycleScope)
                setOnClickListener { togglePlayback() }
            }
            page.addView(media, LinearLayout.LayoutParams(-1, 0, 1.3f))
        }
        page.addView(makeSectionLabel(shownAttachment.label + "  ·  " + ArmPositionSets.targetCoords(ex)).apply { textSize = 24f })
        if (!com.swonal.kiosk.model.OffTonal.isOffTonal(ex)) page.addView(diagram, LinearLayout.LayoutParams(-1, 0, 1f))
        (step?.note ?: ex.notes)?.takeIf { it.isNotBlank() }?.let { cue ->
            page.addView(makeSectionLabel(cue).apply { setAllCaps(false); textSize = 21f; maxLines = 3; ellipsize = TextUtils.TruncateAt.END })
        }
        if (step != null) {
            page.addView(pageTitle("Target load   ·   ${loadLabel(ex, step)}",24))
        }
        if (inspection == null) page.addView(makeAccentButton("Ready to lift") {
            val ui = repo.uiStateFlow.value
            if (!isResumed || parentFragmentManager.isStateSaved || page.parent !== libraryFrame ||
                !canBrowse(ui)) return@makeAccentButton
            if (generation != repo.exerciseSelectionGeneration() || !shownAttachment.matches(ui)) {
                Toast.makeText(context, "Setup changed. Check the attachment again.", Toast.LENGTH_LONG).show()
                closeCatalog()
                renderContent()
                return@makeAccentButton
            }
            repo.selectFreeExercise(ex)
            returnToLift()
        }.apply { minimumHeight = dp(76); textSize = 24f })
        pushPage(page)
        catalogJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val player = if (playerView != null && url != null) ExoPlayer.Builder(host).build() else null
                try {
                    if (player != null && url != null && playerView != null) {
                        playerView.player = player
                        player.volume = 0f
                        player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
                        host.prepareFormVideo(player, url)
                        player.playWhenReady = true
                        playerView.setOnClickListener { player.playWhenReady = !player.playWhenReady }
                    }
                    combine(repo.telemetryFlow, repo.motorUnreachableFlow) { frame, unreachable ->
                        frame to !unreachable
                    }.collect { (frame, connected) ->
                        diagram.bind(frame, ex, connected && repo.workoutScreenMayChange())
                    }
                } finally {
                    playerView?.player = null
                    player?.release()
                }
            }
        }
    }

    private fun buildExerciseTile(ex: Exercise, oneRmLb: Double?, unit: String, d: Float): LinearLayout {
        val p = palette
        return LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            background = p.elevatedPillDrawable(d, 12f)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                chooseMovement(ex)
            }

            addView(TextView(requireContext()).apply {
                text = ex.name
                textSize = 13f
                typeface = SwonalFonts.sansBold(requireContext())
                setTextColor(p.textPrimary)
            })

            val metaText = buildString {
                append("${repo.uiStateFlow.value.accessoryFor(ex)} • ${ArmPositionSets.targetCoords(ex)}")
                if (oneRmLb != null && oneRmLb > 0) {
                    // A Smart Bar move's 1RM as the bar total ([BarWeight]), like its dial.
                    val bar = BarWeight.isBarMove(ex)
                    append(" • 1RM ${BarWeight.compact(oneRmLb, unit, bar)} ${BarWeight.unitLabel(unit, bar)}")
                }
            }
            addView(TextView(requireContext()).apply {
                text = metaText
                textSize = 10.5f
                typeface = SwonalFonts.monoBold(requireContext())
                fontFeatureSettings = "tnum"
                setTextColor(p.accentInk)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) }
            })
        }
    }
}

/** The setup displayed to the lifter must still match the selection at Ready or Start. */
internal class PreviewAttachment(
    ui: KioskUiState,
    val exercise: Exercise,
    val step: RoutineStep? = null,
    templateOwner: String? = null
) {
    private val viewer = ui.activeUser?.id
    private val lifter = templateOwner?.takeIf { it.isNotBlank() } ?: viewer
    val label = ui.accessoryFor(exercise, step, lifter)

    fun matches(live: KioskUiState) = viewer != null && viewer == live.activeUser?.id &&
        live.users.any { it.id == lifter } && exercise in live.exercises &&
        label == live.accessoryFor(exercise, step, lifter)

    fun matchesStart(live: KioskUiState, owner: String, savedDefault: String?) =
        owner == lifter && live.preferredAccessories[owner] == savedDefault && matches(live)
}
