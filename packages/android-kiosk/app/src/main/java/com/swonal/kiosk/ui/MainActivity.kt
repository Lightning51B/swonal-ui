package com.swonal.kiosk.ui

import com.swonal.kiosk.ui.ConsoleMotion
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Outline
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.content.res.ColorStateList
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import com.swonal.kiosk.model.User
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.load
import com.swonal.kiosk.BuildConfig
import com.swonal.kiosk.R
import com.swonal.kiosk.SwonalApp
import com.swonal.kiosk.audio.DeviceVolumePolicy
import com.swonal.kiosk.audio.DeviceVolumeState
import com.swonal.kiosk.audio.SwonalSoundEngine
import com.swonal.kiosk.audio.VolumeKeyAdoption
import com.swonal.kiosk.databinding.ActivityKioskBinding
import com.swonal.kiosk.model.AccessoryCatalog
import com.swonal.kiosk.model.ArmAlignmentHelper
import com.swonal.kiosk.model.BarTotalNotice
import com.swonal.kiosk.model.BarWeight
import com.swonal.kiosk.db.history.BarHistoryQueries
import com.swonal.kiosk.model.AssistedRepTracker
import com.swonal.kiosk.model.AutoCompleteSetTimer
import com.swonal.kiosk.model.ArmAlignmentStatus
import com.swonal.kiosk.model.ArmPositions
import com.swonal.kiosk.model.WorkoutProgress
import com.swonal.kiosk.model.ArmGuide
import com.swonal.kiosk.model.ArmGuideState
import com.swonal.kiosk.model.ArmGuideVisibility
import com.swonal.kiosk.model.Exercise
import com.swonal.kiosk.model.OffTonal
import com.swonal.kiosk.model.CoachSuggestedAction
import com.swonal.kiosk.model.ColorMath
import com.swonal.kiosk.model.ModeCombos
import com.swonal.kiosk.model.SymmetryStatus
import com.swonal.kiosk.model.TelemetryFrame
import com.swonal.kiosk.model.Units
import com.swonal.kiosk.model.VbtMetrics
import com.swonal.kiosk.model.CardMode
import com.swonal.kiosk.model.WorkoutCard
import com.swonal.kiosk.model.WorkoutLayout
import com.swonal.kiosk.model.WeightOffGate
import com.swonal.kiosk.model.WorkoutLayoutGate
import com.swonal.kiosk.model.PrHit
import com.swonal.kiosk.model.RepAdjustPolicy
import com.swonal.kiosk.model.SidesLabel
import com.swonal.kiosk.model.StartPointNotice
import com.swonal.kiosk.model.SwonalJson
import com.swonal.kiosk.model.WorkoutSession
import kotlinx.serialization.encodeToString
import com.swonal.kiosk.net.KioskEffect
import com.swonal.kiosk.net.KioskUiState
import com.swonal.kiosk.net.MISSING_EXERCISE_HINT
import com.swonal.kiosk.net.MISSING_EXERCISE_TITLE
import com.swonal.kiosk.net.SwonalRepository
import com.swonal.kiosk.net.TelemetryDisplayMode
import com.swonal.kiosk.server.TrainerCameraPreview
import com.swonal.kiosk.theme.FontRole
import com.swonal.kiosk.ui.views.FloatingTrainerCamera
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette
import com.swonal.kiosk.theme.SwonalThemeTokens
import com.swonal.kiosk.theme.ThemeFontFamily
import com.swonal.kiosk.theme.ThemeStyle
import com.swonal.kiosk.theme.ThemeStyleGate
import com.swonal.kiosk.theme.withStyle
import com.swonal.kiosk.ui.dialogs.AppDrawerDialog
import com.swonal.kiosk.ui.dialogs.AuthLockDialog
import com.swonal.kiosk.ui.dialogs.CoachPromptDialog
import com.swonal.kiosk.ui.dialogs.CompanionQrDialog
import com.swonal.kiosk.ui.dialogs.DiagnosticsDialog
import com.swonal.kiosk.media.MediaPlaybackSnapshot
import com.swonal.kiosk.ui.dialogs.MediaBrowserDialog
import com.swonal.kiosk.ui.dialogs.MusicPickerDialog
import com.swonal.kiosk.ui.dialogs.PostWorkoutSummaryDialog
import com.swonal.kiosk.ui.dialogs.RepCountDialog
import com.swonal.kiosk.ui.dialogs.showRepPromptClosedNotice
import com.swonal.kiosk.ui.dialogs.SafetyDisclaimerDialog
import com.swonal.kiosk.ui.dialogs.SpotifyPairDialog
import com.swonal.kiosk.ui.dialogs.SwocialDialog
import com.swonal.kiosk.ui.dialogs.WeightKeypadDialog
import com.swonal.kiosk.ui.dialogs.WorkoutLibraryDialog
import com.swonal.kiosk.ui.dialogs.TrainingHome
import com.swonal.kiosk.ui.dialogs.TrainingHomeDialog
import com.swonal.kiosk.ui.dialogs.SessionPageDialog
import com.swonal.kiosk.ui.dialogs.StageKey
import com.swonal.kiosk.ui.dialogs.RestPresentation
import com.swonal.kiosk.ui.history.CelebrationGuard
import com.swonal.kiosk.ui.history.PrCelebration
import com.swonal.kiosk.ui.history.PrCelebrationOverlay
import com.swonal.kiosk.ui.history.SummaryQueue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityKioskBinding
    private val trainingPanel by lazy { TrainingPanel(this, binding, app.repository) }
    private val programStrip by lazy { ProgramStrip(binding.programStrip, app.repository, { currentPalette },
        open = ::showProgram) }
    private lateinit var floatingTrainerCamera: FloatingTrainerCamera
    private lateinit var app: SwonalApp

    private var currentPalette: SwonalPalette = SwonalThemeTokens.resolve("dark", "#00F0FF")

    /** The one-time Smart Bar note over the exercise heading ([BarTotalNotice]); made in [observeStateFlows]. */
    private var barTotalNoticeCard: BarTotalNoticeCard? = null
    private var prCelebration: PrCelebrationOverlay? = null
    /** Hides [prCelebration] and stops its sound when the lifter starts lifting. */
    private val celebrationGuard = CelebrationGuard()
    /**
     * The key and style of the last celebration handed to the overlay: a mid-rep event with both
     * updates the pop-up still up in place (its award line); any other is a new pop-up.
     */
    private var celebrationKey: String? = null
    private var celebrationStyle: PrCelebration.Style? = null
    /**
     * Workout summaries waiting to show (locked, weight on, or another summary still up) and the one
     * on screen, so a lock can take it back. Saved state.
     */
    private var workoutSummaries = SummaryQueue<KioskEffect.ShowWorkoutSummary>()
    private var lastPaletteKey: String = ""
    /** The font family [applyUiFonts] last set on the main screen's views. */
    private var appliedFontFamily: ThemeFontFamily? = null
    private var profileMenu: PopupWindow? = null
    private var lastUsersKey: String = ""
    private var lastMediaUrl: String? = null
    private var lastMediaGeneration = -1L
    private var lastMediaEpoch = -1L
    private var lastAlbumArtUrl: String? = null
    private var exoPlayer: ExoPlayer? = null
    private var seekingVolume: Boolean = false
    private var seekingDeviceVolume: Boolean = false
    /** The speaker icon's last drawn state (null = not drawn yet), so a render only swaps the image on change. */
    private var deviceVolumeIconSilent: Boolean? = null
    /** Whether the DEVICE row last drew Silent Mode's lock (null = not drawn yet). */
    private var deviceVolumeHeldShown: Boolean? = null
    /** The speaker icon's current 48dp touch area in [deviceMuteTouchHost] coordinates, so a layout pass only rebuilds it on change. */
    private var deviceMuteTouchBounds: HitBounds? = null
    /** The view holding the speaker icon's widened touch area: musicDock, or the speaker-button popup while the row is in it. */
    private var deviceMuteTouchHost: ViewGroup? = null
    private val deviceMuteTouchListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateDeviceMuteTouchTarget() }
    private val volumeKeys by lazy { VolumeKeyAdoption(app.deviceVolume) }
    private var statusDotAnimator: ObjectAnimator? = null
    private var inlineVoiceActive: Boolean = false
    private var inlineVoiceLoading: Boolean = false
    private var offlineVoiceRecognizer: com.swonal.kiosk.audio.OfflineVoiceRecognizer? = null
    private var inlineVoiceJob: kotlinx.coroutines.Job? = null
    private val inlineMicPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            // The lifter's layout may have hidden the Voice toggle while the permission prompt was
            // up (a profile handover): don't start Voice with no way to stop it.
            if (shownLayout.offersVoiceToggle) startInlineVoiceControl()
        } else {
            Toast.makeText(this, "Microphone permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    // 30Hz hot-path state caches (eliminates per-frame Drawable allocations & requestLayout() storms!)
    private var lastRepCount: Int = Int.MIN_VALUE
    /** The −1 / +1 buttons' last rendered state (see [renderRepAdjust]); null forces a render. */
    private var lastRepAdjustButtons: RepAdjustPolicy.Buttons? = null
    private var lastWeightCenterInfo: String = ""
    private var lastArmSyncKey: String? = null
    private var lastArmExerciseId: String? = null
    private var lastArmStatus: ArmAlignmentStatus? = null
    private var lastArmGuide: ArmGuideState? = null
    private var lastArmGuideExercise: Exercise? = null
    private var lastArmGuideArms: ArmPositions? = null
    private val armGuideVisibility = ArmGuideVisibility()
    /** Weight on by any telemetry, or asked for and not yet answered, at the last [renderArmGuides]; [onWeightObserved] renders again when it changes. */
    private var armGuideWeightOn = false

    /**
     * Renders the arm guides again while a Weight On request is unanswered: if it is refused, the frames
     * don't change, so no telemetry would bring the guides back.
     */
    private val armGuideRecheck = Runnable {
        if (!isFinishing && !isDestroyed) renderArmGuides(app.repository.telemetryFlow.value, app.repository.uiStateFlow.value)
    }
    private var lastAccessory: String = ""
    private var confirmedAccessoryExerciseId: String? = null
    private var confirmedAccessoryName: String? = null
    /** Lifter who confirmed the attachment: another lifter (Work-In handover, profile switch) confirms again. */
    private var confirmedAccessoryUserId: String? = null
    private var lastModeKey: String = ""
    private var lastSymStatus: SymmetryStatus? = null
    private var lastSymBadgeText: String = ""
    private var lastLeftPct: Int = Int.MIN_VALUE
    private var lastRightPct: Int = Int.MIN_VALUE
    private var lastVelCurrentStr: String = ""
    private var lastVelUnitStr: String = ""
    private var lastVelPeakStr: String = ""
    private var lastVelDropStr: String = ""
    private var lastVelDropWarn: Boolean? = null
    private var metricsExpanded = false
    private var pendingStepLayout = false
    private var lastFatigueAlert: Boolean? = null
    private var lastHardwareStatusKey: String = ""
    private var lastPartnerKey: String = ""
    private var bootMotorOutcomeListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null
    private lateinit var screenSleepController: ScreenSleepController

    /** Startup release of a stale daemon maintenance lock; a power action waits for it before locking. */
    private var startupLockReleaseJob: kotlinx.coroutines.Job? = null
    private var pendingAutoUpdateInfo: com.swonal.kiosk.net.AppUpdateInfo? = null
    private var stockHandoffInProgress: Boolean = false
    private var lastObservedWeightEngaged: Boolean = false
    private var lastMotorFaultBannerMode: Int = 0 // 0=none, 1=fault, 2=link_lost
    private var lastObservedAuthRequired: Boolean = false

    /**
     * The lifter's workout-screen layout as shown. [layoutGate] only lets it change while the weight
     * is off, so cards never appear, shrink or vanish under a lifter mid-set.
     */
    private val layoutGate = WorkoutLayoutGate()
    private val shownLayout: WorkoutLayout get() = layoutGate.applied
    /** Whether the AI coach bar can show ([KioskUiState.coachConfigured]), held like [layoutGate]. */
    private val demoGate = WeightOffGate(true)
    private val coachBarGate = WeightOffGate(false)
    private var layoutShowsSymmetry = true
    private var layoutShowsVelocity = true
    private var lastTimeText: String? = null
    private var audioPopup: AudioControlsPopup? = null

    // Auto-Complete Set countdown on the Complete & Log Set button
    private var completeSetIdleBg: Drawable? = null
    private var completeSetCountdownBg: LayerDrawable? = null
    private var lastAutoCompleteActive: Boolean = false
    private var lastAutoCompleteLabel: String = ""

    private var previousStage: StageKey? = null
    private var pendingSetup: StageKey? = null
    private val restPage = RestPresentation()
    private var retryStage = false
    private var lastPreviewLog: String? = null
    private var pendingPreview: StageKey? = null

    internal fun reviewCurrentSetup() {
        if (app.repository.workoutScreenMayChange()) {
            pendingSetup = null
            binding.setupSelector.performClick()
        }
    }

    internal fun openSessionPage(ui: KioskUiState, exit: Boolean = false) {
        val repo = app.repository
        if (ui.authRequired || ui.authChecking || ui.safetyEvent != null || repo.isWeightCurrentlyEngaged()) return
        trainingPanel.close()
        showDialogOnce(SessionPageDialog.TAG) { SessionPageDialog.create(ui, exit = exit) }
    }

    private fun updateStage(ui: KioskUiState) {
        val stage = StageKey.of(ui)
        val prior = previousStage
        if (stage != prior) {
            pendingSetup = stage.takeIf { it.newMovement(prior) && ui.currentStep != null }
            pendingPreview = stage.takeIf {
                ui.previewLogId != null && ui.previewLogId != lastPreviewLog && prior != null &&
                    prior.owner == stage.owner && prior.session == stage.session && stage.step == prior.step + 1
            }
            previousStage = stage
        }
        lastPreviewLog = ui.previewLogId
        val repo = app.repository
        val resting = ui.restSecondsRemaining > 0
        val needsRest = restPage.pending(stage, resting) || pendingPreview == stage
        retryStage = needsRest || (!resting && pendingSetup == stage)
        if (ui.authRequired || ui.safetyEvent != null || repo.isWeightCurrentlyEngaged()) {
            pendingSetup = null
            pendingPreview = null
            return
        }
        if (!retryStage || ui.authChecking || repo.setLogInProgress || workoutSummaries.next() != null ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || isFinishing || isDestroyed ||
            supportFragmentManager.isStateSaved || !repo.workoutScreenMayChange() ||
            supportFragmentManager.fragments.any { it is androidx.fragment.app.DialogFragment }) return
        // The deadline can arrive before the first countdown tick. Don't flash setup first.
        if (!resting && (ui.sessionState.restTimerEndsAt ?: 0L) > System.currentTimeMillis()) return
        if (needsRest) {
            trainingPanel.close()
            SessionPageDialog.create(ui, rest = true, previewOnly = !resting)
                .show(supportFragmentManager, SessionPageDialog.TAG)
            pendingPreview = null
            restPage.presented(stage)
            retryStage = !resting && pendingSetup == stage
            return
        }
        reviewCurrentSetup()
        retryStage = false
    }

    private fun retryPendingStage() {
        if (retryStage && !isFinishing && !isDestroyed) updateStage(app.repository.uiStateFlow.value)
    }

    internal val homeScore = kotlinx.coroutines.flow.MutableStateFlow<StrengthBadge.Shown?>(null)
    internal val homeStreak = kotlinx.coroutines.flow.MutableStateFlow<StreakFlame.Shown?>(null)

    private var enteredOwner: String? = null

    private fun enterConsole(afterSummary: Boolean = false) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || isFinishing || isDestroyed) return
        val ui = app.repository.uiStateFlow.value
        val owner = ui.activeUser?.id ?: return
        if ((!afterSummary && owner == enteredOwner) || ui.authChecking || ui.authRequired) return
        val route = TrainingHome.forLifter(ui, owner, app.repository.isWeightCurrentlyEngaged())
        val firstEntry = enteredOwner == null && !afterSummary
        if (route == TrainingHome.CLOSED || (!firstEntry && route == TrainingHome.RESUME)) {
            enteredOwner = owner
            return
        }
        val fm = supportFragmentManager
        if (!app.prefs.hasAcceptedSafetyDisclaimer || fm.isStateSaved || binding.bootMotorNoticeBanner.visibility == View.VISIBLE ||
            workoutSummaries.next() != null || fm.fragments.any { it is androidx.fragment.app.DialogFragment }) return
        enteredOwner = owner
        TrainingHomeDialog.forOwner(owner, firstEntry && route.canBrowse).show(fm, TrainingHomeDialog.TAG)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enteredOwner = savedInstanceState?.getString("consoleOwner")
        savedInstanceState?.let {
            workoutSummaries = SummaryQueue(
                pending = restoreWorkoutSummaries(it, STATE_PENDING_SUMMARY),
                shown = restoreWorkoutSummaries(it, STATE_SHOWN_SUMMARY).firstOrNull()
            )
        }
        // A summary closed: the next waiting one (if any) may show now.
        supportFragmentManager.registerFragmentLifecycleCallbacks(object : androidx.fragment.app.FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentDestroyed(fm: androidx.fragment.app.FragmentManager, f: androidx.fragment.app.Fragment) {
                if (f is androidx.fragment.app.DialogFragment && f.tag != SUMMARY_TAG && !isChangingConfigurations && !isDestroyed) {
                    window.decorView.post { enterConsole(); retryPendingStage() }
                }
                if (f is WorkoutLibraryDialog && !isFinishing && !isDestroyed) programStrip.invalidate()
                if (f.tag == SUMMARY_TAG && !isFinishing && !isDestroyed && !isChangingConfigurations) {
                    window.decorView.post {
                        if (!isFinishing && !isDestroyed) {
                            maybeShowPendingWorkoutSummary()
                            enterConsole(afterSummary = true)
                        }
                    }
                }
            }
        }, false)
        volumeControlStream = AudioManager.STREAM_MUSIC
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveFullscreen()
        @Suppress("DEPRECATION")
        window.decorView.setOnSystemUiVisibilityChangeListener { visibility ->
            if ((visibility and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION) == 0) {
                window.decorView.postDelayed({
                    if (!isFinishing && !isDestroyed) applyImmersiveFullscreen()
                }, 1200L)
            }
        }

        app = application as SwonalApp
        screenSleepController = ScreenSleepController(this).also { it.attach() }
        binding = ActivityKioskBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val cameraPanel = binding.trainerCameraPanel
        cameraPanel.trainerCameraLive.isSelected = true
        floatingTrainerCamera = FloatingTrainerCamera(
            binding.rootContainer, cameraPanel.root, cameraPanel.trainerCameraDragHandle, binding.loadRow.loadDialView
        ) { app.repository.workoutScreenMayChange() }
        audioPopup = AudioControlsPopup(
            dock = binding.musicDock,
            row = binding.deviceVolumeRow,
            keepClear = listOf(
                binding.queuedWorkoutBanner,
                binding.safetyCutoutBanner,
                binding.motorUnreachableBanner,
                binding.bootMotorNoticeBanner,
                binding.startPointBanner,
                binding.centerLoadStage
            )
        )
        // PR 13: touch-through celebration layer that keeps clear of the WEIGHT OFF dial; under the
        // auth-lock scrim so a locked kiosk shows nothing.
        prCelebration = PrCelebrationOverlay(this, listOf(binding.loadRow.loadDialView, binding.restTimerOverlay))
            .also { it.attachTo(binding.rootContainer, below = binding.authLockScrim) }

        handleLaunchIntent(intent)

        binding.loadRow.leftCableBar.label = "LEFT"
        binding.loadRow.rightCableBar.label = "RIGHT"
        binding.loadRow.rightArmGuide.isLeft = false
        // The guides use the space outside the cable bars, whatever the dial's size leaves of it
        val gap = 6f * resources.displayMetrics.density
        binding.loadRow.leftCableBar.addOnLayoutChangeListener { bar, _, _, _, _, _, _, _, _ ->
            binding.loadRow.leftArmGuide.availableWidth = (bar.left + binding.loadRow.leftCableBar.trackLeft - gap).toInt()
        }
        binding.loadRow.rightCableBar.addOnLayoutChangeListener { bar, _, _, _, _, _, _, _, _ ->
            val rowWidth = (bar.parent as View).width
            binding.loadRow.rightArmGuide.availableWidth = (rowWidth - bar.left - binding.loadRow.rightCableBar.trackRight - gap).toInt()
        }
        applyTypographyAndClipping()
        wireClickListeners()
        installDeviceMuteTouchTarget()

        app.repository.start()
        supportFragmentManager.setFragmentResultListener(
            SafetyDisclaimerDialog.RESULT_KEY_ACCEPTED,
            this
        ) { _, _ ->
            maybeShowPendingAutoUpdate()
        }
        onBackPressedDispatcher.addCallback(
            this,
            object : androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (trainingPanel.close()) return
                    val repo = app.repository
                    val ui = repo.uiStateFlow.value
                    if (repo.isWeightCurrentlyEngaged()) return
                    if (ui.sessionState.activeSessionId != null) {
                        openSessionPage(ui,exit = true)
                        return
                    }
                    val media = app.mediaStageController.stateFlow.value
                    if (media.isActive && media.isExpanded) {
                        app.mediaStageController.minimize()
                    } else if (TrainingHome.forLifter(ui,ui.activeUser?.id,false).canBrowse) {
                        binding.btnHome.performClick()
                    } else {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            }
        )
        binding.btnLiftHome.setOnClickListener {
            val repo = app.repository
            val ui = repo.uiStateFlow.value
            if (ui.routineSteps.isNotEmpty() || ui.sessionState.partnerModeEnabled) return@setOnClickListener
            when (TrainingHome.forLifter(ui, ui.activeUser?.id, repo.isWeightCurrentlyEngaged())) {
                TrainingHome.CLOSED -> Unit
                TrainingHome.RESUME -> if (ui.sessionState.activeSessionId != null) openSessionPage(ui, exit = true)
                else -> binding.btnHome.performClick()
            }
        }
        binding.btnHome.setOnClickListener {
            trainingPanel.close()
            val ui = app.repository.uiStateFlow.value
            val owner = ui.activeUser?.id ?: return@setOnClickListener
            if (!ui.authRequired && !ui.authChecking && !app.repository.isWeightCurrentlyEngaged()) {
                showDialogOnce(TrainingHomeDialog.TAG) { TrainingHomeDialog.forOwner(owner) }
            }
        }
        binding.btnWorkoutHome.setOnClickListener {
            if (app.repository.workoutScreenMayChange()) binding.btnHome.performClick()
        }
        binding.btnCalendar.setOnClickListener { showProgram(null, null) }
        observeStateFlows()
        renderBootMotorNotice()
        // The boot hook records its result after its root commands finish, which can be long after
        // this activity opened: refresh the notice when it lands.
        bootMotorOutcomeListener = app.prefs.registerBootMotorOutcomeListener {
            runOnUiThread { if (!isFinishing && !isDestroyed) renderBootMotorNotice() }
        }

        // An update an earlier process didn't settle (it died, or the new APK replaced it): finish
        // the daemon handoff, or lock the motor until reboot, before anything releases the lock. Its
        // records are read on IO; the startup release below waits for it. On a fresh start it also
        // cancels an update's relaunch fallback alarm, unless an install may still replace this process.
        val pendingInstallRecovery = com.swonal.kiosk.net.AppUpdateManager.recoverPendingInstall(
            applicationContext,
            app.prefs.localDaemonUrl,
            freshStart = savedInstanceState == null
        )
        // A Restart / Shut Down that didn't take the device down keeps the motor locked until reboot,
        // even across a kiosk process restart. Restoring that reads the disk, so it runs off the main
        // thread, once per process (a recreated activity awaits the same result); power actions and
        // Stock Tonal changes are refused until it is done (MotorAdmission).
        val powerRestore = com.swonal.kiosk.util.DevicePower.restoreAtStartup(applicationContext)
        // Release any stale daemon maintenance lock left over from a completed update on fresh launch,
        // but only once the restore has decided whether a pending Restart / Shut Down owns it.
        // Engaging and updates stay refused (MotorAdmission's startup gate, installed when the process
        // started) until the result below is applied.
        startupLockReleaseJob = lifecycleScope.launch {
            pendingInstallRecovery.join()
            val restored = try {
                powerRestore.await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Fail closed: the startup gate stays installed, and nothing is released.
                android.util.Log.e("SwonalPower", "The startup power-state restore failed; keeping weight and updates locked", e)
                // Not RECORD_UNREADABLE_MESSAGE: Restart stays refused too while the gate is installed.
                Toast.makeText(applicationContext, com.swonal.kiosk.util.STARTUP_RESTORE_FAILED_MESSAGE, Toast.LENGTH_LONG).show()
                return@launch
            }
            if (restored && com.swonal.kiosk.util.DevicePower.lockedUntilReboot.get()) {
                app.repository.holdEngageBlockForPowerAction()
                // The daemon may have restarted (and dropped its in-memory lock), or not be reachable
                // yet: keep re-taking the lock until reboot. Turned away while a Restart / Shut Down
                // attempt is live (this may be a recreated activity): the attempt restarts it.
                com.swonal.kiosk.util.DevicePower.keepLockedUntilReboot(app.prefs.localDaemonUrl)
            }
            // Applied: a pending Restart / Shut Down now holds the engage block and actionInProgress
            // (set by the restore), so engaging and updates are refused by those from here.
            com.swonal.kiosk.util.MotorAdmission.liftStartupGate()
            if (com.swonal.kiosk.util.DevicePower.restoreFailed.getAndSet(false)) {
                android.util.Log.e("SwonalPower", "Couldn't read the pending-power record; holding the motor lock")
                // That lock may be an update's: then it says to check the daemon tree before restarting.
                Toast.makeText(applicationContext, com.swonal.kiosk.net.AppUpdateManager.recordUnreadableMessage(), Toast.LENGTH_LONG).show()
            }
            // A pending Restart / Shut Down (even from before this activity was recreated) owns the lock.
            if (!com.swonal.kiosk.net.AppUpdateManager.isUpdateInProgress.get() &&
                !com.swonal.kiosk.net.AppUpdateManager.daemonHandoffInProgress.get() &&
                !com.swonal.kiosk.util.DevicePower.actionInProgress.get()
            ) {
                com.swonal.kiosk.net.AppUpdateManager.setDaemonMaintenanceLock(
                    app.prefs.localDaemonUrl,
                    locked = false
                )
            }
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        enterConsole()
        retryPendingStage()
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullscreen()
        com.swonal.kiosk.util.ScreenBrightnessControl.applyToWindow(window, app.prefs.screenBrightnessPct)
        // Put the lifter's DEVICE volume (and mute, or Silent Mode's 0) back: something outside Swonal
        // (stock Tonal, the system) may have changed it while the kiosk was away.
        app.deviceVolume.restore()
        renderBootMotorNotice()
        // If the user returned after cancelling or dismissing the fallback system installer,
        // release the maintenance lock and clear update ownership.
        if (com.swonal.kiosk.net.AppUpdateManager.pendingFallbackInstall.compareAndSet(true, false)) {
            lifecycleScope.launch {
                com.swonal.kiosk.net.AppUpdateManager.finishFallbackInstall(app.prefs.localDaemonUrl)
            }
        }
        scheduleAutoUpdateCheck()
        maybeShowSafetyDisclaimer()
    }

    private fun maybeShowSafetyDisclaimer() {
        if (
            !app.prefs.hasAcceptedSafetyDisclaimer &&
            !app.repository.isWeightCurrentlyEngaged() &&
            !app.repository.uiStateFlow.value.authRequired &&
            !isFinishing &&
            !isDestroyed
        ) {
            showDialogOnce("safety_disclaimer") {
                SafetyDisclaimerDialog.newInstance(requireAcceptance = true)
            }
        }
    }

    private fun scheduleAutoUpdateCheck() {
        lifecycleScope.launch {
            kotlinx.coroutines.delay(8_000L)
            val result = com.swonal.kiosk.net.AppUpdateManager.checkForUpdate()
            if (result is com.swonal.kiosk.net.UpdateCheckResult.UpdateAvailable) {
                pendingAutoUpdateInfo = result.info
                maybeShowPendingAutoUpdate()
            }
        }
    }

    private fun maybeShowPendingAutoUpdate() {
        val info = pendingAutoUpdateInfo ?: return
        if (
            app.prefs.hasAcceptedSafetyDisclaimer &&
            com.swonal.kiosk.net.AppUpdateManager.dismissedVersionInSession != info.versionName &&
            !app.repository.isWeightCurrentlyEngaged() &&
            !app.repository.uiStateFlow.value.authRequired &&
            !isFinishing &&
            !isDestroyed
        ) {
            pendingAutoUpdateInfo = null
            showDialogOnce("app_update") {
                com.swonal.kiosk.ui.dialogs.UpdateDialog.newInstance(info)
            }
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        com.swonal.kiosk.util.IdleActivityTracker.noteActivity()
    }

    /**
     * Any tap while a PR or award pop-up shows hides it and stops its sound. The touch is always passed
     * on unchanged, to whatever is under it.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN && prCelebration?.visibility == View.VISIBLE) {
            runCatching { stepCelebrationAside() }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val volumeKey = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (volumeKey && app.deviceVolume.state.value.silentHold) {
            // Silent Mode: the key never reaches the system, so the stream doesn't rise even for a moment.
            // Still counts as activity, as super.dispatchKeyEvent would have (screen-sleep idle timer).
            onUserInteraction()
            // A press that began before the hold mustn't keep its old level and later adopt the hold's 0.
            volumeKeys.cancelPress()
            SilentModeNotice.showForKey(this, event)
            return true
        }
        if (volumeKey) volumeKeys.beforeKey(pressStart = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0)
        val handled = super.dispatchKeyEvent(event)
        if (volumeKey) {
            // A key that changed the stream itself: keep that level as the lifter's choice.
            val pressEnded = event.action == KeyEvent.ACTION_UP
            binding.root.post { volumeKeys.afterKey(pressEnded) }
        }
        return handled
    }

    override fun onStart() {
        super.onStart()
        app.repository.trainerCamera.start()
        app.repository.markUiHeartbeat(true)
        // Re-sync video player if Form Demo card was active before backgrounding
        val ui = app.repository.uiStateFlow.value
        val mediaUrl = resolveMediaUrl(ui.serverUrl, ui.activeExercise?.mediaUrl)
        if (demoGate.applied && ui.showDemoPip && !mediaUrl.isNullOrBlank()) {
            loadFormDemoMedia(mediaUrl, ui.syncEpoch)
        }
    }

    override fun onStop() {
        trainingPanel.close()
        profileMenu?.dismiss()
        super.onStop()
        audioPopup?.dismiss()
        app.repository.markUiHeartbeat(false)
        app.repository.trainerCamera.stop()
        // Physical safety: disengage live resistance if user switches away from kiosk
        if (app.repository.isWeightCurrentlyEngaged()) {
            app.repository.disableWeight()
        }
        releaseFormDemoVideo()
        renderTrainerCamera(null)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchIntent(intent)
        renderBootMotorNotice()
    }

    private fun openMediaBrowserDialog() {
        if (app.repository.uiStateFlow.value.authRequired || app.repository.isWeightCurrentlyEngaged()) return
        showDialogOnce(MediaBrowserDialog.TAG) {
            MediaBrowserDialog.newInstance(app.mediaStageController.stateFlow.value.sourceId)
        }
    }

    private fun updateNativeMediaButtonStyle() {
        val p = currentPalette
        val d = resources.displayMetrics.density
        val snap = app.mediaStageController.stateFlow.value
        binding.btnNativeMedia.background = when {
            snap.isActive && snap.isPlaying -> p.accentPillDrawable(d, 10f)
            snap.isActive -> p.accentMutedDrawable(d, 10f, 1.2f)
            else -> p.elevatedPillDrawable(d, 10f)
        }
        val fg = when {
            snap.isActive && snap.isPlaying -> p.accentTextColor
            snap.isActive -> p.accentInk
            else -> p.textPrimary
        }
        binding.ivNativeMedia.setColorFilter(if (snap.isActive && snap.isPlaying) p.accentTextColor else p.accentInk)
        binding.tvNativeMedia.setTextColor(fg)
        binding.tvNativeMedia.text = when {
            snap.isActive && snap.hasVideo -> if (snap.isPlaying) "Video" else "Paused"
            snap.isActive && snap.isPlaying -> "Playing"
            snap.isActive -> "Media"
            else -> "Media"
        }
    }

    private fun renderNativeMediaStage(snap: MediaPlaybackSnapshot) {
        updateNativeMediaButtonStyle()
        val overlay = binding.mediaStageOverlay
        val canExpand = snap.isActive &&
            snap.isExpanded &&
            !app.repository.isWeightCurrentlyEngaged() &&
            !app.repository.uiStateFlow.value.authRequired
        if (canExpand) {
            if (overlay.visibility != View.VISIBLE) {
                overlay.visibility = View.VISIBLE
            }
            val item = snap.currentItem
            binding.tvMediaStageSource.text = snap.sourceName.uppercase().ifBlank { "MEDIA STAGE" }
            binding.tvMediaStageTitle.text = item?.title?.ifBlank { snap.sourceName } ?: snap.sourceName
            if (snap.hasVideo) {
                binding.mediaStageAudioCard.visibility = View.GONE
                binding.mediaStagePlayerView.visibility = View.VISIBLE
                app.mediaStageController.attachPlayerView(binding.mediaStagePlayerView)
            } else {
                app.mediaStageController.detachPlayerView(binding.mediaStagePlayerView)
                binding.mediaStagePlayerView.visibility = View.GONE
                binding.mediaStageAudioCard.visibility = View.VISIBLE
                binding.tvMediaStageAudioTitle.text = item?.title?.ifBlank { "Audio Playing" } ?: "Audio Playing"
                binding.tvMediaStageAudioSubtitle.text = item?.subtitle.orEmpty()
                val artUrl = com.swonal.kiosk.media.MediaSourceConfigStore.sanitizeArtworkUrl(item?.artworkUrl)
                if (artUrl != null) {
                    binding.ivMediaStageArt.load(artUrl, app.mediaArtworkImageLoader) {
                        crossfade(true)
                        placeholder(R.drawable.ic_music)
                        error(R.drawable.ic_music)
                        for ((k, v) in item?.headers.orEmpty()) {
                            addHeader(k, v)
                        }
                    }
                } else {
                    binding.ivMediaStageArt.setImageResource(R.drawable.ic_music)
                }
            }
        } else {
            app.mediaStageController.detachPlayerView(binding.mediaStagePlayerView)
            if (overlay.visibility != View.GONE) {
                overlay.visibility = View.GONE
            }
        }
        renderMusicDock(app.repository.uiStateFlow.value)
    }

    /**
     * Shows why the boot hook did not hand the motor to the swonal daemon (daemon not found,
     * setting off, no root, or the result could not be confirmed), until dismissed. [com.swonal.kiosk.receiver.BootReceiver]
     * records the outcome and relaunches this activity, so onNewIntent/onResume refresh it.
     */
    private fun renderBootMotorNotice() {
        val prefs = app.prefs
        val outcome = prefs.lastBootMotorOutcome
        val notice = outcome?.let {
            com.swonal.kiosk.receiver.BootPlanner.notice(it, prefs.lastBootDaemonPresence)
        }
        if (notice == null || prefs.bootMotorNoticeDismissed) {
            binding.bootMotorNoticeBanner.visibility = View.GONE
            return
        }
        binding.tvBootMotorNoticeTitle.text = notice.title
        binding.tvBootMotorNoticeBody.text = notice.body
        binding.bootMotorNoticeBanner.visibility = View.VISIBLE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveFullscreen()
    }

    private fun toggleInlineVoiceControl() {
        if (inlineVoiceActive) {
            stopInlineVoiceControl()
            return
        }
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            inlineMicPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
            return
        }
        startInlineVoiceControl()
    }

    private fun startInlineVoiceControl() {
        val recognizer = offlineVoiceRecognizer
            ?: com.swonal.kiosk.audio.OfflineVoiceRecognizer(applicationContext, app.tlsConfig).also {
                offlineVoiceRecognizer = it
            }
        inlineVoiceJob?.cancel()
        inlineVoiceActive = true
        inlineVoiceLoading = !recognizer.isModelCached()
        updateVoiceButtonStyle()
        if (inlineVoiceLoading) {
            Toast.makeText(
                this,
                "Preparing bundled offline voice model...",
                Toast.LENGTH_SHORT
            ).show()
        }
        inlineVoiceJob = lifecycleScope.launch {
            try {
                recognizer.startListening(
                    onProgress = { msg ->
                        runOnUiThread {
                            if (inlineVoiceActive) {
                                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onUtterance = { spoken ->
                        runOnUiThread {
                            if (inlineVoiceActive) {
                                Toast.makeText(this@MainActivity, "Voice: \"$spoken\"", Toast.LENGTH_SHORT).show()
                                app.repository.askCoach(spoken)
                            }
                        }
                    },
                    onError = { err ->
                        runOnUiThread {
                            stopInlineVoiceControl()
                            Toast.makeText(this@MainActivity, "Voice error: $err", Toast.LENGTH_LONG).show()
                        }
                    }
                )
                inlineVoiceLoading = false
                updateVoiceButtonStyle()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (ex: Throwable) {
                stopInlineVoiceControl()
                Toast.makeText(
                    this@MainActivity,
                    "Offline voice unavailable: ${ex.message ?: ex.javaClass.simpleName}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun pauseInlineVoiceForCall() {
        if (inlineVoiceActive) {
            stopInlineVoiceControl()
        }
    }

    fun openAgentCallDialog() {
        pauseInlineVoiceForCall()
        showDialogOnce("agent_call") { com.swonal.kiosk.ui.dialogs.AgentCallDialog() }
    }

    private fun stopInlineVoiceControl() {
        inlineVoiceActive = false
        inlineVoiceLoading = false
        inlineVoiceJob?.cancel()
        inlineVoiceJob = null
        runCatching { offlineVoiceRecognizer?.stopListening() }
        updateVoiceButtonStyle()
    }

    private fun updateVoiceButtonStyle() {
        val p = currentPalette
        val d = resources.displayMetrics.density
        binding.btnVoiceControl.background = if (inlineVoiceActive && !inlineVoiceLoading) {
            p.successPillDrawable(d, 10f)
        } else {
            p.elevatedPillDrawable(d, 10f)
        }
        binding.ivVoiceControl.setImageResource(
            if (inlineVoiceActive) R.drawable.ic_mic else R.drawable.ic_mic_off
        )
        binding.ivVoiceControl.setColorFilter(
            when {
                inlineVoiceActive && !inlineVoiceLoading -> p.successText
                inlineVoiceLoading -> p.accentInk
                else -> p.textMuted
            }
        )
        binding.tvVoiceControl.setTextColor(
            if (inlineVoiceActive && !inlineVoiceLoading) p.successText else p.textPrimary
        )
        binding.tvVoiceControl.text = if (inlineVoiceLoading) "..." else "Voice"
        // The top-bar speaker button (audio layout "Speaker button") shows when Voice is listening.
        val listening = inlineVoiceActive && !inlineVoiceLoading
        // Inset 4dp: a 48dp touch target that looks like the 40dp top-bar buttons beside it.
        binding.btnAudioControls.background = InsetDrawable(
            if (listening) p.successPillDrawable(d, 12f) else p.elevatedPillDrawable(d, 12f),
            (4 * d).toInt()
        )
        binding.ivAudioControls.setColorFilter(if (listening) p.successText else p.accentInk)
    }

    /**
     * Shows a summary held while the kiosk was locked, once it is unlocked and the weight is off: never
     * a modal over the WEIGHT OFF dial. Re-checked on unlock and on every engaged-to-off transition.
     */
    private fun maybeShowPendingWorkoutSummary() {
        val next = workoutSummaries.next() ?: return
        val ui = app.repository.uiStateFlow.value
        if (ui.authRequired || ui.authChecking || app.repository.isWeightCurrentlyEngaged()) return
        // Stays queued while it can't open (another summary still showing, state saved): retried on
        // the next render, unlock, weight-off transition or when the open summary closes.
        if (supportFragmentManager.isStateSaved || supportFragmentManager.findFragmentByTag(SUMMARY_TAG) != null) return
        // showNow: added synchronously, so findFragmentByTag sees it before any other call here can
        // open a second summary (show() would only queue the addition).
        PostWorkoutSummaryDialog.newInstance(next.session, next.prHits).showNow(supportFragmentManager, SUMMARY_TAG)
        // Recorded as shown only now that its dialog opened.
        workoutSummaries.opened(next)
    }

    /** The lock engaged: a summary on screen sits in its own window above the scrim, so it goes back to pending. */
    private fun hideWorkoutSummaryForLock() {
        val open = supportFragmentManager.findFragmentByTag(SUMMARY_TAG) as? androidx.fragment.app.DialogFragment
        workoutSummaries.takeBackForLock(dialogOpen = open != null)
        open?.dismissAllowingStateLoss()
    }

    /** Safety: resistance engaged — return any open summary to the queue and dismiss it so WEIGHT OFF is exposed. */
    private fun dismissWorkoutSummaryForWeight() {
        val open = supportFragmentManager.findFragmentByTag(SUMMARY_TAG) as? androidx.fragment.app.DialogFragment ?: return
        workoutSummaries.takeBackForLock(dialogOpen = true)
        open.dismissAllowingStateLoss()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("consoleOwner", enteredOwner)
        saveWorkoutSummaries(outState, STATE_PENDING_SUMMARY, workoutSummaries.pending)
        saveWorkoutSummaries(outState, STATE_SHOWN_SUMMARY, listOfNotNull(workoutSummaries.shown))
    }

    private fun saveWorkoutSummaries(out: Bundle, key: String, effects: List<KioskEffect.ShowWorkoutSummary>) {
        out.putInt("$key.count", effects.size)
        effects.forEachIndexed { i, effect ->
            out.putString("$key.$i.session", SwonalJson.encodeToString(effect.session))
            out.putString("$key.$i.prs", SwonalJson.encodeToString(effect.prHits))
        }
    }

    private fun restoreWorkoutSummaries(state: Bundle, key: String): List<KioskEffect.ShowWorkoutSummary> =
        (0 until state.getInt("$key.count", 0)).mapNotNull { i ->
            val session = state.getString("$key.$i.session")
                ?.let { runCatching { SwonalJson.decodeFromString<WorkoutSession>(it) }.getOrNull() }
                ?: return@mapNotNull null
            val prs = state.getString("$key.$i.prs")
                ?.let { runCatching { SwonalJson.decodeFromString<List<PrHit>>(it) }.getOrNull() }.orEmpty()
            KioskEffect.ShowWorkoutSummary(session, prs)
        }

    override fun onDestroy() {
        audioPopup?.dismiss()
        audioPopup = null
        bootMotorOutcomeListener?.let { app.prefs.unregisterBootMotorOutcomeListener(it) }
        bootMotorOutcomeListener = null
        stopInlineVoiceControl()
        runCatching { offlineVoiceRecognizer?.close() }
        offlineVoiceRecognizer = null
        app.mediaStageController.detachPlayerView(binding.mediaStagePlayerView)
        if (::binding.isInitialized) binding.root.removeCallbacks(armGuideRecheck)
        super.onDestroy()
        statusDotAnimator?.cancel()
        releaseFormDemoVideo()
    }

    /**
     * Only accept `server_url` Intent extras in debug builds to prevent malicious local apps
     * from hijacking the exported MainActivity in production.
     */
    private fun handleLaunchIntent(intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        val modeExtra = intent?.getStringExtra("sync_mode")?.trim()?.lowercase()
        if (modeExtra == "standalone") {
            app.repository.updateSyncConfiguration(
                com.swonal.kiosk.net.SyncMode.STANDALONE,
                "",
                app.prefs.localDaemonUrl
            )
            return
        }
        val urlExtra = intent?.getStringExtra("server_url")?.trim()
        if (!urlExtra.isNullOrBlank()) {
            val normalized = com.swonal.kiosk.net.SwonalPreferences.normalizeBaseUrl(urlExtra, "")
            if (normalized.isNotBlank() && normalized != app.prefs.syncServerUrl) {
                app.repository.updateConnectionEndpoints(normalized, app.prefs.localDaemonUrl)
            }
        }
    }

    fun reapplyImmersiveFullscreen() {
        applyImmersiveFullscreen()
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            )
    }

    private fun applyTypographyAndClipping() {
        applyUiFonts(ThemeStyleGate.shown.fontFamily)
        val monoBold = SwonalFonts.monoBold(this)
        val monoExtraBold = SwonalFonts.monoExtraBold(this)

        // Tabular numerals on the live readouts and steppers.
        listOf(
            binding.tvLighterReps,
            binding.btnRepMinus,
            binding.btnRepPlus,
            binding.tvRestCountdown,
            binding.btnStepMinusLarge,
            binding.btnStepMinusSmall,
            binding.btnStepPlusSmall,
            binding.btnStepPlusLarge,
            binding.tvVelocityCurrent
        ).forEach {
            it.typeface = monoExtraBold
            it.fontFeatureSettings = "tnum"
        }

        listOf(
            binding.tvWeightCenterInfo,
            binding.tvPrBadge,
            binding.tvSymmetryBadge,
            binding.tvSymLeftPct,
            binding.tvSymRightPct,
            binding.tvVelocityDrop,
            binding.tvVelocityPeak,
            binding.tvVelocityUnit,
            binding.tvDeviceVolumePct,
            binding.tvSpotifyVolLabel,
            binding.tvVolumePct,
            binding.tvCenteredStepStatus,
            binding.tvHardwareStatus,
            binding.setupCard.btnAccHandles,
            binding.setupCard.btnAccBar,
            binding.setupCard.btnAccRope,
            binding.setupCard.btnAccStraps,
            binding.setupCard.tvModifierModeLabel,
            binding.setupCard.btnModifierMinus,
            binding.setupCard.tvModifierValue,
            binding.setupCard.btnModifierPlus
        ).forEach {
            it.typeface = monoBold
            it.fontFeatureSettings = "tnum"
        }

        // Clip rounded corners on album art & Form Demo video/image frame
        val d = resources.displayMetrics.density
        applyRoundedClip(binding.albumArtFrame, 10f * d)
    }

    /**
     * The palette for [ui]: mode, accent and theme pack colors at once; the pack's font and corners
     * only as [ThemeStyleGate] allows (while `themeStyleMayChange()` holds: weight confirmed off, no
     * engage request unresolved), since they can
     * relayout the screen around the dial. Everything is re-applied in place (no recreate). Called
     * on every UI state and, while a style is held back, on telemetry frames that may confirm off.
     */
    private fun renderThemePalette(ui: KioskUiState) {
        val style = ThemeStyleGate.update(ThemeStyle.of(ui.activeThemePack), app.repository.themeStyleMayChange())
        val sysNight = SwonalThemeTokens.isSystemNight(this)
        val paletteKey = "${ui.activeThemeMode}|${ui.activeAccentHex}|$sysNight|${ui.activeThemePackKey}|$style"
        if (paletteKey == lastPaletteKey) return
        lastPaletteKey = paletteKey
        currentPalette = ui.palette(sysNight).withStyle(style)
        resetHotPathCaches()
        applyPaletteToAllViews(currentPalette)
        // Profile pills rebuild on the next discrete render (applyPaletteToAllViews cleared their key)
        // with currentPalette's font.
        if (currentPalette.fontFamily != appliedFontFamily) applyUiFonts(currentPalette.fontFamily)
    }

    /**
     * On a telemetry frame: applies a held-back pack font / corner style once the weight may change
     * it, through a full discrete render so every keyed drawable (profile pills, the Work-In toggle,
     * ...) picks up the new corners with this frame, not the next UI state.
     */
    private fun applyHeldThemeStyle() {
        val ui = app.repository.uiStateFlow.value
        // Runs on every frame reading the weight off: compares without building a ThemeStyle.
        if (ThemeStyleGate.isShowing(ui.activeThemePack)) return
        if (!app.repository.themeStyleMayChange()) return
        renderDiscreteUiState(ui, app.repository.telemetryFlow.value)
    }

    /** Rebuilds the profile pills when the lifters, the active one or the palette (which clears the key) changed. */
    private fun renderProfilePillsIfChanged(ui: KioskUiState) {
        val usersKey = ui.users.joinToString("|") { "${it.id}:${it.name}:${it.accentColor}" } +
            "::active=${ui.activeUser?.id}::dark=${currentPalette.isDark}"
        if (usersKey != lastUsersKey) {
            lastUsersKey = usersKey
            rebuildProfilePills(ui)
            StreakFlame.onPillsRebuilt(binding.profilePillsContainer, ui, currentPalette)
            StrengthBadge.onPillsRebuilt(binding.profilePillsContainer, ui, currentPalette)
        }
    }

    /**
     * The main screen's UI-text typefaces in the theme pack's [family]. Re-run in place when the
     * family changes (see renderDiscreteUiState): it only sets typefaces, never visibility, enabled
     * state or layout params. The load dial and the safety banners aren't here: the dial draws its
     * labels in fixed Inter, and the banners keep the system font they've always had.
     */
    private fun applyUiFonts(family: ThemeFontFamily) {
        appliedFontFamily = family
        val sansBold = SwonalFonts.sans(this, family, FontRole.BOLD)
        val sansExtraBold = SwonalFonts.sans(this, family, FontRole.EXTRABOLD)
        val sansBlack = SwonalFonts.sans(this, family, FontRole.BLACK)

        // Display & label weights
        binding.btnHome.typeface = sansBold
        binding.btnCalendar.typeface = sansBold
        binding.tvExerciseTitle.typeface = sansBold
        binding.tvRoutinePill.typeface = android.graphics.Typeface.MONOSPACE
        binding.tvMuscleGroup.typeface = sansBold
        binding.tvSidesTag.typeface = sansExtraBold
        binding.setupCard.tvExerciseSubtitle.typeface = sansBold
        binding.setupCard.tvLastTime.typeface = sansBold
        binding.btnCompleteSet.typeface = sansBold
        binding.btnFinishWorkout.typeface = sansBold
        binding.tvUpNextTitle.typeface = sansBold
        binding.tvUpNextMeta.typeface = sansBold
        binding.tvDeviceVolLabel.typeface = sansBold
        binding.tvCompletedReps.typeface = sansBold
        binding.tvTargetReps.typeface = sansBold
        binding.tvTrackTitle.typeface = sansExtraBold
        binding.tvActiveSpeaker.typeface = sansBold
        binding.tvSymmetryHeader.typeface = sansBlack
        binding.tvVelocityHeader.typeface = sansBlack
        listOf(
            binding.btnModeStandard,
            binding.btnModeEccentric,
            binding.btnModeChains,
            binding.btnModeSpotter,
            binding.btnModeBurnout,
            binding.btnModeSmartFlex
        ).forEach { it.typeface = sansExtraBold }
        binding.tvModeHeader.typeface = sansBold
        binding.tvAssistHeader.typeface = sansBold
    }

    private fun applyRoundedClip(view: View, radiusPx: Float) {
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, radiusPx)
            }
        }
        view.clipToOutline = true
    }

    private fun wireClickListeners() {
        val repo = app.repository

        // Top Bar Controls
        binding.btnPartnerMode.setOnClickListener { anchor ->
            startWorkIn(anchor)
        }
        binding.btnCompanionQr.setOnClickListener {
            showDialogOnce("qr") { CompanionQrDialog() }
        }
        binding.btnSwocial.setOnClickListener {
            showDialogOnce("swocial") { SwocialDialog() }
        }
        binding.btnHistory.setOnClickListener {
            com.swonal.kiosk.ui.history.HistoryEntry.show(supportFragmentManager, app)
        }
        binding.btnQuickPrefs.setOnClickListener { anchor ->
            KioskPopups.showQuickPreferences(
                context = this,
                anchor = anchor,
                palette = currentPalette,
                developerMode = repo.uiStateFlow.value.developerMode,
                stockTonalDisabled = app.prefs.stockTonalDisabled,
                initialBrightnessPct = app.prefs.screenBrightnessPct,
                onBrightnessChanged = { pct ->
                    app.prefs.screenBrightnessPct = pct
                    com.swonal.kiosk.util.ScreenBrightnessControl.applyToWindow(window, pct)
                },
                onBrightnessCommitted = { pct ->
                    app.prefs.screenBrightnessPct = pct
                    lifecycleScope.launch {
                        com.swonal.kiosk.util.ScreenBrightnessControl.persistSystemBrightness(pct)
                    }
                },
                onOpenApplicationSettings = {
                    showDialogOnce("app_settings") { com.swonal.kiosk.ui.dialogs.AppSettingsDialog() }
                },
                onLaunchStockTonal = { launchStockTonalUi() },
                onOpenBugReport = {
                    showDialogOnce("bug_report") { com.swonal.kiosk.ui.dialogs.BugReportDialog() }
                },
                onOpenDeveloperTools = {
                    showDialogOnce("app_drawer") { AppDrawerDialog() }
                },
                onSleep = {
                    lifecycleScope.launch {
                        screenSleepController.sleepNow()?.let { reason ->
                            Toast.makeText(this@MainActivity, reason, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onRestart = { runPowerAction(com.swonal.kiosk.util.DevicePower.Action.RESTART) },
                onShutDown = { runPowerAction(com.swonal.kiosk.util.DevicePower.Action.SHUT_DOWN) }
            )
        }
        binding.btnHardwareStatus.setOnClickListener {
            showDialogOnce("diagnostics") { DiagnosticsDialog() }
        }
        binding.btnAudioControls.setOnClickListener { anchor ->
            // Only while live telemetry confirms the weight off: it closes as the weight comes on,
            // so it is never up mid-set.
            if (audioPopup?.isShowing != true && !repo.workoutScreenMayChange()) {
                val msg = if (repo.isWeightCurrentlyEngaged()) {
                    "Turn the weight off to change the volume"
                } else {
                    "Waiting for the Tonal to report the weight off"
                }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // The bar already follows the controller; render once more so the popup opens on the current level.
            renderDeviceVolume(app.deviceVolume.state.value)
            if (audioPopup?.toggle(anchor, currentPalette) == AudioControlsPopup.ShowResult.NO_ROOM) {
                Toast.makeText(this, "No room for the volume popup while a banner is showing", Toast.LENGTH_SHORT).show()
            }
        }

        // Banners
        binding.btnDismissQueued.setOnClickListener { repo.clearQueuedWorkout() }
        binding.btnStartQueued.setOnClickListener { repo.startQueuedWorkout() }
        binding.btnAckSafety.setOnClickListener {
            val frame = repo.telemetryFlow.value
            // Not a refused handle press's FAULT the daemon is still confirming (TelemetryFrame.faultShown).
            val inFault = frame.faultShown || frame.linkLost
            if (inFault) {
                repo.clearMotorFault()
            } else {
                repo.acknowledgeSafetyEvent()
            }
        }
        binding.btnDismissBootMotorNotice.setOnClickListener {
            app.prefs.bootMotorNoticeDismissed = true
            renderBootMotorNotice()
            enterConsole()
        }

        // Exercise Header Action Column
        binding.chooseExercise.setOnClickListener {
            if (!repo.isWeightCurrentlyEngaged() && repo.uiStateFlow.value.routineSteps.isEmpty()) {
                val ui = repo.uiStateFlow.value
                openHomeLibrary(android.os.Bundle().apply {
                    putString("entry", "EXERCISES")
                    putString("homeOwner",ui.activeUser?.id)
                    putBoolean("fromLift",true)
                    putString("session",ui.sessionState.activeSessionId)
                })
            }
        }
        binding.btnWorkoutLibrary.setOnClickListener {
            trainingPanel.close()
            showDialogOnce("library") { WorkoutLibraryDialog() }
        }
        binding.btnTodayRoutine.setOnClickListener {
            val tpl = findTodayScheduledRoutine(repo.uiStateFlow.value)
            if (tpl != null) {
                repo.startWorkoutTemplate(tpl)
            }
        }
        val openArmGuide: (View) -> Unit = { anchor ->
            val ui = repo.uiStateFlow.value
            KioskPopups.showArmPositionGuide(
                context = this,
                anchor = anchor,
                palette = currentPalette,
                telemetry = repo.telemetryFlow.value,
                exercise = ui.activeExercise,
                isMockMode = ui.isMockMode,
                onSyncMockArms = if (ui.isMockMode) { { repo.syncMockArmsToActiveExercise() } } else null,
                liveTelemetryProvider = { repo.telemetryFlow.value }
            )
        }
        binding.setupCard.btnArmSync.setOnClickListener { openArmGuide(binding.setupCard.btnArmInfo) }
        binding.setupCard.btnArmInfo.setOnClickListener { anchor -> openArmGuide(anchor) }
        val confirmAttachment: (String) -> Unit = { acc ->
            val curUi = repo.uiStateFlow.value
            confirmedAccessoryExerciseId = curUi.activeExercise?.id
            confirmedAccessoryName = acc
            confirmedAccessoryUserId = curUi.activeUser?.id
            lastAccessory = ""
            repo.setAccessory(acc)
            renderAccessoryButtonsIfChanged(acc)
        }
        binding.setupCard.btnAccHandles.setOnClickListener { confirmAttachment("HANDLES") }
        binding.setupCard.btnAccBar.setOnClickListener { confirmAttachment("BAR") }
        binding.setupCard.btnAccRope.setOnClickListener { confirmAttachment("ROPE") }
        binding.setupCard.btnAccStraps.setOnClickListener { confirmAttachment(AccessoryCatalog.ANKLE_STRAPS) }

        // Docked Stepper & Form Demo Row
        binding.btnPrevExercise.setOnClickListener { repo.stepRoutine(-1) }
        binding.btnNextExercise.setOnClickListener { repo.stepRoutine(1) }
        binding.btnCloseFormDemo.setOnClickListener {
            trainingPanel.close()
            repo.setShowDemoPip(false)
        }
        binding.demoPlayback.setOnClickListener {
            val player = exoPlayer
            if (binding.pvFormDemo.visibility == View.VISIBLE && player != null) {
                player.playWhenReady = !player.playWhenReady
                binding.demoPlayback.text = if (player.playWhenReady) "Ⅱ  Form Demo" else "▶  Form Demo"
            } else {
                val playing = binding.ivFormDemo.togglePlayback()
                if (playing == null) repo.setShowDemoPip(false)
                else binding.demoPlayback.text = if (playing) "Ⅱ  Form Demo" else "▶  Form Demo"
            }
        }
        binding.btnRestoreFormDemo.setOnClickListener { repo.setShowDemoPip(true) }

        // Load Dial Interactions
        listOf(binding.loadRow.leftCableBar, binding.loadRow.rightCableBar).forEach { bar ->
            bar.contentDescription = "${bar.label} cable: show or hide the arm guides"
            bar.setOnClickListener {
                armGuideVisibility.toggle()
                renderArmGuides(repo.telemetryFlow.value, repo.uiStateFlow.value)
            }
        }
        binding.loadRow.loadDialView.onToggleWeight = {
            repo.toggleWeight()
            // A Weight On request hides the arm guides now, not with the next frame.
            renderArmGuides(repo.telemetryFlow.value, repo.uiStateFlow.value)
        }
        // The dial shows no motor status (the motor software isn't answering): a tap is WEIGHT OFF.
        binding.loadRow.loadDialView.onWeightOff = { repo.disableWeight(reportIfUnanswered = true) }
        binding.loadRow.loadDialView.onEditWeightClick = {
            if (repo.isMotorSoftwareUnreachable()) {
                // Frames stopped, but the dial doesn't show it yet (it's polled): WEIGHT OFF, not a
                // keypad over a stale "off".
                repo.disableWeight(reportIfUnanswered = true)
            } else if (!repo.isWeightCurrentlyEngaged()) {
                trainingPanel.precision()
            }
        }
        binding.draftWeight.setOnClickListener {
            trainingPanel.close()
            if (!repo.isWeightCurrentlyEngaged() && !repo.isMotorSoftwareUnreachable()) {
                showDialogOnce("weight_keypad") { WeightKeypadDialog() }
            }
        }

        // Rest Timer Controls
        binding.tvTargetReps.setOnClickListener { repo.toggleInterval() }
        binding.telemetryStrip.setOnClickListener {
            metricsExpanded = !metricsExpanded
            renderVbtHotPath(repo.vbtFlow.value, repo.uiStateFlow.value)
        }
        binding.moreTools.setOnClickListener {
            val open = binding.extraTools.visibility != View.VISIBLE
            binding.extraTools.visibility = if (open) View.VISIBLE else View.GONE
            binding.moreTools.text = if (open) "Settings  ⌃" else "Settings"
        }
        binding.tvRestCountdown.setOnClickListener { repo.toggleRestPause() }
        binding.btnRestAdd15.setOnClickListener { repo.addRestSeconds(15) }
        binding.btnRestSkip.setOnClickListener { repo.skipRestTimer() }

        // PR & Progressive Overload
        binding.prBadgePill.setOnClickListener {
            com.swonal.kiosk.ui.history.HistoryEntry.show(supportFragmentManager, app)
        }
        // Only while it raises the dial (never lowers it): checked again at the tap
        binding.overloadReadyPill.setOnClickListener { repo.applyOverloadSuggestion() }

        // VBT Fatigue Spotter Alert
        binding.btnEnableSpotterAlert.setOnClickListener { repo.setAssist("spotter") }

        // Set Control Deck
        binding.btnCompleteSet.setOnClickListener { repo.logCompletedSet() }
        binding.btnCancelAutoComplete.setOnClickListener { repo.cancelAutoComplete() }
        binding.btnFinishWorkout.setOnClickListener {
            trainingPanel.close()
            repo.finishWorkout()
        }
        binding.setupCard.btnModeBellEccentric.setOnClickListener { repo.setDynamicMode("bell_eccentric") }
        binding.setupCard.btnModeRevChainsEcc.setOnClickListener { repo.setDynamicMode("reverse_chains_eccentric") }
        binding.setupCard.btnModeChainsEcc.setOnClickListener { repo.setDynamicMode("chains_eccentric") }
        binding.setupCard.btnModeQuadEcc.setOnClickListener { repo.setDynamicMode("quadratic_eccentric") }
        binding.setupCard.btnModePerturbation.setOnClickListener { repo.setDynamicMode("perturbation") }
        binding.setupCard.btnModeRevChains.setOnClickListener { repo.setDynamicMode("reverse_chains") }
        binding.setupCard.btnModeEccReduction.setOnClickListener { repo.setDynamicMode("eccentric_reduction") }
        binding.setupCard.btnModifierMinus.setOnClickListener { repo.stepModifierPct(-5) }
        binding.setupCard.btnModifierPlus.setOnClickListener { repo.stepModifierPct(5) }

        // Heart Rate & Wearables
        binding.btnHeartRatePill.setOnClickListener {
            if (repo.isWeightCurrentlyEngaged()) {
                Toast.makeText(this, "Turn weight off before opening Heart Rate settings", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            showDialogOnce(com.swonal.kiosk.ui.dialogs.HeartRateDialog.TAG) {
                com.swonal.kiosk.ui.dialogs.HeartRateDialog.newInstance()
            }
        }

        // Voice Coach
        binding.btnOpenCoachModal.setOnClickListener {
            showDialogOnce("coach") { CoachPromptDialog() }
        }
        binding.btnVoiceControl.setOnClickListener {
            toggleInlineVoiceControl()
        }
        binding.btnCallAgent.setOnClickListener {
            openAgentCallDialog()
        }
        binding.btnCoachSuggestedAction.setOnClickListener {
            // The suggestion this button shows, not a newer one the screen hasn't caught up with.
            val act = binding.btnCoachSuggestedAction.tag as? CoachSuggestedAction
                ?: return@setOnClickListener
            repo.executeCoachAction(act)
        }

        // Music Dock + Native Media Stage
        binding.btnDismissMusicError.setOnClickListener {
            if (app.mediaStageController.stateFlow.value.error != null) {
                app.mediaStageController.clearError()
            }
            repo.clearMusicError()
        }
        binding.btnMusicPrev.setOnClickListener {
            if (repo.uiStateFlow.value.authRequired) return@setOnClickListener
            if (app.mediaStageController.stateFlow.value.isActive) {
                app.mediaStageController.previous(allowExpand = !repo.isWeightCurrentlyEngaged())
            } else {
                repo.musicPrevious()
            }
        }
        binding.btnMusicPlayPause.setOnClickListener {
            if (repo.uiStateFlow.value.authRequired) return@setOnClickListener
            if (app.mediaStageController.stateFlow.value.isActive) {
                app.mediaStageController.togglePlayPause()
            } else {
                repo.toggleMusicPlayPause()
            }
        }
        binding.btnMusicNext.setOnClickListener {
            if (repo.uiStateFlow.value.authRequired) return@setOnClickListener
            if (app.mediaStageController.stateFlow.value.isActive) {
                app.mediaStageController.next(allowExpand = !repo.isWeightCurrentlyEngaged())
            } else {
                repo.musicNext()
            }
        }
        binding.btnNativeMedia.setOnClickListener {
            if (repo.uiStateFlow.value.authRequired) return@setOnClickListener
            if (repo.isWeightCurrentlyEngaged()) {
                Toast.makeText(
                    this,
                    "Disengage weight before opening Media Stage (long-press Media to stop)",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            val snap = app.mediaStageController.stateFlow.value
            if (snap.isActive && snap.hasVideo && !snap.isExpanded) {
                app.mediaStageController.expand(allowExpand = true)
            } else {
                openMediaBrowserDialog()
            }
        }
        binding.btnNativeMedia.setOnLongClickListener {
            if (repo.uiStateFlow.value.authRequired) return@setOnLongClickListener true
            if (app.mediaStageController.stateFlow.value.isActive) {
                app.mediaStageController.stopAndRelease()
                Toast.makeText(this, "Media stopped and player released", Toast.LENGTH_SHORT).show()
            }
            true
        }
        binding.btnMediaStageBrowse.setOnClickListener {
            if (repo.uiStateFlow.value.authRequired) return@setOnClickListener
            app.mediaStageController.minimize()
            if (!repo.isWeightCurrentlyEngaged()) {
                openMediaBrowserDialog()
            }
        }
        binding.btnMediaStageMinimize.setOnClickListener {
            app.mediaStageController.minimize()
        }
        binding.btnMediaStageStop.setOnClickListener {
            app.mediaStageController.stopAndRelease()
        }
        binding.btnMuteChimes.setOnClickListener {
            repo.toggleSoundMuted()
            app.soundEngine.muted = repo.uiStateFlow.value.soundMuted
        }
        binding.btnMusicPicker.setOnClickListener {
            showDialogOnce("music_picker") { MusicPickerDialog() }
        }
        binding.btnSelectSpeaker.setOnClickListener { anchor ->
            repo.refreshMusicNow()
            KioskPopups.showSpeakerPicker(
                context = this,
                anchor = anchor,
                ui = repo.uiStateFlow.value,
                palette = currentPalette,
                onSelectDevice = { devId -> repo.transferMusicDevice(devId) },
                onRefresh = { repo.refreshMusicNow() },
                onOpenMusicLibrary = { showDialogOnce("music_picker") { MusicPickerDialog() } },
                onPairTonalSpeakers = { openSpotifyPairDialog(repo.uiStateFlow.value.activeUser?.id) }
            )
        }
        binding.btnDeviceMute.setOnClickListener {
            if (repo.uiStateFlow.value.authRequired) return@setOnClickListener
            if (app.deviceVolume.state.value.silentHold) {
                SilentModeNotice.show(this)
                return@setOnClickListener
            }
            app.deviceVolume.toggleMute()
        }
        // The DEVICE volume bar goes through the controller, which saves the level and unmutes. A drag is
        // saved once, on release; a change without a drag (an accessibility action) is saved at once.
        binding.deviceVolumeSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    binding.tvDeviceVolumePct.text = "$progress%"
                    val max = app.deviceVolume.state.value.maxIndex
                    app.deviceVolume.setLevel(
                        DeviceVolumePolicy.indexForPercent(progress, max),
                        persist = !seekingDeviceVolume
                    )
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                seekingDeviceVolume = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekingDeviceVolume = false
                val max = app.deviceVolume.state.value.maxIndex
                app.deviceVolume.setLevel(
                    DeviceVolumePolicy.indexForPercent(binding.deviceVolumeSeek.progress, max),
                    persist = true
                )
                app.soundEngine.play(SwonalSoundEngine.Cue.COUNTDOWN_TICK)
                // Snap the bar to the stream step the level landed on.
                renderDeviceVolume(app.deviceVolume.state.value)
            }
        })
        binding.musicVolumeSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    binding.tvVolumePct.text = "$progress%"
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                seekingVolume = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekingVolume = false
                seekBar?.let { repo.setMusicVolume(it.progress) }
            }
        })

        // Tactile press-scale, opacity dip & haptic/click feedback on all interactive kiosk buttons
        PressFeedback.attach(
            binding.btnWorkoutHome,
            binding.btnPartnerMode,
            binding.btnAudioControls,
            binding.btnCompanionQr,
            binding.btnSwocial,
            binding.btnHistory,
            binding.btnQuickPrefs,
            binding.btnHardwareStatus,
            binding.btnDismissQueued,
            binding.btnStartQueued,
            binding.btnAckSafety,
            binding.btnDismissBootMotorNotice,
            binding.btnWorkoutLibrary,
            binding.btnTodayRoutine,
            binding.setupCard.btnArmSync,
            binding.setupCard.btnArmInfo,
            binding.setupCard.btnAccHandles,
            binding.setupCard.btnAccBar,
            binding.setupCard.btnAccRope,
            binding.setupCard.btnAccStraps,
            binding.btnPrevExercise,
            binding.btnNextExercise,
            binding.btnCloseFormDemo,
            binding.btnRestoreFormDemo,
            binding.btnRestAdd15,
            binding.btnRestSkip,
            binding.btnStepMinusLarge,
            binding.btnStepMinusSmall,
            binding.btnStepPlusSmall,
            binding.btnStepPlusLarge,
            binding.prBadgePill,
            binding.overloadReadyPill,
            binding.btnEnableSpotterAlert,
            binding.btnRepMinus,
            binding.btnRepPlus,
            binding.btnCompleteSet,
            binding.btnCancelAutoComplete,
            binding.btnFinishWorkout,
            binding.btnModeStandard,
            binding.btnModeEccentric,
            binding.btnModeChains,
            binding.btnModeSpotter,
            binding.btnModeBurnout,
            binding.btnModeSmartFlex,
            binding.setupCard.btnModifierMinus,
            binding.setupCard.btnModifierPlus,
            binding.btnOpenCoachModal,
            binding.btnCoachSuggestedAction,
            binding.btnDismissMusicError,
            binding.btnMusicPrev,
            binding.btnMusicPlayPause,
            binding.btnMusicNext,
            binding.btnMuteChimes,
            binding.btnMusicPicker,
            binding.btnSelectSpeaker,
            binding.btnCallAgent,
            binding.btnDeviceMute
        )
    }

    /**
     * Draws the DEVICE volume bar, percent and speaker icon from the controller's state. While Silent Mode
     * holds the Tonal silent, the label reads SILENT and the bar is locked (dimmed, not draggable).
     */
    private fun renderDeviceVolume(state: DeviceVolumeState) {
        if (state.silentHold && seekingDeviceVolume) {
            // A locked bar never reports the finger lifting: end the drag here (the controller kept its level).
            seekingDeviceVolume = false
            binding.deviceVolumeSeek.isPressed = false
        }
        if (!seekingDeviceVolume) {
            val pct = state.effectivePercent
            binding.deviceVolumeSeek.progress = pct
            binding.tvDeviceVolumePct.text = "$pct%"
        }
        if (deviceVolumeHeldShown != state.silentHold) {
            deviceVolumeHeldShown = state.silentHold
            binding.tvDeviceVolLabel.text = if (state.silentHold) "SILENT" else "Device volume"
            binding.deviceVolumeSeek.isEnabled = !state.silentHold
            binding.deviceVolumeSeek.alpha = if (state.silentHold) SilentModeNotice.LOCKED_CONTROL_ALPHA else 1f
            // The icon's description changes with the hold too, so redraw it.
            deviceVolumeIconSilent = null
        }
        renderDeviceVolumeIcon(state.isSilent, state.silentHold, currentPalette)
    }

    /**
     * Crossed-out, muted-colour speaker while the Tonal is silent; the accent speaker otherwise. [held]:
     * Silent Mode holds it silent (the tap then explains where to turn it off).
     */
    private fun renderDeviceVolumeIcon(silent: Boolean, held: Boolean, p: SwonalPalette) {
        if (deviceVolumeIconSilent != silent) {
            deviceVolumeIconSilent = silent
            binding.ivDeviceVolume.setImageResource(if (silent) R.drawable.ic_volume_x else R.drawable.ic_volume)
            binding.btnDeviceMute.contentDescription = when {
                held -> "Silent Mode is on"
                silent -> "Unmute"
                else -> "Mute"
            }
        }
        binding.ivDeviceVolume.setColorFilter(if (silent) p.textMuted else p.accentInk)
    }

    /**
     * The speaker icon is 34dp tall. A TouchDelegate on the view holding the DEVICE row (musicDock, or the
     * speaker-button popup while [AudioControlsPopup] has moved the row there) makes its touch area at
     * least 48dp each way without moving anything. Rebuilt only when the row moves or a layout changes.
     */
    private fun installDeviceMuteTouchTarget() {
        binding.btnDeviceMute.addOnLayoutChangeListener(deviceMuteTouchListener)
        binding.deviceVolumeRow.addOnLayoutChangeListener(deviceMuteTouchListener)
        // The popup moves the row to another window and back: follow it to its new holder.
        binding.deviceVolumeRow.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = updateDeviceMuteTouchTarget()
            override fun onViewDetachedFromWindow(v: View) = Unit
        })
        updateDeviceMuteTouchTarget()
    }

    private fun updateDeviceMuteTouchTarget() {
        val button = binding.btnDeviceMute
        val host = binding.deviceVolumeRow.parent as? ViewGroup
        if (host !== deviceMuteTouchHost) {
            // The row moved (dock to popup or back): no stale delegate left behind pointing at it.
            deviceMuteTouchHost?.let { old ->
                old.removeOnLayoutChangeListener(deviceMuteTouchListener)
                if (deviceMuteTouchBounds != null) old.touchDelegate = null
            }
            deviceMuteTouchBounds = null
            deviceMuteTouchHost = host
            host?.addOnLayoutChangeListener(deviceMuteTouchListener)
        }
        if (host == null || !isDescendantOf(button, host) || button.width == 0 || button.height == 0 ||
            host.width == 0 || host.height == 0
        ) {
            // Not laid out yet (its layout calls this again), or the row has no holder: no delegate.
            if (host != null && deviceMuteTouchBounds != null) {
                deviceMuteTouchBounds = null
                host.touchDelegate = null
            }
            return
        }
        val rect = android.graphics.Rect(0, 0, button.width, button.height)
        host.offsetDescendantRectToMyCoords(button, rect)
        val bounds = TouchTargets.expandToMinimum(
            left = rect.left,
            top = rect.top,
            right = rect.right,
            bottom = rect.bottom,
            minSizePx = (MIN_TOUCH_TARGET_DP * resources.displayMetrics.density).roundToInt(),
            containerWidth = host.width,
            containerHeight = host.height
        )
        if (bounds == deviceMuteTouchBounds) return
        deviceMuteTouchBounds = bounds
        rect.set(bounds.left, bounds.top, bounds.right, bounds.bottom)
        // Only while the icon is on screen: a GONE row isn't laid out again and keeps its old bounds, and an
        // INVISIBLE one (or a hidden parent) keeps its space with nothing to see, so a tap on space where the
        // icon was would otherwise toggle mute unseen.
        host.touchDelegate = object : android.view.TouchDelegate(rect, button) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (button.isShown) return super.onTouchEvent(event)
                // Hidden: deliver nothing, and the holder handles the tap as if there were no delegate. A
                // gesture this delegate sent to the icon (hidden after its DOWN) gets a cancel instead, so it
                // ends without a click; a cancel to an idle icon is harmless.
                val cancel = MotionEvent.obtain(event)
                cancel.action = MotionEvent.ACTION_CANCEL
                try {
                    super.onTouchEvent(cancel)
                } finally {
                    cancel.recycle()
                }
                return false
            }
        }
    }

    /**
     * Plays a cue the repository asked for. The safety cutout goes to the alarm stream while the music
     * stream is silent (the speaker-icon mute, or a level of 0), so it is still heard; every other cue
     * stays on the music stream and is silent with it. The beeps-only Sound Mute silences both routes.
     */
    private fun playRepositoryCue(cue: SwonalSoundEngine.Cue) {
        val engine = app.soundEngine
        if (app.deviceVolume.cueNeedsAlarmStream(cue)) {
            if (!engine.muted) app.deviceVolume.ensureAlarmAudible()
            engine.playOnAlarm(cue)
        } else {
            engine.play(cue)
        }
    }

    /**
     * Notes the cables' motion ([CelebrationGuard.noteMotion]), and the PR or award pop-up steps aside
     * (hides, and its sound stops) once the lifter starts lifting ([CelebrationGuard.onFrame]).
     * [weightOn]: the weight is engaged by any telemetry ([SwonalRepository.isWeightCurrentlyEngaged]).
     * O(1) and allocation-free: runs on every telemetry frame.
     */
    private fun stepCelebrationAsideIfLifting(frame: TelemetryFrame, weightOn: Boolean) {
        val replayed = frame.snapshot || frame.linkLost
        val l = frame.leftCable
        val r = frame.rightCable
        celebrationGuard.noteMotion(weightOn, l.velocity, r.velocity, replayed, SystemClock.elapsedRealtime())
        if (prCelebration?.visibility != View.VISIBLE) return
        if (celebrationGuard.onFrame(weightOn, l.position, r.position, replayed)) {
            stepCelebrationAside()
        }
    }

    /**
     * Hides the PR or award pop-up and stops its sound. An award sound still waiting then never plays
     * (it needs the pop-up); a PR fanfare still waiting for the weight-off cue does.
     */
    private fun stepCelebrationAside() {
        prCelebration?.dismiss()
        app.soundEngine.stopCelebrationCues()
    }

    private fun isDescendantOf(view: View, ancestor: View): Boolean {
        var parent = view.parent
        while (parent is View) {
            if (parent === ancestor) return true
            parent = parent.parent
        }
        return false
    }

    private fun observeStateFlows() {
        val repo = app.repository
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { programStrip.observe() }
                // 0. Main-thread watchdog heartbeat (stops automatically if UI thread freezes or stops)
                launch {
                    while (isActive) {
                        repo.markUiHeartbeat(true)
                        delay(500L)
                    }
                }

                // 0a. DEVICE volume bar and speaker icon (own flow: never rendered from telemetry frames)
                launch {
                    app.deviceVolume.state.collect { renderDeviceVolume(it) }
                }

                // 0b. One-time Smart Bar note: once per lifter with bar sets from before, on a bar move. Read on IO;
                // a newer lifter, move or lock state cancels an older read. Never modal (BarTotalNoticeCard).
                launch {
                    val notice = BarTotalNotice(
                        isSeen = { app.prefs.isBarTotalNoticeSeen(it) },
                        markSeen = { app.prefs.setBarTotalNoticeSeen(it) },
                        loggedExerciseIds = { BarHistoryQueries.loggedExerciseIds(repo.localDb, it) }
                    )
                    val card = barTotalNoticeCard ?: BarTotalNoticeCard(
                        binding.rootContainer, binding.exerciseHeaderCard, binding.mediaStageOverlay
                    ).also { barTotalNoticeCard = it }
                    repo.uiStateFlow
                        .map { ui -> BarNoticeKey(ui.activeUser?.id, ui.activeExercise?.id, ui.activeBarMove, ui.authRequired, ui.activeUnit) }
                        .distinctUntilChanged()
                        .collectLatest { key ->
                            // Another lifter, a move that isn't a bar move, or the lock: the note goes (not "seen").
                            if ((card.lifter != null && card.lifter != key.userId) || !key.bar || key.locked) card.hide()
                            if (!key.bar || key.locked || key.userId == null) return@collectLatest
                            // Already up for this lifter: keep it, in the unit now set (a kg/lb switch).
                            if (card.lifter == key.userId) {
                                card.updateText(BarTotalNotice.text(key.unit))
                                return@collectLatest
                            }
                            val ui = repo.uiStateFlow.value
                            val who = try {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    notice.lifterToNotify(key.userId, ui.activeExercise, ui.exercises, key.locked)
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null // A failed read shows nothing; it never gets in the way of lifting.
                            } ?: return@collectLatest
                            card.show(who, BarTotalNotice.text(key.unit), currentPalette) { notice.dismiss(who) }
                        }
                }

                // 0b. Native ExoPlayer Media Stage state
                launch {
                    app.mediaStageController.stateFlow.collect { snap ->
                        renderNativeMediaStage(snap)
                    }
                }

                launch {
                    repo.engageRequestFlow.collect {
                        trainingPanel.invalidateIfStale()
                        renderArmGuides(repo.telemetryFlow.value, repo.uiStateFlow.value)
                    }
                }
                // 1. High-Frequency 30Hz Telemetry Hot Path (Canvas + strictly diffed discrete labels)
                launch {
                    repo.telemetryFlow.collect { frame ->
                        renderTelemetryHotPath(frame, repo.uiStateFlow.value)
                        val engagedNow = frame.weightEnabled || repo.isWeightCurrentlyEngaged()
                        onWeightObserved(engagedNow)
                        if (engagedNow) {
                            profileMenu?.dismiss()
                            dismissWorkoutSummaryForWeight()
                            app.mediaStageController.minimizeForSafety()
                        } else if (lastObservedWeightEngaged) {
                            if (!app.prefs.hasAcceptedSafetyDisclaimer) {
                                maybeShowSafetyDisclaimer()
                            }
                            maybeShowPendingAutoUpdate()
                            maybeShowPendingWorkoutSummary()
                        }
                        lastObservedWeightEngaged = engagedNow
                        // After the weight's own dismissals above, so nothing here can hold them up.
                        stepCelebrationAsideIfLifting(frame, engagedNow)
                    }
                }

                // 1a. Local fail-safe telemetry disengagement re-check for safety disclaimer & pending updates
                launch {
                    repo.localDaemon.localTelemetry.collect { frame ->
                        val engagedNow = frame.weightEnabled || repo.isWeightCurrentlyEngaged()
                        onWeightObserved(engagedNow)
                        if (engagedNow) {
                            profileMenu?.dismiss()
                            dismissWorkoutSummaryForWeight()
                            app.mediaStageController.minimizeForSafety()
                        } else if (lastObservedWeightEngaged) {
                            if (!app.prefs.hasAcceptedSafetyDisclaimer) {
                                maybeShowSafetyDisclaimer()
                            }
                            maybeShowPendingAutoUpdate()
                            maybeShowPendingWorkoutSummary()
                        }
                        lastObservedWeightEngaged = engagedNow
                    }
                }

                // 1a'. A server frame's "off" counts only once the repository has stamped it, after
                // telemetryFlow published it (and a same frame after it doesn't emit): check a held
                // layout or coach bar change again then, instead of waiting for a frame that differs.
                launch {
                    repo.serverFrameReconciledFlow.collect {
                        onWeightObserved(repo.isWeightCurrentlyEngaged())
                    }
                }

                // 1b. −1 / +1 follow the held set count (kept after weight off, when the V1 board zeroes
                // its counter). A StateFlow, so this only runs when the count changes.
                launch { repo.setRepCountFlow.collect { renderRepAdjust() } }

                // 1b*. COMPLETED REPS: the count's full reps, and beside them the reps an assist made lighter
                // ("+3 Burnout"). The repository publishes the correction first, so the label never names
                // one the count shown no longer has.
                launch {
                    repo.lighterRepsFlow.collect { shown ->
                        binding.tvRepsLabel.text = if (repo.setRepAdjustmentFlow.value == 0) "REPS" else RepAdjustPolicy.label(repo.setRepAdjustmentFlow.value)
                        renderCompletedReps(shown.fullReps)
                        renderLighterReps(shown)
                    }
                }

                // 1b'. The lifter's −1 / +1 correction: named in the label, and it can enable −1 at 0 reps.
                launch {
                    repo.setRepAdjustmentFlow.collect { adjustment ->
                        binding.tvRepsLabel.text = if (adjustment == 0) "REPS" else RepAdjustPolicy.label(adjustment)
                        renderRepAdjust()
                    }
                }

                // 1b''. Whether the set is held (a tap made for it keeps +1 usable at 0 with the weight off).
                launch { repo.setRepHeldFlow.collect { renderRepAdjust() } }

                // 1b'''. A weight-off auto-log in flight for the set shown: −1 / +1 disabled until it ends.
                launch { repo.setRepReleaseLogPendingFlow.collect { renderRepAdjust() } }

                // 1b-off. A move done off the Tonal keeps −1 / +1 usable; with no motor no frame redraws them.
                launch { repo.uiStateFlow.map { repo.offTonalShown(it) }.distinctUntilChanged().collect { renderRepAdjust() } }

                // 1c. "Last time" line under the exercise: looked up off the main thread when the
                // lifter, exercise, workout or logged-set count changes; a newer lookup drops an older one.
                launch {
                    LastTimeLine.texts(repo.localDb, repo.uiStateFlow, repo.setsLoggedFlow)
                        .collect { text ->
                            lastTimeText = text
                            renderLastTime()
                        }
                }

                // 1d. Live Heart Rate & Wearable status pill (filtered to active lifter)
                fun visibleHeartRate(live: com.swonal.kiosk.heartrate.HeartRateLiveSnapshot?): com.swonal.kiosk.heartrate.HeartRateLiveSnapshot? {
                    val activeId = repo.uiStateFlow.value.activeUser?.id
                    return if (live != null && activeId != null && live.userId != null && live.userId != activeId) null else live
                }
                launch {
                    repo.liveHeartRateFlow.collect { live ->
                        renderHeartRatePill(visibleHeartRate(live), app.bleHeartRateMonitor.status.value)
                    }
                }
                launch {
                    app.bleHeartRateMonitor.status.collect { st ->
                        renderHeartRatePill(visibleHeartRate(repo.liveHeartRateFlow.value), st)
                    }
                }
                launch {
                    repo.uiStateFlow.map { it.activeUser?.id }.distinctUntilChanged().collect {
                        renderHeartRatePill(visibleHeartRate(repo.liveHeartRateFlow.value), app.bleHeartRateMonitor.status.value)
                    }
                }

                launch {
                    combine(
                        repo.trainerCamera.frames,
                        repo.uiStateFlow.map { ui ->
                            ui.activeUser?.id.takeUnless { ui.authRequired || ui.safetyEvent != null }
                        }.distinctUntilChanged(),
                        repo.localEngine.authSessionGenerationFlow
                    ) { frame, profile, generation -> frame to (frame != null && frame.profileId == profile && frame.authGeneration == generation) }
                        .collectLatest { (frame, authorized) ->
                            val remaining = if (frame != null && authorized) {
                                TrainerCameraPreview.FRESH_MS - (SystemClock.elapsedRealtime() - frame.receivedAt)
                            } else 0L
                            renderTrainerCamera(frame.takeIf { remaining > 0 })
                            if (remaining > 0) delay(remaining)
                            if (frame != null) repo.trainerCamera.expire(frame)
                        }
                }

                // 2. High-Frequency 30Hz VBT & Symmetry Metrics
                launch {
                    repo.vbtFlow.collect { vbt ->
                        renderVbtHotPath(vbt, repo.uiStateFlow.value)
                    }
                }

                // 3. Discrete UI / Session / Music / Theme State
                launch {
                    repo.uiStateFlow.collect { ui ->
                        val frame = repo.telemetryFlow.value
                        renderDiscreteUiState(ui, frame)
                        renderDynamicModeButtonsIfChanged(
                            frame.profileMode,
                            frame.modifierPct,
                            frame.targetWeightLb,
                            ui.activeUnit,
                            ui.experimentalModesEnabled,
                            ui.activeBarMove
                        )
                        if (lastObservedAuthRequired && !ui.authRequired) {
                            if (!app.prefs.hasAcceptedSafetyDisclaimer) {
                                maybeShowSafetyDisclaimer()
                            }
                            maybeShowPendingAutoUpdate()
                        }
                        lastObservedAuthRequired = ui.authRequired
                    }
                }

                // 4. One-shot Effects (SoundPool chimes, Workout Summary, Toasts)
                launch {
                    repo.effectsFlow.collect { effect ->
                        when (effect) {
                            is KioskEffect.PlayCue -> {
                                app.soundEngine.muted = repo.uiStateFlow.value.soundMuted
                                // An award's sound only while its pop-up still shows (a tap, a lift or the lock hid it).
                                val awardHidden = effect.cue in SwonalSoundEngine.AWARD_CUES &&
                                    (prCelebration?.visibility != View.VISIBLE || repo.uiStateFlow.value.authRequired)
                                if (!awardHidden) playRepositoryCue(effect.cue)
                            }
                            is KioskEffect.ShowWorkoutSummary -> {
                                // Queued, then shown at once if it can be. Locked: its own window would
                                // sit above the scrim with the PRs, so it waits for the unlock
                                // (renderDiscreteUiState); it also waits for weight off and for a summary
                                // still on screen to close. Kept in saved state across recreation.
                                workoutSummaries.enqueue(effect)
                                maybeShowPendingWorkoutSummary()
                            }
                            is KioskEffect.ShowMessage -> {
                                Toast.makeText(this@MainActivity, effect.message, Toast.LENGTH_SHORT).show()
                            }
                            is KioskEffect.ConfirmReps -> {
                                val open = supportFragmentManager.findFragmentByTag("rep_count") as? RepCountDialog
                                if (open != null && open.promptId != effect.promptId) {
                                    // An older prompt's dialog is still up (its close is posted but
                                    // hasn't run): refuse this newer prompt, as a second dialog
                                    // can't be shown over it. The old dialog then closes itself
                                    // (it is no longer the open prompt) and logs nothing.
                                    repo.closeRepPrompt(effect.promptId)
                                } else {
                                    showDialogOnce("rep_count") {
                                        RepCountDialog.newInstance(effect.suggestedReps, effect.promptId, effect.offTonal)
                                    }
                                }
                            }
                            // Locked: nothing shown or announced (the scrim hides PRs; announcements would not be).
                            // Mid-rep: no new pop-up (it would only get in the way); still in the summary.
                            is KioskEffect.CelebratePr -> if (!repo.uiStateFlow.value.authRequired) {
                                val frame = repo.telemetryFlow.value
                                val weightOn = frame.weightEnabled || repo.isWeightCurrentlyEngaged()
                                val replayed = frame.snapshot || frame.linkLost
                                val l = frame.leftCable
                                val r = frame.rightCable
                                val now = SystemClock.elapsedRealtime()
                                val visible = prCelebration?.visibility == View.VISIBLE
                                val style = PrCelebration.styleOf(effect.event)
                                // The award line for the pop-up still up: shown even mid-rep (a real lift hides it).
                                // Same key but a new style (a first-time note turning into an award card) is a new pop-up.
                                val update = visible && effect.event.key != null && effect.event.key == celebrationKey &&
                                    style == celebrationStyle
                                if (!update && celebrationGuard.liftingNow(weightOn, now)) {
                                    // An older pop-up still up goes too. The set's own sound plays as it
                                    // would with no pop-up; its award sound needs the pop-up, so none plays.
                                    if (visible) prCelebration?.dismiss()
                                } else {
                                    val accent = effect.event.accentHex
                                        ?.let { ColorMath.parseHexColor(it, currentPalette.accentPrimary) }
                                        ?: currentPalette.accentPrimary
                                    // A pop-up already up (an update, or a newer card) keeps watching from when it showed.
                                    prCelebration?.show(effect.event, currentPalette, accent)
                                    celebrationKey = effect.event.key
                                    celebrationStyle = style
                                    if (!visible) celebrationGuard.onShown(weightOn, l.position, r.position, replayed)
                                }
                            }
                            is KioskEffect.DismissRepPrompt -> {
                                // Its set ended elsewhere (a phone's log, the workout's end), or the
                                // weight may be coming on: it is modal and must not cover WEIGHT OFF.
                                // A show() just queued (ConfirmReps right before) is committed first,
                                // so the lookup finds it. Posted, never run inline: this collector
                                // runs on Main.immediate, so an effect emitted from inside a fragment
                                // transaction (the dialog's own safety close in onStart, while its
                                // show() is executing) would otherwise flush the FragmentManager
                                // re-entrantly, which throws. A posted message runs after the
                                // transaction (and after the show() commit already queued). Only
                                // this prompt's dialog: a newer prompt's (another id) is left open.
                                val promptId = effect.promptId
                                window.decorView.post { dismissRepPromptDialog(promptId) }
                            }
                        }
                    }
                }

                // 5. Auto-Complete countdown label and drain. With the cables still, telemetry frames
                // repeat and the StateFlow drops them, so nothing else redraws it: tick it while a
                // countdown is showing. Display only; the repository decides when it runs out.
                launch {
                    repo.uiStateFlow
                        .map { it.autoCompleteCountdown != null && it.hardwareConnected }
                        .distinctUntilChanged()
                        .collectLatest { showing ->
                            while (showing) {
                                renderAutoCompleteCountdown(repo.uiStateFlow.value)
                                delay(AUTO_COMPLETE_REFRESH_MS)
                            }
                        }
                }

                // 5b. Strength Score on the active lifter's pill, between the name and the streak flame:
                // read on IO when the lifter, logged-set count or exercise list changes. Report-only.
                launch {
                    val pills = binding.profilePillsContainer
                    StrengthBadge.scores(pills, repo.localDb, repo.uiStateFlow, repo.setsLoggedFlow)
                        .collect { shown ->
                            homeScore.value = shown
                            StrengthBadge.show(pills, shown, currentPalette)
                        }
                }

                // 6. Weekly streak flame on the active lifter's pill ("Try new History" only): read on IO
                // when the lifter, week start, logged-set count, local day, time zone or switch changes.
                launch {
                    val pills = binding.profilePillsContainer
                    StreakFlame.streaks(this@MainActivity, pills, repo.localDb, repo.uiStateFlow, repo.setsLoggedFlow, app.prefs)
                        .collect { shown ->
                            homeStreak.value = shown
                            StreakFlame.show(pills, shown, currentPalette)
                        }
                }

                // 7. Motor software not answering (no live telemetry): the banner pointing at the
                // power switch, and the dial's no-status look. Changes only (a StateFlow).
                launch {
                    repo.motorUnreachableFlow.collect { unreachable ->
                        renderMotorUnreachable(unreachable)
                        renderArmGuides(repo.telemetryFlow.value, repo.uiStateFlow.value)
                    }
                }
            }
        }
    }

    /**
     * Shows or hides the "motor software not responding" banner, switches the dial's no-status look
     * ([LoadDialView.setMotorStatusUnknown]) and the hardware status pill's "NO TELEMETRY". The
     * banner floats over the exercise and setup cards (warningStack): the WEIGHT OFF dial and rest
     * timer keep their size and stay uncovered and tappable.
     */
    private fun renderMotorUnreachable(unreachable: Boolean) {
        binding.motorUnreachableBanner.visibility = if (unreachable) View.VISIBLE else View.GONE
        binding.loadRow.loadDialView.setMotorStatusUnknown(unreachable)
        // The hardware status pill reads this state too (its key changes, so it redraws).
        renderHardwareStatusPill(app.repository.uiStateFlow.value)
        renderStartPointNotice(app.repository.telemetryFlow.value)
    }

    /**
     * Shows or hides the "start point moved" notice ([StartPointNotice]). Information only: no sound, nothing to tap,
     * and like the warnings it floats over the exercise and setup cards (warningStack), so the WEIGHT OFF dial stays
     * uncovered. Runs on every telemetry frame; does nothing unless it changed.
     */
    private fun renderStartPointNotice(frame: TelemetryFrame) {
        val shown = StartPointNotice.isShown(frame, app.repository.motorUnreachableFlow.value)
        val visibility = if (shown) View.VISIBLE else View.GONE
        if (binding.startPointBanner.visibility != visibility) binding.startPointBanner.visibility = visibility
    }

    /** The hardware status pill and its pulsing dot; redraws only when what it shows changed. */
    private fun renderSafetyAndFaultBanner(ui: KioskUiState, frame: TelemetryFrame) {
        val safety = ui.safetyEvent
        // A refused handle press's provisional FAULT isn't shown: its own safety_event follows (TelemetryFrame.faultShown).
        val inFault = frame.faultShown
        val linkLost = frame.linkLost
        when {
            linkLost -> {
                binding.safetyCutoutBanner.visibility = View.VISIBLE
                binding.tvSafetyTitle.text = "MOTOR LINK LOST"
                binding.tvSafetyBody.text =
                    "Reconnecting to motor board automatically. Ensure cables are clear, or tap Recover Motor to retry."
                binding.btnAckSafety.text = "Recover Motor"
            }
            inFault -> {
                binding.safetyCutoutBanner.visibility = View.VISIBLE
                binding.tvSafetyTitle.text =
                    if (safety != null) "MOTOR FAULT: ${safety.reason}" else "MOTOR FAULT"
                binding.tvSafetyBody.text =
                    "Motor controller is locked in a safety fault. Ensure cables are clear, then tap Recover Motor."
                binding.btnAckSafety.text = "Recover Motor"
            }
            safety != null -> {
                binding.safetyCutoutBanner.visibility = View.VISIBLE
                binding.tvSafetyTitle.text = "SAFETY CUTOUT: ${safety.reason}"
                val deltaStr = safety.delta?.let { String.format(Locale.US, " (Bar Δ %.1f)", it) } ?: ""
                binding.tvSafetyBody.text =
                    "Resistance safely disabled$deltaStr. Level cables before re-engaging."
                binding.btnAckSafety.text = "Acknowledge"
            }
            else -> {
                binding.safetyCutoutBanner.visibility = View.GONE
            }
        }
    }

    private fun renderHardwareStatusPill(ui: KioskUiState) {
        val p = currentPalette
        val d = resources.displayMetrics.density
        // A socket kept open by the daemon's pong replies with no frames isn't a live 30 Hz link.
        val noTelemetry = app.repository.motorUnreachableFlow.value
        val hwKey = "${ui.syncMode}|${ui.syncConnected}|${ui.pendingSyncCount}|${ui.localFailSafeConnected}|${ui.wsConnected}|${ui.daemonConnected}|${ui.isMockMode}|$noTelemetry"
        if (hwKey != lastHardwareStatusKey) {
            lastHardwareStatusKey = hwKey
            val dotDrawable = GradientDrawable().apply { shape = GradientDrawable.OVAL }
            val connectedLive = ui.hardwareConnected && !noTelemetry
            when {
                connectedLive && ui.syncMode == com.swonal.kiosk.net.SyncMode.STANDALONE -> {
                    binding.btnHardwareStatus.background = p.accentMutedDrawable(d, 12f, 1.5f)
                    binding.tvHardwareStatus.text = if (ui.isMockMode) "MOCK 30Hz" else "STANDALONE 30Hz"
                    binding.tvHardwareStatus.setTextColor(p.accentInk)
                    dotDrawable.setColor(if (p.isDark) p.accentPrimary else p.accentInk)
                }
                connectedLive && ui.syncMode == com.swonal.kiosk.net.SyncMode.SERVER_SYNC -> {
                    binding.btnHardwareStatus.background = p.accentMutedDrawable(d, 12f, 1.5f)
                    val base = if (ui.isMockMode) "MOCK 30Hz" else "TONAL CDC 30Hz"
                    binding.tvHardwareStatus.text = if (ui.syncConnected) {
                        "$base • SYNC"
                    } else if (ui.pendingSyncCount > 0) {
                        "STANDALONE • Q${ui.pendingSyncCount}"
                    } else {
                        "$base • LOCAL"
                    }
                    binding.tvHardwareStatus.setTextColor(p.accentInk)
                    dotDrawable.setColor(if (p.isDark) p.accentPrimary else p.accentInk)
                }
                else -> {
                    binding.btnHardwareStatus.background = p.warningPillDrawable(d, 12f, interactive = true)
                    binding.tvHardwareStatus.text = if (ui.hardwareConnected) "NO TELEMETRY" else "DAEMON WAIT"
                    binding.tvHardwareStatus.setTextColor(p.warningText)
                    dotDrawable.setColor(0xFFFBBF24.toInt())
                }
            }
            binding.deviceLabel.text = when {
                !connectedLive -> "●  Trainer disconnected"
                ui.isMockMode || ui.pendingSyncCount > 0 -> binding.tvHardwareStatus.text
                else -> "●  Device ready"
            }
            binding.statusDot.background = dotDrawable
            updateStatusDotPulse(connectedLive)
        }
    }

    private fun resetHotPathCaches() {
        lastRepCount = Int.MIN_VALUE
        lastRepAdjustButtons = null
        lastWeightCenterInfo = ""
        lastArmSyncKey = null
        lastAccessory = ""
        lastModeKey = ""
        lastSymStatus = null
        lastSymBadgeText = ""
        lastLeftPct = Int.MIN_VALUE
        lastRightPct = Int.MIN_VALUE
        lastVelCurrentStr = ""
        lastVelUnitStr = ""
        lastVelPeakStr = ""
        lastVelDropStr = ""
        lastVelDropWarn = null
        lastFatigueAlert = null
        lastHardwareStatusKey = ""
        lastPartnerKey = ""
    }

    /** The set's full-weight reps; the lighter ones show beside them ([renderLighterReps]). */
    private fun renderCompletedReps(full: Int) {
        if (full != lastRepCount) {
            lastRepCount = full
            binding.tvCompletedReps.text = full.toString()
        }
    }

    /** "+3 Burnout" beside COMPLETED REPS: a fixed-width slot, kept while the mode has an assist or weight is engaged, so the deck never moves. */
    private fun renderLighterReps(shown: AssistedRepTracker.Shown) {
        val label = binding.tvLighterReps
        label.text = shown.text()
        label.visibility = when {
            shown.lighterReps > 0 -> View.VISIBLE
            shown.slot || app.repository.isWeightCurrentlyEngaged() -> View.INVISIBLE
            else -> View.GONE
        }
    }

    /**
     * Enables the −1 / +1 buttons while a set is live or its count is held ([RepAdjustPolicy]). Runs
     * on every telemetry frame (the weight state) and count change; does nothing unless it changed.
     * Disabled shows as dimmed text, not view alpha, which PressFeedback animates back to 1.
     */
    private fun renderRepAdjust(weightOn: Boolean = app.repository.telemetryFlow.value.weightEnabled) {
        val repo = app.repository
        val ui = repo.uiStateFlow.value
        val buttons = RepAdjustPolicy.buttons(
            locked = ui.authRequired || ui.authChecking,
            weightOn = weightOn,
            setReps = repo.setRepCountFlow.value,
            held = repo.setRepHeldFlow.value,
            releaseLogPending = repo.setRepReleaseLogPendingFlow.value,
            offTonal = repo.offTonalShown(ui)
        )
        if (buttons == lastRepAdjustButtons) return
        lastRepAdjustButtons = buttons
        styleRepAdjustButton(binding.btnRepMinus, buttons.minus)
        styleRepAdjustButton(binding.btnRepPlus, buttons.plus)
    }

    private fun styleRepAdjustButton(button: TextView, enabled: Boolean) {
        button.isEnabled = enabled
        val p = currentPalette
        button.setTextColor(if (enabled) p.textPrimary else ColorMath.withAlpha(p.textMuted, 0.45f))
    }

    /** 30Hz hot path: updates custom Canvas views directly; skips all unchanged Drawables & text! */
    private fun renderTelemetryHotPath(frame: TelemetryFrame, ui: KioskUiState) {
        renderRepAdjust(frame.weightEnabled)
        val faultBannerMode = when {
            frame.linkLost -> 2
            frame.faultShown -> 1
            else -> 0
        }
        if (faultBannerMode != lastMotorFaultBannerMode) {
            lastMotorFaultBannerMode = faultBannerMode
            renderSafetyAndFaultBanner(ui, frame)
        }
        renderStartPointNotice(frame)
        val unit = ui.activeUnit
        val bar = ui.activeBarMove
        binding.loadRow.loadDialView.updateTelemetry(
            enabled = frame.weightEnabled,
            targetLb = frame.targetWeightLb,
            appliedLb = frame.appliedResistanceLb,
            unit = unit,
            // The arc's top: on a bar move the bar's per-cable top (100 lb, 200 shown), as its range label says.
            maxLb = BarWeight.perArmLimits(ui.weightLimits, bar).maxLb,
            barTotal = bar
        )
        binding.loadRow.leftCableBar.updateCable(frame.leftCable, unit)
        binding.loadRow.rightCableBar.updateCable(frame.rightCable, unit)

        val pr1Rm = ui.activeExercisePr?.oneRepMaxEst
        val centerInfo = when {
            // Off the Tonal the dial itself says so ([LoadDialView.setOffTonalTarget]); a % of 1RM of the motor's
            // lowest weight would mean nothing there, so the line under it is the dial's range.
            OffTonal.isOffTonal(ui.activeExercise) -> ui.weightLimits.rangeLabel(unit)
            pr1Rm != null && pr1Rm > 0 -> "${((frame.targetWeightLb / pr1Rm) * 100.0).roundToInt()}% 1RM"
            frame.modifierPct > 0 -> ModeWording.dialBadge(frame.profileMode, frame.modifierPct)
            else -> if (bar) ui.weightLimits.barTotalDialLabel(unit) else ui.weightLimits.rangeLabel(unit)
        }
        if (centerInfo != lastWeightCenterInfo) {
            lastWeightCenterInfo = centerInfo
            binding.tvWeightCenterInfo.text = centerInfo
        }

        // Kiosk-wide VBT & Symmetry switch, then the lifter's layout (both halves hidden = no strip)
        val showTelemetry = ui.telemetryDisplayMode == TelemetryDisplayMode.ALWAYS &&
            (layoutShowsSymmetry || layoutShowsVelocity)
        // The rest timer takes the strip's place, except once the weight is on again (the timer still counts)
        val showRest = ui.restSecondsRemaining > 0 && !(frame.weightEnabled && showTelemetry)
        val summary = binding.restSummary.root
        if (frame.weightEnabled || !showRest || !demoGate.applied || !app.repository.workoutScreenMayChange()) summary.visibility = View.INVISIBLE
        else summary.visibility = View.VISIBLE
        val restVis = if (showRest) View.VISIBLE else View.GONE
        if (binding.restTimerOverlay.visibility != restVis) binding.restTimerOverlay.visibility = restVis
        // INVISIBLE keeps the strip's height, so the dial below stays put
        val targetVis = if (!showTelemetry) View.GONE else if (showRest) View.INVISIBLE else View.VISIBLE
        if (binding.telemetryStrip.visibility != targetVis) {
            binding.telemetryStrip.visibility = targetVis
            if (targetVis != View.VISIBLE) binding.loadRow.loadDialView.showBalance("")
            if (targetVis == View.VISIBLE) {
                renderVbtHotPath(app.repository.vbtFlow.value, ui)
            }
        }

        renderArmGuides(frame, ui)
        renderAccessoryButtonsIfChanged(frame.accessory)
        renderDynamicModeButtonsIfChanged(
            frame.profileMode,
            frame.modifierPct,
            frame.targetWeightLb,
            unit,
            ui.experimentalModesEnabled,
            bar
        )
        renderAutoCompleteCountdown(ui)
        renderOverloadPillVisibility(ui, frame)
    }

    /**
     * The "+N Ready" overload pill: shown only while the repository offers its hint against [frame]'s
     * target ([SwonalRepository.overloadPillOffered]: never a "+5" that lowers the dial, nor on an AUTO
     * step that Auto-Adjust handles), so it follows the dial; never while the lifter's layout hides the
     * PR line it sits on ([WorkoutCard.PR_LINE]). Visibility only (its label is set with the hint, in
     * [renderDiscreteUiState]); diffed and allocation-free for the 30 Hz hot path.
     */
    private fun renderOverloadPillVisibility(ui: KioskUiState, frame: TelemetryFrame) {
        val offered = !shownLayout.isHidden(WorkoutCard.PR_LINE) && app.repository.overloadPillOffered(ui, frame)
        val visibility = if (offered) View.VISIBLE else View.GONE
        if (binding.overloadReadyPill.visibility != visibility) binding.overloadReadyPill.visibility = visibility
    }

    /**
     * Auto-Complete Set countdown: the Complete & Log Set button drains (a dark overlay grows from
     * the right) and reads "Logging set in Ns"; the ✕ next to it cancels. Driven from the 30Hz hot
     * path and a short tick while it shows (progress) and discrete state (start/stop), with diffed
     * text/background writes.
     */
    private fun renderAutoCompleteCountdown(ui: KioskUiState) {
        val cd = ui.autoCompleteCountdown?.takeIf { ui.hardwareConnected }
        val active = cd != null
        if (active != lastAutoCompleteActive) {
            lastAutoCompleteActive = active
            if (active && binding.btnCompleteSet.width > 0) {
                // Keep the button from changing width as the label changes.
                binding.btnCompleteSet.minWidth = binding.btnCompleteSet.width
            }
            binding.btnCompleteSet.background = if (active) completeSetCountdownBg else completeSetIdleBg
            binding.btnCancelAutoComplete.visibility = if (active) View.VISIBLE else View.GONE
            if (!active) {
                binding.btnCompleteSet.text = COMPLETE_SET_LABEL
                lastAutoCompleteLabel = ""
            }
        }
        if (cd == null) return
        val now = AutoCompleteSetTimer.nowMs()
        completeSetCountdownBg?.setLevel((cd.elapsedFraction(now) * 10000f).roundToInt())
        val label = "Logging set in ${cd.secondsRemaining(now)}s"
        if (label != lastAutoCompleteLabel) {
            lastAutoCompleteLabel = label
            binding.btnCompleteSet.text = label
        }
    }

    private fun createCountdownButtonDrawable(p: SwonalPalette, d: Float, radiusDp: Float): LayerDrawable {
        val base = p.accentPillDrawable(d, radiusDp, interactive = false)
        val overlay = GradientDrawable().apply {
            setColor(0x59000000)
            // The pack's corners, as the accent pill under it.
            cornerRadius = p.cornerRadiusPx(radiusDp, d)
        }
        // Drains from the right as the countdown runs.
        val drain = ClipDrawable(overlay, Gravity.RIGHT, ClipDrawable.HORIZONTAL)
        return LayerDrawable(arrayOf(base, drain))
    }

    private fun renderTrainerCamera(frame: TrainerCameraPreview.Frame?) {
        val cameraPanel = binding.trainerCameraPanel
        floatingTrainerCamera.setShowing(frame != null)
        cameraPanel.trainerCameraImage.setImageBitmap(frame?.image)
        val metrics = frame?.metrics
        cameraPanel.trainerCameraMetrics.visibility = if (metrics == null) View.INVISIBLE else View.VISIBLE
        if (metrics == null) return
        fun update(label: TextView, value: String) {
            if (!android.text.TextUtils.equals(label.text, value)) label.text = value
        }
        update(cameraPanel.trainerCameraReps, metrics.reps)
        update(cameraPanel.trainerCameraTiming, metrics.timing)
        update(cameraPanel.trainerCameraJoint, metrics.joint)
        update(cameraPanel.trainerCameraCue, metrics.cue)
        val showCue = metrics.cue.isNotBlank() && metrics.joint.isNotBlank()
        val cueVisibility = if (showCue) View.VISIBLE else View.INVISIBLE
        cameraPanel.trainerCameraComparison.visibility = cueVisibility
        cameraPanel.trainerCameraComparisonDivider.visibility = cueVisibility
        val similar = metrics.cue == "Similar"
        if (cameraPanel.trainerCameraCue.isSelected != similar) {
            cameraPanel.trainerCameraCue.isSelected = similar
        }
    }

    private fun renderVbtHotPath(vbt: VbtMetrics, ui: KioskUiState) {
        if (binding.telemetryStrip.visibility != View.VISIBLE) return
        val unit = ui.activeUnit
        val sym = vbt.symmetry
        val p = currentPalette
        val d = resources.displayMetrics.density

        // Both layers occupy the same space. Live alerts always take precedence.
        val detail = metricsExpanded || vbt.fatigueAlert || sym.status == SymmetryStatus.CRITICAL || !layoutShowsVelocity
        val visibility = if (detail) View.VISIBLE else View.INVISIBLE
        if (binding.metricDetails.visibility != visibility) {
            binding.metricDetails.visibility = visibility
            binding.metricSummary.root.visibility = if (detail) View.INVISIBLE else View.VISIBLE
        }
        binding.symmetrySliderView.updateSymmetry(sym)
        binding.velocityGaugeView.updateFillPercent(vbt.gaugeFillPercent)

        if (sym.leftLoadPct != lastLeftPct) {
            lastLeftPct = sym.leftLoadPct
            binding.tvSymLeftPct.text = "L ${sym.leftLoadPct}%"
        }
        if (sym.rightLoadPct != lastRightPct) {
            lastRightPct = sym.rightLoadPct
            binding.tvSymRightPct.text = "R ${sym.rightLoadPct}%"
        }

        val badgeStr = String.format(Locale.US, "%s • Δ %.1f", sym.status.name, sym.positionDelta)
        if (badgeStr != lastSymBadgeText) {
            lastSymBadgeText = badgeStr
            binding.tvSymmetryBadge.text = badgeStr
        }
        binding.loadRow.loadDialView.showBalance(if (layoutShowsSymmetry) badgeStr else "", sym.puckPercent)
        if (sym.status != lastSymStatus) {
            lastSymStatus = sym.status
            when (sym.status) {
                SymmetryStatus.CRITICAL -> {
                    binding.tvSymmetryBadge.background = p.criticalBannerDrawable(d, 8f)
                    binding.tvSymmetryBadge.setTextColor(p.criticalText)
                }
                SymmetryStatus.DRIFT -> {
                    binding.tvSymmetryBadge.background = p.warningPillDrawable(d, 8f)
                    binding.tvSymmetryBadge.setTextColor(p.warningText)
                }
                SymmetryStatus.BALANCED -> {
                    binding.tvSymmetryBadge.background = p.accentMutedDrawable(d, 8f, 1f, interactive = false)
                    binding.tvSymmetryBadge.setTextColor(p.accentInk)
                }
            }
        }

        val velStr = Units.formatVelocityValue(vbt.currentVelocityCmSec, unit)
        if (velStr != lastVelCurrentStr) {
            lastVelCurrentStr = velStr
            binding.tvVelocityCurrent.text = velStr
        }
        val velUnit = Units.velocityUnitLabel(unit)
        if (velUnit != lastVelUnitStr) {
            lastVelUnitStr = velUnit
            binding.tvVelocityUnit.text = velUnit
        }
        val speed = "$velStr $velUnit"
        if (binding.metricSummary.speedSummary.text != speed) binding.metricSummary.speedSummary.text = speed
        val peakStr = "Peak ${Units.formatVelocity(vbt.peakSetVelocityCmSec, unit)}"
        if (peakStr != lastVelPeakStr) {
            lastVelPeakStr = peakStr
            binding.tvVelocityPeak.text = peakStr
            binding.metricSummary.peakSummary.text = peakStr.removePrefix("Peak ")
        }
        val dropStr = String.format(Locale.US, "-%.0f%% Velocity Drop", vbt.velocityDropPct)
        if (dropStr != lastVelDropStr) {
            lastVelDropStr = dropStr
            binding.tvVelocityDrop.text = dropStr
            binding.metricSummary.fatigueSummary.text = String.format(Locale.US, "%.0f%%", vbt.velocityDropPct)
        }
        val dropWarn = vbt.velocityDropPct >= 25.0
        if (dropWarn != lastVelDropWarn) {
            lastVelDropWarn = dropWarn
            binding.tvVelocityDrop.setTextColor(if (dropWarn) p.warningText else p.accentInk)
        }
        if (vbt.fatigueAlert != lastFatigueAlert) {
            lastFatigueAlert = vbt.fatigueAlert
            binding.btnEnableSpotterAlert.visibility = if (vbt.fatigueAlert) View.VISIBLE else View.GONE
            binding.tvVelocityPeak.visibility = if (vbt.fatigueAlert) View.GONE else View.VISIBLE
        }
    }

    private fun findTodayScheduledRoutine(ui: KioskUiState): com.swonal.kiosk.model.WorkoutTemplate? {
        val todayDow = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) - 1 // 0=Sun..6=Sat
        val activeUserId = ui.activeUser?.id
        // Archived routines keep their schedule (for when they're restored) but are never today's pick.
        val matchingForUser = ui.templates.firstOrNull { tpl ->
            tpl.archivedAt == null && todayDow in tpl.scheduleDays && (activeUserId == null || tpl.userId == activeUserId)
        }
        return matchingForUser ?: ui.templates.firstOrNull { tpl -> tpl.archivedAt == null && todayDow in tpl.scheduleDays }
    }

    private fun renderDiscreteUiState(ui: KioskUiState, telemetry: TelemetryFrame) {
        trainingPanel.invalidateIfStale()
        // 1. Opaque Auth Lock Privacy Scrim + Dialog
        binding.authLockScrim.visibility = if (ui.authRequired) View.VISIBLE else View.GONE
        if (ui.authRequired) {
            profileMenu?.dismiss()
            app.mediaStageController.minimize()
            // The lock also stops the sound of a pop-up it hides (once: this runs on every state change).
            if (prCelebration?.visibility == View.VISIBLE) stepCelebrationAside()
            audioPopup?.dismiss()
            hideWorkoutSummaryForLock()
        } else {
            maybeShowPendingWorkoutSummary()
        }
        if (ui.authRequired) {
            showDialogOnce("auth_lock") { AuthLockDialog() }
        }

        // 2. Theme, Accent & Theme Pack Palette (honors "dark" | "light" | "system")
        renderThemePalette(ui)
        val p = currentPalette
        val d = resources.displayMetrics.density

        // 2b. The lifter's workout-screen layout (applied only while live telemetry confirms the weight off)
        syncWorkoutLayout(ui, !telemetry.weightEnabled && app.repository.workoutScreenMayChange())

        // 3. Household Profile Pills
        renderProfilePillsIfChanged(ui)
        enterConsole()
        updateStage(ui)

        // 4. Partner Work-In Toggle (diffed to avoid per-second drawable reallocations)
        val todayScheduled = findTodayScheduledRoutine(ui)
        if (todayScheduled != null && ui.activeTemplateName != todayScheduled.name) {
            binding.btnTodayRoutine.visibility = View.VISIBLE
            binding.tvTodayRoutine.text = "Today: ${todayScheduled.name} ▶"
        } else {
            binding.btnTodayRoutine.visibility = View.GONE
        }

        val partnerKey = "${ui.users.size >= 2}|${ui.sessionState.partnerModeEnabled}|${ui.activeUser?.name}|${ui.partnerUser?.name}"
        if (partnerKey != lastPartnerKey) {
            lastPartnerKey = partnerKey
            if (ui.users.size >= 2) {
                binding.btnPartnerMode.visibility = View.VISIBLE
                val enabled = ui.sessionState.partnerModeEnabled
                binding.tvPartnerLabel.text = if (enabled) {
                    "Work In: ${ui.activeUser?.name ?: "A"} ⇄ ${ui.partnerUser?.name ?: "B"}"
                } else {
                    "Work In"
                }
                binding.btnPartnerMode.background = if (enabled) p.accentPillDrawable(d, 12f) else p.elevatedPillDrawable(d, 12f)
                val fg = if (enabled) p.accentTextColor else p.textPrimary
                binding.tvPartnerLabel.setTextColor(fg)
                binding.ivPartnerIcon.setColorFilter(if (enabled) fg else p.accentInk)
            } else {
                binding.btnPartnerMode.visibility = View.GONE
            }
        }

        // 5. Hardware Telemetry Status Pill + Pulsing Connected Dot
        renderHardwareStatusPill(ui)

        // 6. Queued Workout & Safety Cutout Banners
        val queued = ui.sessionState.queuedWorkout
        if (queued != null) {
            binding.queuedWorkoutBanner.visibility = View.VISIBLE
            binding.tvQueuedTitle.text = queued.templateName
        } else {
            binding.queuedWorkoutBanner.visibility = View.GONE
        }

        renderSafetyAndFaultBanner(ui, app.repository.telemetryFlow.value)

        // 7. Exercise Header Card
        val ex = ui.activeExercise
        val step = ui.currentStep
        binding.tvRoutinePill.text = if (ui.activeTemplateName != null && step != null) {
            ui.activeTemplateName
        } else {
            "FREE LIFT MODE"
        }
        val exerciseMissing = ex == null && ui.missingExerciseId != null
        binding.tvMuscleGroup.text = when {
            step == null -> ""
            ui.nextStep != null && ui.nextExercise != null -> "Preview  ›"
            else -> "Library  ›"
        }
        binding.tvMuscleGroup.visibility = View.VISIBLE
        binding.workoutProgress.apply {
            visibility = if (step != null) View.VISIBLE else View.INVISIBLE
            max = ui.routineSteps.size.coerceAtLeast(1)
            progress = ui.currentStepIdx + 1
        }
        val sides = SidesLabel.sidesOf(ex)
        val sidesTag = SidesLabel.tag(sides)
        binding.tvSidesTag.text = sidesTag ?: ""
        binding.tvSidesTag.visibility = if (sidesTag != null && step != null) View.VISIBLE else View.GONE
        if (ex != null && binding.tvExerciseTitle.text.toString() != ex.name && app.repository.workoutScreenMayChange()) {
            ConsoleMotion.TRAINING.enter(binding.tvExerciseTitle)
        }
        binding.tvExerciseTitle.text = ex?.name ?: if (exerciseMissing) MISSING_EXERCISE_TITLE else "Select Movement"
        binding.setupCard.tvExerciseSubtitle.text = if (exerciseMissing) {
            MISSING_EXERCISE_HINT
        } else if (step != null) {
            SidesLabel.setLine(step, sides)
        } else {
            ex?.notes ?: "Tap weight gauge or use handle click to engage"
        }

        // 8. Prev / Next & Form Demo (fixed-size slot = zero layout jump)
        val inRoutine = ui.routineSteps.isNotEmpty()
        binding.btnLiftHome.text = if (ui.sessionState.activeSessionId != null) "Exit" else "Home"
        binding.chooseExercise.visibility = if (inRoutine) View.INVISIBLE else View.VISIBLE
        binding.guidedSet.text = step?.let { "SET ${it.setNumber} OF ${it.totalSetsInItem}" }
        binding.upNextCard.setOnClickListener { openSessionPage(ui) }
        val preview = View.OnClickListener {
            if (ui.nextStep != null && ui.nextExercise != null) trainingPanel.preview()
            else binding.btnWorkoutLibrary.performClick()
        }
        binding.blockProgress.setOnClickListener(preview)
        binding.tvMuscleGroup.setOnClickListener(if (inRoutine) preview else null)
        binding.btnPrevExercise.contentDescription = if (inRoutine) "Previous step" else "Previous exercise"
        binding.btnNextExercise.contentDescription = if (inRoutine) "Next step" else "Next exercise"

        val mediaUrl = resolveMediaUrl(ui.serverUrl, ex?.mediaUrl)
        if (demoGate.applied && ui.showDemoPip && !mediaUrl.isNullOrBlank() && ex != null) {
            binding.formDemoCard.visibility = View.VISIBLE
            binding.tvCenteredStepStatus.visibility = View.GONE
            binding.btnRestoreFormDemo.visibility = View.GONE
            loadFormDemoMedia(mediaUrl, ui.syncEpoch)
        } else {
            binding.formDemoCard.visibility = View.GONE
            releaseFormDemoVideo()
            if (ui.activeTemplateName != null && ui.routineSteps.isNotEmpty()) {
                binding.tvCenteredStepStatus.visibility = View.VISIBLE
                binding.tvCenteredStepStatus.text = "${ui.currentStep?.note ?: ui.currentStep?.sourceSet ?: ui.activeTemplateName} • Step ${ui.currentStepIdx + 1} / ${ui.routineSteps.size}"
            } else {
                binding.tvCenteredStepStatus.visibility = if (mediaUrl.isNullOrBlank()) View.VISIBLE else View.GONE
                binding.tvCenteredStepStatus.text = "No demo available"
            }
            binding.btnRestoreFormDemo.visibility =
                if (!mediaUrl.isNullOrBlank() && !ui.showDemoPip) View.VISIBLE else View.GONE
        }

        // 9. Weight Stepper Labels (LB vs KG)
        if (Units.isKg(ui.activeUnit)) {
            binding.btnStepMinusLarge.text = "-2.5"
            binding.btnStepMinusSmall.text = "-0.5"
            binding.btnStepPlusSmall.text = "+0.5"
            binding.btnStepPlusLarge.text = "+2.5"
        } else {
            binding.btnStepMinusLarge.text = "-5"
            binding.btnStepMinusSmall.text = "-1"
            binding.btnStepPlusSmall.text = "+1"
            binding.btnStepPlusLarge.text = "+5"
        }

        // 10. Rest Timer countdown & Atmospheric Edge Glow (shown or hidden by renderTelemetryHotPath, below)
        val restSec = ui.restSecondsRemaining
        binding.backdropView.setRestTimerActive(restSec > 0)
        if (restSec > 0) {
            binding.restSummary.restTime.text = Units.formatCountdown(restSec)
            val last = ui.currentSetLogs()?.maxByOrNull { it.timestamp.ifBlank { it.createdAt } }
            binding.restSummary.previousSet.text = last?.let {
                val name = it.exercise?.name ?: ui.exercises.firstOrNull { ex -> ex.id == it.exerciseId }?.name.orEmpty()
                "PREVIOUS SET   ·   $name   ·   ${it.repsCompleted} reps"
            }.orEmpty()
            binding.restSummary.reviewSetup.text = if (step != null && ex != null) {
                "UP NEXT   ·   ${ex.name}   ·   Set ${step.setNumber}   ·   ${step.targetLabel()}   ›"
            } else "Review setup   ›"
            binding.tvRestCountdown.text = (if (ui.restPaused) "▶ " else "Ⅱ ") + Units.formatCountdown(restSec)
        }

        // 11. PR 1RM, PR Celebration & Progressive Overload Badges
        val pr = ui.activeExercisePr
        if (pr != null && pr.oneRepMaxEst > 0) {
            // Records are per arm; a bar move shows them as bar totals, like its dial.
            val bar = ui.activeBarMove
            val est = BarWeight.compact(pr.oneRepMaxEst, ui.activeUnit, bar)
            val maxW = BarWeight.compact(pr.maxWeightLb, ui.activeUnit, bar)
            val u = BarWeight.unitLabel(ui.activeUnit, bar)
            binding.tvPrBadge.text = "PR 1RM: $est $u (Max $maxW $u)"
            binding.tvPrBadge.setTextColor(p.accentInk)
            binding.ivPrTrophy.setColorFilter(p.accentInk)
        } else {
            binding.tvPrBadge.text = "PR 1RM: Baseline Pending"
            binding.tvPrBadge.setTextColor(p.textMuted)
            binding.ivPrTrophy.setColorFilter(p.textMuted)
        }

        if (!ui.lastPrBanner.isNullOrBlank()) {
            binding.prCelebrationPill.visibility = View.VISIBLE
            binding.tvPrCelebration.text = "NEW PR! ${ui.lastPrBanner}"
        } else {
            binding.prCelebrationPill.visibility = View.GONE
        }

        val overload = ui.overloadSuggestion
        if (overload != null && overload.ready) {
            val bar = ui.activeBarMove
            val bump = BarWeight.compact(overload.recommendedBumpLb, ui.activeUnit, bar)
            binding.tvOverloadReady.text = "+$bump ${BarWeight.unitLabel(ui.activeUnit, bar)} Ready"
        }
        // Its visibility follows the dial: renderTelemetryHotPath (also re-run below)

        // 12. Set Control Deck
        if (step != null) {
            binding.tvTargetReps.visibility = View.VISIBLE
            binding.tvTargetReps.text = when {
                step.targetSeconds == null -> "/ ${step.targetReps}"
                ui.intervalSeconds==null -> "▶ ${step.targetLabel()}"
                ui.intervalSeconds==0 -> "Time · Release"
                else -> (if(ui.intervalPaused) "▶ " else "Ⅱ ") + Units.formatCountdown(ui.intervalSeconds)
            }
        } else {
            binding.tvTargetReps.visibility = View.GONE
        }
        binding.btnFinishWorkout.visibility =
            if (ui.sessionState.activeSessionId != null) View.VISIBLE else View.GONE
        renderAutoCompleteCountdown(ui)

        val progress = WorkoutProgress.build(ui.routineSteps, ui.currentStepIdx, ui.currentSetLogs().orEmpty())
        val names = progress?.moves.orEmpty().map { move ->
            ui.exercises.firstOrNull { it.id == move.exerciseId }?.name ?: MISSING_EXERCISE_TITLE
        }
        binding.blockProgress.bind(progress, names, p)
        binding.tvUpNextLabel.text = "SESSION HISTORY"
        binding.tvUpNextMeta.visibility = View.VISIBLE
        binding.tvUpNextMeta.text = "View log  ›"
        binding.tvUpNextTitle.text = if (inRoutine) "" else ui.loggedSetLabel()

        val coachCfg = ui.coachConfig
        // A coach set up or removed mid-set shows or hides the bar once the weight is off (syncWorkoutLayout).
        val showCoach = coachBarGate.applied
        binding.inlineCoachRow.visibility =
            if (showCoach && !shownLayout.isHidden(WorkoutCard.COACH)) View.VISIBLE else View.GONE
        if (showCoach) {
            binding.tvCoachPreview.text = ui.coachReply
                ?: "Ask AI Coach (${coachCfg?.provider?.uppercase()}) about PRs, form, or say 'Add 5 lbs'..."
            val act = ui.coachAction
            if (act != null && act.label.isNotBlank()) {
                binding.btnCoachSuggestedAction.visibility = View.VISIBLE
                binding.btnCoachSuggestedAction.text = act.label
                binding.btnCoachSuggestedAction.tag = act
            } else {
                binding.btnCoachSuggestedAction.visibility = View.GONE
                binding.btnCoachSuggestedAction.tag = null
            }
        }

        // 13. Music Dock
        renderMusicDock(ui)

        // 14. Off the Tonal: the dial shows the move's target and an OFF THE TONAL badge while the weight is off
        // (diffed in the view). Its attachment comes from the card's own resolver, so a lifter's pick (HANDLES on a
        // Bodyweight move) changes both the same way. Then re-sync telemetry & VBT-coupled highlights (cheap due to diff caches)
        binding.loadRow.loadDialView.setOffTonalTarget(
            OffTonal.dialTarget(
                ui.activeExercise,
                ui.currentStep,
                ui.activeExercise?.let { app.repository.shownAttachmentFor(it, ui) },
                ui.activeUnit,
                ui.activeAutoAdjustSetting
            )
        )
        renderTelemetryHotPath(telemetry, ui)
        renderVbtHotPath(app.repository.vbtFlow.value, ui)
    }

    /**
     * Offers the lifter's layout to [layoutGate] and, if it changed, lays the optional cards out
     * again. Only hides or shrinks optional cards ([WorkoutCard]). Also offers whether a coach is set
     * up to [coachBarGate] (the bar itself is shown by the render). Returns true when either changed.
     */
    private fun syncWorkoutLayout(ui: KioskUiState, mayChange: Boolean): Boolean {
        val guided = ui.routineSteps.isNotEmpty()
        val showHome = !guided && !ui.sessionState.partnerModeEnabled && ui.activeUser != null &&
            (ui.sessionState.queuedWorkout == null || ui.sessionState.activeSessionId != null)
        val home = binding.btnLiftHome
        if (mayChange) home.visibility = if (showHome) View.VISIBLE else View.GONE
        else if (!showHome && home.visibility == View.VISIBLE) home.visibility = View.INVISIBLE
        val workoutHome = binding.btnWorkoutHome
        val showWorkoutHome = guided && ui.activeUser != null
        if (mayChange) workoutHome.visibility = if (showWorkoutHome) View.VISIBLE else View.GONE
        else if (!showWorkoutHome && workoutHome.visibility == View.VISIBLE) workoutHome.visibility = View.INVISIBLE
        val progressChanged = binding.blockProgress.visibility != (if (guided) View.VISIBLE else View.GONE)
        val history = if (guided || ui.workoutLayout.isHidden(WorkoutCard.UP_NEXT)) View.GONE else View.VISIBLE
        pendingStepLayout = progressChanged || binding.upNextCard.visibility != history || workoutHome.visibility != (if (showWorkoutHome) View.VISIBLE else View.GONE) ||
            guided != (binding.guidedNav.visibility != View.GONE) ||
            home.visibility != (if (showHome) View.VISIBLE else View.GONE)
        if (pendingStepLayout && mayChange) {
            binding.guidedNav.visibility = if (guided) View.VISIBLE else View.GONE
            binding.blockProgress.visibility = if (guided) View.VISIBLE else View.GONE
            binding.upNextCard.visibility = history
            val edge = ((if (guided) 22 else 41) * resources.displayMetrics.density).toInt()
            binding.nextRow.layoutParams = (binding.nextRow.layoutParams as ViewGroup.MarginLayoutParams).apply {
                leftMargin = edge
                rightMargin = edge
            }
            val footer = binding.footerRow
            val params = footer.layoutParams as ViewGroup.MarginLayoutParams
            params.topMargin = ((if (guided) 18 else 52) * resources.displayMetrics.density).toInt()
            footer.layoutParams = params
            pendingStepLayout = false
        } else if (binding.guidedNav.visibility != View.GONE) {
            binding.guidedNav.visibility = if (guided) View.VISIBLE else View.INVISIBLE
        }
        val demoChanged = demoGate.offer(ui.showDemoPip, weightEngaged = !mayChange)
        if (mayChange && (demoChanged || progressChanged)) trainingPanel.sizeDemo(demoGate.applied, guided)
        if (!mayChange) {
            if (guided && binding.upNextCard.visibility == View.VISIBLE) binding.upNextCard.visibility = View.INVISIBLE
            if (!guided && binding.blockProgress.visibility == View.VISIBLE) binding.blockProgress.visibility = View.INVISIBLE
        }
        val coachChanged = coachBarGate.offer(ui.coachConfigured, weightEngaged = !mayChange)
        if (!layoutGate.offer(ui.workoutLayout, weightEngaged = !mayChange)) return coachChanged || demoChanged
        applyWorkoutLayout(layoutGate.applied)
        return true
    }

    /**
     * Per telemetry frame: closes the audio popup while the weight is on, applies a held layout (or
     * coach bar change) once live telemetry confirms the weight off ([com.swonal.kiosk.net.SwonalRepository.workoutScreenMayChange]).
     */
    private fun onWeightObserved(engagedNow: Boolean) {
        if (armGuidesBlocked(engagedNow) != armGuideWeightOn) {
            renderArmGuides(app.repository.telemetryFlow.value, app.repository.uiStateFlow.value)
        }
        if (engagedNow) trainingPanel.close()
        // A theme pack font / corner style held back while the weight was on (gated on its own signal).
        if (!engagedNow) applyHeldThemeStyle()
        if (!engagedNow && programStrip.pending) programStrip.applyDeferred()
        if (!engagedNow) floatingTrainerCamera.reconcile()
        if (engagedNow) pendingSetup = null
        else if (retryStage && app.repository.workoutScreenMayChange()) retryPendingStage()
        if (engagedNow) {
            if (audioPopup?.isShowing == true) audioPopup?.dismiss()
        } else if (pendingStepLayout || layoutGate.pending != null || coachBarGate.pending != null || demoGate.pending != null) {
            val repo = app.repository
            if (!repo.workoutScreenMayChange()) return
            val ui = repo.uiStateFlow.value
            if (syncWorkoutLayout(ui, mayChange = true)) renderDiscreteUiState(ui, repo.telemetryFlow.value)
        }
    }

    /** The parts of a layout that don't depend on other state; the rest is read by the render functions. */
    private fun applyWorkoutLayout(layout: WorkoutLayout) {
        audioPopup?.dismiss()
        layoutShowsSymmetry = layout.isShown(WorkoutCard.SYMMETRY)
        layoutShowsVelocity = layout.isShown(WorkoutCard.VELOCITY)
        binding.symmetryColumn.visibility = if (layoutShowsSymmetry) View.VISIBLE else View.GONE
        binding.velocityColumn.visibility = if (layoutShowsVelocity) View.VISIBLE else View.GONE
        binding.telemetryDivider.visibility =
            if (layoutShowsSymmetry && layoutShowsVelocity) View.VISIBLE else View.GONE
        binding.tvUpNextLabel.visibility =
            if (layout.modeOf(WorkoutCard.UP_NEXT) == CardMode.SHOWN) View.VISIBLE else View.GONE
        binding.prBadgePill.visibility = if (layout.isHidden(WorkoutCard.PR_LINE)) View.GONE else View.VISIBLE
        if (!layout.offersVoiceToggle && inlineVoiceActive) stopInlineVoiceControl()
        renderLastTime()
    }

    /** The "Last time" line: gone when the lifter hid it, otherwise as [LastTimeLine.render] shows it. */
    private fun renderLastTime() {
        if (shownLayout.isHidden(WorkoutCard.LAST_TIME)) {
            if (binding.setupCard.tvLastTime.visibility != View.GONE) binding.setupCard.tvLastTime.visibility = View.GONE
        } else {
            LastTimeLine.render(binding.setupCard.tvLastTime, lastTimeText)
        }
    }

    private fun updateStatusDotPulse(shouldPulse: Boolean) {
        if (shouldPulse) {
            if (statusDotAnimator == null) {
                statusDotAnimator = ObjectAnimator.ofFloat(binding.statusDot, View.ALPHA, 1f, 0.30f).apply {
                    duration = 900L
                    repeatMode = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE
                    start()
                }
            }
        } else {
            statusDotAnimator?.cancel()
            statusDotAnimator = null
            binding.statusDot.alpha = 1f
        }
    }

    private fun renderMusicDock(ui: KioskUiState) {
        // The lifter's audio layout: the DEVICE volume + Voice row in the dock (today), behind a
        // top-bar speaker button (popup), or hidden. The row shows with or without a music provider
        // set up; a music error still shows in the dock.
        val audioMode = shownLayout.modeOf(WorkoutCard.AUDIO)
        val showAudioButton = audioMode == CardMode.BUTTON
        binding.btnAudioControls.visibility = if (showAudioButton) View.VISIBLE else View.GONE
        if (!showAudioButton) audioPopup?.dismiss()
        val showRow = audioMode == CardMode.SHOWN
        val nativeMedia = app.mediaStageController.stateFlow.value
        val hasNativeMedia = nativeMedia.isActive || !nativeMedia.error.isNullOrBlank()
        val hasError = (ui.musicConfigured && !ui.musicError.isNullOrBlank()) || !nativeMedia.error.isNullOrBlank()
        binding.musicDock.visibility = if (showRow || hasError || nativeMedia.isActive) View.VISIBLE else View.GONE
        if (audioPopup?.isShowing != true) {
            binding.deviceVolumeRow.visibility = if (showRow) View.VISIBLE else View.GONE
        }
        app.mediaStageController.setDucked(ui.musicState.isDucked)
        if (hasNativeMedia) {
            binding.musicPlayerRow.visibility = if (nativeMedia.isActive) View.VISIBLE else View.GONE
            if (!nativeMedia.error.isNullOrBlank()) {
                binding.musicErrorRow.visibility = View.VISIBLE
                binding.tvMusicError.text = nativeMedia.error
            } else {
                binding.musicErrorRow.visibility = View.GONE
            }
            if (nativeMedia.isActive) {
                val item = nativeMedia.currentItem
                binding.tvTrackTitle.text = item?.title?.ifBlank { nativeMedia.sourceName } ?: nativeMedia.sourceName
                val sub = listOfNotNull(
                    item?.subtitle?.takeIf { it.isNotBlank() },
                    nativeMedia.sourceName.takeIf { it.isNotBlank() },
                    if (nativeMedia.isBuffering) "Buffering..." else null
                ).joinToString(" • ")
                binding.tvTrackSubtitle.text = sub.ifBlank { "Native Media Stage" }
                binding.tvDuckedBadge.visibility = if (ui.musicState.isDucked) View.VISIBLE else View.GONE
                val pct = if (nativeMedia.durationMs > 0L) {
                    ((nativeMedia.positionMs * 1000L) / nativeMedia.durationMs).toInt().coerceIn(0, 1000)
                } else 0
                binding.musicProgressBar.progress = pct
                val artUrl = com.swonal.kiosk.media.MediaSourceConfigStore.sanitizeArtworkUrl(item?.artworkUrl)
                if (artUrl != lastAlbumArtUrl) {
                    lastAlbumArtUrl = artUrl
                    if (artUrl != null) {
                        binding.ivAlbumArt.visibility = View.VISIBLE
                        binding.ivAlbumArt.load(artUrl, app.mediaArtworkImageLoader) {
                            crossfade(true)
                            for ((k, v) in item?.headers.orEmpty()) {
                                addHeader(k, v)
                            }
                        }
                    } else {
                        binding.ivAlbumArt.visibility = View.GONE
                    }
                }
                binding.ivMusicPlayPause.setImageResource(if (nativeMedia.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                binding.btnMusicPrev.alpha = if (nativeMedia.canSkipPrevious) 1.0f else 0.40f
                binding.btnMusicPrev.isEnabled = nativeMedia.canSkipPrevious
                binding.btnMusicPlayPause.alpha = 1.0f
                binding.btnMusicPlayPause.isEnabled = true
                binding.btnMusicNext.alpha = if (nativeMedia.canSkipNext) 1.0f else 0.40f
                binding.btnMusicNext.isEnabled = nativeMedia.canSkipNext
            }
            binding.ivMuteChimes.setImageResource(if (ui.soundMuted) R.drawable.ic_volume_x else R.drawable.ic_activity)
            binding.ivMuteChimes.setColorFilter(if (ui.soundMuted) currentPalette.textMuted else currentPalette.accentInk)
            return
        }
        binding.musicPlayerRow.visibility = View.GONE
        if (!ui.musicConfigured) {
            binding.musicErrorRow.visibility = View.GONE
            binding.ivMuteChimes.setImageResource(if (ui.soundMuted) R.drawable.ic_volume_x else R.drawable.ic_activity)
            binding.ivMuteChimes.setColorFilter(if (ui.soundMuted) currentPalette.textMuted else currentPalette.accentInk)
            return
        }
        val ms = ui.musicState

        if (!ui.musicError.isNullOrBlank()) {
            binding.musicErrorRow.visibility = View.VISIBLE
            binding.tvMusicError.text = ui.musicError
        } else {
            binding.musicErrorRow.visibility = View.GONE
        }

        binding.tvTrackTitle.text = ms.trackName.ifBlank { "Not Playing" }
        val activeDev = ui.musicDevices.firstOrNull { it.isActive || it.id == ms.activeDeviceId }
        val defaultLibrespot = SwonalRepository.findLibrespotDevice(ui.musicDevices)
        val rawSpeaker = activeDev?.name ?: defaultLibrespot?.name ?: "Select Speaker"
        val speakerDisplayName = rawSpeaker
            .replace(Regex("\\(?librespot\\)?", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .ifBlank { "Tonal Speakers" }
        binding.tvActiveSpeaker.text = speakerDisplayName

        binding.tvTrackSubtitle.text = if (ms.isConnected) {
            ms.artistName.ifBlank { "Spotify Connect" }
        } else {
            "Connect a music service to play"
        }
        binding.tvDuckedBadge.visibility = if (ms.isDucked) View.VISIBLE else View.GONE
        (application as? SwonalApp)?.librespotAudioBridge?.setDucked(ms.isDucked)

        val pct = if (ms.durationMs > 0) ((ms.progressMs * 1000L) / ms.durationMs).toInt().coerceIn(0, 1000) else 0
        binding.musicProgressBar.progress = pct

        val artUrl = ms.artworkUrl
        if (artUrl != lastAlbumArtUrl) {
            lastAlbumArtUrl = artUrl
            if (!artUrl.isNullOrBlank()) {
                binding.ivAlbumArt.visibility = View.VISIBLE
                binding.ivAlbumArt.load(artUrl) { crossfade(true) }
            } else {
                binding.ivAlbumArt.visibility = View.GONE
            }
        }

        binding.ivMusicPlayPause.setImageResource(if (ms.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        val transportAlpha = if (ms.isConnected) 1.0f else 0.40f
        binding.btnMusicPrev.alpha = transportAlpha
        binding.btnMusicPlayPause.alpha = transportAlpha
        binding.btnMusicNext.alpha = transportAlpha
        binding.btnMusicPrev.isEnabled = ms.isConnected
        binding.btnMusicPlayPause.isEnabled = ms.isConnected
        binding.btnMusicNext.isEnabled = ms.isConnected

        val vol = (ms.volumePct ?: 70).coerceIn(0, 100)
        if (!seekingVolume) {
            binding.musicVolumeSeek.progress = vol
            binding.tvVolumePct.text = "$vol%"
        }

        binding.ivMuteChimes.setImageResource(if (ui.soundMuted) R.drawable.ic_volume_x else R.drawable.ic_activity)
        binding.ivMuteChimes.setColorFilter(if (ui.soundMuted) currentPalette.textMuted else currentPalette.accentInk)
    }

    private fun armGuidesBlocked(engagedNow: Boolean): Boolean {
        val repo = app.repository
        return engagedNow || repo.loadBlockedNow() || (armGuideWeightOn && !repo.workoutScreenMayChange())
    }

    /**
     * The arm guides beside the cable bars ([ArmGuideVisibility]), the ticks once an arm is set, and the chime.
     * Never up while the weight is on by any telemetry, while a Weight On request is unanswered
     * ([armGuidesBlocked]), or while the arm readings may be stale. Shows only: it sends the motor nothing.
     */
    private fun renderArmGuides(frame: TelemetryFrame, ui: KioskUiState) {
        // Judge the attachment against the routine item's / lifter's pick, not just the catalog default.
        // A move done off the Tonal has no arm target: treated as none (no guides, no ticks, no chime).
        val ex = ui.activeExercise?.takeUnless { OffTonal.isOffTonal(it) }?.let { it.copy(accessory = ui.accessoryFor(it, ui.currentStep)) }
        val alignment = ex?.let { ArmAlignmentHelper.evaluate(frame, it) }

        // Reset chime transition state & attachment confirmation whenever the active exercise changes
        if (ex == null || alignment == null) {
            lastArmExerciseId = null
            lastArmStatus = null
        } else if (lastArmExerciseId != ex.id) {
            lastArmExerciseId = ex.id
            lastArmStatus = alignment.status
            lastAccessory = ""
        } else if (lastArmStatus != null &&
            lastArmStatus != ArmAlignmentStatus.ALIGNED &&
            alignment.status == ArmAlignmentStatus.ALIGNED
        ) {
            app.soundEngine.muted = ui.soundMuted
            app.soundEngine.play(SwonalSoundEngine.Cue.ARM_ALIGNED)
            lastArmStatus = alignment.status
        } else {
            lastArmStatus = alignment.status
        }

        val repo = app.repository
        val readingsLive = !frame.placeholder && !frame.snapshot && !frame.linkLost && !repo.motorUnreachableFlow.value
        if (ex != lastArmGuideExercise || frame.armPositions != lastArmGuideArms) {
            lastArmGuideExercise = ex
            lastArmGuideArms = frame.armPositions
            lastArmGuide = ex?.let { ArmGuide.build(frame, it, lastArmGuide) }
        }
        val guide = lastArmGuide
        armGuideWeightOn = armGuidesBlocked(frame.weightEnabled)
        binding.root.removeCallbacks(armGuideRecheck)
        if (armGuideWeightOn && !frame.weightEnabled && !repo.isWeightCurrentlyEngaged()) {
            binding.root.postDelayed(armGuideRecheck, ARM_GUIDE_RECHECK_MS)
        }
        val phase = armGuideVisibility.update(
            exerciseKey = ex?.id,
            allMatched = guide?.allMatched == true,
            live = readingsLive && !armGuideWeightOn
        )
        if (guide != null) {
            binding.loadRow.leftArmGuide.update(guide)
            binding.loadRow.rightArmGuide.update(guide)
        }
        binding.loadRow.leftArmGuide.show(phase)
        binding.loadRow.rightArmGuide.show(phase)
        binding.loadRow.leftCableBar.armSet = readingsLive && guide?.left?.matched == true
        binding.loadRow.rightCableBar.armSet = readingsLive && guide?.right?.matched == true

        val key = "${ex?.id}|${alignment?.targetText}|${alignment?.status}|${guide?.allMatched}|$readingsLive|$armGuideWeightOn"
        binding.setupCard.armSetupDiagram.update(guide, readingsLive && !armGuideWeightOn)
        if (key == lastArmSyncKey) return
        lastArmSyncKey = key
        binding.setupSelector.text = alignment?.let {
            val prefix = if (readingsLive && it.status == ArmAlignmentStatus.ALIGNED) "" else "Check · "
            val accessory = it.targetText.substringAfter(" • ").lowercase(Locale.US).replace('_', ' ').replaceFirstChar { c -> c.uppercase() }
            "$prefix$accessory · ${it.targetText.substringBefore(" • ")}"
        } ?: "Setup"

        val p = currentPalette
        val d = resources.displayMetrics.density
        when {
            alignment?.status == ArmAlignmentStatus.UNLOCKED -> {
                binding.setupCard.btnArmSync.background = p.warningPillDrawable(d, 10f, interactive = true)
                binding.setupCard.btnArmInfo.setColorFilter(p.warningText)
            }
            readingsLive && guide?.allMatched == true -> {
                binding.setupCard.btnArmSync.background = p.successPillDrawable(d, 10f, interactive = true)
                binding.setupCard.btnArmInfo.setColorFilter(p.successText)
            }
            else -> {
                binding.setupCard.btnArmSync.background = p.elevatedPillDrawable(d, 10f, interactive = true)
                binding.setupCard.btnArmInfo.setColorFilter(p.textMuted)
            }
        }
    }

    private fun renderAccessoryButtonsIfChanged(activeAccessory: String) {
        val ui = app.repository.uiStateFlow.value
        val exId = ui.activeExercise?.id.orEmpty()
        val targetAcc = ui.activeAccessory ?: "HANDLES"
        val norm = activeAccessory.uppercase(Locale.US)
        // A confirmation is the confirming lifter's own: the next lifter has to confirm again
        if (confirmedAccessoryExerciseId != null && confirmedAccessoryUserId != ui.activeUser?.id) {
            confirmedAccessoryExerciseId = null
            confirmedAccessoryName = null
            confirmedAccessoryUserId = null
        }
        val isConfirmed = confirmedAccessoryExerciseId == exId && confirmedAccessoryName == targetAcc
        val cacheKey = "$exId|$targetAcc|$norm|$isConfirmed"
        if (cacheKey == lastAccessory) return
        lastAccessory = cacheKey

        val p = currentPalette
        val d = resources.displayMetrics.density
        val mapping = listOf(
            "HANDLES" to binding.setupCard.btnAccHandles,
            "BAR" to binding.setupCard.btnAccBar,
            "ROPE" to binding.setupCard.btnAccRope,
            AccessoryCatalog.ANKLE_STRAPS to binding.setupCard.btnAccStraps
        )
        mapping.forEach { (acc, view) ->
            // Only the attachment that is actually selected is highlighted. The exercise's
            // recommended attachment gets the amber/green confirm colors only while it is
            // the selected one, so picking another attachment turns it off like the rest.
            val isSelected = norm == acc
            val isTarget = acc == targetAcc
            val isSelectedTarget = isSelected && isTarget
            val isConfirmedTarget = isSelectedTarget && isConfirmed
            val isSelectedNonTarget = isSelected && !isTarget
            when {
                isConfirmedTarget -> {
                    view.background = p.successPillDrawable(d, 9f, interactive = true)
                    view.setTextColor(p.successText)
                    view.alpha = 1f
                }
                isSelectedTarget -> {
                    view.background = p.warningPillDrawable(d, 9f, interactive = true)
                    view.setTextColor(p.warningText)
                    view.alpha = 1f
                }
                isSelectedNonTarget -> {
                    view.background = p.accentMutedDrawable(d, 9f, 1.8f)
                    view.setTextColor(p.accentInk)
                    view.alpha = 1f
                }
                else -> {
                    view.background = p.elevatedPillDrawable(d, 9f)
                    view.setTextColor(p.textMuted)
                    view.alpha = 0.72f
                }
            }
        }
    }

    private fun renderDynamicModeButtonsIfChanged(
        activeMode: String,
        modifierPct: Int,
        targetWeightLb: Double,
        unit: String,
        experimentalEnabled: Boolean,
        barTotal: Boolean
    ) {
        val norm = activeMode.lowercase(Locale.US)
        val effPct = Units.effectiveModifierPct(norm, modifierPct)
        val key = "$norm|$effPct|$targetWeightLb|$unit|$experimentalEnabled|$barTotal"
        if (key == lastModeKey) return
        lastModeKey = key

        val p = currentPalette
        val d = resources.displayMetrics.density
        // A weight pill lights for the weight part, an assist pill for the assist: "chains+burnout" lights both.
        val weightPart = ModeCombos.weightPart(norm)
        val modeName = ModeCombos.label(weightPart)
        binding.modeSelector.text = if (effPct > 0) "$modeName · $effPct%" else modeName
        val assistPart = ModeCombos.assistPart(norm)
        binding.assistSelector.text = assistPart?.let { "${ModeCombos.label(it)}  ●" } ?: "Spotter"
        val modes = listOf(
            Triple("standard", "Standard", binding.btnModeStandard),
            Triple("eccentric", "Eccentric", binding.btnModeEccentric),
            Triple("chains", "Chains", binding.btnModeChains),
            Triple("smart_flex", "Smart Flex", binding.btnModeSmartFlex),
            Triple("spotter", "Spotter", binding.btnModeSpotter),
            Triple("burnout", "Burnout", binding.btnModeBurnout)
        )
        modes.forEach { (id, label, view) ->
            val selected = id == weightPart || id == assistPart
            view.text = label
            view.isSelected = selected
            view.background = if (selected) p.accentPillDrawable(d, 12f) else p.elevatedPillDrawable(d, 12f)
            view.setTextColor(if (selected) p.accentTextColor else p.textPrimary)
        }

        binding.setupCard.experimentalModesRow.visibility = if (experimentalEnabled) View.VISIBLE else View.GONE
        if (experimentalEnabled) {
            binding.setupCard.tvExperimentalModesBadge.background = GradientDrawable().apply {
                setColor(ColorMath.withAlpha(0xFFF59E0B.toInt(), if (p.isDark) 0.18f else 0.15f))
                cornerRadius = 8f * d
                setStroke((1f * d).toInt(), ColorMath.withAlpha(0xFFF59E0B.toInt(), 0.7f))
            }
            binding.setupCard.tvExperimentalModesBadge.setTextColor(if (p.isDark) 0xFFFBBF24.toInt() else 0xFFB45309.toInt())

            val expModes = listOf(
                Triple("bell_eccentric", "Bell + Ecc", binding.setupCard.btnModeBellEccentric),
                Triple("reverse_chains_eccentric", "Rev Chains + Ecc", binding.setupCard.btnModeRevChainsEcc),
                Triple("chains_eccentric", "Chains + Ecc", binding.setupCard.btnModeChainsEcc),
                Triple("quadratic_eccentric", "Quad + Ecc", binding.setupCard.btnModeQuadEcc),
                Triple("perturbation", "Perturbation", binding.setupCard.btnModePerturbation),
                Triple("reverse_chains", "Rev Chains", binding.setupCard.btnModeRevChains),
                Triple("eccentric_reduction", "Ecc Reduction", binding.setupCard.btnModeEccReduction)
            )
            expModes.forEach { (id, label, view) ->
                val selected = norm == id
                view.text = label
                view.isSelected = selected
                view.background = if (selected) p.accentPillDrawable(d, 10f) else p.elevatedPillDrawable(d, 10f)
                view.setTextColor(if (selected) p.accentTextColor else p.textPrimary)
            }
        }

        val showModifierRow = Units.modeSupportsModifier(norm)
        binding.setupCard.modifierControlRow.visibility = if (showModifierRow) View.VISIBLE else View.GONE
        if (showModifierRow) {
            // The load the modifier % adds (or, for Eccentric Reduction, takes off the lowering phase).
            val modifierLb = Units.calculateDynamicAddedWeightLb(targetWeightLb, norm, effPct)
            // On a bar move the added load is shown on the bar too: twice the per-arm amount, "LB TOTAL".
            val modifierDisp = BarWeight.compact(modifierLb, unit, barTotal)
            binding.setupCard.tvModifierModeLabel.text = ModeWording.modifierLabel(norm)
            binding.setupCard.tvModifierValue.text = ModeWording.modifierValue(norm, effPct, modifierDisp, BarWeight.unitLabel(unit, barTotal))
        }
        binding.setupCard.tvModeDescription.text = ModeWording.description(norm, effPct)
        trainingPanel.paintChoices()
    }

    private fun rebuildProfilePills(ui: KioskUiState) {
        profileMenu?.dismiss()
        val container = binding.profilePillsContainer
        container.removeAllViews()
        fun select(user: User) {
            val repo = app.repository
            val current = repo.uiStateFlow.value
            when (TrainingHome.forLifter(current, ui.activeUser?.id, repo.isWeightCurrentlyEngaged())) {
                TrainingHome.CLOSED -> Unit
                TrainingHome.RESUME -> openSessionPage(current)
                else -> if (current.users.any { it.id == user.id }) repo.switchUser(user.id)
            }
        }
        if (ui.users.size > 2) {
            val user = ui.users.firstOrNull { it.id == ui.activeUser?.id } ?: ui.users.first()
            container.addView(profilePill(user, user.id == ui.activeUser?.id, isTrigger = true) { anchor ->
                showProfileMenu(anchor, ui.users, ui.activeUser?.id, ::select)
            })
        } else {
            ui.users.forEach { user ->
                container.addView(profilePill(user, user.id == ui.activeUser?.id) { select(user) })
            }
        }
        binding.btnCalendar.visibility = if (ui.activeUser == null) View.GONE else View.VISIBLE
        binding.btnHome.visibility = binding.btnCalendar.visibility
        binding.btnHome.setTextColor(currentPalette.accentInk)
        binding.btnCalendar.setTextColor(currentPalette.textPrimary)
    }

    private fun showProgram(planId: String?, date: Long?) {
        val r = app.repository
        if (r.isWeightCurrentlyEngaged() || r.uiStateFlow.value.authRequired) return
        showDialogOnce("library") { WorkoutLibraryDialog().apply {
            arguments = android.os.Bundle().apply {
                putBoolean("calendar", true)
                putString("planId", planId)
                if (date != null) putLong("date", date)
            }
        } }
    }

    internal fun profilePill(user: User, isActive: Boolean, isTrigger: Boolean = false, onClick: (View) -> Unit): View {
        val p = currentPalette
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val userAccent = ColorMath.parseHexColor(user.accentColor)
        // Use darkened accentInk border in Light Mode so Volt Lime/Cyan remain crisp on white
        val ringBorderColor = if (p.isDark) userAccent else ColorMath.mixAccentInkLight(userAccent)
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = if (isActive) {
                GradientDrawable().apply {
                    setColor(ColorMath.withAlpha(userAccent, 0.16f))
                    cornerRadius = 12f * d
                    setStroke(dp(2), ringBorderColor)
                }
            } else {
                p.elevatedPillDrawable(d, 12f)
            }
            alpha = if (isActive) 1f else 0.75f
            setPadding(dp(8), dp(5), dp(12), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(48)
            ).apply { marginEnd = dp(8) }
            isClickable = true
            isFocusable = true
            if (isTrigger) {
                contentDescription = "Switch profile, current profile: ${if (isActive) user.name else "none"}"
            }
            setOnClickListener(onClick)

            addView(TextView(this@MainActivity).apply {
                text = user.name.take(1).uppercase(Locale.US)
                textSize = 12f
                gravity = Gravity.CENTER
                typeface = SwonalFonts.sans(this@MainActivity, p.fontFamily, FontRole.BLACK)
                setTextColor(ColorMath.getContrastTextColor(userAccent))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(userAccent)
                }
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(8) }
            })

            addView(TextView(this@MainActivity).apply {
                text = if (isTrigger && !isActive) "Select profile ▾" else if (isTrigger) "${user.name} ▾" else user.name
                textSize = 13f
                typeface = SwonalFonts.sans(this@MainActivity, p.fontFamily, FontRole.BOLD)
                setTextColor(p.textPrimary)
            })
        }.also { PressFeedback.attachSingle(it) }
    }

    private fun showProfileMenu(anchor: View, users: List<User>, activeId: String?, onSelect: (User) -> Unit) {
        val repo = app.repository
        if (repo.uiStateFlow.value.authRequired || repo.isWeightCurrentlyEngaged()) return
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val rows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        val scroll = ScrollView(this).apply { addView(rows) }
        val popup = PopupWindow(scroll, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        users.forEach { user ->
            val row = profilePill(user, user.id == activeId) {
                popup.dismiss()
                if (!repo.isWeightCurrentlyEngaged()) onSelect(user)
            }
            rows.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
                topMargin = dp(4)
                bottomMargin = dp(4)
            })
        }
        rows.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        popup.width = maxOf(rows.measuredWidth, anchor.width)
        popup.height = minOf(rows.measuredHeight, binding.rootContainer.height / 2)
        popup.setBackgroundDrawable(currentPalette.surfaceCardDrawable(density, 14f))
        popup.elevation = dp(6).toFloat()
        popup.isOutsideTouchable = true
        popup.setTouchInterceptor { _, _ ->
            com.swonal.kiosk.util.IdleActivityTracker.noteActivity()
            false
        }
        popup.setOnDismissListener { profileMenu = null }
        profileMenu = popup
        popup.showAsDropDown(anchor)
    }

    /** The start-point banner's icon and texts, found by place (they have no ids, see activity_kiosk.xml). Colors only. */
    private fun tintStartPointBanner(p: SwonalPalette) {
        (binding.startPointBanner.getChildAt(0) as? android.widget.ImageView)?.setColorFilter(p.accentInk)
        (binding.startPointBanner.getChildAt(1) as? LinearLayout)?.let { textCol ->
            (textCol.getChildAt(0) as? TextView)?.setTextColor(p.accentInk)
            (textCol.getChildAt(1) as? TextView)?.setTextColor(p.textPrimary)
        }
    }

    private fun applyPaletteToAllViews(p: SwonalPalette) {
        val d = resources.displayMetrics.density
        binding.rootContainer.setBackgroundColor(p.bgCanvas)
        binding.authLockScrim.setBackgroundColor(p.bgCanvas)
        binding.backdropView.applyPalette(p)
        binding.loadRow.loadDialView.applyPalette(p)
        binding.loadRow.leftCableBar.applyPalette(p)
        binding.loadRow.rightCableBar.applyPalette(p)
        binding.symmetrySliderView.applyPalette(p)
        binding.loadRow.leftArmGuide.applyPalette(p)
        binding.loadRow.rightArmGuide.applyPalette(p)
        binding.setupCard.armSetupDiagram.applyPalette(p)
        binding.velocityGaugeView.applyPalette(p)

        // Surface Cards + Material Elevations (gives Light Mode crisp diffused depth)
        // Zero elevation on translucent cards prevents Android 6.0 (API 23) Mali-T860 sharp rectangular
        // shadow bleed behind rounded corners (especially visible in Light mode).
        trainingPanel.style(p)
        binding.topStatusBar.background = p.surfaceCardDrawable(d, 18f)
        // Fade the media into the canvas. The playback buttons and metrics paint above this layer.
        binding.formDemoCard.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(p.bgCanvas, p.bgElevated, p.bgCanvas)
        )
        binding.formDemoMediaFrame.foreground = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(p.bgCanvas, 0, 0, 0, 0, 0, 0, 0, ColorMath.withAlpha(p.bgCanvas, 0.32f), p.bgCanvas)
        )
        val cameraPanel = binding.trainerCameraPanel
        val cameraBold = SwonalFonts.sansBold(this)
        listOf(
            cameraPanel.trainerCameraDragHandle, cameraPanel.trainerCameraReps, cameraPanel.trainerCameraTiming,
            cameraPanel.trainerCameraLive, cameraPanel.trainerCameraJoint, cameraPanel.trainerCameraCue
        ).forEach { it.typeface = cameraBold }

        cameraPanel.root.background = p.solidSurfaceDrawable(d, 22f)
        cameraPanel.trainerCameraMetrics.background = p.elevatedPillDrawable(d, 14f, interactive = false)
        cameraPanel.trainerCameraVideo.background = GradientDrawable().apply {
            setColor(p.bgCanvas)
            cornerRadius = p.cornerRadiusPx(13f, d)
        }
        listOf(
            cameraPanel.trainerCameraDragHandle, cameraPanel.trainerCameraReps, cameraPanel.trainerCameraTiming,
            cameraPanel.trainerCameraJoint
        ).forEach {
            it.setTextColor(p.textPrimary)
            it.compoundDrawableTintList = ColorStateList.valueOf(p.textMuted)
        }
        cameraPanel.trainerCameraRepsLabel.setTextColor(p.textMuted)
        cameraPanel.trainerCameraTimingLabel.setTextColor(p.textMuted)
        listOf(cameraPanel.trainerCameraTimingDivider, cameraPanel.trainerCameraComparisonDivider)
            .forEach { it.setBackgroundColor(p.borderSubtle) }

        val selected = intArrayOf(android.R.attr.state_selected)
        val anyState = intArrayOf()
        val pillColors = ColorStateList(arrayOf(selected, anyState), intArrayOf(p.successText, p.textPrimary))
        listOf(cameraPanel.trainerCameraLive, cameraPanel.trainerCameraCue).forEach {
            it.background = StateListDrawable().apply {
                addState(selected, p.successPillDrawable(d, 16f, interactive = false))
                addState(anyState, p.elevatedPillDrawable(d, 16f, interactive = false))
            }
            it.setTextColor(pillColors)
            it.compoundDrawableTintList = pillColors
        }
        binding.setupCard.root.background = p.surfaceCardDrawable(d, 18f)
        binding.repTile.background = p.elevatedPillDrawable(d, 18f, p.borderTopHighlight)
        binding.editRepsIcon.setColorFilter(p.accentInk)
        binding.footerRow.background = p.solidSurfaceDrawable(d, 18f)
        binding.musicDock.background = p.secondaryBarDrawable(d, 18f)
        binding.metricSummary.speedSummary.setTextColor(p.textPrimary)
        binding.metricSummary.peakSummary.setTextColor(p.textPrimary)
        binding.metricSummary.fatigueSummary.setTextColor(p.accentInk)
        binding.metricSummary.speedSummaryLabel.setTextColor(p.textMuted)
        binding.metricSummary.peakSummaryLabel.setTextColor(p.textMuted)
        binding.metricSummary.fatigueSummaryLabel.setTextColor(p.textMuted)
        val dividerColor = ColorMath.withAlpha(p.textPrimary, 0.36f)
        binding.metricSummary.peakDivider.setBackgroundColor(dividerColor)
        binding.metricSummary.fatigueDivider.setBackgroundColor(dividerColor)
        binding.telemetryStrip.background = GradientDrawable().apply {
            cornerRadius = 20f * d
            setColor(ColorMath.withAlpha(p.bgSurfaceSolid, 0.70f))
            setStroke(d.toInt().coerceAtLeast(1), ColorMath.withAlpha(p.textPrimary, 0.26f))
        }
        binding.restTimerOverlay.background = p.surfaceCardDrawable(d, 18f, p.accentPrimary, 2f)

        listOf(
            binding.topStatusBar,
            binding.setupCard.root,
            binding.setControlDeck,
            binding.musicDock
        ).forEach { ViewCompat.setElevation(it, 0f) }

        // Banners: today's corner radii in every pack (the safety spine), like their system font.
        val banner = p.standardCorners()
        binding.queuedWorkoutBanner.background = banner.surfaceCardDrawable(d, 14f, p.accentPrimary, 2f)
        binding.ivQueuedIcon.setColorFilter(p.accentInk)
        binding.tvQueuedSubtitle.setTextColor(p.accentInk)
        binding.tvQueuedTitle.setTextColor(p.textPrimary)
        binding.btnDismissQueued.background = banner.elevatedPillDrawable(d, 10f)
        binding.btnDismissQueued.setTextColor(p.textPrimary)
        binding.btnStartQueued.background = banner.accentPillDrawable(d, 10f)
        binding.btnStartQueued.setTextColor(p.accentTextColor)

        // The warnings float over the cards and their fills are see-through: an opaque surface goes behind
        fun overCards(fill: Drawable): Drawable {
            val opaque = GradientDrawable().apply {
                setColor(p.bgSurfaceSolid or 0xFF000000.toInt())
                cornerRadius = 14f * d
            }
            return LayerDrawable(arrayOf(opaque, fill))
        }
        binding.safetyCutoutBanner.background = overCards(p.criticalBannerDrawable(d, 14f))
        binding.ivSafetyIcon.setColorFilter(p.criticalBorder)
        binding.tvSafetyTitle.setTextColor(p.criticalText)
        binding.tvSafetyBody.setTextColor(p.criticalText)
        binding.btnAckSafety.background = p.criticalBannerDrawable(d, 10f, interactive = true)
        binding.btnAckSafety.setTextColor(p.textPrimary)

        binding.motorUnreachableBanner.background = overCards(p.criticalBannerDrawable(d, 14f))
        binding.ivMotorUnreachableIcon.setColorFilter(p.criticalBorder)
        binding.tvMotorUnreachableTitle.setTextColor(p.criticalText)
        binding.tvMotorUnreachableBody.setTextColor(p.criticalText)

        binding.bootMotorNoticeBanner.background = overCards(p.warningPillDrawable(d, 14f))
        binding.ivBootMotorNoticeIcon.setColorFilter(p.warningText)
        binding.tvBootMotorNoticeTitle.setTextColor(p.warningText)
        binding.tvBootMotorNoticeBody.setTextColor(p.textPrimary)
        binding.btnDismissBootMotorNotice.background = banner.elevatedPillDrawable(d, 10f)
        binding.btnDismissBootMotorNotice.setTextColor(p.textPrimary)

        binding.startPointBanner.background = overCards(banner.accentMutedDrawable(d, 14f, 1f, interactive = false))
        tintStartPointBanner(p)

        // Top Bar Icon Pills
        binding.btnCompanionQr.background = p.elevatedPillDrawable(d, 12f)
        binding.ivCompanionQr.setColorFilter(p.accentInk)
        binding.tvCompanionQr.setTextColor(p.textPrimary)
        binding.btnSwocial.background = p.elevatedPillDrawable(d, 12f)
        binding.ivSwocial.setColorFilter(p.accentInk)
        binding.btnHistory.background = p.elevatedPillDrawable(d, 12f)
        binding.ivHistory.setColorFilter(p.accentInk)
        binding.btnWorkoutHome.background = InsetDrawable(p.elevatedPillDrawable(d, 12f), (4 * d).toInt())
        val house = androidx.core.graphics.PathParser.createPathFromPathData(
            "M3 10L12 2L21 10V21H15V14H9V21H3Z"
        )
        binding.workoutHomeIcon.background = android.graphics.drawable.ShapeDrawable(
            android.graphics.drawable.shapes.PathShape(house, 24f, 24f)
        ).apply {
            paint.color = p.accentInk
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeJoin = android.graphics.Paint.Join.ROUND
            paint.strokeWidth = 2f
        }
        binding.btnQuickPrefs.background = p.elevatedPillDrawable(d, 12f)
        binding.ivQuickPrefs.setColorFilter(p.accentInk)
        audioPopup?.dismiss()

        // Exercise Header
        binding.workoutProgress.progressTintList = android.content.res.ColorStateList.valueOf(p.accentPrimary)
        binding.tvRoutinePill.background = null
        binding.tvRoutinePill.setTextColor(p.accentInk)
        binding.tvMuscleGroup.setTextColor(p.textMuted)
        binding.tvSidesTag.background = p.accentMutedDrawable(d, 99f, strokeWidthDp = 1f, interactive = false)
        binding.tvSidesTag.setTextColor(p.accentInk)
        binding.tvExerciseTitle.setTextColor(p.textPrimary)
        binding.setupCard.tvExerciseSubtitle.setTextColor(p.textMuted)
        binding.setupCard.tvLastTime.setTextColor(p.textMuted)
        binding.btnWorkoutLibrary.background = p.elevatedPillDrawable(d, 10f)
        binding.ivWorkoutLibrary.setColorFilter(p.accentInk)
        binding.tvWorkoutLibrary.setTextColor(p.textPrimary)
        binding.btnTodayRoutine.background = p.accentPillDrawable(d, 10f)
        binding.tvTodayRoutine.setTextColor(p.accentTextColor)

        // Prev / Next & Form Demo
        binding.btnPrevExercise.background = p.elevatedPillDrawable(d, 12f)
        binding.ivPrev.setColorFilter(p.accentInk)
        binding.tvPrevLabel.setTextColor(p.textPrimary)
        binding.btnNextExercise.background = p.elevatedPillDrawable(d, 12f)
        binding.ivNext.setColorFilter(p.accentInk)
        binding.tvNextLabel.setTextColor(p.textPrimary)
        binding.btnCloseFormDemo.setTextColor(p.textPrimary)
        binding.tvCenteredStepStatus.setTextColor(p.textMuted)
        binding.btnRestoreFormDemo.background = p.elevatedPillDrawable(d, 10f)
        binding.btnRestoreFormDemo.setTextColor(p.accentInk)

        // Rest Timer
        binding.tvRestLabel.setTextColor(p.textMuted)
        binding.tvRestCountdown.setTextColor(p.textPrimary)
        binding.btnRestAdd15.background = p.elevatedPillDrawable(d, 10f)
        binding.btnRestAdd15.setTextColor(p.textPrimary)
        binding.btnRestSkip.background = p.accentPillDrawable(d, 10f)
        binding.ivRestSkip.setColorFilter(p.accentTextColor)
        binding.tvRestSkip.setTextColor(p.accentTextColor)

        // Weight Stepper Strip
        listOf(
            binding.btnStepMinusLarge,
            binding.btnStepMinusSmall,
            binding.btnStepPlusSmall,
            binding.btnStepPlusLarge
        ).forEach {
            it.background = p.elevatedPillDrawable(d, 12f)
            it.setTextColor(p.textPrimary)
        }
        binding.tvWeightCenterInfo.setTextColor(p.textMuted)

        // PR & Overload Pills
        binding.prBadgePill.background = p.elevatedPillDrawable(d, 10f)
        binding.prCelebrationPill.background = p.accentPillDrawable(d, 10f, interactive = false)
        binding.ivPrSparkle.setColorFilter(p.accentTextColor)
        binding.tvPrCelebration.setTextColor(p.accentTextColor)
        binding.overloadReadyPill.background = p.accentMutedDrawable(d, 10f, 1.2f)
        binding.ivOverload.setColorFilter(p.accentInk)
        binding.tvOverloadReady.setTextColor(p.accentInk)

        // Telemetry Strip
        binding.ivSymmetry.setColorFilter(p.accentInk)
        binding.tvSymmetryHeader.setTextColor(p.textPrimary)
        binding.tvSymLeftPct.setTextColor(p.textMuted)
        binding.tvSymCenterLabel.setTextColor(p.textMuted)
        binding.tvSymRightPct.setTextColor(p.textMuted)
        binding.telemetryDivider.setBackgroundColor(p.borderSubtle)
        binding.ivVelocity.setColorFilter(p.accentInk)
        binding.tvVelocityHeader.setTextColor(p.textPrimary)
        binding.tvVelocityPeak.setTextColor(p.textMuted)
        binding.tvVelocityCurrent.setTextColor(p.textPrimary)
        binding.tvVelocityUnit.setTextColor(p.textMuted)
        binding.btnEnableSpotterAlert.background = p.warningPillDrawable(d, 8f, interactive = true)
        binding.ivZapSpotter.setColorFilter(p.warningText)
        binding.tvZapSpotter.setTextColor(p.warningText)

        // Set Control Deck
        binding.tvRepsLabel.setTextColor(p.textMuted)
        binding.tvCompletedReps.setTextColor(p.textPrimary)
        binding.tvTargetReps.setTextColor(p.textPrimary)
        binding.tvLighterReps.setTextColor(p.textMuted)
        binding.btnRepMinus.background = p.elevatedPillDrawable(d, 12f)
        binding.btnRepPlus.background = p.elevatedPillDrawable(d, 12f)
        lastRepAdjustButtons = null
        renderRepAdjust()
        completeSetIdleBg = p.accentPillDrawable(d, 14f)
        completeSetCountdownBg = createCountdownButtonDrawable(p, d, 14f)
        binding.btnCompleteSet.background =
            if (lastAutoCompleteActive) completeSetCountdownBg else completeSetIdleBg
        binding.btnCompleteSet.setTextColor(p.accentTextColor)
        binding.btnCancelAutoComplete.background = p.elevatedPillDrawable(d, 14f)
        binding.btnCancelAutoComplete.setColorFilter(p.textPrimary)
        binding.btnFinishWorkout.background = p.elevatedPillDrawable(d, 14f)
        binding.btnFinishWorkout.setTextColor(p.textPrimary)
        binding.upNextCard.background = p.elevatedPillDrawable(d, 12f, interactive = false)
        binding.tvUpNextLabel.setTextColor(p.textMuted)
        binding.tvUpNextTitle.setTextColor(p.textPrimary)
        binding.tvUpNextMeta.setTextColor(p.accentInk)
        binding.setupCard.deckDivider.setBackgroundColor(p.borderSubtle)
        binding.tvModeHeader.setTextColor(p.textMuted)
        binding.tvAssistHeader.setTextColor(p.textMuted)
        binding.setupCard.tvModeDescription.setTextColor(p.textMuted)
        binding.setupCard.tvModifierModeLabel.setTextColor(p.textMuted)
        binding.setupCard.btnModifierMinus.background = p.elevatedPillDrawable(d, 9f)
        binding.setupCard.btnModifierMinus.setTextColor(p.textPrimary)
        binding.setupCard.tvModifierValue.setTextColor(p.accentInk)
        binding.setupCard.btnModifierPlus.background = p.elevatedPillDrawable(d, 9f)
        binding.setupCard.btnModifierPlus.setTextColor(p.textPrimary)

        // Inline Coach (uses emerald successPillDrawable matching web bg-emerald-500/25)
        binding.inlineCoachRow.background = p.elevatedPillDrawable(d, 12f, interactive = false)
        renderHeartRatePill(app.repository.liveHeartRateFlow.value, app.bleHeartRateMonitor.status.value)
        binding.ivCoachBot.setColorFilter(p.accentInk)
        binding.tvCoachPreview.setTextColor(p.textPrimary)
        binding.btnCoachSuggestedAction.background = p.successPillDrawable(d, 8f)
        binding.btnCoachSuggestedAction.setTextColor(p.successText)
        binding.btnOpenCoachModal.background = p.accentPillDrawable(d, 10f)
        binding.ivCoachMic.setColorFilter(p.accentTextColor)
        binding.tvOpenCoachLabel.setTextColor(p.accentTextColor)

        // Music Dock + Custom Rounded ProgressBar & swonal-range SeekBar
        binding.musicErrorRow.background = p.criticalBannerDrawable(d, 8f)
        binding.tvMusicError.setTextColor(p.criticalText)
        binding.btnDismissMusicError.setColorFilter(p.criticalText)
        binding.albumArtFrame.background = p.accentMutedDrawable(d, 10f, 1f, interactive = false)
        binding.ivAlbumFallback.setColorFilter(p.accentInk)
        binding.tvTrackTitle.setTextColor(p.textPrimary)
        binding.tvTrackSubtitle.setTextColor(p.textMuted)
        binding.tvDuckedBadge.background = p.warningPillDrawable(d, 6f)
        binding.tvDuckedBadge.setTextColor(p.warningText)

        val barFillColor = if (p.isDark) p.accentPrimary else p.accentInk
        val makeSeekThumb = {
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(barFillColor)
                setSize((14f * d).toInt(), (14f * d).toInt())
                setStroke((2f * d).toInt().coerceAtLeast(1), p.bgSurfaceSolid)
            }
        }
        binding.musicProgressBar.progressDrawable = createRoundedTrackDrawable(p.bgElevated, barFillColor, 4f * d)
        binding.deviceVolumeSeek.progressDrawable = createRoundedTrackDrawable(p.bgElevated, barFillColor, 6f * d)
        binding.deviceVolumeSeek.thumb = makeSeekThumb()
        binding.musicVolumeSeek.progressDrawable = createRoundedTrackDrawable(p.bgElevated, barFillColor, 6f * d)
        binding.musicVolumeSeek.thumb = makeSeekThumb()

        binding.btnMusicPrev.background = p.elevatedPillDrawable(d, 10f)
        binding.ivMusicPrev.setColorFilter(p.textPrimary)
        binding.btnMusicPlayPause.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(p.accentPrimary)
        }
        binding.ivMusicPlayPause.setColorFilter(p.accentTextColor)
        binding.btnMusicNext.background = p.elevatedPillDrawable(d, 10f)
        binding.ivMusicNext.setColorFilter(p.textPrimary)

        binding.btnSelectSpeaker.background = p.accentMutedDrawable(d, 10f, 1.2f)
        binding.ivSpeakerIcon.setColorFilter(p.accentInk)
        binding.tvActiveSpeaker.setTextColor(p.textPrimary)
        binding.tvSpeakerChevron.setTextColor(p.accentInk)

        binding.deviceVolumePill.background = p.elevatedPillDrawable(d, 10f, interactive = false)
        val volumeState = app.deviceVolume.state.value
        renderDeviceVolumeIcon(volumeState.isSilent, volumeState.silentHold, p)
        binding.tvDeviceVolLabel.setTextColor(p.textPrimary)
        binding.tvDeviceVolumePct.setTextColor(p.textPrimary)

        updateVoiceButtonStyle()
        binding.btnCallAgent.background = p.elevatedPillDrawable(d, 12f)
        binding.ivCallAgent.setColorFilter(p.accentInk)
        binding.tvCallAgent.setTextColor(p.textPrimary)
        updateNativeMediaButtonStyle()
        binding.mediaStageOverlay.setBackgroundColor(p.bgCanvas)
        binding.mediaStageTopBar.setBackgroundColor(p.bgDialog)
        binding.tvMediaStageSource.setTextColor(p.accentInk)
        binding.tvMediaStageTitle.setTextColor(p.textPrimary)
        binding.btnMediaStageBrowse.background = p.elevatedPillDrawable(d, 10f)
        binding.btnMediaStageBrowse.setTextColor(p.textPrimary)
        binding.btnMediaStageMinimize.background = p.accentMutedDrawable(d, 10f, 1.2f)
        binding.btnMediaStageMinimize.setTextColor(p.accentInk)
        binding.btnMediaStageStop.background = p.elevatedPillDrawable(d, 10f)
        binding.btnMediaStageStop.setTextColor(p.textPrimary)
        binding.tvMediaStageAudioTitle.setTextColor(p.textPrimary)
        binding.tvMediaStageAudioSubtitle.setTextColor(p.textMuted)

        binding.volumePill.background = p.elevatedPillDrawable(d, 10f, interactive = false)
        binding.ivVolume.setColorFilter(p.accentInk)
        binding.tvSpotifyVolLabel.setTextColor(p.textMuted)
        binding.tvVolumePct.setTextColor(p.textPrimary)
        binding.btnMuteChimes.background = p.elevatedPillDrawable(d, 10f)
        binding.btnMusicPicker.background = p.elevatedPillDrawable(d, 10f)
        binding.ivMusicPicker.setColorFilter(p.accentInk)
        binding.tvMusicPicker.setTextColor(p.textPrimary)

        lastUsersKey = ""
    }

    private fun createRoundedTrackDrawable(trackColor: Int, fillColor: Int, heightPx: Float): LayerDrawable {
        val radius = heightPx * 0.5f
        val bg = GradientDrawable().apply {
            setColor(trackColor)
            cornerRadius = radius
            setSize(-1, heightPx.toInt().coerceAtLeast(4))
        }
        val fg = GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = radius
            setSize(-1, heightPx.toInt().coerceAtLeast(4))
        }
        val clip = ClipDrawable(fg, Gravity.START, ClipDrawable.HORIZONTAL)
        return LayerDrawable(arrayOf(bg, clip)).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
        }
    }

    internal fun resolveMediaUrl(serverUrl: String, mediaUrl: String?): String? {
        if (mediaUrl.isNullOrBlank()) return null
        val trimmed = mediaUrl.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("file://")) {
            return trimmed
        }
        val rel = trimmed.trimStart('/')
        // 1. Check custom uploaded media stored on-device
        val localFile = java.io.File(filesDir, rel)
        if (localFile.exists() && localFile.isFile) {
            return android.net.Uri.fromFile(localFile).toString()
        }
        // 2. Check bundled offline APK assets (`assets/media/*.svg`)
        if (rel.startsWith("media/") && !rel.contains("..")) {
            val fileName = rel.removePrefix("media/")
            val bundledExists = runCatching {
                assets.open("media/$fileName").use { true }
            }.getOrDefault(false)
            if (bundledExists) {
                return "file:///android_asset/media/$fileName"
            }
        }
        // 3. Fallback to paired Sync Server (if configured), else active web host
        val remoteSyncBase = if (app.prefs.syncMode == com.swonal.kiosk.net.SyncMode.SERVER_SYNC) {
            app.prefs.syncServerUrl.trim().trimEnd('/')
        } else {
            ""
        }
        if (remoteSyncBase.isNotEmpty()) {
            return "$remoteSyncBase/$rel"
        }
        return "${serverUrl.trimEnd('/')}/$rel"
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun loadFormDemoMedia(fullUrl: String, epoch: Long) {
        val generation = app.prefs.syncGeneration
        if (fullUrl == lastMediaUrl && generation == lastMediaGeneration && epoch == lastMediaEpoch) return
        lastMediaEpoch = epoch
        lastMediaGeneration = generation
        lastMediaUrl = fullUrl
        val isVideo = fullUrl.matches(Regex(".*\\.(mp4|webm)(\\?.*)?$", RegexOption.IGNORE_CASE))
        binding.demoPlayback.text = if (isVideo) "Ⅱ  Form Demo" else "Form Demo"
        if (isVideo) {
            binding.ivFormDemo.visibility = View.GONE
            binding.pvFormDemo.visibility = View.VISIBLE
            val player = exoPlayer ?: ExoPlayer.Builder(this).build().also {
                exoPlayer = it
                binding.pvFormDemo.player = it
                it.repeatMode = Player.REPEAT_MODE_ONE
                it.volume = 0f
            }
            prepareFormVideo(player, fullUrl)
            player.playWhenReady = true
        } else {
            // Pause any active ExoPlayer WITHOUT resetting lastMediaUrl (prevents Coil reload loop!)
            exoPlayer?.pause()
            binding.pvFormDemo.visibility = View.GONE
            binding.ivFormDemo.visibility = View.VISIBLE
            // Bundled vector diagrams include coaching text at both ends. Leave it above the readouts.
            val diagram = fullUrl.substringBefore('?').endsWith(".svg", ignoreCase = true)
            binding.ivFormDemo.scaleType = if (diagram) android.widget.ImageView.ScaleType.FIT_CENTER
                else android.widget.ImageView.ScaleType.CENTER_CROP
            val density = resources.displayMetrics.density
            binding.ivFormDemo.setPadding(0, if (diagram) (18 * density).toInt() else 0, 0,
                if (diagram) (100 * density).toInt() else 0)
            binding.ivFormDemo.showDemo(fullUrl, lifecycleScope)
        }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    internal fun prepareFormVideo(player: ExoPlayer, fullUrl: String) {
        val item = MediaItem.fromUri(fullUrl)
        val calls = app.repository.cloudSyncManager.catalogClipCalls(fullUrl)
        if (calls == null) {
            player.setMediaItem(item)
        } else {
            val source = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(this)
                .setDataSourceFactory(androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(calls))
                .createMediaSource(item)
            player.setMediaSource(source)
        }
        player.prepare()
    }

    private fun releaseFormDemoVideo() {
        lastMediaUrl = null
        binding.pvFormDemo.player = null
        exoPlayer?.release()
        exoPlayer = null
    }

    /**
     * Hardware-safe handoff to Stock Tonal UI from Quick Preferences:
     * refuses while locked, while weight is engaged, or during boot motor takeover, confirms
     * resistance is disengaged, hands off tonal-daemon, starts the Return-to-Swonal overlay,
     * and launches the stock Tonal package.
     */
    private fun launchStockTonalUi() {
        val repo = app.repository
        if (repo.uiStateFlow.value.authRequired) {
            Toast.makeText(this, "Unlock Swonal before switching to Stock Tonal UI", Toast.LENGTH_SHORT).show()
            return
        }
        if (repo.isWeightCurrentlyEngaged()) {
            Toast.makeText(this, "Disengage weight before switching to Stock Tonal UI", Toast.LENGTH_LONG).show()
            return
        }
        if (stockHandoffInProgress) return
        // Not during a Restart / Shut Down attempt or post-update daemon handoff (switchToStockMode() enforces it too).
        if (com.swonal.kiosk.util.DevicePower.actionInProgress.get()) {
            Toast.makeText(this, com.swonal.kiosk.util.StockTonalControl.POWER_ATTEMPT_RUNNING_MESSAGE, Toast.LENGTH_LONG).show()
            return
        }
        if (com.swonal.kiosk.net.AppUpdateManager.daemonHandoffInProgress.get() ||
            com.swonal.kiosk.net.AppUpdateManager.pendingInstallRecoveryRunning()
        ) {
            Toast.makeText(this, com.swonal.kiosk.net.AppUpdateManager.PENDING_INSTALL_RECOVERY_MESSAGE, Toast.LENGTH_LONG).show()
            return
        }
        stockHandoffInProgress = true
        repo.setEngageBlockedForStockHandoff(true)
        lifecycleScope.launch {
            try {
                if (repo.stockHandoffBlockedByBoot()) return@launch
                if (repo.isWeightCurrentlyEngaged()) {
                    Toast.makeText(
                        applicationContext,
                        "Disengage weight before switching to Stock Tonal UI",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                val confirmResult = repo.disableWeightAndConfirmOff()
                // With no daemon installed nothing can confirm the disengage (and nothing of ours drives
                // the motor), so NO_RESPONSE then passes; an installed daemon that is quiet still stops here.
                val daemon = if (confirmResult == com.swonal.kiosk.util.WeightOffConfirmation.Result.NO_RESPONSE) {
                    repo.probeDaemonInstall()
                } else {
                    null
                }
                if (!com.swonal.kiosk.net.StockHandoffFallback.weightCheckAllowsHandoff(
                        confirmResult,
                        repo.isWeightCurrentlyEngaged(),
                        daemon
                    )
                ) {
                    Toast.makeText(
                        applicationContext,
                        "Could not confirm weight disengage — aborting Stock Tonal launch",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                val switched = repo.switchToStockMode()
                if (!switched) {
                    Toast.makeText(
                        applicationContext,
                        "Stock mode handoff failed — check tonal-daemon before launching Tonal",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                // Launch escape hatch overlay so user is never trapped in stock mode
                com.swonal.kiosk.service.StockOverlayService.start(applicationContext)
                if (isFinishing || isDestroyed) return@launch
                val intent = packageManager.getLaunchIntentForPackage("com.tonal.apps.machineclient2.beta")
                if (intent != null) {
                    startActivity(intent)
                } else {
                    Toast.makeText(applicationContext, "Stock Tonal UI is not installed", Toast.LENGTH_SHORT).show()
                }
            } finally {
                repo.setEngageBlockedForStockHandoff(false)
                stockHandoffInProgress = false
            }
        }
    }

    /**
     * Restart / Shut Down from Quick Preferences. Kiosk engage requests are blocked and the
     * daemon's motor maintenance lock is held for the whole attempt (the lock also refuses handle
     * buttons and other clients that reach the daemon directly), and the device only goes down
     * once fresh telemetry confirms weight is off. The daemon starts unlocked after boot. If the
     * daemon doesn't answer the lock request at all while a live check shows it owns the motor,
     * Restart goes ahead without that confirmation after a second tap, once the daemon has stayed
     * silent past a supervised restart and unless the weight reads on; Shut Down is refused
     * ([com.swonal.kiosk.util.PowerActionLockPolicy]).
     */
    private fun runPowerAction(action: com.swonal.kiosk.util.DevicePower.Action) {
        val power = com.swonal.kiosk.util.DevicePower
        // A Restart waiting for its second tap (the daemon didn't answer): this tap answers it.
        if (action == com.swonal.kiosk.util.DevicePower.Action.RESTART && power.restartConfirmation.answer()) return
        // Before either branch: until startup has applied the restored state (the engage block and
        // the lock keeper for a restored hold), no attempt starts, a retry included, so none sends
        // a lock request ahead of it (MotorAdmission's startup gate).
        com.swonal.kiosk.util.MotorAdmission.powerTapRefusal()?.let {
            Toast.makeText(this, it, Toast.LENGTH_LONG).show()
            return
        }
        // Locked until reboot after an earlier attempt: the lock stays held, so retrying is safe.
        val retryWhileLocked = power.lockedUntilReboot.get()
        // An earlier attempt is still running (e.g. a lock request or its release waiting on a
        // daemon that doesn't answer): say so rather than drop the tap silently.
        val showStillRunning = { power.showAttemptInProgress(this) }
        if (retryWhileLocked) {
            // Not while the first attempt is still running: it may yet fail quickly and release.
            if (power.primaryInFlight.get()) {
                showStillRunning()
                return
            }
            if (!power.retryInFlight.compareAndSet(false, true)) {
                showStillRunning()
                return
            }
            if (power.primaryInFlight.get()) {
                power.retryInFlight.set(false)
                showStillRunning()
                return
            }
        } else {
            // An earlier process's install is still being settled at startup: it may lock the motor until reboot.
            if (com.swonal.kiosk.net.AppUpdateManager.pendingInstallRecoveryRunning()) {
                Toast.makeText(this, "Tonal is still starting up. Try again in a moment.", Toast.LENGTH_LONG).show()
                return
            }
            // One guard with the Stock Tonal toggle and hand-off: whichever starts first refuses
            // the other (see MotorAdmission), before the maintenance lock is asked for.
            when (com.swonal.kiosk.util.MotorAdmission.tryAdmitPowerAction()) {
                null -> Unit
                com.swonal.kiosk.util.MotorAdmission.Refusal.POWER_ATTEMPT_RUNNING -> {
                    showStillRunning()
                    return
                }
                com.swonal.kiosk.util.MotorAdmission.Refusal.OWNERSHIP_CHANGE_RUNNING -> {
                    Toast.makeText(
                        this,
                        com.swonal.kiosk.util.MotorAdmission.powerRefusedForOwnershipChange(action.failureVerb),
                        Toast.LENGTH_LONG
                    ).show()
                    return
                }
                // The startup restore (off the main thread) hasn't finished yet.
                com.swonal.kiosk.util.MotorAdmission.Refusal.POWER_STATE_NOT_RESTORED -> {
                    Toast.makeText(this, com.swonal.kiosk.util.POWER_ACTION_NOT_RESTORED_MESSAGE, Toast.LENGTH_LONG).show()
                    return
                }
            }
            power.primaryInFlight.set(true)
            // The update owns the maintenance lock while it installs; releasing it here would drop
            // that lock. Checked after claiming actionInProgress (the update checks it the other
            // way round), so an update and a power action can never both own the lock.
            if (com.swonal.kiosk.net.AppUpdateManager.isUpdateInProgress.get()) {
                power.primaryInFlight.set(false)
                power.actionInProgress.set(false)
                Toast.makeText(this, "Can't ${action.failureVerb} while an update is installing", Toast.LENGTH_LONG).show()
                return
            }
        }
        val ctx = applicationContext
        val repo = app.repository
        // The generation first: a change saved after it refuses the attempt right before the command.
        val endpointGeneration = com.swonal.kiosk.util.DaemonEndpoint.generation()
        val daemonUrl = app.prefs.localDaemonUrl
        // No expiry while confirming weight is off (that has its own timeout).
        repo.holdEngageBlockForPowerAction()
        // Not lifecycleScope: recreating the activity must not cancel the attempt mid-way.
        power.scope.launch {
            var lockAttempted = false
            // The pending-power record: no dispatch without a saved DISPATCH_POSSIBLE record, a retry
            // included. Once the command may still take the device down, a record write failed, or a
            // rollback couldn't clear the record, nothing is released (record.lockedUntilReboot).
            val record = com.swonal.kiosk.util.PowerActionLockPolicy.AttemptRecord(
                retryWhileLocked = retryWhileLocked,
                // An install's reboot lock shares the record: never written down to PREPARING or
                // cleared by this attempt (checked with the write under DevicePower's record lock).
                // Awaited, off the main thread.
                write = { phase ->
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        power.markLockedUntilReboot(ctx, phase) { com.swonal.kiosk.net.PendingInstall.installRebootLock.get() }
                    }
                },
                clear = {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        power.clearLockedUntilReboot(ctx) { com.swonal.kiosk.net.PendingInstall.installRebootLock.get() }
                    }
                }
            )
            // Acquisitions this attempt abandons (timed out, may still land at the daemon later).
            val lockChannelMark = com.swonal.kiosk.net.AppUpdateManager.maintenanceLockChannel.mark()
            try {
                // On a retry the daemon holds its lock in memory only, so a daemon restart drops it:
                // it is requested again below (it's idempotent); stay locked whatever the answer.
                if (!retryWhileLocked) {
                    // A late startup release, or a finished update's daemon handoff releasing the lock,
                    // must not clear the lock taken below.
                    startupLockReleaseJob?.join()
                    com.swonal.kiosk.net.AppUpdateManager.awaitDaemonHandoffRelease()
                    // Daemon-enforced: disengages and refuses every engage path until released or
                    // reboot. Attempted counts too: the daemon may have applied it even if the
                    // response was lost.
                    lockAttempted = true
                }
                // An answered lock request confirms off as usual. No answer at all, while Swonal owns
                // the motor (checked live, as root): Restart asks for a second tap, then goes ahead
                // without confirming off once the daemon has stayed silent for longer than a
                // supervised restart (refused while the weight reads on); Shut Down stays refused.
                var weightOnShown = false
                // Any frame reading the weight on from here, from either telemetry source, counts
                // even if it is off again by the next reading, where the daemon never answered (so
                // it disengaged nothing that could explain a weight-on frame). On the confirm-off
                // path frames count from the point the weight was confirmed off.
                val weightOnMark = repo.weightOnMark()
                val lockOutcome = com.swonal.kiosk.util.PowerActionLockPolicy.resolveLock(
                    action = action,
                    // On a retry while locked the keeper is running: it stops first, so every lock
                    // reply during the attempt is the attempt's own (an error refuses). The
                    // attempt's own requests ask for the lock meanwhile; the keeper restarts below.
                    stopKeeper = { power.stopLockKeeper() },
                    requestLock = { com.swonal.kiosk.net.AppUpdateManager.requestDaemonMaintenanceLock(daemonUrl, locked = true) },
                    swonalOwnsMotor = { power.swonalOwnsMotorNow(daemonUrl) },
                    weightReportedOn = { repo.isWeightCurrentlyEngaged() || repo.weightOnFrameSince(weightOnMark) },
                    ownershipUncertain = { com.swonal.kiosk.util.StockTonalControl.ownershipUncertainty.isUncertain() },
                    confirmation = power.restartConfirmation,
                    nowMs = { android.os.SystemClock.elapsedRealtime() },
                    // The engage block (and any lock the daemon did apply) stays held meanwhile.
                    onAskToConfirmRestart = {
                        Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.RESTART_UNANSWERED_MESSAGE, Toast.LENGTH_LONG).show()
                    },
                    onRestartConfirmed = {
                        Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.RESTART_CONFIRMED_MESSAGE, Toast.LENGTH_LONG).show()
                    },
                    // At once: a hung daemon can hold the requests still out for seconds.
                    onWeightReadOnAfterTap = {
                        weightOnShown = true
                        Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.RESTART_WEIGHT_ON_MESSAGE, Toast.LENGTH_LONG).show()
                    }
                )
                val confirmOff = when (lockOutcome) {
                    com.swonal.kiosk.util.PowerActionLockPolicy.Outcome.CONFIRM_OFF -> true
                    com.swonal.kiosk.util.PowerActionLockPolicy.Outcome.RESTART_WITHOUT_CONFIRMATION -> false
                    com.swonal.kiosk.util.PowerActionLockPolicy.Outcome.REFUSE -> {
                        showPowerActionNotConfirmedOff(ctx, action, com.swonal.kiosk.util.WeightOffConfirmation.Result.NO_RESPONSE)
                        return@launch
                    }
                    com.swonal.kiosk.util.PowerActionLockPolicy.Outcome.REFUSE_SHUT_DOWN_UNANSWERED -> {
                        Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.SHUT_DOWN_UNANSWERED_MESSAGE, Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    com.swonal.kiosk.util.PowerActionLockPolicy.Outcome.REFUSE_OWNERSHIP_UNCERTAIN -> {
                        Toast.makeText(ctx, com.swonal.kiosk.util.StockTonalControl.OWNERSHIP_UNCERTAIN_MESSAGE, Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    com.swonal.kiosk.util.PowerActionLockPolicy.Outcome.REFUSE_RESTART_WEIGHT_ON -> {
                        if (!weightOnShown) {
                            Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.RESTART_WEIGHT_ON_MESSAGE, Toast.LENGTH_LONG).show()
                        }
                        return@launch
                    }
                    com.swonal.kiosk.util.PowerActionLockPolicy.Outcome.RESTART_NOT_CONFIRMED -> {
                        Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.RESTART_NOT_CONFIRMED_MESSAGE, Toast.LENGTH_LONG).show()
                        return@launch
                    }
                }
                var startedMs = 0L
                var res: com.swonal.kiosk.util.RootShell.CommandResult? = null
                val untilCommand = com.swonal.kiosk.util.PowerActionLockPolicy.untilCommand(
                    startWithConfirmOff = confirmOff,
                    // The attempt owns the lock channel from here: the keeper stops, open lock
                    // connections close, and only this attempt's own requests go out.
                    stopKeeper = { power.stopLockKeeper() },
                    takeChannel = { com.swonal.kiosk.net.AppUpdateManager.takeMaintenanceLockChannel() },
                    requestLock = { owner -> owner.request(daemonUrl, locked = true) },
                    // With the telemetry mark at the reading that confirmed it: the veto starts there.
                    confirmOff = { repo.disableWeightAndConfirmOffMarked() },
                    // The separate server app can reach the daemon directly: read it again each time.
                    weightEngagedNow = { repo.isWeightCurrentlyEngaged() },
                    weightOnFrameSince = { mark -> repo.weightOnFrameSince(mark) },
                    attemptWeightMark = weightOnMark,
                    ownershipUncertain = { com.swonal.kiosk.util.StockTonalControl.ownershipUncertainty.isUncertain() },
                    // Diagnostics saved another daemon URL since the tap: every check above used the old one.
                    endpointChanged = { com.swonal.kiosk.util.DaemonEndpoint.generation() != endpointGeneration },
                    // From here the command may take the device down even if we stop waiting for it
                    // (a timed-out su client doesn't stop it: Magisk runs it in a shell of its own).
                    // Record that first.
                    prepare = { record.prepare() },
                    // Immediately before the command: from here it may be running, so a later kiosk
                    // process in this boot must keep the motor locked. Not saved: refused, on every path.
                    recordDispatch = { record.recordDispatch() },
                    // Nothing was sent: the lock is released below only once the record is gone from
                    // the disk, and never after a failed record write or on a retry.
                    undo = { record.undo() },
                    dispatch = {
                        record.dispatched()
                        // While the command runs, the attempt re-asserts the lock through its own
                        // ownership of the lock channel (untilCommand); the keeper restarts once it
                        // lets go (finally, below).
                        // Taps meanwhile must not queue "still running" toasts ahead of this one.
                        power.cancelAttemptInProgressToast()
                        Toast.makeText(ctx, action.progressMessage, Toast.LENGTH_LONG).show()
                        startedMs = android.os.SystemClock.elapsedRealtime()
                        res = power.perform(action)
                    }
                )
                when (untilCommand) {
                    com.swonal.kiosk.util.PowerActionLockPolicy.UntilCommand.Dispatched -> Unit
                    is com.swonal.kiosk.util.PowerActionLockPolicy.UntilCommand.NotConfirmedOff -> {
                        showPowerActionNotConfirmedOff(ctx, action, untilCommand.result)
                        return@launch
                    }
                    is com.swonal.kiosk.util.PowerActionLockPolicy.UntilCommand.Refused -> {
                        when (untilCommand.reason) {
                            com.swonal.kiosk.util.PowerActionLockPolicy.BeforeCommand.REFUSE_OWNERSHIP_UNCERTAIN ->
                                Toast.makeText(ctx, com.swonal.kiosk.util.StockTonalControl.OWNERSHIP_UNCERTAIN_MESSAGE, Toast.LENGTH_LONG).show()
                            // Nothing was sent; the lock is held until reboot (failing storage).
                            com.swonal.kiosk.util.PowerActionLockPolicy.BeforeCommand.REFUSE_RECORD_NOT_SAVED ->
                                Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.recordNotSavedMessage(action), Toast.LENGTH_LONG).show()
                            com.swonal.kiosk.util.PowerActionLockPolicy.BeforeCommand.REFUSE_LOCK_NOT_CONFIRMED ->
                                Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.lockNotConfirmedMessage(action), Toast.LENGTH_LONG).show()
                            com.swonal.kiosk.util.PowerActionLockPolicy.BeforeCommand.REFUSE_ENDPOINT_CHANGED ->
                                Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.endpointChangedMessage(action), Toast.LENGTH_LONG).show()
                            com.swonal.kiosk.util.PowerActionLockPolicy.BeforeCommand.REFUSE_WEIGHT_ON ->
                                if (untilCommand.confirmedOff) {
                                    showPowerActionNotConfirmedOff(ctx, action, com.swonal.kiosk.util.WeightOffConfirmation.Result.STILL_ENGAGED)
                                } else {
                                    Toast.makeText(ctx, com.swonal.kiosk.util.PowerActionLockPolicy.RESTART_WEIGHT_ON_MESSAGE, Toast.LENGTH_LONG).show()
                                }
                            else -> showPowerActionNotConfirmedOff(ctx, action, com.swonal.kiosk.util.WeightOffConfirmation.Result.NO_RESPONSE)
                        }
                        return@launch
                    }
                }

                // Only a real non-zero exit (or su not starting at all) proves nothing is pending; if
                // the outcome couldn't be read, the command may still be running.
                val result = res
                val quickFailure = result != null && !result.isSuccess &&
                    result.exitCode != com.swonal.kiosk.util.RootShell.OUTCOME_UNKNOWN &&
                    android.os.SystemClock.elapsedRealtime() - startedMs < power.QUICK_FAILURE_MS
                // Not an install's reboot lock, also one set while this attempt waited or ran: it shares the marker and keeper.
                if (quickFailure && com.swonal.kiosk.net.PendingInstall.powerActionMayClearRebootLock(
                        retryWhileLocked, com.swonal.kiosk.net.PendingInstall.installRebootLock.get()
                    )
                ) {
                    // su refused or the command was rejected outright: nothing is pending. Stop the
                    // lock keeper (and wait for its in-flight request) before releasing below, once
                    // the record is gone from the disk; otherwise keep holding until reboot.
                    power.stopLockKeeper()
                    val reason = result!!.stderr.ifBlank { "root access denied" }
                    if (record.rollBack()) {
                        Toast.makeText(ctx, "Couldn't ${action.failureVerb}: $reason", Toast.LENGTH_LONG).show()
                    }
                } else {
                    // Timed out, failed late, returned while still up, or a retry (an earlier command
                    // may still be pending): keep the motor locked until a reboot.
                    Toast.makeText(
                        ctx,
                        // Recover-first while an update's manual daemon restore is pending.
                        "Tonal didn't ${action.failureVerb}. " + com.swonal.kiosk.net.AppUpdateManager.lockedUntilRebootMessage(),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                if (retryWhileLocked) power.retryInFlight.set(false) else power.primaryInFlight.set(false)
                if (record.recordNotCleared) {
                    android.util.Log.e("SwonalPower", "Couldn't clear the pending-power record after a rollback; holding the motor lock until reboot")
                    Toast.makeText(ctx, power.RECORD_NOT_CLEARED_MESSAGE, Toast.LENGTH_LONG).show()
                }
                when (
                    com.swonal.kiosk.net.PendingInstall.powerActionCleanup(
                        ownRebootLock = record.lockedUntilReboot,
                        installRebootLock = com.swonal.kiosk.net.PendingInstall.installRebootLock.get(),
                        handoffInProgress = com.swonal.kiosk.net.AppUpdateManager.daemonHandoffInProgress.get(),
                        leftToPowerAction = com.swonal.kiosk.net.AppUpdateManager.handoffLeftCleanupToPowerAction()
                    )
                ) {
                    // Keep the daemon lock (the keeper re-asserts it; it was stopped while the attempt
                    // owned the lock channel), the engage block and actionInProgress until reboot.
                    com.swonal.kiosk.net.PendingInstall.PowerCleanup.HOLD_UNTIL_REBOOT -> {
                        power.keepLockedUntilReboot(daemonUrl)
                        repo.holdEngageBlockForPowerAction()
                        return@launch
                    }
                    // A finished update's daemon handoff that didn't leave the lock to this attempt
                    // releases it and the engage block once the new daemon runs (or keeps them until reboot).
                    com.swonal.kiosk.net.PendingInstall.PowerCleanup.LEAVE_TO_HANDOFF -> {
                        power.actionInProgress.set(false)
                        return@launch
                    }
                    // Including when the handoff left the lock to this attempt: it releases them below.
                    com.swonal.kiosk.net.PendingInstall.PowerCleanup.RELEASE -> Unit
                }
                // Aborted before the command, or the command failed quickly: engaging is allowed again.
                val channel = com.swonal.kiosk.net.AppUpdateManager.maintenanceLockChannel
                val released = if (lockAttempted) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        releaseDaemonLockAfterPowerAction(daemonUrl)
                    }
                } else {
                    true
                }
                // Warn after any attempt: the daemon may have applied the lock even if its response
                // was lost, or may still apply an acquisition this attempt abandoned, even after the
                // release (it can't retire a stale one until the D1 follow-up). Also warn, release
                // attempted or not, while any abandoned acquisition is newer than the last release
                // the daemon acknowledged: it can still land now that the lifter may lift again.
                val abandonedHere = lockAttempted && channel.acquisitionAbandonedSince(lockChannelMark)
                if (!released || abandonedHere || channel.abandonedAcquisitionUnreleased()) {
                    Toast.makeText(
                        ctx,
                        "Couldn't confirm the motor lock was released, so weight may not engage until Tonal restarts.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                repo.clearPowerActionEngageBlock()
                power.actionInProgress.set(false)
            }
        }
    }

    /** Releases the daemon maintenance lock, retrying briefly; true once the daemon confirms. */
    private suspend fun releaseDaemonLockAfterPowerAction(daemonUrl: String): Boolean {
        repeat(3) { attempt ->
            if (com.swonal.kiosk.net.AppUpdateManager.setDaemonMaintenanceLock(daemonUrl, locked = false)) return true
            if (attempt < 2) kotlinx.coroutines.delay(250L)
        }
        return false
    }

    private fun showPowerActionNotConfirmedOff(
        ctx: Context,
        action: com.swonal.kiosk.util.DevicePower.Action,
        result: com.swonal.kiosk.util.WeightOffConfirmation.Result
    ) {
        val message = if (result == com.swonal.kiosk.util.WeightOffConfirmation.Result.STILL_ENGAGED) {
            "Tonal still reports weight engaged, so it won't ${action.failureVerb}. Press WEIGHT OFF and try again."
        } else {
            "Couldn't confirm weight is off (the motor isn't reporting), so Tonal won't ${action.failureVerb}. " +
                "Press WEIGHT OFF, check the motor connection, and try again."
        }
        Toast.makeText(ctx, message, Toast.LENGTH_LONG).show()
    }

    /**
     * Closes the "No reps counted" dialog of prompt [promptId] ([KioskEffect.DismissRepPrompt]), if it
     * is open; never call it inside a fragment transaction.
     */
    private fun dismissRepPromptDialog(promptId: String) {
        if (isDestroyed) return
        val fm = supportFragmentManager
        if (!fm.isStateSaved && !fm.isDestroyed) fm.executePendingTransactions()
        val open = fm.fragments.filterIsInstance<RepCountDialog>().filter { it.promptId == promptId }
        if (open.isEmpty()) return
        open.forEach { it.dismissAllowingStateLoss() }
        // Only when it dismissed one: a dialog that closed itself first already told the lifter.
        showRepPromptClosedNotice(this)
    }

    private fun renderHeartRatePill(
        live: com.swonal.kiosk.heartrate.HeartRateLiveSnapshot?,
        ble: com.swonal.kiosk.heartrate.HeartRateStatus
    ) {
        val p = currentPalette ?: return
        val d = resources.displayMetrics.density
        val text: String
        val accentHex: String?
        if (live != null) {
            text = "♥ ${live.bpm} BPM  ·  Z${live.zone} ${live.zoneName}"
            accentHex = com.swonal.kiosk.heartrate.HeartRateZones.zoneColorHex(live.zone)
        } else {
            accentHex = null
            text = when (ble.connection) {
                com.swonal.kiosk.heartrate.HeartRateConnection.SCANNING -> "♥ Scanning for wearable…"
                com.swonal.kiosk.heartrate.HeartRateConnection.CONNECTING -> "♥ Connecting to ${ble.sensorName ?: "wearable"}…"
                com.swonal.kiosk.heartrate.HeartRateConnection.BONDING -> "♥ Confirm pairing on ${ble.sensorName ?: "watch"}…"
                com.swonal.kiosk.heartrate.HeartRateConnection.STREAMING -> "♥ ${ble.sensorName ?: "Wearable"} · Waiting for BPM"
                com.swonal.kiosk.heartrate.HeartRateConnection.IDLE -> "♥ Heart Rate · Connect Wearable"
            }
        }
        if (binding.btnHeartRatePill.text?.toString() != text) {
            binding.btnHeartRatePill.text = text
        }
        // The corners too: a held style can change them with the colors unchanged.
        val tagKey = "${accentHex ?: "idle"}_${p.bgElevated}_${p.textPrimary}_${p.corners}"
        if (binding.btnHeartRatePill.tag != tagKey) {
            binding.btnHeartRatePill.tag = tagKey
            if (accentHex != null) {
                val zoneColor = android.graphics.Color.parseColor(accentHex)
                val bg = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = p.cornerRadiusPx(12f, d)
                    setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(zoneColor, 36))
                    setStroke((1.5f * d).toInt().coerceAtLeast(1), zoneColor)
                }
                binding.btnHeartRatePill.background = bg
                binding.btnHeartRatePill.setTextColor(p.textPrimary)
            } else {
                binding.btnHeartRatePill.background = p.elevatedPillDrawable(d, 12f, interactive = true)
                binding.btnHeartRatePill.setTextColor(p.textMuted)
            }
        }
    }

    fun openSpotifyPairDialog(userId: String? = null) {
        if (app.repository.isWeightCurrentlyEngaged()) {
            Toast.makeText(this, "Turn weight OFF before pairing Spotify", Toast.LENGTH_SHORT).show()
            return
        }
        showDialogOnce(SpotifyPairDialog.TAG) { SpotifyPairDialog.newInstance(userId) }
    }

    internal fun openHomeLibrary(args: android.os.Bundle) {
        showDialogOnce("library") { WorkoutLibraryDialog().apply { arguments = args } }
    }

    internal fun openHomeTool(id: Int) {
        val ui = app.repository.uiStateFlow.value
        if (ui.authChecking || ui.authRequired || ui.safetyEvent != null || app.repository.isWeightCurrentlyEngaged()) return
        when (id) {
            R.id.btnCalendar -> binding.btnCalendar.performClick()
            R.id.btnCompanionQr -> binding.btnCompanionQr.performClick()
            R.id.btnSwocial -> binding.btnSwocial.performClick()
            R.id.btnHistory -> binding.btnHistory.performClick()
            R.id.btnHardwareStatus -> binding.btnHardwareStatus.performClick()
        }
    }

    internal fun openHomeSettings() {
        showDialogOnce("app_settings") { com.swonal.kiosk.ui.dialogs.AppSettingsDialog() }
    }

    internal fun openHomeWorkIn() {
        startWorkIn(binding.btnHome)
    }

    private fun startWorkIn(anchor: View) {
        val repo = app.repository
        val ui = repo.uiStateFlow.value
        if (ui.sessionState.partnerModeEnabled) {
            repo.setPartnerMode(false)
        } else if (ui.users.size > 2) {
            val activeId = ui.activeUser?.id ?: return
            showProfileMenu(anchor, ui.users.filter { it.id != activeId }, null) { partner ->
                repo.setPartnerMode(true, partner.id, activeId)
            }
        } else {
            repo.setPartnerMode(true)
        }
    }

    private fun showDialogOnce(tag: String, factory: () -> androidx.fragment.app.DialogFragment) {
        if (supportFragmentManager.isStateSaved) return
        if (supportFragmentManager.findFragmentByTag(tag) != null) return
        factory().show(supportFragmentManager, tag)
    }

    private companion object {
        private const val ARM_GUIDE_RECHECK_MS = 250L
        const val SUMMARY_TAG = "summary"
        /** Smallest touch area for a control on the wall screen (AGENTS.md: >= 48dp). */
        const val MIN_TOUCH_TARGET_DP = 48f
        const val STATE_PENDING_SUMMARY = "pr13.pendingSummary"
        const val STATE_SHOWN_SUMMARY = "pr13.shownSummary"
        const val COMPLETE_SET_LABEL = "Complete & Log Set"
        /** How often the Auto-Complete countdown label/drain is redrawn while it shows. */
        const val AUTO_COMPLETE_REFRESH_MS = 100L
    }
}

/** What the one-time Smart Bar note depends on (MainActivity's 0b collector). */
private data class BarNoticeKey(
    val userId: String?,
    val exerciseId: String?,
    val bar: Boolean,
    val locked: Boolean,
    val unit: String
)
