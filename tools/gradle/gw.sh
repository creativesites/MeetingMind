#!/usr/bin/env bash
# Token-light Gradle runner for agents.
#   tools/gradle/gw.sh <gradle args...>
#   e.g. tools/gradle/gw.sh :app:testDebugUnitTest --tests '*PaywallPolicyTest*'
# - One Gradle at a time per machine (flock), memory-safe flags.
# - Cloud sessions (CLAUDE_CODE_REMOTE=true) get the Central mirror and no configuration cache.
# - Full log goes to $MM_GRADLE_LOG (default build/gw-last.log); the console gets only
#   the BUILD line, compile errors and failed tests. Exit code mirrors the BUILD line.
set -uo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$PWD"   # run in the caller's checkout (worktrees have their own gradlew)
[ -x ./gradlew ] || cd "$root"
log="${MM_GRADLE_LOG:-$PWD/build/gw-last.log}"
mkdir -p "$(dirname "$log")"
lock="${TMPDIR:-/tmp}/meetingmind-gradle.lock"
workers="${MM_GRADLE_WORKERS:-2}"
args=(--no-daemon --max-workers="$workers" -Dorg.gradle.jvmargs="-Xmx3g -XX:MaxMetaspaceSize=1g")
if [ "${CLAUDE_CODE_REMOTE:-}" = "true" ]; then
  args+=(--no-configuration-cache --init-script "$root/tools/gradle/cloud-mirror.gradle")
fi
start=$(date +%s)
flock "$lock" ./gradlew "${args[@]}" "$@" >"$log" 2>&1
secs=$(( $(date +%s) - start ))
status=$(grep -E "^BUILD (SUCCESSFUL|FAILED)" "$log" | tail -1)
echo "${status:-BUILD ? (no result line)} (wall ${secs}s). Log: $log"
grep -E "^e: " "$log" | head -20
grep -E " > .* FAILED$" "$log" | head -30
res="$PWD/app/build/test-results"
if [ -d "$res" ] && [ -n "$(find "$res" -name '*.xml' -newermt "@$start" 2>/dev/null | head -1)" ]; then
  find "$res" -name '*.xml' -newermt "@$start" -print0 | xargs -0 cat | \
    grep -oE 'tests="[0-9]+"|failures="[0-9]+"|errors="[0-9]+"' | \
    awk -F'"' '/tests/{t+=$2}/failures/{f+=$2}/errors/{e+=$2} END{printf "Tests this run: %d, failures %d, errors %d\n",t,f,e}'
fi
case "$status" in *SUCCESSFUL*) exit 0;; *) exit 1;; esac
