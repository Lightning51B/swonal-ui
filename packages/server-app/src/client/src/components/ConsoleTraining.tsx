import React, { useLayoutEffect, useRef, useState } from 'react';
import { flattenTemplateBlocks, type useSwonalState } from '../hooks/useSwonalState';
import type { Exercise, RoutineStep, SetLogEntry, WorkoutTemplate } from '../types';
import { formatArmTarget } from '../utils/armPositions';
import { isBarExerciseId, shownWeight, totalSuffix } from '../utils/barWeight';
import { formatDisplayWeight } from '../utils/units';
import { isTimedOnly } from '../utils/setPlan';
import { readCurrentTemplate } from '../utils/workoutStart';
import { readPlans } from './TrainingPrograms';

type State = ReturnType<typeof useSwonalState>;
export type Plan = Awaited<ReturnType<typeof readPlans>>[number];
export type Selection = {workout: WorkoutTemplate; plan?: Plan; extra?: string};

export function sameSlot(original: Plan, current: Plan | undefined, templateId: string, extra?: string) {
  if (!current || current.id !== original.id || current.run?.status !== 'active' ||
      current.run.revision !== original.run?.revision || current.completed !== original.completed) return false;
  return (extra === undefined ? current.weeks.flat()[current.completed] : current.run.extraTemplates[extra]) === templateId;
}

export function needsSetup(previous: RoutineStep | undefined, next: RoutineStep) {
  return !previous || previous.exerciseId !== next.exerciseId || previous.accessory !== next.accessory;
}

/** A late timer can temporarily replace automatic setup. Restore that setup after rest. */
export function restDestination(openPage: string | null, presented: boolean, setupDue: boolean) {
  if (presented || (openPage !== null && openPage !== 'movement')) return null;
  return { setupAfterRest: setupDue || openPage === 'movement' };
}

function target(step: RoutineStep) {
  return [!isTimedOnly(step) && step.targetReps + ' reps', step.targetSeconds && step.targetSeconds + ' sec'].filter(Boolean).join(' · ');
}

function Demo({exercise}: {exercise: Exercise}) {
  if (!exercise.mediaUrl) return null;
  return /\.(mp4|webm)(\?|$)/i.test(exercise.mediaUrl) ?
    <video key={exercise.id} className="console-demo" src={exercise.mediaUrl} muted loop playsInline autoPlay
      onClick={e=>{const video=e.currentTarget; if(video.paused) void video.play(); else video.pause();}}/> :
    <img className="console-demo" src={exercise.mediaUrl} alt={exercise.name}/>;
}

export function MovementPage({exercise, step, state, back, ready, busy, error, label='Ready to lift'}: {
  exercise: Exercise; step?: RoutineStep; state: State; back: () => void; ready: () => void;
  busy?: boolean; error?: string; label?: string;
}) {
  const arms = state.telemetry.arm_positions;
  const bar = isBarExerciseId(state.exercises, exercise.id);
  return <section className="console-page">
    <header><button disabled={busy} onClick={back} aria-label="Back">‹</button>Exercise setup<span/></header>
    <h1>{exercise.name}</h1>
    {step && <p>Set {step.setNumber} of {step.totalSetsInItem} · {target(step)}</p>}
    <Demo exercise={exercise}/>
    <section className="console-card"><b className="float-right text-[var(--accent-ink)]">{step?.accessory ?? exercise.accessory}</b>
      <small>ARM SETUP</small>
      <div className="grid grid-cols-2 gap-4 mt-5">{(['left','right'] as const).map(side=>
        <div key={side} className="text-center elevated-pill rounded-2xl p-5">
          <strong className="text-amber-300">{formatArmTarget(exercise)} · {side==='left'?'L':'R'}</strong>
          <small>Current · H{arms?.height?.[side] ?? '–'} R{arms?.rotation?.[side] ?? '–'} A{arms?.angle?.[side] ?? '–'}</small>
        </div>)}</div>
    </section>
    {(step?.note || exercise.notes) && <section className="console-card"><b>Exercise cues</b><p>{step?.note || exercise.notes}</p></section>}
    {step && <section className="console-card"><small>TARGET LOAD</small>
      {step.autoWeight || step.programLoadPct ? 'Personalized at start' :
        shownWeight(step.targetWeightLb,state.activeUnit,bar)+' '+state.activeUnit+(bar?' total':' per side')}</section>}
    {error && <p role="alert">{error}</p>}
    <button disabled={busy} className="console-action" onClick={ready}>{busy?'Preparing…':label}</button>
  </section>;
}

