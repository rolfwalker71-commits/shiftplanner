import type { CalendarProvider, Shift, ShiftType, Status, WidgetPayload, WidgetSettings } from "./types";

export type ImportPreviewDay = {
  day: number;
  date: string;
  code: string | null;
  label: string;
  confidence: "high" | "low";
  thumb: string;
  shiftTypeId: string | null;
  matched: boolean;
};

export type BatchStatus = { total: number; queue: string[]; done: string[]; failed: { code: string; error: string }[]; current: string | null; running: boolean };

export type ConnectedDevice = { id: string; name: string; createdAt: string; lastSeenAt: string | null };

export type ImportPreview = {
  person: string;
  monthHint: string | null;
  month: string;
  days: ImportPreviewDay[];
  missing: string[];
};

async function req<T>(path: string, init?: RequestInit): Promise<T> {
  const headers = new Headers(init?.headers);
  if (init?.body && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  const res = await fetch(path, {
    credentials: "include",
    ...init,
    headers,
  });
  if (!res.ok) {
    let message = res.statusText || `Fehler ${res.status}`;
    try {
      const body = (await res.json()) as { error?: unknown; message?: string };
      if (typeof body.message === "string" && body.message) message = body.message;
      else if (typeof body.error === "string") message = body.error;
    } catch {
      /* ignore */
    }
    throw new Error(message);
  }
  return res.json() as Promise<T>;
}

export const api = {
  status: () => req<Status>("/api/auth/status"),
  demoLogin: () => req<{ ok: boolean }>("/api/auth/demo", { method: "POST" }),
  caldavLogin: (username: string, password: string) =>
    req<{ ok: boolean }>("/api/auth/caldav", { method: "POST", body: JSON.stringify({ username, password }) }),
  caldavConnect: (body: { serverUrl?: string; username: string; password: string }) =>
    req<{ ok: boolean; calendars: number }>("/api/caldav/connect", { method: "POST", body: JSON.stringify(body) }),
  caldavDisconnect: () => req<{ ok: boolean }>("/api/caldav", { method: "DELETE" }),
  resyncCalendar: () => req<{ total: number; synced: number }>("/api/calendar/resync", { method: "POST" }),
  logout: () => req<{ ok: boolean }>("/api/auth/logout", { method: "POST" }),
  shiftTypes: () => req<ShiftType[]>("/api/shift-types"),
  generateBatch: (ids: string[]) => req<BatchStatus>("/api/shift-types/generate-batch", { method: "POST", body: JSON.stringify({ ids }) }),
  batchStatus: () => req<BatchStatus>("/api/shift-types/generate-batch"),
  /** Types with their device-wide uuid (same as the native apps use). */
  syncTypes: () => req<{ types: { uuid: string; code: string; name: string }[] }>("/api/sync"),
  /** Replaces the picture of a type (PNG). */
  putTypeImage: (uuid: string, png: Blob) =>
    req<unknown>(`/api/sync/types/${encodeURIComponent(uuid)}/image`, { method: "PUT", body: png, headers: { "Content-Type": "image/png" } }),
  createType: (body: Partial<ShiftType>) =>
    req<ShiftType>("/api/shift-types", { method: "POST", body: JSON.stringify(body) }),
  updateType: (id: string, body: Partial<ShiftType>) =>
    req<ShiftType>(`/api/shift-types/${id}`, { method: "PATCH", body: JSON.stringify(body) }),
  deleteType: (id: string) =>
    req<{ ok: boolean }>(`/api/shift-types/${id}`, { method: "DELETE" }),
  previewPrompt: (body: Partial<ShiftType>) =>
    req<{ prompt: string }>("/api/shift-types/preview-prompt", {
      method: "POST",
      body: JSON.stringify(body),
    }),
  generateImage: async (id: string) => {
    const url = `/api/shift-types/${id}/generate-image`;
    await req<{ status: string }>(url, { method: "POST" });
    for (let tries = 0; tries < 200; tries++) {
      await new Promise((done) => setTimeout(done, 3000));
      const job = await req<{ status: string; error?: string; type?: ShiftType & { prompt: string } }>(url);
      if (job.status === "done" && job.type) return job.type;
      if (job.status === "error") throw new Error(job.error ?? "KI-Bild fehlgeschlagen");
    }
    throw new Error("Das Bild ist nach 10 Minuten noch nicht fertig.");
  },
  shifts: (from: string, to: string) =>
    req<Shift[]>(`/api/shifts?from=${from}&to=${to}`),
  createShift: (shiftTypeId: string, date: string) =>
    req<Shift>("/api/shifts", { method: "POST", body: JSON.stringify({ shiftTypeId, date }) }),
  moveShift: (id: string, date: string) =>
    req<Shift>(`/api/shifts/${id}`, { method: "PATCH", body: JSON.stringify({ date }) }),
  deleteShift: (id: string) => req<{ ok: boolean }>(`/api/shifts/${id}`, { method: "DELETE" }),
  calendars: () =>
    req<{
      items: { id: string; summary: string; primary?: boolean }[];
      selectedCalendarId: string | null;
      provider: CalendarProvider | null;
    }>(
      "/api/calendars",
    ),
  saveSettings: (body: { selectedCalendarId?: string; calendarProvider?: CalendarProvider; timezone?: string }) =>
    req("/api/settings", { method: "PUT", body: JSON.stringify(body) }),
  devices: () => req<ConnectedDevice[]>("/api/devices"),
  deviceCode: () => req<{ code: string; expiresAt: string }>("/api/devices/code", { method: "POST" }),
  removeDevice: (id: string) => req<{ ok: boolean }>(`/api/devices/${id}`, { method: "DELETE" }),
  pushKey: () => req<{ publicKey: string }>("/api/push/vapid-public-key"),
  pushStatus: () => req<{ subscribed: boolean; devices: number }>("/api/push/status"),
  pushSubscribe: (body: { endpoint: string; keys: { p256dh: string; auth: string } }) =>
    req<{ ok: boolean }>("/api/push/subscribe", { method: "POST", body: JSON.stringify(body) }),
  pushUnsubscribe: (endpoint?: string) =>
    req<{ ok: boolean }>(
      endpoint
        ? `/api/push/subscribe?endpoint=${encodeURIComponent(endpoint)}`
        : "/api/push/subscribe",
      { method: "DELETE" },
    ),
  pushTest: () => req<{ ok: boolean }>("/api/push/test", { method: "POST" }),
  widgetSettings: () => req<{ settings: WidgetSettings; hasToken: boolean }>("/api/widget/settings"),
  saveWidgetSettings: (body: Partial<WidgetSettings>) =>
    req<{ settings: WidgetSettings }>("/api/widget/settings", { method: "PUT", body: JSON.stringify(body) }),
  widgetPreview: () => req<WidgetPayload>("/api/widget/preview"),
  widgetScript: async (base: string) => {
    const res = await fetch(`/api/widget/script?base=${encodeURIComponent(base)}`, { credentials: "include" });
    if (!res.ok) throw new Error("Skript konnte nicht geladen werden");
    return res.text();
  },
  rotateWidgetToken: () => req<{ ok: boolean }>("/api/widget/token", { method: "POST" }),
  previewImport: async (file: File, month: string, person: string) => {
    const body = new FormData();
    body.append("file", file);
    body.append("month", month);
    body.append("person", person);
    const res = await fetch("/api/import/preview", { method: "POST", credentials: "include", body });
    if (!res.ok) {
      let message = res.statusText;
      try {
        const json = (await res.json()) as { error?: string };
        if (json.error) message = json.error;
      } catch {
        /* ignore */
      }
      throw new Error(message);
    }
    return res.json() as Promise<ImportPreview>;
  },
  ensureImportTypes: (codes: string[]) =>
    req<{ created: ShiftType[]; types: ShiftType[] }>("/api/import/ensure-types", {
      method: "POST",
      body: JSON.stringify({ codes }),
    }),
  commitImport: (days: { date: string; shiftTypeId: string }[]) =>
    req<{ ok: boolean; count: number }>("/api/import/commit", {
      method: "POST",
      body: JSON.stringify({ days }),
    }),
};
