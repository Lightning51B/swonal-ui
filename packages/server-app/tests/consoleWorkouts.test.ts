import { expect, it } from 'vitest';
import { matchesDuration, previewTarget, workoutCard } from '../src/client/src/components/ConsoleWorkouts';

it('keeps the original program searchable under a body focus and compact workout title', () => {
  const card = workoutCard({id:'a', title:'SL: Strength - Part 1/Weeks1-4 - WO2 (W1D2)',
    area:'UPPER BODY', programs:'Original plan', level:'ALL', seconds:1800});
  expect(card).toMatchObject({name:'Workout 2', sub:'WO2 (W1D2)', area:'Upper body', source:'Strength', level:'All levels'});
  expect(card.search).toContain('original plan');
  expect(matchesDuration(card.minutes,'Under 30 min')).toBe(false);
  expect(matchesDuration(card.minutes,'30–45 min')).toBe(true);
  expect(matchesDuration(45,'30–45 min')).toBe(false);
  expect(matchesDuration(45,'45+ min')).toBe(true);
  expect(matchesDuration(0,'Under 30 min')).toBe(false);
  expect(matchesDuration(0,'')).toBe(true);
});

it('hides the placeholder rep only for timed sets', () => {
  expect(previewTarget({ targetReps: 1, targetSeconds: 30 })).toBe('30 sec');
  expect(previewTarget({ targetReps: 8, targetSeconds: 30 })).toBe('8 reps · 30 sec');
  expect(previewTarget({ targetReps: 1 })).toBe('1 rep');
});
