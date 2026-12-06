# Building the production AAB (Play Store)

For the founder, or a cloud Claude session building on the founder's behalf. Written 2026-12-03 for v59.
The secrets (upload keystore, passwords, store key, URLs) are never in this repository. The founder
hands them over separately; this file only names them.

## 1. What to build
- Branch `main`, the commit that sets the version you are releasing (v59: `versionCode = 59`,
  `versionName = "1.0-v59"` in `app/build.gradle.kts`). Play rejects a repeated `versionCode`.
- Check first: `git log -1`, the version lines in `app/build.gradle.kts`, and
  `meetingmind.closedTestingAllAccess=false` in `gradle.properties` (tiers on; `true` only for a
  closed-testing build).
- Build only from a clean checkout (`git status` empty). Never build from a working tree that holds
  someone's uncommitted work: it goes into the bundle.

## 2. Tools
- **JDK 21.** Not 27: JDK 27's `jlink` fails on the Android 36.1 platform (`JdkImageTransform`).
  Set `JAVA_HOME` to a JDK 21.
- **Android SDK:** `platforms;android-36.1`, `build-tools;36.0.0`, `platform-tools`. Point to it with
  `ANDROID_HOME` or `sdk.dir` in `local.properties`. (In the cloud environment: `/home/user/android-sdk`;
  it downloads from `dl.google.com`.)
- Gradle comes from the wrapper (9.3.1). In cloud sessions add `--no-configuration-cache`.
- Memory: give Gradle at least 4 GB (`-Dorg.gradle.jvmargs=-Xmx4096m`); R8 runs on the release build.

## 3. Values the release build needs
The build refuses to make a release without the first five (see `missingForPlayBundle` in
`app/build.gradle.kts`). Set them as environment variables (or the matching `local.properties` keys).

| Environment variable | `local.properties` key | What it is |
|---|---|---|
| `REVENUECAT_API_KEY` | `revenuecat.apiKey` | RevenueCat public Android SDK key, starts with `goog_` (never `test_`) |
| `GEMINI_PROXY_URL` | `gemini.proxyUrl` | `https://meetingmind-gemini.meetingmind.workers.dev` |
| `PRIVACY_POLICY_URL` | `legal.privacyPolicyUrl` | `https://meetingmind-legal.meetingmind.workers.dev/privacy` |
| `TERMS_OF_USE_URL` | `legal.termsOfUseUrl` | `https://meetingmind-legal.meetingmind.workers.dev/terms` |
| `CIRCLES_API_URL` | `circles.apiUrl` | Has a default (`https://meetingmind-circles.meetingmind.workers.dev`) |
| `KEYSTORE_PATH` | | Path to the upload keystore (`.jks`), **outside** the repository |
| `KEYSTORE_PASSWORD` | | The keystore's password |
| `KEY_PASSWORD` | | The password of the key `upload` inside it |

Optional: `DEEPSEEK_PROXY_URL`. Never set `SYSTEM_GEMINI_API_KEY` for a release: release bundles reach
Gemini only through the proxy, and a raw Google key in the bundle fails the check in step 4.

The keystore arrives base64-encoded (`KEYSTORE_BASE64`). Decode it to a temporary file outside the
repository and delete it afterwards.

## 4. Build
```sh
set -euo pipefail
export JAVA_HOME=/path/to/jdk-21
# export the values from section 3 (REVENUECAT_API_KEY, GEMINI_PROXY_URL, PRIVACY_POLICY_URL,
# TERMS_OF_USE_URL, KEYSTORE_PASSWORD, KEY_PASSWORD)
KS="$(mktemp -d)/upload.jks"
printf '%s' "$KEYSTORE_BASE64" | base64 -d > "$KS"     # macOS: base64 -D
export KEYSTORE_PATH="$KS"

./gradlew --no-daemon --no-configuration-cache -Dorg.gradle.jvmargs=-Xmx4096m :app:bundleRelease

rm -f "$KS"; unset KEYSTORE_BASE64 KEYSTORE_PASSWORD KEY_PASSWORD
```
Output: `app/build/outputs/bundle/release/app-release.aab`.

Then check it:
```sh
AAB=app/build/outputs/bundle/release/app-release.aab
# 1. No raw Google API key (release must use the proxy only). Expect no output.
unzip -p "$AAB" 'base/dex/*' | strings | grep -E 'AIzaSy[0-9A-Za-z_-]{33}|AQ\.[0-9A-Za-z_-]{20,}' || echo "OK: no raw Google key"
# 2. Signed with the upload key (expect "jar verified" and CN of the upload certificate).
jarsigner -verify -verbose:summary "$AAB" | tail -3
# 3. Right version.
unzip -p "$AAB" base/manifest/AndroidManifest.xml | strings | grep -i -m2 version || true
# 4. Google sign-in for Circles is in (the shrinker removed it from every bundle up to v60; app/src/main/res/raw/keep.xml
#    keeps it now). Expect a number of 1 or more. 0 means Circles says "Google sign-in isn't set up": do not upload.
unzip -p "$AAB" base/resources.pb | grep -ac default_web_client_id
```
Name it `MeetingMind-v59.aab`.

## 5. Handing the bundle back
The bundle is about 150 MB and carries the built-in public keys. Never commit it or push it to a branch.
- From a cloud session: attach it to a **draft** GitHub release
  (`gh release create aab-v59 --draft --title "MeetingMind Play bundle aab-v59" MeetingMind-v59.aab`).
  The founder downloads it, uploads it to Play, then **deletes the draft release**.
- On the Mac: it stays in `app/build/outputs/bundle/release/`.

## 6. Alternative: the GitHub Actions workflow
`.github/workflows/release-aab.yml` builds the same bundle on GitHub and attaches it to a draft release.
Trigger: push a tag `aab-v59` on the commit, or push a commit whose message contains `[build-aab]` to
`release/1.0-paid-launch`. It needs the repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_PASSWORD`, `GEMINI_PROXY_URL` and `REVENUECAT_API_KEY`.
**Note:** the workflow does not pass `PRIVACY_POLICY_URL` or `TERMS_OF_USE_URL`, which the release build
now requires, so it fails until those two are added as secrets and to the workflow's `env:`.

## 7. Before uploading to production
- Gemini proxy: put `free` back to the launch allowance. It is still on the closed-testing allowance
  (72000 audio seconds, 1200 actions). `cd server/gemini-proxy && npx wrangler secret put PLAN_ALLOWANCES`
  with `free` set to `{"audioSeconds":1800,"actions":30}` (keep the other plans as they are).
- Play Console Data safety: declare "Device or other IDs" (hashed; account management, security) for
  Circles account recovery, and add the same line to the privacy policy
  (`docs/CIRCLES_ACCOUNT_RECOVERY.md` section 4).
- Upload to the internal testing track first. Install from Play on a phone and check: the paywall shows
  on a fresh install, a purchase unlocks the plan, online AI answers, and Circles comes back after a
  reinstall.
