import { useCallback, useEffect, useState } from "react";
import { api, type ConnectedDevice } from "../api";

function dateTime(iso: string) {
  const d = new Date(iso);
  const p = (n: number) => String(n).padStart(2, "0");
  return `${p(d.getDate())}.${p(d.getMonth() + 1)}.${d.getFullYear()} ${p(d.getHours())}:${p(d.getMinutes())}`;
}

/** Phones and tablets with the Shiftplanner app: create a pairing code, list and remove devices. */
export function DevicesSection() {
  const [devices, setDevices] = useState<ConnectedDevice[]>([]);
  const [code, setCode] = useState<{ code: string; expiresAt: string } | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(() => {
    api.devices().then(setDevices).catch(() => undefined);
  }, []);
  useEffect(load, [load]);

  // While a code is shown, the new device appears by itself; an expired code disappears.
  useEffect(() => {
    if (!code) return;
    const timer = setInterval(() => {
      load();
      if (Date.parse(code.expiresAt) < Date.now()) setCode(null);
    }, 4000);
    return () => clearInterval(timer);
  }, [code, load]);

  async function run(action: () => Promise<unknown>) {
    setError(null);
    try {
      await action();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Fehler");
    }
  }

  return (
    <section className="surface rounded-2xl p-4">
      <h2 className="font-medium">Geräte</h2>
      <p className="mt-1 text-[0.875rem] leading-snug text-muted">
        Android-Geräte mit der App Shiftplanner zeigen und bearbeiten denselben Plan. In der App unter Einstellungen › Server den Code eingeben.
      </p>
      {devices.length ? (
        <ul className="mt-3 flex flex-col gap-2">
          {devices.map((d) => (
            <li key={d.id} className="flex items-center justify-between gap-3">
              <span className="min-w-0">
                <span className="block truncate text-[0.9375rem]">{d.name}</span>
                <span className="block text-[0.8125rem] text-muted">
                  {d.lastSeenAt ? `Zuletzt abgeglichen: ${dateTime(d.lastSeenAt)}` : "Noch nicht abgeglichen"}
                </span>
              </span>
              <button
                type="button"
                className="inline-flex h-11 shrink-0 items-center rounded-full btn-secondary px-4"
                aria-label={`${d.name} entfernen`}
                onClick={() => {
                  if (!window.confirm(`${d.name} entfernen? Das Gerät gleicht danach nicht mehr ab.`)) return;
                  void run(async () => {
                    await api.removeDevice(d.id);
                    load();
                  });
                }}
              >
                Entfernen
              </button>
            </li>
          ))}
        </ul>
      ) : null}
      {code ? (
        <div className="mt-3 rounded-2xl bg-canvas p-4 text-center" role="status">
          <p className="select-all font-mono text-[1.75rem] font-semibold tracking-widest">{code.code}</p>
          <p className="mt-1 text-[0.8125rem] text-muted">Gültig bis {dateTime(code.expiresAt)}, für ein Gerät</p>
        </div>
      ) : null}
      <button
        type="button"
        className="mt-3 inline-flex h-11 items-center rounded-full btn-primary px-4"
        onClick={() => void run(async () => setCode(await api.deviceCode()))}
      >
        {code ? "Neuer Code" : "Gerät verbinden"}
      </button>
      {error ? (
        <p className="mt-2 text-[0.8125rem] leading-snug text-ink" role="alert">
          {error}
        </p>
      ) : null}
    </section>
  );
}
