# Horologium – Projektstand

*Entwickelt von Lutor · Stand: 1. Dezember 2026, 16:10 Uhr*

> Der aktuelle Stand steht ganz unten im Abschnitt **„Stand 1. Dezember 2026 – Nachmittag“**. Ältere Abschnitte bleiben als Verlauf stehen.

Dieses Dokument fasst alle Entscheidungen, Funktionen und offenen Punkte aus der Entwicklung zusammen, damit nichts verloren geht.

## Idee

Eigene Wecker-App für das **Samsung Galaxy Z Fold 8** und die **Google Pixel Watch 4**, weil die Google-Uhr ihre Wecker nicht mit Samsung-Handys synchronisiert. Die Idee, eine Brücke zur Google-Uhr zu bauen, wurde verworfen. Stattdessen gibt es zwei eigene Apps, die sich **in beide Richtungen automatisch synchronisieren**.

Der Name **Horologium** kommt aus dem Lateinischen (Uhr).

## Design

- **Handy:** heller und dunkler Modus, folgt dem System. **Watch:** immer dunkel.
- **Standardfarbe Blau:** hell #293D7A, dunkel #8BA4EE. Optional übernimmt die App die Android-Systemfarbe (Dynamic Color).
- **Signalfarben** bleiben fest: Gelb für Warnungen, Grün für Erfolg.
- **Schrift:** Red Hat Display (SIL Open Font License).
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


---

# Nachtrag 1. Dezember 2026

## Design-Änderungen (umgesetzt)
- **Untere Leiste:** keine Beschriftungen, größere Symbole.
- **Wecker-Startseite:**
  - Überschrift „Wecker“ nur, wenn es gar keinen Wecker gibt.
  - Sonst oben orange „Wecker in … Std. … Min.“; sind alle aus: „Kein Wecker aktiv“ (grau).
  - Breite, etwas höhere Kacheln: Name über der Uhrzeit, darunter die Tage als Kreise (Buchstaben mittig).
  - Zur Seite wischen (links/rechts) löscht, mit „Rückgängig“.
  - Lange Namen laufen als Laufschrift.
- **Wecker bearbeiten** (Stil wie Google Uhr):
  - Oben die Uhrzeit, rechts „Bearbeiten“; sobald etwas geändert wird, wird daraus „Speichern“. Kein Löschen-Knopf.
  - Zeilen: Name · Ton (nur Tonname) · Lautstärke (Untermenü mit Regler) · Ansteigend (Schalter) · Vibration (antippen: Sanft/Mittel/Stark) · Schlummern · Watch.
  - Ton-Auswahl: Suche, „Meine Töne“ (+ Hinzufügen), „Töne des Handys“, mit Vorhören; ohne YouTube Music und ohne Systemauswahl.
  - Watch-Untermenü: Klingeln, Ansteigend, Vibration (antippen), „Wie am Handy“ (immer derselbe Ton wie am Handy, wird beim Speichern übertragen), Liste der übertragenen Töne auf der Watch mit Löschen, „Auf der Watch anhören“.
- **Timer:**
  - Schnellwahl 1/5/10/15 Min. als große Kacheln in zwei Reihen, dazu eine Plus-Kachel für eigene Zeiten.
  - Eigene Zeiten werden gespeichert (max. 6); lange drücken entfernt sie.
  - Zeit-Dialog: Std. / Min. / Sek., unten bündig „Abbrechen“ / „Hinzufügen“.
- **Stoppuhr:** „Reset“ statt „Zurücksetzen“.
- **Schlaf:**
  - Nur noch Schlafziel und Erinnerung (15/30/45 Min., über die Breite verteilt).
  - Entfernt: „Ins Bett“ samt Kachel, Komplikation und „Nicht stören“-Steuerung, „Heute ins Bett um“ und die Morgen-Auswertung.
- **Watch-Klingelbildschirm:** Name, Uhrzeit, großer „Aus“-Knopf, kleines „Schlummern“. Die Watch-Wecker lassen sich durch Wischen löschen.
- **Schrift:** weiterhin Red Hat Display. Vorschläge A–E liegen als Bild vor; Empfehlung: Outfit.

