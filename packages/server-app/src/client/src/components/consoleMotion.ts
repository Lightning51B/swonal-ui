import { useLayoutEffect, type RefObject } from 'react';

const loadingMinimumMs = 500;

export function loadingComplete(minimumElapsed: boolean, pending: boolean) {
  return minimumElapsed && !pending;
}

export function useConsoleLoading(ref: RefObject<HTMLDialogElement | null>, route: 'home' | 'library' | undefined) {
  useLayoutEffect(() => {
    if (!route || !ref.current) return;
    const dialog = ref.current;
    const target = dialog.querySelector<HTMLElement>(':scope > div:not([hidden])');
    if (!target) return;
    const page = target;

    let frame = 0;
    let minimum = 0;
    let timeout = 0;
    let visible = false;
    let elapsed = false;
    let cancel: HTMLButtonElement | undefined;

    function release() {
      cancelAnimationFrame(frame);
      clearTimeout(minimum);
      clearTimeout(timeout);
      cancel?.remove();
      visible = false;
      page.inert = false;
      dialog.removeAttribute('data-console-loading');
    }

    function update() {
      const pending = !!page.querySelector('[data-page-pending]');
      if (pending && !visible) show();
      else if (visible && loadingComplete(elapsed, pending)) release();
    }

    function show() {
      visible = true;
      elapsed = false;
      page.inert = true;
      dialog.dataset.consoleLoading = '';
      // Measure from paint. A slow request consumes the minimum instead of adding to it.
      frame = requestAnimationFrame(() => {
        minimum = window.setTimeout(() => { elapsed = true; update(); }, loadingMinimumMs);
      });
      timeout = window.setTimeout(() => {
        if (!dialog.open) return;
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
    }

    const observer = new MutationObserver(update);
    observer.observe(page, {childList:true, subtree:true, attributes:true, attributeFilter:['data-page-pending']});
    show();
    return () => {
      observer.disconnect();
      release();
    };
  }, [ref, route]);
}
