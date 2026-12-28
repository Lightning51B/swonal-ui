import { ConsoleLoading } from '../src/client/src/components/ConsoleLoading';
import { loadingComplete } from '../src/client/src/components/consoleMotion';
import { workoutCard, matchesDuration } from '../src/client/src/components/ConsoleWorkouts';
import { watchRecoverySize } from '../src/client/src/components/RecoveryPage';
import { describe, expect, it, vi } from 'vitest';
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { FreeLiftBack, ProfilePage, TrainingHome, nextProgram } from '../src/client/src/components/TrainingHome';

describe('Kiosk training home', () => {
  const ui = { activeUser: { id: 'a', name: 'Alex', accentColor:'#ff007a' }, users: [{}], telemetry: {}, routineSteps: [] };
  const render = (sessionState = {}) => renderToStaticMarkup(createElement(TrainingHome, {
    swonal: { ...ui, sessionState } as any, go: () => {}, accentTextColor: 'black',
  }));
  it('separates household selection from the selected profile’s home', () => {
    const html = renderToStaticMarkup(createElement(ProfilePage, {
      users: [{id:'a', name:'Alex'}, {id:'b', name:'Taylor'}] as any, choose: () => {},
    }));
    expect(html).toContain('Who’s training?');
    expect(html).toContain('Taylor');
    expect(html).toContain('Manage profiles');
    expect(html).toContain('Add profile');
    expect(html).not.toMatch(/sign in|password|passcode|profile pin/i);
    expect(html).not.toContain('Free Lift');
    expect(render()).toContain('Profiles');
    expect(render()).toContain('Switch profile, current profile: Alex');
    expect(render()).toContain('aria-label="Settings"');
    expect(render()).toContain('aria-label="History"');
    expect(render({activeSessionId:'s'})).not.toContain('Profiles');
  });
  it('offers Home from idle Free Lift and protects an active session', () => {
    const header = (change = {}) => renderToStaticMarkup(createElement(FreeLiftBack, {
      state: {...ui, sessionState:{}, ...change} as any, home:()=>{}, exit:()=>{},
    }));
    expect(header()).toContain('class="console-back"');
    expect(header()).toContain('lucide-chevron-left');
    expect(header()).toContain('Home</button>');
    expect(header({telemetry:{weight_enabled:true}})).toContain('disabled');
    expect(header({safetyEvent:{}})).toContain('disabled');
    expect(header({sessionState:{activeSessionId:'s'}})).toContain('Exit</button>');
    expect(header({sessionState:{partnerModeEnabled:true}})).toBe('');
    expect(header({sessionState:{queuedWorkout:{}}})).toBe('');
    expect(header({routineSteps:[{}]})).toBe('');
  });
  it('offers independent training without program support', () => {
    const html = render();
    for (const label of ['Free Lift', 'Saved routines', 'Exercises', 'Progress']) expect(html).toContain(label);
    expect(html).not.toContain('Browse programs');
  });
  it('keeps Home visible with resume and a confirmed exit during a session', () => {
    const html = render({activeSessionId:'s'});
    for (const label of ['Return to training','Finish session','Train your way','Saved routines','Progress']) {
      expect(html).toContain(label);
    }
    expect(html).not.toContain('Continue program');
  });
  it.each([{partnerModeEnabled: true, partnerUserIds:['a','b']}, {queuedWorkout: {}}])('protects ongoing training %j', state => {
    expect(render(state)).toContain('Return to training');
    expect(render(state)).not.toContain('Free Lift');
  });
  it('skips completed and inactive plans even with repeated templates', () => {
    const plan = { weeks: [['x','x']], completed: 1, run: { status: 'active' } } as any;
    expect(nextProgram([{...plan, completed: 2}, {...plan, run: {status:'paused'}}, plan])).toBe(plan);
  });
});

import { UpcomingMovement, WorkoutPreview, sameSlot, needsSetup, restDestination, RecoveryPage, type Plan, SessionPage } from '../src/client/src/components/ConsoleTraining';
import type { RoutineStep } from '../src/client/src/types';

