import { readFileSync } from 'node:fs';
import { afterEach, expect, it, vi } from 'vitest';
import type { OwedLoadFrame } from '../src/client/src/utils/owedStepLoad';
import { createEngageHold, watchCutout } from '../src/client/src/utils/companionEngageHold';

afterEach(() => { vi.useRealTimers(); });

it('cancels a multi-touch hold before Home, weight off or teardown and allows a fresh hold', () => {
  vi.useFakeTimers();
  const engage = vi.fn();
  const holding = vi.fn();
  const hold = createEngageHold(holding);
  hold.begin(engage);
  vi.advanceTimersByTime(200);
  hold.begin(engage);
  vi.advanceTimersByTime(249);
  hold.cancel();
  hold.cancel();
  vi.advanceTimersByTime(500);
  expect(holding).toHaveBeenLastCalledWith(false);
  expect(engage).not.toHaveBeenCalled();
  hold.begin(engage);
  vi.advanceTimersByTime(449);
  expect(engage).not.toHaveBeenCalled();
  vi.advanceTimersByTime(1);
  expect(engage).toHaveBeenCalledTimes(1);
});

it('cancels before changing tabs or sending weight off and on Remote teardown', () => {
  const view = readFileSync('src/client/src/components/CompanionView.tsx', 'utf8');
  expect(view).toMatch(/const selectTab = useCallback\([^{}]+\{\s*cancelHoldEngage\(\);/);
  expect(view).toMatch(/cancelHoldEngage\(\);\s*if \(enabled && swonal.safetyEvent\) return false;\s*return sendWeightEnabled\(enabled, 'preserve'\)/);
  const deps = view.match(/useLayoutEffect\(\(\) => cancelHoldEngage, \[([^\]]+)\]\)/)?.[1];
  expect(deps?.split(',').map(dep => dep.trim())).toEqual(expect.arrayContaining([
    'cancelHoldEngage', 'tab', 'activeUser?.id', 'activeExercise?.id', 'isSyncHub',
    'showInitialBootstrapState', 'telemetry.weight_enabled', 'swonal.safetyEvent',
  ]));
  expect(view).toContain('onClick={() => setWeightEnabled(false)}>WEIGHT OFF');
});

it('gates both engage gestures on cutout while keeping stop and acknowledgment separate', () => {
  const view = readFileSync('src/client/src/components/CompanionView.tsx', 'utf8');
  expect(view).toContain('const canEngage = !telemetry.weight_enabled && !swonal.safetyEvent;');
  expect(view).toContain('if (canEngage) begin(toggleWeight)');
  expect(view).toMatch(/onDoubleClick=\{\(\) => \{\s*if \(canEngage\) \{\s*cancelHoldEngage\(\);\s*toggleWeight\(\)/);
  expect(view).toContain('if (verifiedCutout === swonal.safetyEvent && cutout.current?.canAcknowledge()) swonal.clearSafetyEvent()');
  expect(view).toContain('disabled={verifiedCutout !== swonal.safetyEvent}');
  expect(view).toContain("swonal.safetyEvent || tab === 'remote' ||");
  expect(view).toMatch(/!isSyncHub && \(swonal.safetyEvent \|\| [^;]+?<footer[^;]+?setWeightEnabled\(false\)\}>WEIGHT OFF/);
  expect(view).not.toContain('Acknowledging leaves the weight off');
  expect(view).toContain('disabled={!telemetry.weight_enabled && !!swonal.safetyEvent}');
});

it('requires a recent off report for manual verification of each cutout and invalidates stale or disconnected readings', () => {
  vi.useFakeTimers();
  const ready = vi.fn();
  const unsubscribe = vi.fn();
  let receive!: (frame: OwedLoadFrame & { motor_state?: string }) => void;
  const start = () => watchCutout(cb => { receive = cb; return unsubscribe; }, ready);
  const guard = start();
  const off = { weight_enabled: false };
  expect(guard.canAcknowledge()).toBe(false);
  for (const invalid of [{ ...off, link_lost: true }, { ...off, snapshot: true }, { weight_enabled: true }, { ...off, motor_state: 'FAULT' }, {}]) {
    receive(off);
    expect(guard.canAcknowledge()).toBe(true);
    receive(invalid);
    expect(guard.canAcknowledge()).toBe(false);
    expect(ready).toHaveBeenLastCalledWith(false);
  }
  receive(off);
  vi.advanceTimersByTime(501);
  expect(guard.canAcknowledge()).toBe(false);
  receive(off);
  guard.dispose();
  expect(unsubscribe).toHaveBeenCalledOnce();
  expect(guard.canAcknowledge()).toBe(false);
  const next = start();
  expect(next.canAcknowledge()).toBe(false);
  receive(off);
  expect(next.canAcknowledge()).toBe(true);
  next.dispose();
});