## Fehlerbehebungen
- Klingelton-Vorhören repariert, mit Ausweichtönen (Samsung ohne Standard-Weckton) und Hinweis bei Wecker-Lautstärke 0.
- Editor-Zustand bleibt beim Falten bzw. bei der Tonauswahl erhalten.
- Vibration ist als Wecker gekennzeichnet → klingelt auch im Schlafenszeitmodus und bei „Nicht stören“; das Display wird eingeschaltet.
- Zeitumstellung: Termine werden je Tag aus Datum + Uhrzeit berechnet; Sommer-/Winterzeit und Zeitzonenwechsel werden automatisch berücksichtigt.
- Die Watch klingelt selbstständig über ihren eigenen Wecker-Dienst, auch ohne Handy.

## Watch: Klingel-Bildschirm – Diagnose und Lösung
- **Befund per ADB-Protokoll auf der Pixel Watch 4 (Wear OS 6 / API 37):**
  - `POST_NOTIFICATIONS` war nicht erteilt.
  - Hintergrundstart des Bildschirms blockiert (`BAL_BLOCK`), auch über den AlarmManager-Activity-Weg (`realCallerStartMode DENIED`).
  - App-Op `USE_FULL_SCREEN_INTENT` abgelehnt (selbst installierte App).
- **Lösung für selbst installierte Versionen** – einmalig per ADB (macht `Installieren.command` automatisch):
  ```
  adb -s IP:PORT shell pm grant com.lutor.horologium android.permission.POST_NOTIFICATIONS
  adb -s IP:PORT shell appops set com.lutor.horologium USE_FULL_SCREEN_INTENT allow
  adb -s IP:PORT shell appops set com.lutor.horologium SYSTEM_ALERT_WINDOW allow
  ```
  Ergebnis: Der Klingel-Bildschirm erscheint (getestet 1.12.2026).
- **Über Google Play:**
  - Die Vollbild-Erlaubnis gibt es für Wecker-Apps automatisch (Erklärung in der Play Console ausfüllen).
  - Die Benachrichtigungs-Erlaubnis fragt die App selbst ab.
  - Im internen Test prüfen, ob Vollbild allein reicht (ohne Überlagerung).
- Die App zeigt gelbe Hinweis-Knöpfe, falls eine Erlaubnis fehlt.

## Werkzeuge im Ordner `~/Downloads/Horologium`
- `Installieren.command` – installiert Handy (USB oder WLAN) und Watch (WLAN) und setzt die Freigaben.
- `Diagnose-Watch.command` – zeichnet das Protokoll auf der Watch auf.
- Protokoll manuell holen: `adb -s IP:PORT logcat -d -v time > ~/Downloads/Horologium/watch-log.txt`
- Samsung: Für USB/WLAN-Debugging muss „Automatische Sperre“ aus sein (Einstellungen → Sicherheit und Datenschutz).

## Versionen am 1.12.2026
- Handy 4815550, Watch 4815961 (mit Überlagerungs-Berechtigung).


---

# Stand 1. Dezember 2026 – Nachmittag

## Design-Änderungen (umgesetzt, Handy)
- **Kacheln überall gruppiert und gerundet** (wie Android-Benachrichtigungen): erste Kachel oben stark gerundet, letzte unten, dazwischen kleinere Rundung, 4 dp Abstand.
  - Startseite (Wecker): außen 44, innen 18 („Variante A“).
  - Editor, Untermenüs, Einstellungen, Schlaf: außen 28, innen 14.
- **Wecker bearbeiten als Fenster**, das von unten bis knapp unter „Wecker in …“ hochfährt (gilt auch für „+“).
  - Schließen: Griff nach unten ziehen, dunkle Fläche antippen oder Zurück-Geste.
  - Ungespeicherte Änderungen → Rückfrage „Änderungen verwerfen?“.
  - Untermenüs Ton, Lautstärke, Watch **schieben sich von rechts nach links** herein, zurück umgekehrt.
  - Watch-Untermenü: Info-Kachel „Wie am Handy – Der Ton wird beim Speichern auf die Watch übertragen.“
