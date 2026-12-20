import { afterEach, expect, it, vi } from 'vitest';

afterEach(() => { vi.unstubAllGlobals(); vi.resetModules(); });

it('preserves independent edits from two tabs and acknowledges only the sent edit', async () => {
  const values = new Map<string, string>();
  vi.stubGlobal('localStorage', {
    get length() { return values.size; },
    key: (index: number) => [...values.keys()][index] ?? null,
    getItem: (key: string) => values.get(key) ?? null,
    setItem: (key: string, value: string) => values.set(key, value),
    removeItem: (key: string) => values.delete(key),
  });
  const first = await import('../src/client/src/components/useProgramShelf');
  const offline = first.getProgramShelfOutbox('u1');
  first.enqueueProgramShelfEdit('u1', offline, { action: 'favorite', id: 'p', enabled: true },
    { stars: ['p'], recent: [], filters: {} });
  expect(first.getProgramShelfOutbox('u1')).toBe(offline);
  expect(first.getProgramShelfOutbox('u2').edits).toEqual([]);

  vi.resetModules();
  const second = await import('../src/client/src/components/useProgramShelf');
  const otherTab = second.getProgramShelfOutbox('u1');
  second.enqueueProgramShelfEdit('u1', otherTab, { action: 'filter', filters: { Goal: 'Strength' } },
    { stars: ['p'], recent: [], filters: { Goal: 'Strength' } });
  first.acknowledgeProgramShelfEdit(offline, offline.edits[0]);
  expect(second.loadPendingEdits('u1').map(item => item.edit)).toEqual([
    { action: 'filter', filters: { Goal: 'Strength' } },
  ]);
  vi.resetModules();
  const reopened = await import('../src/client/src/components/useProgramShelf');
  const pending = reopened.getProgramShelfOutbox('u1');
  expect(pending.saved.filters).toEqual({ Goal: 'Strength' });
  reopened.acknowledgeProgramShelfEdit(pending, pending.edits[0]);
  expect(reopened.loadPendingEdits('u1')).toEqual([]);
});
