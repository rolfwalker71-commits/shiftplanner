import { readFileSync } from "node:fs";

/** Version of the running build, compared by the web app with its own. */
function readVersion() {
  try {
    const pkg = JSON.parse(readFileSync(new URL("../../../package.json", import.meta.url), "utf8"));
    return String(pkg.version);
  } catch {
    return "";
  }
}

export const version = readVersion();
export const commit = (process.env.APP_COMMIT ?? "").slice(0, 7);
