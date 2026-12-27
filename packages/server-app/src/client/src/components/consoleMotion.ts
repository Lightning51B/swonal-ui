import { Component, createElement, useLayoutEffect, useRef, type RefObject } from 'react';

// Only the route changes these values. Telemetry, filtering and timer ticks stay anchored.
type Scene = 'wake' | 'profile' | 'training' | 'forward' | 'back';
const duration: Record<Scene, number> = {wake:350, profile:250, training:200, forward:240, back:220};

type Route = 'profiles' | 'switch' | 'home' | 'library' | 'session' | 'exit' | 'movement' | 'rest';
export function consoleScene(route: Route | undefined, previous: Route | undefined, returning: boolean, fromTraining = false): Scene {
  if (route === 'profiles') return 'wake';
  if (fromTraining) return 'training';
  if (route === 'home' && (previous === 'profiles' || previous === 'switch')) return 'profile';
  if (route === 'movement' || route === 'session' || route === 'exit' || route === 'rest') return 'training';
  return returning ? 'back' : 'forward';
}

// Capture presentation only. Never mount a second React tree or create a second media player.
function copyVisible(node: Node, scroll: (() => void)[]): Node | null {
  if (!(node instanceof Element)) return node.cloneNode();
  if (node.matches('[hidden], .console-status, [data-outgoing], [data-page-pending]')) return null;
  if (node.classList.contains('catalog-card')) {
    const bounds = node.getBoundingClientRect();
    if (bounds.bottom < 0 || bounds.top > innerHeight) {
      const spacer = document.createElement('div');
      spacer.style.height = node.clientHeight+'px';
      return spacer;
    }
  }
  if (node instanceof HTMLVideoElement) {
    const poster = document.createElement('canvas');
    poster.className = node.className;
    poster.width = node.clientWidth;
    poster.height = node.clientHeight;
    if (node.readyState >= 2) poster.getContext('2d')?.drawImage(node, 0, 0, poster.width, poster.height);
    return poster;
  }
  const copy = node.cloneNode(false) as Element;
  copy.removeAttribute('autofocus');
  copy.removeAttribute('data-program-back');
  copy.removeAttribute('data-group-back');
  for (const child of Array.from(node.childNodes)) {
    const part = copyVisible(child, scroll);
    if (part) copy.appendChild(part);
  }
  if (node instanceof HTMLSelectElement) (copy as HTMLSelectElement).value = node.value;
  if (node.scrollTop || node.scrollLeft) {
    const {scrollLeft, scrollTop} = node;
    scroll.push(() => copy.scrollTo(scrollLeft, scrollTop));
  }
  return copy;
}

function capture(dialog: HTMLDialogElement) {
  const held = dialog.querySelector<HTMLElement>(':scope > [data-outgoing]');
  if (held && dialog.querySelector('[data-page-pending]')) {
    // A reversal during a read must not capture the half-built destination.
    return () => { dialog.appendChild(held); return held; };
  }
  const scroll: (() => void)[] = [];
  const layer = document.createElement('div');
  layer.inert = true;
  layer.setAttribute('aria-hidden', 'true');
  layer.dataset.outgoing = '';
  layer.className = dialog.className;
  layer.setAttribute('open', '');
  const style = getComputedStyle(dialog);
  Object.assign(layer.style, {
    position:'absolute', left:'0', width:'100%', height:dialog.clientHeight+'px',
    maxHeight:'none', maxWidth:'none', padding:style.padding, overflow:'hidden',
    border:'none', background:style.background, zIndex:'5', pointerEvents:'none',
  });
  for (const node of Array.from(dialog.children)) {
    const copy = copyVisible(node, scroll);
    if (copy) layer.appendChild(copy);
  }
  const top = dialog.scrollTop;
  return () => {
    layer.style.top = dialog.scrollTop+'px';
    dialog.appendChild(layer);
    layer.scrollTop = top;
    scroll.forEach(restore => restore());
    return layer;
  };
}

type CaptureProps = {
  root: RefObject<HTMLElement | null>; depth:number; route?:Route;
  save: (frame:ReturnType<typeof capture> | undefined)=>void;
};

