#!/usr/bin/env bash
# Sets up a Linux container to build MeetingMind: Android SDK, local.properties and a Maven mirror.
# Safe to run again. See agents/SIMULATOR.md.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SDK="${ANDROID_HOME:-/opt/android-sdk}"
TOOLS=https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
MANAGER="$SDK/cmdline-tools/latest/bin/sdkmanager"

[ "$(uname -s)" = Linux ] || { echo "Linux only." >&2; exit 2; }
command -v javac >/dev/null || { echo "A JDK (17 or newer) is needed: apt-get install -y openjdk-21-jdk-headless" >&2; exit 2; }
command -v unzip >/dev/null || { echo "Install unzip first." >&2; exit 2; }

if [ ! -x "$MANAGER" ]; then
  tmp="$(mktemp -d)"
  curl -fsSL "$TOOLS" -o "$tmp/tools.zip"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  mkdir -p "$SDK/cmdline-tools"
  mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -rf "$tmp"
fi

# Accepts Google's Android SDK licences, which a build requires.
yes | "$MANAGER" --sdk_root="$SDK" --licenses >/dev/null 2>&1 || true
"$MANAGER" --sdk_root="$SDK" "platform-tools" "platforms;android-36.1" "build-tools;36.0.0" >/dev/null

[ -f "$ROOT/local.properties" ] || echo "sdk.dir=$SDK" > "$ROOT/local.properties"

# Cloud containers are often rate-limited by Maven Central (HTTP 429): use Google's mirror of it.
mirror="$HOME/.gradle/init.d/mirror.gradle"
if [ ! -f "$mirror" ]; then
  mkdir -p "$(dirname "$mirror")"
  cat > "$mirror" <<'GRADLE'
def m = 'https://maven-central.storage-download.googleapis.com/maven2/'
beforeSettings { s ->
    s.pluginManagement.repositories { maven { url = m } ; google(); gradlePluginPortal() }
}
settingsEvaluated { s ->
    s.pluginManagement.repositories.removeIf { it.name == 'MavenRepo' }
    s.dependencyResolutionManagement.repositories.removeIf { it.name == 'MavenRepo' }
    s.dependencyResolutionManagement.repositories.maven { url = m }
}
allprojects {
    tasks.withType(Test).configureEach {
        systemProperty 'robolectric.dependency.repo.url', 'https://maven-central.storage-download.googleapis.com/maven2'
        systemProperty 'robolectric.dependency.repo.id', 'gcs'
    }
}
GRADLE
fi

echo "Android SDK ready at $SDK."
