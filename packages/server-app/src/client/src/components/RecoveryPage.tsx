import React, { useLayoutEffect, useRef, useState } from 'react';
import { ChevronLeft, ChevronRight, Maximize, Minimize, Pause, Play, Check } from 'lucide-react';
import type { useSwonalState } from '../hooks/useSwonalState';
import type { Exercise, SetLogEntry } from '../types';
import { formatArmTarget } from '../utils/armPositions';
import { isBarExerciseId, shownWeight, totalSuffix } from '../utils/barWeight';
import { isTimedOnly } from '../utils/setPlan';
import './recovery.css';

type State = ReturnType<typeof useSwonalState>;

function RestClock({seconds, paused}: {seconds:number; paused:boolean}) {
  const [total, setTotal] = useState(seconds);
  const previous = useRef(seconds);
  useLayoutEffect(() => {
    const added = seconds - previous.current;
    if (added > 0) setTotal(value => value + added);
    previous.current = seconds;
  },[seconds]);
  const fraction = Math.min(1, seconds / Math.max(total,1));
  return <div className="rest-clock" role="timer">
    <svg viewBox="0 0 436 436" aria-hidden="true">
      <circle cx="218" cy="218" r="210" stroke="#202332"/>
      <circle cx="218" cy="218" r="210" transform="rotate(-90 218 218)" stroke="var(--accent-primary)"
        strokeLinecap="round" strokeDasharray={2*Math.PI*210} strokeDashoffset={2*Math.PI*210*(1-fraction)}/>
      <path stroke="#50596b" strokeWidth="4" d="M218 28v25M218 383v25M28 218h25M383 218h25"/>
    </svg>
    <span>{paused?'REST PAUSED':'REST REMAINING'}</span>
    <b style={{fontSize:seconds>=600?96:124}}>{Math.floor(seconds/60)}:{String(seconds%60).padStart(2,'0')}</b>
  </div>;
}

function ArmTarget({exercise:ex,attachment,cue}:{exercise:Exercise;attachment:string;cue?:string|null}) {
  const onTrainer = ex.place !== 'off-tonal' && attachment !== 'BODYWEIGHT';
  const y = 161 - 115 * Math.min(1, Math.max(0, (ex.recommendedHeight-1)/8));
  const tip = y + (3 - ex.recommendedAngle)*10;
  const cable = tip < 70 ? 54 : -54;
  const width = 101 - ex.recommendedRotation*6;
  return <div className="rest-target" aria-label="Arm configuration">
    <strong>{attachment}{onTrainer && ' · '+formatArmTarget(ex)}</strong>
    <b>{ex.name}</b>
    {onTrainer && <svg viewBox="-120 0 240 220" aria-hidden="true">
      <rect x="-19" y="10" width="38" height="189" rx="6" fill="#080e18" stroke="#46536a" strokeWidth="3"/>
      {[-1,1].map(side=><g key={side} transform={`scale(${side} 1)`}>
        <path d={`M19 ${y} L${width} ${tip}`} stroke="#556177" strokeWidth="7" strokeLinecap="round"/>
        <path d={`M${width} ${tip}v${cable}`} stroke="currentColor" strokeDasharray="7 5" strokeWidth="5"/>
        <circle cx={width} cy={tip+cable} r="13" fill="currentColor"/>
      </g>)}
    </svg>}
    <span>{cue || ex.notes}</span>
  </div>;
}

