# Horologium

**Wecker, Weltzeit, Timer, Stoppuhr und Schlaf – für Android-Handy und Wear-OS-Uhr, synchron in beide Richtungen.**

Entwickelt von **Lutor** · © 2026 Lutor

![Übersicht](docs/uebersicht-bereiche.png)

📖 **[Ausführliche Anleitung mit Bildern, Installation und allen ADB-Befehlen](docs/Anleitung.md)**

## Funktionen

**Wecker**
- Wecker mit Name, Wochentagen, Schlummern, Weckton (Systemton, anderer Systemton oder eigene Audiodatei), Lautstärke
- *Ansteigend*: Ton (und auf der Watch auch die Vibration) startet leise und wird stärker
- Vibration sanft / mittel / stark – auf der Watch standardmäßig **Klingeln + starke Vibration**
- Eigener Weckton für die Watch: Töne der Uhr auswählen, auf der Uhr probehören oder eigene Datei vom Handy übertragen
- Aufklappbare Wecker-Kacheln mit **Bearbeiten** und **Löschen**

**Synchronisierung Handy ⇄ Watch**
- Läuft automatisch im Hintergrund (Wear Data Layer) – neuere Änderung gewinnt
- Wecker auf der Watch stellen → erscheint sofort auf dem Handy und umgekehrt
- Hinweise nur, wenn etwas schiefgeht: direkt nach dem Speichern, als Kachel „Jetzt synchronisieren?“ oder als Benachrichtigung
- Ausschalten/Schlummern auf einem Gerät stoppt auch das andere

**Weltzeit**
- Weltkarte (⅓ des Bildschirms) zum Verschieben und Zoomen, mit Tag-/Nacht-Grenze und Uhrzeiten der Städte
- Schalter **OSM**: eingebaute Offline-Karte (Natural Earth) oder OpenStreetMap (OpenFreeMap) – ohne Internet automatisch Offline-Karte
- Stadt auf der Karte antippen → „+ Zur Liste“; Liste scrollbar, per Griff sortierbar, zur Seite wischen = löschen

**Timer & Stoppuhr** auf Handy und Watch

**Schlaf**
- Schlafziel einstellen → „Heute ins Bett um …“ (aus dem nächsten Wecker berechnet)
- Erinnerung vor dem Schlafengehen
- **„Ins Bett“** als Kachel und als Komplikation auf der Watch: merkt die Uhrzeit, schaltet *Nicht stören* auf Watch und Handy ein
- Morgens nach dem Wecker: „Im Bett verbracht“ im Vergleich zum Schlafziel, *Nicht stören* wieder aus

**Design**
- Material 3 Expressive, Schrift Red Hat Display
- Hell & Dunkel am Handy, **Dynamic Color** (Systemfarbe aus Android), sonst Blau
- Watch immer dunkel, Akzentfarbe vom Zifferblatt
- Angepasst an das Galaxy Z Fold 8 (Außen- und Innendisplay) und jedes andere Format
- **Sprachbefehle**: Gemini/Assistant kann Wecker stellen und Timer starten (Android-Standardbefehle `SET_ALARM`, `SET_TIMER`)

## Installation

> Schritt für Schritt mit Erklärung jedes Befehls: **[docs/Anleitung.md](docs/Anleitung.md)**. Auf der Uhr sind bei selbst installierter App drei Freigaben per ADB nötig (Abschnitt 6–7).

### Handy
1. `Horologium-Handy.apk` aufs Handy laden und öffnen.
2. „Installation aus unbekannten Quellen“ für die App (z. B. *Eigene Dateien* oder *Chrome*) erlauben.
3. Horologium öffnen, Benachrichtigungen erlauben. In den Einstellungen (Zahnrad) bei Bedarf *Wecker im Vollbild* und *Nicht stören* freigeben.

### Watch (Pixel Watch / Wear OS)
Wear OS installiert keine APK-Dateien direkt – das geht über `adb`:
1. Auf der Uhr: *Einstellungen → System → Info → Versionen* → 7× auf **Build-Nummer** tippen (Entwickleroptionen).
2. *Einstellungen → Entwickleroptionen* → **ADB-Debugging** und **Debugging über WLAN** einschalten. Uhr und Computer im selben WLAN.
3. *Debugging über WLAN* antippen → **Neues Gerät koppeln** → Code und IP:Port erscheinen.
4. Am Computer (Android Platform-Tools):
   ```
   adb pair IP:PORT          # Kopplungscode eingeben
   adb connect IP:PORT       # IP:Port aus „Debugging über WLAN“
   adb install Horologium-Watch.apk
   ```
5. Auf der Uhr Horologium öffnen. Kachel: vom Zifferblatt seitlich wischen → *Kachel hinzufügen* → „Ins Bett“. Komplikation: Zifferblatt lange drücken → *Anpassen* → Feld → „Horologium: Ins Bett“.

### Updates
Neue Versionen einfach über die alte installieren – Wecker und Einstellungen bleiben erhalten (gleicher Paketname `com.lutor.horologium`, gleicher Signierschlüssel, steigende Versionsnummer). Zusätzlich sichert Android die Daten im Google-Backup.

### Andere Wecker-Apps
Damit Sprachbefehle bei Horologium landen, kannst du in Horologium → Einstellungen → *Andere Wecker-Apps* z. B. die Samsung Uhr öffnen und deaktivieren. Lässt sich eine vorinstallierte App nicht deaktivieren:
```
adb shell pm disable-user --user 0 com.sec.android.app.clockpackage
```
(Rückgängig: `adb shell pm enable com.sec.android.app.clockpackage`). Vorher die Wecker übertragen!

## Bauen

Voraussetzungen: JDK 17+, Android SDK (Plattform 36).

```
./gradlew :mobile:assembleRelease :wear:assembleRelease
```

Signierung: `keystore.properties` im Projektordner (wird **nicht** eingecheckt):
```
storeFile=/pfad/zu/horologium-release.jks
storePassword=…
keyAlias=horologium
keyPassword=…
```

### Automatischer Build (GitHub Actions)
Unter *Settings → Secrets and variables → Actions* anlegen:
`SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS` (= `horologium`), `SIGNING_KEY_PASSWORD`.
Danach baut jeder Push beide APKs (*Actions → Artefakte*). Ein Tag wie `v1.0` erzeugt ein Release mit den APKs.

## Projektaufbau

| Modul | Inhalt |
|---|---|
| `shared` | Datenmodell, Speicher, Weckerauslösung (Ton, Vibration, ansteigend), Timer/Stoppuhr, Synchronisierung, Schlaf/Nicht stören |
| `mobile` | Handy-App (Jetpack Compose, Material 3, MapLibre für OSM) – min. Android 8.0 |
| `wear` | Watch-App (Compose for Wear OS, Kachel, Komplikation) – min. Wear OS 3 |

## Quellen & Lizenzen
- Kartendaten: © [OpenStreetMap](https://www.openstreetmap.org/copyright)-Mitwirkende (über [OpenFreeMap](https://openfreemap.org)), [Natural Earth](https://www.naturalearthdata.com) (gemeinfrei)
- Schrift: [Red Hat Display](https://github.com/sharanda/manrope) – SIL Open Font License 1.1 (`licenses/Red Hat Display-OFL.txt`)
- Kartenbibliothek: [MapLibre Native](https://maplibre.org) – BSD-2-Clause

© 2026 Lutor. Alle Rechte vorbehalten.
