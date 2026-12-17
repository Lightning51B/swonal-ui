import { expect, it } from 'vitest';
import { calendarDays, localDay } from '../src/client/src/utils/programCalendar';
import { programMode, programWeight } from '../src/programModes';
import { stepLoadMessage, routineStepLoad } from '../src/client/src/utils/motorCommands';
import { effectiveModifierPct } from '../src/server/utils/units';
import { libraryBlocks } from '../src/server/services/libraryEnrollment';

it('anchors enrollment to today and shifts missed days with the original rest gaps', () => {
  const createdAtMs = new Date(2026, 2, 7, 23).getTime();
  const start = localDay(createdAtMs);
  const plan = {
    createdAtMs,
    weeks: [
      ['a', 'b', 'c'],
      ['a', 'b', 'c'],
    ],
    cadence: [0, 1, 4],
  };
  const dates = (today: number, history: { completedAtMs: number; exercises: string[] }[] = []) =>
    calendarDays({ ...plan, history }, start + today).map((d) => d - start);
  expect(dates(0)).toEqual([0, 1, 4, 7, 8, 11]);
  expect(dates(2)).toEqual([2, 3, 6, 9, 10, 13]);
  const first = { completedAtMs: createdAtMs, exercises: ['Press'] };
  expect(dates(3, [first])).toEqual([0, 3, 6, 9, 10, 13]);
  expect(dates(5, [first, { ...first, completedAtMs: new Date(2026, 2, 10, 11).getTime() }])).toEqual([
    0, 3, 6, 9, 10, 13,
  ]);
});

it('keeps source order, time and rest, refuses missing exercises and preserves program modes', () => {
  const lift = {
    position: 1,
    block: 1,
    movement: 'Press',
    exerciseId: 'p',
    matchMethod: 'name',
    reps: 8,
    seconds: null,
    warmUp: 0,
    weightPercentage: 95,
    modes: 'chains',
  };
  const gear = new Map([['p', 'BAR']]);
  const rows = [
    lift,
    { ...lift, position: 2, matchMethod: 'rest', reps: null, seconds: 30 },
    { ...lift, position: 3, reps: null, seconds: 45 },
  ];
  const grouped = libraryBlocks([
    lift, { ...lift, position: 2 }, { ...rows[1], position: 3 }, { ...rows[2], position: 4 },
  ], gear);
  expect(grouped.flatMap((block) => block.items.map(() => block.restSeconds))).toEqual([0, 30, 0]);
  const blocks = libraryBlocks(rows, gear);
  expect(blocks.map((b) => b.restSeconds)).toEqual([30, 0]);
  expect(blocks[0].items[0]).toMatchObject({
    mode: 'chains',
    modifierPct: 25,
    autoWeight: true,
    programLoadPct: 95,
    targetWeightLb: 5,
    targetReps: 8,
    accessory: 'BAR',
  });
  expect(blocks[1].items[0]).toMatchObject({ targetSeconds: 45, targetReps: 1 });
  expect(() => libraryBlocks(rows, new Map())).toThrow('Missing exercise');
});

it('maps the V1 curve and assist independently and resets on a standard set', () => {
  const rows = [
    'spotter, eccentric',
    'dropSet, flex',
    'chains, burnout',
    'chains,eccentric,spotter',
    null,
  ].map((modes, i) => ({
    position: i + 1,
    block: 1,
    movement: 'Row',
    exerciseId: 'x',
    matchMethod: 'name',
    reps: 10,
    seconds: null,
    warmUp: 0,
    modes,
  }));
  const items = libraryBlocks(rows, new Map([['x', 'HANDLES']]))[0].items;
  expect(items.map((i) => i.mode)).toEqual([
    'eccentric+spotter',
    'smart_flex+burnout',
    'chains+burnout',
    'spotter',
    'standard',
  ]);
  expect(items.map((i) => i.modifierPct)).toEqual([25, 25, 25, 0, 0]);
  expect(libraryBlocks(rows, new Map([['x', 'BODYWEIGHT']]))[0].items[0]).toMatchObject({
    mode: 'standard',
    autoWeight: false,
    modifierPct: 0,
  });
  expect(programMode('progressive').mode).toBe('standard');
  expect(programMode('spotter, burnout').mode).toBe('spotter');
  expect(() => libraryBlocks([{ ...rows[0], weightPercentage: 101 }], new Map([['x', 'BAR']]))).toThrow();
});

it('sizes composite loads for V1 and passes the original working percentage separately', () => {
  const load = routineStepLoad({
    exerciseId: 'x',
    mode: 'eccentric+spotter',
    targetReps: 10,
    modifierPct: 25,
    autoWeight: true,
    targetWeightLb: 200,
    programLoadPct: 84,
  });
  expect(stepLoadMessage('id', 'u', 'BAR', load)).toMatchObject({
    auto: true,
    profile: 'eccentric+spotter',
    modifier_pct: 25,
    weight_lb: 160,
    programLoadPct: 84,
  });
  expect(effectiveModifierPct('eccentric+spotter', 95)).toBe(60);
  expect(programWeight(100, 8, 100, 115)).toBe(80);
  expect(programWeight(60, 8, 100, 115)).toBe(48);
  expect(programWeight(60, 8)).toBe(5);
});

it('keeps chosen weekdays across missed days, allowing one date exception', () => {
  const createdAtMs = new Date(2026, 2, 9, 12).getTime();
  const start = localDay(createdAtMs);
  const plan = {
    createdAtMs,
    weeks: [['a', 'b', 'c']],
    run: { weekdays: [1, 3, 5], moves: { 1: start + 5 } },
  };
  expect(calendarDays(plan, start + 1)).toEqual([start + 2, start + 5, start + 7]);
});

it('keeps circuit position and drop-set provenance without expanding rounds twice', () => {
  const steps = libraryBlocks(
    [
      {
        position: 1,
        block: 2,
        sourceRound: 3,
        repetition: 2,
        repetitionTotal: 2,
        exerciseId: 'x',
        movement: 'Curl',
        matchMethod: 'name',
        reps: 6,
        seconds: null,
        warmUp: 0,
        modes: 'dropSet',
      },
    ],
    new Map([['x', 'BAR']]),
  );
  expect(steps[0].items).toHaveLength(1);
  expect(steps[0].items[0].sourceSet).toBe('Block 2 · Round 3 · Set 2/2 · Drop Set (V1 Burnout)');
});
