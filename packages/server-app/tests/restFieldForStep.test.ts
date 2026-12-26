import { describe, expect, it } from 'vitest';
import { restFieldForStep } from '../src/client/src/utils/setPlan';
import type { RoutineStep } from '../src/client/src/types';

const step = (restSeconds: number) => ({ restSeconds }) as RoutineStep;

describe('restFieldForStep (the rest a Companion sends with a logged set)', () => {
  it('sends the routine step\'s own rest, 0 included', () => {
    expect(restFieldForStep(step(75))).toEqual({ restSeconds: 75 });
    expect(restFieldForStep(step(0))).toEqual({ restSeconds: 0 });
  });

  it('uses the kiosk default only between catalog steps without any scheduled rests', () => {
    const first = {...step(0), sourceSet:'Block 1', stepIndex:0};
    const last = {...first,stepIndex:1};
    expect(restFieldForStep(first,[first,last])).toEqual({});
    expect(restFieldForStep(first)).toEqual({restSeconds:0});
    expect(restFieldForStep(last,[first,last])).toEqual({restSeconds:0});
    expect(restFieldForStep(first,[first,step(45)])).toEqual({restSeconds:0});
    expect(restFieldForStep({...step(0),stepIndex:0},[step(0),step(0)])).toEqual({restSeconds:0});
  });

  it('leaves it out in a free lift, so the kiosk uses the lifter\'s Default Rest', () => {
    expect(restFieldForStep(null)).toEqual({});
    expect(restFieldForStep(undefined)).toEqual({});
    expect(JSON.parse(JSON.stringify({ a: 1, ...restFieldForStep(null) }))).toEqual({ a: 1 });
  });
});
