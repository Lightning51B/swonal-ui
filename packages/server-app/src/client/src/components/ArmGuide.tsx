import React from 'react';
import type { Exercise, TelemetryFrame } from '../types';
import { acceptedPositions, acceptedRotations, armMatch, formatArmTarget } from '../utils/armPositions';
import { sidesOf } from '../utils/sidesLabel';

type Side = 'left' | 'right';
type Props = { exercise: Exercise; arms?: TelemetryFrame['arm_positions'] };

// Mirror the native 78 × 427 cable guide. In a short setup panel the same
// three scales are arranged across each arm's half of the panel.
export function ArmGuide({ exercise: ex, arms, side, compact = false }: Props & { side: Side; compact?: boolean }) {
  const other = side === 'left' ? 'right' : 'left';
  const current = armMatch(ex, arms, side);
  const oneArm = ex.unilateral && sidesOf(ex) !== 'alternating';
  const idle = arms && oneArm && armMatch(ex, arms, other).score > current.score;
  if (idle) return null;
  const {height, rotation, angle, unlocked, matched} = current;
  const heights = acceptedPositions(ex.allowedHeights, ex.recommendedHeight);
  const top = Math.min(12, Math.max(9, ...heights, arms?.height.left ?? 0, arms?.height.right ?? 0));
  const green = 'var(--arm-set, #34d399)';
  const amber = 'var(--arm-adjust, #fbbf24)';
  const x = (n:number) => side === 'left' ? n : 78 - n;
  const offset = side === 'left' ? 1 : -1;

  function scale(title:string, first:number, last:number, targets:number[], value:number, labelY:number,
                 point:(n:number)=>number[], transform:string) {
    const ok = arms && targets.includes(value);
    const [cx,cy,deg] = point(Math.max(first - 1, Math.min(last,value)));
    return <g transform={compact ? transform : undefined}>
      <text x={x(37)} y={labelY} fill={ok ? green : 'currentColor'}>{title}</text>
      {Array.from({length:last-first+1}, (_,i)=>{
        const n = first+i;
        const [px,py] = point(n);
        const target = targets.includes(n);
        return <circle key={n} cx={x(px)} cy={py} r={target?5.6:3.9}
          fill={target ? ok ? green : 'var(--accent-ink)' : 'currentColor'} opacity={target?1:.28}/>;
      })}
      {arms && (value>=first || title==='ANGLE') &&
        <path transform={`translate(${x(cx)} ${cy}) scale(${offset} 1) rotate(${deg})`}
          d="M-11.5 0 L-24.5 4.6 V-4.6 Z" strokeWidth="1.8" strokeLinejoin="round"
          stroke={ok && !unlocked ? green : amber} fill={unlocked?'none':ok?green:amber}/>}
      {arms && title==='ROTATION' && rotation===1 && <text x="39" y="104" fill={amber}>UNLATCHED</text>}
      {title==='HEIGHT' && unlocked && current.score===3 && <text x="39" y="424" fill={amber}>LOCK ARM</text>}
    </g>;
  }
  function arc(cx:number,cy:number,r:number,deg:number) {
    const a = deg*Math.PI/180;
    return [cx+r*Math.cos(a),cy+r*Math.sin(a),deg];
  }
  return <g fill="currentColor" fontSize="11.3" fontWeight="600" textAnchor="middle"
    aria-label={side+' arm '+(matched?'set':formatArmTarget(ex))}>
    {compact && <text x="124" y="13">{side.toUpperCase()}{arms && <>　<tspan>H{height}</tspan> <tspan>R{rotation}</tspan> <tspan>A{angle}</tspan></>}</text>}
    {scale('ROTATION',2,6,acceptedRotations(ex),rotation,10.5,n=>arc(59,27,54,176-(n-2)*23),`translate(${offset===1?0:170} 42)`)}
    {scale('ANGLE',1,5,acceptedPositions(ex.allowedAngles,ex.recommendedAngle),angle,126,n=>arc(62,182,47,180-(3-n)*26),'translate(85 -74)')}
    {scale('HEIGHT',1,top,heights,height,252,n=>[27,401-(n-1)*132/(top-1),180],`translate(${offset===1?170:0} -155) scale(1 .82)`)}
  </g>;
}

export function ArmGuidePair({exercise,arms}:{exercise:Exercise;arms?:Props['arms']}) {
  if (exercise.place==='off-tonal' || exercise.accessory==='BODYWEIGHT') return null;
  return <svg role="img" aria-label={'Arm positions · '+formatArmTarget(exercise)} viewBox="0 0 514 192"
    style={{width:'100%',maxHeight:300,color:'var(--text-primary)'}}>
    <ArmGuide side="left" compact exercise={exercise} arms={arms}/>
    <g transform="translate(266 0)"><ArmGuide side="right" compact exercise={exercise} arms={arms}/></g>
  </svg>;
}
