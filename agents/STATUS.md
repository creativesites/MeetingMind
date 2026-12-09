# Status

Keep this file under 150 lines. It holds what is true **now**. When an entry is finished and nothing about it is open, cut it to one line under "Recently shipped", or remove it. Full history: `agents/history/` (search it, never read it whole) and `git log`.

Updated 2026-12-09. Version 53 (`1.0-v53`), Room schema 35. Shipping branch: `main`. This session's work: `ccr-105552cf-fosvl8`.

## Recently shipped (on `ccr-105552cf-fosvl8`, not checked on a phone)
- **Paywall, timing, 14-day trial** (2026-12-03): `feature/paywall/`, `core/billing/` (PaywallPolicy, PaywallGate, Trial, TrialReminder), onboarding offer, Horizon trial card. Rules: `docs/PAYWALL_TIMING.md`. Design: `design/paywall/`.
- **Work, alive** (2026-12-03): every Work screen rebuilt (`feature/work/alive/`). Data gaps: `docs/WORK_ALIVE_DATA.md`. Design: `design/work-alive/`.
- **Horizon home** (2026-12-02): the default home style, `feature/today/horizon/`. No screenshot test yet.
- **Learning homes and study studio** (2026-12-02): `feature/learn/`, design `design/learning-homes/`.
- **Personal v3, one space bar** (2026-12-02): `core/ui/SpaceBar.kt`, `feature/personal/`.
- **Meeting handoff to other apps** (2026-11-29): `docs/MEETING_HANDOFF.md`.

## Known test failures (full suite, 2026-12-03: 4981 tests, 12 fail, all pre-existing)
PrivacyNoCloudPath ×2, Gemini ×2, ProcessingScheduler, TranscriptToolEngine, MomentStage, ImportViewModel ×3, NoteEditorUnveilScreenshot, ProcessingScreenshot. Screenshot tests can hit `AppNotIdleException` at 4 workers under load; they pass at 2.

## Open, needs a founder decision
- `gradle.properties` has `meetingmind.closedTestingAllAccess=true`: every release build unlocks every tier. Turn off for production (`agents/PLAY_STORE.md`).
- Manifest asks for READ_CALENDAR, SCHEDULE_EXACT_ALARM and REQUEST_IGNORE_BATTERY_OPTIMIZATIONS; each needs a Play declaration, or drop the battery one.
- Should Work, Faith and Learning sub-screens carry the space bar (they have only a back arrow)?
- Are Setup and Pray with me meant to be dark in the light theme?
- Zuri on the paywall: confirm.
- Licensed Bible text sent to Gemini for Read to Me (options in `docs/DATA_SAFETY.md`).

## Open, needs work
- Billing: create the Play `free-trial` offer on `pro_yearly` (`docs/RELEASE_BILLING_SETUP.md`). Work Today has no trial card. Learning and Personal extras sell through `PREMIUM_ACTION`, not `Capability` gates. Paywall scrolls on 360-wide screens.
- Learning: warm-up answers not saved; Board opens the importer; quick-topic practice has no entry; "Making n%" shows "Making lesson…".
- Personal: pure-Kotlin labels are English only; Gratitude and Reflection are still Faith workflows.
- `searchHybrid` loads every embedding per query (`agents/CRASH_AUDIT.md`).
- Dead code: `WorkHeroCard`, `ScheduleAgendaRow`, `KeepCirclesOffer`, `ReadingPlanCard`, the old `ProjectScreen.kt` and `WorkPersonScreen.kt` tab bodies.
- Play: code-optimisation warning, fix by Feb 2027 (`agents/PLAY_STORE.md`). Play workflow watches branch `ccr-5e66b00c-btultn`.
- Circles: client migration to the Worker (V-0b3) and old-table removal (V-0b6).
- `MeetingHandoffTest` written, not yet run.

## Open, needs a phone (S20+)
- Everything above marked "not checked on a phone": paywall and trial reminder, Work alive, Horizon, Learning homes, Personal garden.
- Moments (First Keep, Unveil, no-speech), the devotional notification with the app closed, Read to Me (`docs/mvp/READ_TO_ME_DEVICE_CHECKLIST.md`), Circles create, join, invite and post, handoff to Zuri.

## Latest builds
- Dev APK: `MeetingMind-Dev-3b19f7b8.apk` on `apk-downloads` (2026-11-27). Older than everything above.
- Play bundle: v51 (2026-11-21), closed testing.
