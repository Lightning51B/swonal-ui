import { afterEach, expect, it, vi } from 'vitest';
import { closeLoadedLibrary, readCurrentTemplate, shouldQueueAfterStart, startOwnerMatches } from '../src/client/src/utils/workoutStart';
import type { WorkoutTemplate } from '../src/client/src/types';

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