export function WorkoutPreview({selection, state, back, close, allowed}: {
  selection: Selection; state: State; back: () => void; close: () => void; allowed: () => boolean;
}) {
  const {workout,plan,extra} = selection;
  const steps = React.useMemo(()=>flattenTemplateBlocks(workout.blocks),[workout]);
  const [picked,pick] = useState<number | 'start'>();
  const [error,report] = useState('');
  const [busy,setBusy] = useState(false);
  const pending = useRef<AbortController | null>(null);
  useLayoutEffect(()=>()=>pending.current?.abort(),[]);
  const step = picked == null ? undefined : steps[picked==='start'?0:picked];
  const exercise = state.exercises.find(e=>e.id===step?.exerciseId);
  const start = async () => {
    if (!allowed() || pending.current || state.busy) return;
    const controller = new AbortController();
    const signal = controller.signal;
    pending.current = controller;
    setBusy(true); report('');
    try {
      const verified = await readCurrentTemplate(workout.userId,workout.id,signal,workout);
      if (plan) {
        const latest = (await readPlans(workout.userId,signal)).find(p=>p.id===plan.id);
        if (!sameSlot(plan,latest,workout.id,extra)) throw Error();
      }
      if (signal.aborted || !allowed()) return;
      const result = await state.startWorkoutTemplate(verified);
      if (!signal.aborted && result === 'started') close();
      else if (!signal.aborted) report('Could not start this workout. Check the trainer and try again.');
    } catch { if (!signal.aborted) report('Could not verify the workout. Return to the library to refresh it.'); }
    finally { pending.current = null; if (!signal.aborted) setBusy(false); }
  };
  if (step && exercise) return <MovementPage state={state} exercise={exercise} step={step} busy={busy} error={error}
    back={()=>pick(undefined)} label={picked==='start'?'Ready to lift':'Back to preview'}
    ready={picked==='start'?start:()=>pick(undefined)}/>;
  const moves = steps.filter((s,i)=>needsSetup(steps[i-1],s) || s.setNumber===1);
  return <section className="console-page">
    <header><button onClick={back} aria-label="Back">‹</button>Workout preview<span/></header>
    <h1>{workout.name}</h1><p>{moves.length} {moves.length===1?'movement':'movements'} · {steps.length} {steps.length===1?'set':'sets'}</p>
    {plan && <section className="console-card"><small>PROGRAM · WORKOUT {plan.completed+1}</small>{plan.name}</section>}
    <button className="console-action" disabled={!steps.length || !state.exercises.some(e=>e.id===steps[0]?.exerciseId)}
      onClick={()=>pick('start')}>▶ Start workout</button>
    <h2>Workout sequence</h2>
    {moves.map((s,i)=>{
      const ex = state.exercises.find(e=>e.id===s.exerciseId);
      const group = steps.slice(s.stepIndex,moves[i+1]?.stepIndex);
      const targets = [...new Set(group.map(target))];
      return <button key={s.stepIndex} className="console-row" disabled={!ex} onClick={()=>pick(s.stepIndex)}>
        <b className="text-[var(--accent-ink)]">{i+1}</b><span className="flex-1">{ex?.name ?? 'Movement unavailable'}<small>{s.accessory ?? ex?.accessory}</small></span>
        <span className="text-right">{group.length} {group.length===1?'set':'sets'}<small>{targets.join(' / ')}</small></span>
      </button>;
    })}
  </section>;
}

