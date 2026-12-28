/**
 * Next draft of a number keypad after one key press.
 *
 * The keypad opens showing the current value; while `replaceNext` is true (no key pressed yet)
 * a digit replaces that value instead of adding to it. Later digits add while the draft is
 * shorter than `maxDigits` characters (a kg decimal point counts), and a lone "0" is replaced.
 * "Clear" empties the draft; "⌫" deletes the last character of the draft. The caller clears
 * `replaceNext` after any key, so Clear and ⌫ also count as the first key. Same rules as the
 * `RepCountDialog` keypad.
 */
export function nextKeypadDraft(
  prev: string,
  key: string,
  replaceNext: boolean,
  maxDigits: number
): string {
  if (key === 'Clear') return '';
  if (key === '⌫') return prev.slice(0, -1);
  if (replaceNext || prev === '0') return key;
  return prev.length < maxDigits ? `${prev}${key}` : prev;
}

/** Both presets and typed values belong to the lift and display units that opened the keypad. */
export function weightEntryKey(owner: string | undefined, session: string | null | undefined,
  exercise: string | undefined, step: number, generation: number, unit: string, bar: boolean) {
  return JSON.stringify([owner, session, exercise, step, generation, unit, bar]);
}

export function keypadStillCurrent(dialog: Pick<HTMLDialogElement, 'open' | 'close'> | null,
  opened: string | null, current: string): boolean {
  if (!dialog?.open) return false;
  if (opened === current) return true;
  dialog.close();
  return false;
}