- **Timer und Stoppuhr** mit gleichem Aufbau:
  - Flacher, langgezogener Ring (wie die Knöpfe, „Variante B“), max. 260 dp breit, Seitenverhältnis 1,75, Rand 6 dp, Schrift mit Innenabstand.
  - Drei Knöpfe: links klein, Mitte groß (Start/Pause), rechts klein. Timer: +1 Min. / Reset, Stoppuhr: Runde / Reset.
  - Timer-Schnellwahl und Stoppuhr-Runden als Kacheln, gleich breit (max. 320 dp) und gleich hoch (48 dp).
  - Stoppuhr: Ring läuft einmal pro Minute, darüber die laufende Runde; schnellste Runde grün, langsamste rot.
- **Weltkarte:** Heimatstadt gelb, eigener Standort roter Punkt.
- **Einstellungen:** Kacheln gruppiert, „Über Horologium“ als eigene Kachel.

## Versionen (Stand 16:10 Uhr)
| Datei | Version | Installiert |
|---|---|---|
| Horologium-Handy.apk | 4818220 | Fold 8 ✅ |
| Horologium-Watch.apk | 4817471 | Pixel Watch 4 ✅ |
| Horologium-Handy.aab | 4818290 | für Google Play |
| Horologium-Watch.aab | 4818311 | für Google Play |

Die Watch-App wurde heute Nachmittag nicht verändert (nur gemeinsame Übersetzungen ergänzt).

## Ablage auf dem Mac
- Alles liegt in `~/Pictures/Plex/Uhr und wecker/` – **nichts mehr in Downloads**.
  - `Apps/` – nur die jeweils neueste APK und AAB für Handy und Watch.
  - `Skripte/`, `Dokumente/`, `Entwürfe/` (alle Vorschaubilder), `Diagnose/`, `Quellcode/`, `Signatur/`.
- Installieren, wenn Handy (Kabel) und Watch (WLAN) gleichzeitig verbunden sind:
  ```
  adb -d install -r DEIN-ORDNER/Horologium-Handy.apk
  adb -s DEINE-IP-ADRESSE:PORT install -r DEIN-ORDNER/Horologium-Watch.apk
  ```
  Ohne `-d` bzw. `-s` meldet ADB `more than one device/emulator`.
- Version prüfen: `adb -d shell dumpsys package com.lutor.horologium | grep versionCode`

## GitHub
- README und `docs/Anleitung.md` aktualisiert: neue Bilder im aktuellen Design, Funktionen, ADB-Befehle mit Platzhaltern `DEINE-IP-ADRESSE`, `PORT`, `DEIN-ORDNER` (keine persönlichen Pfade oder Adressen).
- **Release „Horologium 1.0“** veröffentlicht, Tag **v1.0.0**, mit `Horologium-Handy.apk` und `Horologium-Watch.apk`. Repository bleibt **privat**.
- Verlauf umgeschrieben: alle Commits auf **Lutor** eingetragen, keine Claude-Vermerke mehr. Künftige Commits ebenfalls nur als Lutor.
- Der automatische Build „APKs bauen“ (GitHub Actions) schlägt bei jedem Push fehl – die vier Signatur-Secrets fehlen. Die Apps werden lokal gebaut und signiert; die Meldung kann ignoriert werden.

## Arbeitsweise
- **Vor jedem Umbau erst fragen** und Design-Änderungen als Vorschau (Bild) zeigen.
- Vorschaubilder liegen in `Entwürfe/` (Nr. 10–19 von heute).

## Offen
- Play Console: Identitätsbestätigung des Kontos „Lutor“ abwarten → interner Test (Handy- und Wear-OS-Track) mit den AABs aus `Apps/`.
- Neues Bearbeiten-Fenster und Ring-Größe auf dem Fold 8 testen (Schrift nicht auf der Linie).
- Optional: automatischen Build auf GitHub abschalten oder Secrets eintragen.
- Test auf anderen Uhren (z. B. Samsung Galaxy Watch).

---

# Nachtrag 1. Dezember 2026 – Abend (18:40 Uhr)

## Sprachbefehle auf der Watch
- Problem: `query-activities -a android.intent.action.SET_TIMER` auf der Watch → „No activities found“. Die Google-Uhr war deaktiviert, und die Watch-App hatte keine Intent-Filter. Gemini konnte deshalb keinen Timer stellen.
- Lösung: neue `WearVoiceActivity` in der Watch-App (Datei `wear/…/WearVoice.kt`) mit `SET_ALARM`, `SET_TIMER`, `SHOW_ALARMS`, `SHOW_TIMERS`, `DISMISS_ALARM`, `DISMISS_TIMER`, `SNOOZE_ALARM`. Gleiche Logik wie am Handy (`VoiceActivity`).
  - Wecker per Sprache → gespeichert, geplant, mit dem Handy synchronisiert.
  - Timer per Sprache → startet sofort, läuft synchron auf dem Handy.
