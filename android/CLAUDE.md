# CLAUDE.md

Diese Datei gibt Claude Code (claude.ai/code) Hinweise für die Arbeit mit dem Code in diesem Ordner.

androidShiftplanner ist die native Android-App (Kotlin, Jetpack Compose, minSdk 28, compileSdk 37.1,
targetSdk 36) zum Web-Backend in `../backend` (self-hosted, Fastify + Prisma/SQLite). Sie ist der
Android-Gegenpart zur PWA in `../frontend` und folgt denselben Konventionen wie
`rolfwalker71-commits/AndroidHockey`. Kein README.

## Befehle

Gradle-Projekt ohne Android Studio (Kommandozeile reicht). Java 21 (Temurin), Android-SDK unter
`~/Library/Android/sdk` (`local.properties`).

```bash
# Signierte Release-APK nach ../androidShiftplanner-<Version>-<Build>.apk
sh scripts/build-apk.sh 2026120102

# Debug gegen ein lokales Backend (Emulator erreicht den Mac unter 10.0.2.2)
./gradlew assembleDebug -PapiBase=http://10.0.2.2:3001 [-Pminify]
```

- Lokales Backend zum Testen: im Wurzelverzeichnis `npm run dev` (API auf 3001, Web auf 5173).
- Keine Tests, kein Lint.

## Architektur

Paket `ch.rolfwalker.arbeitsplan`, eine App ohne weitere Module.

- `core/`
  - `Models.kt` spiegelt das Backend-JSON (`../frontend/src/types.ts`, `../backend/prisma/schema.prisma`).
    Unbekannte Werte bleiben `null`, nie erfinden. API-Änderungen im Backend hier nachziehen.
  - `Api.kt`: OkHttp. Auth über das Cookie `schichtklar_session`, gespeichert in `Prefs.sessionCookie`
    (aus `Set-Cookie` übernommen), damit App, Widgets und Worker dasselbe Token nutzen. Anders als
    beim Hockey-Backend liefert dieses JSON **ohne** `{data: …}`-Hülle. Die Server-Adresse ist
    konfigurierbar (self-hosted) und steht in `Prefs.serverUrl`. `DiskCache` = Last-known-good-Antworten
    (Offline-Ersatz), `Art` = Schichtbilder als Bitmaps für Widgets und Benachrichtigungen.
  - `Resource.kt`: Compose-Zustand pro Endpunkt mit Cache-Fallback, `OnResume` lädt beim Sichtbarwerden.
  - `Session.kt`: `AppState` (Anmeldung per Google/CalDAV/Demo, Theme, Deep Link) und `Repo`
    (schreibende Aufrufe: Schichten legen, verschieben, löschen; Schichtarten; Kalenderwahl).
  - `Prefs.kt`: SharedPreferences. `Format.kt`: Port von `../frontend/src/lib/dates.ts`
    (Europe/Zurich, de-CH, `dd.mm.yyyy`, Netto-Stunden inkl. Nachtdienst über Mitternacht).
- `ui/`: `Navigation.kt` (5 Tabs wie die PWA: Tag, Woche, Monat, Einteilen, Konto), `Theme.kt`
  (Material 3 mit Material You ab Android 12, feste Palette darunter), `Components.kt`, `screens/`.
- `notify/`: Es gibt keinen Server-Push für Android (das Backend sendet nur Web Push). Die App
  erinnert selbst: `Reminders` hält den Plan der nächsten Wochen in `Prefs.cachedPlan` und stellt
  **einen** exakten Wecker für die nächste fällige Erinnerung; `AlarmReceiver` meldet sie und stellt
  den nächsten. `PlanSyncWorker` (WorkManager, 6 h) ist das Sicherheitsnetz, `BootReceiver` plant
  nach Neustart/Update neu.
- `widget/`: Glance-Widgets, je ein Receiver pro Widget (Heute 2×2, Woche 4×2). Daten aus dem
  gecachten Plan, damit sie auch ohne Netz etwas zeigen. Tippen öffnet `arbeitsplan://tag/<iso>`.

## Plan teilen

Bewusst kein eigener Mechanismus: der Server legt jede Schicht im gewählten Google- oder
CalDAV-Kalender ab. Wer diesen Kalender freigibt, teilt den ganzen Plan — immer aktuell und ohne
zweite App. Die Hilfe in der App sagt das so.

## Konventionen

- Version: `versionName` 1.0, `versionCode` im Datumsformat `yyyymmddNN`.
- Signierung: `keystore.properties` und der Schlüssel liegen lokal im Projekt und sind in `.gitignore`.
  Den Schlüssel sichern: Ohne ihn lassen sich installierte Apps nicht mehr aktualisieren.
- UI-Sprache Deutsch (Schweizer Schreibweise, kein «ß»), Datum `dd.mm.yyyy`, Zeit `hh:mm`.
  Code-Kommentare und Commit-Messages Englisch.
