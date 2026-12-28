import {describe, expect, it} from 'vitest';
import {createElement} from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {WorkoutProgress, workoutProgress} from '../src/client/src/components/WorkoutProgress';
import {flattenTemplateBlocks} from '../src/client/src/hooks/useSwonalState';
import type {Exercise, SetLogEntry, WorkoutBlock} from '../src/client/src/types';

describe('guided workout progress', () => {
  it('keeps repeated movements separate, follows the current card and counts only matching logs', () => {
    const steps = flattenTemplateBlocks([{blockType:'SUPERSET',restSeconds:0,items:Array.from({length:4},()=>
      ({exerciseId:'curl',sets:3,targetReps:10,targetWeightLb:20,mode:'standard',modifierPct:0}))} as WorkoutBlock]);
    const logs = [{exerciseId:'curl',stepIndex:2},{exerciseId:'row',stepIndex:3}] as SetLogEntry[];
    const data = workoutProgress(steps,7,logs.concat(logs))!;
    expect(data.round).toBe(2);
    expect(data.rounds).toBe(3);
    expect(data.segments).toEqual([{count:12,filled:8}]);
    expect([...data.done]).toEqual([2]);
    expect(data.moves.map(m=>m[0].stepIndex)).toEqual([1,2,3]);
    expect(workoutProgress([],0,logs)).toBeNull();
  });

  it('uses source rounds across imported rest splits and shows timed targets', () => {
    const steps = Array.from({length:10},(_,i)=>({
      stepIndex:i,blockIndex:i,itemIndex:0,blockType:'STRAIGHT_SET' as const,
      exerciseId:i ? ['press','row','raise'][(i-1)%3] : 'warm',
      sourceSet:i ? 'Block 2 · Round '+Math.ceil(i/3)+' · Set 1/3' : undefined,
      setNumber:1,totalSetsInItem:1,targetReps:i===9?1:10,targetSeconds:i===9?35:null,
      targetWeightLb:20,mode:'standard' as const,modifierPct:0,restSeconds:0,
    }));
    const html = renderToStaticMarkup(createElement(WorkoutProgress,{steps,index:9,accentText:'#000',
      exercises:[{id:'raise',name:'Lateral Raise'} as Exercise],logs:[]}));
    for (const text of ['BLOCK 2 OF 2','SUPERSET','ROUND 3 OF 3','STEP 10 / 10','Lateral Raise','3×35s']) {
      expect(html).toContain(text);
    }
  });
});
