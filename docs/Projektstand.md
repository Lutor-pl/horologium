# Horologium – Projektstand

*Entwickelt von Lutor · Stand: 30. November 2026*

Dieses Dokument fasst alle Entscheidungen, Funktionen und offenen Punkte aus der Entwicklung zusammen, damit nichts verloren geht.

## Idee

Eigene Wecker-App für das **Samsung Galaxy Z Fold 8** und die **Google Pixel Watch 4**, weil die Google-Uhr ihre Wecker nicht mit Samsung-Handys synchronisiert. Die Idee, eine Brücke zur Google-Uhr zu bauen, wurde verworfen. Stattdessen gibt es zwei eigene Apps, die sich **in beide Richtungen automatisch synchronisieren**.

Der Name **Horologium** kommt aus dem Lateinischen (Uhr).

## Design

- **Handy:** heller und dunkler Modus, folgt dem System. **Watch:** immer dunkel.
- **Standardfarbe Blau:** hell #293D7A, dunkel #8BA4EE. Optional übernimmt die App die Android-Systemfarbe (Dynamic Color).
- **Signalfarben** bleiben fest: Gelb für Warnungen, Grün für Erfolg.
- **Schrift:** Manrope (SIL Open Font License).
- **Navigationsleiste** mit 5 Tabs: Wecker, Weltzeit, Timer, Stoppuhr, Schlaf. Auf dem aufgeklappten Fold wird daraus eine Seitenleiste.
- **App-Icon:** offener Ring, Zeiger auf 6:15, Minutenzeiger orange.

## Funktionen

### Wecker
- Name, Wochentage, Schlummerzeit.
- Klingelton für das Handy: Systemton, ein anderer Systemton oder eine eigene Datei.
- Ansteigende Lautstärke, Lautstärke, Vibration (Sanft / Mittel / Stark).
- Für die Watch pro Wecker: klingeln an/aus, eigener Watch-Ton (Probehören auf der Watch, eigene Datei wird übertragen), ansteigend, Vibration. Standard ist Klingeln plus starke Vibration.
- Aufklappbare Wecker-Karten mit Bearbeiten und Löschen.

### Synchronisierung
- Läuft automatisch über den Wear Data Layer. Bei einem Konflikt gewinnt die jeweils neueste Änderung pro Wecker.
- Hinweise erscheinen nur bei Fehlern, auf Handy und Watch gleich:
  - sofortiger Hinweis nach dem Speichern,
  - Banner bzw. Kachel „Jetzt synchronisieren?“,
  - Benachrichtigung, wenn es später fehlschlägt.

### Weltzeit
- Karte mit Tag-/Nacht-Schatten, verschiebbar und zoombar, nimmt 1/3 des Bildschirms ein.
- Umschalter neben dem Titel: eingebaute Offline-Karte (Natural Earth) oder OpenStreetMap (MapLibre + OpenFreeMap).
- Stadt auf der Karte antippen, um sie hinzuzufügen.
- Städteliste: scrollbar, sortierbar per Griff, Löschen durch Wischen.

### Timer und Stoppuhr
- Auf Handy und Watch, mit Runden bei der Stoppuhr.

### Schlaf
- Schlafziel einstellbar.
- „Heute ins Bett um …“ wird aus dem nächsten Wecker berechnet, dazu eine Erinnerung.
- „Ins Bett“ gibt es als Watch-Kachel und als Komplikation. Es schaltet „Nicht stören“ auf Watch und Handy ein. Den Samsung-Modus „Schlafen“ können Apps nicht auslösen.
- Morgens nach dem Wecker zeigt die App die Zeit im Bett. Die Schlafdauer aus Gesundheitsdaten wurde verworfen.

