import { randomBytes, randomInt } from "node:crypto";
import type { FastifyInstance } from "fastify";
import { z } from "zod";
import { prisma } from "../db.js";
import { getDevice, hashToken, requireUser } from "../session.js";

/** No 0/O, 1/I/L: the code is typed by hand. */
const ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
const CODE_LENGTH = 8;
const TTL_MS = 10 * 60_000;
const MAX_FAILURES = 50;

const codes = new Map<string, { userId: string; expires: number }>();
let failures: number[] = [];

const normalize = (code: string) => code.toUpperCase().replace(/[^A-Z0-9]/g, "");

export async function deviceRoutes(app: FastifyInstance) {
  /** Shown in the web app, typed into the phone. Creating a new code cancels the previous one. */
  app.post("/api/devices/code", async (req, reply) => {
    const user = await requireUser(req, reply);
    if (!user) return;
    const now = Date.now();
    for (const [code, entry] of codes) if (entry.userId === user.id || entry.expires < now) codes.delete(code);
    const code = Array.from({ length: CODE_LENGTH }, () => ALPHABET[randomInt(ALPHABET.length)]).join("");
    codes.set(code, { userId: user.id, expires: now + TTL_MS });
    reply.header("Cache-Control", "no-store");
    return { code: `${code.slice(0, 4)}-${code.slice(4)}`, expiresAt: new Date(now + TTL_MS).toISOString() };
  });

  app.post("/api/devices/pair", async (req, reply) => {
    const parsed = z.object({ code: z.string().max(40), name: z.string().trim().max(60).default("") }).safeParse(req.body);
    if (!parsed.success) return reply.code(400).send({ error: "Code fehlt" });
    const now = Date.now();
    failures = failures.filter((t) => t > now - TTL_MS);
    if (failures.length >= MAX_FAILURES) {
      return reply.code(429).send({ error: "Zu viele Versuche. Bitte in 10 Minuten erneut probieren." });
    }
    const code = normalize(parsed.data.code);
    const entry = codes.get(code);
    if (!entry || entry.expires < now) {
      failures.push(now);
      return reply.code(403).send({ error: "Der Code ist falsch oder abgelaufen." });
    }
    codes.delete(code);
    const token = randomBytes(32).toString("base64url");
    const device = await prisma.device.create({
      data: { userId: entry.userId, name: parsed.data.name || "Gerät", tokenHash: hashToken(token) },
      include: { user: true },
    });
    reply.header("Cache-Control", "no-store");
    return { token, account: device.user.name || device.user.email };
  });

  app.get("/api/devices", async (req, reply) => {
    const user = await requireUser(req, reply);
    if (!user) return;
    return prisma.device.findMany({
      where: { userId: user.id },
      select: { id: true, name: true, createdAt: true, lastSeenAt: true },
      orderBy: { createdAt: "asc" },
    });
  });

  /** The device disconnects itself. */
  app.delete("/api/devices/self", async (req, reply) => {
    const device = await getDevice(req);
    if (!device) return reply.code(401).send({ error: "Gerät ist nicht mehr verbunden" });
    await prisma.device.deleteMany({ where: { id: device.id } });
    return { ok: true };
  });

  app.delete("/api/devices/:id", async (req, reply) => {
    const user = await requireUser(req, reply);
    if (!user) return;
    const { id } = req.params as { id: string };
    await prisma.device.deleteMany({ where: { id, userId: user.id } });
    return { ok: true };
  });
}
