import type { FastifyInstance } from "fastify";
import { requireUserOrDevice } from "../session.js";
import { applyChanges, changesSchema, planState, setTypeImage, withPlanLock } from "../lib/planSync.js";

export async function syncRoutes(app: FastifyInstance) {
  app.addContentTypeParser("image/png", { parseAs: "buffer", bodyLimit: 8 * 1024 * 1024 }, (_req, body, done) => done(null, body));

  /** The whole plan: shift types with picture links, and one shift per day. */
  app.get("/api/sync", async (req, reply) => {
    const user = await requireUserOrDevice(req, reply);
    if (!user) return;
    reply.header("Cache-Control", "no-store");
    return withPlanLock(user.id, () => planState(user));
  });

  /** Sends local changes and returns the resulting plan. */
  app.post("/api/sync", async (req, reply) => {
    const user = await requireUserOrDevice(req, reply);
    if (!user) return;
    const parsed = changesSchema.safeParse(req.body);
    if (!parsed.success) {
      const issue = parsed.error.issues[0];
      return reply.code(400).send({ error: `Ungültige Daten (${issue.path.join(".")}: ${issue.message})` });
    }
    reply.header("Cache-Control", "no-store");
    return withPlanLock(user.id, () => applyChanges(user, parsed.data));
  });

  app.put("/api/sync/types/:uuid/image", async (req, reply) => {
    const user = await requireUserOrDevice(req, reply);
    if (!user) return;
    if (!Buffer.isBuffer(req.body)) return reply.code(415).send({ error: "PNG erwartet" });
    const body = req.body;
    return withPlanLock(user.id, async () => {
      const error = await setTypeImage(user, (req.params as { uuid: string }).uuid, body);
      return error ? reply.code(400).send({ error }) : planState(user);
    });
  });

  app.delete("/api/sync/types/:uuid/image", async (req, reply) => {
    const user = await requireUserOrDevice(req, reply);
    if (!user) return;
    return withPlanLock(user.id, async () => {
      const error = await setTypeImage(user, (req.params as { uuid: string }).uuid, null);
      return error ? reply.code(400).send({ error }) : planState(user);
    });
  });
}
