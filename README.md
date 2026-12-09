# Halo TV — a calm home screen for Google TV

A custom Android TV launcher inspired by the layout and motion of the "Nava TV" launch video:
one row of apps, a featured hero that follows your focus, a tinted aurora background that
shifts with each app's colour, a Store to choose what's on Home, remote-friendly search with an
on-screen keyboard, a Quick Settings panel with Day/Night appearance, and Live TV from your own
M3U playlist. All branding, artwork and text are original; app icons come from the apps installed
on your TV.

## Get the APK
Every push to `main` builds the APK and publishes it as a release named **Halo TV vX.Y.Z** (file `HaloTV-vX.Y.Z.apk`), marked Latest
. Bump `versionName` in `app/build.gradle.kts` for each new version.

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
`signing/halo-sideload.jks` is a throwaway key used only so updates install over each other.
Don't use it for anything published.

## Home button on every profile

Each Android profile runs its own copy of Halo. On first launch Halo shows a short card that opens Accessibility settings so you can turn on **Halo TV Home button** (once per profile). Optional shortcut for power users: `adb shell pm grant --user <id> com.halotv.home android.permission.WRITE_SECURE_SETTINGS` lets Halo switch the helper on itself.
