#!/bin/sh
# Draws the playable world's scenes to PNG files in ./out (or the folder given as the first argument).
#   ./run.sh [out-folder] [scene-name-filter]
# Needs a display; on a machine without one, install xvfb and this uses it.
set -e
cd "$(dirname "$0")"
args="${1:-out} ${2:-}"
if [ -z "$DISPLAY" ] && command -v xvfb-run >/dev/null 2>&1; then
    exec xvfb-run -a -s "-screen 0 1600x1600x24" ../../gradlew -q -p . run --args="$args"
fi
exec ../../gradlew -q -p . run --args="$args"