export function SessionPage({state, close, exit}: {state: State; close: () => void; exit: boolean}) {
  const [confirm,ask] = useState(exit);
  const [detail,open] = useState<string>();
  const session = state.sessions.find(s=>s.id===state.sessionState.activeSessionId);
  const sets = session?.setLogs?.filter(log=>(log.userId || session.userId)===state.activeUser?.id);
  const count = sets?.reduce((n,s)=>n+s.repsCompleted+(s.assistedReps??0),0);
  const volume = sets?.reduce((n,s)=>n+s.volumeLb,0);
  return <section className="console-page">
    <header><button onClick={confirm ? ()=>ask(false) : close} aria-label="Back">‹</button>Training history<span/></header>
    <h1>{confirm?'Finish session?':'Session history'}</h1><p>{state.activeTemplateName ?? 'Free Lift'} · {state.activeUser?.name}</p>
    {sets ? <section className="console-card"><small>SESSION TOTALS</small>
      {sets.length} sets · {count} reps · {formatDisplayWeight(volume??0,state.activeUnit,true)} {state.activeUnit}</section> :
      <p>{state.sessionState.activeSessionId?'Waiting for session results…':'No sets logged yet.'}</p>}
    {!confirm && sets?.map(s=>{
      const bar = isBarExerciseId(state.exercises,s.exerciseId);
      return <button className="console-row" key={s.id} onClick={()=>open(detail===s.id?undefined:s.id)}>
        <span className="flex-1">{state.exercises.find(e=>e.id===s.exerciseId)?.name ?? 'Set '+s.setNumber}
        <small>{s.repsCompleted} reps{(s.assistedReps??0)>0?' + '+s.assistedReps+' assisted':''} · {shownWeight(s.weightLb,state.activeUnit,bar)} {state.activeUnit}{totalSuffix(bar)}</small>
        {detail===s.id && <small>{s.mode} · Volume {formatDisplayWeight(s.volumeLb,state.activeUnit,true)} {state.activeUnit}</small>}</span>›</button>;
    })}
    {state.sessionState.activeSessionId && <button className="console-action" disabled={!!state.busy}
      onClick={()=>{ if (!confirm) ask(true); else if (!state.telemetry.weight_enabled) void state.finishActiveWorkout(); }}>Finish session</button>}
    <button className="console-row justify-center" onClick={close}>{state.activeTemplateName?'Resume workout':'Resume Free Lift'}</button>
  </section>;
}

export function RecoveryPage({state,back,review,ready}: {state:State;back:()=>void;review:()=>void;ready:()=>void}) {
  const {restSecondsRemaining:seconds,activeExercise:ex,currentStep:step,activeUnit:unit} = state;
  const session = state.sessions.find(s=>s.id===state.sessionState.activeSessionId);
  const last = session?.setLogs?.filter(s=>(s.userId || session.userId)===state.activeUser?.id)
    .reduce<SetLogEntry | undefined>((a,b)=>a && a.timestamp>b.timestamp?a:b,undefined);
  const bar = last && isBarExerciseId(state.exercises,last.exerciseId);
  const duration = Math.max(step?.restSeconds||0, seconds,1);
  return <section className="console-page">
    <header><button onClick={back} aria-label="Back">‹</button>Workout<span/></header>
    <b className="text-[var(--accent-ink)]">SET COMPLETE</b><h1>{seconds ? 'Take a breath' : 'Up next'}</h1>
    {seconds > 0 && <section className="console-card console-countdown"><small>REST REMAINING</small>
      <div className="text-[136px] font-bold tabular-nums">{Math.floor(seconds/60)}:{String(seconds%60).padStart(2,'0')}</div>
      <progress className="w-full h-4 mb-6" style={{accentColor:'var(--accent-primary)'}} value={seconds} max={duration}/>
      <div className="grid grid-cols-3 gap-4">
        <button className="elevated-pill rounded-2xl" onClick={()=>state.extendRestTimer(15)}>+15 seconds</button>
        <button className="elevated-pill rounded-2xl" onClick={state.toggleRestPause}>{state.pausedRest?'Resume':'Pause'}</button>
        <button className="console-action" onClick={state.skipRestTimer}>Skip rest</button>
      </div>
    </section>}
    {last && <section className="console-card"><small>PREVIOUS SET</small>
      <h2>{state.exercises.find(e=>e.id===last.exerciseId)?.name}</h2>
      <p>{last.repsCompleted+(last.assistedReps??0)} reps · {shownWeight(last.weightLb,unit,!!bar)} {unit}{totalSuffix(!!bar)}</p>
      <small>✓ Set logged</small></section>}
    {ex && <button className="console-card text-left" onClick={review}><small>UP NEXT</small>
      <div className="console-next"><Demo exercise={ex}/></div><h2>{ex.name}</h2>{step && <p>Set {step.setNumber} of {step.totalSetsInItem} · {target(step)}</p>}
      <p>{step?.accessory ?? ex.accessory} · {formatArmTarget(ex)}</p>
      <b className="text-[var(--accent-ink)]">Review setup ›</b></button>}
    {!seconds && <button className="console-action" onClick={ready}>Ready</button>}
  </section>;
}
