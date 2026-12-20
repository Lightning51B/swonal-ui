import { afterEach, expect, it, vi } from 'vitest';

afterEach(() => { vi.unstubAllGlobals(); vi.resetModules(); });

it('reopens an offline profile with its ordered edits and retries only unacknowledged edits', async () => {
  const values = new Map<string, string>();
  vi.stubGlobal('localStorage', {
    getItem: (key: string) => values.get(key) ?? null,
    setItem: (key: string, value: string) => values.set(key, value),
    removeItem: (key: string) => values.delete(key),
  });
  const first = await import('../src/client/src/components/useProgramShelf');
  const offline = first.getProgramShelfOutbox('u1');
  offline.edits.push({ action: 'favorite', id: 'p', enabled: true }, { action: 'filter', filters: { Goal: 'Strength' } });
  offline.saved = { stars: ['p'], recent: [], filters: { Goal: 'Strength' } };
  first.persistProgramShelfOutbox('u1', offline);
  expect(first.getProgramShelfOutbox('u1')).toBe(offline); // same-tab remount serializes in-flight edits
  expect(first.getProgramShelfOutbox('u2').edits).toEqual([]);

  vi.resetModules(); // Simulate closing and reopening the browser.
  const reopened = await import('../src/client/src/components/useProgramShelf');
  const pending = reopened.getProgramShelfOutbox('u1');
  expect(pending.saved).toEqual(offline.saved);
  expect(pending.edits).toEqual(offline.edits);
  pending.edits.shift();
  reopened.persistProgramShelfOutbox('u1', pending);
  vi.resetModules();
  const retry = await import('../src/client/src/components/useProgramShelf');
  const remaining = retry.getProgramShelfOutbox('u1');
  expect(remaining.edits).toEqual([{ action: 'filter', filters: { Goal: 'Strength' } }]);
  remaining.edits.shift();
  retry.persistProgramShelfOutbox('u1', remaining);
  vi.resetModules();
  const acknowledged = await import('../src/client/src/components/useProgramShelf');
  expect(acknowledged.getProgramShelfOutbox('u1').edits).toEqual([]);
});
