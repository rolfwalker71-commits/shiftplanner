import Fastify from "fastify";
import cors from "@fastify/cors";
import cookie from "@fastify/cookie";
import multipart from "@fastify/multipart";
import staticFiles from "@fastify/static";
import { existsSync } from "node:fs";
import { mkdir } from "node:fs/promises";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { env } from "./env.js";
import { authRoutes } from "./routes/auth.js";
import { shiftTypeRoutes } from "./routes/shiftTypes.js";
import { shiftRoutes } from "./routes/shifts.js";
import { importPlanRoutes } from "./routes/importPlan.js";
import { pushRoutes } from "./routes/push.js";
import { widgetRoutes } from "./routes/widget.js";
import { deviceRoutes } from "./routes/devices.js";
import { syncRoutes } from "./routes/sync.js";
import { startCalendarQueue } from "./lib/calendarQueue.js";
import { startReminderScheduler } from "./lib/reminders.js";
import { configureWebPush } from "./lib/vapid.js";
import { cropStoredIllustrations } from "./lib/images.js";
import { commit, version } from "./lib/version.js";

const here = dirname(fileURLToPath(import.meta.url));
const uploadsRoot = resolve(here, "../uploads");
const frontendDist = resolve(here, "../../frontend/dist");

await mkdir(uploadsRoot, { recursive: true });
await mkdir(resolve(here, "../data"), { recursive: true });

const app = Fastify({ logger: true });

await app.register(cors, {
  origin: env.APP_URL,
  credentials: true,
});
await app.register(cookie);
await app.register(multipart, { limits: { fileSize: 20 * 1024 * 1024, files: 1 } });

await app.register(staticFiles, {
  root: uploadsRoot,
  prefix: "/uploads/",
  decorateReply: false,
});

await app.register(authRoutes);
await app.register(shiftTypeRoutes);
await app.register(shiftRoutes);
await app.register(importPlanRoutes);
await app.register(pushRoutes);
await app.register(widgetRoutes);
await app.register(deviceRoutes);
await app.register(syncRoutes);

app.get("/api/health", async () => ({ ok: true, version, commit }));

if (existsSync(frontendDist)) {
  await app.register(staticFiles, {
    root: frontendDist,
    prefix: "/",
  });
  app.setNotFoundHandler((req, reply) => {
    if (req.raw.url?.startsWith("/api/") || req.raw.url?.startsWith("/uploads/")) {
      return reply.code(404).send({ error: "Nicht gefunden" });
    }
    return reply.sendFile("index.html");
  });
}

await app.listen({ port: env.API_PORT, host: "0.0.0.0" });
await cropStoredIllustrations();
await configureWebPush();
startReminderScheduler();
startCalendarQueue();
