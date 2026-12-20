import { useEffect, useRef, useState } from 'react';
import { filters, type Filters } from '../utils/companionLibrary';

type Shelf = { stars: string[]; recent: string[]; filters: Filters; updatedAtMs?: number };
type Edit =
  | ({ action: 'merge' } & Shelf)
  | { action: 'favorite'; id: string; enabled: boolean }
  | { action: 'view'; id: string }
  | { action: 'filter'; filters: Filters }
  | { action: 'reset' };

function legacy(user: string): Shelf {
  const empty = { stars: [], recent: [], filters: {} };
  try {
    const data = JSON.parse(localStorage.getItem('programShelf:' + user) || '{}');
    const f = JSON.parse(localStorage.getItem('swonal:programFilters:' + user) || '{}');
    const ids = (list: unknown) =>
      Array.isArray(list) ? list.filter((v) => typeof v === 'string' && v.length && v.length <= 128) : [];
    return {
      stars: ids(data?.stars).slice(0, 5000),
      recent: ids(data?.recent).slice(0, 20),
      filters: Object.fromEntries(
        filters.filter((k) => typeof f?.[k] === 'string' && f[k]).map((k) => [k, f[k]]),
      ),
    };
  } catch {
    return empty;
  }
}

// Keep unsent edits across remounts/restarts. Sharing the outbox also serializes a request
// that is still completing when the same profile's view is reopened.
type Outbox = { edits: Edit[]; saved: Shelf; busy: boolean; initialized: boolean };
const outboxes = new Map<string, Outbox>();
const outboxKey = (user: string) => 'swonal:programShelfOutbox:' + user;
export function getProgramShelfOutbox(user: string): Outbox {
  const existing = outboxes.get(user);
  if (existing) return existing;
  const result: Outbox = { edits: [], saved: legacy(user), busy: false, initialized: false };
  try {
    const stored = JSON.parse(localStorage.getItem(outboxKey(user)) || 'null');
    if (stored && Array.isArray(stored.edits) && Array.isArray(stored.saved?.stars) &&
        Array.isArray(stored.saved?.recent) && stored.saved?.filters) {
      result.edits = stored.edits;
      result.saved = stored.saved;
      result.initialized = true;
    }
  } catch { /* storage unavailable; retain in-memory outbox */ }
  outboxes.set(user, result);
  return result;
}
export function persistProgramShelfOutbox(user: string, outbox: Outbox) {
  try {
    if (outbox.edits.length) localStorage.setItem(outboxKey(user), JSON.stringify({ edits: outbox.edits, saved: outbox.saved }));
    else localStorage.removeItem(outboxKey(user));
  } catch { /* storage unavailable; retain in-memory outbox */ }
}

// TrainingPrograms is keyed by profile. Serialize changes so rapid taps cannot arrive out of order.
export function useProgramShelf(user: string, watching: boolean) {
  const [outbox] = useState(() => getProgramShelfOutbox(user));
  const [saved, setSaved] = useState(() => outbox.saved);
  const [offline, setOffline] = useState(() => outbox.edits.length > 0);
  const mounted = useRef(false);
  const url = '/api/program-library/shelf?userId=' + encodeURIComponent(user);
  async function refresh() {
    if (outbox.busy) return;
    outbox.busy = true;
    try {
      do {
        const edit = outbox.edits[0];
        const controller = new AbortController();
        const timeout = setTimeout(() => controller.abort(), 10000);
        try {
          const response = await fetch(url, {
            signal: controller.signal,
            cache: 'no-store',
            ...(edit
              ? {
                  method: 'POST',
                  headers: { 'Content-Type': 'application/json' },
                  body: JSON.stringify(edit),
                  keepalive: edit.action !== 'merge',
                }
              : {}),
          });
          if (!response.ok) throw Error();
          const data = await response.json();
          if (
            data?.userId !== user ||
            !Array.isArray(data.stars) ||
            !Array.isArray(data.recent) ||
            !data.filters
          )
            throw Error();
          if (edit) {
            outbox.edits.shift();
            if (edit.action === 'merge') {
              try {
                localStorage.removeItem('programShelf:' + user);
                localStorage.removeItem('swonal:programFilters:' + user);
              } catch {
                /* storage disabled */
              }
            }
          }
          if (!outbox.edits.length) {
            outbox.saved = data;
            if (mounted.current) setSaved((old) =>
              old.updatedAtMs === data.updatedAtMs
                ? old
                : {
                    ...data,
                    filters: filters.every((k) => old.filters[k] === data.filters[k])
                      ? old.filters
                      : data.filters,
                  },
            );
            if (mounted.current) setOffline(false);
          }
          persistProgramShelfOutbox(user, outbox);
        } finally {
          clearTimeout(timeout);
        }
      } while (outbox.edits.length);
    } catch {
      if (mounted.current) setOffline(true);
    } finally {
      outbox.busy = false;
    }
  }
  useEffect(() => {
    mounted.current = true;
    if (!outbox.initialized) {
      outbox.initialized = true;
      const prior = legacy(user);
      if (prior.stars.length || prior.recent.length || Object.keys(prior.filters).length)
        outbox.edits.push({ action: 'merge', ...prior });
      persistProgramShelfOutbox(user, outbox);
    }
    void refresh();
    const tick = () => {
      if (!document.hidden || outbox.edits.length) void refresh();
    };
    const timer = setInterval(tick, watching ? 1500 : 10000);
    document.addEventListener('visibilitychange', tick);
    window.addEventListener('online', tick);
    return () => {
      mounted.current = false;
      clearInterval(timer);
      document.removeEventListener('visibilitychange', tick);
      window.removeEventListener('online', tick);
    };
  }, [user, watching]);
  function send(edit: Edit, next: Shelf) {
    outbox.edits.push(edit);
    outbox.saved = { ...next, updatedAtMs: undefined };
    persistProgramShelfOutbox(user, outbox);
    setSaved(outbox.saved);
    void refresh();
  }
  function shelf(field: 'stars' | 'recent', id: string) {
    if (field === 'stars') {
      const enabled = !outbox.saved.stars.includes(id);
      send(
        { action: 'favorite', id, enabled },
        { ...outbox.saved, stars: enabled ? [...outbox.saved.stars, id] : outbox.saved.stars.filter((v) => v !== id) },
      );
    } else
      send(
        { action: 'view', id },
        { ...outbox.saved, recent: [id, ...outbox.saved.recent.filter((v) => v !== id)].slice(0, 20) },
      );
  }
  function update(values: Filters) {
    if (!Object.keys(values).length) send({ action: 'reset' }, { ...outbox.saved, filters: {} });
    else send({ action: 'filter', filters: values }, { ...outbox.saved, filters: { ...outbox.saved.filters, ...values } });
  }
  return { saved, shelf, update, offline };
}
