import type { User } from "@prisma/client";
import { prisma } from "../db.js";
import { activeProvider, eventMissing, removeShiftEvent, selectedCalendar, syncShiftEvent } from "./calendarSync.js";

/**
 * Writes pending calendar changes in the background and repeats them until they succeed. The state is in the database
 * (Shift.calendarPending, CalendarDeletion), so nothing is lost when the server restarts or the calendar is down.
 */
const TICK_MS = 60_000;
const MAX_DELAY_MS = 30 * 60_000;

const running = new Map<string, Promise<void>>();
const again = new Set<string>();
const backoff = new Map<string, { delay: number; next: number }>();

export function pendingCalendarCount(userId: string) {
  return Promise.all([
    prisma.shift.count({ where: { userId, calendarPending: true } }),
    prisma.calendarDeletion.count({ where: { userId } }),
  ]).then(([a, b]) => a + b);
}

/** Starts a run for the user (one at a time); a request during a run triggers another one afterwards. */
export function flushCalendar(userId: string): Promise<void> {
  const current = running.get(userId);
  if (current) {
    again.add(userId);
    return current;
  }
  const run = (async () => {
    do {
      again.delete(userId);
      const ok = await flushOnce(userId).catch(() => false);
      if (ok) backoff.delete(userId);
      else {
        const delay = Math.min(MAX_DELAY_MS, (backoff.get(userId)?.delay ?? TICK_MS / 2) * 2);
        backoff.set(userId, { delay, next: Date.now() + delay });
      }
    } while (again.has(userId));
  })().finally(() => running.delete(userId));
  running.set(userId, run);
  return run;
}

async function flushOnce(userId: string) {
  const user = await prisma.user.findUnique({ where: { id: userId } });
  if (!user) return true;
  if (!activeProvider(user) || !selectedCalendar(user)) {
    // No target calendar: nothing to write. Choosing one later transfers the plan ("Kommende Schichten übertragen").
    await prisma.shift.updateMany({ where: { userId, calendarPending: true }, data: { calendarPending: false } });
    await prisma.calendarDeletion.deleteMany({ where: { userId } });
    return true;
  }
  let ok = true;

  for (const gone of await prisma.calendarDeletion.findMany({ where: { userId }, orderBy: { createdAt: "asc" } })) {
    try {
      await removeShiftEvent(user, gone, true);
      await prisma.calendarDeletion.deleteMany({ where: { id: gone.id } });
    } catch {
      ok = false;
    }
  }

  const ids = await prisma.shift.findMany({
    where: { userId, calendarPending: true },
    select: { id: true },
    orderBy: { date: "asc" },
  });
  for (const { id } of ids) ok = (await writeShift(user, id)) && ok;
  return ok;
}

async function writeShift(user: User, id: string) {
  const shift = await prisma.shift.findUnique({ where: { id }, include: { shiftType: true } });
  if (!shift || !shift.calendarPending) return true;
  try {
    const refs = await syncShiftEvent(user, shift.shiftType, shift.date, shift);
    // Keep the old reference on failure: the next attempt then updates that entry instead of creating a second one.
    if (eventMissing(user, refs)) return false;
    const saved = await prisma.shift.updateMany({ where: { id }, data: refs });
    if (saved.count === 0) {
      // Deleted while the entry was being written.
      await prisma.calendarDeletion.create({ data: { userId: user.id, ...refs } });
      again.add(user.id);
      return true;
    }
    // Only done if the shift still is what was written; otherwise it stays pending for the next round.
    const now = await prisma.shift.findUnique({ where: { id }, include: { shiftType: true } });
    const same =
      now &&
      now.date === shift.date &&
      now.shiftTypeId === shift.shiftTypeId &&
      now.shiftType.updatedAt.getTime() === shift.shiftType.updatedAt.getTime();
    if (same) await prisma.shift.updateMany({ where: { id }, data: { calendarPending: false } });
    else again.add(user.id);
    return true;
  } catch {
    return false;
  }
}

async function tick() {
  const [shifts, deletions] = await Promise.all([
    prisma.shift.findMany({ where: { calendarPending: true }, select: { userId: true }, distinct: ["userId"] }),
    prisma.calendarDeletion.findMany({ select: { userId: true }, distinct: ["userId"] }),
  ]);
  for (const userId of new Set([...shifts, ...deletions].map((r) => r.userId))) {
    if ((backoff.get(userId)?.next ?? 0) <= Date.now()) void flushCalendar(userId);
  }
}

export function startCalendarQueue() {
  void tick().catch(() => undefined);
  setInterval(() => void tick().catch(() => undefined), TICK_MS).unref();
}
