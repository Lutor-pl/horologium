# Horologium – Anleitung

*Wecker für Handy und Wear-OS-Uhr · entwickelt von Lutor*

Diese Anleitung erklärt die App, die Installation auf Handy und Uhr per ADB und alle Befehle. Bei jedem Befehl steht, was er bewirkt und wann man ihn braucht.

---

## Inhalt

1. [Die App im Überblick](#1-die-app-im-überblick)
2. [Was du brauchst](#2-was-du-brauchst)
3. [Handy vorbereiten (Samsung)](#3-handy-vorbereiten-samsung)
4. [Uhr vorbereiten (Wear OS)](#4-uhr-vorbereiten-wear-os)
5. [Installation mit dem Skript](#5-installation-mit-dem-skript)
6. [Installation von Hand – alle Befehle erklärt](#6-installation-von-hand--alle-befehle-erklärt)
7. [Warum die Freigaben auf der Uhr nötig sind](#7-warum-die-freigaben-auf-der-uhr-nötig-sind)
8. [Fehlersuche](#8-fehlersuche)
9. [Updates](#9-updates)
10. [Sprachbefehle und andere Uhr-Apps](#10-sprachbefehle-und-andere-uhr-apps)

---

## 1. Die App im Überblick

![Übersicht](uebersicht-bereiche.png)

### Wecker

![Startseite](bilder/1_Wecker.png)

- **Oben** in Orange: wann der nächste Wecker klingelt („Wecker in 15 Std. 20 Min.“). Sind alle Wecker aus, steht dort „Kein Wecker aktiv“.
- **Kacheln:** Name über der Uhrzeit, aktive Tage und Schalter. Die Kacheln sind als Gruppe gerundet – die erste oben, die letzte unten stark abgerundet.
- **Löschen:** Kachel nach links oder rechts wischen. Danach erscheint kurz „Rückgängig“.
- Gibt es noch keinen Wecker, steht oben die Überschrift „Wecker“:

![Ohne Wecker](bilder/1b_Wecker_leer.png)

### Wecker bearbeiten

![Wecker bearbeiten](bilder/2_Wecker_bearbeiten.png)

- Antippen einer Wecker-Kachel oder von **+** öffnet ein Fenster, das von unten bis knapp unter „Wecker in …“ hochfährt.
- **Schließen:** am Strich oben nach unten ziehen, auf die dunkle Fläche tippen oder die Zurück-Geste. Bei ungespeicherten Änderungen fragt die App „Änderungen verwerfen?“.
- Antippen der Uhrzeit öffnet die Zeitauswahl. **„Speichern“** erscheint erst nach der ersten Änderung (bei einem neuen Wecker sofort).
- Ein neuer Wecker übernimmt Ton, Lautstärke und „Ansteigend“ vom zuletzt gespeicherten Wecker.

| Kachel | Was sie macht |
|---|---|
| Name | z. B. „Arbeit“ |
| Ton | Untermenü: Klingelton des Handys oder eigene Datei |
| Lautstärke | Untermenü mit Regler |
| Ansteigend | Startet leise, wird in 30 Sek. laut |
| Vibration | Antippen wechselt Sanft → Mittel → Stark |
| Schlummern | Antippen wechselt 5 / 9 / 10 / 15 Min. |
| Watch | Untermenü: Einstellungen für die Uhr |

Untermenüs schieben sich im selben Fenster **von rechts nach links** herein; der Pfeil oder die Zurück-Geste führt zurück.

### Klingelton

![Weckton](bilder/3_Weckton_Handy.png)

- Suche, eigene Audiodateien („Hinzufügen“) und alle Töne des Handys.
- Antippen spielt den Ton kurz vor und wählt ihn aus.

### Einstellungen für die Uhr

![Ton auf der Watch](bilder/4_Ton_Watch.png)

- Klingeln an/aus, Ansteigend und Vibration (Antippen wechselt die Stärke).
- Die Uhr nimmt **immer denselben Ton wie das Handy**. Er wird beim Speichern automatisch übertragen.
- Darunter: übertragene Töne auf der Uhr (mit Löschen) und „Auf der Watch anhören“.

### Klingeln auf der Uhr

![Klingel-Bildschirm](bilder/8_Watch_Klingeln.png)

- Beim Klingeln erscheint auf der Uhr: Name, Uhrzeit, großer **„Aus“**-Knopf, der sich an den Rand schmiegt, und darunter das rote **„Schlummern“**, das unten dem runden Rand folgt.
- Die Größen passen sich an jedes Display an.
- Zusätzlich gibt es eine Benachrichtigung mit beiden Knöpfen.
- **Wichtig:** Die Uhr klingelt **selbstständig**, auch ohne Handy. Sie hat eine eigene Kopie aller Wecker.

### Timer

![Timer](bilder/5_Timer.png)

- Flacher Ring, der abläuft. Antippen des Rings stellt die Zeit ein.
- Knöpfe: **+1 Min.**, Start/Pause, **Reset**.
- **Schnellwahl:** 1 / 5 / 10 / 15 Min. und eigene Zeiten über die Plus-Kachel (lange drücken entfernt eine eigene Zeit).
- Läuft synchron auf Handy und Uhr – auf einem Gerät gestellt, klingelt auf beiden.

### Stoppuhr

![Stoppuhr](bilder/6_Stoppuhr.png)

- Gleicher Aufbau wie der Timer. Der Ring läuft einmal pro Minute herum, darüber steht die laufende Runde.
- Knöpfe: **Runde**, Start/Pause, **Reset**.
- Jede Runde ist eine Kachel, die neueste oben. Schnellste Runde grün, langsamste rot markiert.

### Timer und Stoppuhr auf der Uhr

![Timer auf der Uhr](bilder/9_Watch_Timer.png)

- **Auswahl:** 1, 5, 10 und 15 Min. als symmetrische Kacheln, die dem runden Rand folgen. Unten die Plus-Kachel für eine eigene Zeit (Std./Min./Sek.); lange drücken löscht eine eigene Zeit.
- **Läuft:** Lünette 5–60 am Rand, der Bogen läuft jede Minute einmal ab. Oben Reset (von vorn) und Schließen, unten Pause/Start.
- **Ruhezustand** (Display gedimmt): nur die verbleibenden Minuten, Lünette und Knöpfe als Umrisse.
- Die **Stoppuhr** hat dieselbe Lünette; oben Runde und Reset.

### Schlaf

![Schlaf](bilder/7_Schlaf.png)

- **Schlafziel:** wie lange du schlafen willst.
- **Erinnerung:** 15, 30 oder 45 Min. vor der Schlafenszeit, auf Handy und Uhr.

### Weltzeit

- Eingebaute Weltkarte (ohne Internet) mit Tag/Nacht-Grenze und Uhrzeiten der Städte, darunter die Städteliste.
- Deine Heimatstadt ist **gelb** markiert. Der Standort-Knopf zoomt zu deinem Standort und zeigt ihn als **roten** Punkt.

---

## 2. Was du brauchst

| Was | Wozu |
|---|---|
| Mac oder PC mit **ADB** | Zum Installieren. Auf dem Mac: `brew install --cask android-platform-tools` |
| `Horologium-Handy.apk` | Die App fürs Handy |
| `Horologium-Watch.apk` | Die App für die Uhr |
| Handy und Uhr im **selben WLAN** wie der Rechner | Für die Verbindung über WLAN |

Ob ADB funktioniert, prüfst du so:
```
adb version
```

---

## 3. Handy vorbereiten (Samsung)

1. **Entwickleroptionen freischalten:** Einstellungen → Telefoninfo → Softwareinformationen → **7× auf „Buildnummer“** tippen.
2. **Automatische Sperre ausschalten:** Einstellungen → Sicherheit und Datenschutz → **Automatische Sperre → aus**.
   *Warum:* Solange die Automatische Sperre an ist, blockiert Samsung USB-Debugging (der Schalter ist grau) und Installationen außerhalb des Play Stores. Nach der Installation kannst du sie wieder einschalten.
3. **Debugging einschalten**, je nach Verbindung:
   - **Mit Kabel:** Entwickleroptionen → **USB-Debugging** an. Kabel anstecken, als USB-Modus „Dateien übertragen“ wählen und auf dem Handy **„Zulassen“** tippen.
   - **Über WLAN:** Entwickleroptionen → **WLAN-Debugging** an → auf den Text tippen → **„Gerät mit Kopplungscode koppeln“**.

---

## 4. Uhr vorbereiten (Wear OS)

1. **Entwickleroptionen freischalten:** Einstellungen → System → Info → Versionen → **7× auf „Build-Nummer“** tippen.
2. **Debugging einschalten:** Einstellungen → Entwickleroptionen → **ADB-Debugging** an und **Debugging über WLAN** an.
3. **Adressen notieren:** Auf **„Debugging über WLAN“** tippen. Du brauchst zwei Angaben:
   - die **Adresse dieser Seite**, also `DEINE-IP-ADRESSE:PORT`. Damit verbindest du dich.
   - unter **„Neues Gerät koppeln“** eine Koppel-Adresse mit **anderem Port** und einen **6-stelligen Code**. Die brauchst du nur beim ersten Mal.

> Der Port ändert sich, wenn „Debugging über WLAN“ neu eingeschaltet wird. Schau ihn also jedes Mal nach.

---

## 5. Installation mit dem Skript

Am einfachsten geht es mit dem Skript `Installieren.command`. Es installiert Handy und Uhr nacheinander und setzt auf der Uhr automatisch alle nötigen Freigaben (siehe Abschnitt 7).

```
DEIN-ORDNER/Installieren.command
```

Das Skript fragt dich Schritt für Schritt:
1. **Handy:** `u` für USB-Kabel, `w` für WLAN oder `s` zum Überspringen.
2. **Uhr:** Koppel-Adresse, Code und Verbindungs-Adresse. Lässt du das Feld leer, wird die Uhr übersprungen.

---

## 6. Installation von Hand – alle Befehle erklärt

Die Befehle kannst du so kopieren. Ersetze nur:
- **`DEINE-IP-ADRESSE`** durch die IP-Adresse von der Seite „Debugging über WLAN“ (z. B. die der Uhr),
- **`PORT`** durch die Zahl hinter dem Doppelpunkt auf derselben Seite,
- **`KOPPELPORT`** und **`CODE`** durch die Angaben unter „Neues Gerät koppeln“,
- **`DEIN-ORDNER`** durch den Ordner, in dem die APKs liegen (zum Beispiel `~/Downloads`).

> Tipp: Statt den Ordner abzutippen, kannst du die APK-Datei aus dem Finder ins Terminal ziehen – dann steht der richtige Pfad automatisch da. Leerzeichen im Ordnernamen werden im Terminal mit `\ ` geschrieben.

### Verbinden

```
adb pair DEINE-IP-ADRESSE:KOPPELPORT CODE
adb connect DEINE-IP-ADRESSE:PORT
adb devices
```

| Befehl | Was er bewirkt | Wann nötig |
|---|---|---|
| `adb pair …` | Koppelt den Rechner mit der Uhr bzw. dem Handy. | **Nur einmal** pro Rechner und Gerät. |
| `adb connect …` | Baut die Verbindung auf. | **Jedes Mal**, wenn sich der Port geändert hat oder die Verbindung weg ist (Fehler `not found`). |
| `adb devices` | Zeigt alle verbundenen Geräte. Das Gerät muss mit „device“ erscheinen. Ein Gerät am Kabel erscheint mit einer Kennung statt einer Adresse. | Zur Kontrolle. |

### Installieren

**Handy am Kabel:**
```
adb -d install -r DEIN-ORDNER/Horologium-Handy.apk
```

**Uhr über WLAN:**
```
adb -s DEINE-IP-ADRESSE:PORT install -r DEIN-ORDNER/Horologium-Watch.apk
```

| Teil | Bedeutung |
|---|---|
| `-d` | „das Gerät am USB-Kabel“. Nötig, wenn gleichzeitig die Uhr verbunden ist – sonst meldet ADB `more than one device`. |
| `-s DEINE-IP-ADRESSE:PORT` | genau dieses Gerät (über WLAN). |
| `install -r` | ersetzt die alte Version und **behält alle Wecker, Einstellungen und Freigaben**. |

### Freigaben auf der Uhr

```
adb -s DEINE-IP-ADRESSE:PORT shell pm grant com.lutor.horologium android.permission.POST_NOTIFICATIONS
adb -s DEINE-IP-ADRESSE:PORT shell appops set com.lutor.horologium USE_FULL_SCREEN_INTENT allow
adb -s DEINE-IP-ADRESSE:PORT shell appops set com.lutor.horologium SYSTEM_ALERT_WINDOW allow
```

| Befehl | Was er bewirkt | Nötig? |
|---|---|---|
| `pm grant … POST_NOTIFICATIONS` | Erlaubt der App **Benachrichtigungen**. Ohne sie zeigt die Uhr beim Klingeln weder Karte noch Bildschirm, es läuft nur der Ton. | **Ja**, falls du die Abfrage in der App nicht mit „Zulassen“ bestätigt hast. |
| `appops set … USE_FULL_SCREEN_INTENT allow` | Erlaubt die **Vollbild-Benachrichtigung**. Damit darf der Wecker den Bildschirm übernehmen. Wear OS erteilt das selbst installierten Apps nicht. | **Ja** bei selbst installierter App. Bei Installation über Google Play nicht nötig. |
| `appops set … SYSTEM_ALERT_WINDOW allow` | Erlaubt **„Über anderen Apps anzeigen“**. Damit darf die App ihren Klingel-Bildschirm aus dem Hintergrund öffnen. | **Ja** bei selbst installierter App (auf der Pixel Watch 4 getestet). |

Die Freigaben bleiben bei Updates mit `install -r` erhalten. Neu setzen musst du sie nur, wenn die App deinstalliert wurde.

### Kontrolle: welche Version ist installiert?

**Handy:**
```
adb -d shell dumpsys package com.lutor.horologium | grep versionCode
```

**Uhr:**
```
adb -s DEINE-IP-ADRESSE:PORT shell dumpsys package com.lutor.horologium | grep versionCode
```

**Alle Freigaben auf der Uhr anzeigen:**
```
adb -s DEINE-IP-ADRESSE:PORT shell appops get com.lutor.horologium
```

Die Ausgabe sieht so aus: `versionCode=4818220 minSdk=26 targetSdk=36`. Wichtig ist nur die Zahl nach `versionCode` – je höher, desto neuer.

---

## 7. Warum die Freigaben auf der Uhr nötig sind

Seit Wear OS 5/6 schützt Android sehr streng davor, dass Apps sich ungefragt in den Vordergrund schieben. Bei der Fehlersuche auf der Pixel Watch 4 hat das Protokoll gezeigt:

| Meldung im Protokoll | Bedeutung |
|---|---|
| `POST_NOTIFICATIONS: granted=false` | Benachrichtigungen waren nicht erlaubt, also wurde nichts angezeigt. |
| `Background activity launch blocked` | Der Klingel-Bildschirm wurde als „Start aus dem Hintergrund“ blockiert. |
| `USE_FULL_SCREEN_INTENT … rejectTime` | Die Vollbild-Erlaubnis war für die selbst installierte App abgelehnt. |

Die vorinstallierte **Google-Uhr** hat Systemrechte und braucht das alles nicht. Eine selbst installierte App bekommt diese Rechte nur per ADB.

**Über Google Play** ist es einfacher:
- Wecker-Apps bekommen die Vollbild-Erlaubnis von Google automatisch. Dazu wird in der Play Console einmal die Erklärung „Wecker-App“ ausgefüllt.
- Die Benachrichtigungs-Erlaubnis fragt die App beim ersten Öffnen selbst ab.
- Für normale Nutzer ist dann **kein ADB nötig**.
- Falls trotzdem eine Erlaubnis fehlt, zeigt die Uhr-App oben einen **gelben Hinweis-Knopf**, der direkt in die passende Einstellung führt.

---

## 8. Fehlersuche

| Problem | Lösung |
|---|---|
| USB-Debugging ist grau (Samsung) | Automatische Sperre ausschalten (Abschnitt 3). |
| `no devices` / `unauthorized` | Kabel neu einstecken und auf dem Handy **„Zulassen“** tippen. |
| `device offline` / `not found` (Uhr) | Uhr-Display antippen, Port unter „Debugging über WLAN“ nachschauen und `adb connect DEINE-IP-ADRESSE:PORT` ausführen. |
| `more than one device/emulator` | Handy und Uhr sind gleichzeitig verbunden. Beim Handy `-d` (Kabel), bei der Uhr `-s DEINE-IP-ADRESSE:PORT` angeben. |
| Uhr klingelt, aber kein Klingel-Bildschirm | Freigaben aus Abschnitt 6 setzen. |
| Nach dem Update ändert sich nichts | Version prüfen (Abschnitt 6, „Kontrolle“). Läuft noch die alte Version, die Installation wiederholen. |

**Protokoll der Uhr abholen** (direkt beim Klingeln ausführen):
```
adb -s DEINE-IP-ADRESSE:PORT logcat -d -v time > DEIN-ORDNER/watch-log.txt
```
`logcat -d` holt die letzten Minuten aus dem Speicher der Uhr. Das funktioniert auch, wenn die WLAN-Verbindung zwischendurch abgerissen ist.

**Welcher Bildschirm ist gerade vorne?**
```
adb -s DEINE-IP-ADRESSE:PORT shell dumpsys activity activities | grep -i topResumed
```
Steht dort `WearRingActivity`, ist der Klingel-Bildschirm von Horologium aktiv.

---

## 9. Updates

- Neue Version installieren: dieselben `install -r`-Befehle wie oben (Abschnitt 6). Wecker, Einstellungen und Freigaben bleiben erhalten.
- Alle Versionen sind mit demselben Schlüssel signiert (CN=Horologium, O=Lutor, C=DE). Nur deshalb sind Updates ohne Datenverlust möglich.
- **Wechsel auf die Play-Version:** Google signiert mit einem eigenen Schlüssel. Deshalb die selbst installierte App vorher **einmal deinstallieren**.

---

## 10. Sprachbefehle und andere Uhr-Apps

Horologium nimmt auf Handy und Watch Sprachbefehle von Gemini an: Wecker stellen, Timer starten, Wecker/Timer anzeigen, ausschalten und schlummern. Ein auf der Watch per Sprache gestellter Wecker wird automatisch mit dem Handy synchronisiert, ein Timer läuft auf beiden Geräten.

Es gibt **keine Einstellung „Standard-App für Wecker/Timer“**. Android gibt den Befehl an die App, die ihn annimmt; gibt es mehrere, fragt das Gerät nach. **Am Handy** die Samsung Uhr deaktivieren, **auf der Watch** die Google-Uhr eingeschaltet lassen und bei Gemini Horologium wählen. **Vorher die Wecker in Horologium übertragen!**

**Handy (Samsung Uhr):**
```
adb -d shell pm disable-user --user 0 com.sec.android.app.clockpackage
```
Rückgängig: `adb -d shell pm enable com.sec.android.app.clockpackage`

**Watch (Pixel Watch / Wear OS) – so funktioniert Gemini mit Horologium:**

Gemini auf der Watch arbeitet **nur, wenn die Google-Uhr eingeschaltet ist**. Ist sie deaktiviert, antwortet Gemini „Das kann ich nicht, bitte nutze die App“. Ist sie eingeschaltet, gibt es zwei Apps für Timer und Wecker. Gemini fragt dann **„Welche App soll ich verwenden?“** – dort **Horologium** wählen.

So haben wir es zum Laufen gebracht (Watch per ADB verbunden):

1. Google-Uhr **einschalten** (falls sie deaktiviert ist):
   ```
   adb -s DEINE-IP-ADRESSE:PORT shell pm enable com.google.android.deskclock
   ```
2. **Gemini neu starten**, damit es die Google-Uhr wieder erkennt:
   ```
   adb -s DEINE-IP-ADRESSE:PORT shell am force-stop com.google.android.wearable.assistant
   ```
3. Optional: **Google-Uhr neu starten** (beenden, startet beim nächsten Aufruf neu):
   ```
   adb -s DEINE-IP-ADRESSE:PORT shell am force-stop com.google.android.deskclock
   ```
4. Gemini auf der Watch fragen, z. B. „Stell einen Timer auf 1 Minute“ → bei „Welche App?“ **Horologium** wählen. Genauso bei „Stell einen Wecker auf 7 Uhr“ (Wecker und Timer werden getrennt abgefragt).
5. Der Wecker landet in Horologium und wird mit dem Handy synchronisiert, der Timer läuft auf beiden Geräten.

> **Wichtig:** Die Google-Uhr auf der Watch **nicht** deaktivieren – sonst stellt Gemini gar keine Timer und Wecker mehr. Alte Wecker in der Google-Uhr ausschalten oder löschen, damit morgens nichts doppelt klingelt.
>
> **Stoppuhr per Gemini** geht nur mit der Google-Stoppuhr: Für die Stoppuhr gibt es in Android keinen allgemeinen Befehl, den andere Apps annehmen könnten.

**Wie wir darauf gekommen sind:** Zuerst haben wir die Google-Uhr auf der Watch deaktiviert und die Sprachbefehle in Horologium eingebaut. Kurz danach klappte Gemini einmal, nach einem Neustart der Watch aber nicht mehr („kann ich nicht“). Das Protokoll (`logcat`) zeigte: Gemini fragt vorher bei der Google-Uhr nach und bricht ab, wenn sie fehlt. Nachdem wir die Google-Uhr wieder eingeschaltet und Gemini neu gestartet hatten, fragte Gemini nach der App – und mit Horologium funktionierte es.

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

| Befehl | Was er bewirkt | Nötig? |
|---|---|---|
| `pm disable-user --user 0 …` | Schaltet die vorinstallierte Uhr-App ab. Sie verschwindet aus der App-Liste, bleibt aber auf dem Gerät. | Nur am Handy. Auf der Watch nicht – dann geht Gemini nicht. |
| `am force-stop com.google.android.wearable.assistant` | Beendet Gemini auf der Watch; beim nächsten Aufruf startet es neu und erkennt die Uhr-Apps neu. | Wenn Gemini „kann ich nicht“ sagt. |
| `am force-stop com.google.android.deskclock` | Beendet die Google-Uhr auf der Watch (startet bei Bedarf neu). | Optional. |
| `pm enable …` | Schaltet sie wieder ein. | Nur zum Rückgängigmachen. |
| `pm list packages \| grep -i clock` | Zeigt alle Apps mit „clock“ im Namen. | Nur, wenn der Paketname nicht passt. |
| `cmd package query-activities -a …` | Zeigt, welche Apps den Befehl annehmen. „No activities found“ heißt: keine App – dann ist eine alte Horologium-Version installiert. | Zur Kontrolle. |

Danach auf der Uhr testen, z. B. „Stell einen Timer auf 1 Minute“ und Horologium auswählen.