describe('console transitions', () => {
  it('refuses a changed occurrence, revision, or extra after preview', () => {
    const plan = {id:'p',weeks:[['a','a']],completed:0,run:{status:'active',revision:3,extraTemplates:{1:'b'}}} as unknown as Plan;
    expect(sameSlot(plan,plan,'a')).toBe(true);
    expect(sameSlot(plan,{...plan,completed:1},'a')).toBe(false);
    expect(sameSlot(plan,{...plan,run:{...plan.run!,revision:4}},'a')).toBe(false);
    expect(sameSlot(plan,plan,'b','1')).toBe(true);
    expect(sameSlot(plan,plan,'a','1')).toBe(false);
  });
  it('waits behind other pages and preserves setup in either timer delivery order', () => {
    expect(restDestination('session', false, true)).toBeNull();
    expect(restDestination(null, false, true)).toEqual({setupAfterRest:true});
    expect(restDestination('movement', false, false)).toEqual({setupAfterRest:true});
    expect(restDestination(null, false, false)).toEqual({setupAfterRest:false});
    expect(restDestination(null, true, false)).toBeNull();
    expect(restDestination('movement', true, false)).toBeNull();
  });
  it('shows Ready instead of a countdown for an immediate preview', () => {
    const state = {sessions:[], sessionState:{activeSessionId:'s'}, restSecondsRemaining:0};
    const render = (seconds:number) => renderToStaticMarkup(createElement(RecoveryPage,{
      state:{...state,restSecondsRemaining:seconds} as any,back:()=>{},review:()=>{},ready:()=>{},
    }));
    expect(render(0)).toContain('Ready');
    expect(render(0)).not.toContain('Skip rest');
    expect(render(45)).toContain('Skip rest');
    expect(render(45)).not.toContain('Ready');
  });
  it('keeps form media separate from the next movement’s arm targets', () => {
    const ex = {id:'curl',catalogKey:'bicep-curl',name:'Bicep Curl',mediaUrl:'/media/curl.svg',accessory:'HANDLES',
      recommendedHeight:1,recommendedAngle:1,recommendedRotation:4,allowedRotations:[4,5]};
    const state = {sessions:[],sessionState:{activeSessionId:'s'},restSecondsRemaining:59,activeExercise:ex,
      telemetry:{},liveArms:{height:{left:4,right:1},rotation:{left:2,right:5},angle:{left:1,right:2}}};
    const render = (showDemoPip:boolean) => renderToStaticMarkup(createElement(RecoveryPage,{
      state:{...state,showDemoPip} as any,back:()=>{},review:()=>{},ready:()=>{},
    }));
    const html = render(true);
    expect(html).toContain('Workout / Rest');
    expect(html).toContain('WEIGHT OFF');
    expect(html).toContain('REST REMAINING');
    expect(html).toContain('/media/curl.svg');
    expect(html).not.toContain('<video');
    expect(html).toContain('Arm configuration');
    expect(html).toContain('Arm positions');
    expect(html).toContain('>H4</tspan>');
    expect(html).toContain('>R5</tspan>');
    expect(html).toContain('>A2</tspan>');
    expect(html).toContain('>LEFT');
    expect(html).toContain('>RIGHT');
    for (const axis of ['ROTATION','ANGLE','HEIGHT']) expect(html.split('>'+axis+'</text>')).toHaveLength(3);
    expect(html.indexOf('Form demo')).toBeLessThan(html.indexOf('Arm configuration'));
    expect(render(false)).not.toContain('/media/curl.svg');
    expect(render(false)).toContain('H1 R4–5 A1');
  });
  it('repeats setup for a new accessory or exercise only', () => {
    const first = {exerciseId:'a',accessory:'BAR'} as RoutineStep;
    expect(needsSetup(first,{...first,setNumber:2})).toBe(false);
    expect(needsSetup(first,{...first,accessory:'HANDLES'})).toBe(true);
    expect(needsSetup(first,{...first,exerciseId:'b'})).toBe(true);
  });
  it('counts only the selected partner’s session sets, including assisted reps', () => {
    const state = {activeUser:{id:'a',name:'Alex'},sessionState:{activeSessionId:'s'},exercises:[],activeUnit:'LB',
      sessions:[{id:'s',userId:'b',setLogs:[{id:'1',userId:'a',weightLb:15,repsCompleted:4,assistedReps:2,volumeLb:75},
        {id:'2',repsCompleted:45,weightLb:20,volumeLb:900}]}]};
    const html = renderToStaticMarkup(createElement(SessionPage,{state:state as any,exit:false,close:()=>{}}));
    expect(html).toContain('6 reps');
    expect(html).not.toContain('45 reps');
    expect(html).toContain('Resume Free Lift');
  });
});

