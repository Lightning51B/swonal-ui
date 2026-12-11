import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { Camera, SwitchCamera, X } from 'lucide-react';
import type { PoseLandmarker } from '@mediapipe/tasks-vision';
import { JOINTS, jointAngle, RepMotionTracker, type RepFeedback } from '../utils/liveRepMotion';
import { applyWidestZoom, cameraConstraints, zoomRange } from '../utils/poseCamera';
import { landmarkInFrame, PoseOverlay, visibleLeg, type LegChain } from '../utils/poseOverlay';
import type { TelemetryFrame } from '../types';
import modelUrl from '../assets/pose_landmarker_lite.task?url';
import loaderUrl from '../../../../node_modules/@mediapipe/tasks-vision/wasm/vision_wasm_nosimd_internal.js?url';
import wasmUrl from '../../../../node_modules/@mediapipe/tasks-vision/wasm/vision_wasm_nosimd_internal.wasm?url';

const bodyConnections = [
  [11, 12], [11, 23], [12, 24], [23, 24],
  [11, 13], [13, 15], [12, 14], [14, 16],
  [23, 25], [25, 27], [27, 31], [24, 26], [26, 28], [28, 32],
] as const;

interface Props {
  enabled: boolean;
  onEnabledChange: (enabled: boolean) => void;
  targetReps?: number;
  lowerBody: boolean;
  movementKey: string;
  trackedByTrainer: boolean;
  repCount: number;
  subscribeLiveTelemetry: (listener: (frame: TelemetryFrame) => void) => () => void;
  weightEngaged: boolean;
  trainerConnected: boolean;
}

