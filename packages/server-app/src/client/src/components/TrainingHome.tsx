import { ConsoleBack } from './ConsoleBack';
import { ProfilePill } from './ProfilePill';
import React, { useEffect, useState } from 'react';
import { Activity, CalendarDays, Dumbbell, Play, Search, Settings, Star, Trophy, Users } from 'lucide-react';
import { readPlans } from './TrainingPrograms';
import { WorkInControl } from './WorkInControl';
import { calendarDays, dayMs } from '../utils/programCalendar';
import type { useSwonalState } from '../hooks/useSwonalState';

type State = ReturnType<typeof useSwonalState>;
type Plan = Awaited<ReturnType<typeof readPlans>>[number];
type Destination = 'profiles' | 'routines' | 'exercises' | 'programs' | 'workouts' | 'calendar' | 'lift' | 'finish';

export function nextProgram(plans: Plan[]) {
  return plans.find(p => p.run?.status === 'active' && p.weeks.flat()[p.completed]);
}

function ProgramCard({ owner, templates, open, preview }: {
  owner: string; templates: State['templates']; open: (id?:string) => void; preview?: (workout: State['templates'][number], plan: Plan) => void;
}) {
  const [attempt, retry] = useState(0);
  const [result, setResult] = useState<Plan | 'loading' | 'error' | undefined>('loading');
  useEffect(() => {
    const controller = new AbortController();
    readPlans(owner, controller.signal).then(plans => {
      if (!controller.signal.aborted) setResult(nextProgram(plans));
    }).catch(() => { if (!controller.signal.aborted) setResult('error'); });
    return () => controller.abort();
  }, [owner, attempt]);
  if (result === 'loading') return <p data-page-pending role="status">Loading program…</p>;
  if (result === 'error') return <button className="elevated-pill rounded-xl min-h-14 px-6"
    onClick={() => { setResult('loading'); retry(n => n + 1); }}>Could not load program · Retry</button>;
  const ids = result?.weeks.flat() ?? [];
  const next = result && templates.find(t => t.userId === owner && t.id === ids[result.completed]);
  const dates = result ? calendarDays(result) : [];
  const day = result && dates[result.completed];
  const week = result ? result.weeks.findIndex((_,i)=>result.weeks.slice(0,i+1).flat().length>result.completed)+1 : 0;
  const completed = result?.history?.filter(h => !h.skipped).length ?? result?.completed ?? 0;
  return <section className="surface-card rounded-3xl p-6 space-y-4" style={{ border: '1px solid var(--accent-ink)' }}>
    {result && day != null ? <>
      <p className="text-sm font-bold tracking-widest" style={{ color: 'var(--accent-ink)' }}>YOUR CURRENT PROGRAM<span className="float-right rounded-lg border px-6">WEEK {week} / {result.weeks.length}</span></p>
      <button className="text-[48px] font-black text-left break-words" onClick={()=>open(result.id)}>{result.name}</button>
      <h3 className="text-xl font-bold">{next?.name ?? 'View scheduled workout'}</h3>
      <div className="grid grid-cols-7 gap-2">
        {Array.from({ length: 7 }, (_, n) => {
          const date = day - ((day + 3) % 7) + n;
          const index = dates.indexOf(date);
          return <div key={date} className="rounded-xl py-4 text-center elevated-pill"
            style={date === day ? { background: 'var(--accent-primary)', color: 'var(--accent-ink-contrast, #101522)' } : undefined}>
            <b>{new Date(date * dayMs).toLocaleDateString(undefined, { weekday: 'short', timeZone: 'UTC' })}</b>
            <div className="text-sm mt-2">{date === day ? 'Next' : index < 0 ? 'Rest' :
              result.history?.[index]?.skipped ? 'Skipped' : index < result.completed ? 'Done' : 'Train'}</div>
          </div>;
        })}
      </div>
      <progress className="w-full" value={completed} max={ids.length} />
      <p>{completed} of {ids.length} workouts completed</p>
    </> : <><h3 className="text-3xl font-bold">Find your next program</h3>
      <p>Choose a training plan or start a session below.</p></>}
    <button onClick={() => result && next && preview ? preview(next,result) : open()} className="rounded-xl w-full min-h-24 text-[30px] font-black"
      style={{ background: 'var(--accent-primary)', color: 'var(--accent-ink-contrast, #101522)' }}>
      {result ? 'Continue program' : 'Browse programs'}
    </button>
  </section>;
}

export function trainingInProgress(swonal: State) {
  const session = swonal.sessionState;
  return !!(session.activeSessionId || swonal.routineSteps.length || session.partnerModeEnabled || session.queuedWorkout);
}

export function FreeLiftBack({state,home,exit}: {state: State; home: ()=>void; exit: ()=>void}) {
  const session = state.sessionState;
  if (!state.activeUser || state.routineSteps.length || session.partnerModeEnabled ||
      (session.queuedWorkout && !session.activeSessionId)) return null;
  return <ConsoleBack
    disabled={state.telemetry.weight_enabled || !!state.safetyEvent}
    onClick={session.activeSessionId ? exit : home}>
    {session.activeSessionId ? 'Exit' : 'Home'}
  </ConsoleBack>;
}

