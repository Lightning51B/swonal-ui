import React, { useEffect, useRef } from 'react';
import { TelemetryFrame } from '../types';

interface KioskCableBarProps {
  side: 'left' | 'right';
  label: string;
  largeDial: boolean;
  activeUnit: 'LB' | 'KG';
  initialCable: { position: number; velocity: number };
  subscribeLiveTelemetry: (listener: (frame: TelemetryFrame) => void) => () => void;
}

// Position, velocity and ROM only: no weight. The board measures each cable's position and speed but reports one
// applied weight for its motor, which each cable pulls in full; the dial shows it ("… per side").

export const KioskCableBar: React.FC<KioskCableBarProps> = React.memo(
  ({ side, largeDial, label, activeUnit, initialCable, subscribeLiveTelemetry }) => {
    const height = largeDial ? 620 : 330;
    const innerTrack = height - 6; // border and inset
    const travel = innerTrack - 22; // puck diameter
    const puckRef = useRef<HTMLDivElement>(null);
    const trailRef = useRef<HTMLDivElement>(null);
    const velRef = useRef<HTMLParagraphElement>(null);
    const romRef = useRef<HTMLParagraphElement>(null);

    const applyCable = (cable: { position: number; velocity: number }) => {
      const travelPct = Math.max(0, Math.min((cable.position / 200) * 100, 100));
      const offsetPx = (travelPct / 100) * travel;
      if (puckRef.current) {
        puckRef.current.style.transform = `translate3d(0, ${-offsetPx.toFixed(1)}px, 0)`;
      }
      if (trailRef.current) {
        const trailFillPx = travelPct > 0 ? offsetPx + 11 : 0;
        trailRef.current.style.transform = `scaleY(${(trailFillPx / innerTrack).toFixed(4)})`;
        trailRef.current.style.opacity = travelPct > 0 ? '0.3' : '0';
      }
      if (velRef.current) {
        velRef.current.textContent =
          activeUnit === 'LB'
            ? `${(cable.velocity / 2.54).toFixed(1)} in/s`
            : `${cable.velocity.toFixed(1)} cm/s`;
      }
      if (romRef.current) {
        romRef.current.textContent = `ROM ${cable.position.toFixed(0)}`;
      }
    };

    useEffect(() => {
      applyCable(initialCable);
      return subscribeLiveTelemetry((frame) => {
        applyCable(side === 'left' ? frame.left_cable : frame.right_cable);
      });
    }, [side, activeUnit, subscribeLiveTelemetry, travel, innerTrack]);

    const initialPct = Math.max(0, Math.min((initialCable.position / 200) * 100, 100));
    const initialOffsetPx = (initialPct / 100) * travel;
    const initialTrailFillPx = initialPct > 0 ? initialOffsetPx + 11 : 0;

    return (
      <div className="w-36 flex flex-col items-center gap-2 shrink-0">
        <span className="text-2xl font-mono font-bold uppercase opacity-75">
          {label}
        </span>
        <div style={{height}} className="relative w-[28px] elevated-pill rounded-full overflow-hidden">
          <div className="absolute inset-[2px] rounded-[11px] overflow-hidden">
            <div
              ref={trailRef}
              className="absolute inset-x-0 bottom-0 h-full origin-bottom rounded-b-[11px]"
              style={{
                backgroundColor: 'var(--accent-primary)',
                opacity: initialPct > 0 ? 0.3 : 0,
                transform: `scaleY(${(initialTrailFillPx / innerTrack).toFixed(4)})`,
                willChange: 'transform',
              }}
            />
            <div
              ref={puckRef}
              className="absolute inset-x-0 bottom-0 h-[22px] rounded-full"
              style={{
                backgroundColor: 'var(--accent-primary)',
                boxShadow: '0 0 20px var(--accent-glow)',
                transform: `translate3d(0, ${-initialOffsetPx.toFixed(1)}px, 0)`,
                willChange: 'transform',
              }}
            />
          </div>
        </div>
        <div className="w-full text-center font-mono tabular-nums space-y-0.5">
          <p ref={velRef} className="text-[23px] leading-7 font-bold opacity-90 whitespace-nowrap">
            {activeUnit === 'LB'
              ? `${(initialCable.velocity / 2.54).toFixed(1)} in/s`
              : `${initialCable.velocity.toFixed(1)} cm/s`}
          </p>
          <p ref={romRef} className="text-[21px] leading-6 font-semibold opacity-75 whitespace-nowrap">
            ROM {initialCable.position.toFixed(0)}
          </p>
        </div>
      </div>
    );
  }
);
