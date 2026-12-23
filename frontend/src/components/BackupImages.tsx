import { useState } from "react";
import { ImageUp, X } from "lucide-react";
import { api } from "../api";

type Candidate = { uuid: string; code: string; name: string; src: string; take: boolean };

/** Decodes a picture from the backup and re-encodes it as PNG (at most 1024 px), as the server stores PNG only. */
async function toPng(src: string): Promise<Blob> {
  const img = new Image();
  img.src = src;
  await img.decode();
  const scale = Math.min(1, 1024 / Math.max(img.naturalWidth, img.naturalHeight));
  const canvas = document.createElement("canvas");
  canvas.width = Math.max(1, Math.round(img.naturalWidth * scale));
  canvas.height = Math.max(1, Math.round(img.naturalHeight * scale));
  canvas.getContext("2d")!.drawImage(img, 0, 0, canvas.width, canvas.height);
  return new Promise((done, fail) => canvas.toBlob((b) => (b ? done(b) : fail(new Error("Bild nicht lesbar"))), "image/png"));
}

/**
 * Takes the pictures of the shift types from a backup of the Shiftplanner app (Mehr → Daten → Backup teilen,
 * «Schichtbilder einschliessen»), matched by uuid, else by code. Nothing is generated again.
 */
export function BackupImages({ onDone, onClose }: { onDone: () => void; onClose: () => void }) {
  const [list, setList] = useState<Candidate[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<string | null>(null);

  async function read(file: File) {
    setError(null);
    setResult(null);
    try {
      const backup = JSON.parse(await file.text()) as {
        app?: string;
        shiftTypes?: { uuid?: string; code?: string; imageBase64?: string | null }[];
      };
      if (!Array.isArray(backup.shiftTypes)) throw new Error("Das ist kein Backup der Schichtplaner-App.");
      const { types } = await api.syncTypes();
      const found: Candidate[] = [];
      for (const t of types) {
        const e =
          backup.shiftTypes.find((b) => b.uuid && b.uuid.toUpperCase() === t.uuid.toUpperCase() && b.imageBase64) ??
          backup.shiftTypes.find((b) => b.code && b.code.trim().toLowerCase() === t.code.trim().toLowerCase() && b.imageBase64);
        if (e?.imageBase64) found.push({ uuid: t.uuid, code: t.code, name: t.name, src: `data:image/jpeg;base64,${e.imageBase64}`, take: true });
      }
      if (!found.length) throw new Error("Im Backup sind keine Bilder zu diesen Schichtarten. Beim Backup «Schichtbilder einschliessen» wählen.");
      setList(found);
    } catch (e) {
      setList(null);
      setError(e instanceof Error ? e.message : "Die Datei ist nicht lesbar.");
    }
  }

  async function apply() {
    if (!list) return;
    setBusy(true);
    setError(null);
    let ok = 0;
    const failed: string[] = [];
    for (const c of list.filter((c) => c.take)) {
      try {
        await api.putTypeImage(c.uuid, await toPng(c.src));
        ok++;
      } catch (e) {
        failed.push(`${c.code}: ${e instanceof Error ? e.message : "Fehler"}`);
      }
    }
    setBusy(false);
    setResult(`${ok} Bild${ok === 1 ? "" : "er"} übernommen.`);
    if (failed.length) setError(failed.join(" · "));
    onDone();
  }

  return (
    <div className="fixed inset-0 z-40 grid place-items-center bg-black/30 p-4">
      <div className="max-h-[90dvh] w-full max-w-3xl overflow-auto sheet rounded-3xl p-5">
        <div className="mb-3 flex items-start justify-between gap-3">
          <h2 className="text-[1.15rem] font-semibold">Bilder aus Backup übernehmen</h2>
          <button type="button" className="grid size-11 place-items-center rounded-full hover:bg-canvas" onClick={onClose} aria-label="Schliessen">
            <X className="size-4" />
          </button>
        </div>
        <p className="text-[0.875rem] leading-snug text-muted">
          In der Schichtplaner-App unter Mehr → Daten «Backup teilen» mit «Schichtbilder einschliessen» wählen und die Datei hier öffnen.
          Die Bilder werden über die Schichtart (sonst den Code) zugeordnet und ersetzen das Bild auf dem Server. Neu erzeugt wird nichts.
        </p>
        <label className="mt-3 flex h-11 w-fit cursor-pointer items-center gap-2 rounded-full btn-secondary px-4">
          <ImageUp className="size-4" /> Backup-Datei wählen
          <input type="file" accept=".json,application/json" className="hidden" onChange={(e) => e.target.files?.[0] && read(e.target.files[0])} />
        </label>
        {list ? (
          <>
            <p className="mt-4 text-[0.8125rem] text-muted">Abwählen, was bleiben soll, wie es ist (z. B. ein neu erzeugtes Bild).</p>
            <div className="mt-2 grid grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4">
              {list.map((c, i) => (
                <label key={c.uuid} className={`surface cursor-pointer overflow-hidden rounded-2xl ring-2 ${c.take ? "ring-navy" : "ring-transparent opacity-60"}`}>
                  <img src={c.src} alt={c.code} className="aspect-square w-full object-cover" />
                  <span className="flex items-center gap-2 p-2 text-[0.875rem]">
                    <input type="checkbox" checked={c.take} onChange={(e) => setList(list.map((x, j) => (j === i ? { ...x, take: e.target.checked } : x)))} />
                    <b>{c.code}</b> <span className="truncate text-muted">{c.name}</span>
                  </span>
                </label>
              ))}
            </div>
          </>
        ) : null}
        {result ? <p className="mt-3 text-[0.875rem]" role="status">{result}</p> : null}
        {error ? <p className="mt-3 text-[0.875rem] text-red-600 dark:text-red-400">{error}</p> : null}
        <div className="mt-5 flex justify-end gap-2">
          <button type="button" className="h-11 rounded-full px-4" onClick={onClose}>{result ? "Schliessen" : "Abbrechen"}</button>
          {list && !result ? (
            <button type="button" className="h-11 rounded-full btn-primary px-5 disabled:opacity-50" disabled={busy || !list.some((c) => c.take)} onClick={apply}>
              {busy ? "Wird übernommen …" : `${list.filter((c) => c.take).length} Bilder übernehmen`}
            </button>
          ) : null}
        </div>
      </div>
    </div>
  );
}