export { ProfilePage } from './ConsoleProfiles';
export function TrainingHome({ swonal, go, accentTextColor, preview, tools }: {
  tools?: React.ReactNode;
  preview?: (workout: State['templates'][number], plan: Plan) => void;
  swonal: State; go: (destination: Destination, id?: string) => void; accentTextColor: string;
}) {
  const { activeUser, sessionState, users, templates, programsAvailable, telemetry } = swonal;
  if (!activeUser) return null;
  const resume = trainingInProgress(swonal);
  const active = !!sessionState.activeSessionId;
  const tile = 'elevated-pill rounded-2xl p-5 min-h-48 flex items-center gap-4 text-left';
  const icon = 'p-3 rounded-xl shrink-0 bg-[var(--accent-muted)] text-[var(--accent-ink)]';
  function card(title: string, description: string, Icon: typeof Play, action: Destination) {
    return <button className={tile} onClick={() => go(active ? 'finish' : action)}>
      <Icon className={icon} size={56}/><span><b className="block text-[33px]">{title}</b>
      <span className="text-[24px] text-[var(--text-muted)]">{description}</span></span>
    </button>;
  }
  return <div className="console-home mx-auto max-w-5xl space-y-8">
    <header className="home-tools flex items-center gap-2 font-bold min-h-16">
      <div className="flex items-center gap-2 flex-1 min-w-0">
      {resume && !active ? <span/> : <div className="justify-self-start min-w-0 max-w-full" role="group" aria-label={active ? 'Current profile' : 'Profiles'}>
        <ProfilePill user={activeUser} active disabled={active} expanded={active ? undefined : false} onClick={()=>go('profiles')}/>
      </div>}
      {programsAvailable && <button className="elevated-pill rounded-2xl px-3 min-h-12" onClick={()=>go(active ? 'finish' : 'calendar')}>Calendar</button>}
      <WorkInControl users={users} activeUser={activeUser} sessionState={sessionState}
        weightEnabled={telemetry.weight_enabled || !!swonal.safetyEvent} accentTextColor={accentTextColor}
        onChange={(enabled, ids) => { go('lift'); swonal.togglePartnerMode(enabled, ids); }}/>
      </div>
      <h2 id="library-dialog-title" className="text-3xl">Home</h2>
      <div className="home-utilities flex items-center justify-end gap-2 flex-1 min-w-0">
      {tools}
      <a className="elevated-pill rounded-2xl text-[var(--accent-ink)]" href="/history" aria-label="History"><Trophy size={20}/></a>
      <a className="justify-self-end elevated-pill rounded-2xl px-4 py-3 text-[var(--accent-ink)]"
        href="/settings" aria-label="Settings"><Settings size={20}/></a>
      </div>
    </header>
    <h1 className="text-[58px] font-black break-words">Welcome back, {activeUser.name}</h1>
    {resume && !active ? card('Return to training', swonal.activeTemplateName ?? 'Session in progress', Dumbbell, 'lift') : <>
      {active ? <section className="surface-card rounded-3xl p-6 space-y-5 border border-[var(--accent-ink)]">
        <p className="text-sm font-bold text-[var(--accent-ink)]">IN PROGRESS</p>
        <h3 className="font-bold">{swonal.activeTemplateName ?? swonal.activeExercise?.name ?? 'Free Lift'}</h3>
        <button className="console-action w-full rounded-2xl" onClick={()=>go('lift')}>Return to training</button>
        <button className="elevated-pill rounded-2xl w-full min-h-24 text-3xl font-bold" onClick={()=>go('finish')}>Finish session</button>
        <p>Finish this session before starting another workout or switching profiles.</p>
      </section> : programsAvailable && <ProgramCard preview={preview} key={activeUser.id} owner={activeUser.id} templates={templates} open={id => go('programs',id)}/>}
      <h2 className="text-3xl font-bold">Train your way</h2>
      <div className="grid sm:grid-cols-2 gap-4">
        {card('Free Lift', 'Open session · Full control', Dumbbell, swonal.activeExercise ? 'lift' : 'exercises')}
        {card('Saved routines', 'Your custom sessions', Star, 'routines')}
        {programsAvailable && card('Programs', 'Browse training plans', CalendarDays, 'programs')}
        {programsAvailable && card('Workouts', 'Choose a session', Play, 'workouts')}
        <div className="col-span-full grid">{card('Exercises', 'Choose an individual movement', Search, 'exercises')}</div>
        <a href="/history" className={tile}><Activity className={icon} size={56}/>
          <span><b className="block text-2xl">Progress</b>Strength and activity</span></a>
        {users.length > 1 && (active ? card('Work In', 'Train with a partner', Users, 'finish') : <div className={tile}>
          <WorkInControl users={users} activeUser={activeUser} sessionState={sessionState}
            weightEnabled={telemetry.weight_enabled} accentTextColor={accentTextColor}
            onChange={(enabled, ids) => { go('lift'); swonal.togglePartnerMode(enabled, ids); }} />
          <span>Train with a partner</span>
        </div>)}
      </div>
    </>}

  </div>;
}
