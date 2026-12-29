import React from 'react';

export type HomeDestination = 'remote' | 'programs' | 'workouts' | 'routines' | 'history';

interface Props {
  name: string;
  syncHub: boolean;
  programs: boolean;
  ongoing: boolean;
  open: (destination: HomeDestination) => void;
}

/** The Sync Hub can send a workout to a trainer, but it never acts as a live remote. */
export function CompanionHome({ name, syncHub, programs, ongoing, open }: Props) {
  function link(destination: HomeDestination, title: string) {
    return <button type="button" className="elevated-pill px-4 py-2 rounded-xl text-xs font-bold"
      onClick={() => open(destination)}>{title}</button>;
  }
  return <nav aria-label="Training home" className="space-y-3">
    <h1 className="text-lg font-bold">Welcome back, {name}</h1>
    <div className="flex flex-wrap gap-2">
      {!syncHub && link('remote', ongoing ? 'Return to training' : 'Free Lift')}
      {programs && link('programs', 'Programs')}
      {programs && link('workouts', 'Workouts')}
      {link('routines', 'Saved routines')}
      {link('history', 'Progress')}
    </div>
  </nav>;
}
