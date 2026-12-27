import { useConsoleMotion } from './consoleMotion';
import { MovementPreview } from './ExerciseLibrary';
import { ConsoleBack } from './ConsoleBack';
import React, { useLayoutEffect, useRef, useState } from 'react';
import { flattenTemplateBlocks, type useSwonalState } from '../hooks/useSwonalState';
import type { Exercise, RoutineStep, WorkoutTemplate } from '../types';
import { resolveAccessory } from '../utils/accessories';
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

export function UpcomingMovement({exercise,step}: {exercise:Exercise; step:RoutineStep}) {
  return <div className="text-[28px] space-y-5">
    {exercise.mediaUrl ? <Demo exercise={exercise}/> : <p>Form demo unavailable</p>}
    <h3 className="text-4xl font-bold">{exercise.name} · Set {step.setNumber} of {step.totalSetsInItem}</h3>
    <p>{target(step)}</p>
    <p>{resolveAccessory(exercise.accessory,step.accessory)} · {formatArmTarget(exercise)}</p>
    <p>{step.note ?? exercise.notes}</p>
  </div>;
}

function setupLoad(step:RoutineStep, state:State, bar:boolean) {
  return step.autoWeight || step.programLoadPct != null ? 'Personalized at start' :
    shownWeight(step.targetWeightLb,state.activeUnit,bar)+' '+state.activeUnit+(bar?' total':' per side');
}

export function MovementPage({exercise, step, state, back, ready, busy, error, backLabel='Workout preview', inspecting, screen}: {
  exercise: Exercise; step?: RoutineStep; state: State; back: () => void; ready: () => void;
  busy?: boolean; error?: string; backLabel?: string; inspecting?: boolean; screen?: React.Ref<HTMLElement>;
}) {
  const arms = state.telemetry.arm_positions;
  const bar = isBarExerciseId(state.exercises, exercise.id);
  return <section ref={screen} className="console-page">
    <header><ConsoleBack disabled={busy} onClick={back}>{backLabel}</ConsoleBack>Exercise setup<span/></header>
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
      {setupLoad(step,state,bar)}</section>}
    {error && <p role="alert">{error}</p>}
    {!inspecting && <button disabled={busy} className="console-action" onClick={ready}>{busy?'Preparing…':'Ready to lift'}</button>}
  </section>;
}

export function WorkoutPreview({selection, state, back, close, allowed, backLabel='Workouts'}: {
  selection: Selection; backLabel?: string; state: State; back: () => void; close: () => void; allowed: () => boolean;
}) {
  const {workout,plan,extra} = selection;
  const steps = React.useMemo(()=>flattenTemplateBlocks(workout.blocks),[workout]);
  // Imported rounds can each be a separate item. Only group the preview, never execution.
  const moves = React.useMemo(()=>{
    const groups = new Map<string,RoutineStep[]>();
    const defaults = new Map(state.exercises.map(ex=>[ex.id,ex.accessory]));
    for (const step of steps) {
      const key = JSON.stringify([step.exerciseId,step.accessory ?? defaults.get(step.exerciseId)]);
      const group = groups.get(key);
      if (group) group.push(step);
      else groups.set(key,[step]);
    }
    return Array.from(groups.values());
  },[steps,state.exercises]);
  const [picked,pick] = useState<number>();
  const [selected,select] = useState(0);
  const [error,report] = useState('');
  const [busy,setBusy] = useState(false);
  const pending = useRef<AbortController | null>(null);
  useLayoutEffect(()=>()=>pending.current?.abort(),[]);
  const screen = useRef<HTMLElement>(null);
  const motion = useConsoleMotion(screen, picked == null ? 0 : 1);
  const step = picked == null ? undefined : moves[picked]?.[0];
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
  if (step && exercise) return <>{motion}<MovementPage screen={screen} state={state} exercise={exercise} step={step} busy={busy} error={error}
    back={()=>pick(undefined)} inspecting ready={()=>pick(undefined)}/></>;
  const items = moves.map(group=>{
    const s = group[0];
    const targets = [...new Set(group.map(target))];
    const movement = state.exercises.find(e=>e.id===s.exerciseId);
    return {exercise:movement,accessory:s.accessory,cue:s.note,
      setup:movement ? formatArmTarget(movement)+' · '+setupLoad(s,state,isBarExerciseId(state.exercises,s.exerciseId)) : undefined,
      target:group.length+(group.length===1?' set':' sets')+' · '+targets.join(' / ')};
  });
  return <>{motion}<section ref={screen} className="console-page workout-preview">
    <header><ConsoleBack disabled={busy} onClick={back}>{backLabel}</ConsoleBack>Workout preview<span/></header>
    <h1>{workout.name}</h1><p>{moves.length} {moves.length===1?'movement':'movements'} · {steps.length} {steps.length===1?'set':'sets'}</p>
    {plan && <p>{plan.name} · Workout {plan.completed+1}</p>}
    {error && <p role="alert">{error}</p>}
    {!items.length ? <p>Workout unavailable. Refresh the library.</p> :
      <div className="exercise-browser">
        <MovementPreview items={items} index={selected} pick={select}
          inspect={()=>{if (!busy) pick(selected);}} disabled={busy || !items[0].exercise}
          action={start} label={busy ? 'Preparing…' : selected && items[0].exercise ? 'Start workout · '+items[0].exercise.name : 'Start workout'}/>
      </div>}
  </section></>;
}

export function SessionPage({state, close, exit}: {state: State; close: () => void; exit: boolean}) {
  const [confirm,ask] = useState(exit);
  const [detail,open] = useState<string>();
  const session = state.sessions.find(s=>s.id===state.sessionState.activeSessionId);
  const sets = session?.setLogs?.filter(log=>(log.userId || session.userId)===state.activeUser?.id);
  const count = sets?.reduce((n,s)=>n+s.repsCompleted+(s.assistedReps??0),0);
  const volume = sets?.reduce((n,s)=>n+s.volumeLb,0);
  return <section className="console-page">
    <header><ConsoleBack onClick={confirm ? ()=>ask(false) : close}>
      {confirm ? 'History' : state.activeTemplateName ? 'Workout' : 'Free Lift'}
    </ConsoleBack>Training history<span/></header>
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

export { RecoveryPage } from './RecoveryPage';
