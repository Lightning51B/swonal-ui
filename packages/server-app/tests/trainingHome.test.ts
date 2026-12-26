import { describe, expect, it } from 'vitest';
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { ProfilePage, TrainingHome, nextProgram } from '../src/client/src/components/TrainingHome';

describe('Kiosk training home', () => {
  const ui = { activeUser: { id: 'a', name: 'Alex' }, users: [{}], telemetry: {}, routineSteps: [] };
  const render = (sessionState = {}) => renderToStaticMarkup(createElement(TrainingHome, {
    swonal: { ...ui, sessionState } as any, go: () => {}, accentTextColor: 'black',
  }));
  it('separates household selection from the selected profile’s home', () => {
    const html = renderToStaticMarkup(createElement(ProfilePage, {
      users: [{id:'a', name:'Alex'}, {id:'b', name:'Taylor'}] as any, choose: () => {},
    }));
    expect(html).toContain('Who’s training?');
    expect(html).toContain('Taylor');
    expect(html).not.toContain('Free Lift');
    expect(render()).toContain('Profiles');
    expect(render({activeSessionId:'s'})).not.toContain('Profiles');
  });
  it('offers independent training without program support', () => {
    const html = render();
    for (const label of ['Free Lift', 'Saved routines', 'Exercises', 'Progress']) expect(html).toContain(label);
    expect(html).not.toContain('Browse programs');
  });
  it.each([{activeSessionId: 's'}, {partnerModeEnabled: true}, {queuedWorkout: {}}])('protects ongoing training %j', state => {
    expect(render(state)).toContain('Return to training');
    expect(render(state)).not.toContain('Free Lift');
  });
  it('skips completed and inactive plans even with repeated templates', () => {
    const plan = { weeks: [['x','x']], completed: 1, run: { status: 'active' } } as any;
    expect(nextProgram([{...plan, completed: 2}, {...plan, run: {status:'paused'}}, plan])).toBe(plan);
  });
});
