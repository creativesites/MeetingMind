# Testing

> [!NOTE]
> **Local Gradle runs are allowed** (founder decision, 2026-11-16). Run the tests that match your change before committing.
>
> **One build runner (founder decision, 2026-11-16).** This Mac has 8 GB of RAM, so only one session runs Gradle: the Learning session ("MeetingMind Learning premium UX redesign"). Other sessions never start Gradle. Message that session with the exact tasks or test classes, and it queues them, runs them one at a time, and reports back. Use these memory-safe flags: `./gradlew --no-daemon -Dorg.gradle.jvmargs="-Xmx3g -XX:MaxMetaspaceSize=1g" -Pkotlin.compiler.execution.strategy=in-process --max-workers=2 <task>`.

## Commands
- Use `tools/gradle/gw.sh <tasks>` (how-to: `.claude/skills/android-test/SKILL.md`). It locks, sets memory-safe flags, adds the cloud mirror in cloud sessions, and prints a summary; the full log is `build/gw-last.log`.
- Screenshots (Roborazzi): `.claude/skills/screenshots/SKILL.md`.
- Results: `app/build/test-results/testDebugUnitTest/*.xml`. Count failures there; the console summary can hide them.

## Known gotchas
The list lives in `.claude/rules/tests.md` (loaded automatically when an agent edits a test). Add new gotchas there.

## The test phone
- Samsung Galaxy S20+ (SM-G985F, Android 13), connected over wireless debugging when the founder turns it on. Debug builds install as `com.craftflowtechnologies.meetingmind.dev`, beside the founder's own app, with their own data. Find it with `adb mdns services` or `adb devices -l`; if it is not listed, ask for the IP and port shown under Developer options > Wireless debugging, then `adb connect <ip>:<port>`.
- Install: `./gradlew --no-daemon -q installDebug` (or `adb install -r app/build/outputs/apk/debug/*.apk`). Never `adb uninstall` or clear app data without asking: it holds the founder's notes.
- Screen: `adb exec-out screencap -p > shot.png`; record with `adb shell screenrecord --time-limit 60 /sdcard/mm.mp4` then `adb pull`. Logs: `adb logcat -d | grep -i meetingmind`.

## Device checks (unit tests cannot cover these)
- Moments: First Keep on a note that just finished; Unveil on opening a note from the Notes list.
- Devotional notification at the set time with the app closed.
- Read to Me: `docs/mvp/READ_TO_ME_DEVICE_CHECKLIST.md`.
- Circles: create, join, invite, post, after the Worker and rules are deployed.
