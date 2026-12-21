# Horologium

🇬🇧 [English version](README.md)

**Wecker, Weltzeit, Timer, Stoppuhr und Schlaf – für Android-Handy und Wear-OS-Uhr, synchron in beide Richtungen.**

Entwickelt von **Lutor** · © 2026 Lutor

![Übersicht](docs/uebersicht-bereiche.png)

▶ **[Vorschau direkt im Browser ausprobieren](https://lutor-pl.github.io/horologium/web/demo.html)** – Handy-App, Uhr-App und Zifferblatt im neuen Design, mit ausgedachten Weckern. Quelle: [`web/demo.html`](web/demo.html)

📖 **[Ausführliche Anleitung mit Bildern, Installation und allen ADB-Befehlen](docs/Anleitung.md)**

## Funktionen

**Wecker**
- Wecker mit Name, Wochentagen, Schlummern, Weckton (Ton des Handys oder eigene Audiodatei) und Lautstärke
- *Ansteigend*: Ton (und auf der Watch auch die Vibration) startet leise und wird stärker
- Vibration sanft / mittel / stark – Antippen wechselt die Stärke
- Die Watch nimmt immer denselben Ton wie das Handy; er wird beim Speichern übertragen. Übertragene Töne lassen sich auf der Watch löschen und probehören
- Wecker-Kacheln als gerundete Gruppe, zur Seite wischen = löschen (mit „Rückgängig“)
- Bearbeiten in einem Fenster, das von unten hochfährt; Untermenüs (Ton, Lautstärke, Watch) schieben sich von rechts herein
- Neue Wecker übernehmen Ton, Lautstärke und „Ansteigend“ vom letzten Wecker
- Sommer-/Winterzeit wird automatisch berücksichtigt

**Synchronisierung Handy ⇄ Watch**
- Läuft automatisch im Hintergrund (Wear Data Layer) – neuere Änderung gewinnt
- Wecker auf der Watch stellen → erscheint sofort auf dem Handy und umgekehrt
- Die Watch klingelt selbstständig, auch ohne Handy in der Nähe
- Ausschalten/Schlummern auf einem Gerät stoppt auch das andere
- Hinweise nur, wenn etwas schiefgeht

**Timer & Stoppuhr** (gleiches Design, unterschiedliche Funktion)
- Flacher Ring mit dünnem Rand, drei Knöpfe in gleicher Anordnung
- Timer: Schnellwahl 1 / 5 / 10 / 15 Min. plus eigene Zeiten; läuft synchron auf Handy und Watch
- Stoppuhr: Runden als Kacheln, schnellste und langsamste Runde markiert
- **Watch:** Timer-Auswahl als symmetrische Kacheln (1/5/10/15 Min. + eigene Zeiten), laufender Timer und Stoppuhr mit Lünette 5–60 am Rand, im Ruhezustand nur Minuten in Umrissen (nur solange Timer/Stoppuhr laufen – sonst Zifferblatt, spart Akku)

**Schlaf**
- Schlafziel und Erinnerung 15 / 30 / 45 Min. vor der Schlafenszeit (Handy und Watch)

**Weltzeit**
- Eingebaute Weltkarte (ohne Internet) mit Tag-/Nacht-Grenze und Uhrzeiten der Städte
- Heimatstadt gelb, eigener Standort als roter Punkt (Standort-Knopf zoomt hin)
- Städteliste: sortierbar, zur Seite wischen = löschen

**Design**
- Material 3, Schrift Red Hat Display, gruppierte runde Kacheln
- Hell & Dunkel am Handy, **Dynamic Color** (Systemfarbe aus Android), sonst Blau
- Watch: großer „Aus“-Knopf und rotes „Schlummern“, das dem runden Rand folgt
- Angepasst an das Galaxy Z Fold 8 (Außen- und Innendisplay) und jedes andere Format
- Sprache folgt dem Gerät (Deutsch, Englisch, Polnisch, Französisch, Spanisch, Italienisch, Türkisch)
- **Sprachbefehle** auf Handy **und Watch**: Gemini kann Wecker stellen, Timer starten, anzeigen, ausschalten und schlummern (`SET_ALARM`, `SET_TIMER`, `SHOW_ALARMS`, `SHOW_TIMERS`, `DISMISS_*`, `SNOOZE_ALARM`). Auf der Watch Horologium bei der App-Frage wählen; die Google-Uhr muss dort eingeschaltet bleiben.

## Installation

> Schritt für Schritt mit Erklärung jedes Befehls: **[docs/Anleitung.md](docs/Anleitung.md)**. Auf der Uhr sind bei selbst installierter App drei Freigaben per ADB nötig (Abschnitt 6–7).

In den Befehlen ersetzt du **`DEINE-IP-ADRESSE`** und **`PORT`** durch die Angaben von der Seite *Debugging über WLAN* des Geräts. **`DEIN-ORDNER`** ersetzt du durch den Ordner, in dem die APKs liegen (zum Beispiel `~/Downloads`).

### Handy (am USB-Kabel)
1. Samsung: *Einstellungen → Sicherheit und Datenschutz → Automatische Sperre* ausschalten, dann in den Entwickleroptionen **USB-Debugging** einschalten.
2. Installieren:
   ```
   adb -d install -r DEIN-ORDNER/Horologium-Handy.apk
   ```
3. Horologium öffnen und Benachrichtigungen erlauben.

### Watch (Pixel Watch / Wear OS)
1. Auf der Uhr: *Einstellungen → System → Info → Versionen* → 7× auf **Build-Nummer** tippen.
2. *Einstellungen → Entwickleroptionen* → **ADB-Debugging** und **Debugging über WLAN** einschalten. Uhr und Computer im selben WLAN.
3. Einmalig koppeln (*Debugging über WLAN → Neues Gerät koppeln*), dann verbinden und installieren:
   ```
   adb pair DEINE-IP-ADRESSE:KOPPELPORT CODE
   adb connect DEINE-IP-ADRESSE:PORT
   adb -s DEINE-IP-ADRESSE:PORT install -r DEIN-ORDNER/Horologium-Watch.apk
   ```
4. Freigaben für den Klingel-Bildschirm (nur bei selbst installierter App, einmalig):
   ```
   adb -s DEINE-IP-ADRESSE:PORT shell pm grant com.lutor.horologium android.permission.POST_NOTIFICATIONS
   adb -s DEINE-IP-ADRESSE:PORT shell appops set com.lutor.horologium USE_FULL_SCREEN_INTENT allow
   adb -s DEINE-IP-ADRESSE:PORT shell appops set com.lutor.horologium SYSTEM_ALERT_WINDOW allow
   ```

### Zifferblatt (optional)
Eigenes Zifferblatt-Paket im Watch Face Format – große Uhrzeit, Datum, je zwei Bögen oben und unten mit Fortschrittsbalken, runde Kachel unter der Uhrzeit und Sekunden im Takt. Installieren wie die Uhr-App (Uhr ist schon verbunden, siehe oben):
```
adb -s DEINE-IP-ADRESSE:PORT install -r DEIN-ORDNER/Horologium-Zifferblatt.apk
```
Danach auf der Uhr: das aktuelle Zifferblatt lange drücken, zu **Horologium** wischen (oder *Zifferblatt hinzufügen* → Horologium) und antippen. Über **Bearbeiten** stellst du Akzentfarbe, Farbe der Uhrzeit und die Anzeigen in den Bögen und der Kachel ein (z. B. Puls, Schritte, Akku, Sonnenauf-/-untergang).

### Version prüfen
```
adb -d shell dumpsys package com.lutor.horologium | grep versionCode
adb -s DEINE-IP-ADRESSE:PORT shell dumpsys package com.lutor.horologium | grep versionCode
```

### Updates
Neue Versionen mit `install -r` über die alte installieren – Wecker, Einstellungen und Freigaben bleiben erhalten (gleicher Paketname `com.lutor.horologium`, gleicher Signierschlüssel, steigende Versionsnummer).

### Sprachbefehle (Gemini) und andere Uhr-Apps
Gemini schickt „Stell einen Wecker“ bzw. „Stell einen Timer“ an die App, die den Befehl annimmt. **Am Handy** kann man die Samsung Uhr deaktivieren, dann nimmt Gemini direkt Horologium. **Auf der Watch** muss die Google-Uhr dagegen eingeschaltet bleiben (siehe unten). **Vorher die Wecker in Horologium übertragen!**

**Handy (Samsung Uhr):**
```
adb -d shell pm disable-user --user 0 com.sec.android.app.clockpackage
```
Rückgängig: `adb -d shell pm enable com.sec.android.app.clockpackage`

**Watch (Pixel Watch / Wear OS) – so funktioniert Gemini mit Horologium:**

Gemini auf der Watch arbeitet **nur, wenn die Google-Uhr eingeschaltet ist**. Ist sie deaktiviert, antwortet Gemini „Das kann ich nicht, bitte nutze die App“. Ist sie eingeschaltet, gibt es zwei Apps für Timer und Wecker. Gemini fragt dann **„Welche App soll ich verwenden?“** – dort **Horologium** wählen.

So haben wir es zum Laufen gebracht (Watch per ADB verbunden). **Die Reihenfolge ist wichtig:** Google-Uhr erst ausschalten, dann wieder einschalten, dann Gemini neu starten.

1. Google-Uhr **ausschalten**:
   ```
   adb -s DEINE-IP-ADRESSE:PORT shell pm disable-user --user 0 com.google.android.deskclock
   ```
2. Google-Uhr **wieder einschalten**:
   ```
   adb -s DEINE-IP-ADRESSE:PORT shell pm enable com.google.android.deskclock
   ```
3. **Gemini neu starten**, damit es die Uhr-Apps neu erkennt:
   ```
   adb -s DEINE-IP-ADRESSE:PORT shell am force-stop com.google.android.wearable.assistant
   ```
4. Gemini auf der Watch fragen, z. B. „Stell einen Timer auf 1 Minute“ → bei „Welche App?“ **Horologium** wählen. Genauso bei „Stell einen Wecker auf 7 Uhr“ (Wecker und Timer werden getrennt abgefragt).
5. Der Wecker landet in Horologium und wird mit dem Handy synchronisiert, der Timer läuft auf beiden Geräten.

Die Google-Uhr bleibt danach **eingeschaltet**.

> **Wichtig:** Die Google-Uhr auf der Watch am Ende **nicht** ausgeschaltet lassen – sonst stellt Gemini gar keine Timer und Wecker mehr. Alte Wecker in der Google-Uhr ausschalten oder löschen, damit morgens nichts doppelt klingelt.
>
> **Stoppuhr per Gemini** geht nur mit der Google-Stoppuhr: Für die Stoppuhr gibt es in Android keinen allgemeinen Befehl, den andere Apps annehmen könnten.

**Wie wir darauf gekommen sind:** Zuerst haben wir die Google-Uhr auf der Watch deaktiviert und die Sprachbefehle in Horologium eingebaut. Kurz danach klappte Gemini einmal, nach einem Neustart der Watch aber nicht mehr („kann ich nicht“). Das Protokoll (`logcat`) zeigte: Gemini fragt vorher bei der Google-Uhr nach und bricht ab, wenn sie fehlt. Nachdem wir die Google-Uhr aus- und wieder eingeschaltet und danach Gemini neu gestartet hatten, fragte Gemini nach der App – und mit Horologium funktionierte es.

Zurück auf den alten Zustand (Google-Uhr aus) – **nicht empfohlen**, dann geht Gemini nicht:
```
adb -s DEINE-IP-ADRESSE:PORT shell pm disable-user --user 0 com.google.android.deskclock
```

Heißt die Uhr-App auf deinem Gerät anders, findest du den Paketnamen so:
```
adb -s DEINE-IP-ADRESSE:PORT shell pm list packages | grep -i clock
```

**Prüfen, welche App den Befehl annimmt:**
```
adb -s DEINE-IP-ADRESSE:PORT shell cmd package query-activities -a android.intent.action.SET_TIMER
adb -s DEINE-IP-ADRESSE:PORT shell cmd package query-activities -a android.intent.action.SET_ALARM
```
Am Handy (Samsung Uhr deaktiviert) sollte nur `com.lutor.horologium` (`VoiceActivity`) erscheinen. Auf der Watch erscheinen mit eingeschalteter Google-Uhr zwei Apps: die Google-Uhr und `com.lutor.horologium` (`WearVoiceActivity`) – das ist richtig so. Beim Handy statt `-s DEINE-IP-ADRESSE:PORT` einfach `-d` schreiben.

## Bauen

Voraussetzungen: JDK 17+, Android SDK (Plattform 36).

```
./gradlew :mobile:assembleRelease :wear:assembleRelease     # APKs
./gradlew :mobile:bundleRelease :wear:bundleRelease         # AABs für Google Play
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
| `shared` | Datenmodell, Speicher, Weckerauslösung (Ton, Vibration, ansteigend), Timer/Stoppuhr, Synchronisierung, Schlaf-Erinnerung, Übersetzungen |
| `mobile` | Handy-App (Jetpack Compose, Material 3, eingebaute Weltkarte) – min. Android 8.0 |
| `wear` | Watch-App (Compose for Wear OS) – min. Wear OS 3 |

## Quellen & Lizenzen
- Kartendaten: [Natural Earth](https://www.naturalearthdata.com) (gemeinfrei)
- Schrift: [Red Hat Display](https://github.com/RedHatOfficial/RedHatFont) – SIL Open Font License 1.1 (`licenses/RedHatDisplay-OFL.txt`)

© 2026 Lutor. Alle Rechte vorbehalten.
