import { createHash } from 'node:crypto';
import type { DatabaseSync } from 'node:sqlite';
import { z } from 'zod';

export const catalogIdsSchema = z.array(z.string().min(1).max(128).refine(id => !id.includes('\0'))).max(5000);

// Check NUL inside SQLite too. Text returned by an older SQLite binding can
// already be truncated before JavaScript validates the manifest.
export function readCatalogIds(db: DatabaseSync) {
  const rows = db.prepare(`
    SELECT CASE WHEN instr(id, char(0)) = 0 THEN id END AS programId
    FROM programs ORDER BY id COLLATE BINARY LIMIT 5001
  `).all();
  return catalogIdsSchema.parse(rows.map(row => row.programId));
}

// Match java.util.UUID.nameUUIDFromBytes, including its version and variant bits.
export function stableId(value: string) {
  const bytes = createHash('md5').update(value, 'utf8').digest();
  bytes[6] = (bytes[6] & 15) | 48;
  bytes[8] = (bytes[8] & 63) | 128;
  const hex = bytes.toString('hex');
  return [hex.slice(0, 8), hex.slice(8, 12), hex.slice(12, 16), hex.slice(16, 20), hex.slice(20)].join('-');
}