function RestDemo({exercise:ex}:{exercise:Exercise}) {
  const [expanded, expand] = useState(false);
  const [failed, fail] = useState(false);
  const [paused, pause] = useState(false);
  const video = useRef<HTMLVideoElement>(null);
  const media = ex.mediaUrl;
  const clip = media && /\.(mp4|webm)([?#]|$)/i.test(media) ? media : null;
  const playing = clip && !failed;
  const toggle = () => {
    const player = video.current;
    if (!player) return expand(!expanded);
    if (player.paused) void player.play().catch(()=>pause(true));
    else player.pause();
  };
  if (!media) return <div className="rest-demo">No form demo available</div>;
  return <div className={'rest-demo'+(expanded?' enlarged':'')}>
    {playing ? <video ref={video} src={clip} muted autoPlay loop playsInline onPause={()=>pause(true)}
      onPlay={()=>pause(false)} onError={()=>fail(true)} onClick={toggle}/> :
      failed ? 'Demo unavailable' : <img src={media} alt={ex.name} onClick={toggle}/>}
    <button onClick={toggle}>{playing && !paused?<Pause/>:<Play/>} Form demo</button>
    <button aria-label={expanded?'Reduce demo':'Expand demo'} onClick={()=>expand(!expanded)}>{expanded?<Minimize/>:<Maximize/>}</button>
  </div>;
}

export function RecoveryPage({state,back,review,ready}: {state:State;back:()=>void;review:()=>void;ready:()=>void}) {
  const {restSecondsRemaining:seconds,activeExercise:ex,currentStep:step,activeUnit:unit} = state;
  const session = state.sessions.find(s=>s.id===state.sessionState.activeSessionId);
  const last = session?.setLogs?.filter(s=>(s.userId || session.userId)===state.activeUser?.id)
    .reduce<SetLogEntry | undefined>((a,b)=>a && a.timestamp>b.timestamp?a:b,undefined);
  const bar = last && isBarExerciseId(state.exercises,last.exerciseId);
  const viewport = useRef<HTMLDivElement>(null);
  useLayoutEffect(()=>{
    const el = viewport.current;
    if (!el) return;
    const resize = () => el.style.setProperty('--rest-scale',String(Math.min(el.clientWidth/941,el.clientHeight/1672)));
    resize();
    const observer = new ResizeObserver(resize);
    observer.observe(el);
    return ()=>observer.disconnect();
  },[]);
  return <div ref={viewport} className="rest-viewport"><section className="rest-screen">
    <header><button aria-label="Back" onClick={back}><ChevronLeft size={54}/></button>
      <strong id="rest-heading">{seconds?'Workout / Rest':'Workout'}</strong>
      <button onClick={()=>state.setWeightEnabled(false)}>WEIGHT OFF</button></header>
    <div className="rest-saved"><Check size={34} strokeWidth={4}/> SET LOGGED</div>
    <h1>{seconds?'Take a breath':'Up next'}</h1>
    {seconds > 0 && <RestClock seconds={seconds} paused={!!state.pausedRest}/>}
    <div className="rest-actions">
      {seconds > 0 ? <><button onClick={()=>state.extendRestTimer(15)}>+15 seconds</button>
        <button onClick={state.toggleRestPause}>{state.pausedRest?'Resume':'Pause'}</button>
        <button onClick={state.skipRestTimer}>Skip rest</button></> : <button onClick={ready}>Ready</button>}
    </div>
    {last && <div className="rest-result">
      <strong>{state.exercises.find(e=>e.id===last.exerciseId)?.name ?? 'Last set'}</strong>
      <span>{last.repsCompleted+(last.assistedReps??0)} <small>reps</small></span>
      <span>{shownWeight(last.weightLb,unit,!!bar)} <small>{unit.toLowerCase()}{totalSuffix(!!bar)}</small></span>
      <b><Check strokeWidth={4}/> Set logged</b>
    </div>}
    {ex && <>
      <div className="rest-upcoming"><small>UP NEXT</small><h2>{ex.name}</h2>
        {step && <p>Set {step.setNumber} of {step.totalSetsInItem} ·
          {!isTimedOnly(step) && ' '+step.targetReps+' reps'}{step.targetSeconds ? ' '+step.targetSeconds+' sec':''}</p>}</div>
      {state.showDemoPip !== false && <RestDemo key={ex.id+ex.mediaUrl} exercise={ex}/>}
      <ArmTarget exercise={ex} attachment={state.activeAccessory || step?.accessory || ex.accessory} cue={step?.note}/>
      <button className="rest-review" onClick={review}>Review setup <ChevronRight size={38} strokeWidth={3}/></button>
    </>}
  </section></div>;
}
