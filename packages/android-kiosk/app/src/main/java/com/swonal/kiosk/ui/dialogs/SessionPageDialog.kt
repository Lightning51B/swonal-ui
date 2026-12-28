package com.swonal.kiosk.ui.dialogs

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.media3.exoplayer.ExoPlayer
import android.view.TextureView
import androidx.media3.ui.AspectRatioFrameLayout
import com.swonal.kiosk.ui.views.RestScreen
import com.swonal.kiosk.ui.views.RestScreen.Action
import com.swonal.kiosk.ui.MainActivity
import com.swonal.kiosk.ui.views.FormDemoImage
import kotlinx.coroutines.awaitCancellation
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.swonal.kiosk.model.BarWeight
import com.swonal.kiosk.model.Units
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

/** Remember a presented page, never a failed attempt. Back stays dismissed for this step. */
internal class RestPresentation {
    private var shown: StageKey? = null
    fun pending(stage: StageKey, resting: Boolean): Boolean {
        if (!resting) shown = null
        return resting && stage.owner != null && stage.session != null && shown != stage
    }
    fun presented(stage: StageKey) { shown = stage }
}

/** Read-only between-set and session pages. Revalidate the session before every action. */
class SessionPageDialog : BaseSwonalDialog() {
    override val isFullScreen = true
    private lateinit var body: LinearLayout
    private var recovery: RestScreen? = null
    private var selected: String? = null
    private var confirming = false
    private var lastUi: KioskUiState? = null
    internal val rest get() = requireArguments().getBoolean("rest")
    private val previewOnly get() = requireArguments().getBoolean("previewOnly")
    private fun valid(ui: KioskUiState): Boolean {
        val args = requireArguments()
        return !ui.authChecking && !ui.authRequired && ui.safetyEvent == null &&
            ui.activeUser?.id == args.getString("owner") && ui.sessionState.activeSessionId == args.getString("session") &&
            (!rest || ((previewOnly || ui.restSecondsRemaining > 0) && ui.currentStepIdx == args.getInt("index") &&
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

    private fun guarded(action: () -> Unit): () -> Unit = {
        if (isResumed && !parentFragmentManager.isStateSaved && valid(repo.uiStateFlow.value)) action()
    }

    private fun button(title: String, primary: Boolean = false, action: () -> Unit): TextView {
        val guarded = guarded(action)
        return (if (primary) makeAccentButton(title,guarded) else makePillButton(title,onClick = guarded)).apply {
            minimumHeight = dp(76)
            textSize = 25f
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        confirming = state?.getBoolean("confirm") ?: requireArguments().getBoolean("exit")
        val destination = if (repo.uiStateFlow.value.routineSteps.isEmpty()) "Free Lift" else "Workout"
        if (rest) return RestScreen(requireContext(), palette, previewOnly, destination).also {
            recovery = it
            it.onAction = ::restAction
        }
        val root = createCardRoot(32)
        val header = LinearLayout(requireContext()).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(makeBackButton(destination, guarded { dismiss() }),dp(170),dp(68))
        header.addView(label("Training history",25).apply { gravity = Gravity.CENTER },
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
                launch {
                    repo.telemetryFlow.collect { frame ->
                        if (frame.weightEnabled) dismissAllowingStateLoss()
                        else recovery?.updateArms?.invoke(frame, repo.workoutScreenMayChange())
                    }
                }
                launch {
                    repo.motorUnreachableFlow.collect { unreachable ->
                        recovery?.updateArms?.invoke(repo.telemetryFlow.value, !unreachable && repo.workoutScreenMayChange())
                    }
                }
                launch { repo.localDaemon.localTelemetry.collect { if (it.weightEnabled) dismissAllowingStateLoss() } }
                repo.uiStateFlow.collect { ui ->
                    if (!valid(ui)) {
                        view.visibility = View.INVISIBLE
                        dismissAllowingStateLoss()
                        return@collect
                    }
                    val previous = lastUi
                    val changed = previous == null || previous.currentSetLogs() != ui.currentSetLogs() ||
                        previous.activeUnit != ui.activeUnit || previous.currentStep != ui.currentStep
                    val screen = recovery
                    if (screen != null) {
                        if (previous == null) {
                            screen.showTarget(ui)
                            screen.updateArms?.invoke(repo.telemetryFlow.value, repo.workoutScreenMayChange())
                            loadDemo(screen,ui)
                        }
                        if (changed) screen.result(ui,ui.lastSet(),selected != null)
                        if (previous?.restSecondsRemaining != ui.restSecondsRemaining || previous.restPaused != ui.restPaused) {
                            screen.tick(ui.restSecondsRemaining,ui.restPaused)
                        }
                    } else if (changed) draw(ui)
                    lastUi = ui
                }
            }
        }
    }

    private fun KioskUiState.lastSet() = currentSetLogs()?.maxByOrNull { it.timestamp.ifBlank { it.createdAt } }
    private var player: ExoPlayer? = null
    private var diagram: FormDemoImage? = null

    override fun onDestroyView() {
        recovery = null
        diagram = null
        lastUi = null
        super.onDestroyView()
    }

    private fun restAction(action: Action) {
        if (action == Action.OFF) {
            repo.disableWeight(reportIfUnanswered = true)
            dismissAllowingStateLoss()
            return
        }
        val ui = repo.uiStateFlow.value
        val screen = recovery ?: return
        if (!isResumed || parentFragmentManager.isStateSaved || !valid(ui)) return
        when (action) {
            Action.BACK -> dismiss()
            Action.EXTEND -> repo.addRestSeconds(15)
            Action.PAUSE -> repo.toggleRestPause()
            Action.SKIP -> if (previewOnly) dismiss() else repo.skipRestTimer()
            Action.SETUP -> if (repo.workoutScreenMayChange()) {
                dismiss()
                (activity as? MainActivity)?.reviewCurrentSetup()
            }
            Action.PLAY -> {
                val video = player
                val playing = if (video != null) {
                    video.playWhenReady = !video.playWhenReady
                    video.playWhenReady
                } else diagram?.togglePlayback()
                if (playing == null) {
                    if (repo.workoutScreenMayChange()) screen.toggleDemo()
                } else screen.play.text = if (playing) "Ⅱ  Form demo" else "▶  Form demo"
            }
            Action.EXPAND -> if (repo.workoutScreenMayChange()) screen.toggleDemo()
            Action.RESULT -> {
                val log = ui.lastSet() ?: return
                selected = log.id.takeUnless { it == selected }
                screen.result(ui,log,selected != null)
            }
            Action.OFF -> Unit
        }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun loadDemo(screen: RestScreen, ui: KioskUiState) {
        if (!ui.showDemoPip) return
        val host = activity as? MainActivity ?: return
        val exercise = ui.activeExercise ?: return
        val url = host.resolveMediaUrl(ui.serverUrl, exercise.mediaUrl) ?: return
        val scope = viewLifecycleOwner.lifecycleScope
        if (url.substringBefore('?').substringBefore('#').substringAfterLast('.').lowercase() !in listOf("mp4", "webm")) {
            diagram = FormDemoImage(host).apply {
                setPadding(0, 0, 0, 58)
                showDemo(url, scope)
                screen.media.addView(this, -1, -1)
            }
            return
        }
        scope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val video = ExoPlayer.Builder(host).build()
                val texture = TextureView(host)
                val frame = AspectRatioFrameLayout(host)
                frame.addView(texture,-1,-1)
                screen.media.removeAllViews()
                screen.media.addView(frame,android.widget.FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
                player = video
                try {
                    video.setVideoTextureView(texture)
                    video.volume = 0f
                    video.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
                    video.addListener(object : androidx.media3.common.Player.Listener {
                        override fun onVideoSizeChanged(size: androidx.media3.common.VideoSize) {
                            if (size.height > 0) frame.setAspectRatio(size.width.toFloat()/size.height)
                        }
                        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                            if (player !== video || recovery !== screen) return
                            player = null
                            screen.play.text = "Demo unavailable"
                        }
                    })
                    host.prepareFormVideo(video, url)
                    video.playWhenReady = true
                    screen.play.text = "Ⅱ  Form demo"
                    awaitCancellation()
                } finally {
                    if (player === video) player = null
                    video.release()
                }
            }
        }
    }

    private fun draw(ui: KioskUiState) {
        lastUi = ui
        body.removeAllViews()
        val logs = ui.currentSetLogs()
        fun result(log: com.swonal.kiosk.model.SetLog) {
            val bar = BarWeight.isBarMove(log.exerciseId,ui.exercises)
            val name = log.exercise?.name ?: ui.exercises.find { it.id == log.exerciseId }?.name ?: "Set ${log.setNumber}"
            val weight = BarWeight.compact(log.weightLb,ui.activeUnit,bar) + " " + BarWeight.unitLabel(ui.activeUnit,bar)
            val reps = log.repsCompleted + (log.assistedReps ?: 0)
            card().apply {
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
        fun create(ui: KioskUiState, rest: Boolean = false, exit: Boolean = false, previewOnly: Boolean = false) = SessionPageDialog().apply {
            arguments = Bundle().apply {
                putString("owner",ui.activeUser?.id)
                putString("session",ui.sessionState.activeSessionId)
                putInt("index",ui.currentStepIdx)
                putString("exercise",ui.activeExercise?.id)
                putBoolean("rest",rest)
                putBoolean("previewOnly",previewOnly)
                putBoolean("exit",exit)
            }
        }
    }
}
