---
paths:
  - "app/src/test/**"
---
# Test rules (loaded when you touch tests)

Run tests with the `android-test` skill. Never weaken or delete a test to get green; fix the cause or report it.

Known gotchas (each cost real time):
1. **Paused looper.** A wait on `Dispatchers.IO` posting back to main times out. In the wait loop call `ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)`.
2. **Companion never idle.** Wrap content showing a companion in `CompositionLocalProvider(LocalCompanionReducedMotion provides true, LocalCompanionForceCanvas provides true)`.
3. **Shared DataStore.** `GeminiCredentialStore` is process-wide. A test that saves a Gemini key clears it in teardown.
4. **Built-in key.** "No AI set up" tests set `GeminiCredentialStore.systemKey = null` in setup and restore it after.
5. **Packaged assets.** `ClassicDevotionals.useForTest` bypasses the real load; keep `ClassicsAssetLoadTest`.
6. **Dates.** Pin the clock in any test or golden that depends on today.
7. **Passes alone, fails in the suite:** shared state (3, 4). Run it with its neighbours before calling it flaky.
8. `matchParentSize` is a `BoxScope` member, not a top-level import. Backtick test names cannot contain `:`.
9. Screenshot tests can throw `AppNotIdleException` under load at 4 workers; rerun at 2 before chasing.
