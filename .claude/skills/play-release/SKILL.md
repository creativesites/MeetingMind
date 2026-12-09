---
name: play-release
description: Build and verify the signed Play bundle (AAB) for closed testing or production. Use only when the founder asks for a store build.
disable-model-invocation: true
---
# Play bundle

Follow `agents/PLAY_STORE.md` (CI workflows `.github/workflows/release*.yml`, signing secrets, versionCode, the closed-testing flag, products and the paywall go-live checklist). Before production: `meetingmind.closedTestingAllAccess` must be false, and the Play `free-trial` offer must exist on `pro_yearly` (`docs/RELEASE_BILLING_SETUP.md`). Uploading is the founder's; never upload. Record the build in `agents/STATUS.md` → "Latest builds".
