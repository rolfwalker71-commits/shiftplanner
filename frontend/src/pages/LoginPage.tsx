import { useState } from "react";
import { Eye, EyeOff, Lock, Mail } from "lucide-react";
import type { Status } from "../types";
import { api } from "../api";
import { useChrome } from "../hooks/useChrome";
import { panelClass } from "../lib/platform";
import { VersionInfo } from "../components/VersionInfo";

function serverHost(url: string | null) {
  if (!url) return null;
  try {
    return new URL(url).host;
  } catch {
    return url;
  }
}

export function LoginPage({
  status,
  onLogin,
}: {
  status: Status;
  onLogin: () => void;
}) {
  const chrome = useChrome();
  const round = chrome === "desktop" ? "rounded-md" : "rounded-full";
  const field = chrome === "desktop" ? "rounded-md" : "rounded-xl";
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [caldavError, setCaldavError] = useState<string | null>(null);
  const host = serverHost(status.caldavServerUrl);

  const input = `h-12 w-full ${field} bg-canvas pl-11 pr-3 text-[0.9375rem] ring-1 ring-line outline-none focus:ring-2 focus:ring-primary`;
  const icon = "pointer-events-none absolute left-3.5 top-1/2 size-[1.15rem] -translate-y-1/2 text-muted";

  return (
    <div className="grid min-h-dvh place-items-center px-4 py-8">
      <main className="w-full max-w-sm">
        <div className="flex flex-col items-center text-center">
          <img
            src="/logo-192.png"
            alt=""
            className="size-24 rounded-[1.6rem] shadow-[0_12px_32px_rgb(41_110_190_/_0.35)]"
          />
          <h1 className="mt-5 text-[1.875rem] font-bold leading-snug tracking-tight">Arbeitsplan</h1>
          <p className="mt-1 text-[0.9375rem] leading-snug text-muted">Deine Schichten, auf jedem Gerät.</p>
        </div>

        <div className={`mt-6 p-6 ${panelClass(chrome)}`}>
          {caldavError ? (
            <p className="mb-4 rounded-xl bg-canvas px-3 py-2 text-[0.875rem] leading-snug text-ink ring-1 ring-line" role="alert">
              {caldavError}
            </p>
          ) : null}
          <div className="flex flex-col gap-4">
            {status.caldavLoginConfigured ? (
              <form
                className="flex flex-col gap-4"
                onSubmit={async (e) => {
                  e.preventDefault();
                  setBusy(true);
                  setCaldavError(null);
                  try {
                    await api.caldavLogin(username.trim(), password);
                    onLogin();
                  } catch (err) {
                    setCaldavError(err instanceof Error ? err.message : "Anmeldung fehlgeschlagen");
                  } finally {
                    setBusy(false);
                  }
                }}
              >
                <label className="text-[0.8125rem] font-medium">
                  E-Mail-Adresse
                  <span className="relative mt-1 block">
                    <Mail className={icon} aria-hidden />
                    <input
                      className={input}
                      type="text"
                      autoComplete="username"
                      autoCapitalize="none"
                      spellCheck={false}
                      value={username}
                      onChange={(e) => setUsername(e.target.value)}
                      placeholder="name@beispiel.ch"
                      required
                    />
                  </span>
                </label>
                <label className="text-[0.8125rem] font-medium">
                  Passwort deines E-Mail-Postfachs
                  <span className="relative mt-1 block">
                    <Lock className={icon} aria-hidden />
                    <input
                      className={`${input} !pr-12`}
                      type={showPassword ? "text" : "password"}
                      autoComplete="current-password"
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      required
                    />
                    <button
                      type="button"
                      className="absolute right-1 top-1/2 grid size-10 -translate-y-1/2 place-items-center text-muted"
                      onClick={() => setShowPassword((v) => !v)}
                      aria-label={showPassword ? "Passwort verbergen" : "Passwort anzeigen"}
                    >
                      {showPassword ? <EyeOff className="size-[1.15rem]" /> : <Eye className="size-[1.15rem]" />}
                    </button>
                  </span>
                </label>
                <button
                  type="submit"
                  className={`btn-primary flex h-12 items-center justify-center ${round} disabled:opacity-50`}
                  disabled={busy || !username.trim() || !password}
                >
                  {busy ? "Prüft …" : "Anmelden"}
                </button>
                <p className="text-center text-[0.75rem] leading-snug text-muted">
                  Geprüft wird bei {host}. Dein Plan liegt auf diesem Server und wird zusätzlich in deinen Kalender
                  geschrieben.
                </p>
              </form>
            ) : null}
            {!status.caldavLoginConfigured && !status.demoMode ? (
              <p className="text-[0.875rem] leading-snug text-muted">
                Noch keine Anmeldung eingerichtet (CALDAV_SERVER_URL).
              </p>
            ) : null}
            {status.demoMode ? (
              <button
                type="button"
                className={`flex h-12 items-center justify-center ${round} ${
                  chrome === "android" ? "bg-secondary text-primary" : "btn-secondary"
                }`}
                onClick={async () => {
                  await api.demoLogin();
                  onLogin();
                }}
              >
                Lokal starten
              </button>
            ) : null}
          </div>
        </div>

        <VersionInfo className="mt-5" />
      </main>
    </div>
  );
}