- Watch-Version **4820211** installiert; Prüfbefehl zeigt jetzt `com.lutor.horologium.wear.WearVoiceActivity`.
- Google-Uhr auf der Watch deaktivieren: `adb -s DEINE-IP-ADRESSE:PORT shell pm disable-user --user 0 com.google.android.deskclock` (rückgängig mit `pm enable`).
- Doku: README und `docs/Anleitung.md` Abschnitt 10.

## Versionen jetzt
| Datei | Version |
|---|---|
| Horologium-Handy.apk | 4818220 |
| Horologium-Watch.apk | 4820211 |
| Horologium-Handy.aab | 4818290 |
| Horologium-Watch.aab | 4818311 (noch ohne Sprachbefehle – vor dem Play-Upload neu bauen) |

---

# Nachtrag 1. Dezember 2026 – später Abend (20:40 Uhr)

## Gemini auf der Watch – Ergebnis
- Mit **deaktivierter** Google-Uhr sagt Gemini auf der Watch „kann ich nicht“. Laut `logcat` fragt es vorher den Content-Provider `com.google.android.deskclock.provider` ab und bricht ohne ihn ab.
- Mit **eingeschalteter** Google-Uhr fragt Gemini „Welche App?“ → Horologium wählen → Timer und Wecker landen in Horologium (Wecker wird synchronisiert).
- Ablauf (Reihenfolge wichtig): `pm disable-user … com.google.android.deskclock`, dann `pm enable com.google.android.deskclock`, dann `am force-stop com.google.android.wearable.assistant` (Gemini neu starten). Google-Uhr bleibt danach eingeschaltet.
- Stoppuhr per Gemini geht nur über die Google-Stoppuhr (kein allgemeiner Android-Befehl).
- Doku (README, Anleitung Abschnitt 10) korrigiert: Google-Uhr auf der Watch **nicht** deaktivieren.

## Watch: Timer und Stoppuhr neu (Version 4821291)
- Datei `wear/…/WearClocks.kt`.
- Timer-Auswahl: `TransformingLazyColumn` mit symmetrischen Kacheln (1/5/10/15 Min. + eigene Zeiten, gespeichert unter `wearTimerPresets`, max. 6), Plus-Kachel → Wear-`TimePicker` Std./Min./Sek.
- Laufend: Lünette 5–60 (wie Google-Stoppuhr), Bogen = Sekunden der laufenden Minute; Reset + Schließen oben, Pause unten. „+1 Min.“ entfällt.
- Ruhezustand über `AmbientLifecycleObserver`: Timer/Stoppuhr zeigen nur Minuten in Umrissen; andere Seiten werden schwarz mit Uhrzeit.
- Stoppuhr: dieselbe Lünette, Runde (Fahne) und Reset oben.

## Versionen jetzt
| Datei | Version |
|---|---|
| Horologium-Handy.apk | 4818220 |
| Horologium-Watch.apk | 4821291 |
| AABs | veraltet – vor dem Play-Upload neu bauen |

## Stromverbrauch der Watch (Version 4821491)
- Problem: hoher Akkuverbrauch nach dem neuen Timer.
- Ursachen: Anzeige-Schleifen (Stoppuhr alle 40 ms, Timer alle 100 ms) liefen auch im Hintergrund weiter; der neue Ruhezustand hielt Horologium dauerhaft statt des Zifferblatts auf dem Bildschirm.
- Lösung: Schleifen nur bei sichtbarer App und hellem Display (Timer 250 ms, Stoppuhr 50 ms); im Ruhezustand bleibt Horologium nur bei laufendem Timer/laufender Stoppuhr sichtbar, sonst `moveTaskToBack` → Zifferblatt. Weltzeit aktualisiert nur sichtbar.
- Prüfen: `adb -s DEINE-IP-ADRESSE:PORT shell dumpsys batterystats com.lutor.horologium`

## GitHub-Release
- **Horologium 1.1** (Tag v1.1.0): Handy 4818220, Watch 4821491.
