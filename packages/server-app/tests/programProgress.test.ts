import { expect, it } from 'vitest';
import { prisma } from '../src/server/db';
import { randomUUID } from 'node:crypto';
import { newRun } from '../src/server/services/programRun';
import { changeProgram, createProgram, insertProgram, listPrograms } from '../src/server/services/programs';

it('credits the next routine early while unrelated sessions and calendar extras stay separate', async () => {
  const { id: userId } = await prisma.user.create({ data: { name: 'Lifter' } });
  const { id: exerciseId } = await prisma.exercise.findFirstOrThrow({ where: { deletedAt: null } });
  async function routine(name: string) {
    const template = await prisma.workoutTemplate.create({ data: { userId, name, blocksJson: '[]' } });
    return template.id;
  }
  const next = await routine('Upper');
  const second = await routine('Lower');
  const later = await routine('Core');
  const unrelated = await routine('Upper');
  const plan = await createProgram({ userId, name: 'Build', weeks: [[next, second, later]] });
  const now = new Date();
  const today = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()) / 86_400_000;
  await changeProgram({ userId, programId: plan.id, action: 'move', index: 0, day: today + 7 });
  const scheduled = await changeProgram({
    userId, programId: plan.id, action: 'extra', templateId: next, day: today,
  });
  expect(scheduled.run.moves[0]).toBe(today + 7);

  async function finish(templateId: string | null) {
    await prisma.workoutSession.create({
      data: {
        userId, templateId, startedAt: new Date(), completedAt: new Date(),
        setLogs: { create: [{ exerciseId, setNumber: 1, weightLb: 20, repsCompleted: 10, volumeLb: 200 }] },
      },
    });
    return (await listPrograms(userId))[0];
  }
  for (const id of [null, unrelated, later, scheduled.run.extraTemplates[0]]) {
    expect(await finish(id)).toMatchObject({ completed: 0, run: { status: 'active' } });
  }
  const beforeCompletion = (await listPrograms(userId))[0];
  expect(await finish(next)).toMatchObject({ completed: 1, history: [{ exercises: [expect.any(String)] }] });
  // A session changes progress without changing the run revision. A stale explicit slot
  // from the calendar must not be skipped or replaced after the completion commits.
  await expect(changeProgram({ userId, programId: plan.id, action: 'skip', index: 0,
    revision: beforeCompletion.run.revision })).rejects.toThrow('Choose an upcoming workout');
  const after = (await listPrograms(userId))[0];
  expect(after.completed).toBe(1);
  expect(after.run.skips).toEqual({});
  expect(await prisma.workoutSession.count({ where: { userId } })).toBe(5);
});

it('uses one activation clock for creation, resume, repeat and library enrollment after a future sync', async () => {
  const { id: userId } = await prisma.user.create({ data: { name: 'Clock skew' } });
  const { id: templateId } = await prisma.workoutTemplate.create({ data: { userId, name: 'Slot', blocksJson: '[]' } });
  const input = { userId, name: 'Run', weeks: [[templateId]] };
  const first = randomUUID();
  const future = Date.now() + 3_600_000;
  await prisma.$transaction(tx => insertProgram(tx, {
    ...input, id: first, createdAtMs: future, run: newRun(first, future),
  }, true));

  async function check(previous: string, current: string, at: number) {
    const plans = await listPrograms(userId);
    expect(plans.filter(p => p.run.status === 'active').map(p => p.id)).toEqual([current]);
    expect(plans.find(p => p.id === current)?.run).toMatchObject({ since: at, revision: at });
    expect(plans.find(p => p.id === previous)?.run.windows).toContainEqual([at - 1, at]);
  }
  const created = await createProgram(input);
  await check(first, created.id, future + 1);
  await changeProgram({ userId, programId: first, action: 'resume' });
  await check(created.id, first, future + 2);
  const repeated = await changeProgram({ userId, programId: created.id, action: 'repeat' });
  await check(first, repeated.id, future + 3);

  const library = randomUUID();
  const original = Date.now();
  await prisma.$transaction(tx => insertProgram(tx, {
    ...input, id: library, createdAtMs: original, run: { ...newRun(library, original, [2]), libraryId: 'catalog' },
  }));
  await check(repeated.id, library, future + 4);
  expect((await listPrograms(userId))[0]).toMatchObject({
    id: library, createdAtMs: future + 4, run: { libraryId: 'catalog', weekdays: [2] },
  });
});

it('rejects an exhausted activation clock without pausing the existing run or affecting another lifter', async () => {
  const { id: userId } = await prisma.user.create({ data: { name: 'Clock limit' } });
  const { id: templateId } = await prisma.workoutTemplate.create({ data: { userId, name: 'Slot', blocksJson: '[]' } });
  const input = { userId, name: 'Run', weeks: [[templateId]] };
  const id = randomUUID();
  const limit = 8640000000000000 - 1;
  await prisma.$transaction(tx => insertProgram(tx, { ...input, id, createdAtMs: Date.now(), run: newRun(id, limit) }, true));
  await expect(createProgram(input)).rejects.toThrow('revision limit');
  expect(await listPrograms(userId)).toMatchObject([{ id, run: { status: 'active', revision: limit } }]);
  const other = await prisma.user.create({ data: { name: 'Independent clock' } });
  const slot = await prisma.workoutTemplate.create({ data: { userId: other.id, name: 'Slot', blocksJson: '[]' } });
  expect((await createProgram({ ...input, userId: other.id, weeks: [[slot.id]] })).run.status).toBe('active');
});
