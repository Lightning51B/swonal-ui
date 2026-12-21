import express from 'express';
import { randomUUID } from 'node:crypto';
import type { Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import { afterAll, beforeAll, expect, it, vi } from 'vitest';
import { DEFAULT_USERS } from '../prisma/seed';
import { prisma } from '../src/server/db';
import { createSyncRouter } from '../src/server/routes/syncRoutes';

let server: Server;
const poke = vi.fn();
const userId = DEFAULT_USERS.USER_ONE_ID;
beforeAll(async () => {
  const app = express();
  app.use(express.json(), createSyncRouter({
    broadcastToClients: vi.fn(), disableResistance: async () => true, notifyTonalSyncPoke: poke,
  }));
  server = await new Promise<Server>((resolve, reject) => {
    const listener = app.listen(0, '127.0.0.1', () => resolve(listener)).once('error', reject);
  });
});
afterAll(() => new Promise<void>((resolve) => server.close(() => resolve())));

async function push(body: unknown) {
  const { port } = server.address() as AddressInfo;
  const result = await fetch(`http://127.0.0.1:${port}/push`, {
    method: 'POST', headers: { 'Content-Type': 'application/json', 'X-Swonal-Program-Targets': '1' },
    body: JSON.stringify(body),
  });
  expect(result.status).toBe(200);
  return result.json();
}

it('reports rejected parents and retries a program after a full-length catalog key arrives', async () => {
  const exerciseId = randomUUID();
  const catalogKey = 'imported-' + 'ab'.repeat(128);
  const template = { id: randomUUID(), userId, name: 'Pending',
    blocksJson: JSON.stringify([{ items: [{ exerciseId }] }]) };
  const program = { id: randomUUID(), userId, name: 'Library', weeks: [[template.id]], createdAtMs: Date.now() };
  const body = { templates: [template], programs: [program] };
  const rejected = await push(body);
  expect(rejected.rejectedTemplates).toEqual([{ id: template.id, name: template.name, unknownExerciseIds: [exerciseId] }]);
  expect(rejected.rejectedPrograms).toEqual([program.id]);
  const retry = await push({ ...body, exercises: [{ id: exerciseId, catalogKey, name: exerciseId, muscleGroup: 'Chest' }] });
  expect(retry.acceptedCounts).toMatchObject({ templates: 1, programs: 1 });
  expect((await prisma.exercise.findUniqueOrThrow({ where: { id: exerciseId } })).catalogKey).toBe(catalogKey);
});

it('isolates malformed runs, protects all routine owners and does not poke on mixed replays', async () => {
  const templates = ['Base', 'Override', 'Extra'].map(name => ({ userId, name, id: randomUUID() }));
  const [base, override, extra] = templates;
  const id = randomUUID();
  const run = { root: id, since: 1, revision: 1, overrides: { 0: override.id },
    extras: { 363: 99 }, extraTemplates: { 363: extra.id } };
  const program = { id, userId, name: 'One slot', weeks: [[base.id]], createdAtMs: 1, run };
  const invalid = [{ windows: [[2, 1]] }, { moves: { 1: 3 } }, { skips: { 1: 2 } },
    { overrides: { 1: override.id } }, { extras: { 364: 1 }, extraTemplates: { 364: extra.id } }]
    .map(changes => ({ ...program, id: randomUUID(), run: { ...run, ...changes } }));
  const programs = [program, ...invalid];
  poke.mockClear();
  expect((await push({ templates, programs })).rejectedPrograms).toEqual(invalid.map(row => row.id));
  expect(poke).toHaveBeenCalledTimes(1);
  expect((await push({ programs })).acceptedCounts).not.toHaveProperty('programs');
  expect((await push({ programs: [program] })).acceptedCounts.programs).toBe(1);
  expect(poke).toHaveBeenCalledTimes(1);
  const changed = { ...program, weeks: [[base.id, base.id]], run: { ...run, revision: 2, moves: { 1: 99 } } };
  expect((await push({ programs: [changed] })).rejectedPrograms).toEqual([id]);
  const transferred = templates.map(row => ({ ...row, userId: DEFAULT_USERS.USER_TWO_ID, updatedAtMs: Date.now() + 1000 }));
  expect((await push({ templates: transferred })).rejectedTemplates).toHaveLength(3);
  expect(await prisma.workoutTemplate.count({ where: { userId, id: { in: templates.map(t => t.id) } } })).toBe(3);
  expect(poke).toHaveBeenCalledTimes(1);
});