import { ConsoleCatalog } from '../src/client/src/components/ConsoleCatalog';
describe('Kiosk program library', () => {
  it('labels the catalog back action with its actual parent', () => {
    const render = (backHome?: () => void) => renderToStaticMarkup(createElement(ConsoleCatalog, {
      library:[], programs:[], filtersValue:{}, stars:[], order:'All', backHome,
      exit:()=>{}, detail:()=>null, shelf:()=>{}, update:()=>{}, setOrder:()=>{},
    }));
    expect(render(()=>{})).toContain('Home</button>');
    expect(render(()=>{})).not.toContain('My programs');
    expect(render()).toContain('My programs</button>');
  });

  it('uses the filtered program count, actual schedule and saved favorites', () => {
    const plan = {id:'one',name:'Build Power',level:'Advanced',weeks:4,workouts:19,workoutsPerWeek:5,
      maxSeconds:1499,goals:'Build Muscle,Strength'};
    const library = [plan,{...plan,id:'two',name:'Balance',goals:'Get Lean'}];
    const html = renderToStaticMarkup(createElement(ConsoleCatalog,{
      library,programs:library,filtersValue:{Goal:'Build Muscle'},stars:['one'],order:'All',
      exit:()=>{},detail:()=>null,shelf:()=>{},update:()=>{},setOrder:()=>{},
    }));
    expect(html).toContain('1 program');
    expect(html).toContain('Favorite Build Power" aria-pressed="true"');
    expect(html).not.toContain('Favorite Balance');
    expect(html).toContain('Up to 25 min');
    expect(html).toContain('>19</b>');
    expect(html).toContain('Grid view');
    expect(html).toContain('List view');
  });
});

import { ExerciseLibrary } from '../src/client/src/components/ExerciseLibrary';

it('shows muscle groups and the last two distinct movements logged by the current lifter', () => {
  const exercises = ['Curl','Press','Row','Squat'].map((name,i)=>({
    id:name,name,muscleGroup:['Arms','Chest','Back','Legs'][i],accessory:'HANDLES',
  }));
  const setLogs = ['Row','Press','Curl','Curl','Squat'].map((exerciseId,i)=>({
    exerciseId,timestamp:String(i),userId:i===4?'partner':null,
  }));
  const html = renderToStaticMarkup(createElement(ExerciseLibrary,{
    owner:'me',sessions:[{userId:'me',setLogs}] as any,exercises:exercises as any,
    hidden:false,onUseExercise:()=>{},
  }));
  expect(html).toContain('Muscle groups');
  expect(html).toContain('All movements');
  expect(html).not.toContain('Use exercise');
  const recent = html.split('Recently used')[1];
  expect(recent).toMatch(/Curl.*Press/);
  expect(recent).not.toMatch(/Row|Squat/);
});

it('formats standalone workouts without changing their identity or splitting program names at commas', () => {
  const row = {id:'id',title:'SL: Twelve Weeks to Jacked (Joe) - Part 1/Weeks1-4 - WO10(W3D2)',
    programs:'12 Weeks to Jacked',seconds:2760,level:'ADVANCED',area:'UPPER BODY'};
  expect(workoutCard(row)).toMatchObject({name:'Workout 10',sub:'WO10 (W3D2)',source:'Twelve Weeks to Jacked (Joe)',
    area:'Upper body',level:'Advanced',minutes:46,id:'id'});
  expect(workoutCard({...row,title:'WO14 (W4D2'}).name).toBe('Workout 14');
  expect(workoutCard({...row,title:'Custom',programs:'Add On, Burn Out'}).source).toBe('Add On, Burn Out');
  const choices = ['Under 30 min','30–45 min','45+ min'];
  for (const [minutes,index] of [[29,0],[30,1],[44,1],[45,2]]) {
    expect(choices.filter(c=>matchesDuration(minutes,c))).toEqual([choices[index]]);
  }
  expect(choices.some(c=>matchesDuration(0,c))).toBe(false);
});

