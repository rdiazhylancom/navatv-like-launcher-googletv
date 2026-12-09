# Halo TV — a calm home screen for Google TV Devices (not tested or setup for TVs...yet but give it a try if you are brave.  Use at your own risk). 

A custom Android TV launcher inspired by the layout and motion of the "Nava TV" launch video:
one row of round app icons, a featured hero that follows your focus, a calm background, a glass
weather widget, remote-friendly search with an on-screen keyboard, a Quick Settings panel with
Day/Night appearance and background picker, and Live TV from your own M3U playlist. All branding,
artwork and text are original; app icons come from the apps installed on your TV.

## Screenshots

| Day | Night |
| --- | --- |
| ![Halo TV home in Day mode](docs/screenshots/home-day.jpg) | ![Halo TV home in Night mode](docs/screenshots/home-night.jpg) |
| **Quick Settings** | **Search** |
| ![Quick Settings panel](docs/screenshots/quick-settings.jpg) | ![Search with on-screen keyboard](docs/screenshots/search-keyboard.jpg) |
| **Live TV** | **Backgrounds** |
| ![Live TV row](docs/screenshots/live-tv.jpg) | ![Background picker](docs/screenshots/background-picker.jpg) |
| **Add channels** | |
| ![Add channels from the iptv-org directory or your own m3u8 link](docs/screenshots/add-channels.jpg) | |

## Get the APK
Every push to `main` builds the APK and publishes it as a release named **Halo TV vX.Y.Z** (file `HaloTV-vX.Y.Z.apk`), marked Latest
. Bump `versionName` in `app/build.gradle.kts` for each new version.


## Install by downloading the latest APK and running.
## OR
## Install (Wireless debugging)
1. On the TV: Settings → System → About → press **Android TV OS build** 7 times to unlock Developer options.
2. Settings → System → Developer options → turn on **Wireless debugging**. Note the IP and port.
   The first time, choose **Pair device with pairing code** and run `adb pair <ip>:<pair-port> <code>` on your computer.
3. On your computer (with `adb` installed): `./install.sh <ip>:<port> HaloTV.apk`

The script installs the app, asks Android to use it as home, enables the **Halo TV Home button**
accessibility helper (so the remote's Home button opens Halo TV on Google TV builds that keep the stock
launcher), and opens it.

### Undo
`adb shell cmd package set-home-activity --user 0 com.google.android.apps.tv.launcherx/.MainActivity`
then `adb uninstall com.halotv.home`.

## Using it
| Remote | What it does |
| --- | --- |
| Arrows | Move focus; the hero and background follow the focused app |
| OK | Open app (shows a tinted launch card first) |
| Up to the top bar | Home · Store · Search · Settings |
| Menu | Toggle Quick Settings |
| Back | Close panels / return Home |
| Live TV: ↑ ↓ / OK / Back | Change channel / pause / exit |

Set a playlist from Quick Settings → Playlist, or over adb:
`adb shell am start -n com.halotv.home/.MainActivity --es playlist "https://example.com/list.m3u"`

## Signing
Don't use it for anything published.

## Home button on every profile

Google TV profiles share one copy of Halo, and Halo keeps its settings separately for each profile.
The first time a profile opens Halo, a short card opens Accessibility settings so you can turn on
**Halo TV Home button**; that lets the remote's Home button open Halo. Optional shortcut for power users:
`adb shell pm grant com.halotv.home android.permission.WRITE_SECURE_SETTINGS` lets Halo switch the helper on itself.

## Building and signing

Release APKs are built by GitHub Actions and signed with a private key stored as repository secrets (`HALO_KEYSTORE_B64`, `HALO_KEYSTORE_PASSWORD`). Forks and local builds fall back to the debug key, so you can build your own copy freely; an APK signed with a different key can't update the official one in place.
