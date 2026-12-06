import { beforeEach, describe, expect, it } from 'vitest';
import WebSocket from 'ws';
import { prisma } from '../src/server/db';
import { createSwonalServer } from '../src/server/index';
import { sessionCoordinator } from '../src/server/services/sessionState';

describe('Work In selection', () => {
  beforeEach(() => {
    sessionCoordinator.setPartnerMode(false);
    sessionCoordinator.setActiveUser('alex');
  });

  it('keeps the active lifter first and rotates to the selected partner', () => {
    sessionCoordinator.setPartnerMode(true, ['alex', 'taylor'], 'alex');
    expect(sessionCoordinator.getState().activeUserId).toBe('alex');
    expect(sessionCoordinator.rotatePartner().activeUserId).toBe('taylor');
  });

  it('ignores an enable request after another client switches lifters', () => {
    sessionCoordinator.setActiveUser('sam');
    sessionCoordinator.setPartnerMode(true, ['alex', 'taylor'], 'alex');
    expect(sessionCoordinator.getState()).toMatchObject({
      activeUserId: 'sam',
      partnerModeEnabled: false,
    });
  });

  it('ends Work In when a profile outside the pair becomes active', () => {
    sessionCoordinator.setPartnerMode(true, ['alex', 'taylor'], 'alex');
    sessionCoordinator.setActiveUser('sam');
    expect(sessionCoordinator.rotatePartner()).toMatchObject({
      activeUserId: 'sam',
      partnerModeEnabled: false,
    });
  });

  it('sends the live fallback profile on startup and again when a socket requests a stale pair', async () => {
    const live = await prisma.user.findFirstOrThrow({
      where: { deletedAt: null }, orderBy: [{ createdAt: 'asc' }, { id: 'asc' }],
    });
    sessionCoordinator.setPartnerMode(true, ['missing-profile', live.id]);
    const before = sessionCoordinator.getState();
    const server = await createSwonalServer({ port: 0, connectDaemonWs: false });
    const socket = new WebSocket(`ws://127.0.0.1:${server.port}/ws`);
    try {
      const states = await new Promise<string[]>((resolve, reject) => {
        const lifters: string[] = [];
        socket.on('error', reject);
        socket.on('message', raw => {
          const msg = JSON.parse(raw.toString());
          if (msg.type !== 'session_state') return;
          lifters.push(msg.state.activeUserId);
          if (lifters.length === 2) resolve(lifters);
          else socket.send(JSON.stringify({
            type: 'set_partner_mode', enabled: true,
            partnerUserIds: ['missing-profile', live.id], expectedActiveUserId: 'missing-profile',
          }));
        });
      });
      expect(states).toEqual([live.id, live.id]);
      expect(sessionCoordinator.getState().partnerModeEnabled).toBe(false);
      expect(sessionCoordinator.workInHandoffSince(before)).toEqual({ resetReps: false, holdNextLoad: false });
      sessionCoordinator.setActiveUser('another-lifter');
      expect(sessionCoordinator.workInHandoffSince(before)).toEqual({ resetReps: false, holdNextLoad: true });
    } finally {
      socket.terminate();
      await server.close();
    }
  });

  it('allows a completed set to reset reps and load the next step after queueing for an outsider', () => {
    sessionCoordinator.setPartnerMode(true, ['alex', 'taylor']);
    const before = sessionCoordinator.getState();
    sessionCoordinator.queueWorkout({ userId: 'sam', templateId: 't', templateName: 'Routine', blocks: [], queuedAt: 'now' });
    expect(sessionCoordinator.workInHandoffSince(before)).toEqual({ resetReps: true, holdNextLoad: false });
  });

  it('clears a deleted partner from the rotation', () => {
    sessionCoordinator.setPartnerMode(true, ['alex', 'taylor'], 'alex');
    sessionCoordinator.removeWorkInParticipant('taylor');
    expect(sessionCoordinator.rotatePartner()).toMatchObject({
      activeUserId: 'alex',
      partnerModeEnabled: false,
      partnerUserIds: ['alex'],
    });
  });
});
