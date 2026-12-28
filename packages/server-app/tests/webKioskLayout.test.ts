import { balanceAngle } from '../src/client/src/utils/balanceAngle';
import { describe, expect, it } from 'vitest';
import fs from 'node:fs';
import path from 'node:path';
import { assistAddsToMode, pillModePick } from '../src/client/src/utils/modePicks';

// No React test harness: pin the web kiosk's order, and what must not reach its load dial, from the source.
const view = fs
  .readFileSync(path.resolve(__dirname, '../src/client/src/components/KioskView.tsx'), 'utf8')
  .replace(/\r\n/g, '\n');
const stage = view.slice(view.indexOf('<main '), view.indexOf('</main>'));
const at = (text: string): number => {
  const i = stage.indexOf(text);
  expect(i, text).toBeGreaterThanOrEqual(0);
  return i;
};

describe("the web kiosk is grouped like the machine's own screen", () => {
  it('keeps adjustments in floating sheets and puts the set controls below the dial', () => {
    const order = [
      'activeExercise?.name',
      'Show form demo',
      'Rest Timer',
      'symmetryMetrics.leftLoadPct',
      "panel === 'Quick controls'",
      "panel === 'Adjust resistance'",
      'stepPerArm(',
      "panel === 'Exercise setup'",
      'formatArmTarget(activeExercise)}</span>',
      'ATTACHMENT_BUTTONS.map(',
      'MODE_PILLS.map(',
      'togglePanel(\'Resistance & assist\')',
      'onClick={toggleWeight}',
      'stepRoutine(-1)',
      'stepRoutine(1)',
      '>REPS</p>',
      'completeSet()',
      '<WorkoutProgress ',
      'Session history',
      "togglePanel('Quick controls')",
      'Voice Coach (',
    ].map(at);
    expect(order).toEqual([...order].sort((a, b) => a - b));
  });

  it('labels the pick-one modes apart from the optional assists', () => {
    expect(stage).toContain('RESISTANCE MODE · CHOOSE ONE');
    expect(stage).toContain("ASSIST MODES {assistAdds ? '' : '· Replaces mode'}");
    expect(stage).not.toContain('± Weight');
    expect(stage).toContain("togglePanel('Adjust resistance')");
  });
});

describe('the assist label', () => {
  it('says "adds" only where Spotter or Burnout runs beside the mode', () => {
    for (const mode of ['standard', 'chains', 'chains+spotter']) {
      expect(assistAddsToMode(mode, true), mode).toBe(true);
      expect(pillModePick(mode, 20, 'burnout', true).mode).toBe(mode === 'standard' ? 'burnout' : 'chains+burnout');
    }
    expect(assistAddsToMode('chains', false)).toBe(false);
    expect(pillModePick('chains', 20, 'burnout', false).mode).toBe('burnout');
    expect(assistAddsToMode('bell_eccentric', true)).toBe(false);
    expect(pillModePick('bell_eccentric', 25, 'burnout', true).mode).toBe('burnout');
  });
});

describe('live form', () => {
  it('takes its row back from the rest timer once the weight is on', () => {
    expect(stage).toContain("restSecondsRemaining > 0 && !(telemetry.weight_enabled && telemetryDisplayMode !== 'off') ? (");
  });

  it('shows as soon as the weight is on, before the first rep', () => {
    expect(stage).toContain('aria-label="Performance details"');
    expect(stage).toContain("telemetryDisplayMode !== 'off' &&");
    expect(stage).not.toContain('telemetry.rep_count > 0');
  });
});

