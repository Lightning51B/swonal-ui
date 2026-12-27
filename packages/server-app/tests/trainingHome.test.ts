import { describe, expect, it } from 'vitest';
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { FreeLiftBack, ProfilePage, TrainingHome, nextProgram } from '../src/client/src/components/TrainingHome';

describe('Kiosk training home', () => {
  const ui = { activeUser: { id: 'a', name: 'Alex' }, users: [{}], telemetry: {}, routineSteps: [] };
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
  it.each([{activeSessionId: 's'}, {partnerModeEnabled: true}, {queuedWorkout: {}}])('protects ongoing training %j', state => {
    expect(render(state)).toContain('Return to training');
    expect(render(state)).not.toContain('Free Lift');
  });
  it('skips completed and inactive plans even with repeated templates', () => {
    const plan = { weeks: [['x','x']], completed: 1, run: { status: 'active' } } as any;
    expect(nextProgram([{...plan, completed: 2}, {...plan, run: {status:'paused'}}, plan])).toBe(plan);
  });
});

import { sameSlot, needsSetup, restDestination, RecoveryPage, type Plan, SessionPage } from '../src/client/src/components/ConsoleTraining';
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
      telemetry:{arm_positions:{height:{left:4,right:1},rotation:{left:2,right:5},angle:{left:1,right:2}}}};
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
    expect(html).toContain('>L</text>');
    expect(html).toContain('>R</text>');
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
