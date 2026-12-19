import { it, expect } from 'vitest';
import { flattenTemplateBlocks } from '../src/client/src/hooks/useSwonalState';

it('uses each target once in a superset alongside a legacy item', () => {
  const item = {
    exerciseId: 'row',
    sets: 2,
    targetReps: 8,
    mode: 'standard' as const,
    modifierPct: 0,
    targetWeightLb: 5,
  };
  const steps = flattenTemplateBlocks([
    {
      blockType: 'SUPERSET',
      restSeconds: 30,
      items: [
        {
          ...item,
          autoWeight: true,
          setTargets: [
            { reps: 12, programLoadPct: 60, restSeconds: 0 },
            { reps: 6, programLoadPct: 100, note: 'Pause', mode: 'eccentric' },
          ],
        },
        { ...item, exerciseId: 'press' },
      ],
    },
  ]);
  expect(steps.map((s) => [s.exerciseId, s.setNumber, s.targetReps, s.restSeconds])).toEqual([
    ['row', 1, 12, 0],
    ['press', 1, 8, 30],
    ['row', 2, 6, 30],
    ['press', 2, 8, 30],
  ]);
  expect(steps[2]).toMatchObject({
    totalSetsInItem: 2,
    note: 'Pause',
    mode: 'eccentric',
    modifierPct: 25,
    programLoadPct: 100,
  });
});
