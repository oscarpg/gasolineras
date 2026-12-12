#!/usr/bin/env bash
# Takes the Google Play screenshots with live prices: runs StoreScreenshots on a running emulator
# once per language and pulls the PNGs into android/store-screenshots/<language>/.
#
# Needs an emulator with a 16:9 screen (e.g. Pixel 2 profile, 1080×1920, API 33+) and a network that
# reaches the MITECO price service (it does not answer from GitHub's runners). From android/:
#   ./gradlew assembleDebug assembleDebugAndroidTest && bash scripts/store-screenshots.sh
# Then frame them: node play/graphics/render.mjs store-screenshots
set -euo pipefail
cd "$(dirname "$0")/.."

APP=es.gasolineras.debug
RUNNER="$APP.test/androidx.test.runner.AndroidJUnitRunner"
TEST=es.gasolineras.screenshots.StoreScreenshots

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell pm grant "$APP" android.permission.ACCESS_FINE_LOCATION
adb shell pm grant "$APP" android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant "$APP" android.permission.POST_NOTIFICATIONS || true

# Puerta del Sol, Madrid (longitude first), repeated so location requests always get a fresh fix.
(while true; do adb emu geo fix -3.7038 40.4168 > /dev/null 2>&1; sleep 2; done) &
GEO_PID=$!
trap 'kill $GEO_PID 2> /dev/null || true' EXIT

# Clean status bar: fixed time, full battery and signal, no notifications.
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" > /dev/null; }
demo enter
demo clock -e hhmm 1000
demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4
demo network -e mobile show -e datatype none -e level 4
demo notifications -e visible false

for lang in es en; do
  adb shell pm clear "$APP"
  adb shell pm grant "$APP" android.permission.ACCESS_FINE_LOCATION
  adb shell pm grant "$APP" android.permission.ACCESS_COARSE_LOCATION
  adb shell cmd locale set-app-locales "$APP" --locales "$lang"
  out="$(adb shell am instrument -w -e class "$TEST" -e storeScreenshots "$lang" "$RUNNER")"
  echo "$out"
  echo "$out" | grep -q "^OK (1 test)" || { echo "::error::Screenshot run failed for $lang"; exit 1; }
  mkdir -p "store-screenshots/$lang"
  for f in $(adb shell run-as "$APP" ls files/store-screenshots | tr -d '\r'); do
    adb exec-out run-as "$APP" cat "files/store-screenshots/$f" > "store-screenshots/$lang/$f"
  done
  ls -l "store-screenshots/$lang"
done
