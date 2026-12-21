import type { WorkoutTemplate } from '../types';

// A trainer start can announce its new owner before answering the HTTP request.
// A manual switch, or leaving and returning to that owner, is a different selection.
export function startOwnerMatches(target: string, chosen: string | null, changes: number, switched: boolean) {
  return !switched && (changes === 0 || (changes === 1 && chosen === target));
}

export function shouldQueueAfterStart(result: 'started' | 'failed' | 'superseded', native: boolean) {
  return result === 'started' || (result === 'failed' && !native);
}

export async function readCurrentTemplate(userId: string, id: string, signal: AbortSignal,
  displayed?: WorkoutTemplate): Promise<WorkoutTemplate> {
  const response = await fetch('/api/templates?archived=include&userId=' + encodeURIComponent(userId), {
    signal, cache: 'no-store',
  });
  if (!response.ok) throw new Error('Could not verify workout');
  const templates: WorkoutTemplate[] = await response.json();
  const latest = templates.find(t => t.id === id && t.userId === userId);
  if (signal.aborted || !latest || (displayed && (displayed.userId !== userId ||
      displayed.id !== id || JSON.stringify(latest.blocks) !== JSON.stringify(displayed.blocks)))) {
    throw new Error('Workout changed. Refresh before starting.');
  }
  return latest;
}

export function closeLoadedLibrary(dialog: Pick<HTMLDialogElement, 'open' | 'close'> | null, engaged: boolean) {
  if (engaged && dialog?.open) dialog.close();
}
