# MediTracker (Android)

MediTracker als echte Android-App. Die ganze App steckt in `docs/index.html`
und laeuft komplett offline auf dem Handy.

## APK holen

1. Oben auf **Actions** klicken.
2. Den obersten Lauf **APK bauen** oeffnen (gruener Haken = fertig).
3. Ganz unten unter **Artifacts** auf `MediTracker-APK` klicken. Es laedt ein
   ZIP herunter; darin liegt `app-debug.apk`.
4. Die APK aufs Handy bringen und antippen. Android fragt einmal, ob
   Installationen aus dieser Quelle erlaubt sind — erlauben, dann installieren.

## App aktualisieren

`docs/index.html` ersetzen und committen. GitHub baut dann automatisch eine
neue APK. Damit die Installation die alte ueberschreibt, in `app/build.gradle`
`versionCode` um 1 erhoehen.

Deine eingetragenen Daten bleiben beim Update erhalten.

## Aufbau

- `docs/` — die App selbst, plus Manifest, Service Worker und Icons.
  Dieser Ordner kann zusaetzlich als GitHub Pages veroeffentlicht werden
  (Settings → Pages → Branch `main`, Ordner `/docs`). Dafuer muss das
  Repository oeffentlich sein.
- `app/` — die Android-Huelle: ein Vollbild-WebView, das `docs/index.html`
  aus dem App-Paket laedt. Nichts davon muss man anfassen.
- `.github/workflows/build.yml` — baut bei jedem Commit die APK und prueft,
  dass die App wirklich darin steckt.
