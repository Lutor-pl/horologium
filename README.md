# Horologium

🇩🇪 [Deutsche Version](README.de.md)

**Alarms, world clock, timer, stopwatch and sleep – for Android phones and Wear OS watches, synced in both directions.**

Developed by **Lutor** · © 2026 Lutor

![Overview](docs/uebersicht-bereiche.png)

▶ **[Try the preview in your browser](https://lutor-pl.github.io/horologium/web/demo.html)** – phone app, watch app and watch face in the new design, with made-up alarms. Source: [`web/demo.html`](web/demo.html)

📖 **[Detailed guide with pictures, installation and all ADB commands](docs/Anleitung.md)** (German)

## Features

**Alarms**
- Alarms with name, weekdays, snooze, alarm sound (a sound from the phone or your own audio file) and volume
- *Gradual*: the sound (and on the watch also the vibration) starts quietly and gets stronger
- Vibration gentle / medium / strong – tap to change the strength
- The watch always uses the same sound as the phone; it is transferred when you save. Transferred sounds can be previewed and deleted on the watch
- Alarm tiles in a rounded group, swipe sideways to delete (with "Undo")
- Editing in a sheet that slides up from the bottom; submenus (sound, volume, watch) slide in from the right
- New alarms take over sound, volume and "Gradual" from the last alarm
- Daylight saving time is handled automatically

**Sync phone ⇄ watch**
- Runs automatically in the background (Wear Data Layer) – the newer change wins
- Set an alarm on the watch → it appears on the phone right away, and the other way round
- The watch rings on its own, even without the phone nearby
- Dismissing or snoozing on one device stops the other one too
- Notices only when something goes wrong

**Timer & stopwatch** (same design, different function)
- Flat ring with a thin edge, three buttons in the same layout
- Timer: quick picks 1 / 5 / 10 / 15 min plus your own times; runs in sync on phone and watch
- Stopwatch: laps as tiles, fastest and slowest lap marked
- **Watch:** timer picker as symmetric tiles (1/5/10/15 min + your own times), running timer and stopwatch with a 5–60 bezel around the edge, in ambient mode only outlined minutes (only while timer/stopwatch are running – otherwise the watch face, saves battery)

**Sleep**
- Sleep goal and a reminder 15 / 30 / 45 min before bedtime (phone and watch)

**World clock**
- Built-in world map (works offline) with the day/night line and the times of your cities
- Home city in yellow, your own location as a red dot (the location button zooms to it)
- City list: sortable, swipe sideways to delete

**Design**
- Material 3, Red Hat Display font, grouped rounded tiles
- Light & dark on the phone, **Dynamic Color** (system colour from Android), otherwise blue
- Watch: large "Dismiss" button and a red "Snooze" that follows the round edge
- Made for the Galaxy Z Fold 8 (cover and inner screen) and any other format
- Language follows the device (German, English, Polish, French, Spanish, Italian, Turkish)
- **Voice commands** on phone **and watch**: Gemini can set alarms, start timers, show them, dismiss and snooze (`SET_ALARM`, `SET_TIMER`, `SHOW_ALARMS`, `SHOW_TIMERS`, `DISMISS_*`, `SNOOZE_ALARM`). On the watch, choose Horologium when asked which app to use; the Google Clock must stay enabled there.

## Installation

> Step by step with an explanation of every command: **[docs/Anleitung.md](docs/Anleitung.md)** (German). On the watch, a self-installed app needs three permissions granted via ADB (sections 6–7).

In the commands, replace **`YOUR-IP-ADDRESS`** and **`PORT`** with the values from the device's *Wireless debugging* page. Replace **`YOUR-FOLDER`** with the folder that holds the APKs (for example `~/Downloads`).

### Phone (USB cable)
1. Samsung: turn off *Settings → Security and privacy → Auto Blocker*, then enable **USB debugging** in the developer options.
2. Install:
   ```
   adb -d install -r YOUR-FOLDER/Horologium-Handy.apk
   ```
3. Open Horologium and allow notifications.

### Watch (Pixel Watch / Wear OS)
1. On the watch: *Settings → System → About → Versions* → tap **Build number** 7 times.
2. *Settings → Developer options* → enable **ADB debugging** and **Wireless debugging**. Watch and computer on the same Wi-Fi.
3. Pair once (*Wireless debugging → Pair new device*), then connect and install:
   ```
   adb pair YOUR-IP-ADDRESS:PAIRING-PORT CODE
   adb connect YOUR-IP-ADDRESS:PORT
   adb -s YOUR-IP-ADDRESS:PORT install -r YOUR-FOLDER/Horologium-Watch.apk
   ```
4. Permissions for the ringing screen (only for a self-installed app, once):
   ```
   adb -s YOUR-IP-ADDRESS:PORT shell pm grant com.lutor.horologium android.permission.POST_NOTIFICATIONS
   adb -s YOUR-IP-ADDRESS:PORT shell appops set com.lutor.horologium USE_FULL_SCREEN_INTENT allow
   adb -s YOUR-IP-ADDRESS:PORT shell appops set com.lutor.horologium SYSTEM_ALERT_WINDOW allow
   ```

### Watch face (optional)
A separate watch face package in the Watch Face Format – big time, date, two arcs at the top and bottom with progress bars, a round tile below the time and pulsing seconds. Install it like the watch app (watch already connected, see above):
```
adb -s YOUR-IP-ADDRESS:PORT install -r YOUR-FOLDER/Horologium-Zifferblatt.apk
```
Then on the watch: press and hold the current watch face, swipe to **Horologium** (or *Add watch face* → Horologium) and tap it. Via **Edit** you choose the accent colour, the colour of the time and what the arcs and the tile show (e.g. heart rate, steps, battery, sunrise/sunset).

### Check the version
```
adb -d shell dumpsys package com.lutor.horologium | grep versionCode
adb -s YOUR-IP-ADDRESS:PORT shell dumpsys package com.lutor.horologium | grep versionCode
```

### Updates
Install new versions over the old one with `install -r` – alarms, settings and permissions are kept (same package name `com.lutor.horologium`, same signing key, increasing version number).

### Voice commands (Gemini) and other clock apps
Gemini sends "Set an alarm" or "Set a timer" to the app that accepts the command. **On the phone** you can disable the Samsung Clock, then Gemini uses Horologium directly. **On the watch**, however, the Google Clock must stay enabled (see below). **Move your alarms to Horologium first!**

**Phone (Samsung Clock):**
```
adb -d shell pm disable-user --user 0 com.sec.android.app.clockpackage
```
Undo: `adb -d shell pm enable com.sec.android.app.clockpackage`

**Watch (Pixel Watch / Wear OS) – how Gemini works with Horologium:**

Gemini on the watch **only works while the Google Clock is enabled**. If it is disabled, Gemini answers "I can't do that, please use the app". If it is enabled, there are two apps for timers and alarms. Gemini then asks **"Which app should I use?"** – choose **Horologium** there.

This is how we got it working (watch connected via ADB). **The order matters:** first disable the Google Clock, then enable it again, then restart Gemini.

1. **Disable** the Google Clock:
   ```
   adb -s YOUR-IP-ADDRESS:PORT shell pm disable-user --user 0 com.google.android.deskclock
   ```
2. **Enable** the Google Clock again:
   ```
   adb -s YOUR-IP-ADDRESS:PORT shell pm enable com.google.android.deskclock
   ```
3. **Restart Gemini** so it detects the clock apps again:
   ```
   adb -s YOUR-IP-ADDRESS:PORT shell am force-stop com.google.android.wearable.assistant
   ```
4. Ask Gemini on the watch, e.g. "Set a timer for 1 minute" → when asked "Which app?", choose **Horologium**. The same for "Set an alarm for 7 am" (alarms and timers are asked separately).
5. The alarm ends up in Horologium and is synced with the phone; the timer runs on both devices.

The Google Clock stays **enabled** afterwards.

> **Important:** Do **not** leave the Google Clock disabled on the watch – otherwise Gemini won't set any timers or alarms at all. Turn off or delete old alarms in the Google Clock so nothing rings twice in the morning.
>
> **Stopwatch via Gemini** only works with the Google stopwatch: Android has no general stopwatch command that other apps could accept.

**How we found out:** First we disabled the Google Clock on the watch and added voice commands to Horologium. Shortly after, Gemini worked once, but after restarting the watch it stopped ("I can't"). The log (`logcat`) showed that Gemini checks with the Google Clock first and gives up if it is missing. After disabling and re-enabling the Google Clock and then restarting Gemini, Gemini asked which app to use – and with Horologium it worked.

Back to the old state (Google Clock disabled) – **not recommended**, Gemini won't work then:
```
adb -s YOUR-IP-ADDRESS:PORT shell pm disable-user --user 0 com.google.android.deskclock
```

If the clock app has a different name on your device, find the package name like this:
```
adb -s YOUR-IP-ADDRESS:PORT shell pm list packages | grep -i clock
```

**Check which app accepts the command:**
```
adb -s YOUR-IP-ADDRESS:PORT shell cmd package query-activities -a android.intent.action.SET_TIMER
adb -s YOUR-IP-ADDRESS:PORT shell cmd package query-activities -a android.intent.action.SET_ALARM
```
On the phone (Samsung Clock disabled) only `com.lutor.horologium` (`VoiceActivity`) should appear. On the watch, with the Google Clock enabled, two apps appear: the Google Clock and `com.lutor.horologium` (`WearVoiceActivity`) – that is correct. For the phone, write `-d` instead of `-s YOUR-IP-ADDRESS:PORT`.

## Building

Requirements: JDK 17+, Android SDK (platform 36).

```
./gradlew :mobile:assembleRelease :wear:assembleRelease     # APKs
./gradlew :mobile:bundleRelease :wear:bundleRelease         # AABs for Google Play
```

Signing: `keystore.properties` in the project folder (is **not** checked in):
```
storeFile=/path/to/horologium-release.jks
storePassword=…
keyAlias=horologium
keyPassword=…
```

### Automatic build (GitHub Actions)
Create these under *Settings → Secrets and variables → Actions*:
`SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS` (= `horologium`), `SIGNING_KEY_PASSWORD`.
After that, every push builds both APKs (*Actions → Artifacts*). A tag like `v1.0` creates a release with the APKs.

## Project structure

| Module | Contents |
|---|---|
| `shared` | Data model, storage, alarm triggering (sound, vibration, gradual), timer/stopwatch, sync, sleep reminder, translations |
| `mobile` | Phone app (Jetpack Compose, Material 3, built-in world map) – min. Android 8.0 |
| `wear` | Watch app (Compose for Wear OS) – min. Wear OS 3 |

## Sources & licences
- Map data: [Natural Earth](https://www.naturalearthdata.com) (public domain)
- Font: [Red Hat Display](https://github.com/RedHatOfficial/RedHatFont) – SIL Open Font License 1.1 (`licenses/RedHatDisplay-OFL.txt`)

© 2026 Lutor. All rights reserved.
