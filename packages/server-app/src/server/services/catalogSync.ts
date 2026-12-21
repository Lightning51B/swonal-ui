import { createHash } from 'node:crypto';
import { createReadStream, createWriteStream, existsSync } from 'node:fs';
import { mkdtemp, rm, stat } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { pipeline } from 'node:stream/promises';
import type { Request, Response } from 'express';
import { ZipFile } from 'yazl';
import { z } from 'zod';
import rules from '../../../../catalog/program-import.json';
import { isRequestAuthenticated } from './authService';
import { guardCatalogRead, programLibraryPath } from './programLibrary';
import { MAX_BYTES, MAX_ANIMATIONS, MAX_CLIP, animationKey, mediaDirectory, importCatalog } from './programImport';

const idsSchema = z.array(z.string().min(1).max(128).refine((id) => !id.includes('\0'))).max(5000);

export function programIds(): string[] {
  const path = programLibraryPath();
  const check = guardCatalogRead(path);
  if (!existsSync(path)) return [];
  const db = new DatabaseSync(path, { readOnly: true });
  try {
    db.exec('PRAGMA trusted_schema=OFF');
    if (db.prepare('PRAGMA user_version').get()?.user_version !== 3) throw new Error('Incompatible catalog');
    return idsSchema.parse(db.prepare('SELECT id FROM programs ORDER BY id COLLATE BINARY LIMIT 5001')
      .all().map((row) => row.id));
  } finally {
    db.close();
    check();
  }
}

export function programCatalogFingerprint() {
  try {
    return createHash('sha256').update(programIds().join('\0')).digest('hex');
  } catch {
    // An unavailable optional library must never prevent an ordinary workout pull.
    return undefined;
  }
}

export async function receiveCatalog(req: Request, res: Response) {
  const sha = req.get('X-Catalog-SHA256');
  if (!sha || !/^[a-f0-9]{64}$/.test(sha)) {
    res.status(400).json({ error: 'Expected catalog checksum.' });
    return;
  }
  await importCatalog(req, res, sha);
}

// Create a fresh database so only requested programs and their referenced rows leave the server.
function buildSubset(path: string, ids: string[]) {
  const db = new DatabaseSync(path);
  try {
    db.exec('PRAGMA trusted_schema=OFF');
    for (const sql of rules.schema) db.exec(sql);
    db.exec('PRAGMA user_version=3');
    db.prepare('ATTACH DATABASE ? AS incoming').run(programLibraryPath());
    db.exec('BEGIN');
    db.exec('CREATE TEMP TABLE new_programs (id TEXT PRIMARY KEY)');
    const insert = db.prepare('INSERT INTO new_programs VALUES (?)');
    for (const id of ids) insert.run(id);
    for (const sql of rules.merge.slice(1)) db.exec(sql);
    db.exec('COMMIT');
    return db.prepare(rules.animationKeys).all().map(row => String(Object.values(row)[0]));
  } finally {
    db.close();
  }
}

let exporting = false;
export async function exportCatalog(req: Request, res: Response) {
  const ids = idsSchema.min(1).safeParse(req.body);
  if (!ids.success) {
    res.status(400).json({ error: 'Expected program IDs.' });
    return;
  }
  if (exporting) {
    res.status(409).json({ error: 'Another catalog is being exported.' });
    return;
  }
  exporting = true;
  let dir: string | undefined;
  try {
    const check = guardCatalogRead();
    const available = new Set(programIds());
    if (ids.data.some((id) => !available.has(id))) throw new Error('Unknown program');
    dir = await mkdtemp(join(tmpdir(), 'swonal-programs-'));
    const path = join(dir, 'program-library.db');
    const archive = join(dir, 'programs.zip');
    const keys = buildSubset(path, ids.data);
    let total = (await stat(path)).size;
    if (total > MAX_BYTES) throw new Error('Catalog too large');
    const clips = new Map<string, string>();
    for (const key of keys) {
      if (key.length > 128 || !animationKey.test(key)) continue;
      const file = join(mediaDirectory(), `program-${key}.mp4`);
      if (!existsSync(file)) continue;
      const { size } = await stat(file);
      if (size < 32 || size > MAX_CLIP) continue;
      if (total + size > MAX_BYTES || clips.size >= MAX_ANIMATIONS) {
        // The trainer can split multiple IDs. A single program must still transfer when
        // optional demonstrations accumulated across imports exceed the archive limit.
        if (ids.data.length > 1) throw new Error('Catalog too large');
        continue;
      }
      total += size;
      clips.set(key, file);
    }
    async function writeArchive(includeClips: boolean) {
      const zip = new ZipFile();
      const hash = createHash('sha256');
      const output = createWriteStream(archive, { flags: 'wx', mode: 0o600 });
      zip.on('error', (err) => output.destroy(err));
      const written = pipeline(zip.outputStream, output);
      zip.outputStream.on('data', (chunk) => hash.update(chunk));
      zip.addFile(path, 'program-library.db');
      if (includeClips) for (const [key, file] of clips) zip.addFile(file, `animations/${key}.mp4`);
      zip.end();
      await written;
      return { size: (await stat(archive)).size, digest: hash.digest('hex') };
    }
    let result = await writeArchive(true);
    if (result.size > MAX_BYTES && ids.data.length === 1 && clips.size) {
      // ZIP headers and compressed data can exceed the aggregate uncompressed estimate.
      await rm(archive);
      result = await writeArchive(false);
    }
    if (result.size > MAX_BYTES || !isRequestAuthenticated(req)) throw new Error('Cannot transfer');
    check();
    res.set('X-Catalog-SHA256', result.digest);
    res.set('Content-Length', String(result.size));
    res.type('application/zip');
    await pipeline(createReadStream(archive), res);
  } catch {
    if (!res.headersSent && !res.destroyed) res.status(400).json({ error: 'Catalog export unavailable.' });
  } finally {
    exporting = false;
    if (dir) await rm(dir, { recursive: true, force: true }).catch(() => {});
  }
}
