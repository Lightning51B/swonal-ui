import { useConsoleMotion } from './consoleMotion';
import { useMemo, useState, useRef } from 'react';
import { ChevronDown, ChevronRight, Dumbbell, Search, X } from 'lucide-react';
import type { WorkoutTemplate } from '../types';
import { ConsoleBack } from './ConsoleBack';
import { ExerciseFigure, ExerciseGradients } from './MuscleRecoveryMap';
import './consoleWorkouts.css';

export type CatalogWorkout = {
  id:string; title:string; programs:string; area?:string|null; level?:string|null; seconds?:number|null;
};
const focuses = ['Upper body','Lower body','Full body','Core'];
const durations = ['Under 30 min','30–45 min','45+ min'];
const sorts = ['Name A–Z','Name Z–A','Shortest first','Longest first'];
const sentence = (s:string) => s.charAt(0).toUpperCase()+s.slice(1).toLowerCase();

export function matchesDuration(minutes:number, duration:string) {
  if (!duration) return true;
  if (!minutes) return false;
  if (duration===durations[0]) return minutes<30;
  if (duration===durations[1]) return minutes>=30 && minutes<45;
  return minutes>=45;
}

export function workoutCard(w:CatalogWorkout) {
  const code = /(?:^| - )WO?(\d+)\s*\((W\d+D\d+)\)?\s*$/i.exec(w.title);
  const source = w.title.match(/^SL:\s*(.+?)\s*-\s*(?:Part\s*\d+\/Weeks|WO?\d+\s*\(W)/i)?.[1]?.trim() || w.programs;
  const area = w.area && w.area.toLowerCase()!=='default_value' ? sentence(w.area) : '';
  const level = w.level?.toUpperCase()==='ALL' ? 'All levels' : sentence(w.level || '');
  const minutes = w.seconds ? Math.ceil(w.seconds/60) : 0;
  const name = code ? 'Workout '+code[1] : w.title;
  const sub = code ? 'WO'+code[1]+' ('+code[2]+')' : name===source ? '' : source;
  const search = [name,sub,w.title,w.programs,source,area,level].join(' ').toLowerCase();
  return {id:w.id,name,sub,area,level,minutes,source,search};
}

function Filter({label,values,value,change,empty}: {
  label:string;values:string[];value:string;change:(s:string)=>void;empty?:string;
}) {
  return <label>{label}<span><select aria-label={label} value={value} onChange={e=>change(e.target.value)}>
    {empty && <option value="">{empty}</option>}
    {values.map(v=><option key={v}>{v}</option>)}
  </select><ChevronDown/></span></label>;
}

export function ConsoleWorkouts({catalog,saved,back,origin,choose,preview,busy,error,retry}: {
  catalog?:CatalogWorkout[]; saved:WorkoutTemplate[];back:()=>void;origin:string;
  choose:(id:string)=>void;preview:(t:WorkoutTemplate)=>void;busy:boolean;error:string;retry:()=>void;
}) {
  const root = useRef<HTMLElement>(null);
  const top = () => root.current?.closest('dialog')?.scrollTo(0,0);
  const [choosing,pickProgram] = useState(false);
  const [browse,show] = useState(false);
  const [query,search] = useState('');
  const [area,focus] = useState('');
  const [level,rank] = useState('');
  const [duration,time] = useState('');
  const [program,source] = useState('');
  const [sort,order] = useState(sorts[0]);
  const [limit,more] = useState(20);
  const rows = useMemo(()=>catalog?.map(workoutCard) ?? [],[catalog]);
  const sources = useMemo(()=>[...new Set(rows.map(r=>r.source).filter(Boolean))].sort((a,b)=>a.localeCompare(b)),[rows]);
  const levels = [...new Set(rows.map(r=>r.level).filter(v=>v && v!=='All levels'))].sort();
  const q = query.trim().toLowerCase();
  const motion = useConsoleMotion(root, browse || q ? 1 : 0);
  const routines = saved.filter(t=>!t.archivedAt && t.name.toLowerCase().includes(q));
  const result = (browse || q) ? rows.filter(r=>
    (!q || r.search.includes(q)) && (!area || r.area===area) && (!level || level===r.level) &&
    (!program || r.source===program) && matchesDuration(r.minutes,duration)
  ).sort((a,b)=>{
    if (sort===sorts[1]) return b.name.localeCompare(a.name);
    if (sort===sorts[2]) return (a.minutes||Infinity)-(b.minutes||Infinity);
    if (sort===sorts[3]) return b.minutes-a.minutes;
    return a.name.localeCompare(b.name);
  }) : [];
  function reset() {
    top(); pickProgram(false); show(false); search(''); focus(''); rank(''); time(''); source(''); order(sorts[0]); more(20);
  }
  function open() {top();show(true);more(20);}
  const chips: [string,(value:string)=>void][] = [[area,focus],[level,rank],[duration,time],[program,source]];
  const routineList = !!routines.length && <><h2>Saved routines</h2><div className="saved-workouts">
    {routines.map(t=><button disabled={busy} key={t.id} onClick={()=>preview(t)}>
      <Dumbbell/><strong>{t.name}</strong><ChevronRight/></button>)}</div></>;
  const searchBox = <label className="workout-search"><Search/><input type="search" value={query}
    aria-label="Search workouts" placeholder="Search workout, program, area or level"
    onChange={e=>{search(e.target.value);more(20);}}/></label>;
  return <section ref={root} className="workout-browser">{motion}
    <ConsoleBack data-program-back disabled={busy} onClick={browse || q ? reset : back}>
      {browse || q ? 'Workouts' : origin}</ConsoleBack>
    <h1>{browse || q ? 'Browse workouts' : 'Choose a workout'}</h1>
    {error && <p role="alert">{error} {!catalog && <button onClick={retry}>Retry catalog</button>}</p>}
    {!catalog && !error && <p data-page-pending>Loading workouts…</p>}
    {catalog && !rows.length && <button onClick={retry}>Retry catalog</button>}
    {!browse && <>{!q && <p>{rows.length.toLocaleString('en-US')} workouts</p>}{searchBox}{routineList}</>}
    {!browse && !q ? <>
      <h2>Train by focus</h2>
      <ExerciseGradients/>
      <div className="workout-focus">{focuses.map((g,i)=>
        <button key={g} onClick={()=>{focus(g);open();}}>
          <ExerciseFigure group={['Upper body','Legs','Full body','Core'][i]}/><strong>{g}</strong><ChevronRight/>
        </button>)}</div>
      <h2>How much time do you have?</h2>
      <div className="workout-duration">{durations.map((v,i)=><button key={v} className={i===0?'primary-time':''}
        onClick={()=>{time(v);open();}}>{v}</button>)}</div>
      <button className="workout-link" onClick={()=>{open();pickProgram(true);}}>
        <strong>Browse by program<small>Find individual workouts from a program</small></strong><ChevronRight/></button>
      <button className="workout-link" onClick={open}><strong>All workouts</strong><ChevronRight/></button>
      <footer>Only your next scheduled workout counts toward program progress</footer>
    </> : <>
      {choosing ? <div className="program-options"><h2>Choose a program</h2>
        <button onClick={()=>pickProgram(false)}>All programs</button>
        {sources.map(v=><button key={v} onClick={()=>{top();source(v);pickProgram(false);}}>{v}<ChevronRight/></button>)}
      </div> : <>
      <div className="workout-chips">{chips.map(([v,clear])=>
        v && <button key={v} onClick={()=>clear('')}>{v}<X/></button>)}</div>
      <div className="workout-filters" onChange={()=>more(20)}>
        <Filter label="Focus" empty="All focus areas" values={focuses} value={area} change={focus}/>
        <Filter label="Level" empty="All levels" values={levels} value={level} change={rank}/>
        <Filter label="Duration" empty="Any duration" values={durations} value={duration} change={time}/>
      </div>
      <div className="workout-filters" onChange={()=>more(20)}>
        <Filter label="Source program" empty="All programs" values={sources} value={program} change={source}/>
        <Filter label="Sort" values={sorts} value={sort} change={order}/>
      </div>
      {catalog && !result.length && !(q && routines.length) && <p>No matching workouts. Try another filter.</p>}
      <div className="workout-results">{result.slice(0,limit).map(r=><button key={r.id} disabled={busy} onClick={()=>choose(r.id)}>
        <span><strong>{r.name}</strong>{r.sub && <small>{r.sub}</small>}{r.area && <span>{r.area}</span>}
          <span>{[r.minutes?r.minutes+' min':'',r.level].filter(Boolean).join(' · ')}</span></span>
        <ChevronRight/></button>)}</div>
      {limit<result.length && <button className="show-more" onClick={()=>more(limit+20)}>Show more</button>}
      </>}
    </>}
  </section>;
}
