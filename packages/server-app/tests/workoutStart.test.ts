import { afterEach, expect, it, vi } from 'vitest';
import { stepLoadMessage } from '../src/client/src/utils/motorCommands';
import { canLoadExercise, sessionMatchesStart, verifyWorkoutRevision, workoutRevision, invalidateWorkoutData, unchangedWorkout, closeLoadedLibrary, readCurrentTemplate, shouldQueueAfterStart, startOwnerMatches } from '../src/client/src/utils/workoutStart';
import type { Exercise, WorkoutTemplate } from '../src/client/src/types';

afterEach(() => { vi.unstubAllGlobals(); });

it('keeps the trainer-activated owner but never a different, manually chosen or reselected lifter', () => {
  expect(startOwnerMatches('B', 'A', 0, false)).toBe(true);
  expect(startOwnerMatches('B', 'B', 1, false)).toBe(true);
  expect(startOwnerMatches('B', 'C', 1, false)).toBe(false);
  expect(startOwnerMatches('B', 'B', 1, true)).toBe(false);
  expect(startOwnerMatches('B', 'B', 2, false)).toBe(false);
});

it('queues refused ordinary workouts, never refused native or superseded choices', () => {
  for (const native of [false, true]) {
    expect(shouldQueueAfterStart('started', native)).toBe(true);
    expect(shouldQueueAfterStart('failed', native)).toBe(!native);
    expect(shouldQueueAfterStart('superseded', native)).toBe(false);
  }
});

it('closes the modal on engagement even if it was opened while disengaged', () => {
  const dialog = { open: true, close: vi.fn() };
  closeLoadedLibrary(dialog, false);
  expect(dialog.close).not.toHaveBeenCalled();
  closeLoadedLibrary(dialog, true);
  expect(dialog.close).toHaveBeenCalledOnce();
});

it('refuses same-ID load edits and returns only the current prescription on retry', async () => {
  const template = (targetWeightLb: number) => ({
    id: 'routine', userId: 'owner', blocks: [{ items: [{ targetWeightLb }] }],
  } as WorkoutTemplate);
  const signal = new AbortController().signal;
  vi.stubGlobal('fetch', async () => Response.json([template(10)]));
  await expect(readCurrentTemplate('owner', 'routine', signal, template(60))).rejects.toThrow('changed');
  await expect(readCurrentTemplate('owner', 'routine', signal, template(10))).resolves.toEqual(template(10));
  await expect(readCurrentTemplate('other', 'routine', signal)).rejects.toThrow('changed');
});

it('rejects a delayed calendar read invalidated before its response', async () => {
  vi.stubGlobal('fetch', async () => {
    invalidateWorkoutData();
    return Response.json([{ id: 'routine', userId: 'owner', blocks: [] }]);
  });
  await expect(readCurrentTemplate('owner', 'routine', new AbortController().signal)).rejects.toThrow('changed');
});

it('accepts unrelated edits but refuses a changed attachment during start', async () => {
  const template = { id: 'routine', userId: 'owner', blocks: [{ items: [{ exerciseId: 'press' }] }] } as WorkoutTemplate;
  const old = [{ id: 'press', accessory: 'BAR' }] as Exercise[];
  let accessory = 'BAR';
  vi.stubGlobal('fetch', async (url: string) => Response.json(url === '/api/exercises'
    ? [{ id: 'press', accessory, mediaUrl: '/updated' }] : [template, { id: 'other' }]));
  invalidateWorkoutData();
  expect(await unchangedWorkout('owner', template, old)).toBe(true);
  accessory = 'HANDLES';
  expect(await unchangedWorkout('owner', template, old)).toBe(false);
});

it('retries invalidated reads and rejects a different session observed during verification', async () => {
  const template = { id: 'routine', userId: 'owner', blocks: [{ items: [{ exerciseId: 'press' }] }] } as WorkoutTemplate;
  const exercises = [{ id: 'press', accessory: 'BAR' }] as Exercise[];
  let current = 'A';
  let checks = 0;
  vi.stubGlobal('fetch', async (url: string) => {
    if (url !== '/api/exercises') return Response.json([template]);
    if (++checks === 1) invalidateWorkoutData();
    else current = 'B';
    return Response.json(exercises);
  });
  const verified = await verifyWorkoutRevision('owner', template, exercises);
  expect(verified).toBe(workoutRevision());
  expect(checks).toBe(2);
  expect(sessionMatchesStart('A', current)).toBe(false);
  expect(sessionMatchesStart('A', null)).toBe(false);
  expect(sessionMatchesStart('B', current)).toBe(true);
  expect(stepLoadMessage('load', 'owner', 'BAR', null, 'A')).toMatchObject({ sessionId: 'A' });
});

it('withholds BAR loads until the exercise bootstrap resolves', () => {
  expect(canLoadExercise(undefined, 'BAR')).toBe(false);
  expect(canLoadExercise({ id: 'press' } as Exercise, 'BAR')).toBe(false);
  expect(canLoadExercise({ id: 'press', accessory: 'BAR' } as Exercise, 'BAR')).toBe(true);
});