### Sonstiges
- **Sprachen:** Deutsch, Englisch, Polnisch, Französisch, Spanisch, Italienisch, Türkisch. Die App folgt der Gerätesprache, sonst gilt Englisch. 12/24-Stunden-Format wie im System.
- **Sprachbefehle:** Gemini/Google Assistant über AlarmClock-Intents. Damit sie bei Horologium landen, andere Uhr-Apps deaktivieren (Verknüpfung in den Einstellungen).
- **Kompatibilität:** Handy ab Android 8 (API 26), Watch ab Wear OS 3 (API 30).

## Technik

- Kotlin, Jetpack Compose (Material 3), Compose for Wear OS.
- Module:
  - `shared`: Datenmodell, Speicher, Planer, Klingeln, Sync, Schlaf, Übersetzungen,
  - `mobile`: Handy-App,
  - `wear`: Watch-App.
- Paketname auf beiden Geräten: `com.lutor.horologium`. Gleicher Signaturschlüssel, das ist Voraussetzung für Sync und Updates.
- versionCode: Minuten seit 1.1.2026 × 10, plus 0 (Handy) bzw. 1 (Watch).
- Release-Build mit R8 und Ressourcen-Verkleinerung, Baseline-Profile, nur unterstützte Sprachen im Paket.
- Übersetzungen in `shared/src/main/res/raw/i18n.json`. Der Schlüssel ist der deutsche Text.

## Signatur – wichtig

- Schlüssel: DN `CN=Horologium, O=Lutor, C=DE`.
- **Schlüssel und Passwörter nie ins Repository!** `keystore.properties` und `*.jks` stehen in `.gitignore`. Für GitHub Actions gehören sie nur in die Secrets `SIGNING_KEYSTORE_B64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS` und `SIGNING_KEY_PASSWORD`.
- Den Keystore gut sichern. Ohne ihn lassen sich keine Updates über die bestehende Installation einspielen.

## Stand am 30.11.2026

- ✅ Beide Apps gebaut, signiert und per ADB (WLAN-Debugging) auf **Fold 8** und **Pixel Watch 4** installiert.
- ✅ Code auf GitHub: `Lutor-pl/horologium`, Branch `main`.
- ✅ Dateien auf dem Mac in `~/Downloads/Horologium`: APKs, AABs, `Installieren.command`, `Play-Console-Anleitung.md`.
- ⏳ **Google Play:** Das Entwicklerkonto „Lutor“ (post.lutor@gmail.com) braucht erst die Identitätsbestätigung und danach die Bestätigung der Telefonnummer. Dann folgt der interne Test (Handy-Track + Wear-OS-Track). Anleitung: `docs/Play-Console-Anleitung.md`.
- ⏳ **GitHub-Release** `1.0.0-test1` (Vorabversion) mit den vier Dateien von Hand anlegen.
- ⏳ **Test auf echten Geräten:** Klingeln, Sync, „Ins Bett“, Kachel/Komplikation, Sprachbefehle.

## Installation per ADB (Kurzfassung)

1. Auf dem Handy: Entwickleroptionen → WLAN-Debugging → „Gerät mit Kopplungscode koppeln“. Samsungs „Automatische Sperre“ muss dafür aus sein.
2. Auf der Watch: Entwickleroptionen → ADB-Debugging + Debugging über WLAN → „Neues Gerät koppeln“.
3. Am Mac eingeben:
   ```
   adb pair IP:KOPPELPORT CODE
   adb connect IP:PORT
   adb -s IP:PORT install -r Horologium-Handy.apk   # bzw. Horologium-Watch.apk
   ```
   Oder einfach `Installieren.command` doppelklicken.
4. `install -r` behält alle Einstellungen. Die Play-Version hat später eine andere Signatur, deshalb die alte Version vorher einmal deinstallieren.

## Neu bauen

```
./gradlew :mobile:assembleRelease :wear:assembleRelease :mobile:bundleRelease :wear:bundleRelease
```
Die Ergebnisse liegen in `mobile/build/outputs/…` und `wear/build/outputs/…`.
