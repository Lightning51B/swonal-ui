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

// TrainingPrograms is keyed by profile. Serialize changes so rapid taps cannot arrive out of order.
export function useProgramShelf(user: string, watching: boolean) {
  const [saved, setSaved] = useState(() => legacy(user));
  const [offline, setOffline] = useState(false);
  const queue = useRef<Edit[]>([]);
  const busy = useRef(false);
  const url = '/api/program-library/shelf?userId=' + encodeURIComponent(user);
  const initialized = useRef(false);
  async function refresh() {
    if (busy.current) return;
    busy.current = true;
    try {
      do {
        const edit = queue.current[0];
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
            queue.current.shift();
            if (edit.action === 'merge') {
              try {
                localStorage.removeItem('programShelf:' + user);
                localStorage.removeItem('swonal:programFilters:' + user);
              } catch {
                /* storage disabled */
              }
            }
          }
          if (!queue.current.length) {
            setSaved((old) =>
              old.updatedAtMs === data.updatedAtMs
                ? old
                : {
                    ...data,
                    filters: filters.every((k) => old.filters[k] === data.filters[k])
                      ? old.filters
                      : data.filters,
                  },
            );
            setOffline(false);
          }
        } finally {
          clearTimeout(timeout);
        }
      } while (queue.current.length);
    } catch {
      setOffline(true);
    } finally {
      busy.current = false;
    }
  }
  useEffect(() => {
    if (!initialized.current) {
      initialized.current = true;
      const prior = legacy(user);
      if (prior.stars.length || prior.recent.length || Object.keys(prior.filters).length)
        queue.current.push({ action: 'merge', ...prior });
    }
    void refresh();
    const tick = () => {
      if (!document.hidden || queue.current.length) void refresh();
    };
    const timer = setInterval(tick, watching ? 1500 : 10000);
    document.addEventListener('visibilitychange', tick);
    window.addEventListener('online', tick);
    return () => {
      clearInterval(timer);
      document.removeEventListener('visibilitychange', tick);
      window.removeEventListener('online', tick);
    };
  }, [user, watching]);
  function send(edit: Edit, next: Shelf) {
    queue.current.push(edit);
    setSaved({ ...next, updatedAtMs: undefined });
    void refresh();
  }
  function shelf(field: 'stars' | 'recent', id: string) {
    if (field === 'stars') {
      const enabled = !saved.stars.includes(id);
      send(
        { action: 'favorite', id, enabled },
        { ...saved, stars: enabled ? [...saved.stars, id] : saved.stars.filter((v) => v !== id) },
      );
    } else
      send(
        { action: 'view', id },
        { ...saved, recent: [id, ...saved.recent.filter((v) => v !== id)].slice(0, 20) },
      );
  }
  function update(values: Filters) {
    if (!Object.keys(values).length) send({ action: 'reset' }, { ...saved, filters: {} });
    else send({ action: 'filter', filters: values }, { ...saved, filters: { ...saved.filters, ...values } });
  }
  return { saved, shelf, update, offline };
}