describe('SAFETY nothing covers or moves the web kiosk WEIGHT OFF', () => {
  it('keeps the rest timer out of the dial and in the room kept above it', () => {
    const belowTimer = stage.slice(at('onClick={toggleWeight}'));
    // The set controls below the dial also need the rest state for timed intervals.
    const interval = '<ProgramInterval interval={swonal.interval} resting={restSecondsRemaining > 0} />';
    expect(at(interval)).toBeGreaterThan(at('>REPS</p>'));
    expect(belowTimer.replace(interval, '')).not.toContain('restSecondsRemaining');
    expect(stage).toMatch(/absolute inset-x-\[76px\] bottom-3 h-24 z-10">\s*\{restSecondsRemaining > 0 && /);
  });

  it('centers the sheet only when disengaged and dismisses it on live engagement', () => {
    expect(stage).toContain('panel && !telemetry.weight_enabled && !safetyEvent');
    expect(stage).toContain('absolute inset-0 z-40 grid place-items-center');
    expect(view).toContain('if (frame.weight_enabled) dismissUtilities()');
    expect(view.slice(view.indexOf('const dismissUtilities'), view.indexOf('const openLibrary ='))).toContain('setPanel(null)');
    expect(stage.slice(at('onClick={toggleWeight}'))).not.toContain('stepPerArm(');
  });

  it('lays warnings over the exercise card, out of the column', () => {
    const cutout = view.indexOf('{safetyEvent && (');
    expect(cutout).toBeGreaterThanOrEqual(0);
    expect(cutout).toBeLessThan(view.indexOf('<main '));
    expect(view.slice(cutout - 200, cutout)).toContain('absolute inset-x-0 top-4');
  });
});

describe('immersive demo and balance indicator', () => {
  it('places metrics over full-width media, above the mode row', () => {
    expect(stage).not.toContain('Expand form demo');
    expect(stage).toContain("largeDial ? 'h-[350px]' : 'h-[790px]'");
    expect(stage).toContain("largeDial ? 'h-[238px]' : 'h-[654px]'");
    expect(stage).toContain("largeDial ? (currentStep ? 'h-[916px]' : 'h-[940px]') : 'h-[500px]'");
    expect(stage).toContain('scale-150 mx-[130px]');
    expect(at('aria-label="Performance details"')).toBeLessThan(at("panel === 'Quick controls'"));
    expect(stage).toContain('balanceAngle(symmetryMetrics.signedBalance)');
  });
  it('separates the two speed columns and emphasizes fatigue over its label', () => {
    const strip = stage.slice(at('aria-label="Performance details"'), at('>FATIGUE</span>'));
    expect(strip).toContain('after:h-[52px] after:w-[2px]');
    expect(strip).toMatch(/text-\[32px\][^>]*>\{vbtMetrics.velocityDropPct.*\n\s*<span className="block text-\[21px\]/);
  });

  it('keeps correction, preview and session history separate from logging', () => {
    expect(stage).toContain("togglePanel('Edit reps')");
    expect(stage).toContain("togglePanel('Preview')");
    expect(stage).toContain('logged set');
    expect(stage).toContain('setEdited({ reps: draftReps, current: editReps.current })');
    expect(stage).toContain('if (edited.current()) void swonal.completeEditedSet(edited.reps)');
    expect(stage).not.toContain('tracker.correct(');
    expect(stage.match(/completeSet\(\)/g)).toHaveLength(1);
  });

  it('centers normal variation, follows either cable and stays within the arc', () => {
    for (const offset of [-8, 0, 8]) expect(Math.abs(balanceAngle(offset))).toBe(0);
    expect(balanceAngle(-45)).toBeLessThan(0);
    expect(balanceAngle(45)).toBe(-balanceAngle(-45));
    expect(balanceAngle(200)).toBe(32);
    expect(balanceAngle(-200)).toBe(-32);
  });
});

it('keeps the original workout controls in the header beside Free Lift navigation', () => {
  const header = view.slice(view.indexOf('<header className="workout-header'), view.indexOf('</header>'));
  for (const control of ['<FreeLiftBack', '<ProfileSwitcher', '>Calendar<', '<WorkInControl',
    'Quick Settings', '{audioTools}', '{connectionTools}']) {
    expect(header).toContain(control);
  }
  expect(view).toContain('<TrainingHome tools={<>{audioTools}{connectionTools}</>}');
  const tools = view.slice(view.indexOf('const audioTools ='), view.indexOf('<header className="workout-header'));
  for (const control of ['toggleVoiceListening', 'Open Music & Speakers', 'Open Swocial Feed',
    'Open Companion QR Code Remote', 'Hardware Diagnostics']) {
    expect(tools).toContain(control);
  }
  expect(header).toContain('<Settings size={20}');
});

describe('workout overlay safety and legacy browser support', () => {
  it('routes all music triggers through the engagement guard and closes on live enable', () => {
    expect(view.match(/onClick=\{openMusic\}/g)).toHaveLength(3);
    expect(view.match(/musicDialogRef\.current\?\.showModal/g)).toHaveLength(1);
    const open = view.slice(view.indexOf('function openMusic()'), view.indexOf('const motorWarning'));
    expect(open).toContain('libraryEngaged.current || telemetry.weight_enabled || safetyEvent');
    expect(open).toContain('setPanel(null)');
    expect(view.slice(view.indexOf('const dismissUtilities'), view.indexOf('const openLibrary =')))
      .toContain('closeLoadedLibrary(musicDialogRef.current, true)');
  });

  it('guards Home and settings utilities and unwinds the full modal stack on live engagement', () => {
    const guard = view.slice(view.indexOf('function openUtility('), view.indexOf('function openMusic()'));
    expect(guard).toContain('libraryEngaged.current || telemetry.weight_enabled || safetyEvent');
    expect(view.match(/onClick=\{openFriends\}/g)).toHaveLength(2);
    const live = view.slice(view.indexOf('const dismissUtilities'), view.indexOf('const openLibrary ='));
    expect(live).toContain('if (frame.weight_enabled) dismissUtilities()');
    for (const ref of ['friendsDialogRef', 'mockDialogRef', 'profileDialogRef', 'qrDialogRef']) {
      expect(view).toContain(`openUtility(${ref}.current`);
      expect(view).not.toContain(`${ref}.current?.showModal()`);
      expect(live).toContain(`closeLoadedLibrary(${ref}.current, true)`);
    }
    expect(live).toContain('closeLoadedLibrary(libraryDialogRef.current, true)');
  });

  it('keeps emergency off in the modal and the dial out of its keyboard route', () => {
    expect(stage).toContain('aria-modal="true"');
    expect(stage).toContain('onClick={() => setWeightEnabled(false)}>WEIGHT OFF');
    expect(stage).toContain('disabled={!!panel && !telemetry.weight_enabled}');
    expect(view).toContain("document.addEventListener('focusin', contain)");
    expect(view).toContain('opener.focus(');
    expect(view.slice(view.indexOf('</header>'), view.indexOf('<main '))).toContain('{motorWarning}');
    expect(stage).toContain('{motorWarning}');
    expect(view.slice(view.indexOf('ref={libraryDialogRef}'), view.indexOf('<RecoveryPage'))).toContain('{motorWarning}');
  });

  it('renders setup without replaceAll and reflects open on fallback dialogs', () => {
    expect(view).not.toContain('.replaceAll(');
    const entry = fs.readFileSync(path.resolve(__dirname, '../src/client/src/main.tsx'), 'utf8');
    expect(entry).toContain("Object.defineProperty(this, 'open'");
    expect(entry).toContain("get: () => this.hasAttribute('open')");
  });
});
