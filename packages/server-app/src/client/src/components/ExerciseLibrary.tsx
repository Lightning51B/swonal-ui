import { useRef, useState } from 'react';
import { ChevronRight, Dumbbell, Search, Shuffle } from 'lucide-react';
import type { Exercise, WorkoutSession } from '../types';
import { accessoryLabel } from '../utils/accessoryLabels';
import { ConsoleBack } from './ConsoleBack';
import { ExerciseFigure } from './MuscleRecoveryMap';
import './exerciseLibrary.css';

function Equipment({kind}: {kind:string}) {
  if (kind === 'BAR') return <Dumbbell aria-hidden="true"/>;
  return <svg viewBox="0 0 40 40" fill="none" stroke="currentColor" strokeLinecap="round" strokeWidth="3" aria-hidden="true">
    {kind === 'BODYWEIGHT' ? <><circle cx="20" cy="6" r="4"/><path d="M7 13H33M20 13V23L10 36M20 23L30 36"/></> :
      kind === 'ROPE' ? <path d="M6 34Q20 -22 34 34" strokeDasharray="2 4" strokeWidth="5"/> :
      <><circle cx="20" cy="7" r="4"/><path d="M18 11L4 32H36L22 11M9 34H31"/></>}
  </svg>;
}

export function ExerciseLibrary({exercises,sessions,owner,activeId,hidden,titleId,onUseExercise}: {
  exercises:Exercise[]; sessions:WorkoutSession[]; owner?:string; activeId?:string;
  hidden:boolean; titleId?:string; onUseExercise:(id:string)=>void;
}) {
  const [query,search] = useState('');
  const [group,open] = useState<string>();
  const [equipment,filter] = useState('');
  const [picked,select] = useState<string>();
  const list = useRef<HTMLDivElement>(null);
  const q = query.trim().toLowerCase();
  const available = exercises.filter(e=>!equipment || e.accessory===equipment);
  const groups = [...new Set(available.map(e=>e.muscleGroup))].sort();
  const results = available.filter(e=>(!group || group===e.muscleGroup) &&
    (!q || e.name.toLowerCase().includes(q) || e.muscleGroup.toLowerCase().includes(q)))
    .sort((a,b)=>a.name.localeCompare(b.name));
  const detail = group !== undefined || !!q;
  const current = results.find(e=>e.id===picked) ?? results[0];
  const recent = new Set(sessions.flatMap(s=>(s.setLogs??[]).filter(l=>owner && (l.userId || s.userId)===owner))
    .sort((a,b)=>(b.timestamp ?? '').localeCompare(a.timestamp ?? '')).map(l=>l.exerciseId));
  const last = [...recent].flatMap(id=>available.find(e=>e.id===id)??[]).slice(0,2);
  function pick(e:Exercise) {
    if (!detail) open(e.muscleGroup);
    select(e.id);
    requestAnimationFrame(()=>list.current?.querySelector('[aria-pressed=true]')?.scrollIntoView({block:'nearest'}));
  }
  function random() {
    const rest = results.filter(e=>e.id!==(detail?current?.id:activeId));
    const pool = rest.length ? rest : results;
    if (pool.length) pick(pool[Math.floor(Math.random()*pool.length)]);
  }
  function rows(items:Exercise[]) {
    return <div className="movement-list" ref={list}>{items.map(e=>
      <button key={e.id} aria-pressed={detail && e===current} onClick={()=>pick(e)}>
        <strong>{e.name}</strong><Equipment kind={e.accessory}/><span>{accessoryLabel(e.accessory)}</span><ChevronRight/>
      </button>)}</div>;
  }
  const accessory = <label>Accessory<select value={equipment} onChange={event=>{filter(event.target.value);select(undefined);}}>
    <option value="">All accessories</option>
    {[...new Set(exercises.map(e=>e.accessory))].map(a=><option key={a} value={a}>{accessoryLabel(a)}</option>)}
  </select></label>;
  return <section className="exercise-browser">
    <h1 id={titleId}>Exercise library</h1>
    <div className="movement-search"><Search/><input type="search" aria-label="Search movements" placeholder="Search movements..."
      value={query} onChange={e=>{search(e.target.value);select(undefined);list.current?.scrollTo(0,0);}}/>
      <button disabled={!results.length} onClick={random}><Shuffle/>Random</button></div>
    {detail ? <>
      <ConsoleBack data-group-back onClick={()=>{open(undefined);search('');select(undefined);}}>All muscle groups</ConsoleBack>
      <div className="movement-heading"><h2>{group || (q?'Search results':'All movements')}</h2>{accessory}</div>
      {!current ? <p>No matching movements. Try another accessory or search.</p> : <>
        {!hidden && current.mediaUrl && (/\.(mp4|webm)(\?|$)/i.test(current.mediaUrl) ?
          <video key={current.id} muted autoPlay loop playsInline controls src={current.mediaUrl}/> :
          <img src={current.mediaUrl} alt={current.name}/>)}
        <div className="movement-name"><h2>{current.name}</h2><Equipment kind={current.accessory}/>{accessoryLabel(current.accessory)}</div>
        {current.notes && <p>{current.notes}</p>}
        <button className="use-movement" onClick={()=>onUseExercise(current.id)}>Use exercise<ChevronRight/></button>
        {rows(results)}
        {results.length>8 && <button className="more-movements" onClick={()=>list.current?.scrollBy({top:480,behavior:'smooth'})}>•••　 Scroll for more movements ﹀</button>}
      </>}
    </> : <>
      {accessory}
      <h2>Muscle groups</h2>
      <svg width="0" height="0" style={{position:'absolute'}} aria-hidden="true"><defs>
        {['highlight','shade'].map((tone,i)=><radialGradient key={tone} id={'exercise-'+tone}>
          <stop stopColor={i?'#596477':'#e1e7f1'}/><stop offset="1" stopColor={i?'#232c39':'#788498'}/>
        </radialGradient>)}
      </defs></svg>
      <div className="muscle-grid">{[...groups,''].map(g=><button key={g} onClick={()=>{open(g);select(undefined);}}>
        {g?<ExerciseFigure group={g}/>:<Equipment kind="HANDLES"/>}<strong>{g||'All movements'}</strong><ChevronRight/>
      </button>)}</div>
      {!!last.length && <><h2>Recently used</h2>{rows(last)}</>}
    </>}
  </section>;
}
