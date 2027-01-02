import { OWED_LOAD_FRESH_MS, type OwedLoadFrame } from './owedStepLoad';

/** Only the Remote dial owns a delayed engagement. A second pointer cannot orphan the first timer. */
export function createEngageHold(showHolding: (holding: boolean) => void) {
  let timer: ReturnType<typeof setTimeout> | undefined;
  function cancel() {
    if (timer === undefined) return;
    clearTimeout(timer);
    timer = undefined;
    showHolding(false);
  }
  function begin(engage: () => void) {
    if (timer !== undefined) return;
    showHolding(true);
    timer = setTimeout(() => {
      timer = undefined;
      showHolding(false);
      engage();
    }, 450);
  }
  return { begin, cancel };
}

/** Recent off reports are a prerequisite for manual verification. Repeated frames can carry
 * the same board sample, so they cannot confirm disengagement on their own. */
export function watchCutout(
  subscribe: (listener: (frame: OwedLoadFrame & { motor_state?: unknown }) => void) => () => void,
  ready: (value: boolean) => void,
) {
  let expires = 0;
  let timer: ReturnType<typeof setTimeout> | undefined;
  function invalidate() {
    clearTimeout(timer);
    if (expires) ready(false);
    expires = 0;
  }
  const unsubscribe = subscribe(frame => {
    if (frame.snapshot || frame.link_lost || frame.weight_enabled !== false ||
        (frame.motor_state != null && frame.motor_state !== 'IDLE_WEIGHT_OFF')) {
      invalidate();
      return;
    }
    clearTimeout(timer);
    if (!expires) ready(true);
    expires = performance.now() + OWED_LOAD_FRESH_MS;
    timer = setTimeout(invalidate, OWED_LOAD_FRESH_MS);
  });
  return {
    canAcknowledge: () => performance.now() < expires,
    dispose() {
      unsubscribe();
      invalidate();
    },
  };
}
