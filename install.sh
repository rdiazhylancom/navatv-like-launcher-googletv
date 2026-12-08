#!/usr/bin/env bash
# Installs Halo TV on a Google TV over Wireless debugging and makes it the home screen.
# Usage: ./install.sh <tv-ip>:<port> [path/to/HaloTV.apk]
set -euo pipefail
TARGET="${1:?Usage: ./install.sh <tv-ip>:<port> [apk]}"
APK="${2:-HaloTV.apk}"
PKG=com.halotv.home

adb connect "$TARGET"
adb -s "$TARGET" install -r "$APK"

# 1. Ask Android to prefer Halo TV for the HOME intent.
adb -s "$TARGET" shell cmd package set-home-activity --user 0 "$PKG/.MainActivity" || true

# 2. Turn on the Home-button helper (appends to any services already enabled).
CUR=$(adb -s "$TARGET" shell settings get secure enabled_accessibility_services | tr -d '\r')
SVC="$PKG/$PKG.HomeKeyService"
if [[ "$CUR" != *"$SVC"* ]]; then
  if [[ -z "$CUR" || "$CUR" == "null" ]]; then NEW="$SVC"; else NEW="$CUR:$SVC"; fi
  adb -s "$TARGET" shell settings put secure enabled_accessibility_services "$NEW"
fi
adb -s "$TARGET" shell settings put secure accessibility_enabled 1
adb -s "$TARGET" shell cmd appops set "$PKG" AUTO_START allow || true
# Lets Halo turn its Home-button helper back on by itself after updates.
adb -s "$TARGET" shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS || true

# 3. Open it.
adb -s "$TARGET" shell am start -n "$PKG/.MainActivity"
echo "Done. Press Home on the remote to check that Halo TV opens."
