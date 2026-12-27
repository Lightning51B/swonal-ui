import { useLayoutEffect, useRef, type RefObject } from 'react';

// Only the route changes these values. Telemetry, filtering and timer ticks stay anchored.
type Scene = 'wake' | 'profile' | 'training' | 'forward' | 'back';
const duration: Record<Scene, number> = {wake:350, profile:250, training:200, forward:240, back:220};

type Route = 'profiles' | 'switch' | 'home' | 'library' | 'session' | 'exit' | 'movement' | 'rest';
export function consoleScene(route: Route | undefined, previous: Route | undefined, returning: boolean): Scene {
  if (route === 'profiles') return 'wake';
  if (route === 'home' && (previous === 'profiles' || previous === 'switch')) return 'profile';
  if (route === 'movement' || route === 'session' || route === 'exit' || route === 'rest') return 'training';
  return returning ? 'back' : 'forward';
}

export function useConsoleMotion<T extends HTMLElement>(
  ref: RefObject<T | null>, depth: number, route?: Route, target?: string,
) {
  const previous = useRef<number | undefined>(undefined);
  const lastRoute = useRef<Route | undefined>(undefined);
  useLayoutEffect(() => {
    const from = previous.current;
    const kind = consoleScene(route, lastRoute.current, from != null && from > depth);
    previous.current = depth;
    lastRoute.current = route;
    const root = ref.current;
    if (!root || depth < 0 || route === 'rest' || (from == null && !route)) return;
    const node = target ? root.querySelector<HTMLElement>(target) : root;
    if (!node?.animate || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const x = kind === 'forward' ? 32 : kind === 'back' ? -32 : 0;
    const start = x ? {opacity:0, transform:'translateX('+x+'px)'} : {opacity:0};
    const effect = node.animate([start, {opacity:1}], {
      duration:duration[kind], easing:'cubic-bezier(0.2, 0.75, 0.25, 1)',
    });
    return () => effect.cancel();
  }, [ref, depth, route, target]);
}
