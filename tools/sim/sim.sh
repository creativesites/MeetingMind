#!/usr/bin/env bash
# Run MeetingMind in apksim, Google's experimental Android simulator, on an x86_64 Linux machine
# with no emulator. Read agents/SIMULATOR.md first: it says what this can and cannot prove.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
# The Android CLI, its downloads and the app's data live here, outside the repository.
SIM_HOME="${SIM_HOME:-$HOME/.cache/meetingmind-sim}"
PKG=com.craftflowtechnologies.meetingmind.dev
APK="$ROOT/app/build/outputs/apk/debug/app-x86_64-debug.apk"
CLI="$SIM_HOME/.local/bin/android"
RUN="$SIM_HOME/.apksim/run/$PKG"
LOG="$SIM_HOME/app.log"

droid() {
  HOME="$SIM_HOME" ANDROID_CLI_APKSIM=1 LIBGL_ALWAYS_SOFTWARE=1 "$CLI" --no-metrics apksim -- "$@" \
    2> >(grep -v '^Picked up' >&2)
}
running() { [ -S "$RUN/control.sock" ] && droid input "$PKG" state >/dev/null 2>&1; }
need_running() { running || { echo "The app isn't running (it may have exited: see '$0 log'). Start it with: $0 start" >&2; exit 3; }; }

setup() {
  [ "$(uname -sm)" = "Linux x86_64" ] || { echo "Linux x86_64 only." >&2; exit 2; }
  local sudo=""; [ "$(id -u)" = 0 ] || sudo=sudo
  local libs="libegl1 libegl-mesa0 libgles1 libgles2 libgl1-mesa-dri"
  # shellcheck disable=SC2086
  dpkg -s $libs >/dev/null 2>&1 || { $sudo apt-get update -q && $sudo apt-get install -y -q $libs; }
  if [ ! -x "$CLI" ]; then
    mkdir -p "$(dirname "$CLI")"
    curl -fsSL https://dl.google.com/android/cli/latest/linux_x86_64/android -o "$CLI"
    chmod +x "$CLI"
  fi
  echo "Ready. The first 'start' downloads apksim itself (about 320 MB)."
}

build() { (cd "$ROOT" && ./gradlew :app:assembleDebug -Pmeetingmind.sim=true --console=plain -q); ls -l "$APK"; }

start() {
  [ -x "$CLI" ] || { echo "Run '$0 setup' first." >&2; exit 2; }
  [ -f "$APK" ] || { echo "Run '$0 build' first." >&2; exit 2; }
  if running; then stop; fi
  HOME="$SIM_HOME" ANDROID_CLI_APKSIM=1 LIBGL_ALWAYS_SOFTWARE=1 nohup "$CLI" --no-metrics apksim -- \
    "$APK" --headless --renderer gpu --timeout "${SIM_TIMEOUT:-3600}" "$@" >"$LOG" 2>&1 &
  for _ in $(seq 1 180); do
    sleep 2
    if running; then sleep "${SIM_SETTLE:-20}"; echo "Running. Log: $LOG"; return; fi
  done
  echo "The app did not start. Last lines of $LOG:" >&2; tail -20 "$LOG" >&2; exit 1
}

stop() { running && droid ctl "$PKG" quit >/dev/null || true; sleep 3; }

# Every action waits SIM_WAIT seconds afterwards: without a GPU the app is slow to redraw.
# Without a window, a screen that nothing has captured can ignore touches, so capture one first.
frame() { droid screenshot "$PKG" "$SIM_HOME/frame.png" >/dev/null 2>&1; }
act() { need_running; frame; droid input "$PKG" "$@" >/dev/null; sleep "${SIM_WAIT:-8}"; }

shot() { need_running; droid screenshot "$PKG" "$(realpath -m "${1:?usage: shot FILE.png}")"; }

# Walks a fresh install through onboarding to Home. Positions are for the default phone profile,
# and will need updating when onboarding changes.
onboard() {
  # Get started, companion, spaces, Open note, Make it mine, how it thinks, Look around first.
  for y in 2137 2282 2282 1676 2282 2282 2313; do SIM_WAIT=20 act tap 540 "$y" >/dev/null; done
  echo "Onboarding done. Take a screenshot to confirm you are on Home."
}

cmd="${1:-help}"; shift || true
case "$cmd" in
  setup) setup ;;
  build) build ;;
  start) start "$@" ;;
  stop) stop ;;
  shot) shot "$@" ;;
  tap) act tap "$@" ;;
  swipe) act swipe "$@" ;;
  text) act text "$@" ;;
  key) act key "$@" ;;
  onboard) onboard ;;
  views) need_running; droid ctl "$PKG" dump-views ;;
  log) cat "$LOG" ;;
  *) echo "usage: $0 setup | build | start [--fresh] | stop | onboard | shot FILE | tap X Y | swipe X1 Y1 X2 Y2 [MS] | text WORDS | key BACK | views | log" ;;
esac
