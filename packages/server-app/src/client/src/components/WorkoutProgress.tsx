import React from 'react';
import { Check } from 'lucide-react';
import type { Exercise, RoutineStep, SetLogEntry } from '../types';
import { isTimedOnly } from '../utils/setPlan';

const sourceBlock = (step: RoutineStep) => step.sourceSet?.match(/^Block (\d+)\b/)?.[0];
const sourceRound = (step: RoutineStep) => step.sourceSet?.match(/(?:^| · )Round (\d+)\b/)?.[1];

function groups(items: RoutineStep[], key: (step: RoutineStep) => string) {
  const result = new Map<string, RoutineStep[]>();
  for (const step of items) {
    const id = key(step);
    if (!result.has(id)) result.set(id, []);
    result.get(id)!.push(step);
  }
  return [...result.values()];
}

export function workoutProgress(steps: RoutineStep[], index: number, logs: SetLogEntry[]) {
  const active = steps[index];
  if (!active) return null;
  const done = new Set(logs.flatMap(log => log.stepIndex != null &&
    steps[log.stepIndex]?.exerciseId === log.exerciseId ? [log.stepIndex] : []));
  // Enrollment can split a source block around rest intervals and emit one item per round.
  const blocks = groups(steps, s => sourceBlock(s) ?? 'local:'+s.blockIndex);
  const block = blocks.findIndex(items => items.includes(active));
  const items = blocks[block];
  const moves = groups(items, s => sourceBlock(s) || s.itemIndex == null
    ? s.exerciseId+':'+s.accessory : String(s.itemIndex));
  const position = moves.findIndex(sets => sets.includes(active));
  const start = Math.max(0, Math.min(position-1, moves.length-3));
  const rounds = [...new Set(items.map(sourceRound).filter(Boolean))];
  const round = sourceRound(active);
  const type = active.blockType === 'STRAIGHT_SET' && rounds.length > 1 && moves.length > 1
    ? 'SUPERSET' : active.blockType.replace('_',' ');
  const cycling = type === 'CIRCUIT' || type === 'SUPERSET';
  return {
    block, type, done,
    round: round ? rounds.indexOf(round)+1 : moves[position].indexOf(active)+1,
    rounds: round ? rounds.length : cycling ? Math.max(...moves.map(m=>m.length)) : moves[position].length,
    segments: blocks.map((b,i) => ({
      count:b.length,
      filled:i===block ? b.indexOf(active)+1 : b.filter(s=>done.has(s.stepIndex)).length,
    })),
    moves: moves.slice(start,start+3),
  };
}

export function WorkoutProgress({steps,index,logs,exercises,accentText,preview}: {
  steps: RoutineStep[]; index: number; logs: SetLogEntry[]; exercises: Exercise[]; accentText: string; preview?: () => void;
}) {
  const data = workoutProgress(steps,index,logs);
  if (!data) return null;
  const {block,type,round,rounds,segments,moves,done} = data;
  return <button type="button" className="block-progress" disabled={!preview} onClick={preview}
    title={preview ? 'Preview next exercise' : undefined}>
    <span className="flex items-center gap-3">
      BLOCK {block+1} OF {segments.length} <b>·　{type}</b>
      <b className="ml-auto font-mono text-[25px]">ROUND {round} OF {rounds}</b>
    </span>
    <span className="flex items-center gap-5 text-[19px] font-mono text-[var(--text-muted)]">
      <span className="flex flex-1" style={{gap:Math.min(7,200/segments.length)}}>
        {segments.map(({count,filled},i)=><span key={i} className="block-track" style={{flex:count}}
          aria-current={i===block?'step':undefined}><span style={{width:100*filled/count+'%'}}/></span>)}
      </span>
      STEP {index+1} / {steps.length}
    </span>
    <span className="flex gap-[14px]">
      {moves.map(sets=>{
        const current = sets.indexOf(steps[index]);
        const target = sets.find(s=>s.stepIndex>=index) ?? sets[sets.length-1];
        const prescription = target.targetSeconds
          ? (isTimedOnly(target)?'':target.targetReps+'+')+target.targetSeconds+'s' : target.targetReps;
        const n = sets.length;
        const slots = n>5 ? 3 : 5;
        const start = Math.max(0,Math.min(current-Math.floor(slots/2),n-slots));
        const caption = n>5 ? sets.filter(s=>done.has(s.stepIndex)).length+'/'+n+' · ' : n+'×';
        return <span className="progress-move" key={sets[0].stepIndex} aria-current={current>=0?'step':undefined}>
          <span className="block truncate">{exercises.find(ex=>ex.id===target.exerciseId)?.name ?? 'Exercise not found'}</span>
          <span className="flex items-center gap-[10px]">
            {sets.slice(start,start+slots).map(s=>{
              const logged = done.has(s.stepIndex);
              const status = logged ? 'logged' : s===steps[index] ? 'current' : 'pending';
              return <span key={s.stepIndex} className={'progress-mark '+status} aria-label={status}>
                {logged && <Check color={accentText} size={18} strokeWidth={4}/>}
              </span>;
            })}
            <span className="ml-auto font-mono text-[19px] text-[var(--text-muted)]">{caption}{prescription}</span>
          </span>
        </span>;
      })}
    </span>
  </button>;
}
