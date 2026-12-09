---
name: android-test
description: Compile the Android app and run its unit, Robolectric and guard tests with the token-light wrapper. Use before every commit that touches Kotlin or resources, and to check a failing test.
---
# Build and test

Always go through the wrapper. It serialises Gradle (one at a time), adds the cloud mirror, and prints only the result line, compile errors, failed tests and a test count. The full log is at `build/gw-last.log`; grep it, never cat it.

```sh
tools/gradle/gw.sh :app:compileDebugKotlin                                   # compile only
tools/gradle/gw.sh :app:testDebugUnitTest --tests '*PaywallPolicyTest*'      # one area
tools/gradle/gw.sh :app:testDebugUnitTest --tests '*Foo*' --tests '*ColorLiteralGuardTest*' --tests '*DesignSystemGuardTest*'
```

- Run it in the background (`run_in_background`) when it will take over a minute; you are notified when it ends.
- Judge by the `BUILD SUCCESSFUL` / `BUILD FAILED` line it prints, not by your own reading of the log.
- After UI changes, always add the two guard tests.
- Failures: open the test's XML in `app/build/test-results/testDebugUnitTest/` and grep for `<failure`, or grep the log for the test name. Read only the failing part.
- Full suite (`:app:testDebugUnitTest`, 15 to 20 min, ~5,000 tests): only before an APK or bundle, or when asked. Compare with "Known test failures" in `agents/STATUS.md`; those 12 are pre-existing.
- First cloud run downloads dependencies: if it fails with 429 from Maven, wait a minute and rerun.
- Test-writing gotchas load automatically from `.claude/rules/tests.md` when you open a test. Device checks: `agents/TESTING.md`.
