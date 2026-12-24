#!/usr/bin/env bash
set -euo pipefail
mkdir -p screens
# Both product flavors run on an isolated emulator with synthetic data.
for flavor in mobile tv; do
  id=com.falloutlondon.companion
  rotation=0
  if [ "$flavor" = tv ]; then
    id="$id.tv"
    rotation=1
    adb shell wm size 1080x1920
    adb shell wm density 240
  fi
  adb shell settings put system accelerometer_rotation 0
  adb shell settings put system user_rotation "$rotation"
  adb install -r "Apps/Android/app/build/outputs/apk/$flavor/debug/app-$flavor-debug.apk"
  adb shell am start -W -n "$id/com.falloutlondon.companion.MainActivity" --ez offlineDemo true
  sleep 6
  adb shell uiautomator dump /sdcard/window.xml
  adb exec-out cat /sdcard/window.xml > "$RUNNER_TEMP/$flavor.xml"
  grep -Fq 'VITAL SIGNS' "$RUNNER_TEMP/$flavor.xml" || { adb logcat -d -b crash; exit 1; }
  adb exec-out screencap -p > "screens/android-$flavor.png"
  if [ "$flavor" = tv ]; then
    adb shell input keyevent KEYCODE_DPAD_RIGHT
    sleep 1
    adb shell input keyevent KEYCODE_DPAD_CENTER
    sleep 3
    adb shell uiautomator dump /sdcard/window.xml
    adb exec-out cat /sdcard/window.xml > "$RUNNER_TEMP/tv-map.xml"
    adb exec-out screencap -p > screens/android-tv-map.png
    grep -Fq 'REQUEST LOCAL' "$RUNNER_TEMP/tv-map.xml" || { cat "$RUNNER_TEMP/tv-map.xml"; exit 1; }
    adb shell input keyevent KEYCODE_BACK
    sleep 2
    adb shell uiautomator dump /sdcard/window.xml
    adb exec-out cat /sdcard/window.xml > "$RUNNER_TEMP/tv-back.xml"
    grep -Fq 'VITAL SIGNS' "$RUNNER_TEMP/tv-back.xml"
  fi
  adb shell am force-stop "$id"
done
