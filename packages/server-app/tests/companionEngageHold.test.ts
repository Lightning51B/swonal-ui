import { readFileSync } from 'node:fs';
import { afterEach, expect, it, vi } from 'vitest';
import { createEngageHold } from '../src/client/src/utils/companionEngageHold';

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
  expect(view).toMatch(/cancelHoldEngage\(\);\s*return sendWeightEnabled\(enabled\)/);
  expect(view).toContain('useLayoutEffect(() => cancelHoldEngage,');
  expect(view).toContain('onClick={() => setWeightEnabled(false)}>WEIGHT OFF');
});
