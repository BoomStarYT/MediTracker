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

Ab Version 1.2 aktualisiert sich die App selbst: Sie schaut hoechstens alle
sechs Stunden nach, ob `docs/index.html` im Repository neuer ist, holt die
Datei im Hintergrund und benutzt sie ab dem naechsten Start. Eine neue APK
braucht es dafuer nicht. In den Einstellungen unter **Daten → App-Updates**
laesst sich das abschalten oder von Hand ausloesen.

Dafuer muss das Repository oeffentlich sein; die App holt die Datei ohne
Anmeldung von `raw.githubusercontent.com`.

Eine neue APK ist nur noetig, wenn sich die Android-Huelle in `app/` aendert.
Dann `versionCode` in `app/build.gradle` um 1 erhoehen.

Deine eingetragenen Daten bleiben bei jedem Update erhalten.

## Aufbau

- `docs/` — die App selbst, plus Manifest, Service Worker und Icons.
  Dieser Ordner kann zusaetzlich als GitHub Pages veroeffentlicht werden
  (Settings → Pages → Branch `main`, Ordner `/docs`). Dafuer muss das
  Repository oeffentlich sein.
- `app/` — die Android-Huelle: ein Vollbild-WebView, das `docs/index.html`
  aus dem App-Paket laedt. Nichts davon muss man anfassen.
- `.github/workflows/build.yml` — baut bei jedem Commit die APK und prueft,
  dass die App wirklich darin steckt.
