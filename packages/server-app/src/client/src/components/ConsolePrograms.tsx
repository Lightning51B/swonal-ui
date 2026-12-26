import React, { useState } from 'react';
import type { WorkoutTemplate } from '../types';
import { calendarDays, dayMs } from '../utils/programCalendar';
import type { Reference } from './TrainingPrograms';
import type { Plan } from './ConsoleTraining';

interface Props {
  plans: Plan[];
  library: Reference[];
  templates: Map<string,WorkoutTemplate>;
  initial?: string;
  advanced: () => void;
  busy: boolean;
  notice: string;
  renderReference: (program:Reference)=>React.ReactNode;
  preview: (program:Plan, workout:WorkoutTemplate)=>void;
}

export function ConsolePrograms({plans,library,templates,initial,advanced,busy,notice,renderReference,preview}: Props) {
  const [open,setOpen] = useState(initial);
  const [query,search] = useState('');
  const [goal,filter] = useState('All');
  const [week,setWeek] = useState<number>();
  const [length,setLength] = useState(0);
  const [frequency,setFrequency] = useState(0);
  const [enrolled,setEnrolled] = useState(false);
  const [limit,more] = useState(16);
  const current = plans.find(p=>p.id===open);
  const reference = library.find(p=>'library/'+p.id===open);
  const matches = (text:string) => text.toLowerCase().includes(query.trim().toLowerCase()) &&
    (goal==='All' || text.toLowerCase().includes(goal.toLowerCase()));
  const fits = (weeks:number,days:number) => (!length || weeks<=length) && (!frequency || frequency===days);
  const visible = library.filter(p=>!enrolled && fits(p.weeks,p.workoutsPerWeek) && matches([p.name,p.description,p.goals,p.level,p.trainingType].join(' ')));
  const mine = plans.filter(p=>(!enrolled || p.run?.status==='active') && fits(p.weeks.length,Math.max(...p.weeks.map(w=>w.length))) && matches([p.name,p.description,p.level].join(' ')));
  const back = <button data-program-back className="console-row" onClick={()=>{setOpen(undefined);setWeek(undefined);}}>‹ Programs</button>;
  if (reference) return <section className="console-page">{back}<h1>{reference.name}</h1>
    <p>{reference.weeks} weeks · {reference.workoutsPerWeek} workouts per week</p>
    <p>{reference.description}</p>{renderReference(reference)}</section>;
  if (current) {
    const days = current.weeks.flat();
    const dates = calendarDays(current);
    const index = Math.min(current.completed,days.length-1);
    let start = 0;
    const focus = current.weeks.findIndex(row=>{
      if (start+row.length>index) return true;
      start+=row.length;return false;
    });
    const selected = Math.max(0,Math.min(week??focus,current.weeks.length-1));
    const offset = current.weeks.slice(0,selected).flat().length;
    const next = templates.get(days[current.completed]);
    return <section className="console-page">{back}<h1>{current.name}</h1>
      <p>{current.weeks.length} weeks · {current.level}</p>
      <section className="console-card">
        <small>{current.run?.status?.toUpperCase()} PROGRAM</small>
        <div className="flex justify-between items-center">
          <button className="size-20" disabled={!selected} onClick={()=>setWeek(selected-1)}>‹</button>
          <h2>Week {selected+1} of {current.weeks.length}</h2>
          <button className="size-20" disabled={selected+1===current.weeks.length} onClick={()=>setWeek(selected+1)}>›</button>
        </div>
        <progress className="w-full" style={{accentColor:'var(--accent-primary)'}} value={current.completed} max={days.length}/>
        <small>{current.completed} of {days.length} workouts complete</small>
      </section>
      <h2>Training schedule</h2>
      {current.weeks[selected]?.map((id,i)=>{
        const n=offset+i, workout=templates.get(id);
        const date=dates[n]!=null ? new Date(dates[n]*dayMs).toLocaleDateString(undefined,{weekday:'short',day:'numeric',month:'short',timeZone:'UTC'}):'';
        const active=n===current.completed && current.run?.status==='active';
        return <button className="console-row" key={n} disabled={busy || !active || !workout} onClick={()=>workout && preview(current,workout)}>
          <span>{workout?.name ?? 'Unavailable'}<small>{date} · {workout?.blocks.reduce((sum,b)=>sum+b.items.length,0)} movements</small></span>
          {active?'Next ›':current.history?.[n]?.skipped?'Skipped':n<current.completed?'✓':''}
        </button>;
      })}
      {notice && <p role="alert">{notice}</p>}
      {next && current.run?.status==='active' && <button disabled={busy} className="console-action" onClick={()=>preview(current,next)}>Continue workout</button>}
      <button className="console-row" onClick={advanced}>Manage schedule and enrollment ›</button>
    </section>;
  }
  return <section className="console-page">
    <h1>Explore programs</h1><p>Choose a plan for your training goals.</p>
    <input className="console-row" placeholder="Search programs" value={query} onChange={e=>{search(e.target.value);more(16);}}/>
    <div className="flex gap-3">{['All','Strength','Muscle','Athletic'].map(value=>
      <button className="elevated-pill rounded-2xl flex-1" key={value} aria-pressed={goal===value}
        style={goal===value?{color:'var(--accent-ink)',border:'2px solid currentColor'}:undefined} onClick={()=>filter(value)}>{value}</button>)}</div>
    <div className="console-filters">
      <select className="elevated-pill rounded-2xl px-6" aria-label="Program duration" value={length} onChange={e=>setLength(Number(e.target.value))}>
        <option value={0}>Any length</option>{[4,8,12,16].map(n=><option value={n} key={n}>Up to {n} weeks</option>)}
      </select>
      <select className="elevated-pill rounded-2xl px-6" aria-label="Workouts per week" value={frequency} onChange={e=>setFrequency(Number(e.target.value))}>
        <option value={0}>Any frequency</option>{[1,2,3,4,5,6,7].map(n=><option value={n} key={n}>{n} per week</option>)}
      </select>
      <button aria-pressed={enrolled} onClick={()=>setEnrolled(!enrolled)}>Active only</button>
    </div>
    {notice && <p role="alert">{notice}</p>}
    {mine.length>0 && <h2>Your programs</h2>}
    {mine.map(p=><button key={p.id} className="console-row" onClick={()=>setOpen(p.id)}>
      <span>{p.name}<small>{p.weeks.length} weeks · {p.run?.status}</small></span>›</button>)}
    {visible.length>0 && <h2>Explore programs</h2>}
    {visible.slice(0,limit).map(p=><button key={p.id} className="console-row" onClick={()=>setOpen('library/'+p.id)}>
      <span>{p.name}<small>{p.weeks} weeks · {p.workoutsPerWeek} days a week · {p.level}</small></span>›</button>)}
    {visible.length>limit && <button onClick={()=>more(limit+16)}>Show more</button>}
    {!visible.length && !mine.length && <p>{busy?'Loading programs…':'No matching programs.'}</p>}
    <button className="console-row justify-center" onClick={advanced}>Import or manage programs</button>
  </section>;
}