it('previews program movements with the prescribed accessory, cue and distinct set targets', () => {
  const exercise = {id:'curl',name:'Bicep Curl',mediaUrl:'/media/curl.svg',accessory:'HANDLES',notes:'Default',recommendedHeight:1,recommendedRotation:4,recommendedAngle:1};
  const item = {exerciseId:'curl',sets:2,autoWeight:true,accessory:'BAR',setTargets:[{reps:10,note:'Steady'},{reps:8}]};
  const workout = {name:'Arms',blocks:[{blockType:'SUPERSET',items:[item,{...item,sets:1,setTargets:undefined,targetReps:6,accessory:'ROPE'}]},
    {blockType:'STRAIGHT_SET',items:[{exerciseId:'curl',sets:1,accessory:'BAR',targetReps:5}]}]};
  const html = renderToStaticMarkup(createElement(WorkoutPreview,{
    selection:{workout,plan:{name:'Power',completed:1}} as any,state:{exercises:[exercise],activeUnit:'LB'} as any,
    allowed:()=>true,back:()=>{},close:()=>{},
  }));
  for (const value of ['2 movements · 4 sets','Power','/media/curl.svg','Steady','BAR','ROPE','10 reps / 8 reps / 5 reps','6 reps','Start workout','Review setup','Personalized at start','H1 R4 A1']) {
    expect(html).toContain(value);
  }
  expect(html).not.toContain('Use exercise');
});

it('shows the upcoming demo and keeps the prescription visible without media', () => {
  const step = {exerciseId:'curl',setNumber:2,totalSetsInItem:4,targetReps:12,note:'Pin elbows',accessory:'ROPE'};
  const preview = (mediaUrl?:string) => renderToStaticMarkup(createElement(UpcomingMovement,{
    exercise:{id:'curl',name:'Bicep Curl',mediaUrl,accessory:'HANDLES'} as any,step:step as any,
  }));
  expect(preview('/curl.mp4')).toContain('<video');
  expect(preview('/curl.svg')).toContain('/curl.svg');
  const fallback = preview();
  for (const value of ['Form demo unavailable','Bicep Curl','Set 2 of 4','12 reps','ROPE','Pin elbows']) {
    expect(fallback).toContain(value);
  }
});

it('requires both the visible ring interval and complete page data', () => {
  expect(loadingComplete(false, false)).toBe(false);
  expect(loadingComplete(true, true)).toBe(false);
  expect(loadingComplete(true, false)).toBe(true);
  const ring = renderToStaticMarkup(createElement(ConsoleLoading, { status: 'Loading Home…' }));
  expect(ring).toContain('Loading Home…');
  expect(ring).toContain('width="144"');
  expect(ring).toContain('var(--accent-primary)');
});

describe('recovery viewport', () => {
  it.each([false, true])('sizes on mount, resizes and detaches with observer support %s', supported => {
    const events = new EventTarget();
    const style = { setProperty: vi.fn() };
    const el = { clientWidth: 941, clientHeight: 1672, style };
    const disconnect = vi.fn();
    let notify = () => { events.dispatchEvent(new Event('resize')); };
    class Observer {
      constructor(callback: () => void) { notify = callback; }
      observe(target: HTMLElement) { expect(target).toBe(el); }
      disconnect = disconnect;
    }
    vi.stubGlobal('window', events);
    vi.stubGlobal('ResizeObserver', supported ? Observer : undefined);
    try {
      const stop = watchRecoverySize(el as unknown as HTMLElement);
      expect(style.setProperty).toHaveBeenLastCalledWith('--rest-scale', '1');
      el.clientHeight /= 2;
      notify();
      expect(style.setProperty).toHaveBeenLastCalledWith('--rest-scale', '0.5');
      stop();
      if (supported) expect(disconnect).toHaveBeenCalledOnce();
      else { notify(); expect(style.setProperty).toHaveBeenCalledTimes(2); }
    } finally { vi.unstubAllGlobals(); }
  });
});
