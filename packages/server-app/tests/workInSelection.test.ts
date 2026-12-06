import { beforeEach, describe, expect, it } from 'vitest';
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
