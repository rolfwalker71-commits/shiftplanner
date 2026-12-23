import { useEffect, useState } from "react";

type Health = { version?: string; commit?: string };

const built = new Intl.DateTimeFormat("de-CH", {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
}).format(new Date(__APP_BUILT__));

export const versionLabel = [`Version ${__APP_VERSION__}`, __APP_COMMIT__, built].filter(Boolean).join(" · ");

/** Fetches the newest service worker before reloading, so the reload really shows the new build. */
async function reload() {
  try {
    const registration = await navigator.serviceWorker?.getRegistration();
    await registration?.update();
  } finally {
    window.location.reload();
  }
}

export function VersionInfo({ className = "" }: { className?: string }) {
  const [outdated, setOutdated] = useState(false);

  // The server comes from the same image; a difference means the browser still runs an older page.
  useEffect(() => {
    fetch("/api/health", { cache: "no-store" })
      .then((res) => res.json() as Promise<Health>)
      .then((server) => {
        if (!server.version) return;
        setOutdated(server.version !== __APP_VERSION__ || (server.commit ?? "") !== __APP_COMMIT__);
      })
      .catch(() => undefined);
  }, []);

  return (
    <div className={`text-center text-[0.75rem] leading-snug text-muted ${className}`}>
      <p>{versionLabel}</p>
      {outdated ? (
        <button type="button" className="mt-1 min-h-11 font-semibold text-primary underline" onClick={() => void reload()}>
          Neue Version verfügbar, neu laden
        </button>
      ) : null}
    </div>
  );
}
