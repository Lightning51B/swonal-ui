import type { Prisma, WorkoutTemplate } from '@prisma/client';
import { stableId } from './programIds';

// Keep the old per-lifter foreign keys and a playable snapshot for older readers.
// Both engines derive the same UUID from the original definition and the lifter.
// Reserve a namespace so ordinary reads never need to scan for a source.
export const isWorkoutLink = (id: string) => /^daba51ed-[0-9a-f]{4}-3[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(id);
export function workoutLinkId(userId: string, source: string) {
  return 'daba51ed' + stableId(JSON.stringify([userId, source])).slice(8);
}

async function originalsFor(db: Prisma.TransactionClient, rows: WorkoutTemplate[]) {
  const linked = rows.filter(t => isWorkoutLink(t.id));
  if (!linked.length) return new Map<string,WorkoutTemplate>();
  const ids = new Set(linked.map(t => t.id));
  const sources = await db.workoutTemplate.findMany({ where: { deletedAt: null }, select: { id: true } });
  const keys = new Map<string,string>();
  for (const owner of new Set(linked.map(t => t.userId))) {
    for (const source of sources) {
      if (isWorkoutLink(source.id)) continue;
      const key = workoutLinkId(owner, source.id);
      if (ids.has(key)) keys.set(key, source.id);
    }
  }
  const originals = await db.workoutTemplate.findMany({ where: { id: { in: [...keys.values()] }, deletedAt: null } });
  const byId = new Map(originals.map(t => [t.id, t]));
  const result = new Map<string,WorkoutTemplate>();
  for (const [id, source] of keys) {
    const original = byId.get(source);
    if (original) result.set(id, original);
  }
  return result;
}

export async function resolveWorkouts(db: Prisma.TransactionClient, rows: WorkoutTemplate[]) {
  if (!rows.some(t => isWorkoutLink(t.id))) return rows;
  const originals = await originalsFor(db, rows);
  return rows.flatMap(t => {
    if (!isWorkoutLink(t.id)) return [t];
    const source = originals.get(t.id);
    return source ? [{ ...t, name: source.name, description: source.description, blocksJson: source.blocksJson,
      updatedAt: source.updatedAt }] : [];
  });
}

export async function linkWorkouts(tx: Prisma.TransactionClient, userId: string, weeks: string[][]) {
  const templates = await tx.workoutTemplate.findMany({ where: { id: { in: weeks.flat() }, deletedAt: null } });
  const mapped = new Map<string,string>();
  const originals = await originalsFor(tx, templates);
  for (const row of templates) {
    const t = originals.get(row.id) ?? row;
    if (isWorkoutLink(t.id)) continue;
    if (t.userId === userId) {
      mapped.set(row.id, t.id);
      continue;
    }
    const id = workoutLinkId(userId, t.id);
    await tx.workoutTemplate.upsert({ where: { id }, update: {}, create: {
      id, userId, name: t.name, description: t.description, blocksJson: t.blocksJson, archivedAt: new Date(),
    } });
    mapped.set(row.id, id);
  }
  return weeks.map(week => week.map(id => mapped.get(id) ?? ''));
}
