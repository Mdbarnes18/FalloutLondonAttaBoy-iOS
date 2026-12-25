#!/usr/bin/env bash
set -euo pipefail
mkdir -p screens
wait_for_screen() {
  local path="$RUNNER_TEMP/$1.xml"
  for attempt in {1..12}; do
    if adb shell uiautomator dump /sdcard/window.xml &&
        adb exec-out cat /sdcard/window.xml > "$path" &&
        grep -Fq "$2" "$path"; then
      return 0
    fi
    sleep 1
  done
  adb exec-out screencap -p > "screens/$1-timeout.png"
  adb logcat -d -b crash
  return 1
}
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
  wait_for_screen "$flavor" "Riley"
  adb exec-out screencap -p > "screens/android-$flavor.png"
  if [ "$flavor" = tv ]; then
    adb shell input keyevent KEYCODE_DPAD_RIGHT
    sleep 1
    adb shell input keyevent KEYCODE_DPAD_CENTER
    wait_for_screen tv-map "REQUEST LOCAL"
    adb exec-out screencap -p > screens/android-tv-map.png
    adb shell input keyevent KEYCODE_BACK
    wait_for_screen tv-back "VITAL SIGNS"
  fi
  adb shell am force-stop "$id"
done
