# Horologium im Play Store – interner Test

So landen Handy- und Watch-App zusammen in deinem Entwicklerkonto. Danach installierst du die Handy-App aus dem Play Store und die Watch-App mit einem Tipp direkt auf der Uhr.

**Dateien in diesem Ordner**

| Datei | Wofür |
|---|---|
| `Horologium-Handy.aab` | Play Console – Handy |
| `Horologium-Watch.aab` | Play Console – Wear OS |
| `Horologium-Handy.apk` | direkt aufs Handy (ohne Play Store) |
| `Horologium-Watch.apk` | direkt auf die Uhr per `adb` |

Die AAB-Dateien sind mit deinem Horologium-Schlüssel signiert. In der Play Console ist das dein **Upload-Schlüssel**.

---

## 1. App anlegen

1. [play.google.com/console](https://play.google.com/console) öffnen und mit deinem Entwicklerkonto anmelden.
2. **Alle Apps → App erstellen**.
3. Ausfüllen:
   - App-Name: **Horologium**
   - Standardsprache: **Deutsch – de-DE**
   - App oder Spiel: **App**
   - Kostenlos oder kostenpflichtig: **Kostenlos**
4. Erklärungen bestätigen → **App erstellen**.

## 2. Handy-Version hochladen (interner Test)

1. Links: **Testen und veröffentlichen → Testen → Interner Test**.
2. Reiter **Tester** → **E-Mail-Liste erstellen** → deine Google-Adresse eintragen (die auf Fold und Uhr angemeldet ist) → speichern und Liste anhaken.
3. Reiter **Releases** → **Neuen Release erstellen**.
4. Bei **App-Signatur** die Standardoption **„Von Google verwaltete Schlüssel verwenden“** bestätigen (Play App Signing).
5. **Horologium-Handy.aab** hochladen.
6. Release-Name z. B. „1.0“, Versionshinweise z. B. „Erste Testversion“.
7. **Weiter → Speichern und veröffentlichen**.

## 3. Wear-OS-Version hinzufügen

1. Links: **Testen und veröffentlichen → Einstellungen → Formfaktoren** (manchmal unter *Erweiterte Einstellungen → Formfaktoren*).
2. **Formfaktor hinzufügen → Wear OS**.
3. Den Nutzungsbedingungen für Wear OS zustimmen und **Wear OS-Screenshots** hochladen (mind. 1, quadratisch 384 × 384). Fürs Erste reichen die Watch-Bilder aus dem Ordner `docs` im Repository.
4. Zurück zu **Interner Test**. Oben bei den Tracks gibt es jetzt **„Wear OS · Interner Test“** → **Neuen Release erstellen**.
5. **Horologium-Watch.aab** hochladen → **Speichern und veröffentlichen**.

> Handy (Versionscode endet auf 0) und Watch (endet auf 1) haben absichtlich unterschiedliche Versionscodes – Play verlangt das.

## 4. Pflichtangaben (einmalig)

Unter **Dashboard → App einrichten** sind ein paar Angaben nötig, bevor Tester die App sehen. Für Horologium:

- **Datenschutzerklärung:** eine einfache Seite reicht (z. B. GitHub Pages). Inhalt: Horologium speichert Wecker nur auf deinen Geräten und synchronisiert sie über die Wear-OS-Verbindung; keine Weitergabe an Dritte; Kartenkacheln von OpenFreeMap werden nur bei eingeschaltetem OSM-Schalter geladen.
- **App-Zugriff:** „Alle Funktionen sind ohne Anmeldung verfügbar“.
- **Werbung:** Nein.
- **Altersfreigabe:** Fragebogen ausfüllen (Kategorie *Hilfsprogramme*, alles „Nein“).
- **Zielgruppe:** 18+ bzw. 13+.
- **Datensicherheit:** Keine Daten erhoben oder geteilt.
- **Berechtigungen, die Google nachfragt:**
  - *Genaue Wecker (USE_EXACT_ALARM)* → Zweck: **Wecker-App**
  - *Vollbild-Benachrichtigung (USE_FULL_SCREEN_INTENT)* → Zweck: **Wecker klingelt im Vollbild**
  - *Vordergrunddienst Medienwiedergabe* → Zweck: **Weckton abspielen, während der Wecker klingelt** (kurzes Video oder Beschreibung genügt)

## 5. Installieren

1. Bei **Interner Test → Tester** ganz unten den **Link „Über das Web teilnehmen“** kopieren.
2. Link **auf dem Fold** öffnen → **Tester werden** → **Bei Google Play herunterladen** → installieren.
3. **Auf der Uhr:** Play Store öffnen → nach unten zu **„Apps auf deinem Smartphone“** → **Horologium → Installieren**.
4. Fertig – Updates kommen ab jetzt automatisch.

## Wichtig

- Die bisher **per APK installierten Versionen vorher deinstallieren** (Handy und Uhr). Google signiert die Play-Version mit einem eigenen Schlüssel, daher kann sie die selbst installierte nicht überschreiben. Wecker sichert Android im Google-Backup; zur Sicherheit vorher kurz notieren.
- Neue Versionen: im GitHub-Repository ein Tag `v1.1` setzen → GitHub baut beide AABs → in der Play Console in beiden Tracks hochladen.

© 2026 Lutor
