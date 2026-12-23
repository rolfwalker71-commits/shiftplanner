import { useEffect, useState } from "react";
import { Sparkles, X } from "lucide-react";
import { api, type BatchStatus } from "../api";
import type { ShiftType } from "../types";

/** Generates the pictures of several shift types one after the other, on the server. */
export function BatchGenerate({ types, onDone, onClose }: { types: ShiftType[]; onDone: () => void; onClose: () => void }) {
  const [chosen, setChosen] = useState<Set<string>>(() => new Set(types.map((t) => t.id)));
  const [status, setStatus] = useState<BatchStatus | null>(null);
  const [error, setError] = useState<string | null>(null);

  // A batch may already run (started earlier, page closed meanwhile).
  useEffect(() => {
    api.batchStatus().then((s) => s.total > 0 && setStatus(s)).catch(() => undefined);
  }, []);

  useEffect(() => {
    if (!status?.running) return;
    const timer = setInterval(async () => {
      try {
        const s = await api.batchStatus();
        if (s.done.length !== status.done.length || !s.running) onDone();
        setStatus(s);
      } catch {
        /* try again */
      }
    }, 4000);
    return () => clearInterval(timer);
  }, [status, onDone]);

  async function start() {
    setError(null);
    try {
      setStatus(await api.generateBatch(types.filter((t) => chosen.has(t.id)).map((t) => t.id)));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Fehler");
    }
  }

  const finished = status ? status.done.length + status.failed.length : 0;
  return (
    <div className="fixed inset-0 z-40 grid place-items-center bg-black/30 p-4">
      <div className="max-h-[90dvh] w-full max-w-2xl overflow-auto sheet rounded-3xl p-5">
        <div className="mb-3 flex items-start justify-between gap-3">
          <h2 className="text-[1.15rem] font-semibold">Bilder neu erzeugen</h2>
          <button type="button" className="grid size-11 place-items-center rounded-full hover:bg-canvas" onClick={onClose} aria-label="Schliessen">
            <X className="size-4" />
          </button>
        </div>
        {status && (status.running || finished > 0) ? (
          <div role="status">
            <p className="text-[0.9375rem]">
              {status.running ? `${finished} von ${status.total} fertig` : `Fertig: ${status.done.length} von ${status.total} erzeugt`}
              {status.current ? ` · gerade ${status.current}` : ""}
            </p>
            <div className="mt-2 h-2 overflow-hidden rounded-full bg-canvas">
              <div className="h-full bg-navy transition-all" style={{ width: `${(finished / Math.max(1, status.total)) * 100}%` }} />
            </div>
            {status.running ? (
              <p className="mt-2 text-[0.8125rem] leading-snug text-muted">
                Pro Bild etwa 1 bis 3 Minuten. Das läuft auf dem Server weiter, die Seite darf geschlossen werden.
              </p>
            ) : null}
            {status.failed.length ? (
              <p className="mt-2 text-[0.875rem] text-red-600 dark:text-red-400">{status.failed.map((f) => `${f.code}: ${f.error}`).join(" · ")}</p>
            ) : null}
            {!status.running ? (
              <button type="button" className="mt-4 h-11 rounded-full btn-secondary px-4" onClick={() => setStatus(null)}>Weitere erzeugen</button>
            ) : null}
          </div>
        ) : (
          <>
            <p className="text-[0.875rem] leading-snug text-muted">
              Die gewählten Schichtarten bekommen nacheinander ein neues Clay-3D-Bild nach ihrer Bildbeschreibung. Das bisherige Bild wird ersetzt.
            </p>
            <div className="mt-3 flex gap-2 text-[0.8125rem]">
              <button type="button" className="underline" onClick={() => setChosen(new Set(types.map((t) => t.id)))}>Alle</button>
              <button type="button" className="underline" onClick={() => setChosen(new Set())}>Keine</button>
            </div>
            <div className="mt-2 grid grid-cols-3 gap-2 sm:grid-cols-4">
              {types.map((t) => (
                <label key={t.id} className={`surface cursor-pointer overflow-hidden rounded-2xl ring-2 ${chosen.has(t.id) ? "ring-navy" : "ring-transparent opacity-60"}`}>
                  {t.imagePath ? <img src={t.imagePath} alt={t.code} className="aspect-square w-full object-cover" /> : <div className="grid aspect-square place-items-center text-muted">–</div>}
                  <span className="flex items-center gap-2 p-2 text-[0.875rem]">
                    <input
                      type="checkbox"
                      checked={chosen.has(t.id)}
                      onChange={(e) => {
                        const next = new Set(chosen);
                        if (e.target.checked) next.add(t.id);
                        else next.delete(t.id);
                        setChosen(next);
                      }}
                    />
                    <b>{t.code}</b>
                  </span>
                </label>
              ))}
            </div>
            {error ? <p className="mt-3 text-[0.875rem] text-red-600 dark:text-red-400">{error}</p> : null}
            <div className="mt-5 flex justify-end gap-2">
              <button type="button" className="h-11 rounded-full px-4" onClick={onClose}>Abbrechen</button>
              <button type="button" className="flex h-11 items-center gap-2 rounded-full btn-primary px-5 disabled:opacity-50" disabled={!chosen.size} onClick={start}>
                <Sparkles className="size-4" /> {chosen.size} Bilder erzeugen
              </button>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