export function LiveRepAnalysis({
  enabled, onEnabledChange, targetReps, lowerBody, movementKey, trackedByTrainer, repCount, weightEngaged,
  trainerConnected, subscribeLiveTelemetry,
}: Props) {
  const videoRef = useRef<HTMLVideoElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const set = useRef<{ tracker: RepMotionTracker; reps: number } | null>(null);
  const legFocus = useRef(lowerBody);

  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState('');
  const [cameraSource, setCameraSource] = useState('front');
  const [widest, setWidest] = useState(false);
  const [cameraDevices, setCameraDevices] = useState<MediaDeviceInfo[]>([]);
  const [canRequestZoom, setCanRequestZoom] = useState(false);
  const [zoomMessage, setZoomMessage] = useState('');
  const [mirrored, setMirrored] = useState(true);
  const [poseInFrame, setPoseInFrame] = useState(false);
  const [feedback, setFeedback] = useState<RepFeedback>({});

  useLayoutEffect(() => {
    legFocus.current = lowerBody;
    setPoseInFrame(false);
  }, [lowerBody]);

  useLayoutEffect(() => {
    setFeedback({});
    if (!enabled || loading || !trackedByTrainer || !trainerConnected) return;
    const unsubscribe = subscribeLiveTelemetry(frame => {
      if (frame.snapshot) return;
      if (!frame.weight_enabled) {
        set.current = null;
        return;
      }
      const current = set.current;
      const reps = frame.rep_count;
      if (!current || reps < current.reps) {
        set.current = { tracker: new RepMotionTracker(), reps };
        setFeedback({});
      } else if (reps > current.reps) {
        setFeedback(current.tracker.finish(performance.now(), reps > current.reps + 1));
        current.reps = reps;
      }
    });
    return () => {
      unsubscribe();
      set.current = null;
    };
  }, [enabled, loading, movementKey, trackedByTrainer, trainerConnected, subscribeLiveTelemetry]);

  useEffect(() => {
    if (!enabled || !videoRef.current || !canvasRef.current) return;
    const video = videoRef.current;
    const canvas = canvasRef.current;
    const context = canvas.getContext('2d');
    if (!context) {
      setLoading(false);
      setMessage('The camera preview could not start.');
      onEnabledChange(false);
      return;
    }
    const overlay = new PoseOverlay();
    let stream: MediaStream | undefined;
    let model: PoseLandmarker | undefined;
    let cancelled = false;
    let frame = 0;
    let nextFrameAt = 0;
    let lastVideoTime = -1;
    let lastSampleAt = -Infinity;
    let staleTimer: number | undefined;
    let trackedLeg: LegChain | null = null;

    function stop(reason: string) {
      if (cancelled) return;
      setPoseInFrame(false);
      setLoading(false);
      setMessage(reason);
      onEnabledChange(false);
    }

    function onVisibilityChange() {
      if (document.hidden) stop('Camera stopped when you left the screen.');
    }
    document.addEventListener('visibilitychange', onVisibilityChange);

    function sampleRep(result: ReturnType<PoseLandmarker['detectForVideo']> | null, now: number) {
      if (!set.current || now - lastSampleAt < 100) return;
      lastSampleAt = now;
      const image = result?.landmarks[0] ?? [];
      const world = result?.worldLandmarks[0] ?? [];
      const angles = JOINTS.map(({ points: [first, center, last] }) => {
        if (legFocus.current && center !== trackedLeg?.hip && center !== trackedLeg?.knee && center !== trackedLeg?.ankle) {
          return null;
        }
        if (!landmarkInFrame(image[first]) || !landmarkInFrame(image[center]) || !landmarkInFrame(image[last])) return null;
        if (!world[first] || !world[center] || !world[last]) return null;
        const angle = jointAngle(world[first], world[center], world[last]);
        return Number.isFinite(angle) ? angle : null;
      });
      set.current.tracker.sample(angles, now);
    }

    function drawOverlay(painter: CanvasRenderingContext2D, result: ReturnType<PoseLandmarker['detectForVideo']>, now: number) {
      const points = overlay.update(result.landmarks[0] ?? [], now);
      trackedLeg = legFocus.current ? visibleLeg(points, trackedLeg) : null;
      const connections = legFocus.current
        ? trackedLeg ? [
          [trackedLeg.shoulder, trackedLeg.hip], [trackedLeg.hip, trackedLeg.knee], [trackedLeg.knee, trackedLeg.ankle],
        ] : []
        : bodyConnections;
      let visible = false;
      painter.beginPath();
      for (const [a, b] of connections) {
        const from = points[a];
        const to = points[b];
        if (!from || !to) continue;
        visible = true;
        painter.moveTo(from.x * canvas.width, from.y * canvas.height);
        painter.lineTo(to.x * canvas.width, to.y * canvas.height);
      }
      setPoseInFrame(visible);
      if (!visible) return;
      const width = Math.max(2, canvas.width * 0.006);
      painter.lineCap = 'round';
      painter.strokeStyle = 'rgba(8, 18, 24, .72)';
      painter.lineWidth = width + 2;
      painter.stroke();
      painter.strokeStyle = '#70f5cc';
      painter.lineWidth = width;
      painter.stroke();
    }

    function drawFrame(now: number) {
      if (cancelled || !model || !context) return;
      if (now >= nextFrameAt && video.readyState >= 2 && video.videoWidth > 0 && video.currentTime !== lastVideoTime) {
        lastVideoTime = video.currentTime;
        const beganAt = performance.now();
        try {
          const scale = Math.min(1, 640 / Math.max(video.videoWidth, video.videoHeight));
          const width = Math.round(video.videoWidth * scale);
          const height = Math.round(video.videoHeight * scale);
          if (canvas.width !== width || canvas.height !== height) {
            canvas.width = width;
            canvas.height = height;
            overlay.clear();
            trackedLeg = null;
          }
          // Analyze the same pixels that we present under the lines. The camera's
          // video can advance while inference runs.
          context.drawImage(video, 0, 0, canvas.width, canvas.height);
          const result = model.detectForVideo(canvas, now);
          drawOverlay(context, result, now);
          sampleRep(result, now);
        } catch {
          stop('Camera tracking stopped. Try turning the camera on again.');
          return;
        }
        const frameInterval = Math.max(32, (performance.now() - beganAt) * 1.5);
        nextFrameAt = now + frameInterval;
        window.clearTimeout(staleTimer);
        staleTimer = window.setTimeout(() => {
          context.clearRect(0, 0, canvas.width, canvas.height);
          overlay.clear();
          trackedLeg = null;
          setPoseInFrame(false);
          sampleRep(null, performance.now());
        }, Math.max(350, frameInterval * 2));
      }
      frame = requestAnimationFrame(drawFrame);
    }

    async function start() {
      try {
        const requestCamera = (requestZoom: boolean) => navigator.mediaDevices.getUserMedia({
          audio: false, video: cameraConstraints(cameraSource, requestZoom),
        });
        const camera = await requestCamera(widest).catch(error => {
          if (!widest || cancelled) throw error;
          return requestCamera(false);
        });
        if (cancelled) {
          camera.getTracks().forEach(track => track.stop());
          return;
        }
        stream = camera;
        const [track] = camera.getVideoTracks();
        track.addEventListener('ended', () => stop('Camera disconnected.'), { once: true });
        video.srcObject = camera;
        await video.play();
        if (cancelled) return;
        const facing = track.getSettings().facingMode;
        setMirrored(facing ? facing === 'user' : cameraSource === 'front' || /front|selfie/i.test(track.label));
        const supported = navigator.mediaDevices.getSupportedConstraints?.() as (MediaTrackSupportedConstraints & { zoom?: boolean }) | undefined;
        setCanRequestZoom(!!supported?.zoom || !!zoomRange(track));
        void navigator.mediaDevices.enumerateDevices().then(devices => {
          if (!cancelled) setCameraDevices(devices.filter(device => device.kind === 'videoinput' && device.deviceId));
        }).catch(() => {});
        if (widest) {
          const applied = await applyWidestZoom(track);
          if (cancelled) return;
          setZoomMessage(applied ? 'Using the widest zoom.' : 'Zoom out is unavailable on this camera. Try a wider lens.');
        }
        const { PoseLandmarker: Landmarker } = await import('@mediapipe/tasks-vision');
        if (cancelled) return;
        const loaded = await Landmarker.createFromOptions({ wasmLoaderPath: loaderUrl, wasmBinaryPath: wasmUrl }, {
          baseOptions: { modelAssetPath: modelUrl, delegate: 'CPU' },
          runningMode: 'VIDEO',
          numPoses: 1,
        });
        if (cancelled) {
          loaded.close();
          return;
        }
        model = loaded;
        setLoading(false);
        frame = requestAnimationFrame(drawFrame);
      } catch (error) {
        stop(error instanceof DOMException && error.name === 'NotAllowedError'
          ? 'Allow camera access in your browser to use live tracking.'
          : 'Camera tracking could not start on this browser.');
      }
    }

    void start();
    return () => {
      cancelled = true;
      document.removeEventListener('visibilitychange', onVisibilityChange);
      cancelAnimationFrame(frame);
      window.clearTimeout(staleTimer);
      context.clearRect(0, 0, canvas.width, canvas.height);
      stream?.getTracks().forEach(track => track.stop());
      video.srcObject = null;
      model?.close();
    };
  }, [cameraSource, enabled, onEnabledChange, widest]);

  const secureCamera = typeof window !== 'undefined' && window.isSecureContext && !!navigator.mediaDevices?.getUserMedia;
  const setupText = !secureCamera
    ? 'Open Companion using the HTTPS option in the Tonal’s Companion QR.'
    : weightEngaged ? 'Turn the weight off before setting up the camera.'
      : lowerBody ? 'Set the phone to your side and frame your whole body.' : 'Video stays on this phone.';
  const status = loading ? 'Starting camera…'
    : !poseInFrame ? lowerBody ? 'Show hip, knee and ankle' : 'Step into view'
      : !trackedByTrainer ? 'Live movement preview'
        : !trainerConnected ? 'Waiting for the trainer'
          : weightEngaged ? 'Tracking the set' : 'Ready for your next set';

  return (
    <section
      className={enabled
        ? 'relative mx-auto w-full max-w-[min(21rem,32svh)] overflow-hidden rounded-2xl border border-[var(--border-subtle)]'
        : 'flex flex-col rounded-2xl border border-[var(--border-subtle)] px-3 py-2'}
      aria-label="Live camera"
    >
      <div className={`flex items-center justify-between gap-2 ${
        enabled ? 'absolute inset-x-2 top-2 z-10 text-white' : ''
      }`}>
        <div className="min-w-0">
          {enabled ? (
            <p role="status" className="inline-flex items-center gap-1.5 rounded-full bg-slate-950/80 px-2.5 py-1.5 text-xs font-semibold">
              <Camera size={14} className="shrink-0" aria-hidden="true" /> {status}
            </p>
          ) : (
            <>
              <h3 className="flex items-center gap-2 text-sm font-extrabold">
                <Camera size={16} aria-hidden="true" style={{ color: 'var(--accent-ink)' }} /> Live camera
              </h3>
              <p role="status" className="mt-0.5 text-xs opacity-80">{message || setupText}</p>
            </>
          )}
        </div>
        {enabled && (
          <details className="ml-auto shrink-0">
            <summary aria-label="Camera options" title="Camera options"
              className="grid min-h-11 min-w-11 cursor-pointer list-none place-items-center rounded-full bg-slate-950/80 [&::-webkit-details-marker]:hidden">
              <SwitchCamera size={18} aria-hidden="true" />
            </summary>
            <div className="absolute inset-x-0 top-12 space-y-2 rounded-xl bg-slate-950/95 p-3 text-sm">
              <label className="block font-semibold">
                Camera lens
                <select
                  value={cameraSource}
                  disabled={loading}
                  className="mt-1 min-h-10 w-full rounded-lg bg-slate-800 px-2 disabled:opacity-50"
                  onChange={event => {
                    setLoading(true);
                    setPoseInFrame(false);
                    setZoomMessage('');
                    setWidest(false);
                    setCameraSource(event.target.value);
                  }}>
                  <option value="front">Front camera</option>
                  <option value="rear">Rear camera</option>
                  {cameraDevices.map((device, index) => (
                    <option key={device.deviceId} value={`device:${device.deviceId}`}>
                      {device.label || `Camera ${index + 1}`}
                    </option>
                  ))}
                </select>
              </label>
              {(canRequestZoom || widest) && (
                <button type="button" disabled={loading}
                  className="min-h-10 rounded-lg bg-slate-800 px-3 font-semibold disabled:opacity-50"
                  onClick={() => {
                    setLoading(true);
                    setPoseInFrame(false);
                    setZoomMessage('');
                    setWidest(!widest);
                  }}>
                  {widest ? 'Reset zoom' : 'Zoom out'}
                </button>
              )}
              <p role="status" className="text-xs text-slate-200">
                {zoomMessage || 'Choose an ultra-wide lens if your phone lists one.'}
              </p>
            </div>
          </details>
        )}
        {secureCamera && <button type="button"
          aria-label={enabled ? 'Stop camera' : undefined}
          title={enabled ? 'Stop camera' : undefined}
          className={`inline-flex min-h-11 shrink-0 items-center justify-center text-xs font-bold disabled:opacity-40 ${
            enabled ? 'min-w-11 rounded-full bg-slate-950/80' : 'surface-card rounded-xl px-3'
          }`}
          disabled={!enabled && weightEngaged}
          onClick={() => {
            setMessage('');
            setPoseInFrame(false);
            setLoading(!enabled);
            onEnabledChange(!enabled);
          }}>{enabled ? <X size={18} aria-hidden="true" /> : 'Turn on camera'}</button>}
      </div>
      {enabled && (
        <>
          <div className="relative aspect-[9/16] overflow-hidden bg-slate-950">
            <video ref={videoRef} className={`absolute inset-0 h-full w-full object-contain ${mirrored ? '-scale-x-100' : ''}`}
              muted playsInline aria-label="Camera framing preview" />
            <canvas ref={canvasRef} className={`pointer-events-none absolute inset-0 h-full w-full object-contain ${mirrored ? '-scale-x-100' : ''}`}
              aria-hidden="true" />
          </div>
          {trackedByTrainer && (
            <dl className="grid grid-cols-2 bg-[var(--bg-surface-solid)]">
              <div className="px-3 py-2 text-center">
                <dt className="text-xs opacity-75">Reps</dt>
                <dd className="text-2xl font-black tabular-nums">
                  {repCount}
                  {targetReps !== undefined && <span className="text-sm opacity-60"> / {targetReps}</span>}
                </dd>
              </div>
              <div className="border-l border-[var(--border-subtle)] px-3 py-2 text-center">
                <dt className="text-xs opacity-75">Time between reps</dt>
                <dd className="text-2xl font-black tabular-nums">
                  {feedback.seconds === undefined ? '—' : `${feedback.seconds.toFixed(1)}s`}
                </dd>
              </div>
              {feedback.comparison && (
                <div className="col-span-2 flex flex-wrap justify-between gap-x-2 gap-y-0.5 border-t border-[var(--border-subtle)] px-3 py-2 text-xs" role="status">
                  <dt className="opacity-75">{feedback.comparison.joint}</dt>
                  <dd className="font-bold">{feedback.comparison.change}</dd>
                </div>
              )}
            </dl>
          )}
        </>
      )}
    </section>
  );
}
