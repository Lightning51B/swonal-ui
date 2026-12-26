import React, { useEffect, useRef, useState } from 'react';

/** Only devices explicitly shared with this browser. No camera frames leave this component. */
export function ConsoleMirror({close, resize}: {close:()=>void; resize:()=>void}) {
  const video = useRef<HTMLVideoElement>(null);
  const [status,setStatus] = useState('Connecting…');
  const [attempt,retry] = useState(0);
  useEffect(()=>{
    let current = true;
    let stream: MediaStream | undefined;
    const stop = () => stream?.getTracks().forEach(track=>track.stop());
    const hide = () => {
      if (!document.hidden) return;
      current = false;
      stop();
      setStatus('Disconnected');
    };
    document.addEventListener('visibilitychange',hide);
    async function connect() {
      try {
        stream = await navigator.mediaDevices.getUserMedia({video:{facingMode:'user'},audio:false});
        if (!current || !video.current) {stop();return;}
        video.current.srcObject = stream;
        stream.getVideoTracks().forEach(track=>track.onended=()=>{
          if (current) {stop();setStatus('Disconnected');}
        });
        await video.current.play();
        if (current) setStatus('Live mirror');
      } catch { stop(); if (current) setStatus('Camera unavailable'); }
    }
    void connect();
    return ()=>{ current=false; stop(); document.removeEventListener('visibilitychange',hide); };
  },[attempt]);
  return <section className="absolute top-0 bottom-32 right-0 bg-black rounded-2xl overflow-hidden" style={{width:'var(--mirror-width)'}}>
    <video ref={video} playsInline muted onClick={resize} className="h-full w-full object-cover -scale-x-100"/>
    <header className="absolute top-0 left-0 right-0 flex justify-between items-center bg-black/60 px-4 text-xl uppercase text-white">
      {status}<button aria-label="Close mirror" className="size-16 text-4xl" onClick={close}>×</button>
    </header>
    {status!=='Connecting…' && status!=='Live mirror' &&
      <button className="absolute inset-x-3 top-1/2 elevated-pill rounded-xl p-4" onClick={()=>{setStatus('Connecting…');retry(n=>n+1);}}>Retry camera</button>}
  </section>;
}
