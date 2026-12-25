#!/usr/bin/env bash
# Run in a private virtual display, using only the built-in offline sample.
set -euo pipefail
export SKIKO_RENDER_API=SOFTWARE
export APPIMAGE_EXTRACT_AND_RUN=1
export XDG_DATA_HOME="$RUNNER_TEMP/demo-data"
mkdir -p "$GITHUB_WORKSPACE/screens"
screens="$GITHUB_WORKSPACE/screens"
"$1" --demo >"$RUNNER_TEMP/companion.log" 2>&1 &
pid=$!
cleanup() {
  kill "$pid" 2>/dev/null || true
  cat "$RUNNER_TEMP/companion.log"
}
trap cleanup EXIT
window=$(timeout 45 xdotool search --sync --onlyvisible --name '^Fallout Companion$' | head -n 1)
sleep 4
xdotool windowmove "$window" 0 0
names=(stat map items radio quests data)
for size in 1060x765 390x790; do
  width=${size%x*}
  height=${size#*x}
  xdotool windowsize "$window" "$width" "$height"
  sleep 1
  for i in "${!names[@]}"; do
    xdotool mousemove --window "$window" $(((2*i+1)*width/12)) $((height-32)) click 1
    sleep 1
    kill -0 "$pid"
    import -window "$window" "$screens/$size-${names[$i]}.png"
    if [ "${names[$i]}" = map ]; then
      xdotool mousemove --window "$window" 120 195 click 1
      sleep 1
      import -window "$window" "$screens/local-$size.png"
      xdotool mousemove --window "$window" 48 195 click 1
      sleep 1
    fi
  done
  xdotool mousemove --window "$window" $((width-55)) 27 click 1
  sleep 1
  import -window "$window" "$screens/$size-settings.png"
  # Each destination must render different content, excluding navigation.
  count=$(for f in "$screens/$size-"*.png; do
      convert "$f" -crop "$((width-20))x$((height-200))+10+88" +repage -format '%#\n' info:
    done | sort -u | wc -l)
  test "$count" = 7 || { echo "Only $count distinct views at $size"; exit 1; }
done
if grep -E 'Exception in thread|Error was captured|NoClassDefFoundError|UnsatisfiedLinkError' "$RUNNER_TEMP/companion.log"; then
  exit 1
fi
echo "AppImage displayed the six tabs and settings at two sizes."
