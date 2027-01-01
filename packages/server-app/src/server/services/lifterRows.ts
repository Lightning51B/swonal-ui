import { Prisma } from '@prisma/client';

type LifterRowWriter = Pick<Prisma.TransactionClient, 'friend'>;

export const LIVE_OWNER = { NOT: { user: { deletedAt: { not: null } } } };

// Household definitions survive deletion of their original author.
export async function sweepOrphanedLifterRows(
  db: LifterRowWriter,
  now = new Date()
): Promise<{ templates: number; friends: number }> {
  const orphaned = { deletedAt: null, user: { deletedAt: { not: null } } };
  const friends = await db.friend.updateMany({ where: orphaned, data: { deletedAt: now } });
  return { templates: 0, friends: friends.count };
}
