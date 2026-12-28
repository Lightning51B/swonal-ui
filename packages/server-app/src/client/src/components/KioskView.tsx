import { WorkoutProgress } from './WorkoutProgress';
import { ArmGuidePair } from './ArmGuide';
import { ConsoleLoading } from './ConsoleLoading';
import { useConsoleLoading } from './consoleMotion';
import { ExerciseLibrary } from './ExerciseLibrary';
import { ConsoleBack } from './ConsoleBack';
import './workout.css';
import './consoleMotion.css';
import { UpcomingMovement, MovementPage, WorkoutPreview, SessionPage, RecoveryPage, needsSetup, restDestination, type Selection } from './ConsoleTraining';
import { MAX_LOGGED_REPS } from '../utils/setReps';
import { balanceAngle } from '../utils/balanceAngle';
import { FreeLiftBack, ProfilePage, TrainingHome, trainingInProgress } from './TrainingHome';
import { isTimedOnly } from '../utils/setPlan';
import { closeLoadedLibrary } from '../utils/workoutStart';
import { ProgramInterval } from './ProgramInterval';
import { WorkInControl } from './WorkInControl';
import { ProfileSwitcher } from './ProfileSwitcher';
import React, { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import QRCode from 'qrcode';
import { KioskCableBar } from './KioskCableBar';

const DIAL_TICKS = Array.from({ length: 60 }, (_, idx) => {
  const angle = (idx * 6 * Math.PI) / 180;
  const isMajor = idx % 5 === 0;
  const rOuter = 250;
  const rInner = isMajor ? 238 : 243;
  return {
    idx,
    isMajor,
    x1: 310 + rInner * Math.cos(angle),
    y1: 310 + rInner * Math.sin(angle),
    x2: 310 + rOuter * Math.cos(angle),
    y2: 310 + rOuter * Math.sin(angle),
  };
});

const DialTickRing: React.FC<{ enabled: boolean }> = React.memo(({ enabled }) => (
  <g aria-hidden="true">
    {DIAL_TICKS.map((t) => (
      <line
        key={t.idx}
        x1={t.x1}
        y1={t.y1}
        x2={t.x2}
        y2={t.y2}
        stroke={enabled ? 'var(--accent-primary)' : 'var(--text-muted)'}
        strokeOpacity={t.isMajor ? (enabled ? 0.55 : 0.32) : 0.16}
        strokeWidth={t.isMajor ? 2 : 1}
        strokeLinecap="round"
      />
    ))}
  </g>
));
import {
  Activity,
  Dumbbell,
  Pencil,
  AlertTriangle,
  Archive,
  ArchiveRestore,
  Bot,
  Check,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Copy,
  Database,
  Download,
  FastForward,
  Gauge,
  Info,
  Key,
  ListMusic,
  Mic,
  MicOff,
  Moon,
  Music,
  Palette,
  Pause,
  Play,
  Plus,
  QrCode,
  Radio,
  RefreshCw,
  Rewind,
  Scale,
  Send,
  House,
  Settings,
  SkipForward,
  Sliders,
  Sparkles,
  Sun,
  TrendingUp,
  Trophy,
  Users,
  Video,
  Volume2,
  VolumeX,
  Wrench,
  X,
  Zap,
} from 'lucide-react';
import { useSwonalState } from '../hooks/useSwonalState';
import { PostWorkoutSummaryModal } from './PostWorkoutSummaryModal';
import { RepCountDialog } from './RepCountDialog';
import { MusicPickerDialog } from './MusicPickerDialog';
import { TrainingPrograms, useWorkoutSelection } from './TrainingPrograms';
import { RoutineListControls, useRoutineSort } from './RoutineListControls';
import { archiveRoutine, isArchived, visibleRoutines } from '../utils/routineList';
import { nextKeypadDraft } from '../utils/keypadDraft';
import {
  AiCoachPublicConfig,
  CoachSuggestedAction,
  EXPERIMENTAL_DYNAMIC_MODES,
  HomeAssistantBusStatus,
  modeSupportsModifier,
} from '../types';
import { soundEngine } from '../utils/soundEngine';
import { sidesOf, sidesRepsSuffix, sidesTag } from '../utils/sidesLabel';
import { armsMatchExercise, formatArmTarget } from '../utils/armPositions';
import { ATTACHMENT_BUTTONS, accessoryLabel } from '../utils/accessoryLabels';
import { assistPart, weightPart, label as modeLabel } from '../utils/modeCombos';
import { pillModePick, isAssistMode, isPillLit, liveModeLabel, MODE_PILLS } from '../utils/modePicks';
import {
  dialUnitLabel,
  formatDisplayWeight,
  getContrastTextColor,
  liveModifierPctStep,
  MIN_WEIGHT_LB,
  motorTopLb,
  quickWeightFits,
  quickWeights,
} from '../utils/units';
import {
  isBarExerciseId,
  isBarMove,
  barPerArmLimits,
  barRangeLabel,
  perArmFromShown,
  shownLimits,
  shownWeight,
  stepPerArm,
  totalSuffix,
  unitLabel,
} from '../utils/barWeight';
import {
  executeCoachSuggestedAction,
  matchClientVoiceCommand,
  speakCoachAudio,
  VOICE_BAR_CHANGED_REPLY,
  voiceReplySentNothing,
} from '../utils/voiceCommands';

const ACCENT_SWATCHES = [
  { name: 'Electric Cyan', hex: '#00F0FF' },
  { name: 'Hyper Pink', hex: '#FF007A' },
  { name: 'Volt Lime', hex: '#CCFF00' },
  { name: 'Blaze Orange', hex: '#FF5500' },
  { name: 'Ultra Violet', hex: '#8B5CF6' },
  { name: 'Emerald Green', hex: '#10B981' },
  { name: 'Crimson Red', hex: '#EF4444' },
  { name: 'Dark Blue', hex: '#1D4ED8' },
];

type SwonalHookReturn = ReturnType<typeof useSwonalState>;

export const KioskView: React.FC<{ swonal: SwonalHookReturn }> = ({ swonal }) => {
  const {
    users,
    activeUser,
    activeUnit,
    activeProviderId,
    exercises,
    templates,
    sessionState,
    telemetry,
    daemonConnected,
    wsConnected,
    experimentalModesEnabled,
    safetyEvent,
    clearSafetyEvent,
    lastPrBanner,
    soundMuted,
    toggleSoundMuted,
    showDemoPip,
    setShowDemoPip,
    activeExercise,
    missingExerciseId,
    activeAccessory,
    activeExercisePr,
    overloadSuggestion,
    vbtMetrics,
    symmetryMetrics,
    sessions,
    activeTemplateName,
    routineSteps,
    currentStep,
    currentStepIdx,
    restSecondsRemaining,
    musicProviders,
    musicConfigured,
    musicState,
    musicError,
    clearMusicError,
    webPlayerEnabled,
    setWebPlayerEnabled,
    webPlayerReady,
    playlists,
    favoritePlaylistIds,
    devices,
    sendWs,
    subscribeLiveTelemetry,
    setWeight,
    setTargetWeight,
    toggleWeight,
    setWeightEnabled,
    setWeightMode,

    assistAdds,
    applyDaemonHealth,
    machineMaxLb,
    machineModel,
    setAccessory,
    alignMockArmsToExercise,
    switchUser,
    updateUserPreferences,
    createUser,
    togglePartnerMode,
    selectFreeExercise,
    selectExercise,
    startWorkoutTemplate,
    stepRoutine,
    completeSet,
    repConfirm,
    confirmRepCount,
    cancelRepConfirm,
    setRepCount,
    resetReps,
    lastCompletedWorkoutSummary,
    dismissWorkoutSummary,
    skipRestTimer,
    skipRest,
    extendRestTimer, pausedRest, toggleRestPause,
    toggleMusicPlay,
    nextTrack,
    previousTrack,
    setMusicVolume,
    playPlaylist,
    fetchPlaylistTracks,
    transferMusicDevice,
    toggleFavoritePlaylist,
    refreshMusicNow,
    refreshBootstrap,
  } = swonal;

  // Native <dialog> refs
  const qrDialogRef = useRef<HTMLDialogElement>(null);
  const friendsDialogRef = useRef<HTMLDialogElement>(null);
  const libraryDialogRef = useRef<HTMLDialogElement>(null);
  const profileDialogRef = useRef<HTMLDialogElement>(null);
  const mockDialogRef = useRef<HTMLDialogElement>(null);
  const musicDialogRef = useRef<HTMLDialogElement>(null);
  const aiDialogRef = useRef<HTMLDialogElement>(null);
  const diagnosticsDialogRef = useRef<HTMLDialogElement>(null);
  const weightDialogRef = useRef<HTMLDialogElement>(null);
  const [weightInputDraft, setWeightInputDraft] = useState<string>('');
  const [weightReplaceNext, setWeightReplaceNext] = useState(true);
  // Smart Bar move (accessory BAR, both sides together): weights show and are typed as the bar total, sent per arm.
  const activeBar = isBarMove(activeExercise);
  // Whether the keypad was opened on a bar move: what is typed is read that way, or not sent (keypadMoveUnchanged).
  const [weightKeypadBar, setWeightKeypadBar] = useState(false);
  const [weightKeypadNotice, setWeightKeypadNotice] = useState<string | null>(null);

  // Friends & Nostr P2P Modal State
  const [friendsKioskTab, setFriendsKioskTab] = useState<'mycode' | 'feed' | 'add'>('mycode');
  const [kioskFriendIdentity, setKioskFriendIdentity] = useState<{
    npub: string;
    pubkeyHex: string;
    shareWorkouts: boolean;
    relays: string[];
  } | null>(null);
  const [kioskFriendQrDataUrl, setKioskFriendQrDataUrl] = useState<string>('');
  const [kioskCopiedNpub, setKioskCopiedNpub] = useState(false);
  const [kioskFriendsList, setKioskFriendsList] = useState<
    Array<{ id: string; friendNpub: string; friendPubkey: string; nickname?: string | null; createdAt: string }>
  >([]);
  const [kioskFriendsFeed, setKioskFriendsFeed] = useState<any[]>([]);
  const [kioskFriendsLoading, setKioskFriendsLoading] = useState(false);
  const [kioskFriendsSyncing, setKioskFriendsSyncing] = useState(false);
  const [kioskAddFriendCode, setKioskAddFriendCode] = useState('');
  const [kioskAddFriendNick, setKioskAddFriendNick] = useState('');
  const [kioskAddFriendMsg, setKioskAddFriendMsg] = useState<{ ok: boolean; text: string } | null>(null);

  const [qrDataUrl, setQrDataUrl] = useState<string>('');
  const [homeOwner, setHomeOwner] = useState<string>();
  const [page, setPage] = useState<'profiles' | 'switch' | 'home' | 'library' | 'session' | 'exit' | 'rest' | 'movement'>('library');
  const [selection, setSelection] = useState<Selection>();
  const [fromLift,setFromLift] = useState(false);
  const [setupId, setSetupId] = useState<string>();
  const setupExercise = setupId && exercises.find(ex => ex.id === setupId);
  const enteredOwner = useRef<string | undefined>(undefined);
  const inTraining = trainingInProgress(swonal);
  const [initialProgram,setInitialProgram] = useState<string>();
  const [programEntry, setProgramEntry] = useState<'workouts' | 'calendar'>();
  const initialWorkouts = programEntry === 'workouts';
  useLayoutEffect(() => {
    if (homeOwner && (homeOwner !== activeUser?.id || safetyEvent)) libraryDialogRef.current?.close();
  }, [homeOwner, activeUser?.id, safetyEvent]);
  const [libraryTab, setLibraryTab] = useState<'routines' | 'exercises' | 'programs'>('routines');
  const beginSelection = useWorkoutSelection(activeUser?.id, libraryTab);
  const [libraryOpen, setLibraryOpen] = useState(false);
  useConsoleLoading(libraryDialogRef, libraryOpen && !selection && !setupExercise &&
    !safetyEvent && !telemetry.weight_enabled && (page === 'home' || page === 'library') ? page : undefined);
  const libraryEngaged = useRef(telemetry.weight_enabled);
  // Home and its utility dialogs are siblings in the browser top layer.
  // Close children before Home, including on a live frame between React renders.
  const dismissUtilities = useCallback(() => {
    setPanel(null);
    setShowQuickSettings(false);
    closeLoadedLibrary(weightDialogRef.current, true);
    closeLoadedLibrary(profileDialogRef.current, true);
    closeLoadedLibrary(friendsDialogRef.current, true);
    closeLoadedLibrary(mockDialogRef.current, true);
    closeLoadedLibrary(musicDialogRef.current, true);
    closeLoadedLibrary(qrDialogRef.current, true);
    closeLoadedLibrary(libraryDialogRef.current, true);
  }, []);
  useLayoutEffect(() => {
    libraryEngaged.current = telemetry.weight_enabled;
  }, [telemetry.weight_enabled]);
  useLayoutEffect(() => subscribeLiveTelemetry(frame => {
    libraryEngaged.current = frame.weight_enabled;
    if (frame.weight_enabled) dismissUtilities();
  }), [subscribeLiveTelemetry, dismissUtilities]);
  useLayoutEffect(() => {
    if (libraryEngaged.current || telemetry.weight_enabled || safetyEvent) dismissUtilities();
    else if (swonal.motorNotice) closeLoadedLibrary(musicDialogRef.current, true);
  }, [telemetry.weight_enabled, safetyEvent, swonal.motorNotice, libraryOpen, dismissUtilities]);
  const openLibrary = useCallback((tab: typeof libraryTab, home = false) => {
    if (libraryEngaged.current || telemetry.weight_enabled) return;
    setPanel(null);
    setHomeOwner(home ? activeUser?.id : undefined);
    setPage(home ? 'home' : 'library');
    setFromLift(!home);
    setSelection(undefined);
    setSetupId(undefined);
    setInitialProgram(undefined);
    setProgramEntry(undefined);
    setLibraryTab(tab);
    setLibraryOpen(true);
    libraryDialogRef.current?.showModal();
  }, [activeUser?.id, telemetry.weight_enabled]);
  useLayoutEffect(() => {
    const owner = activeUser?.id;
    if (!owner || enteredOwner.current === owner || libraryOpen || lastCompletedWorkoutSummary) return;
    const first = !enteredOwner.current;
    enteredOwner.current = owner;
    if (safetyEvent || libraryEngaged.current || telemetry.weight_enabled || (!first && inTraining)) return;
    openLibrary('routines', true);
    if (first && !inTraining) setPage('profiles');
  }, [activeUser?.id, libraryOpen, inTraining, lastCompletedWorkoutSummary, safetyEvent, telemetry.weight_enabled, openLibrary]);
  useLayoutEffect(() => {
    if (homeOwner && inTraining) {
      setSelection(undefined);
      setSetupId(undefined);
      setPage('home');
    }
  }, [homeOwner, inTraining]);
  const returnFromPage = useCallback((dialog: HTMLDialogElement) => {
    // Follow the visible header, including nested profile and setup pages.
    const back = dialog.querySelector<HTMLButtonElement>(
      ':scope > .console-page > header button.console-back, :scope > div:not([hidden]) > .console-page > header button.console-back, .console-library:not([hidden]) [data-program-back], .console-library:not([hidden]) [data-group-back]'
    );
    if (back) back.click();
    else if (page === 'profiles' || page === 'switch') return true;
    else if (page === 'home' && !inTraining) setPage('profiles');
    else if (page === 'library' && !fromLift) setPage('home');
    else return false;
    return true;
  }, [page,inTraining,fromLift]);
  useEffect(()=>{
    if (!libraryOpen) return;
    // Changing pages can detach the focused button. Escape then targets the document.
    function escape(event: KeyboardEvent) {
      const dialog = libraryDialogRef.current;
      if (event.key !== 'Escape' || event.defaultPrevented || !dialog?.open ||
          document.querySelector('dialog[open]:not(.console-window)')) return;
      if (returnFromPage(dialog)) event.preventDefault();
    }
    window.addEventListener('keydown',escape);
    return ()=>window.removeEventListener('keydown',escape);
  },[libraryOpen,returnFromPage]);
  const openSession = (finish = false) => {
    if (libraryEngaged.current || telemetry.weight_enabled || safetyEvent) return;
    openLibrary('routines');
    setPage(finish ? 'exit' : 'session');
  };
  const showPreview = (workout: Selection['workout'], plan?: Selection['plan'], extra?: string) => {
    if (!libraryDialogRef.current?.open || libraryEngaged.current || telemetry.weight_enabled || safetyEvent) return;
    setSelection({workout,plan,extra});
    libraryDialogRef.current.scrollTo(0,0);
  };
  useLayoutEffect(()=>{
    if (lastCompletedWorkoutSummary || safetyEvent) libraryDialogRef.current?.close();
  },[lastCompletedWorkoutSummary,safetyEvent]);
  const [routineUserFilter, setRoutineUserFilter] = useState<string>('ACTIVE');
  const [routineSort, setRoutineSort] = useRoutineSort();
  const [showArchivedRoutines, setShowArchivedRoutines] = useState(false);
  const [routineArchiveError, setRoutineArchiveError] = useState<string | null>(null);

  const [newProfileName, setNewProfileName] = useState('');
  const [newProfileAccent, setNewProfileAccent] = useState('#CCFF00');
  const [mockStatusMsg, setMockStatusMsg] = useState<string | null>(null);
  const [isMockMode, setIsMockMode] = useState(false);
  const [showQuickSettings, setShowQuickSettings] = useState(false);
  const quickSettingsRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!showQuickSettings) return;
    const handlePointerDown = (e: PointerEvent) => {
      if (quickSettingsRef.current && !quickSettingsRef.current.contains(e.target as Node)) {
        setShowQuickSettings(false);
      }
    };
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setShowQuickSettings(false);
    };
    document.addEventListener('pointerdown', handlePointerDown);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [showQuickSettings]);
  const [telemetryDisplayMode, setTelemetryDisplayMode] = useState<'auto' | 'always' | 'off'>(() => {
    if (typeof window === 'undefined') return 'auto';
    const saved = window.localStorage.getItem('swonal_telemetry_display');
    return saved === 'always' || saved === 'off' ? saved : 'auto';
  });
  const [showArmInfo, setShowArmInfo] = useState(false);
  const [draftMode, setDraftMode] = useState({mode: telemetry.profile_mode, modifierPct: telemetry.modifier_pct});
  const [draftWeight, setDraftWeight] = useState(telemetry.target_weight_lb);
  const [showMetrics, setShowMetrics] = useState(false);
  const diagram = /\.svg(?:[?#]|$)/i.test(activeExercise?.mediaUrl ?? '');
  const [largeDial, setLargeDial] = useState(false);
  useLayoutEffect(() => {
    if (!telemetry.weight_enabled && !libraryEngaged.current && !safetyEvent) setLargeDial(!showDemoPip);
  }, [showDemoPip, telemetry.weight_enabled, safetyEvent]);
  const [paused, setPaused] = useState(false);
  const demo = useRef<HTMLVideoElement>(null);
  const [draftReps, setDraftReps] = useState(0);
  const [edited, setEdited] = useState<{ reps: number; current: () => boolean } | null>(null);
  const editReps = useRef<ReturnType<typeof swonal.beginRepEdit> | null>(null);
  const session = sessions.find(item => item.id === sessionState.activeSessionId);
  const myLogs = session?.setLogs?.filter(log => (log.userId || session.userId) === activeUser?.id);
  const lastLog = myLogs?.length ? myLogs.reduce((a, b) => a.timestamp > b.timestamp ? a : b) : null;
  const logCount = sessionState.activeSessionId ? myLogs?.length : 0;
  type Panel = 'Edit reps' | 'Preview' | 'Resistance & assist' | 'Exercise setup' | 'Adjust resistance' | 'Quick controls';
  const [panel, setPanel] = useState<Panel | null>(null);
  function togglePanel(next: Panel) {
    if (telemetry.weight_enabled || libraryEngaged.current || safetyEvent) return;
    setShowArmInfo(false);
    setDraftMode({mode: telemetry.profile_mode, modifierPct: telemetry.modifier_pct});
    setDraftWeight(telemetry.target_weight_lb);
    if (next === 'Edit reps') {
      editReps.current = swonal.beginRepEdit();
      setDraftReps(edited?.current() ? edited.reps : setRepCount);
    }
    setPanel(next);
  }
  useLayoutEffect(() => {
    setPanel(null);
    setShowArmInfo(false);
  }, [activeUser?.id, sessionState.activeSessionId, activeExercise?.id, currentStepIdx, safetyEvent, telemetry.weight_enabled,
    activeUnit, activeBar, telemetry.profile_mode, telemetry.modifier_pct, telemetry.target_weight_lb, machineMaxLb, assistAdds]);
  useLayoutEffect(() => {
    setPaused(false);
  }, [activeExercise?.mediaUrl]);
  useEffect(() => {
    setEdited(null);
    setPanel(open => open === 'Edit reps' ? null : open);
  }, [swonal.setGeneration, setRepCount, activeUser?.id, sessionState.activeSessionId, activeExercise?.id, currentStepIdx, telemetry.weight_enabled]);
  const sheetRef = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const sheet = sheetRef.current;
    if (!panel || !sheet) return;
    const opener = document.activeElement;
    const focusSheet = () => sheet.focus({ preventScroll: true });
    const contain = (event: FocusEvent) => {
      if (!sheet.contains(event.target as Node) && !document.querySelector('dialog[open]')) focusSheet();
    };
    const key = (event: KeyboardEvent) => {
      if (document.querySelector('dialog[open]')) return;
      if (event.key === 'Escape') setPanel(null);
      if (event.key !== 'Tab') return;
      const items = Array.from(sheet.querySelectorAll<HTMLElement>(
        'button, input, select, textarea, a[href], [tabindex]'
      )).filter(el => el.tabIndex >= 0 && !el.matches(':disabled') && el.getClientRects().length);
      const index = items.indexOf(document.activeElement as HTMLElement);
      event.preventDefault();
      if (!items.length) return focusSheet();
      const next = event.shiftKey ? (index <= 0 ? items.length - 1 : index - 1) : (index + 1) % items.length;
      items[next].focus();
    };
    focusSheet();
    document.addEventListener('focusin', contain);
    document.addEventListener('keydown', key);
    return () => {
      document.removeEventListener('focusin', contain);
      document.removeEventListener('keydown', key);
      if (opener instanceof HTMLElement && opener.isConnected && !document.querySelector('dialog[open]')) {
        opener.focus({ preventScroll: true });
      }
    };
  }, [panel]);
  const previewOnly = swonal.previewAfterLog && !restSecondsRemaining;
  const recovering = restSecondsRemaining > 0 || previewOnly;
  const previousStage = useRef({owner:activeUser?.id,session:sessionState.activeSessionId,index:currentStepIdx});
  const restPresented = useRef(false);
  const setupDue = useRef(false);
  useLayoutEffect(()=>{
    const previous = previousStage.current;
    const session = sessionState.activeSessionId;
    const owner = activeUser?.id;
    previousStage.current = {owner,session,index:currentStepIdx};
    const changed = previous.owner !== owner || previous.session !== session;
    if (!recovering || previous.index !== currentStepIdx) restPresented.current = false;
    if (changed || lastCompletedWorkoutSummary) {
      setupDue.current = false;
      // A timer belonging to the outgoing profile must not reopen over the new one.
      restPresented.current = recovering && !!previous.session;
      if (fromLift) libraryDialogRef.current?.close();
      if (previous.session || lastCompletedWorkoutSummary) return;
    }
    if (!changed && previous.index !== currentStepIdx) {
      setupDue.current = !!session && !!currentStep && needsSetup(routineSteps[previous.index],currentStep);
    }
    if (safetyEvent || telemetry.weight_enabled || libraryEngaged.current || !owner || !session) {
      setupDue.current = false;
      return;
    }
    if (swonal.setLogInProgress) return;
    if (recovering) {
      const destination = restDestination(libraryOpen ? page : null, restPresented.current, setupDue.current);
      if (destination) {
        setupDue.current = destination.setupAfterRest;
        restPresented.current = true;
        if (!libraryOpen) openLibrary('routines');
        setPage('rest');
      }
      return;
    }
    if (libraryOpen && page === 'rest') {
      if (setupDue.current && activeExercise) setPage('movement');
      else libraryDialogRef.current?.close();
      setupDue.current = false;
    } else if (setupDue.current && activeExercise && !libraryOpen &&
               (sessionState.restTimerEndsAt ?? 0) <= Date.now()) {
      openLibrary('routines');
      setPage('movement');
      setupDue.current = false;
    }
  },[activeUser?.id,sessionState.activeSessionId,sessionState.restTimerEndsAt,currentStepIdx,currentStep,routineSteps,activeExercise,
    recovering,swonal.setLogInProgress,safetyEvent,telemetry.weight_enabled,libraryOpen,openLibrary,page,fromLift,lastCompletedWorkoutSummary]);
  const [haStatus, setHaStatus] = useState<HomeAssistantBusStatus | null>(null);
  const [coachConfig, setCoachConfig] = useState<AiCoachPublicConfig | null>(null);
  const [recentFriendTicker, setRecentFriendTicker] = useState<string | null>(null);

  // Poll recent friend activity ticker on rest timer
  useEffect(() => {
    if (restSecondsRemaining <= 0 || !activeUser?.id) return;
    const fetchTicker = async () => {
      try {
        const res = await fetch(`/api/friends/feed/${encodeURIComponent(activeUser.id)}?limit=5`);
        if (res.ok) {
          const items = (await res.json()) as Array<{
            id: string;
            kind: number;
            authorName: string;
            payload: any;
          }>;
          const workoutPost = items.find((it) => it.kind === 30101);
          if (workoutPost) {
            const p = workoutPost.payload;
            const vol = p.totalVolumeLb ? `${Math.round(p.totalVolumeLb).toLocaleString()} lb` : '';
            setRecentFriendTicker(
              `${workoutPost.authorName} completed ${p.routineName || 'Workout'}${vol ? ` (${vol})` : ''} 💪`
            );
          }
        }
      } catch {
        // ignore
      }
    };
    void fetchTicker();
  }, [restSecondsRemaining > 0, activeUser?.id]);
  const [coachPrompt, setCoachPrompt] = useState('');
  // Typed coach text: whether a Smart Bar move showed when typing began, so a move changed before Send or Enter
  // doesn't reinterpret the number (the action keeps it, and its bar check refuses it on the other move), as
  // speech keeps the move its first words were heard on. Null: nothing typed since the last send (a send again,
  // as the refusal asks, reads the move then).
  const coachTypedBarRef = useRef<boolean | null>(null);
  /** Sends the typed prompt with the move it was typed on; the next keystroke or send reads the move then. */
  const sendTypedCoachPrompt = () => {
    const typedBar = coachTypedBarRef.current ?? undefined;
    coachTypedBarRef.current = null;
    void askCoach(coachPrompt, typedBar);
  };
  const [coachReply, setCoachReply] = useState<string>(
    'Tap AirPods Voice or say "Add 5 pounds", "Chains mode", "Weight on", or "Next exercise".'
  );
  const [coachAction, setCoachAction] = useState<CoachSuggestedAction | null>(null);
  const [coachBusy, setCoachBusy] = useState(false);
  const [isListening, setIsListening] = useState(false);
  const [liveVoiceCoachEnabled, setLiveVoiceCoachEnabled] = useState(true);
  const [voiceToast, setVoiceToast] = useState<{
    heard: string;
    reply: string;
    actionLabel?: string;
  } | null>(null);
  const voiceToastTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const [byokProvider, setByokProvider] = useState<'local' | 'openai' | 'anthropic' | 'gemini' | 'ollama'>('local');
  const [byokModel, setByokModel] = useState('');
  const [byokApiKey, setByokApiKey] = useState('');
  const [byokBaseUrl, setByokBaseUrl] = useState('');
  const [calibrationStatus, setCalibrationStatus] = useState<{
    zero_offsets?: { left: number; right: number };
    last_calibrated_at?: number | null;
    expected_board?: string;
  } | null>(null);
  const [networkInfo, setNetworkInfo] = useState<{
    primaryIp: string | null;
    ips: string[];
    port: number;
    publicUrl?: string | null;
    companionBaseUrl: string | null;
  } | null>(null);
  const [selectedLanIp, setSelectedLanIp] = useState<string | null>(null);
  const [qrUseExternal, setQrUseExternal] = useState<boolean>(true);
  const [baseUrlOverride] = useState<string>(() => {
    if (typeof window === 'undefined') return '';
    return window.localStorage.getItem('swonal_base_url_override') ?? '';
  });

  useEffect(() => {
    const checkHealth = () => {
      void fetch('/api/daemon/health')
        .then((r) => (r.ok ? r.json() : null))
        .then((h: { mock?: boolean; mock_mode?: boolean; composite_modes?: unknown } | null) => {
          if (h && (h.mock_mode !== undefined || h.mock !== undefined)) {
            setIsMockMode(Boolean(h.mock_mode ?? h.mock));
          }
          // The weight top per cable and composite_modes (useSwonalState).
          applyDaemonHealth(h);
        })
        .catch(() => {});
    };
    checkHealth();
    const interval = setInterval(checkHealth, 5000);
    return () => clearInterval(interval);
  }, [applyDaemonHealth]);

  useEffect(() => {
    void fetch('/api/network-info')
      .then((r) => (r.ok ? r.json() : null))
      .then((info) => {
        if (info) {
          setNetworkInfo(info);
          if (info.primaryIp) setSelectedLanIp(info.primaryIp);
        }
      })
      .catch(() => {});
  }, []);

  useEffect(() => {
    void fetch('/api/coach/config')
      .then((r) => (r.ok ? r.json() : null))
      .then((cfg: AiCoachPublicConfig | null) => {
        if (cfg) {
          setCoachConfig(cfg);
          setByokProvider(cfg.provider);
          setByokModel(cfg.model);
          setByokBaseUrl(cfg.baseUrl || '');
        }
      })
      .catch(() => {});
  }, []);

  const showVoiceStatusToast = useCallback(
    (heard: string, reply: string, actionLabel?: string) => {
      setVoiceToast({ heard, reply, actionLabel });
      if (voiceToastTimerRef.current) clearTimeout(voiceToastTimerRef.current);
      voiceToastTimerRef.current = setTimeout(() => {
        setVoiceToast(null);
      }, 6500);
    },
    []
  );

  const executeVoiceAction = useCallback(
    (action: CoachSuggestedAction): string | Promise<string> => {
      const reply = executeCoachSuggestedAction(action, {
        currentWeightLb: telemetry.target_weight_lb,
        activeUnit,
        bar: activeBar,
        exercises,
        setTargetWeight,
        setWeightEnabled,
        toggleWeight,
        setWeightMode,
        stepRoutine,
        selectExercise,
        skipRest,
        completeSet,
      });
      // No "done" chime for a command that sent nothing.
      if (typeof reply !== 'string' || !voiceReplySentNothing(reply)) soundEngine.playVoiceCommandExecuted();
      return reply;
    },
    [
      telemetry.target_weight_lb,
      activeUnit,
      activeBar,
      exercises,
      setTargetWeight,
      setWeightEnabled,
      toggleWeight,
      setWeightMode,
      stepRoutine,
      selectExercise,
      skipRest,
      completeSet,
    ]
  );

  // Real-Time Live Audio Coaching & Encouragement into AirPods during sets
  const prevVoiceWeightOnRef = useRef<boolean>(telemetry.weight_enabled);
  const prevVoiceRepRef = useRef<number>(telemetry.rep_count);
  const vbtWarnedThisSetRef = useRef<boolean>(false);

  useEffect(() => {
    const wasOn = prevVoiceWeightOnRef.current;
    prevVoiceWeightOnRef.current = telemetry.weight_enabled;

    if (!wasOn && telemetry.weight_enabled) {
      vbtWarnedThisSetRef.current = false;
      prevVoiceRepRef.current = 0;
      if ((isListening || liveVoiceCoachEnabled) && !soundMuted) {
        const cue = 'Weight is live. Control the eccentric, drive hard!';
        setCoachReply(cue);
        speakCoachAudio(cue, soundMuted);
      }
    } else if (wasOn && !telemetry.weight_enabled) {
      vbtWarnedThisSetRef.current = false;
    }
  }, [telemetry.weight_enabled, isListening, liveVoiceCoachEnabled, soundMuted]);

  useEffect(() => {
    const prevRep = prevVoiceRepRef.current;
    const rep = telemetry.rep_count;
    prevVoiceRepRef.current = rep;

    if (!telemetry.weight_enabled || rep <= prevRep || rep === 0) return;
    if (!(isListening || liveVoiceCoachEnabled) || soundMuted) return;

    const targetReps = currentStep?.targetReps ?? 10;
    const halfwayRep = Math.max(2, Math.floor(targetReps / 2));
    const twoLeftRep = Math.max(3, targetReps - 2);

    let cue: string | null = null;
    if (rep === 1) {
      cue = 'Good first rep, smooth tempo!';
    } else if (rep === targetReps) {
      cue = 'Target reps hit! Rack it or go for a burnout PR!';
    } else if (rep === twoLeftRep && targetReps >= 5) {
      cue = 'Two more reps! Push through!';
    } else if (rep === halfwayRep && targetReps >= 4) {
      cue = 'Halfway there! Keep your core braced!';
    }

    if (cue) {
      setCoachReply(cue);
      speakCoachAudio(cue, soundMuted);
    }
  }, [
    telemetry.rep_count,
    telemetry.weight_enabled,
    currentStep?.targetReps,
    isListening,
    liveVoiceCoachEnabled,
    soundMuted,
  ]);

  useEffect(() => {
    if (!lastPrBanner) return;
    if (!(isListening || liveVoiceCoachEnabled) || soundMuted) return;
    const cue = 'Boom! New personal record! Massive lift!';
    setCoachReply(cue);
    speakCoachAudio(cue, soundMuted);
  }, [lastPrBanner, isListening, liveVoiceCoachEnabled, soundMuted]);

  useEffect(() => {
    if (!telemetry.weight_enabled || telemetry.rep_count < 2) return;
    if (vbtMetrics.velocityDropPct >= 25 && !vbtWarnedThisSetRef.current) {
      vbtWarnedThisSetRef.current = true;
      if ((isListening || liveVoiceCoachEnabled) && !soundMuted) {
        const cue = `Bar speed dropped ${Math.round(vbtMetrics.velocityDropPct)} percent. Drive explosively or rack the weight.`;
        setCoachReply(cue);
        speakCoachAudio(cue, soundMuted);
      }
    }
  }, [
    vbtMetrics.velocityDropPct,
    telemetry.weight_enabled,
    telemetry.rep_count,
    isListening,
    liveVoiceCoachEnabled,
    soundMuted,
  ]);

  const executeVoiceActionRef = useRef(executeVoiceAction);
  useLayoutEffect(() => {
    executeVoiceActionRef.current = executeVoiceAction;
  });

  /**
   * [heardBar]: whether a Smart Bar move showed as the words began: speech's first words heard, or typing's first
   * character (coachTypedBarRef); left out: the move now.
   */
  const askCoach = async (promptText: string, heardBar?: boolean) => {
    const trimmed = promptText.trim();
    if (!trimmed || !activeUser) return;

    // On a bar move spoken weights are bar totals; the coach is told so (barTotal) and its actions are marked with it.
    // Speech: the move as its first words were heard, so one changed during the pause after them doesn't reinterpret
    // them (the action keeps it, and its bar check refuses it on the other move).
    const askedBar = heardBar ?? activeBar;
    // Zero-latency client-side voice command detection & immediate auto-execution
    const fastAction = matchClientVoiceCommand(trimmed, activeUnit, askedBar);
    let executedClientSide = false;
    let spokenConfirmation = '';
    // Busy from the start: "complete set" waits for its log, and the Send button shows that.
    // No early return while busy: a spoken "weight off" must never be dropped.
    setCoachBusy(true);
    try {
      if (fastAction) {
        executedClientSide = true;
        spokenConfirmation = await executeVoiceAction(fastAction);
        setCoachReply(spokenConfirmation);
        setCoachAction(fastAction);
        showVoiceStatusToast(trimmed, spokenConfirmation, fastAction.label);
        speakCoachAudio(spokenConfirmation, soundMuted);
      }

      const res = await fetch('/api/coach/ask', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          userId: activeUser.id,
          prompt: trimmed,
          exerciseName: activeExercise?.name,
          currentWeightLb: telemetry.target_weight_lb,
          repCount: telemetry.rep_count,
          meanVelocity: vbtMetrics.currentVelocity,
          velocityDropPct: vbtMetrics.velocityDropPct,
          ...(askedBar ? { barTotal: true } : {}),
        }),
      });
      if (res.ok) {
        const data = (await res.json()) as {
          reply: string;
          suggestedAction?: CoachSuggestedAction | null;
          barTotal?: boolean;
        };
        const serverAction = data.suggestedAction ?? null;
        // A server that didn't read spoken weights as bar totals (no barTotal echo) would send the total per arm:
        // drop its weight action. Otherwise mark the action with the move it was heard for.
        const serverWeightUnconfirmed =
          askedBar &&
          data.barTotal !== true &&
          (serverAction?.type === 'set_weight_delta' || serverAction?.type === 'set_weight_target');
        const rawServerAction =
          serverAction && !serverWeightUnconfirmed ? { ...serverAction, bar: askedBar } : null;
        const safeServerAction =
          rawServerAction &&
          rawServerAction.type !== 'toggle_weight' &&
          !(rawServerAction.type === 'set_weight_enabled' && rawServerAction.enabled)
            ? rawServerAction.type === 'set_weight_delta' && rawServerAction.deltaLb !== undefined
              ? { ...rawServerAction, deltaLb: Math.max(-20, Math.min(20, rawServerAction.deltaLb)) }
              : rawServerAction
            : null;
        setCoachAction(safeServerAction);

        if (safeServerAction && !executedClientSide) {
          // The latest handler, not this render's: state may have changed during the request. A
          // "complete set" reply waits for the log and says what it did.
          const confirmText = await executeVoiceActionRef.current(safeServerAction);
          const finalReply = confirmText || data.reply;
          setCoachReply(finalReply);
          showVoiceStatusToast(trimmed, finalReply, safeServerAction.label);
          speakCoachAudio(finalReply, soundMuted);
        } else if (!executedClientSide) {
          setCoachReply(data.reply);
          showVoiceStatusToast(trimmed, data.reply);
          speakCoachAudio(data.reply, soundMuted);
        }
      }
    } finally {
      setCoachBusy(false);
    }
  };

  const voiceMicActiveRef = useRef(false);
  const voicePauseTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const voicePendingRef = useRef('');
  // Whether a Smart Bar move showed as the pending utterance's first words were heard (null: none pending).
  const voicePendingBarRef = useRef<boolean | null>(null);
  const voiceLastSubmittedIdxRef = useRef(0);
  const voiceRecognitionRef = useRef<{
    stop: () => void;
  } | null>(null);

  useEffect(() => {
    return () => {
      voiceMicActiveRef.current = false;
      if (voicePauseTimerRef.current) clearTimeout(voicePauseTimerRef.current);
      try {
        voiceRecognitionRef.current?.stop();
      } catch {
        // Ignore cleanup stop errors
      }
    };
  }, []);

  // The speech recognizer keeps the onresult handler from the render that started it. Call the
  // latest askCoach through a ref so voice commands see current state (rep count, weight, exercise).
  // Set in a layout effect, not during render, so only a committed render's handler reaches the timer.
  const askCoachRef = useRef(askCoach);
  // The move shown, for the recognizer's handler (kept from the render that started it).
  const activeBarRef = useRef(activeBar);
  useLayoutEffect(() => {
    askCoachRef.current = askCoach;
    activeBarRef.current = activeBar;
  });

  const stopVoiceListening = () => {
    voiceMicActiveRef.current = false;
    if (voicePauseTimerRef.current) {
      clearTimeout(voicePauseTimerRef.current);
      voicePauseTimerRef.current = null;
    }
    try {
      voiceRecognitionRef.current?.stop();
    } catch {
      // Ignore stop errors
    }
    voiceRecognitionRef.current = null;
    setIsListening(false);
  };

  const toggleVoiceListening = () => {
    if (isListening || voiceMicActiveRef.current) {
      stopVoiceListening();
      return;
    }

    const SpeechRec =
      (window as unknown as Record<string, unknown>).SpeechRecognition ||
      (window as unknown as Record<string, unknown>).webkitSpeechRecognition;
    if (!SpeechRec || typeof SpeechRec !== 'function') {
      setCoachReply('Browser voice recognition unavailable here — type your question below.');
      return;
    }

    type SpeechRecInstance = {
      lang: string;
      continuous: boolean;
      interimResults: boolean;
      maxAlternatives: number;
      onresult: (e: {
        results: ArrayLike<ArrayLike<{ transcript: string }> & { isFinal?: boolean }>;
      }) => void;
      onerror: (e?: { error?: string }) => void;
      onend: () => void;
      start: () => void;
      stop: () => void;
    };

    const launchRecognition = () => {
      if (!voiceMicActiveRef.current) return;
      const recognition = new (SpeechRec as new () => SpeechRecInstance)();
      recognition.lang = 'en-US';
      recognition.continuous = true;
      recognition.interimResults = true;
      recognition.maxAlternatives = 1;
      voiceLastSubmittedIdxRef.current = 0;
      voicePendingRef.current = '';
      voicePendingBarRef.current = null;
      voiceRecognitionRef.current = recognition;

      recognition.onresult = (event) => {
        let segment = '';
        for (let i = voiceLastSubmittedIdxRef.current; i < event.results.length; i += 1) {
          segment += event.results[i]?.[0]?.transcript ?? '';
        }
        const trimmed = segment.trim();
        if (trimmed) {
          if (!voicePendingRef.current) voicePendingBarRef.current = activeBarRef.current;
          voicePendingRef.current = trimmed;
          setCoachPrompt(trimmed);
        }

        if (voicePauseTimerRef.current) {
          clearTimeout(voicePauseTimerRef.current);
        }
        // Send query after a 1.4s pause in speech, while keeping the mic open
        voicePauseTimerRef.current = setTimeout(() => {
          const query = voicePendingRef.current.trim();
          if (query) {
            voiceLastSubmittedIdxRef.current = event.results.length;
            voicePendingRef.current = '';
            const heardBar = voicePendingBarRef.current ?? undefined;
            voicePendingBarRef.current = null;
            setCoachPrompt('');
            void askCoachRef.current(query, heardBar);
          }
        }, 1400);
      };

      recognition.onerror = (err) => {
        if (err?.error === 'not-allowed' || err?.error === 'service-not-allowed') {
          stopVoiceListening();
          setCoachReply('Microphone permission denied — allow mic access or type below.');
        }
      };

      recognition.onend = () => {
        // Keep mic open across browser silence timeouts until user toggles off
        if (voiceMicActiveRef.current) {
          setTimeout(launchRecognition, 150);
        } else {
          setIsListening(false);
        }
      };

      recognition.start();
    };

    voiceMicActiveRef.current = true;
    setIsListening(true);
    setLiveVoiceCoachEnabled(true);
    soundEngine.playVoiceListeningStart();
    showVoiceStatusToast(
      'AirPods Voice Active',
      'Say "Add 5 pounds", "Chains mode", "Weight on", or "Next exercise".'
    );
    launchRecognition();
  };

  const saveCoachConfig = async () => {
    const res = await fetch('/api/coach/config', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        provider: byokProvider,
        model: byokModel || undefined,
        apiKey: byokApiKey || undefined,
        baseUrl: byokBaseUrl || undefined,
      }),
    });
    if (res.ok) {
      const cfg = (await res.json()) as AiCoachPublicConfig;
      setCoachConfig(cfg);
      setByokApiKey('');
      aiDialogRef.current?.close();
    }
  };

  const refreshCalibration = async () => {
    try {
      const res = await fetch('/api/daemon/calibration');
      if (res.ok) setCalibrationStatus(await res.json());
    } catch {
      // Ignore
    }
  };

  const zeroCalibration = async () => {
    try {
      const res = await fetch('/api/daemon/calibration/zero', { method: 'POST' });
      const data = await res.json();
      if (res.ok) {
        setCalibrationStatus(data);
        setMockStatusMsg('Cable encoder zero offsets calibrated');
      } else {
        setMockStatusMsg(data.detail || 'Calibration requires weight OFF');
      }
    } catch {
      setMockStatusMsg('Calibration endpoint unreachable');
    }
  };

  const refreshHaStatus = async () => {
    try {
      const res = await fetch('/api/integrations/ha/status');
      if (res.ok) {
        setHaStatus((await res.json()) as HomeAssistantBusStatus);
      }
    } catch {
      // Ignore transient network errors
    }
  };

  const triggerHaTest = async () => {
    try {
      const res = await fetch('/api/integrations/ha/test', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ note: 'Kiosk diagnostic test event' }),
      });
      if (res.ok) {
        const data = await res.json();
        setHaStatus(data.bus as HomeAssistantBusStatus);
        setMockStatusMsg(`Published HA event to ${data.event.topic}`);
      }
    } catch {
      setMockStatusMsg('Failed to trigger Home Assistant test event');
    }
  };

  const externalBaseUrl = (
    baseUrlOverride.trim() ||
    networkInfo?.publicUrl ||
    ''
  ).replace(/\/+$/, '');

  const companionUrl = useMemo(() => {
    const sessionParam = sessionState.activeSessionId
      ? `?session=${encodeURIComponent(sessionState.activeSessionId)}`
      : '';
    if (qrUseExternal && externalBaseUrl) {
      return `${externalBaseUrl}/companion${sessionParam}`;
    }
    if (typeof window === 'undefined') {
      return `http://127.0.0.1:3000/companion${sessionParam}`;
    }
    const port =
      networkInfo?.port ?? (window.location.port ? Number(window.location.port) : 3000);
    if (selectedLanIp) {
      return `http://${selectedLanIp}:${port}/companion${sessionParam}`;
    }
    const isLocalhost = ['localhost', '127.0.0.1', '::1', '[::1]'].includes(
      window.location.hostname
    );
    if (isLocalhost && networkInfo?.primaryIp) {
      return `http://${networkInfo.primaryIp}:${port}/companion${sessionParam}`;
    }
    return `${window.location.origin}/companion${sessionParam}`;
  }, [sessionState.activeSessionId, selectedLanIp, networkInfo, qrUseExternal, externalBaseUrl]);

  useEffect(() => {
    void QRCode.toDataURL(companionUrl, {
      width: 280,
      margin: 2,
      color: { dark: '#07090E', light: '#FFFFFF' },
    }).then(setQrDataUrl);
  }, [companionUrl]);

  const loadKioskFriendsData = useCallback(async (userId?: string) => {
    const targetUserId = userId || activeUser?.id;
    if (!targetUserId) return;
    setKioskFriendsLoading(true);
    try {
      const [identRes, friendsRes, feedRes] = await Promise.all([
        fetch(`/api/friends/identity/${encodeURIComponent(targetUserId)}`),
        fetch(`/api/friends/${encodeURIComponent(targetUserId)}`),
        fetch(`/api/friends/feed/${encodeURIComponent(targetUserId)}?limit=25`),
      ]);
      if (identRes.ok) {
        const identData = await identRes.json();
        setKioskFriendIdentity(identData);
        if (identData.npub) {
          const qr = await QRCode.toDataURL(identData.npub, {
            width: 280,
            margin: 2,
            color: { dark: '#07090E', light: '#FFFFFF' },
          });
          setKioskFriendQrDataUrl(qr);
        }
      }
      if (friendsRes.ok) {
        setKioskFriendsList(await friendsRes.json());
      }
      if (feedRes.ok) {
        setKioskFriendsFeed(await feedRes.json());
      }
    } catch (err) {
      console.warn('Failed to load kiosk friends data:', err);
    } finally {
      setKioskFriendsLoading(false);
    }
  }, [activeUser?.id]);

  useEffect(() => {
    if (activeUser?.id) {
      void loadKioskFriendsData(activeUser.id);
    }
  }, [activeUser?.id, loadKioskFriendsData]);

  const handleKioskSyncFriends = async () => {
    if (!activeUser?.id) return;
    setKioskFriendsSyncing(true);
    try {
      await fetch(`/api/friends/sync/${encodeURIComponent(activeUser.id)}`, { method: 'POST' });
      await loadKioskFriendsData(activeUser.id);
    } catch (err) {
      console.warn('Failed to sync friends feed:', err);
    } finally {
      setKioskFriendsSyncing(false);
    }
  };

  const handleKioskAddFriend = async () => {
    if (!activeUser?.id || !kioskAddFriendCode.trim()) return;
    try {
      const res = await fetch(`/api/friends/${encodeURIComponent(activeUser.id)}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          npubOrHex: kioskAddFriendCode.trim(),
          displayName: kioskAddFriendNick.trim() || undefined,
        }),
      });
      const data = await res.json();
      if (!res.ok) {
        setKioskAddFriendMsg({ ok: false, text: data.error || 'Failed to add friend' });
      } else {
        setKioskAddFriendMsg({ ok: true, text: 'Friend added! Syncing workouts...' });
        setKioskAddFriendCode('');
        setKioskAddFriendNick('');
        await handleKioskSyncFriends();
      }
    } catch {
      setKioskAddFriendMsg({ ok: false, text: 'Network error adding friend' });
    }
  };

  const handleKioskReact = async (activityId: string, targetPubkey: string, emoji: string) => {
    if (!activeUser?.id) return;
    try {
      await fetch(`/api/friends/react/${encodeURIComponent(activeUser.id)}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ targetEventId: activityId, targetPubkey, emoji }),
      });
      const feedRes = await fetch(`/api/friends/feed/${encodeURIComponent(activeUser.id)}?limit=25`);
      if (feedRes.ok) setKioskFriendsFeed(await feedRes.json());
    } catch (err) {
      console.warn('Failed to react:', err);
    }
  };

  const handleKioskToggleShareWorkouts = async (share: boolean) => {
    if (!activeUser?.id || !kioskFriendIdentity) return;
    try {
      const res = await fetch(`/api/friends/identity/${encodeURIComponent(activeUser.id)}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ shareWorkouts: share }),
      });
      if (res.ok) {
        setKioskFriendIdentity((prev) => (prev ? { ...prev, shareWorkouts: share } : prev));
      }
    } catch (err) {
      console.warn('Failed to update share workouts:', err);
    }
  };

  const isLightTheme =
    activeUser?.themeMode === 'light' ||
    (activeUser?.themeMode === 'system' &&
      typeof window !== 'undefined' &&
      window.matchMedia('(prefers-color-scheme: light)').matches);

  const liveArms = swonal.liveArms;
  const armTarget = activeExercise && activeExercise.place !== 'off-tonal' && activeExercise.accessory !== 'BODYWEIGHT'
    ? activeExercise : null;
  const hasLiveArms = !!liveArms;
  const armsSet = !!armTarget && !!liveArms && armsMatchExercise(armTarget, liveArms);
  const [guideChoice, chooseGuide] = useState<boolean | null>(null);
  useLayoutEffect(() => chooseGuide(null), [armTarget?.id]);
  useLayoutEffect(() => {
    if (!hasLiveArms || armsSet) chooseGuide(choice => choice === true ? null : choice);
  }, [hasLiveArms, armsSet]);
  const showGuides = !!armTarget && !!liveArms && (guideChoice ?? !armsSet);

  // Arm alignment check against current exercise
  const armsAligned = useMemo(() => {
    if (!activeExercise) return true;
    return (
      armsMatchExercise(activeExercise, liveArms) &&
      telemetry.accessory === (activeAccessory ?? activeExercise.accessory)
    );
  }, [activeExercise, activeAccessory, liveArms, telemetry.accessory]);

  // Library routines: the lifter filter, then the main list or the Archived view, sorted.
  const lifterTemplates = useMemo(() => {
    if (routineUserFilter === 'ALL') return templates;
    const targetUserId = routineUserFilter === 'ACTIVE' ? activeUser?.id : routineUserFilter;
    return templates.filter((t) => t.userId === targetUserId);
  }, [templates, routineUserFilter, activeUser?.id]);
  const listedTemplates = useMemo(
    () => visibleRoutines(lifterTemplates, { archivedView: showArchivedRoutines, sort: routineSort }),
    [lifterTemplates, showArchivedRoutines, routineSort]
  );

  // SVG Gauge Math
  const radius = 276;
  const circumference = 2 * Math.PI * radius;
  const accentTextColor = getContrastTextColor(activeUser?.accentColor ?? '#00F0FF');
  const nextStep =
    activeTemplateName && currentStepIdx + 1 < routineSteps.length
      ? routineSteps[currentStepIdx + 1]
      : null;
  const nextExercise = nextStep
    ? exercises.find((e) => e.id === nextStep.exerciseId) ?? null
    : null;
  useLayoutEffect(() => {
    if (!nextExercise || !nextStep) setPanel(current => current === 'Preview' ? null : current);
  }, [nextExercise, nextStep]);
  const shownWeightLb = telemetry.weight_enabled
    ? telemetry.applied_resistance_lb
    : telemetry.target_weight_lb;
  const displayWeight = shownWeight(shownWeightLb, activeUnit, activeBar, telemetry.weight_enabled);
  const displayTarget = formatDisplayWeight(telemetry.target_weight_lb, activeUnit);
  // The keypad reads what is typed as a bar total or not, as when it opened. If the move changed that since, nothing
  // is sent: the keypad shows the new move's weight and says so.
  const keypadMoveUnchanged = (): boolean => {
    if (activeBar === weightKeypadBar) return true;
    setWeightKeypadBar(activeBar);
    setWeightInputDraft(
      activeUnit === 'KG' ? displayWeight.toFixed(1).replace(/\.0$/, '') : String(Math.round(displayWeight))
    );
    setWeightReplaceNext(true);
    setWeightKeypadNotice(
      activeBar
        ? 'The exercise changed to a bar move: weights are now the bar total. Check the weight and set it again.'
        : 'The exercise changed: weights are no longer the bar total. Check the weight and set it again.'
    );
    return false;
  };
  // Per cable over the machine's per-cable top; on a bar move the bar's (barPerArmLimits: the same top, 200 shown on a
  // Tonal 1, 250 on a Tonal 2), so the ring fills at its top.
  const progress = Math.min(
    Math.max(shownWeightLb / (activeBar ? barPerArmLimits({ minLb: MIN_WEIGHT_LB, maxLb: machineMaxLb }).maxLb : machineMaxLb), 0.025),
    1
  );
  const strokeDashoffset = circumference - progress * circumference;

  const stepSmall = activeUnit === 'KG' ? 0.5 : 1;

  const formatVelocity = (cmPerSec: number, unit: 'LB' | 'KG') => {
    if (unit === 'LB') {
      return { value: (cmPerSec / 2.54).toFixed(1), unitLabel: 'in/s' };
    }
    return { value: cmPerSec.toFixed(1), unitLabel: 'cm/s' };
  };
  const stepLarge = activeUnit === 'KG' ? 2.5 : 5;

  const triggerMockBle = async (action: 'toggle_weight' | 'spotify_next' | 'emergency_stop') => {
    const resp = await fetch('/api/daemon/mock/ble-event', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action }),
    });
    setMockStatusMsg(resp.ok ? `Sent BLE event: ${action}` : 'Daemon unavailable');
  };

  const triggerMockBarTilt = async () => {
    const resp = await fetch('/api/daemon/mock/bar-tilt', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ delta: 48.0, duration_sec: 0.7, auto_enable: true }),
    });
    setMockStatusMsg(
      resp.ok
        ? 'Injected 48lb cable tilt on BAR — cutout triggers after 250ms dwell!'
        : 'Daemon unavailable'
    );
    mockDialogRef.current?.close();
  };

  const musicProgressPct =
    musicState.durationMs > 0
      ? Math.min(100, (musicState.progressMs / musicState.durationMs) * 100)
      : 0;

  function openUtility(dialog: HTMLDialogElement | null, prepare?: () => void) {
    if (!dialog || libraryEngaged.current || telemetry.weight_enabled || safetyEvent) return;
    setPanel(null);
    setShowQuickSettings(false);
    prepare?.();
    dialog.showModal();
  }

  function openFriends() {
    openUtility(friendsDialogRef.current, () => {
      setFriendsKioskTab('feed');
      void loadKioskFriendsData();
    });
  }

  function openMusic() {
    if (libraryEngaged.current || telemetry.weight_enabled || safetyEvent || swonal.motorNotice) return;
    setPanel(null);
    void refreshMusicNow();
    musicDialogRef.current?.showModal();
  }

  const motorWarning = (
            <span className={swonal.motorNotice ? 'flex items-center gap-2 rounded-xl bg-[var(--bg-dialog)] shadow-lg' : 'contents'}>
              <span
                role="status"
                aria-live="polite"
                className={
                  swonal.motorNotice
                    ? 'inline-flex items-center gap-2 px-4 py-2 rounded-xl font-bold text-xl border'
                    : 'sr-only'
                }
                style={swonal.motorNotice ? { borderColor: 'var(--accent-primary)' } : undefined}
              >
                {swonal.motorNotice && (
                  <>
                    <AlertTriangle size={15} />
                    <span>{swonal.motorNotice}</span>
                  </>
                )}
              </span>
              {swonal.motorNoticeDismissable && (
                <button
                  type="button"
                  onClick={swonal.dismissUnconfirmedLoad}
                  className="elevated-pill min-w-[48px] min-h-[48px] inline-flex items-center justify-center rounded-xl hover:opacity-80"
                  aria-label="Dismiss load notice"
                >
                  <X size={15} />
                </button>
              )}
            </span>
  );
  const audioTools = <>
          {/* Prominent Hands-Free AirPods / Voice Control Toggle Button */}
          <button
            type="button"
            onClick={toggleVoiceListening}
            aria-pressed={isListening}
            title="Hands-Free AirPods Voice Control & Live Audio Coach"
            className={`px-2 py-3 rounded-2xl flex items-center gap-1.5 text-sm font-extrabold transition ${
              isListening
                ? 'bg-red-500 text-white shadow-lg ring-2 ring-red-400/60 animate-pulse'
                : 'elevated-pill hover:opacity-90'
            }`}
          >
            {isListening ? (
              <Mic size={18} />
            ) : (
              <Mic size={18} style={{ color: 'var(--accent-ink)' }} />
            )}
            <span>{isListening ? 'Voice Active' : 'AirPods Voice'}</span>
            {isListening && (
              <span className="w-2 h-2 rounded-full bg-white animate-ping" />
            )}
          </button>

          {/* Spotify & On-Device Music Trigger */}
          <button
            type="button"
            disabled={telemetry.weight_enabled || !!safetyEvent || !!swonal.motorNotice} onClick={openMusic}
            aria-label="Open Music & Speakers"
            title="Spotify Playlists & Tonal Speakers"
            className="elevated-pill px-2 py-3 rounded-2xl flex items-center gap-1.5 text-sm font-bold hover:opacity-90 transition"
          >
            <Music size={18} style={{ color: 'var(--accent-ink)' }} />
            <span className="max-w-[90px] truncate">
              {musicState.isPlaying && musicState.trackName
                ? musicState.trackName
                : 'Music'}
            </span>
            {musicState.isPlaying && (
              <span
                className="w-2 h-2 rounded-full animate-pulse shrink-0"
                style={{ backgroundColor: 'var(--accent-primary)' }}
              />
            )}
          </button>

  </>;
  const connectionTools = <>
          {/* Swocial Friends Feed (Icon-Only) */}
          <button
            type="button"
            onClick={openFriends}
            aria-label="Open Swocial Feed"
            title="Swocial Feed"
            className="elevated-pill p-3 rounded-2xl flex items-center justify-center hover:opacity-90 transition"
          >
            <Users size={18} style={{ color: 'var(--accent-ink)' }} />
          </button>

          {/* Companion QR Remote Modal */}
          <button
            type="button"
            onClick={() => openUtility(qrDialogRef.current)}
            title="Open Companion QR Code Remote"
            className="elevated-pill px-3 py-3 rounded-2xl flex items-center gap-2 text-sm font-bold hover:opacity-90 transition"
          >
            <QrCode size={18} style={{ color: 'var(--accent-ink)' }} />
            <span>Phone</span>
          </button>

          {/* Hardware Telemetry Status Dot (shows full Tonal CDC details on press) */}
          <button
            type="button"
            onClick={() => openUtility(mockDialogRef.current, () => {
              void refreshHaStatus();
              void refreshCalibration();
            })}
            aria-label={daemonConnected ? (isMockMode ? 'MOCK 30Hz' : 'TONAL CDC 30Hz') : 'DAEMON WAIT'}
            title={
              daemonConnected
                ? `${isMockMode ? 'MOCK 30Hz' : 'TONAL CDC 30Hz'} — Tap for Hardware Diagnostics`
                : 'DAEMON WAIT — Tap for Hardware Diagnostics'
            }
            className={`p-3 rounded-2xl border flex items-center justify-center ${
              daemonConnected && wsConnected
                ? ''
                : 'bg-amber-500/10 border-amber-500/40 text-amber-400'
            }`}
            style={
              daemonConnected && wsConnected
                ? {
                    backgroundColor: 'var(--accent-muted)',
                    borderColor: 'var(--accent-primary)',
                    color: 'var(--accent-ink)',
                  }
                : undefined
            }
          >
            <span
              className={`w-3 h-3 rounded-full ${
                daemonConnected ? 'animate-pulse' : 'bg-amber-400'
              }`}
              style={daemonConnected ? { backgroundColor: 'var(--accent-primary)' } : undefined}
            />
          </button>
  </>;

  return (
    <div
      className={`relative swonal-canvas w-[1080px] h-[1920px] flex flex-col justify-between px-7 py-6 select-none overflow-hidden transition-colors duration-300 ${
        restSecondsRemaining > 0 ? 'rest-edge-glow' : ''
      }`}
      style={{ color: 'var(--text-primary)' }}
    >
      {/* Subtle Architectural Crosshair / Blueprint Grid & Anodized Grain */}
      <div
        aria-hidden="true"
        className="swonal-dot-grid absolute inset-0 pointer-events-none z-0"
      />
      <div
        aria-hidden="true"
        className="swonal-noise-grain absolute inset-0 pointer-events-none z-0"
      />
      {/* Dynamic Ambient Profile Bloom (zero-blur radial gradient for smooth FPS) */}
      <div
        aria-hidden="true"
        className="absolute -top-32 -right-32 w-[680px] h-[680px] rounded-full opacity-80 pointer-events-none z-0"
        style={{ background: 'radial-gradient(circle, var(--accent-muted) 0%, transparent 70%)' }}
      />
      <div
        aria-hidden="true"
        className="absolute -bottom-44 -left-44 w-[520px] h-[520px] rounded-full opacity-40 pointer-events-none z-0"
        style={{ background: 'radial-gradient(circle, var(--accent-muted) 0%, transparent 70%)' }}
      />

      {/* TOP STATUS BAR */}
      <header className="workout-header relative surface-card rounded-3xl shrink-0 px-3 py-4 flex items-center justify-between gap-2 z-30">
        {/* Household Profile Quick Switcher */}
        <div className="flex items-center gap-1.5 min-w-0 flex-1">
          <FreeLiftBack state={swonal} home={()=>openLibrary('routines',true)} exit={()=>openSession(true)}/>
          <ProfileSwitcher
            users={users}
            activeUserId={activeUser?.id}
            onSelect={id => {
              if (libraryEngaged.current || telemetry.weight_enabled || safetyEvent) return;
              if (inTraining) openSession();
              else void switchUser(id);
            }}
            weightEnabled={telemetry.weight_enabled || !!safetyEvent}
          />

          {activeUser && routineSteps.length > 0 && <button type="button" aria-label="Home" title="Home"
            className="elevated-pill px-4 py-3 rounded-2xl flex items-center shrink-0 hover:opacity-90 transition"
            disabled={telemetry.weight_enabled || !!safetyEvent} onClick={() => openLibrary('routines', true)}>
            <House size={20} style={{color:'var(--accent-ink)'}}/>
          </button>}
          {activeUser && swonal.programsAvailable && <button type="button" className="elevated-pill rounded-full px-2 min-h-12 font-bold text-sm"
            disabled={telemetry.weight_enabled} onClick={() => openLibrary('programs')}>Calendar</button>}
          <WorkInControl
            users={users}
            activeUser={activeUser}
            sessionState={sessionState}
            weightEnabled={telemetry.weight_enabled || !!safetyEvent}
            accentTextColor={accentTextColor}
            onChange={togglePartnerMode}
          />
        </div>

        {/* Right Utility Controls (Consolidated Quick-Settings Popover + AirPods Voice + Phone + Hardware + Original Tonal) */}
        <div className="flex items-center gap-1.5 shrink-0">
          {audioTools}
          {/* Quick Settings Popover Trigger (Theme, Units, Accent Color / Profiles) */}
          <div ref={quickSettingsRef} className="relative">
            <button
              type="button"
              onClick={() => { if (!libraryEngaged.current && !telemetry.weight_enabled && !safetyEvent) setShowQuickSettings(v => !v); }}
              aria-label="Quick Settings"
              title="Customize Theme, Units, & Accent Color"
              className="elevated-pill px-4 py-3 rounded-2xl flex items-center gap-2 text-sm font-bold hover:opacity-90 transition"
            >
              <Settings size={20} style={{ color: 'var(--accent-ink)' }} />
            </button>

            {showQuickSettings && (
              <div
                className="absolute right-0 top-14 w-[460px] max-h-[1500px] overflow-y-auto rounded-2xl p-4 shadow-2xl border space-y-3 z-40"
                style={{
                  backgroundColor: 'var(--bg-surface-solid)',
                  borderColor: 'var(--border-top-highlight)',
                }}
              >
                <div className="flex items-center justify-between">
                  <span className="text-xs uppercase tracking-widest font-bold opacity-70">
                    Quick Preferences
                  </span>
                  <button
                    type="button"
                    onClick={() => setShowQuickSettings(false)}
                    className="opacity-70 hover:opacity-100"
                  >
                    <X size={16} />
                  </button>
                </div>

                <div className="grid grid-cols-2 gap-3 [&>button]:min-h-14 [&>button]:rounded-xl">
          {activeUser && <button type="button" className="min-h-20 font-bold text-[var(--accent-ink)]"
            disabled={telemetry.weight_enabled || !!safetyEvent} onClick={() => {setShowQuickSettings(false);openLibrary('routines', true);}}>Home</button>}
                <button className="elevated-pill" onClick={() => {setShowQuickSettings(false);openLibrary('routines');}}>Saved routines</button>
                {activeExercise?.mediaUrl && <button className="elevated-pill" onClick={() => { setShowDemoPip(!showDemoPip); setShowQuickSettings(false); }}>
                  {showDemoPip ? 'Close Form Demo' : 'Show form demo'}</button>}
                </div>
          {/* PR Link & Progressive Overload Readiness (Main Dial Stage) */}
          <div className="flex flex-wrap items-center justify-center gap-3 pt-1">
            <a
              href="/history"
              title="View History & Strength Progression"
              className="inline-flex items-center gap-2 px-4 py-2 rounded-xl elevated-pill font-mono tabular-nums text-sm font-extrabold hover:opacity-90"
              style={{ color: activeExercisePr ? 'var(--accent-primary)' : undefined }}
            >
              <Trophy size={16} />
              <span>
                {activeExercisePr
                  ? `PR 1RM: ${shownWeight(activeExercisePr.oneRepMaxEst, activeUnit, activeBar)} ${activeUnit}${totalSuffix(activeBar)} (Max ${shownWeight(activeExercisePr.maxWeightLb, activeUnit, activeBar)} ${activeUnit}${totalSuffix(activeBar)})`
                  : 'PR 1RM: Baseline Pending'}
              </span>
            </a>
            {lastPrBanner && (
              <span
                className="inline-flex items-center gap-2 px-4 py-2 rounded-xl font-black text-sm"
                style={{ backgroundColor: 'var(--accent-primary)', color: accentTextColor }}
              >
                <Sparkles size={15} />
                <span>{lastPrBanner}</span>
              </span>
            )}
            {overloadSuggestion?.ready && (
              <button
                type="button"
                // A weight change in the shown mode: from the % asked for the shown load (setWeight's default).
                onClick={() => setWeight(overloadSuggestion.recommendedWeightLb)}
                title={overloadSuggestion.reason}
                className="inline-flex items-center gap-2 px-4 py-2 rounded-xl border font-extrabold text-sm hover:opacity-90"
                style={{
                  backgroundColor: 'var(--accent-muted)',
                  borderColor: 'var(--accent-primary)',
                  color: 'var(--accent-ink)',
                }}
              >
                <TrendingUp size={16} />
                <span>
                  {/* The bump is per arm (and so is what is sent); on a bar move it shows as the total. */}
                  +{shownWeight(overloadSuggestion.recommendedBumpLb, activeUnit, activeBar, true)}{' '}
                  {activeUnit}
                  {totalSuffix(activeBar)} Ready
                </span>
              </button>
            )}
          </div>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      if (!activeUser) return;
                      void updateUserPreferences(activeUser.id, {
                        weightUnit: activeUnit === 'LB' ? 'KG' : 'LB',
                      });
                    }}
                    className="elevated-pill py-3 px-3 rounded-xl font-mono font-bold text-sm flex items-center justify-center gap-1.5"
                  >
                    <span>Units: {activeUnit}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      if (!activeUser) return;
                      void updateUserPreferences(activeUser.id, {
                        themeMode: isLightTheme ? 'dark' : 'light',
                      });
                    }}
                    className="elevated-pill py-3 px-3 rounded-xl font-bold text-sm flex items-center justify-center gap-1.5"
                  >
                    {isLightTheme ? <Moon size={16} /> : <Sun size={16} />}
                    <span>{isLightTheme ? 'Light' : 'Dark'}</span>
                  </button>
                </div>

                <button
                  type="button"
                  onClick={() => setLiveVoiceCoachEnabled((v) => !v)}
                  className="w-full elevated-pill py-2.5 px-3 rounded-xl font-bold text-xs flex items-center justify-between"
                >
                  <span>Live Audio Coach (AirPods)</span>
                  <span style={{ color: 'var(--accent-ink)' }}>
                    {liveVoiceCoachEnabled ? 'Enabled' : 'Muted'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => setShowDemoPip(!showDemoPip)}
                  className="w-full elevated-pill py-2.5 px-3 rounded-xl font-bold text-xs flex items-center justify-between"
                >
                  <span>Form Demo Video</span>
                  <span style={{ color: 'var(--accent-ink)' }}>
                    {showDemoPip ? 'Shown' : 'Hidden'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => {
                    const next =
                      telemetryDisplayMode === 'auto'
                        ? 'always'
                        : telemetryDisplayMode === 'always'
                          ? 'off'
                          : 'auto';
                    setTelemetryDisplayMode(next);
                    if (typeof window !== 'undefined') {
                      window.localStorage.setItem('swonal_telemetry_display', next);
                    }
                  }}
                  className="w-full elevated-pill py-2.5 px-3 rounded-xl font-bold text-xs flex items-center justify-between"
                >
                  <span>VBT &amp; Symmetry Meters</span>
                  <span style={{ color: 'var(--accent-ink)' }}>
                    {telemetryDisplayMode === 'always'
                      ? 'Always'
                      : telemetryDisplayMode === 'off'
                        ? 'Off'
                        : 'During Set'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => openUtility(profileDialogRef.current)}
                  className="w-full elevated-pill py-3 px-3 rounded-xl font-bold text-sm flex items-center justify-center gap-2"
                >
                  <Palette size={17} style={{ color: 'var(--accent-ink)' }} />
                  <span>Accent Color &amp; Profiles</span>
                </button>

                <button
                  type="button"
                  onClick={openFriends}
                  className="w-full elevated-pill py-3 px-3 rounded-xl font-bold text-sm flex items-center justify-center gap-2 hover:opacity-90"
                >
                  <Users size={16} style={{ color: 'var(--accent-ink)' }} />
                  <span>Swocial</span>
                </button>

                <a
                  href="/history"
                  className="w-full elevated-pill py-3 px-3 rounded-xl font-bold text-sm flex items-center justify-center gap-2 hover:opacity-90"
                >
                  <TrendingUp size={16} style={{ color: 'var(--accent-ink)' }} />
                  <span>History &amp; PRs</span>
                </a>

                <a
                  href="/settings"
                  className="w-full py-3 px-3 rounded-xl font-black text-sm flex items-center justify-center gap-2 transition hover:opacity-95"
                  style={{
                    backgroundColor: 'var(--accent-primary)',
                    color: accentTextColor,
                  }}
                >
                  <Settings size={16} />
                  <span>Application Settings →</span>
                </a>
              </div>
            )}
          </div>

          {connectionTools}
        </div>
      </header>

      <div hidden={!!panel || libraryOpen} className="absolute inset-x-7 top-28 z-50">{motorWarning}</div>
      {/* NOTIFICATION BANNERS (QUEUED WORKOUT / SAFETY CUTOUT): over the exercise card, so they never move or cover
          the load dial and its WEIGHT OFF */}
      <div className="relative z-20 h-4 shrink-0">
        <div className="absolute inset-x-0 top-4 space-y-3">
        {safetyEvent && (
          <div
            className={`border-2 border-red-500 rounded-2xl px-6 py-4 flex items-center justify-between ${
              isLightTheme ? 'text-red-800' : 'text-red-300'
            }`}
            style={{
              background: 'linear-gradient(rgba(239, 68, 68, 0.15), rgba(239, 68, 68, 0.15)), var(--bg-canvas)',
            }}
          >
            <div className="flex items-center gap-3">
              <AlertTriangle size={28} className="text-red-400 shrink-0" />
              <div>
                <p className="text-lg font-black tracking-wide">
                  SAFETY CUTOUT TRIGGERED: {safetyEvent.reason}
                </p>
                <p className="text-sm opacity-90">
                  Resistance safely disabled
                  {safetyEvent.delta !== undefined
                    ? ` (Bar cable imbalance Δ ${safetyEvent.delta})`
                    : ''}
                  . Level the bar before re-engaging weight.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={clearSafetyEvent}
              className="px-4 py-2 rounded-xl bg-red-500/30 hover:bg-red-500/40 font-bold text-sm"
            >
              Acknowledge
            </button>
          </div>
        )}
        {sessionState.queuedWorkout && (
          <div
            className="surface-card rounded-2xl px-6 py-4 flex items-center justify-between border-2"
            style={{
              background: 'var(--bg-canvas)',
              borderColor: 'var(--accent-primary)',
              boxShadow: '0 0 28px var(--accent-glow)',
            }}
          >
            <div className="flex items-center gap-3">
              <Sparkles size={24} style={{ color: 'var(--accent-ink)' }} />
              <div>
                <p className="text-xs uppercase tracking-widest font-bold opacity-70">
                  Queued From Companion / AI Coach
                </p>
                <p className="text-xl font-extrabold">{sessionState.queuedWorkout.templateName}</p>
              </div>
            </div>
            <div className="flex items-center gap-3">
              <button
                type="button"
                onClick={() => sendWs({ type: 'clear_queued_workout' })}
                className="elevated-pill px-4 py-2.5 rounded-xl font-semibold text-sm"
              >
                Dismiss
              </button>
              <button
                type="button"
                onClick={() =>
                  void startWorkoutTemplate({
                    id: sessionState.queuedWorkout!.templateId,
                    name: sessionState.queuedWorkout!.templateName,
                    blocks: sessionState.queuedWorkout!.blocks,
                    userId: sessionState.queuedWorkout!.userId,
                  })
                }
                disabled={swonal.busy !== null}
                className="px-6 py-2.5 rounded-xl font-extrabold text-slate-950 disabled:opacity-40"
                style={{ backgroundColor: 'var(--accent-primary)' }}
              >
                Start Workout
              </button>
            </div>
          </div>
        )}
        </div>
      </div>


      {/* The lifting column retains its geometry while a sheet is open. */}
      <main className="flex-1 min-h-0 flex flex-col gap-3">
        <section aria-label="Exercise demonstration" className={`relative -mx-7 shrink-0 ${currentStep ? (largeDial ? 'h-[238px]' : 'h-[654px]') : (largeDial ? 'h-[350px]' : 'h-[790px]')}`}>
          <div className="relative z-10 mx-[70px] pt-1 min-h-[124px] max-h-[200px] overflow-y-auto">
            <div className="min-h-0 flex-1 overflow-y-auto">
              <div className="flex items-center gap-3 mb-1.5">
                <span
                  className="text-2xl font-mono font-bold uppercase text-[var(--accent-ink)] truncate"
                >
                  {activeTemplateName
                    ? activeTemplateName
                    : 'Free Lift Mode'}
                </span>
                {nextExercise && nextStep && <button className="ml-auto shrink-0 text-2xl font-bold text-[var(--accent-ink)]"
                  onClick={() => togglePanel('Preview')}>Preview ›</button>}
                {!activeTemplateName && <button className="absolute top-12 right-0 elevated-pill rounded-3xl border border-white/30 px-8 h-16 text-[28px] font-bold text-[var(--accent-ink)]"
                  onClick={() => openLibrary('exercises')}>Choose exercise ›</button>}
              </div>
              <h1 key={activeExercise?.id} className="exercise-heading pr-2 truncate font-bold leading-tight" style={{
                maxWidth: currentStep ? '100%' : '66%',
                fontSize: Math.min(60, Math.max(32, (currentStep ? 1600 : 1060) / (activeExercise?.name.length || 1))),
              }}>
                {activeExercise?.name ?? (missingExerciseId ? 'Exercise not found' : 'Select Movement')}
              </h1>
              <div className="mt-1.5 text-lg font-bold opacity-85" hidden={!!activeExercise && !currentStep?.sourceSet && !currentStep?.note && !currentStep?.targetSeconds && !sidesTag(sidesOf(activeExercise))}>
                {!activeExercise && missingExerciseId ? (
                  <span>
                    This movement was deleted or isn&apos;t in this library. Skip this step or edit the
                    routine.
                  </span>
                ) : currentStep ? (
                  <span>
                    Set {currentStep.setNumber} of {currentStep.totalSetsInItem} • Target{' '}
                    {isTimedOnly(currentStep) ? '' : currentStep.targetReps + ' reps' + sidesRepsSuffix(currentStep.targetReps, sidesOf(activeExercise))}
                    {currentStep.targetSeconds ? ' ' + currentStep.targetSeconds + ' sec' : ''}
                  </span>
                ) : (
                  <span>{activeExercise?.notes || 'Tap weight gauge or use handle click to engage'}</span>
                )}
              {currentStep?.sourceSet && <div className="text-xs opacity-80">{currentStep.sourceSet}</div>}
              {currentStep?.note && <div className="text-sm break-words max-h-16 overflow-auto">{currentStep.note}</div>}
                  </div>
            </div>

          </div>

          {activeExercise?.mediaUrl && showDemoPip && (
            <div className="absolute inset-x-0 top-24 bottom-0 overflow-hidden">
              <div className="absolute inset-0 flex items-center justify-center"
                style={{background: 'radial-gradient(ellipse at center, #25354c, #0b1320 85%)',
                  maskImage: 'linear-gradient(transparent, black 15%, black 80%, transparent)'}}>

                {/\.(mp4|webm)(\?|$)/i.test(activeExercise.mediaUrl) ? (
                  <video ref={demo} onPlay={() => setPaused(false)} onPause={() => setPaused(true)}
                    src={activeExercise.mediaUrl}
                    autoPlay
                    loop
                    muted
                    playsInline
                    className="w-full h-full object-cover"
                  />
                ) : (
                  <img
                    src={activeExercise.mediaUrl}
                    alt={`${activeExercise.name} form demo`}
                    className={`${diagram ? 'h-[76%] aspect-[4/3] object-contain mb-16' : 'w-full h-full object-cover'}`}
                    style={diagram ? {maskImage: 'radial-gradient(ellipse 50% 50%, black 82%, transparent 100%)'} : undefined}
                  />
                )}
              </div>
              <button type="button" onClick={() => {
                if (!demo.current) setShowDemoPip(false);
                else if (demo.current.paused) void demo.current.play();
                else demo.current.pause();
              }} className="absolute bottom-[148px] left-14 bg-black/70 border border-white/40 rounded-2xl h-16 px-6 text-white font-bold text-2xl">
                {paused ? '▶' : 'Ⅱ'}  Form Demo
              </button>
            </div>
          )}

          {(!activeExercise?.mediaUrl || !showDemoPip) && (
            <div className="absolute inset-x-0 bottom-[120px] flex items-center justify-center text-xl text-[var(--text-muted)]">
              {activeExercise?.mediaUrl ? <button type="button" className="elevated-pill rounded-xl px-6 min-h-14"
                onClick={() => setShowDemoPip(true)}>Show form demo</button> : 'No demo available'}
            </div>
          )}
          {restSecondsRemaining > 0 && !telemetry.weight_enabled && !largeDial && (
            <section aria-label="Rest summary" className="absolute inset-x-12 top-[202px] bottom-[228px] rounded-[30px] px-9 py-6 border border-white/20 flex flex-col justify-center gap-2"
              style={{background: 'var(--bg-surface-solid)'}}>
              <h2 className="text-[44px] font-bold">Take a breath</h2>
              <div className="text-center text-[106px] leading-tight tabular-nums font-bold">
                {Math.floor(restSecondsRemaining / 60)}:{String(restSecondsRemaining % 60).padStart(2, '0')}
              </div>
              {lastLog && <p className="text-2xl truncate">PREVIOUS SET · {lastLog.exercise?.name ?? exercises.find(ex => ex.id === lastLog.exerciseId)?.name} · {lastLog.repsCompleted} reps</p>}
              {activeExercise && <button className="text-left min-h-14 text-[27px] truncate font-bold text-[var(--accent-ink)]" onClick={() => togglePanel('Exercise setup')}>
                {currentStep ? `UP NEXT · ${activeExercise.name} · Set ${currentStep.setNumber}` : activeExercise.name} · Review setup ›
              </button>}
            </section>
          )}
        {/* 4. Live Symmetry & VBT while lifting, the rest timer between sets, until the weight is on again (it still counts). The
            room is always kept. */}
        <div className="absolute inset-x-[76px] bottom-3 h-24 z-10">
          {restSecondsRemaining > 0 && !(telemetry.weight_enabled && telemetryDisplayMode !== 'off') ? (
            <div
              className="h-full px-5 rounded-3xl surface-card border-2 flex items-center justify-evenly gap-3"
              style={{
                borderColor: 'var(--accent-primary)',
                boxShadow: '0 0 36px var(--accent-glow)',
              }}
            >
              <span className="text-2xl font-bold opacity-70" aria-label="Rest Timer">
                {telemetry.weight_enabled || largeDial ? `${restSecondsRemaining}s` : pausedRest ? 'REST PAUSED' : 'REST REMAINING'}
              </span>
              {recentFriendTicker && (
                <div className="hidden lg:flex items-center gap-2 max-w-[280px] px-3.5 py-2 rounded-2xl elevated-pill text-xs font-bold truncate">
                  <span className="text-sm">🔥</span>
                  <span className="truncate">{recentFriendTicker}</span>
                </div>
              )}
              <div className="flex items-center gap-3 [&>button]:text-2xl [&>button]:h-16">
                <button type="button" className="elevated-pill min-h-12 px-5 rounded-xl" onClick={toggleRestPause}>{pausedRest?'Resume':'Pause'}</button>
                <button
                  type="button"
                  onClick={() => extendRestTimer(15)}
                  className="elevated-pill px-5 py-3 rounded-xl font-bold text-base"
                >
                  +15s
                </button>
                <button
                  type="button"
                  onClick={skipRestTimer}
                  className="px-5 py-3 rounded-xl font-bold text-base flex items-center gap-1.5"
                  style={{ backgroundColor: 'var(--accent-primary)', color: accentTextColor }}
                >
                  <SkipForward size={18} />
                  <span>Skip rest</span>
                </button>
              </div>
            </div>
          ) : (
            telemetryDisplayMode !== 'off' &&
            (showMetrics || vbtMetrics.fatigueAlert || symmetryMetrics.status === 'critical' ? (
            <section
              className="h-full rounded-3xl px-6 py-3 border grid grid-cols-2 gap-6 divide-x"
              style={{
                backgroundColor: 'var(--bg-surface-solid)',
                borderColor: 'var(--border-subtle)',
              }}
            >
              <button className="space-y-1.5 pr-2" onClick={() => setShowMetrics(false)} aria-label="Collapse metrics">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <Scale size={18} style={{ color: 'var(--accent-ink)' }} />
                    <h3 className="font-black text-sm uppercase tracking-wider">
                      Form Symmetry &amp; Balance
                    </h3>
                  </div>
                  <span
                    className={`px-2.5 py-0.5 rounded-full text-xs font-mono font-black ${
                      symmetryMetrics.status === 'critical'
                        ? 'bg-red-500/20 text-red-400'
                        : symmetryMetrics.status === 'drift'
                          ? 'bg-amber-500/20 text-amber-400'
                          : ''
                    }`}
                    style={
                      symmetryMetrics.status === 'balanced'
                        ? {
                            backgroundColor: 'var(--accent-muted)',
                            color: 'var(--accent-ink)',
                          }
                        : undefined
                    }
                  >
                    {symmetryMetrics.status.toUpperCase()} • Δ {symmetryMetrics.positionDelta.toFixed(1)}
                  </span>
                </div>
                <div className="relative h-5 flex items-center">
                  {/* Center notch tick */}
                  <div
                    className="absolute left-1/2 -translate-x-1/2 top-0 bottom-0 w-0.5 z-0 rounded-full"
                    style={{
                      backgroundColor: isLightTheme
                        ? 'rgba(15, 23, 42, 0.25)'
                        : 'rgba(255, 255, 255, 0.25)',
                    }}
                  />
                  <div className="relative w-full h-3.5 rounded-full elevated-pill overflow-hidden">
                    <div
                      className="absolute top-0.5 bottom-0.5 w-6 rounded-full transition-all duration-75 z-10"
                      style={{
                        left: `calc(${Math.max(4, Math.min(92, 50 + symmetryMetrics.signedBalance * 1.1))}% - 12px)`,
                        backgroundColor:
                          symmetryMetrics.status === 'critical'
                            ? '#EF4444'
                            : symmetryMetrics.status === 'drift'
                              ? '#F59E0B'
                              : 'var(--accent-primary)',
                      }}
                    />
                  </div>
                </div>
                <div className="flex items-center justify-between text-xs font-mono tabular-nums font-bold opacity-75">
                  <span>L {symmetryMetrics.leftLoadPct}%</span>
                  <span>Centered Bar Target</span>
                  <span>R {symmetryMetrics.rightLoadPct}%</span>
                </div>
              </button>

              {/* 2. Velocity-Based Training (VBT) & Auto-Regulation */}
              <div className="space-y-1.5 pl-6">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <Gauge size={18} style={{ color: 'var(--accent-ink)' }} />
                    <h3 className="font-black text-sm uppercase tracking-wider">
                      Velocity &amp; Fatigue (VBT)
                    </h3>
                  </div>
                  {vbtMetrics.fatigueAlert ? (
                    <button
                      type="button"
                      onClick={() => setWeightMode('spotter')}
                      className={`px-3 py-1 rounded-xl border text-xs font-black flex items-center gap-1 ${
                        isLightTheme
                          ? 'bg-amber-500/20 border-amber-600/50 text-amber-900'
                          : 'bg-amber-500/25 border-amber-400/50 text-amber-300'
                      }`}
                    >
                      <Zap size={14} />
                      <span>Enable Spotter</span>
                    </button>
                  ) : (
                    <span className="font-mono tabular-nums text-xs font-bold opacity-75">
                      Peak {formatVelocity(vbtMetrics.peakSetVelocity, activeUnit).value}{' '}
                      {formatVelocity(vbtMetrics.peakSetVelocity, activeUnit).unitLabel}
                    </span>
                  )}
                </div>
                <div className="flex items-baseline justify-between font-mono tabular-nums">
                  <span className="text-2xl font-black">
                    {formatVelocity(vbtMetrics.currentVelocity, activeUnit).value}{' '}
                    <span className="text-xs font-bold opacity-70">
                      {formatVelocity(vbtMetrics.currentVelocity, activeUnit).unitLabel}
                    </span>
                  </span>
                  <span
                    className={`text-base font-black ${
                      vbtMetrics.velocityDropPct >= 25 ? 'text-amber-400' : ''
                    }`}
                    style={
                      vbtMetrics.velocityDropPct < 25
                        ? { color: 'var(--accent-ink)' }
                        : undefined
                    }
                  >
                    -{vbtMetrics.velocityDropPct.toFixed(0)}% Velocity Drop
                  </span>
                </div>
                <div className="relative h-3.5 rounded-full elevated-pill overflow-hidden">
                  <div
                    className="h-full rounded-full transition-all duration-75"
                    style={{
                      width: `${
                        vbtMetrics.currentVelocity >= 0.5
                          ? Math.min(
                              100,
                              (vbtMetrics.currentVelocity /
                                Math.max(vbtMetrics.peakSetVelocity, 60)) *
                                100
                            )
                          : Math.min(100, vbtMetrics.velocityDropPct * 2)
                      }%`,
                      background:
                        'linear-gradient(90deg, var(--accent-primary) 0%, #F59E0B 60%, #EF4444 100%)',
                    }}
                  />
                  {/* 5-segment gauge dividers */}
                  <div className="absolute inset-0 grid grid-cols-5 pointer-events-none">
                    <div className="border-r border-black/35" />
                    <div className="border-r border-black/35" />
                    <div className="border-r border-black/35" />
                    <div className="border-r border-black/35" />
                    <div />
                  </div>
                </div>
              </div>
            </section>
            ) : (
              <button className="w-full h-full grid grid-cols-3 rounded-[30px] border-2 border-white/25 items-center font-mono backdrop-blur-md"
                style={{background: 'color-mix(in srgb, var(--bg-surface-solid) 60%, transparent)'}}
                onClick={() => setShowMetrics(true)} aria-label="Performance details">
                {[vbtMetrics.currentVelocity, vbtMetrics.peakSetVelocity].map((speed, i) => {
                  const {value, unitLabel} = formatVelocity(speed, activeUnit);
                  return (
                    <span key={i} className="relative after:absolute after:right-0 after:top-1/2 after:-translate-y-1/2 after:h-[52px] after:w-[2px] after:bg-current after:opacity-[0.36]">
                      <span className="block text-[28px] leading-10 font-bold">{value} {unitLabel}</span>
                      <span className="block text-[21px] leading-8 opacity-75">{i ? 'PEAK' : 'VELOCITY'}</span>
                    </span>
                  );
                })}
                <span>
                  <span className="block text-[32px] leading-10 font-bold text-[var(--accent-ink)]">{vbtMetrics.velocityDropPct.toFixed(0)}%</span>
                  <span className="block text-[21px] leading-8 opacity-75">FATIGUE</span>
                </span>
              </button>
            ))
          )}
        </div>
        </section>
          {panel && !telemetry.weight_enabled && !safetyEvent && (
            <div className="absolute inset-0 z-40 grid place-items-center bg-black/60" onClick={() => setPanel(null)}>
              <div ref={sheetRef} tabIndex={-1} role="dialog" aria-modal="true" aria-label={panel} className="workout-sheet w-[964px] max-h-[86%] rounded-[30px] border-2 p-7 overflow-y-auto"
                style={{ background: 'color-mix(in srgb, var(--bg-canvas) 86%, #668ab0)', borderColor: 'color-mix(in srgb, var(--text-muted) 35%, transparent)' }}
                onClick={event => event.stopPropagation()}>
                <div className="flex justify-between items-center mb-7">
                  <h2 className="font-bold text-[40px]">{panel === 'Preview' ? 'Up next' : panel}</h2>
                  <button className="ml-auto mr-6 p-4 text-2xl text-red-300" onClick={() => setWeightEnabled(false)}>WEIGHT OFF</button>
                  <button aria-label="Close" onClick={() => setPanel(null)} className="size-16 elevated-pill rounded-2xl text-4xl">×</button>
                </div>
              {motorWarning}
              {panel === 'Preview' && nextExercise && nextStep &&
                <UpcomingMovement exercise={nextExercise} step={nextStep}/>}
              {panel === 'Edit reps' && <div className="flex items-center justify-center gap-16 text-6xl font-bold">
                <button className="elevated-pill size-28 rounded-3xl" aria-label="Subtract rep" disabled={!draftReps} onClick={() => setDraftReps(n => n - 1)}>−</button>
                <output>{draftReps}</output>
                <button className="elevated-pill size-28 rounded-3xl" aria-label="Add rep" disabled={draftReps >= MAX_LOGGED_REPS} onClick={() => setDraftReps(n => n + 1)}>+</button>
              </div>}
              {panel === 'Quick controls' && <div className="workout-tools flex flex-col gap-4">
                <label className="p-6 text-3xl font-bold elevated-pill rounded-3xl">
                  Speaker volume <span className="float-right opacity-75">{musicState.volumePct ?? 75}%</span>
                  <input className="block w-full my-8 h-4 accent-[var(--accent-primary)]" type="range" min="0" max="100" value={musicState.volumePct ?? 75}
                    onChange={e => void setMusicVolume(Number(e.target.value))} />
                </label>
                <button disabled={telemetry.weight_enabled || !!safetyEvent || !!swonal.motorNotice} onClick={openMusic} aria-label="Open Music & Speakers">
                  <Play/><span>Media<small>{musicState.isPlaying && musicState.trackName || 'Playback & source'}</small></span>
                </button>
                <button onClick={toggleVoiceListening} aria-pressed={isListening}>
                  <Mic/><span>Voice<small>{isListening ? 'Listening · Tap to stop' : 'Microphone'}</small></span>
                </button>
                <button onClick={() => openUtility(qrDialogRef.current)}>
                  <QrCode/><span>Phone<small>Connect companion</small></span>
                </button>
                <WorkInControl users={users} activeUser={activeUser} sessionState={sessionState}
                  weightEnabled={telemetry.weight_enabled} accentTextColor={accentTextColor} onChange={togglePartnerMode} />
                <button onClick={() => { if (!libraryEngaged.current && !telemetry.weight_enabled && !safetyEvent) { setPanel(null); setShowQuickSettings(true); } }}>
                  <Settings/><span>Settings<small>Device & preferences</small></span>
                </button>
            {sessionState.activeSessionId && (
              <button
                type="button"
                onClick={() => openSession(true)}
                disabled={swonal.busy !== null}
                className="min-h-[64px] px-5 py-4 rounded-2xl elevated-pill font-bold text-base hover:opacity-90 transition disabled:opacity-40"
              >
                Finish Workout
              </button>
            )}
              </div>}
              {panel === 'Adjust resistance' && (
                <div className="text-center text-2xl font-bold">
                  <p className="opacity-70">TARGET {unitLabel(activeUnit, activeBar)}{!activeBar && ' PER SIDE'}</p>
                  <button aria-label="Enter exact weight" className="tabular-nums text-[126px] leading-none my-10" onClick={() => {
                    setPanel(null);
                    if (libraryEngaged.current || telemetry.weight_enabled || safetyEvent) return;
                    const currentShown =
                      activeUnit === 'KG'
                        ? shownWeight(draftWeight, activeUnit, activeBar).toFixed(1).replace(/\.0$/, '')
                        : String(Math.round(shownWeight(draftWeight, activeUnit, activeBar)));
                    setWeightInputDraft(currentShown);
                    setWeightReplaceNext(true);
                    setWeightKeypadBar(activeBar);
                    setWeightKeypadNotice(null);
                    weightDialogRef.current?.showModal();
                  }}>{shownWeight(draftWeight, activeUnit, activeBar)}</button>
                  <div className="grid grid-cols-2 gap-4">
                    {[-stepLarge, stepLarge, -stepSmall, stepSmall].map(delta => (
                      <button key={delta} className="elevated-pill rounded-2xl h-20 text-3xl border border-white/20"
                        onClick={() => setDraftWeight(value => stepPerArm(value, delta, activeUnit, activeBar))}>
                        {delta > 0 ? '+' : ''}{delta}
                      </button>
                    ))}
                  </div>
                  <p className="mt-6 mb-12 opacity-70">Weight off · {activeBar
                    ? barRangeLabel(activeUnit, { minLb: MIN_WEIGHT_LB, maxLb: motorTopLb(machineMaxLb) })
                    : `${formatDisplayWeight(MIN_WEIGHT_LB, activeUnit)}–${formatDisplayWeight(motorTopLb(machineMaxLb), activeUnit)} ${activeUnit} per side`}</p>
                </div>
              )}
              {panel === 'Exercise setup' && (
        <section className="space-y-4">
          <p className="text-2xl">{activeExercise?.notes}</p>
          <div className="min-w-0 flex flex-col gap-3">
            {/* Arm Position Guide Badge + H/R/A Info Bubble */}
            {activeExercise && (
              <div className="relative w-full flex-1 flex">
                <div
                  role="button"
                  tabIndex={0}
                  onClick={() => void alignMockArmsToExercise(activeExercise)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      e.preventDefault();
                      void alignMockArmsToExercise(activeExercise);
                    }
                  }}
                  title={armsAligned ? 'Arms aligned — tap to re-verify' : 'Tap to sync arms to recommended position'}
                  className={`w-full px-4 py-2.5 rounded-2xl border text-sm font-mono font-bold flex items-center justify-center gap-2 cursor-pointer hover:opacity-90 whitespace-nowrap ${
                    armsAligned
                      ? ''
                      : isLightTheme
                        ? 'bg-amber-500/15 border-amber-600/45 text-amber-900'
                        : 'bg-amber-500/15 border-amber-500/40 text-amber-400'
                  }`}
                  style={
                    armsAligned
                      ? {
                          backgroundColor: 'var(--accent-muted)',
                          borderColor: 'var(--accent-ink)',
                          color: 'var(--accent-ink)',
                        }
                      : undefined
                  }
                >
                  <div className="flex w-full flex-col items-center gap-1.5">
                    <span className="flex items-center gap-2">
                      <CheckCircle2 size={18} />
                      ARMS {armsAligned ? 'ALIGNED' : 'ADJUST'} • {activeAccessory ?? activeExercise.accessory}
                    </span>
                    <span className="text-3xl font-black">{formatArmTarget(activeExercise)}</span>
                    <ArmGuidePair exercise={activeExercise} arms={liveArms}/>
                  </div>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      setShowArmInfo((v) => !v);
                    }}
                    aria-label="Explain Arm Position Codes"
                    className={`absolute right-0 top-0 min-w-12 min-h-12 flex items-center justify-center bg-transparent border-0 rounded-full opacity-80 hover:opacity-100 transition ${
                      isLightTheme ? 'hover:bg-black/10' : 'hover:bg-white/10'
                    }`}
                  >
                    <Info size={16} />
                  </button>
                </div>
                {showArmInfo && (
                  <div
                    className="absolute left-0 top-full mt-2 w-80 rounded-2xl p-4 shadow-2xl border text-xs space-y-1.5 z-40"
                    style={{
                      backgroundColor: 'var(--bg-surface-solid)',
                      borderColor: 'var(--border-top-highlight)',
                    }}
                  >
                    <div className="flex items-center justify-between font-bold uppercase tracking-wider opacity-75">
                      <span>Arm Position Guide</span>
                      <button type="button" onClick={() => setShowArmInfo(false)}>
                        <X size={14} />
                      </button>
                    </div>
                    <p><strong>H (Height):</strong> Vertical rail notch (1 bottom – 9 top)</p>
                    <p><strong>R (Rotation):</strong> Arm swing latch (2 – 6; 1 = stowed)</p>
                    <p><strong>A (Angle):</strong> Arm tilt (1 pointing down – 5 pointing up; 0 = folded)</p>
                    <p className="opacity-70">A range like R4–5 means any of those positions works.</p>
                  </div>
                )}
              </div>
            )}

            {/* Consolidated Attachment Selector */}
            <div className="w-full grid grid-cols-4 gap-2">
              {ATTACHMENT_BUTTONS.map((acc) => {
                const active = telemetry.accessory === acc;
                return (
                  <button
                    key={acc}
                    type="button"
                    onClick={() => setAccessory(acc)}
                    className={`min-h-14 px-2 rounded-xl font-mono text-xs font-black text-center ${
                      active ? 'border-2' : 'elevated-pill opacity-75 hover:opacity-100'
                    }`}
                    style={
                      active
                        ? {
                            borderColor: 'var(--accent-ink)',
                            backgroundColor: 'var(--accent-muted)',
                            color: 'var(--accent-ink)',
                          }
                        : undefined
                    }
                  >
                    {accessoryLabel(acc, { short: true })}
                  </button>
                );
              })}
            </div>

            {/* Extra load of the weight mode; its room is kept inside the fixed height, so a mode change moves nothing */}
            {modeSupportsModifier(telemetry.profile_mode) && (
              <div className="w-full flex items-center justify-between gap-2 text-sm">
                <span className="font-bold uppercase tracking-wider opacity-75">
                  {liveModeLabel(telemetry.profile_mode)} Extra Load
                </span>
                <div className="flex items-center gap-3 font-mono tabular-nums font-black shrink-0">
                  {[-5, 5].map((delta) => (
                    <button
                      key={delta}
                      type="button"
                      onClick={() => {
                        const nextPct = liveModifierPctStep(telemetry.profile_mode, telemetry.modifier_pct, delta);
                        if (nextPct === null) return;
                        setWeight(telemetry.target_weight_lb, telemetry.profile_mode, nextPct);
                      }}
                      aria-label={delta < 0 ? 'Less extra load' : 'More extra load'}
                      className={`elevated-pill min-w-16 min-h-12 rounded-xl hover:opacity-85 ${delta > 0 ? 'order-last' : ''}`}
                    >
                      {delta > 0 ? '+' : '-'}5%
                    </button>
                  ))}
                  <span style={{ color: 'var(--accent-ink)' }}>+{telemetry.modifier_pct}%</span>
                </div>
              </div>
            )}
          </div>

          {experimentalModesEnabled && (
            <div className="flex items-center gap-2 overflow-x-auto pb-1">
              <span className="shrink-0 px-2 py-1 rounded-lg text-[10px] font-black uppercase tracking-wider bg-amber-500/20 text-amber-400 border border-amber-500/40">
                EXP
              </span>
              {EXPERIMENTAL_DYNAMIC_MODES.map((m) => {
                const active = telemetry.profile_mode === m.id;
                return (
                  <button
                    key={m.id}
                    type="button"
                    title={m.description}
                    onClick={() => setWeight(telemetry.target_weight_lb, m.id, m.defaultPct)}
                    className={`shrink-0 py-2.5 px-3.5 rounded-xl font-extrabold text-xs transition ${
                      active ? '' : 'elevated-pill opacity-85 hover:opacity-100 border border-amber-500/30'
                    }`}
                    style={
                      active
                        ? {
                            backgroundColor: 'var(--accent-primary)',
                            color: accentTextColor,
                            boxShadow: '0 0 14px var(--accent-glow)',
                          }
                        : undefined
                    }
                  >
                    {m.label}
                    {active && telemetry.modifier_pct > 0 ? ` (+${telemetry.modifier_pct}%)` : ''}
                  </button>
                );
              })}
            </div>
          )}
        </section>

              )}
              {panel === 'Resistance & assist' && (
                <div className="flex flex-col gap-4">
                  <h3 className="text-2xl font-bold opacity-70">RESISTANCE MODE · CHOOSE ONE</h3>
                  {MODE_PILLS.map((id, index) => {
                    const active = isPillLit(draftMode.mode, id);
                    const assist = isAssistMode(id);
                    return <React.Fragment key={id}>
                      {id === 'spotter' && <h3 className="mt-4 text-2xl font-bold opacity-70">ASSIST MODES {assistAdds ? '' : '· Replaces mode'}</h3>}
                      <button aria-pressed={active} className="flex items-center gap-6 rounded-2xl h-[105px] px-5 text-left border-2"
                        style={{borderColor: assist ? 'transparent' : active ? 'var(--accent-primary)' : 'var(--border-subtle)', background: assist ? 'transparent' : active ? 'var(--accent-muted)' : 'var(--bg-elevated)'}}
                        onClick={() => setDraftMode(prev => pillModePick(prev.mode, prev.modifierPct,
                          assist && active && !assistAdds ? 'standard' : id, assistAdds))}>
                        {!assist && <span className={active ? 'text-5xl text-[var(--accent-ink)]' : 'text-5xl text-[var(--text-muted)]'}>{active ? '◉' : '○'}</span>}
                        <span className="flex-1 text-[32px] leading-tight font-bold">{modeLabel(id)}
                          <span className="block text-2xl font-normal mt-1 opacity-70">{['Constant resistance','Heavier on lowering','Progressive resistance','Adaptive resistance','Help when needed','Reduce load as you fatigue'][index]}</span>
                        </span>
                        {assist && <span className="rounded-full w-28 p-1.5" style={{background: active ? 'var(--accent-primary)' : '#394758'}}>
                          <span className={`block rounded-full size-11 bg-white ${active ? 'ml-auto' : ''}`} />
                        </span>}
                      </button>
                    </React.Fragment>;
                  })}
                </div>
              )}
              <button className="w-full rounded-2xl h-24 mt-8 font-bold text-3xl" style={{background:'var(--accent-primary)', color:accentTextColor}}
                onClick={() => {
                  if (libraryEngaged.current || telemetry.weight_enabled || safetyEvent) return;
                  if (panel === 'Edit reps' && editReps.current?.()) setEdited({ reps: draftReps, current: editReps.current });
                  if (panel === 'Adjust resistance' && draftWeight !== telemetry.target_weight_lb) setWeight(draftWeight);
                  if (panel === 'Resistance & assist' && draftMode.mode !== telemetry.profile_mode)
                    setWeight(telemetry.target_weight_lb, draftMode.mode, draftMode.modifierPct);
                  setPanel(null);
                }}>
                {panel === 'Edit reps' ? 'Confirm' : panel === 'Adjust resistance' ? 'Set resistance' : panel === 'Resistance & assist' ? 'Apply ' + modeLabel(draftMode.mode) : 'Done'}
              </button>
              </div>
            </div>
          )}
        <div className="flex items-center justify-between mx-10 h-20 shrink-0 text-[27px] font-bold">
          <span className="text-2xl font-mono text-[var(--text-muted)]">MODE</span>
          <div className="flex rounded-full border border-white/15 bg-black/10">
            <button className="min-w-52 px-4 h-16 border-2 border-[var(--accent-ink)] bg-[var(--accent-muted)] rounded-full" onClick={() => togglePanel('Resistance & assist')}>
              {liveModeLabel(weightPart(telemetry.profile_mode))} {telemetry.modifier_pct > 0 && `· ${telemetry.modifier_pct}%`}
            </button>
            <button className="px-9 h-16" onClick={() => togglePanel('Resistance & assist')}>
              {assistPart(telemetry.profile_mode) ? modeLabel(assistPart(telemetry.profile_mode)!) + ' ●' : <span className="opacity-75">Spotter</span>}
            </button>
          </div>
          <span className="w-0.5 h-16 bg-current opacity-30" />
          <button className="elevated-pill rounded-full h-[68px] px-6 flex items-center justify-center gap-4 min-w-[370px] max-w-[44%] border border-white/25" onClick={() => togglePanel('Exercise setup')}>
            <Dumbbell className="text-[var(--accent-ink)] shrink-0" size={32}/>
            <span className="truncate">{activeExercise ? `${armsAligned ? '' : 'Check · '}${(activeAccessory ?? activeExercise.accessory).toLowerCase().replace(/_/g, ' ').replace(/^./, c => c.toUpperCase())} · ${formatArmTarget(activeExercise)}` : 'Setup'}</span>
            <ChevronRight size={30} className="text-[var(--accent-ink)] shrink-0"/>
          </button>
        </div>
        {/* Central 520px Weight Dial flanked closely by Left/Right Cable ROM Bars */}
        <section className={`relative flex flex-col items-center justify-center shrink-0 ${largeDial ? (currentStep ? 'h-[916px]' : 'h-[940px]') : 'h-[500px]'}`}>

          {/* Flanking ROM Bars + 520px Dial Row */}
          <div className={`flex items-center justify-center ${largeDial ? 'gap-0' : 'gap-[60px]'}`}>
            {/* Left Cable ROM & Velocity Bar */}
            <KioskCableBar
              largeDial={largeDial}
              side="left"
              exercise={armTarget}
              arms={liveArms}
              showGuides={showGuides}
              onToggleGuides={() => chooseGuide(!showGuides)}
              label="LEFT"
              activeUnit={activeUnit}
              initialCable={telemetry.left_cable}
              subscribeLiveTelemetry={subscribeLiveTelemetry}
            />

            {/* 520px Interactive SVG Weight Gauge & Tap Target */}
            <div className={`relative shrink-0 flex items-center justify-center ${largeDial ? 'scale-150 mx-[130px]' : ''}`}>
              <div
                aria-hidden="true"
                className={`absolute w-[640px] h-[640px] rounded-full pointer-events-none transition-all duration-500 ${
                  telemetry.weight_enabled ? 'opacity-95 scale-105' : 'opacity-25 scale-100'
                }`}
                style={{
                  background: 'radial-gradient(circle, var(--accent-glow) 0%, transparent 66%)',
                }}
              />
              <svg className="w-[520px] h-[520px] -rotate-90" viewBox="0 0 620 620">
                <circle
                  cx="310"
                  cy="310"
                  r={radius}
                  stroke="var(--text-muted)" opacity=".24"
                  strokeWidth="26"
                  fill="transparent"
                />
                {/* Concentric Compass / Load-Cell Tick Ring */}
                <DialTickRing enabled={telemetry.weight_enabled} />
                <circle
                  cx="310"
                  cy="310"
                  r={radius}
                  stroke="var(--accent-primary)"
                  strokeWidth="21"
                  strokeDasharray={circumference}
                  strokeDashoffset={strokeDashoffset}
                  strokeLinecap="butt"
                  fill="transparent"
                  className="transition-all duration-100"
                />
              </svg>

              <button
                type="button"
                disabled={!!panel && !telemetry.weight_enabled}
                onClick={toggleWeight}
                aria-label="Toggle Weight Resistance"
                className={`absolute w-[400px] h-[400px] rounded-full flex flex-col items-center justify-center transition-all duration-300 border-4 ${
                  telemetry.weight_enabled ? 'accent-glow-ring scale-[1.02]' : 'surface-card'
                }`}
                style={{
                  borderColor: telemetry.weight_enabled
                    ? 'var(--accent-primary)'
                    : 'var(--border-subtle)',
                  background: telemetry.weight_enabled
                    ? 'radial-gradient(circle at 50% 35%, var(--accent-muted) 0%, var(--bg-surface-solid) 100%)'
                    : 'var(--bg-dial-idle)',
                  boxShadow: telemetry.weight_enabled
                    ? undefined
                    : 'inset 0 1px 0 rgba(255,255,255,0.09), inset 0 -10px 28px rgba(0,0,0,0.35)',
                }}
              >
                {telemetryDisplayMode !== 'off' && <>
                  <svg aria-hidden="true" className="absolute top-6 w-40 h-12 pointer-events-none" viewBox="0 0 160 48">
                    <path d="M 6 40 A 105 105 0 0 1 154 40" stroke="var(--text-muted)" opacity=".45" strokeWidth="5" fill="none" strokeLinecap="round" />
                    <g transform={`rotate(${balanceAngle(symmetryMetrics.signedBalance)} 80 115)`} fill="var(--accent-ink)">
                      <path d="M 57 12.5 A 105 105 0 0 1 103 12.5" stroke="var(--accent-ink)" strokeWidth="5" fill="none" strokeLinecap="round" />
                      <circle cx="80" cy="10" r="7" />
                    </g>
                  </svg>
                  <span className="font-mono text-2xl text-[var(--accent-ink)] font-bold mt-12">
                    {symmetryMetrics.status.toUpperCase()} · Δ {symmetryMetrics.positionDelta.toFixed(1)}
                  </span>
                </>}
                <span
                  role="button"
                  tabIndex={0}
                  title="Tap to enter exact weight"
                  onClick={(e) => {
                    e.stopPropagation();
                    togglePanel('Adjust resistance');
                  }}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      e.preventDefault();
                      e.stopPropagation();
                      togglePanel('Adjust resistance');
                    }
                  }}
                  className="tabular-nums text-[112px] leading-none font-bold tracking-tight hover:opacity-80 cursor-pointer select-none"
                >
                  {activeUnit === 'KG'
                    ? displayWeight.toFixed(1).replace(/\.0$/, '')
                    : Math.round(displayWeight)}
                </span>
                <span className="text-2xl font-mono uppercase font-bold opacity-75 mt-1">
                  {dialUnitLabel(telemetry.weight_enabled, activeUnit, activeBar)}
                </span>
                <div
                  className={`mt-4 px-10 py-3 rounded-full font-bold text-[26px] uppercase border-2 shadow-lg transition ${
                    telemetry.weight_enabled ? 'animate-pulse' : 'elevated-pill'
                  }`}
                  style={
                    telemetry.weight_enabled
                      ? {
                          backgroundColor: 'var(--accent-primary)',
                          borderColor: 'var(--accent-primary)',
                          color: accentTextColor,
                        }
                      : { borderColor: 'var(--text-muted)' }
                  }
                >
                  {telemetry.weight_enabled ? 'WEIGHT ON' : 'WEIGHT OFF'}
                </div>
              </button>

            </div>

            {/* Right Cable ROM & Velocity Bar */}
            <KioskCableBar
              largeDial={largeDial}
              side="right"
              exercise={armTarget}
              arms={liveArms}
              showGuides={showGuides}
              onToggleGuides={() => chooseGuide(!showGuides)}
              label="RIGHT"
              activeUnit={activeUnit}
              initialCable={telemetry.right_cable}
              subscribeLiveTelemetry={subscribeLiveTelemetry}
            />
          </div>

        </section>

        {currentStep && <div className="flex justify-center items-center gap-6 text-[28px] h-12 shrink-0 font-mono font-bold">
          <button aria-label="Previous step" className="size-16" onClick={() => stepRoutine(-1)} disabled={swonal.busy !== null}><ChevronLeft size={32}/></button>
          SET {currentStep.setNumber} OF {currentStep.totalSetsInItem}
          <button aria-label="Next step" className="size-16" onClick={() => stepRoutine(1)} disabled={swonal.busy !== null}><ChevronRight size={32}/></button>
        </div>}
        {/* 3. Set: completed reps and logging */}
        <section className="mx-6 h-[116px] shrink-0 flex items-center gap-5">
          <div className="workout-tile rounded-3xl px-6 h-full min-w-[334px] flex items-center gap-5">
            {!isTimedOnly(currentStep) && (
              <button className="flex flex-1 items-center justify-between gap-5 text-left" aria-label="Edit reps"
                disabled={telemetry.weight_enabled || !!swonal.busy} onClick={() => togglePanel('Edit reps')}>
                <div>
                  <p className="text-[22px] leading-6 font-bold opacity-70">REPS</p>
                  <p className="tabular-nums text-[54px] leading-none font-bold">{edited?.current() ? edited.reps : setRepCount}{currentStep && ` / ${currentStep.targetReps}`}</p>
                </div>
                <Pencil className="text-[var(--accent-ink)]" size={34} />
              </button>
            )}
            {!!currentStep?.targetSeconds && (
              <ProgramInterval interval={swonal.interval} resting={restSecondsRemaining > 0} />
            )}
          </div>
          <div className="flex flex-1 h-full items-center gap-3">
            <button
              type="button"
              onClick={() => {
                if (!edited) void completeSet();
                else if (edited.current()) void swonal.completeEditedSet(edited.reps);
                else setEdited(null);
              }}
              disabled={!activeExercise || swonal.busy !== null}
              title={activeExercise ? undefined : 'No exercise to log this set against'}
              className="h-full flex-1 px-6 py-4 rounded-3xl font-bold text-[34px] transition hover:scale-[1.02] disabled:opacity-40 disabled:hover:scale-100"
              style={{
                backgroundColor: 'var(--accent-primary)',
                color: accentTextColor,

              }}
            >
              Complete &amp; Log Set
            </button>

          </div>
        </section>

        {currentStep ? (
          <WorkoutProgress steps={routineSteps} index={currentStepIdx} exercises={exercises}
            logs={myLogs ?? []} accentText={accentTextColor}
            preview={nextExercise && nextStep ? () => togglePanel('Preview') : undefined}/>
        ) : (
          <div className="workout-tile rounded-3xl mx-6 px-6 h-[86px] shrink-0 flex items-center gap-6 mt-3">
            <div>
              <span className="block text-[22px] leading-6 uppercase font-bold opacity-70">Session history</span>
              <strong className="block text-[29px] leading-8 truncate">
                {logCount == null ? 'Current session' : `${logCount} logged set${logCount === 1 ? '' : 's'}`}
              </strong>
            </div>
            <button onClick={()=>openSession()} className="ml-auto text-[var(--accent-ink)] text-[27px] font-bold">View log ›</button>
          </div>
        )}

        <footer className="workout-tile mx-4 flex items-center justify-between px-6 h-[76px] shrink-0 rounded-3xl font-bold text-[27px] mt-auto text-[var(--accent-ink)]">
          <span className="text-[var(--text-muted)] text-[23px]"><span className={daemonConnected && wsConnected ? 'text-emerald-400' : 'text-amber-400'}>●</span> {daemonConnected && wsConnected ? 'Device ready' : 'Trainer disconnected'}</span>
          {currentStep && <div className="flex items-center gap-6 text-[24px] text-[var(--text-primary)]">
            <button className="flex items-center gap-3 h-16" disabled={telemetry.weight_enabled || !!safetyEvent || !!swonal.motorNotice} onClick={openMusic}>
              <Volume2 size={28} className="text-[var(--accent-ink)]" />{musicState.volumePct ?? 75}% · Media
            </button>
            <button className="h-16" onClick={toggleVoiceListening} aria-pressed={isListening}>{isListening ? 'Listening' : 'Voice'}</button>
          </div>}
          <button type="button" className="h-full" onClick={() => togglePanel('Quick controls')}>Quick controls  ⌃</button>
        </footer>
        {/* 6. Voice: what was heard, then the coach (shown only when an AI provider is configured in Settings) */}
        <div className="absolute z-10 top-[320px] mx-12 inset-x-0 max-h-[320px] overflow-y-auto space-y-3 empty:hidden">
        {(isListening || voiceToast) && (
          <div
            className="surface-card rounded-2xl px-6 py-3.5 flex items-center justify-between gap-4 border"
            style={{
              borderColor: isListening ? '#EF4444' : 'var(--accent-primary)',
              boxShadow: isListening
                ? '0 0 24px rgba(239, 68, 68, 0.25)'
                : '0 0 20px var(--accent-glow)',
            }}
          >
            <div className="flex items-center gap-3 min-w-0 flex-1">
              <div
                className={`w-10 h-10 rounded-xl flex items-center justify-center shrink-0 ${
                  isListening ? 'bg-red-500 text-white animate-pulse' : ''
                }`}
                style={
                  !isListening
                    ? { backgroundColor: 'var(--accent-primary)', color: accentTextColor }
                    : undefined
                }
              >
                <Mic size={20} />
              </div>
              <div className="min-w-0 flex-1">
                <div className="flex items-center gap-2">
                  <span className="text-xs uppercase tracking-widest font-black opacity-80">
                    {isListening ? 'AirPods Hands-Free Listening' : 'Voice Coach Executed'}
                  </span>
                  {voiceToast?.actionLabel && (
                    <span
                      className="px-2.5 py-0.5 rounded-full text-[11px] font-mono font-black"
                      style={{
                        backgroundColor: 'var(--accent-muted)',
                        color: 'var(--accent-ink)',
                      }}
                    >
                      {voiceToast.actionLabel}
                    </span>
                  )}
                </div>
                <p className="text-sm font-extrabold truncate mt-0.5">
                  {voiceToast
                    ? `"${voiceToast.heard}" → ${voiceToast.reply}`
                    : coachPrompt
                      ? `Hearing: "${coachPrompt}"...`
                      : coachReply}
                </p>
              </div>
            </div>
            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={() => setLiveVoiceCoachEnabled((v) => !v)}
                className="elevated-pill px-3 py-2 rounded-xl text-xs font-bold flex items-center gap-1.5"
                title="Toggle real-time rep & VBT audio encouragement"
              >
                {liveVoiceCoachEnabled ? <Volume2 size={15} /> : <VolumeX size={15} />}
                <span>{liveVoiceCoachEnabled ? 'Live Cues ON' : 'Live Cues OFF'}</span>
              </button>
              {voiceToast && !isListening && (
                <button
                  type="button"
                  onClick={() => setVoiceToast(null)}
                  className="elevated-pill p-2 rounded-xl opacity-75 hover:opacity-100"
                  aria-label="Dismiss Voice Toast"
                >
                  <X size={15} />
                </button>
              )}
            </div>
          </div>
        )}
        {coachConfig &&
          (coachConfig.provider !== 'local' ||
            coachConfig.hasApiKey ||
            Boolean(coachConfig.baseUrl)) && (
        <div className="surface-card rounded-3xl p-4 space-y-2">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Bot size={20} style={{ color: 'var(--accent-ink)' }} />
              <h3 className="font-black text-base uppercase tracking-wider">
                Voice Coach ({coachConfig.provider.toUpperCase()})
              </h3>
            </div>
            <span className="text-xs font-mono opacity-65">
              Configure AI Provider in Settings ⚙
            </span>
          </div>
          <p className="text-sm font-medium opacity-85 line-clamp-2">{coachReply}</p>
          <div className="flex items-center gap-2">
            {typeof window !== 'undefined' &&
              Boolean(
                (window as unknown as { SpeechRecognition?: unknown; webkitSpeechRecognition?: unknown })
                  .SpeechRecognition ||
                  (window as unknown as { webkitSpeechRecognition?: unknown })
                    .webkitSpeechRecognition
              ) && (
              <button
                type="button"
                onClick={toggleVoiceListening}
                aria-pressed={isListening}
                className={`px-4 py-3 rounded-xl font-bold text-sm flex items-center gap-1.5 shrink-0 ${
                  isListening ? 'bg-red-500 text-white animate-pulse' : ''
                }`}
                style={
                  !isListening
                    ? { backgroundColor: 'var(--accent-primary)', color: accentTextColor }
                    : undefined
                }
              >
                {isListening ? <Mic size={18} /> : <MicOff size={18} />}
                <span>{isListening ? 'Mic Open (Pause to Send)' : 'Mic Off'}</span>
              </button>
            )}
            <input
              type="text"
              value={coachPrompt}
              onChange={(e) => {
                const text = e.target.value;
                if (!text.trim()) coachTypedBarRef.current = null;
                else if (coachTypedBarRef.current === null || !coachPrompt.trim()) coachTypedBarRef.current = activeBar;
                setCoachPrompt(text);
              }}
              onKeyDown={(e) => {
                if (e.key === 'Enter') sendTypedCoachPrompt();
              }}
              placeholder="Ask PRs or say 'Add 5 lbs'..."
              className="flex-1 min-w-0 px-3.5 py-3 rounded-xl elevated-pill text-sm outline-none"
            />
            <button
              type="button"
              disabled={coachBusy}
              onClick={sendTypedCoachPrompt}
              aria-label="Send to Coach"
              className="elevated-pill px-4 py-3 rounded-xl font-bold"
            >
              <Send size={18} />
            </button>
            {coachAction && (
              <button
                type="button"
                onClick={() => {
                  void Promise.resolve(executeVoiceAction(coachAction)).then((reply) => {
                    // Offered for another move (bar total vs per arm): nothing was sent, say why.
                    if (reply === VOICE_BAR_CHANGED_REPLY) setCoachReply(reply);
                  });
                  setCoachAction(null);
                }}
                className="px-3.5 py-3 rounded-xl bg-emerald-500/25 text-emerald-300 text-xs font-black shrink-0"
              >
                {coachAction.label}
              </button>
            )}
          </div>
        </div>
        )}
        </div>
      </main>



      {/* DIALOG 1: COMPANION QR CODE */}
      <dialog
        ref={qrDialogRef}
        closedby="any"
        aria-labelledby="qr-dialog-title"
        className="rounded-3xl p-8 max-w-md w-full"
      >
        <div className="flex items-center justify-between mb-4">
          <h2 id="qr-dialog-title" className="text-2xl font-black">
            Companion Remote
          </h2>
          <button
            type="button"
            onClick={() => qrDialogRef.current?.close()}
            className="elevated-pill p-2 rounded-xl"
          >
            <X size={20} />
          </button>
        </div>
        <p className="text-sm opacity-75 mb-5">
          Scan with your phone camera to build multi-block workouts from the couch, send routines
          straight to this screen, and adjust weight or music between sets.
        </p>
        <div className="bg-white p-5 rounded-2xl flex items-center justify-center mb-5">
          {qrDataUrl && <img src={qrDataUrl} alt="Companion Remote QR Code" className="w-64 h-64" />}
        </div>
        <div className="flex flex-col gap-3">
          {(externalBaseUrl || (networkInfo && networkInfo.ips.length > 0)) && (
            <div className="flex flex-wrap items-center justify-center gap-1.5">
              {externalBaseUrl && (
                <button
                  type="button"
                  onClick={() => setQrUseExternal(true)}
                  className={`px-3 py-1.5 rounded-lg font-mono text-xs font-bold ${
                    qrUseExternal ? 'text-slate-950' : 'elevated-pill opacity-75'
                  }`}
                  style={qrUseExternal ? { backgroundColor: 'var(--accent-primary)' } : undefined}
                >
                  {externalBaseUrl.replace(/^https?:\/\//i, '')}
                </button>
              )}
              {(networkInfo?.ips ?? []).map((ip) => {
                const isSelected = (!externalBaseUrl || !qrUseExternal) && selectedLanIp === ip;
                return (
                  <button
                    key={ip}
                    type="button"
                    onClick={() => {
                      setQrUseExternal(false);
                      setSelectedLanIp(ip);
                    }}
                    className={`px-3 py-1.5 rounded-lg font-mono text-xs font-bold ${
                      isSelected ? 'text-slate-950' : 'elevated-pill opacity-75'
                    }`}
                    style={isSelected ? { backgroundColor: 'var(--accent-primary)' } : undefined}
                  >
                    {ip}
                  </button>
                );
              })}
            </div>
          )}

          <a
            href={companionUrl}
            className="w-full py-3 rounded-2xl font-extrabold text-center text-slate-950"
            style={{ backgroundColor: 'var(--accent-primary)' }}
          >
            Open /companion Directly
          </a>
          <p className="text-xs font-mono opacity-60 text-center break-all">{companionUrl}</p>
        </div>
      </dialog>

      {/* DIALOG 3: WORKOUT ROUTINES & EXERCISE LIBRARY */}
      <dialog
        ref={libraryDialogRef}
        closedby="any"
        onCancel={event=>{if (returnFromPage(event.currentTarget)) event.preventDefault();}}
        onClose={() => { setLibraryOpen(false); setHomeOwner(undefined); setPage('library'); setSetupId(undefined); setSelection(undefined); setFromLift(false); }}
        style={homeOwner || fromLift ? { width: '100%', maxWidth: '100%', height: '100%', maxHeight: '100%', borderRadius: 0,
          background: page === 'rest' ? 'transparent' : 'var(--console-surface, var(--console-background))' } : undefined}
        aria-labelledby={page === 'rest' ? 'rest-heading' : 'library-dialog-title'}
        className={`console-window rounded-3xl p-8 max-w-4xl w-full max-h-[82vh] overflow-y-auto ${page==='rest'?'rest-window':''}`}
      >

        <div className="sticky top-0 z-50">{motorWarning}</div>
        {libraryOpen && page === 'rest' && recovering &&
          <RecoveryPage state={swonal} back={()=>libraryDialogRef.current?.close()}
            ready={()=>{
              if (setupDue.current && activeExercise) setPage('movement');
              else libraryDialogRef.current?.close();
              setupDue.current = false;
            }}
            review={()=>{setupDue.current=false;setPage('movement');}}/>}
        {libraryOpen && page === 'movement' && activeExercise &&
          <MovementPage state={swonal} backLabel={recovering ? 'Rest' : activeTemplateName ? 'Workout' : 'Free Lift'} step={currentStep ?? undefined} exercise={activeExercise}
            back={()=>recovering ? setPage('rest') : libraryDialogRef.current?.close()}
            ready={()=>libraryDialogRef.current?.close()}/>}
        {libraryOpen && (page === 'session' || page === 'exit') && <SessionPage state={swonal} exit={page==='exit'}
          key={activeUser?.id} close={()=>libraryDialogRef.current?.close()}/>}
        {libraryOpen && selection && !safetyEvent && <WorkoutPreview state={swonal} selection={selection}
          backLabel={page === 'home' ? 'Home' : libraryTab === 'routines' ? 'Routines' : initialWorkouts ? 'Workouts' : 'Programs'}
          allowed={()=>!!libraryDialogRef.current?.open && !libraryEngaged.current && !telemetry.weight_enabled && !safetyEvent}
          back={()=>setSelection(undefined)} close={()=>libraryDialogRef.current?.close()}/>}
        <div hidden={!!selection}>
        {libraryOpen && (page === 'profiles' || page === 'switch') && !inTraining && homeOwner === activeUser?.id &&
          <ProfilePage users={users} swonal={swonal} account={page==='switch'} back={()=>setPage('home')}
            allowed={()=>!!libraryDialogRef.current?.open && !libraryEngaged.current && !telemetry.weight_enabled && !safetyEvent && !inTraining} choose={id => {
            if (libraryEngaged.current || telemetry.weight_enabled || safetyEvent) return;
            if (id === activeUser?.id) setPage('home');
            else void switchUser(id);
          }}/>}
        {libraryOpen && page === 'home' && homeOwner === activeUser?.id && <TrainingHome tools={<>{audioTools}{connectionTools}</>} preview={showPreview} swonal={swonal} accentTextColor={accentTextColor} go={(destination,programId) => {
          if (libraryEngaged.current || telemetry.weight_enabled || safetyEvent) return;
          if (destination === 'finish') {
            if (sessionState.activeSessionId) openSession(true);
            return;
          }
          if (destination === 'profiles') { setPage('switch'); return; }
          if (destination === 'lift') { libraryDialogRef.current?.close(); return; }
          setPage('library');
          setInitialProgram(programId);
          const programPage = destination === 'workouts' || destination === 'calendar';
          setProgramEntry(programPage ? destination : undefined);
          setLibraryTab(programPage ? 'programs' : destination);
          libraryDialogRef.current?.scrollTo(0, 0);
        }}/>}
        {libraryOpen && page === 'library' && (!homeOwner || (homeOwner === activeUser?.id && !inTraining)) && (
          <>
        {setupExercise && <MovementPage state={swonal} backLabel="Exercise library" exercise={setupExercise} back={()=>setSetupId(undefined)}
          ready={() => {
            if (libraryEngaged.current || telemetry.weight_enabled || safetyEvent) return;
            selectFreeExercise(setupExercise);
            libraryDialogRef.current?.close();
          }}/>}
        <div hidden={!!setupExercise} className="console-library">
        {homeOwner || fromLift ? <header className="console-toolbar">
          <ConsoleBack onClick={() => fromLift ? libraryDialogRef.current?.close() : setPage('home')}>{fromLift ? activeTemplateName ? 'Workout' : 'Free Lift' : 'Home'}</ConsoleBack>
          {libraryTab !== 'exercises' && <h2 id={setupExercise ? undefined : 'library-dialog-title'} className="text-4xl font-black">
            {libraryTab === 'routines' ? 'Saved routines' : initialWorkouts ? 'Workouts' : 'Programs'}
          </h2>}<span/>
        </header> : (
        <div className="flex items-center justify-between mb-6">
          <div className="flex items-center gap-4">
            <h2 id="library-dialog-title" className="text-2xl font-black">
              Workout Library
            </h2>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => setLibraryTab('routines')}
                className={`px-4 py-2 rounded-xl text-sm font-bold ${
                  libraryTab === 'routines' ? 'text-slate-950' : 'elevated-pill'
                }`}
                style={
                  libraryTab === 'routines'
                    ? { backgroundColor: 'var(--accent-primary)' }
                    : undefined
                }
              >
                Saved Routines ({templates.filter((t) => !isArchived(t)).length})
              </button>
              <button
                type="button"
                onClick={() => setLibraryTab('exercises')}
                className={`px-4 py-2 rounded-xl text-sm font-bold ${
                  libraryTab === 'exercises' ? 'text-slate-950' : 'elevated-pill'
                }`}
                style={
                  libraryTab === 'exercises'
                    ? { backgroundColor: 'var(--accent-primary)' }
                    : undefined
                }
              >
                Free Lift Catalog ({exercises.length})
              </button>
              {swonal.programsAvailable && <button type="button" className="elevated-pill px-4 min-h-12 rounded-xl text-sm font-bold"
                disabled={telemetry.weight_enabled}
                aria-pressed={libraryTab === 'programs'} onClick={() => {
                  if (!libraryEngaged.current && !telemetry.weight_enabled) setLibraryTab('programs');
                }}>
                Programs
              </button>}
            </div>
          </div>
          <button
            type="button"
            onClick={() => libraryDialogRef.current?.close()}
            className="elevated-pill p-2 rounded-xl"
          >
            <X size={20} />
          </button>
        </div>

        )}
        {libraryTab === 'programs' && swonal.programsAvailable ? (
          activeUser && swonal.programsAvailable && <TrainingPrograms consolePage workoutHome={fromLift ? undefined : ()=>setPage('home')} closeCatalog={()=>libraryDialogRef.current?.close()} initialProgram={initialProgram} initialWorkouts={initialWorkouts} initialCalendar={programEntry === 'calendar'} beginSelection={beginSelection} sessions={swonal.sessions} server={swonal.isSyncHub} userName={activeUser.name} exercises={exercises} key={activeUser.id} userId={activeUser.id} templates={templates}
            busy={swonal.busy !== null} onStart={showPreview}/>
        ) : libraryTab !== 'exercises' ? (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center justify-end gap-2">
              <RoutineListControls
                sort={routineSort}
                onSortChange={setRoutineSort}
                archivedView={showArchivedRoutines}
                onArchivedViewChange={setShowArchivedRoutines}
                archivedCount={lifterTemplates.filter(isArchived).length}
              />
              <select
                aria-label="Filter routines by lifter"
                value={routineUserFilter}
                onChange={(e) => setRoutineUserFilter(e.target.value)}
                className="elevated-pill px-3 py-1.5 rounded-xl text-xs font-bold outline-none"
              >
                <option value="ACTIVE">
                  {activeUser ? `${activeUser.name} Only` : 'Active Lifter'}
                </option>
                <option value="ALL">All Lifters</option>
                {users
                  .filter((u) => u.id !== activeUser?.id)
                  .map((u) => (
                    <option key={u.id} value={u.id}>
                      {u.name}
                    </option>
                  ))}
              </select>
            </div>
            {routineArchiveError && (
              <p role="alert" className="text-sm font-bold rounded-2xl px-4 py-3 bg-red-500/15 border border-red-500/40 text-red-300">
                {routineArchiveError}
              </p>
            )}
            {listedTemplates.length === 0 && (
              <p className="text-sm opacity-70 elevated-pill rounded-2xl p-4">
                {showArchivedRoutines
                  ? 'No archived routines. Archive one-off workouts you have done to keep the list short.'
                  : 'No saved routines for this lifter yet.'}
              </p>
            )}
            <div className="grid grid-cols-1 gap-4">
            {listedTemplates.map((tpl) => {
              const owner = users.find((u) => u.id === tpl.userId);
              const totalSets = tpl.blocks.reduce(
                (acc, b) => acc + b.items.reduce((s, i) => s + i.sets, 0),
                0
              );
              return (
                <div key={tpl.id} className="surface-card rounded-2xl p-5 flex flex-col justify-between gap-4">
                  <div>
                    <div className="flex items-center justify-between mb-1">
                      <span
                        className="text-xs font-extrabold uppercase tracking-wider px-2.5 py-0.5 rounded-full text-slate-950"
                        style={{ backgroundColor: owner?.accentColor ?? 'var(--accent-primary)' }}
                      >
                        {owner?.name ?? 'Routine'}
                      </span>
                      <span className="text-xs font-mono opacity-65">
                        {tpl.blocks.length} blocks • {totalSets} sets
                      </span>
                    </div>
                    <h3 className="text-xl font-black mt-2">{tpl.name}</h3>
                    {tpl.description && (
                      <p className="text-sm opacity-75 mt-1">{tpl.description}</p>
                    )}
                    <div className="flex flex-wrap gap-1.5 mt-3">
                      {tpl.blocks.map((b, idx) => (
                        <span
                          key={idx}
                          className="elevated-pill px-2.5 py-1 rounded-lg text-[11px] font-bold"
                        >
                          {b.blockType} ({b.items.length})
                        </span>
                      ))}
                    </div>
                  </div>
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        void (async () => {
                          setRoutineArchiveError(null);
                          setRoutineArchiveError(await archiveRoutine(tpl.id, !isArchived(tpl), refreshBootstrap));
                        })();
                      }}
                      className="elevated-pill px-4 py-3 rounded-xl text-sm font-bold flex items-center gap-1.5"
                      title={isArchived(tpl) ? 'Restore to saved routines' : 'Hide from saved routines (history is kept)'}
                    >
                      {isArchived(tpl) ? <ArchiveRestore size={16} /> : <Archive size={16} />}
                      <span>{isArchived(tpl) ? 'Unarchive' : 'Archive'}</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        showPreview(tpl);
                      }}
                      disabled={swonal.busy !== null}
                      className="flex-1 py-3 rounded-xl font-extrabold text-slate-950 disabled:opacity-40"
                      style={{ backgroundColor: 'var(--accent-primary)' }}
                    >
                      Preview routine
                    </button>
                  </div>
                </div>
              );
            })}
            </div>
          </div>
        ) : (
          <ExerciseLibrary key={activeUser?.id} exercises={exercises} sessions={sessions}
            owner={activeUser?.id} activeId={activeExercise?.id} hidden={!!setupExercise}
            titleId={!setupExercise && (homeOwner || fromLift) ? 'library-dialog-title' : undefined}
            onUseExercise={id => {setSetupId(id);libraryDialogRef.current?.scrollTo(0,0);}}/>
        )}
        </div>
          </>
        )}
        </div>
        {libraryOpen && (page === 'home' || page === 'library') && <ConsoleLoading
          status={page === 'home' ? 'Loading Home…' : libraryTab === 'exercises' ? 'Loading exercises…' :
            initialWorkouts ? 'Loading workouts…' : libraryTab === 'programs' ? 'Loading programs…' : 'Loading routines…'}/>}
        {page !== 'rest' && <footer className="console-status">
          <span>{swonal.daemonConnected ? 'Trainer connected' : 'Trainer offline'}</span>
          <button type="button" onClick={() => setWeightEnabled(false)}>WEIGHT OFF</button>
        </footer>}
      </dialog>

      {/* DIALOG 4: PROFILE & ACCENT CUSTOMIZER */}
      <dialog
        ref={profileDialogRef}
        closedby="any"
        aria-labelledby="profile-dialog-title"
        className="rounded-3xl p-8 max-w-lg w-full"
      >
        <div className="flex items-center justify-between mb-5">
          <h2 id="profile-dialog-title" className="text-2xl font-black">
            Profile Style & Household
          </h2>
          <button
            type="button"
            onClick={() => profileDialogRef.current?.close()}
            className="elevated-pill p-2 rounded-xl"
          >
            <X size={20} />
          </button>
        </div>

        {activeUser && (
          <div className="space-y-5 mb-6">
            <div>
              <p className="text-xs uppercase tracking-widest font-bold opacity-70 mb-2">
                {activeUser.name} Accent Color
              </p>
              <div className="flex items-center gap-3 flex-wrap">
                {ACCENT_SWATCHES.map((sw) => (
                  <button
                    key={sw.hex}
                    type="button"
                    onClick={() =>
                      void updateUserPreferences(activeUser.id, {
                        accentColor: sw.hex,
                        avatarColor: sw.hex,
                      })
                    }
                    className={`w-10 h-10 rounded-full border-2 transition ${
                      activeUser.accentColor.toUpperCase() === sw.hex
                        ? 'scale-110 border-white'
                        : 'border-transparent opacity-80'
                    }`}
                    style={{ backgroundColor: sw.hex }}
                    title={sw.name}
                  />
                ))}
                <label className="elevated-pill px-3 py-1.5 rounded-xl flex items-center gap-2 text-xs font-mono cursor-pointer">
                  <input
                    type="color"
                    value={activeUser.accentColor}
                    onChange={(e) =>
                      void updateUserPreferences(activeUser.id, {
                        accentColor: e.target.value,
                        avatarColor: e.target.value,
                      })
                    }
                    className="w-6 h-6 rounded cursor-pointer bg-transparent border-0"
                  />
                  <span>{activeUser.accentColor}</span>
                </label>
              </div>
            </div>
          </div>
        )}

        <div className="border-t pt-5" style={{ borderColor: 'var(--border-subtle)' }}>
          <p className="text-xs uppercase tracking-widest font-bold opacity-70 mb-3">
            Add Household Lifter
          </p>
          <div className="flex gap-2">
            <input
              type="text"
              value={newProfileName}
              onChange={(e) => setNewProfileName(e.target.value)}
              placeholder="Name (e.g., Alex)"
              className="flex-1 elevated-pill px-4 py-2.5 rounded-xl text-sm outline-none"
            />
            <input
              type="color"
              value={newProfileAccent}
              onChange={(e) => setNewProfileAccent(e.target.value)}
              className="w-12 h-10 rounded-xl elevated-pill p-1 cursor-pointer"
            />
            <button
              type="button"
              onClick={() => {
                if (!newProfileName.trim()) return;
                void createUser(newProfileName.trim(), newProfileAccent, activeUnit);
                setNewProfileName('');
                profileDialogRef.current?.close();
              }}
              className="px-4 py-2.5 rounded-xl font-extrabold text-slate-950 flex items-center gap-1"
              style={{ backgroundColor: 'var(--accent-primary)' }}
            >
              <Plus size={16} />
              <span>Add</span>
            </button>
          </div>
        </div>
      </dialog>

      {/* DIALOG 5: MOCK HARDWARE DIAGNOSTICS & SIMULATOR */}
      <dialog
        ref={mockDialogRef}
        closedby="any"
        aria-labelledby="mock-dialog-title"
        className="rounded-3xl p-8 max-w-lg w-full"
      >
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2.5">
            <Wrench size={22} style={{ color: 'var(--accent-ink)' }} />
            <h2 id="mock-dialog-title" className="text-2xl font-black">
              Hardware & Mock Controls
            </h2>
          </div>
          <button
            type="button"
            onClick={() => mockDialogRef.current?.close()}
            className="elevated-pill p-2 rounded-xl"
          >
            <X size={20} />
          </button>
        </div>

        <div className="space-y-4">
          <div className="elevated-pill rounded-2xl p-4 text-xs font-mono space-y-1">
            <p>WS Hub: {wsConnected ? 'CONNECTED' : 'RECONNECTING'}</p>
            <p>Daemon Telemetry: {daemonConnected ? 'ONLINE (30Hz)' : 'OFFLINE'}</p>
            <p>
              MCP Endpoint:{' '}
              {typeof window !== 'undefined' ? `${window.location.origin}/mcp` : '/mcp'}
            </p>
          </div>

          <div>
            <p className="text-xs uppercase tracking-widest font-bold opacity-70 mb-2">
              Simulated BLE Smart Handle / Bar Events
            </p>
            <div className="grid grid-cols-3 gap-2">
              <button
                type="button"
                onClick={() => void triggerMockBle('toggle_weight')}
                className="elevated-pill py-3 px-2 rounded-xl text-xs font-bold hover:opacity-80"
              >
                Single Click (Weight)
              </button>
              <button
                type="button"
                onClick={() => void triggerMockBle('spotify_next')}
                className="elevated-pill py-3 px-2 rounded-xl text-xs font-bold hover:opacity-80"
              >
                Double Click (Skip Track)
              </button>
              <button
                type="button"
                onClick={() => void triggerMockBle('emergency_stop')}
                className="bg-red-500/20 border border-red-500/40 text-red-300 py-3 px-2 rounded-xl text-xs font-bold"
              >
                Long Press (E-Stop)
              </button>
            </div>
          </div>

          <div>
            <p className="text-xs uppercase tracking-widest font-bold opacity-70 mb-2">
              Phase 1.5 Bar Tilt Safety Cutout Test
            </p>
            <button
              type="button"
              onClick={() => void triggerMockBarTilt()}
              className="w-full py-3 rounded-xl bg-amber-500/20 border border-amber-500/40 text-amber-300 font-bold text-sm"
            >
              Simulate Unbalanced Smart Bar Tilt (Δ 48 lb / 250ms)
            </button>
          </div>

          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => {
                resetReps();
                setMockStatusMsg('Reset rep counter to 0');
              }}
              className="elevated-pill py-3 rounded-xl text-sm font-bold"
            >
              Reset Rep Counter
            </button>
            <button
              type="button"
              onClick={() => void zeroCalibration()}
              className="elevated-pill py-3 rounded-xl text-sm font-bold"
            >
              Zero Cable Calibration
            </button>
          </div>

          {/* Home Assistant / MQTT Event Bus Diagnostics */}
          <div className="elevated-pill rounded-2xl p-4 space-y-2">
            <div className="flex items-center justify-between">
              <p className="text-xs uppercase tracking-widest font-bold opacity-80">
                Home Assistant / MQTT Bus
              </p>
              <button
                type="button"
                onClick={() => void triggerHaTest()}
                className="px-3 py-1 rounded-lg text-xs font-bold text-slate-950"
                style={{ backgroundColor: 'var(--accent-primary)' }}
              >
                Test Event
              </button>
            </div>
            <p className="text-[11px] font-mono opacity-75">
              Topic: {haStatus?.mqttTopicPrefix ?? 'swonal'}/state &amp; /session • MQTT:{' '}
              {haStatus?.mqttConfigured
                ? haStatus.mqttConnected
                  ? 'CONNECTED'
                  : 'CONNECTING'
                : 'LOCAL LOG (set MQTT_BROKER_URL)'}{' '}
              • Webhook: {haStatus?.webhookConfigured ? 'ACTIVE' : 'UNSET'}
            </p>
            {haStatus && haStatus.recentEvents.length > 0 && (
              <p className="text-[11px] font-mono text-emerald-400 truncate">
                Last: {haStatus.recentEvents[0].topic} ({haStatus.recentEvents[0].timestamp.slice(11, 19)})
              </p>
            )}
          </div>

          {mockStatusMsg && (
            <p className="text-xs font-mono text-emerald-400 text-center">{mockStatusMsg}</p>
          )}
        </div>
      </dialog>

      {/* DIALOG 7: BYOK AI VOICE COACH SETTINGS */}
      <dialog
        ref={aiDialogRef}
        closedby="any"
        aria-labelledby="ai-dialog-title"
        className="rounded-3xl p-8 max-w-lg w-full"
      >
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2.5">
            <Key size={22} style={{ color: 'var(--accent-ink)' }} />
            <h2 id="ai-dialog-title" className="text-2xl font-black">
              Voice Coach (BYOK AI Provider)
            </h2>
          </div>
          <button
            type="button"
            onClick={() => aiDialogRef.current?.close()}
            className="elevated-pill p-2 rounded-xl"
          >
            <X size={20} />
          </button>
        </div>

        <div className="space-y-4">
          <div>
            <p className="text-xs uppercase tracking-widest font-bold opacity-70 mb-2">
              Provider
            </p>
            <div className="grid grid-cols-2 gap-2">
              {(coachConfig?.supportedProviders ?? [
                { id: 'local', label: 'Built-In Local Coach' },
                { id: 'openai', label: 'OpenAI (BYOK)' },
                { id: 'anthropic', label: 'Anthropic Claude' },
                { id: 'gemini', label: 'Google Gemini' },
                { id: 'ollama', label: 'Ollama (Local)' },
              ]).map((p) => (
                <button
                  key={p.id}
                  type="button"
                  onClick={() =>
                    setByokProvider(p.id as 'local' | 'openai' | 'anthropic' | 'gemini' | 'ollama')
                  }
                  className={`px-3 py-2.5 rounded-xl text-xs font-bold text-left ${
                    byokProvider === p.id ? 'text-slate-950' : 'elevated-pill'
                  }`}
                  style={
                    byokProvider === p.id
                      ? { backgroundColor: 'var(--accent-primary)' }
                      : undefined
                  }
                >
                  {p.label}
                </button>
              ))}
            </div>
          </div>

          <div>
            <label className="block text-xs uppercase tracking-widest font-bold opacity-70 mb-1">
              Model Name
            </label>
            <input
              type="text"
              value={byokModel}
              onChange={(e) => setByokModel(e.target.value)}
              placeholder="gpt-4o-mini / claude-3-5-haiku-latest / gemini-2.5-flash"
              className="w-full px-4 py-3 rounded-xl elevated-pill text-sm outline-none"
            />
          </div>

          {byokProvider !== 'local' && byokProvider !== 'ollama' && (
            <div>
              <label className="block text-xs uppercase tracking-widest font-bold opacity-70 mb-1">
                API Key {coachConfig?.keyHint ? `(Saved: ${coachConfig.keyHint})` : ''}
              </label>
              <input
                type="password"
                value={byokApiKey}
                onChange={(e) => setByokApiKey(e.target.value)}
                placeholder="Paste provider API key (stored in memory / .env)"
                className="w-full px-4 py-3 rounded-xl elevated-pill text-sm outline-none"
              />
            </div>
          )}

          {byokProvider === 'ollama' && (
            <div>
              <label className="block text-xs uppercase tracking-widest font-bold opacity-70 mb-1">
                Ollama Base URL
              </label>
              <input
                type="text"
                value={byokBaseUrl}
                onChange={(e) => setByokBaseUrl(e.target.value)}
                placeholder="http://localhost:11434"
                className="w-full px-4 py-3 rounded-xl elevated-pill text-sm outline-none"
              />
            </div>
          )}

          <button
            type="button"
            onClick={() => void saveCoachConfig()}
            className="w-full py-3.5 rounded-2xl font-black"
            style={{ backgroundColor: 'var(--accent-primary)', color: accentTextColor }}
          >
            Save AI Coach Settings
          </button>
        </div>
      </dialog>

      {/* DIALOG 8: SESSION EXPORT, BACKUP & DIAGNOSTICS */}
      <dialog
        ref={diagnosticsDialogRef}
        closedby="any"
        aria-labelledby="diag-dialog-title"
        className="rounded-3xl p-8 max-w-lg w-full"
      >
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2.5">
            <Activity size={22} style={{ color: 'var(--accent-ink)' }} />
            <h2 id="diag-dialog-title" className="text-2xl font-black">
              Session Export &amp; Diagnostics
            </h2>
          </div>
          <button
            type="button"
            onClick={() => diagnosticsDialogRef.current?.close()}
            className="elevated-pill p-2 rounded-xl"
          >
            <X size={20} />
          </button>
        </div>

        <div className="space-y-4">
          <div className="elevated-pill rounded-2xl p-4 flex items-center justify-between font-mono tabular-nums">
            <div>
              <p className="text-xs uppercase opacity-65">Last Session Volume</p>
              <p className="text-2xl font-black">
                {formatDisplayWeight(sessions[0]?.totalVolume ?? 0, activeUnit)} {activeUnit}
              </p>
              <p className="text-xs opacity-70">{sessions.length} Recent Sessions</p>
            </div>
            <div className="text-right">
              <p className="text-xs uppercase opacity-65">Cable Calibration</p>
              <p className="text-sm font-bold text-emerald-400">
                L {calibrationStatus?.zero_offsets?.left ?? 0} / R{' '}
                {calibrationStatus?.zero_offsets?.right ?? 0}
              </p>
              <button
                type="button"
                onClick={() => void zeroCalibration()}
                className="mt-1 px-3 py-1 rounded-lg elevated-pill text-xs font-bold"
              >
                Zero Offsets
              </button>
            </div>
          </div>

          <div className="grid grid-cols-3 gap-2">
            <a
              href={`/api/export/sessions.csv?userId=${encodeURIComponent(activeUser?.id ?? '')}`}
              className="elevated-pill py-3 px-3 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5"
            >
              <Download size={15} />
              <span>Export CSV</span>
            </a>
            <a
              href={`/api/export/sessions.json?userId=${encodeURIComponent(activeUser?.id ?? '')}`}
              className="elevated-pill py-3 px-3 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5"
            >
              <Download size={15} />
              <span>Export JSON</span>
            </a>
            <a
              href="/api/admin/backup/db"
              className="elevated-pill py-3 px-3 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5"
            >
              <Database size={15} />
              <span>Backup DB</span>
            </a>
          </div>
        </div>
      </dialog>

      {/* WEIGHT KEYPAD MODAL */}
      <dialog
        ref={weightDialogRef}
        closedby="any"
        aria-labelledby="weight-keypad-title"
        className="rounded-3xl p-7 max-w-sm w-full"
      >
        <div className="flex items-center justify-between mb-4">
          <h2 id="weight-keypad-title" className="text-xl font-black">
            Set Target Weight ({unitLabel(activeUnit, weightKeypadBar)})
          </h2>
          <button
            type="button"
            onClick={() => weightDialogRef.current?.close()}
            className="elevated-pill p-2 rounded-xl"
            aria-label="Close Weight Keypad"
          >
            <X size={18} />
          </button>
        </div>

        <div className="elevated-pill rounded-2xl px-5 py-4 text-center mb-4">
          <span className="font-mono tabular-nums text-5xl font-black">
            {weightInputDraft || '0'}
          </span>
          <span className="ml-2 text-lg font-bold opacity-65">{unitLabel(activeUnit, weightKeypadBar)}</span>
        </div>
        {weightKeypadNotice && (
          <p role="status" className="text-sm font-bold text-center mb-3">
            {weightKeypadNotice}
          </p>
        )}

        <div className="grid grid-cols-3 gap-2 mb-3">
          {quickWeights(activeUnit, machineModel, weightKeypadBar).map((preset) => (
            <button
              key={preset}
              type="button"
              disabled={
                !quickWeightFits(
                  preset,
                  activeUnit,
                  shownLimits({ minLb: MIN_WEIGHT_LB, maxLb: machineMaxLb }, weightKeypadBar).maxLb
                )
              }
              onClick={() => {
                if (!keypadMoveUnchanged()) return;
                setWeight(perArmFromShown(preset, activeUnit, weightKeypadBar));
                weightDialogRef.current?.close();
              }}
              className="elevated-pill py-2 rounded-xl font-mono font-bold text-xs hover:opacity-90 disabled:opacity-40"
            >
              {preset} {activeUnit}
              {totalSuffix(weightKeypadBar)}
            </button>
          ))}
        </div>

        <div className="grid grid-cols-3 gap-2 mb-4">
          {['1', '2', '3', '4', '5', '6', '7', '8', '9', 'Clear', '0', '⌫'].map((key) => (
            <button
              key={key}
              type="button"
              onClick={() => {
                // The first key after opening replaces the shown weight (see nextKeypadDraft).
                setWeightInputDraft((prev) => nextKeypadDraft(prev, key, weightReplaceNext, 4));
                setWeightReplaceNext(false);
              }}
              className="elevated-pill py-3.5 rounded-2xl font-mono font-black text-xl hover:opacity-85"
            >
              {key}
            </button>
          ))}
        </div>

        <button
          type="button"
          onClick={() => {
            if (!keypadMoveUnchanged()) return;
            const val = Number(weightInputDraft);
            if (!Number.isNaN(val) && val > 0) {
              // A bar total is halved (rounded down) to the per-arm weight; other moves as typed.
              setWeight(perArmFromShown(val, activeUnit, weightKeypadBar));
            }
            weightDialogRef.current?.close();
          }}
          className="w-full py-3.5 rounded-2xl font-black text-base"
          style={{ backgroundColor: 'var(--accent-primary)', color: accentTextColor }}
        >
          Set Weight
        </button>
      </dialog>

      {/* "NO REPS COUNTED" PROMPT (Complete & Log Set with COMPLETED REPS at 0) */}
      <RepCountDialog
        request={repConfirm}
        accentTextColor={accentTextColor}
        onConfirm={(reps) => void confirmRepCount(reps)}
        onCancel={cancelRepConfirm}
        onWeightOff={() => setWeightEnabled(false)}
      />

      {/* POST-WORKOUT SUMMARY MODAL */}
      <PostWorkoutSummaryModal
        summary={telemetry.weight_enabled || safetyEvent || lastCompletedWorkoutSummary?.userId !== activeUser?.id ? null : lastCompletedWorkoutSummary}
        session={sessions.find(s=>s.id===lastCompletedWorkoutSummary?.sessionId)}
        unit={activeUnit}
        accentColor={activeUser?.accentColor ?? '#00F0FF'}
        onClose={() => {
          dismissWorkoutSummary();
          if (activeUser && (!inTraining || sessionState.activeSessionId === lastCompletedWorkoutSummary?.sessionId) && !safetyEvent) openLibrary('routines', true);
        }}
        isBarExercise={(exerciseId) => isBarExerciseId(exercises, exerciseId)}
      />

      {/* DIALOG: FRIENDS & P2P COMMUNITY */}
      <dialog
        ref={friendsDialogRef}
        closedby="any"
        aria-labelledby="friends-dialog-title"
        className="rounded-3xl p-7 max-w-2xl w-full"
      >
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-3">
            <div
              className="w-10 h-10 rounded-2xl flex items-center justify-center font-black"
              style={{ backgroundColor: 'var(--accent-primary)', color: accentTextColor }}
            >
              <Users size={20} />
            </div>
            <div>
              <h2 id="friends-dialog-title" className="text-2xl font-black">
                Swocial
              </h2>
              <p className="text-xs opacity-70">
                Live workout feed and gym buddy activity
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => friendsDialogRef.current?.close()}
            className="elevated-pill p-2 rounded-xl"
            aria-label="Close Swocial Dialog"
          >
            <X size={20} />
          </button>
        </div>

        {/* Tab Pills */}
        <div className="flex gap-2 p-1.5 elevated-pill rounded-2xl mb-5">
          <button
            type="button"
            onClick={() => setFriendsKioskTab('mycode')}
            className={`flex-1 py-2 rounded-xl text-xs font-bold transition flex items-center justify-center gap-1.5 ${
              friendsKioskTab === 'mycode' ? 'font-black' : 'opacity-70 hover:opacity-100'
            }`}
            style={
              friendsKioskTab === 'mycode'
                ? { backgroundColor: 'var(--accent-primary)', color: accentTextColor }
                : {}
            }
          >
            <QrCode size={14} />
            <span>My Swocial Code</span>
          </button>
          <button
            type="button"
            onClick={() => setFriendsKioskTab('feed')}
            className={`flex-1 py-2 rounded-xl text-xs font-bold transition flex items-center justify-center gap-1.5 ${
              friendsKioskTab === 'feed' ? 'font-black' : 'opacity-70 hover:opacity-100'
            }`}
            style={
              friendsKioskTab === 'feed'
                ? { backgroundColor: 'var(--accent-primary)', color: accentTextColor }
                : {}
            }
          >
            <Activity size={14} />
            <span>Feed</span>
          </button>
          <button
            type="button"
            onClick={() => setFriendsKioskTab('add')}
            className={`flex-1 py-2 rounded-xl text-xs font-bold transition flex items-center justify-center gap-1.5 ${
              friendsKioskTab === 'add' ? 'font-black' : 'opacity-70 hover:opacity-100'
            }`}
            style={
              friendsKioskTab === 'add'
                ? { backgroundColor: 'var(--accent-primary)', color: accentTextColor }
                : {}
            }
          >
            <Plus size={14} />
            <span>Friends ({kioskFriendsList.length})</span>
          </button>
        </div>

        {/* TAB 1: MY SWOCIAL CODE */}
        {friendsKioskTab === 'mycode' && (
          <div className="space-y-4">
            <div className="flex flex-col sm:flex-row items-center gap-6 p-4 rounded-2xl elevated-pill">
              <div className="bg-white p-3 rounded-2xl shrink-0 flex items-center justify-center shadow-md">
                {kioskFriendQrDataUrl ? (
                  <img src={kioskFriendQrDataUrl} alt="Swocial QR Code" className="w-52 h-52" />
                ) : (
                  <div className="w-52 h-52 flex items-center justify-center text-xs text-slate-500 font-mono">
                    Generating QR...
                  </div>
                )}
              </div>
              <div className="flex-1 space-y-3 min-w-0 text-center sm:text-left">
                <div>
                  <h3 className="font-extrabold text-base">Your Swocial Code</h3>
                  <p className="text-xs opacity-70 mt-0.5">
                    Have friends scan this QR with their camera or paste this code in Swocial to connect.
                  </p>
                </div>

                <div className="bg-black/30 p-2.5 rounded-xl border border-white/5 font-mono text-xs break-all opacity-85 select-all">
                  {kioskFriendIdentity?.npub || 'Loading Swocial identity...'}
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    disabled={!kioskFriendIdentity?.npub}
                    onClick={() => {
                      if (kioskFriendIdentity?.npub) {
                        void navigator.clipboard.writeText(kioskFriendIdentity.npub);
                        setKioskCopiedNpub(true);
                        setTimeout(() => setKioskCopiedNpub(false), 2000);
                      }
                    }}
                    className="px-4 py-2 rounded-xl text-xs font-bold flex items-center gap-1.5 hover:opacity-90 transition"
                    style={{ backgroundColor: 'var(--accent-primary)', color: accentTextColor }}
                  >
                    {kioskCopiedNpub ? <Check size={14} /> : <Copy size={14} />}
                    <span>{kioskCopiedNpub ? 'Copied to Clipboard!' : 'Copy Swocial Code'}</span>
                  </button>

                  <button
                    type="button"
                    disabled={!kioskFriendIdentity}
                    onClick={() =>
                      void handleKioskToggleShareWorkouts(!kioskFriendIdentity?.shareWorkouts)
                    }
                    className="px-3.5 py-2 rounded-xl text-xs font-bold elevated-pill flex items-center gap-1.5 hover:opacity-90"
                  >
                    <span
                      className={`w-2 h-2 rounded-full ${
                        kioskFriendIdentity?.shareWorkouts ? 'bg-emerald-400' : 'bg-slate-500'
                      }`}
                    />
                    <span>
                      Auto-Share: {kioskFriendIdentity?.shareWorkouts ? 'ON' : 'OFF'}
                    </span>
                  </button>
                </div>
              </div>
            </div>

            <div className="text-xs opacity-60 flex items-center justify-between px-1">
              <span>Configured Relays: {kioskFriendIdentity?.relays?.length ?? 4} active</span>
              <span>Full key settings in Application Settings → Friends</span>
            </div>
          </div>
        )}

        {/* TAB 2: ACTIVITY FEED */}
        {friendsKioskTab === 'feed' && (
          <div className="space-y-3">
            <div className="flex items-center justify-between pb-1">
              <span className="text-xs opacity-70">
                Live peer workouts from connected friends
              </span>
              <button
                type="button"
                disabled={kioskFriendsSyncing}
                onClick={() => void handleKioskSyncFriends()}
                className="px-3 py-1.5 rounded-xl text-xs font-bold elevated-pill flex items-center gap-1.5 hover:opacity-90 disabled:opacity-50"
              >
                <RefreshCw size={13} className={kioskFriendsSyncing ? 'animate-spin' : ''} />
                <span>{kioskFriendsSyncing ? 'Syncing...' : 'Sync Relays'}</span>
              </button>
            </div>

            <div className="max-h-[380px] overflow-y-auto space-y-3 pr-1">
              {kioskFriendsFeed.length === 0 ? (
                <div className="elevated-pill rounded-2xl p-8 text-center space-y-2">
                  <Users size={32} className="mx-auto opacity-40" />
                  <p className="text-sm font-extrabold">No friend activity yet</p>
                  <p className="text-xs opacity-70">
                    Add friends in the "Add Friend" tab to view workout milestones, PRs, and shared routines.
                  </p>
                </div>
              ) : (
                kioskFriendsFeed.map((post) => {
                  const isWorkout = post.kind === 30101;
                  const isRoutine = post.kind === 30102;
                  const p = post.payload;
                  const flexCount = post.reactions.filter((r: any) => r.emoji === '💪').length;
                  const fireCount = post.reactions.filter((r: any) => r.emoji === '🔥').length;
                  const trophyCount = post.reactions.filter((r: any) => r.emoji === '🏆').length;

                  return (
                    <div
                      key={post.id}
                      className="elevated-pill rounded-2xl p-4 space-y-3 border border-white/5"
                    >
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          <div
                            className="w-7 h-7 rounded-xl flex items-center justify-center font-black text-xs"
                            style={{ backgroundColor: 'var(--accent-primary)', color: accentTextColor }}
                          >
                            {post.authorName.slice(0, 2).toUpperCase()}
                          </div>
                          <div>
                            <span className="font-extrabold text-sm">{post.authorName}</span>
                            <span className="text-[11px] opacity-60 ml-2 font-mono">
                              {new Date(post.createdAt).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' })}
                            </span>
                          </div>
                        </div>
                        <span className="text-[10px] uppercase font-bold tracking-wider px-2 py-0.5 rounded-full bg-white/10 opacity-80">
                          {isWorkout ? 'Workout' : isRoutine ? 'Routine' : 'Activity'}
                        </span>
                      </div>

                      {isWorkout && (
                        <div className="bg-black/25 rounded-xl p-3 flex items-center justify-between text-xs font-mono">
                          <div>
                            <span className="font-bold text-white block">{p.routineName || 'Free Lift'}</span>
                            <span className="opacity-70">{p.setCount || 0} sets • {p.totalReps || 0} reps</span>
                          </div>
                          <div className="text-right">
                            <span className="font-black text-sm block" style={{ color: 'var(--accent-ink)' }}>
                              {Math.round(p.totalVolume || 0)} {p.unit || 'LB'}
                            </span>
                            <span className="opacity-60">{Math.round((p.durationSeconds || 0) / 60)} min</span>
                          </div>
                        </div>
                      )}

                      {isRoutine && (
                        <div className="bg-black/25 rounded-xl p-3 text-xs space-y-1">
                          <span className="font-bold text-white block">{p.name}</span>
                          <p className="opacity-70 line-clamp-1">{p.description || 'Shared routine'}</p>
                        </div>
                      )}

                      <div className="flex items-center justify-between pt-1">
                        <div className="flex items-center gap-1.5">
                          <button
                            type="button"
                            onClick={() => void handleKioskReact(post.id, post.authorPubkey, '💪')}
                            className="px-2.5 py-1 rounded-lg text-xs font-bold elevated-pill hover:scale-105 active:scale-95 transition flex items-center gap-1"
                          >
                            <span>💪</span>
                            {flexCount > 0 && <span className="text-[10px] opacity-80">{flexCount}</span>}
                          </button>
                          <button
                            type="button"
                            onClick={() => void handleKioskReact(post.id, post.authorPubkey, '🔥')}
                            className="px-2.5 py-1 rounded-lg text-xs font-bold elevated-pill hover:scale-105 active:scale-95 transition flex items-center gap-1"
                          >
                            <span>🔥</span>
                            {fireCount > 0 && <span className="text-[10px] opacity-80">{fireCount}</span>}
                          </button>
                          <button
                            type="button"
                            onClick={() => void handleKioskReact(post.id, post.authorPubkey, '🏆')}
                            className="px-2.5 py-1 rounded-lg text-xs font-bold elevated-pill hover:scale-105 active:scale-95 transition flex items-center gap-1"
                          >
                            <span>🏆</span>
                            {trophyCount > 0 && <span className="text-[10px] opacity-80">{trophyCount}</span>}
                          </button>
                        </div>

                        {isRoutine && (
                          <button
                            type="button"
                            onClick={async () => {
                              if (!activeUser?.id) return;
                              const res = await fetch(`/api/friends/import-routine/${encodeURIComponent(activeUser.id)}/${encodeURIComponent(post.id)}`, { method: 'POST' });
                              if (res.ok) {
                                void refreshBootstrap();
                                alert('Routine imported successfully!');
                              } else {
                                const err = await res.json().catch(() => null);
                                alert(err?.error || 'Failed to import routine');
                              }
                            }}
                            className="px-2.5 py-1 rounded-lg text-xs font-bold flex items-center gap-1"
                            style={{ backgroundColor: 'var(--accent-primary)', color: accentTextColor }}
                          >
                            <Download size={12} />
                            <span>Import Routine</span>
                          </button>
                        )}
                      </div>
                    </div>
                  );
                })
              )}
            </div>
          </div>
        )}

        {/* TAB 3: ADD FRIEND & ROSTER */}
        {friendsKioskTab === 'add' && (
          <div className="space-y-4">
            <div className="elevated-pill rounded-2xl p-4 space-y-3">
              <h3 className="font-extrabold text-sm">Add a Friend via Swocial Code</h3>
              <div className="space-y-2">
                <input
                  type="text"
                  placeholder="npub1... or hex public key"
                  value={kioskAddFriendCode}
                  onChange={(e) => setKioskAddFriendCode(e.target.value)}
                  className="w-full elevated-pill px-3 py-2.5 rounded-xl font-mono text-xs focus:outline-none"
                />
                <div className="flex gap-2">
                  <input
                    type="text"
                    placeholder="Nickname (optional, e.g. Alex)"
                    value={kioskAddFriendNick}
                    onChange={(e) => setKioskAddFriendNick(e.target.value)}
                    className="flex-1 elevated-pill px-3 py-2 rounded-xl text-xs focus:outline-none"
                  />
                  <button
                    type="button"
                    disabled={!kioskAddFriendCode.trim()}
                    onClick={() => void handleKioskAddFriend()}
                    className="px-4 py-2 rounded-xl text-xs font-bold disabled:opacity-40 hover:opacity-90"
                    style={{ backgroundColor: 'var(--accent-primary)', color: accentTextColor }}
                  >
                    Add Friend
                  </button>
                </div>
              </div>

              {kioskAddFriendMsg && (
                <p
                  className={`text-xs font-bold ${
                    kioskAddFriendMsg.ok ? 'text-emerald-400' : 'text-rose-400'
                  }`}
                >
                  {kioskAddFriendMsg.text}
                </p>
              )}
            </div>

            <div className="space-y-2">
              <h4 className="text-xs uppercase font-extrabold tracking-wider opacity-70 px-1">
                Connected Friends ({kioskFriendsList.length})
              </h4>
              <div className="max-h-[200px] overflow-y-auto space-y-2 pr-1">
                {kioskFriendsList.length === 0 ? (
                  <p className="text-xs opacity-50 px-1">No friends added yet.</p>
                ) : (
                  kioskFriendsList.map((f) => (
                    <div
                      key={f.id}
                      className="elevated-pill rounded-xl p-3 flex items-center justify-between gap-2"
                    >
                      <div className="min-w-0">
                        <p className="font-extrabold text-xs truncate">
                          {f.nickname || f.friendNpub.slice(0, 16) + '...'}
                        </p>
                        <p className="font-mono text-[10px] opacity-60 truncate">
                          {f.friendNpub}
                        </p>
                      </div>
                      <button
                        type="button"
                        onClick={async () => {
                          if (!activeUser?.id) return;
                          await fetch(`/api/friends/${encodeURIComponent(activeUser.id)}/${encodeURIComponent(f.id)}`, { method: 'DELETE' });
                          await loadKioskFriendsData(activeUser.id);
                        }}
                        className="text-xs text-rose-400 hover:text-rose-300 font-bold px-2 py-1"
                      >
                        Remove
                      </button>
                    </div>
                  ))
                )}
              </div>
            </div>
          </div>
        )}
      </dialog>

      <MusicPickerDialog
        dialogRef={musicDialogRef}
        activeUser={activeUser}
        activeProviderId={activeProviderId}
        musicProviders={musicProviders}
        musicState={musicState}
        musicError={musicError}
        clearMusicError={clearMusicError}
        webPlayerEnabled={webPlayerEnabled}
        setWebPlayerEnabled={setWebPlayerEnabled}
        webPlayerReady={webPlayerReady}
        devices={devices}
        playlists={playlists}
        favoritePlaylistIds={favoritePlaylistIds}
        toggleFavoritePlaylist={toggleFavoritePlaylist}
        onRefreshDevices={refreshMusicNow}
        updateUserPreferences={updateUserPreferences}
        transferMusicDevice={transferMusicDevice}
        playPlaylist={playPlaylist}
        fetchPlaylistTracks={fetchPlaylistTracks}
        onPlayPause={toggleMusicPlay}
        onNextTrack={nextTrack}
        onPrevTrack={previousTrack}
        onSetVolume={setMusicVolume}
      />
    </div>
  );
};