// React's pre-mutation lifecycle sees the outgoing layout, including scroll positions.
class BeforeChange extends Component<CaptureProps> {
  render() { return null; }
  getSnapshotBeforeUpdate(old:CaptureProps) {
    const {root,depth,route,save} = this.props;
    if (depth === old.depth && route === old.route) return null;
    const dialog = root.current?.closest<HTMLDialogElement>('dialog.console-window[open]');
    const sameSession = old.depth >= 0 && depth >= 0 && !dialog?.classList.contains('rest-window');
    save(dialog && sameSession && route !== 'rest' ? capture(dialog) : undefined);
    return null;
  }
  componentDidUpdate() { /* The owning layout effect runs after the destination refs attach. */ }
}

export function useConsoleMotion<T extends HTMLElement>(
  ref: RefObject<T | null> | undefined, depth: number, route?: Route, target?: string,
) {
  const previous = useRef<number | undefined>(undefined);
  const lastRoute = useRef<Route | undefined>(undefined);
  const frame = useRef<ReturnType<typeof capture>>();
  useLayoutEffect(() => {
    const from = previous.current;
    const fromTraining = from === -1 && depth >= 0 && route !== 'profiles';
    const kind = consoleScene(route, lastRoute.current, from != null && from > depth, fromTraining);
    previous.current = depth;
    lastRoute.current = route;
    const root = ref?.current;
    const saved = frame.current;
    frame.current = undefined;
    if (!root || depth < 0 || route === 'rest' || (from == null && !route)) return;
    const container = target ? root.querySelector<HTMLElement>(target) : root;
    if (!container) return;
    const layer = saved?.();
    // A new full-screen dialog has a live workout underneath. Its backdrop must
    // not cover that workout before the complete destination can blend over it.
    const windowSurface = fromTraining && root instanceof HTMLDialogElement ? root : null;
    if (windowSurface) {
      windowSurface.dataset.overTraining = '';
      container.dataset.trainingSurface = '';
    }
    function restoreBackground() {
      if (!windowSurface) return;
      delete windowSurface.dataset.overTraining;
      delete page.dataset.trainingSurface;
    }
    const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;
    const effects: Animation[] = [];
    const observer = new MutationObserver(present);
    const page = container;
    let cancel: HTMLButtonElement | undefined;
    // Slow or unreachable hosts must leave a way out without revealing a partial page.
    const timer = window.setTimeout(() => {
      const dialog = page.closest<HTMLDialogElement>('dialog[open]');
      if (!dialog) return;
      cancel = document.createElement('button');
      cancel.type = 'button';
      cancel.className = 'console-action absolute inset-x-10 z-10';
      cancel.style.top = dialog.scrollTop + 40 + 'px';
      cancel.textContent = 'Still loading · Go back';
      cancel.onclick = () => {
        if (dialog.dispatchEvent(new Event('cancel', {cancelable:true}))) dialog.close();
      };
      dialog.appendChild(cancel);
    }, 5000);
    function release() {
      window.clearTimeout(timer);
      cancel?.remove();
      observer.disconnect();
      page.inert = false;
      if (!layer) page.style.removeProperty('visibility');
    }
    function present() {
      if (page.querySelector('[data-page-pending]')) {
        page.inert = true;
        if (!layer) page.style.visibility = 'hidden';
        observer.observe(page, {childList:true, subtree:true, attributes:true, attributeFilter:['data-page-pending']});
        return;
      }
      release();
      if (reduced || !page.animate) { restoreBackground(); layer?.remove(); return; }
      const options = {duration:duration[kind], easing:'cubic-bezier(0.2, 0.75, 0.25, 1)'};
      const x = kind === 'forward' ? 32 : kind === 'back' ? -32 : 0;
      const incoming = windowSurface ? page : page.querySelector<HTMLElement>('.console-catalog:not([hidden])') ?? page;
      if (layer) {
        // A solid incoming page under a fading old frame keeps their combined opacity at 100%.
        const out = layer.animate([{opacity:1},{opacity:0}], options);
        out.onfinish = () => layer.remove();
        effects.push(out);
      }
      if (x || !layer) {
        const start = {...(!layer && {opacity:0}), ...(x && {transform:'translateX('+x+'px)'})};
        const animation = incoming.animate([start, {transform:'none',opacity:1}], options);
        if (windowSurface) animation.onfinish = restoreBackground;
        effects.push(animation);
      }
    }
    present();
    return () => {
      release();
      restoreBackground();
      effects.forEach(effect => effect.cancel());
      layer?.remove();
    };
  }, [ref, depth, route, target]);
  return ref && createElement(BeforeChange, {root:ref, depth, route, save: snapshot => { frame.current = snapshot; }});
}
