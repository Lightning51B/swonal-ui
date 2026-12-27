import { ConsoleBack } from './ConsoleBack';
import React, { useEffect, useRef, useState } from 'react';
import { CheckCircle2, Download, Trophy } from 'lucide-react';
import { WorkoutSummaryData } from '../types';
import { formatDisplayWeight, getContrastTextColor, WeightUnit } from '../utils/units';
import { shownWeight, totalSuffix } from '../utils/barWeight';

interface PostWorkoutSummaryModalProps {
  summary: WorkoutSummaryData | null;
  session?: { userId: string; setLogs?: import('../types').SetLogEntry[] };
  unit: WeightUnit;
  accentColor: string;
  onClose: () => void;
  /** Whether an exercise is a Smart Bar move (its PR shows the bar total). Absent: none are. */
  isBarExercise?: (exerciseId: string) => boolean;
}

function formatDuration(seconds: number): string {
  const hrs = Math.floor(seconds / 3600);
  const mins = Math.floor((seconds % 3600) / 60);
  const secs = seconds % 60;
  if (hrs > 0) {
    return `${hrs}h ${mins}m`;
  }
  if (mins > 0) {
    return `${mins}m ${String(secs).padStart(2, '0')}s`;
  }
  return `${secs}s`;
}

export const PostWorkoutSummaryModal: React.FC<PostWorkoutSummaryModalProps> = ({
  summary,
  session,
  unit,
  accentColor,
  onClose,
  isBarExercise,
}) => {
  const [report, showReport] = useState(false);
  const dialogRef = useRef<HTMLDialogElement | null>(null);
  useEffect(()=>showReport(false),[summary?.sessionId]);
  const accentTextColor = getContrastTextColor(accentColor);

  useEffect(() => {

    const dlg = dialogRef.current;
    if (!dlg) return;
    if (summary && !dlg.open) {
      dlg.showModal();
    } else if (!summary && dlg.open) {
      dlg.close();
    }
  }, [summary]);

  if (!summary) {
    return <dialog ref={dialogRef} className="hidden" />;
  }

  return (
    <dialog
      ref={dialogRef}
      closedby="any"
      onCancel={(e) => {
        e.preventDefault();
        onClose();
      }}
      aria-labelledby="post-workout-title"
      className="console-summary p-10 w-full h-full max-w-none max-h-none overflow-y-auto"
    >
      {report ? <div className="console-page">
        <header><ConsoleBack onClick={()=>showReport(false)}>Summary</ConsoleBack>Workout details<span/></header>
        <h1 id="post-workout-title">{summary.sessionName}</h1>
        {session?.setLogs?.filter(s=>(s.userId || session.userId)===summary.userId).map(log=>{
          const bar = isBarExercise?.(log.exerciseId) ?? false;
          return <section key={log.id} className="console-card">
            {log.exercise?.name || 'Set '+log.setNumber}
            <small>{log.repsCompleted+(log.assistedReps??0)} reps · {shownWeight(log.weightLb,unit,bar)} {unit}{totalSuffix(bar)}</small>
          </section>;
        })}
        {summary.avgRpe != null && <p>Average RPE · {summary.avgRpe.toFixed(1)}</p>}

      <div className="mb-6">
        <h3 className="text-xs font-bold uppercase tracking-widest opacity-70 mb-3">
          Muscle Group Breakdown
        </h3>
        {summary.muscleBreakdown.length === 0 ? (
          <p className="text-sm opacity-65 elevated-pill rounded-2xl p-4">
            No sets were logged during this session.
          </p>
        ) : (
          <div className="space-y-2.5">
            {summary.muscleBreakdown.map((item) => (
              <div key={item.muscleGroup} className="space-y-1">
                <div className="flex items-center justify-between text-sm">
                  <span className="font-bold">
                    {item.muscleGroup}{' '}
                    <span className="text-xs opacity-65 font-normal">({item.sets} sets)</span>
                  </span>
                  <span className="font-mono tabular-nums font-bold">
                    {formatDisplayWeight(item.volumeLb, unit, true).toLocaleString()} {unit} ({item.pct}%)
                  </span>
                </div>
                <div className="h-2.5 rounded-full elevated-pill overflow-hidden">
                  <div
                    className="h-full rounded-full transition-all duration-500"
                    style={{
                      width: `${Math.max(4, item.pct)}%`,
                      backgroundColor: 'var(--accent-primary)',
                    }}
                  />
                </div>
              </div>
            ))}
          </div>
        )}
      </div>


      <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t" style={{ borderColor: 'var(--border-subtle)' }}>
        <div className="flex items-center gap-2">
          <a
            href={`/api/export/sessions.csv?userId=${encodeURIComponent(summary.userId)}`}
            className="elevated-pill px-4 py-2.5 rounded-xl text-xs font-bold flex items-center gap-1.5 hover:opacity-85"
          >
            <Download size={14} />
            <span>CSV</span>
          </a>
          <a
            href={`/api/export/sessions.json?userId=${encodeURIComponent(summary.userId)}`}
            className="elevated-pill px-4 py-2.5 rounded-xl text-xs font-bold flex items-center gap-1.5 hover:opacity-85"
          >
            <Download size={14} />
            <span>JSON</span>
          </a>
        </div>

        </div>
      </div> : <>
      <section className="console-page min-h-full">
        <header><ConsoleBack onClick={onClose}>Home</ConsoleBack>Workout complete<span/></header>
        <div className="text-center py-24">
          <h1 id="post-workout-title">Workout complete</h1>
          <h2 className="mt-5 text-[var(--accent-ink)]">{summary.sessionName}</h2>
        </div>
        <section className="console-card grid grid-cols-2 gap-12">
          <div><small>DURATION</small><h2>{formatDuration(summary.durationSeconds)}</h2></div>
          <div><small>SETS</small><h2>{summary.totalSets}</h2></div>
          <div><small>REPS</small><h2>{summary.totalReps}</h2></div>
          <div><small>VOLUME</small><h2>{formatDisplayWeight(summary.totalVolumeLb,unit,true).toLocaleString()} {unit}</h2></div>
        </section>
        <h2>Personal progress</h2>
      {/* PRs Hit This Session */}
      {summary.prsHit.length > 0 && (
        <div
          className="rounded-2xl p-4 mb-6 border"
          style={{
            backgroundColor: 'var(--accent-muted)',
            borderColor: 'var(--accent-primary)',
          }}
        >
          <div className="flex items-center gap-2 mb-3">
            <Trophy size={18} style={{ color: 'var(--accent-primary)' }} />
            <h3 className="text-sm font-black uppercase tracking-wider">
              Personal Records Broken ({summary.prsHit.length})
            </h3>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
            {summary.prsHit.map((pr) => (
              <div
                key={pr.exerciseId}
                className="surface-card rounded-xl px-3.5 py-2.5 flex items-center justify-between"
              >
                <span className="font-bold text-sm truncate pr-2">{pr.exerciseName}</span>
                <span
                  className="font-mono tabular-nums text-sm font-black shrink-0"
                  style={{ color: 'var(--accent-primary)' }}
                >
                  {shownWeight(pr.oneRepMaxEstLb, unit, isBarExercise?.(pr.exerciseId) ?? false)} {unit}
                  {totalSuffix(isBarExercise?.(pr.exerciseId) ?? false)} 1RM
                </span>
              </div>
            ))}
          </div>
        </div>
      )}

        <div className="console-row justify-start">
          <CheckCircle2 size={52} className="text-[var(--accent-ink)]"/>
          Workout logged
        </div>
        <button className="console-row justify-center" onClick={()=>showReport(true)}>View workout details</button>
        <button className="console-action mt-auto sticky bottom-0" onClick={onClose}
          style={{backgroundColor:accentColor,color:accentTextColor}}>Back to Home</button>
      </section>
      </>}
    </dialog>
  );
};
