import { randomUUID } from "node:crypto";
import { mkdir, rm, stat, writeFile } from "node:fs/promises";
import { basename, resolve } from "node:path";
import type { ShiftType, User } from "@prisma/client";
import { PNG } from "pngjs";
import { z } from "zod";
import { prisma } from "../db.js";
import { flushCalendar, pendingCalendarCount } from "./calendarQueue.js";
import { uploadsDir } from "./images.js";
import { notifyShiftIfDue } from "./reminders.js";
import { thumbPath } from "./thumbs.js";

/*
 * Two-way sync for the native apps. A device sends only what changed there since its last sync and gets the whole plan
 * back. Per day and per shift type the last writer wins. The apps know one shift per day.
 */

const uuid = z.string().uuid().transform((v) => v.toUpperCase());
const time = z.string().regex(/^\d{2}:\d{2}$/).nullable().catch(null).default(null);
const date = z
  .string()
  .regex(/^\d{4}-\d{2}-\d{2}$/)
  .refine((d) => !Number.isNaN(Date.parse(d)) && new Date(d).toISOString().startsWith(d));
const text = (max: number) => z.string().transform((v) => v.trim().slice(0, max));

const typeSchema = z.object({
  uuid,
  code: text(16).pipe(z.string().min(1)),
  name: text(80),
  startTime: time,
  endTime: time,
  breakMinutes: z.number().int().transform((v) => Math.min(240, Math.max(0, v))).default(0),
  allDay: z.boolean().default(false),
  color: z.string().regex(/^#[0-9a-fA-F]{6}$/).catch("#E8A87C"),
  description: text(500).default(""),
  showCodeInImage: z.boolean().default(false),
  sortOrder: z.number().int().default(0),
});

export const changesSchema = z.object({
  types: z.array(typeSchema).max(200).default([]),
  deletedTypes: z.array(uuid).max(200).default([]),
  days: z.array(z.object({ date, typeUuid: uuid.nullable() })).max(4000).default([]),
});
export type PlanChanges = z.infer<typeof changesSchema>;

const imageFile = (type: ShiftType) => (type.imagePath ? resolve(uploadsDir, basename(type.imagePath)) : null);

async function imageVersion(type: ShiftType) {
  const file = imageFile(type);
  if (!file) return null;
  return stat(file).then((s) => Math.floor(s.mtimeMs), () => null);
}

/** Types created in the web app get their UUID the first time a device asks. */
async function typesWithUuid(userId: string) {
  const types = await prisma.shiftType.findMany({ where: { userId }, orderBy: [{ sortOrder: "asc" }, { createdAt: "asc" }] });
  for (const t of types) {
    if (t.clientUuid) continue;
    await prisma.shiftType.updateMany({ where: { id: t.id, clientUuid: null }, data: { clientUuid: randomUUID().toUpperCase() } });
    t.clientUuid = (await prisma.shiftType.findUniqueOrThrow({ where: { id: t.id } })).clientUuid;
  }
  return types;
}

export async function planState(user: User, aliases: Record<string, string> = {}) {
  const types = await typesWithUuid(user.id);
  const uuidById = new Map(types.map((t) => [t.id, t.clientUuid!]));
  const shifts = await prisma.shift.findMany({
    where: { userId: user.id },
    select: { date: true, shiftTypeId: true },
    orderBy: { createdAt: "asc" },
  });
  // The web app allows several shifts on a day: the devices show the one added last.
  const days = new Map<string, string>();
  for (const s of shifts) if (uuidById.has(s.shiftTypeId)) days.set(s.date, uuidById.get(s.shiftTypeId)!);
  return {
    version: 1,
    account: user.name || user.email,
    calendarPending: await pendingCalendarCount(user.id),
    aliases,
    types: await Promise.all(
      types.map(async (t) => {
        const version = await imageVersion(t);
        return {
          uuid: t.clientUuid!,
          code: t.code,
          name: t.name,
          startTime: t.startTime,
          endTime: t.endTime,
          breakMinutes: t.breakMinutes,
          allDay: t.allDay,
          color: t.color,
          description: t.description,
          showCodeInImage: t.showCodeInImage,
          sortOrder: t.sortOrder,
          imageVersion: version,
          imageUrl: version === null ? null : await thumbPath(t.imagePath, 512),
        };
      }),
    ),
    days: [...days].sort(([a], [b]) => a.localeCompare(b)).map(([d, typeUuid]) => ({ date: d, typeUuid })),
  };
}

function today(timeZone: string) {
  return new Intl.DateTimeFormat("en-CA", { timeZone, year: "numeric", month: "2-digit", day: "2-digit" }).format(new Date());
}

const markUpcoming = (user: User, shiftTypeId: string) =>
  prisma.shift.updateMany({
    where: { userId: user.id, shiftTypeId, date: { gte: today(user.timezone) } },
    data: { calendarPending: true },
  });

async function removeShifts(user: User, where: { date?: string; shiftTypeId?: string; id?: { not: string } }) {
  const gone = await prisma.shift.findMany({ where: { ...where, userId: user.id } });
  if (!gone.length) return;
  const refs = gone.filter((s) => s.googleEventId || s.caldavEventUrl);
  await prisma.$transaction([
    ...refs.map((s) =>
      prisma.calendarDeletion.create({
        data: { userId: user.id, googleEventId: s.googleEventId, caldavEventUrl: s.caldavEventUrl },
      }),
    ),
    prisma.shift.deleteMany({ where: { id: { in: gone.map((s) => s.id) } } }),
  ]);
}

/**
 * Applies the changes of a device. A new type whose code already exists is not created twice: `aliases` tells the
 * device which existing type to use instead.
 */
async function apply(user: User, changes: PlanChanges) {
  const aliases: Record<string, string> = {};
  const types = await typesWithUuid(user.id);
  const byUuid = new Map(types.map((t) => [t.clientUuid!, t]));

  // Deletions first, so their codes are free for new types.
  for (const id of changes.deletedTypes) {
    const t = byUuid.get(id);
    if (!t) continue;
    await removeShifts(user, { shiftTypeId: t.id });
    await prisma.shiftType.deleteMany({ where: { id: t.id, userId: user.id } });
    const file = imageFile(t);
    if (file) await rm(file, { force: true });
    byUuid.delete(id);
  }

  for (const { uuid: id, ...fields } of changes.types) {
    const data = { ...fields, name: fields.name || fields.code };
    const known = byUuid.get(id);
    const sameCode = [...byUuid.values()].find((t) => t !== known && t.code.toLowerCase() === data.code.toLowerCase());
    if (!known) {
      if (sameCode) {
        aliases[id] = sameCode.clientUuid!;
        continue;
      }
      byUuid.set(id, await prisma.shiftType.create({ data: { ...data, userId: user.id, clientUuid: id } }));
      continue;
    }
    // The code is taken by another type: keep the old one, everything else is saved.
    if (sameCode) data.code = known.code;
    byUuid.set(id, await prisma.shiftType.update({ where: { id: known.id }, data }));
    const inCalendar = ["code", "name", "startTime", "endTime", "allDay", "description"] as const;
    if (inCalendar.some((k) => known[k] !== data[k])) await markUpcoming(user, known.id);
  }

  const placed: string[] = [];
  for (const { date: day, typeUuid } of changes.days) {
    if (typeUuid === null) {
      await removeShifts(user, { date: day });
      continue;
    }
    const type = byUuid.get(aliases[typeUuid] ?? typeUuid);
    if (!type) continue; // deleted on another device in the meantime
    // Changing the existing shift keeps its calendar entry.
    const existing = await prisma.shift.findFirst({ where: { userId: user.id, date: day }, orderBy: { createdAt: "desc" } });
    if (existing) {
      await removeShifts(user, { date: day, id: { not: existing.id } });
      if (existing.shiftTypeId === type.id) continue;
      await prisma.shiftReminder.deleteMany({ where: { shiftId: existing.id } });
      await prisma.shift.update({ where: { id: existing.id }, data: { shiftTypeId: type.id, calendarPending: true } });
      placed.push(existing.id);
    } else {
      const created = await prisma.shift.create({
        data: { userId: user.id, shiftTypeId: type.id, date: day, calendarPending: true },
      });
      placed.push(created.id);
    }
  }
  return { aliases, placed };
}

/** One change set at a time per user, so two devices never create the same day twice. */
const locks = new Map<string, Promise<unknown>>();
export function withPlanLock<T>(userId: string, work: () => Promise<T>): Promise<T> {
  const next = (locks.get(userId) ?? Promise.resolve()).then(work, work);
  const settled = next.catch(() => undefined);
  locks.set(userId, settled);
  void settled.then(() => {
    if (locks.get(userId) === settled) locks.delete(userId);
  });
  return next;
}

export async function applyChanges(user: User, changes: PlanChanges) {
  const { aliases, placed } = await apply(user, changes);
  void flushCalendar(user.id);
  for (const id of placed) notifyShiftIfDue(id).catch(() => undefined);
  return planState(user, aliases);
}

const MAX_SIDE = 2048;

/** Checks the header before decoding, so a tiny file cannot unpack into a huge picture. */
function validPng(data: Buffer) {
  const signature = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
  if (data.length < 33 || !data.subarray(0, 8).equals(signature)) return false;
  const width = data.readUInt32BE(16);
  const height = data.readUInt32BE(20);
  if (!width || !height || width > MAX_SIDE || height > MAX_SIDE) return false;
  try {
    PNG.sync.read(data);
    return true;
  } catch {
    return false;
  }
}

/** Stores (or with `null` removes) the picture of a type. Returns an error text, or null when done. */
export async function setTypeImage(user: User, typeUuid: string, png: Buffer | null): Promise<string | null> {
  const type = await prisma.shiftType.findFirst({ where: { userId: user.id, clientUuid: typeUuid.toUpperCase() } });
  if (!type) return "Schichtart unbekannt";
  if (png) {
    if (!validPng(png)) return "Das Bild ist ungültig";
    await mkdir(uploadsDir, { recursive: true });
    await writeFile(resolve(uploadsDir, `${type.id}.png`), png);
  } else {
    const file = imageFile(type);
    if (file) await rm(file, { force: true });
  }
  await prisma.shiftType.update({
    where: { id: type.id },
    data: { imagePath: png ? `/uploads/illustrations/${type.id}.png` : null, googleDriveFileId: null },
  });
  await markUpcoming(user, type.id);
  void flushCalendar(user.id);
  return null;
}
