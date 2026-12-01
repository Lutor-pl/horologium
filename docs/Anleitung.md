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

---

## 1. Die App im Überblick

### Wecker

![Startseite](bilder/1_Wecker.png)

- **Oben** in Orange: wann der nächste Wecker klingelt („Wecker in 23 Std. 27 Min.“).
- **Kacheln:** Name, Uhrzeit, aktive Tage und Schalter.
- **Löschen:** Kachel nach links oder rechts wischen. Danach erscheint kurz „Rückgängig“.
- Gibt es noch keinen Wecker, steht oben die Überschrift „Wecker“:

![Ohne Wecker](bilder/1b_Wecker_leer.png)

### Wecker bearbeiten

![Wecker bearbeiten](bilder/2_Wecker_bearbeiten.png)

- Antippen der Uhrzeit oder **„Bearbeiten“** öffnet die Zeitauswahl. Sobald du etwas änderst, wird daraus **„Speichern“**.
- Die Zeilen im Einzelnen:

| Zeile | Was sie macht |
|---|---|
| Name | z. B. „Arbeit“ |
| Ton | Klingelton des Handys |
| Lautstärke | Untermenü mit Regler |
| Ansteigend | Startet leise, wird in 30 Sek. laut |
| Vibration | Antippen wechselt Sanft → Mittel → Stark |
| Schlummern | Antippen wechselt 5 / 9 / 10 / 15 Min. |
| Watch | Einstellungen für die Uhr |

### Klingelton

![Weckton](bilder/3_Weckton_Handy.png)

- Suche, eigene Audiodateien und alle Töne des Handys.
- Antippen spielt den Ton kurz vor und wählt ihn aus.

### Einstellungen für die Uhr

![Ton auf der Watch](bilder/4_Ton_Watch.png)

- Klingeln an/aus, Ansteigend und Vibration.
- Die Uhr nimmt **immer denselben Ton wie das Handy**. Er wird beim Speichern automatisch übertragen.
- Darunter: übertragene Töne auf der Uhr (mit Löschen) und „Auf der Watch anhören“.

### Klingeln auf der Uhr

![Klingel-Bildschirm](bilder/8_Watch_Klingeln_Bogen.png)

- Beim Klingeln erscheint auf der Uhr dieser Bildschirm: Name, Uhrzeit, großer **„Aus“**-Knopf und kleiner **„Schlummern“**-Knopf.
- Die Größen passen sich an jedes Display an.
- Zusätzlich gibt es eine Benachrichtigung mit beiden Knöpfen.
- **Wichtig:** Die Uhr klingelt **selbstständig**, auch ohne Handy. Sie hat eine eigene Kopie aller Wecker.

### Weitere Bereiche

![Übersicht](uebersicht-bereiche.png)

- **Weltzeit:** Karte mit Tag/Nacht-Grenze, Städteliste.
- **Timer:** Schnellwahl 1 / 5 / 10 / 15 Min. und eigene Zeiten über die Plus-Kachel. Läuft synchron auf Handy und Uhr.
- **Stoppuhr:** mit Runden.
- **Schlaf:** Schlafziel und Erinnerung (15 / 30 / 45 Min.).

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
   - die **Adresse dieser Seite**, z. B. `10.0.2.77:34291`. Damit verbindest du dich.
   - unter **„Neues Gerät koppeln“** eine Koppel-Adresse mit **anderem Port** und einen **6-stelligen Code**. Die brauchst du nur beim ersten Mal.

> Der Port ändert sich, wenn „Debugging über WLAN“ neu eingeschaltet wird. Schau ihn also jedes Mal nach.

---

## 5. Installation mit dem Skript

Am einfachsten geht es mit dem Skript `Installieren.command`. Es installiert Handy und Uhr nacheinander und setzt auf der Uhr automatisch alle nötigen Freigaben (siehe Abschnitt 7).

```
~/Downloads/Horologium/Installieren.command
```

Das Skript fragt dich Schritt für Schritt:
1. **Handy:** `u` für USB-Kabel, `w` für WLAN oder `s` zum Überspringen.
2. **Uhr:** Koppel-Adresse, Code und Verbindungs-Adresse. Lässt du das Feld leer, wird die Uhr übersprungen.

---

## 6. Installation von Hand – alle Befehle erklärt

Statt `IP:PORT` setzt du die Adresse von der Seite „Debugging über WLAN“ ein, z. B. `10.0.2.77:34291`.

### Verbinden

