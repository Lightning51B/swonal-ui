import fs from 'node:fs';
import path from 'node:path';
import { describe, expect, it } from 'vitest';

// No React test harness: pins the wiring from source. The Companion's Start queues the workout to the kiosk only
// once the start has been answered: a start that goes ahead clears the kiosk's queued workout, and that must not
// wipe the workout this same tap queues.
const src = (rel: string) =>
  fs.readFileSync(path.resolve(__dirname, '../src/client/src', rel), 'utf8').replace(/\r\n/g, '\n');

// A picker definition can have a different author. The active lifter owns both
// requests, while a revision check must still read the original definition.
const pickerStart = 'startWorkoutTemplate({...tpl,userId:activeUser.id,definitionUserId:tpl.userId}, isSyncHub)';
const calendarStart = 'startWorkoutTemplate(tpl, isSyncHub)';

describe("the Companion's Start of a workout", () => {
  it('reports how the start ended', () => {
    const hook = src('hooks/useSwonalState.ts');
    const start = hook.indexOf('\n  const startWorkoutTemplate = useCallback(');
    const body = hook.slice(start, hook.indexOf('\n  const ', start + 1));
    expect(body).toContain('Promise<WorkoutStartOutcome>');
    expect(body).toContain("return 'started';");
    expect(body).toContain("return 'failed';");
    expect(hook).toContain("export type WorkoutStartOutcome = 'started' | 'failed' | 'superseded';");
  });

  it('leaves replacement to the Home Server queue request for both picker and program starts', () => {
    const view = src('components/CompanionView.tsx');
    expect(view.split(pickerStart)).toHaveLength(2);
    expect(view.split(calendarStart)).toHaveLength(2);
    const hook = src('hooks/useSwonalState.ts');
    expect(hook).toContain('replaceQueueOnHub = false');
    expect(hook).toContain('if (queuedWhenTapped && !replaceQueueOnHub) {');
  });

  it('queues the workout to the kiosk only after the start was answered', () => {
    const view = src('components/CompanionView.tsx');
    const at = view.indexOf(pickerStart);
    expect(at).toBeGreaterThanOrEqual(0);
    const handler = view.slice(view.lastIndexOf('onClick={', at), view.indexOf('</button>', at));
    expect(handler).toContain('if (!activeUser) return;');
    expect(handler).toContain('void ' + pickerStart + '.then(result => {');
    expect(handler).toContain('return queueTemplateToTonal(tpl.id, tpl.name, activeUser.id)');
    expect(handler).toContain("if (current() && shouldQueueAfterStart(result, requiresProgramTargets(tpl.blocks)))");
    // Nowhere else in that handler.
    expect(handler.split('queueTemplateToTonal(').length - 1).toBe(1);
  });
});

it('retains explicit Save & Send and picker deliveries across tab changes', () => {
  const view = src('components/CompanionView.tsx');
  expect(view).toContain('andQueue ? beginSelection(undefined, true)');
  expect(view).toContain('const current = beginSelection(activeUser.id, true)');
  expect(src('components/TrainingPrograms.tsx')).toContain('generation.current === selected && (deliverQueue || page === navigation.current)');
});
