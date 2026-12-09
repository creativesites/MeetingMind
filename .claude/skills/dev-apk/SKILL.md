---
name: dev-apk
description: Build the debug APK, scan it for leaked keys, and publish it to the apk-downloads branch for the founder's phone. Use when asked for a dev build, an APK, or a download link.
disable-model-invocation: true
---
# Dev APK

Follow `agents/DEV_BUILDS.md` exactly (build, mandatory key scan, publish to `apk-downloads`, the only branch that may be force-pushed). Build with the wrapper:

```sh
tools/gradle/gw.sh :app:assembleDebug
```

Before it: the full unit suite (see `android-test`), compared with "Known test failures" in `agents/STATUS.md`. Debug builds that should use online transcription need `GEMINI_PROXY_URL=https://meetingmind-gemini.meetingmind.workers.dev`. Afterwards, update "Latest builds" in `agents/STATUS.md`.