| Befehl | Was er bewirkt | Wann nötig |
|---|---|---|
| `adb pair IP:KOPPELPORT CODE` | Koppelt den Rechner mit der Uhr bzw. dem Handy (mit Adresse und Code aus „Neues Gerät koppeln“). | **Nur einmal** pro Rechner und Gerät. |
| `adb connect IP:PORT` | Baut die Verbindung auf. | **Jedes Mal**, wenn sich der Port geändert hat oder die Verbindung weg ist. |
| `adb devices` | Zeigt alle verbundenen Geräte. Das Gerät muss mit „device“ erscheinen. | Zur Kontrolle. |

### Installieren

| Befehl | Was er bewirkt | Wann nötig |
|---|---|---|
| `adb -d install -r Horologium-Handy.apk` | Installiert die Handy-App über das **USB-Kabel** (`-d`). `-r` ersetzt die alte Version und **behält alle Wecker und Einstellungen**. | Bei jeder neuen Handy-Version. |
| `adb -s IP:PORT install -r Horologium-Watch.apk` | Installiert die Uhr-App über WLAN auf genau dem Gerät `IP:PORT` (`-s`). | Bei jeder neuen Uhr-Version. |

### Freigaben auf der Uhr

| Befehl | Was er bewirkt | Nötig? |
|---|---|---|
| `adb -s IP:PORT shell pm grant com.lutor.horologium android.permission.POST_NOTIFICATIONS` | Erlaubt der App **Benachrichtigungen**. Ohne sie zeigt die Uhr beim Klingeln weder Karte noch Bildschirm, es läuft nur der Ton. | **Ja**, falls du die Abfrage in der App nicht mit „Zulassen“ bestätigt hast. |
| `adb -s IP:PORT shell appops set com.lutor.horologium USE_FULL_SCREEN_INTENT allow` | Erlaubt die **Vollbild-Benachrichtigung**. Damit darf der Wecker den Bildschirm übernehmen. Wear OS erteilt das selbst installierten Apps nicht. | **Ja** bei selbst installierter App. Bei Installation über Google Play nicht nötig. |
| `adb -s IP:PORT shell appops set com.lutor.horologium SYSTEM_ALERT_WINDOW allow` | Erlaubt **„Über anderen Apps anzeigen“**. Damit darf die App ihren Klingel-Bildschirm aus dem Hintergrund öffnen. | **Ja** bei selbst installierter App (auf der Pixel Watch 4 getestet). |

Die Freigaben bleiben bei Updates mit `install -r` erhalten. Neu setzen musst du sie nur, wenn die App deinstalliert wurde.

### Kontrolle

| Befehl | Was er bewirkt |
|---|---|
| `adb -d shell dumpsys package com.lutor.horologium \| grep versionCode` | Zeigt die installierte Version auf dem Handy. |
| `adb -s IP:PORT shell dumpsys package com.lutor.horologium \| grep -E "versionCode\|POST_NOTIFICATIONS"` | Zeigt Version und Benachrichtigungs-Erlaubnis auf der Uhr. |
| `adb -s IP:PORT shell appops get com.lutor.horologium` | Zeigt alle Freigaben der App auf der Uhr. |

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
| `device offline` / `not found` (Uhr) | Uhr-Display antippen, Port unter „Debugging über WLAN“ neu nachschauen und `adb connect IP:PORT` ausführen. |
| Uhr klingelt, aber kein Klingel-Bildschirm | Freigaben aus Abschnitt 6 setzen. |
| Nach dem Update ändert sich nichts | Version prüfen (Abschnitt 6, „Kontrolle“). Läuft noch die alte Version, die Installation wiederholen. |

**Protokoll der Uhr abholen** (direkt beim Klingeln ausführen):
```
adb -s IP:PORT logcat -d -v time > ~/Downloads/Horologium/watch-log.txt
```
`logcat -d` holt die letzten Minuten aus dem Speicher der Uhr. Das funktioniert auch, wenn die WLAN-Verbindung zwischendurch abgerissen ist.

**Welcher Bildschirm ist gerade vorne?**
```
adb -s IP:PORT shell dumpsys activity activities | grep -i topResumed
```
Steht dort `WearRingActivity`, ist der Klingel-Bildschirm von Horologium aktiv.

---

## 9. Updates

- Neue Version installieren: dieselben `install -r`-Befehle wie oben. Wecker, Einstellungen und Freigaben bleiben erhalten.
- Alle Versionen sind mit demselben Schlüssel signiert (CN=Horologium, O=Lutor, C=DE). Nur deshalb sind Updates ohne Datenverlust möglich.
- **Wechsel auf die Play-Version:** Google signiert mit einem eigenen Schlüssel. Deshalb die selbst installierte App vorher **einmal deinstallieren**.
