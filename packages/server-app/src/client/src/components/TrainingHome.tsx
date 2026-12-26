import React, { useEffect, useState } from 'react';
import { Activity, CalendarDays, Dumbbell, Play, Search, Settings, Star } from 'lucide-react';
import { readPlans } from './TrainingPrograms';
import { WorkInControl } from './WorkInControl';
import { calendarDays, dayMs } from '../utils/programCalendar';
import type { useSwonalState } from '../hooks/useSwonalState';

type State = ReturnType<typeof useSwonalState>;
type Plan = Awaited<ReturnType<typeof readPlans>>[number];
type Destination = 'profiles' | 'routines' | 'exercises' | 'programs' | 'workouts' | 'lift';

export function nextProgram(plans: Plan[]) {
  return plans.find(p => p.run?.status === 'active' && p.weeks.flat()[p.completed]);
}

function ProgramCard({ owner, templates, open }: {
  owner: string; templates: State['templates']; open: () => void;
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
  if (result === 'loading') return <p role="status">Loading program…</p>;
  if (result === 'error') return <button className="elevated-pill rounded-xl min-h-14 px-6"
    onClick={() => { setResult('loading'); retry(n => n + 1); }}>Could not load program · Retry</button>;
  const ids = result?.weeks.flat() ?? [];
  const next = result && templates.find(t => t.userId === owner && t.id === ids[result.completed]);
  const dates = result ? calendarDays(result) : [];
  const day = result && dates[result.completed];
  const completed = result?.history?.filter(h => !h.skipped).length ?? result?.completed ?? 0;
  return <section className="surface-card rounded-3xl p-6 space-y-4" style={{ border: '1px solid var(--accent-ink)' }}>
    {result && day != null ? <>
      <p className="text-sm font-bold tracking-widest" style={{ color: 'var(--accent-ink)' }}>YOUR CURRENT PROGRAM</p>
      <button className="text-3xl font-black text-left break-words" onClick={open}>{result.name}</button>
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
    <button onClick={open} className="rounded-xl w-full min-h-16 text-xl font-black"
      style={{ background: 'var(--accent-primary)', color: 'var(--accent-ink-contrast, #101522)' }}>
      {result ? 'Continue program' : 'Browse programs'}
    </button>
  </section>;
}

export function trainingInProgress(swonal: State) {
  const session = swonal.sessionState;
  return !!(session.activeSessionId || swonal.routineSteps.length || session.partnerModeEnabled || session.queuedWorkout);
}

export function ProfilePage({users, choose}: {users: State['users']; choose: (id: string) => void}) {
  return <section className="min-h-[75vh] flex flex-col justify-center items-center gap-16">
    <h1 id="library-dialog-title" className="text-6xl font-black">Who’s training?</h1>
    <div className={`grid gap-12 ${users.length > 4 ? 'grid-cols-3' : users.length > 1 ? 'grid-cols-2' : 'grid-cols-1'}`}>
      {users.map(user => <button key={user.id} onClick={() => choose(user.id)}
        className="flex flex-col gap-5 items-center text-3xl font-bold max-w-60 break-all">
        <span aria-hidden="true" className="grid place-items-center size-44 rounded-full text-7xl bg-black/40 border-4"
          style={{borderColor: user.accentColor, color: user.accentColor}}>{user.name.slice(0,1).toUpperCase()}</span>
        {user.name}
      </button>)}
    </div>
  </section>;
}

export function TrainingHome({ swonal, go, accentTextColor }: {
  swonal: State; go: (destination: Destination) => void; accentTextColor: string;
}) {
  const { activeUser, sessionState, users, templates, programsAvailable, telemetry } = swonal;
  if (!activeUser) return null;
  const resume = trainingInProgress(swonal);
  const tile = 'elevated-pill rounded-2xl p-5 min-h-32 flex items-center gap-4 text-left';
  const icon = 'p-3 rounded-xl shrink-0 bg-[var(--accent-muted)] text-[var(--accent-ink)]';
  function card(title: string, description: string, Icon: typeof Play, action: Destination) {
    return <button className={tile} onClick={() => go(action)}>
      <Icon className={icon} size={56}/><span><b className="block text-2xl">{title}</b>
      <span className="text-[var(--text-muted)]">{description}</span></span>
    </button>;
  }
  return <div className="mx-auto max-w-5xl space-y-6">
    <header className="flex items-center justify-between surface-card rounded-2xl p-4 font-bold">
      {resume ? <span/> : <button className="min-h-12 px-4" onClick={() => go('profiles')}>Profiles</button>}
      <h2 id="library-dialog-title" className="text-2xl">Home</h2>
      <a className="p-3" href="/settings" aria-label="Settings"><Settings/></a>
    </header>
    <h1 className="text-4xl font-black break-words">Welcome back, {activeUser.name}</h1>
    {resume ? card('Return to training', swonal.activeTemplateName ?? 'Session in progress', Dumbbell, 'lift') : <>
      {programsAvailable && <ProgramCard key={activeUser.id} owner={activeUser.id} templates={templates} open={() => go('programs')}/>}
      <h2 className="text-3xl font-bold">Train your way</h2>
      <div className="grid sm:grid-cols-2 gap-4">
        {card('Free Lift', 'Open session · Full control', Dumbbell, swonal.activeExercise ? 'lift' : 'exercises')}
        {card('Saved routines', 'Your custom sessions', Star, 'routines')}
        {programsAvailable && card('Programs', 'Browse training plans', CalendarDays, 'programs')}
        {programsAvailable && card('Workouts', 'Choose a session', Play, 'workouts')}
        <div className="col-span-full grid">{card('Exercises', 'Choose an individual movement', Search, 'exercises')}</div>
        <a href="/history" className={tile}><Activity className={icon} size={56}/>
          <span><b className="block text-2xl">Progress</b>Strength and activity</span></a>
        {users.length > 1 && <div className={tile}>
          <WorkInControl users={users} activeUser={activeUser} sessionState={sessionState}
            weightEnabled={telemetry.weight_enabled} accentTextColor={accentTextColor}
            onChange={(enabled, ids) => { go('lift'); swonal.togglePartnerMode(enabled, ids); }} />
          <span>Train with a partner</span>
        </div>}
      </div>
    </>}
    <p className="text-[var(--text-muted)]">{swonal.daemonConnected ? 'Trainer connected' : 'Trainer disconnected'}</p>
  </div>;
}
