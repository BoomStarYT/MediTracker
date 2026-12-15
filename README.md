# MediTracker (Android)

MediTracker als echte Android-App. Die ganze App steckt in
`app/src/main/assets/index.html` und laeuft komplett offline auf dem Handy.

## APK holen

1. Oben auf **Actions** klicken.
2. Den obersten Lauf **APK bauen** oeffnen (gruener Haken = fertig).
3. Ganz unten unter **Artifacts** auf `MediTracker-APK` klicken. Es laedt ein
   ZIP herunter; darin liegt `app-debug.apk`.
4. Das ZIP auf dem Handy entpacken und die APK antippen. Android fragt einmal,
   ob Installationen aus dieser Quelle erlaubt sind — erlauben, dann installieren.

## App aktualisieren

`app/src/main/assets/index.html` ersetzen und committen. GitHub baut dann
automatisch eine neue APK. Damit die Installation die alte ueberschreibt,
in `app/build.gradle` `versionCode` um 1 erhoehen.

Deine eingetragenen Daten bleiben beim Update erhalten.
