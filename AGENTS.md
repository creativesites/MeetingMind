# Agent rules: MeetingMind

These rules apply to every agent working in this repository, human or AI. Keep this file short. Detail lives in `agents/`.

## Team and models

- **The CTO agent (the main session) plans, reviews and merges.** It does not do bulk work itself.
- **The Haiku-tier model is the project's default, for the CTO and every sub-agent.** Use another tier only when the founder asks for it for a specific task. Set it explicitly on every sub-agent call.
- Repo files never name a model version, per the commit-attribution rule. Say "Haiku-tier" if you must refer to it.
- Sub-agents run one focused task each, in their own git worktree, and report back in at most 200 words.

## Git

- Designated branch: `claude/meetingmind-mvp-planning-7dgowm`. Work there, commit there, push there.
- Other branches holding work: `ccr-5dc13c30-a5eqgv` (companion, Read to Me, moments), `ccr-4fc36d78-nhc3lx` (Circles), `ccr-e1f66026-rff3e0` (onboarding and billing; not yet compiled, build only when asked). Merge them in; do not rebase them.
- Merge, never rebase, on any shared branch. Never force-push, except to the `apk-downloads` publish branch (see `agents/DEV_BUILDS.md`).
- Before pushing: `git fetch`, then confirm the remote is an ancestor of HEAD, then `git push -u`.
- Commit messages: one focused message, a body where it helps, and only the `Claude-Session` trailer. No model names, no `Co-Authored-By` lines naming a model.
- Do not open pull requests unless asked.
- Worktrees: `git worktree add -b wt-<task> /home/user/mm-<task> <base>`. Copy `local.properties` into each. Remove when merged.

## Work discipline

- **Local Gradle runs are allowed** (founder decision, 2026-11-16; replaces the 2026-11-02 remote-only rule). Compile and run the tests that match your change before you commit. Run long suites in the background. Only one session runs Gradle at a time (8 GB Mac). Today that is the Learning session; other sessions ask it to run builds and tests (see `agents/TESTING.md`).
- **A real device is available:** the founder's Samsung Galaxy S20+ (SM-G985F), over wireless debugging (`adb`), on request: install builds, run the app, record the screen, read logs. See `agents/TESTING.md`. Never wipe its data or uninstall without asking.
- Read `agents/TESTING.md` before running tests. It lists the gotchas that already cost us time.
- Run the tests that match your change first. Run the full suite before the APK, not for every small change.
- Never weaken or delete a test to get green. Fix the cause, or report it.
- Before deleting, overwriting or publishing anything, look at it first.

## See your change running (founder decision, 2026-12-28)

- After changing anything a person sees, run it with `tools/sim/sim.sh` and look at the screenshots before you report it done. Environment setup and use: `agents/SIMULATOR.md`.
- Report what you opened and what you saw. A simulator pass does not count as a phone check.
- If the simulator cannot run or cannot show your change, say so and say why.

## Product rules that must not be broken

Full list: `agents/PRODUCT.md`. The short version:
- **Cloud first (founder decision, 2026-12-10).** MeetingMind is a cloud app. Every AI feature is designed, built, tested and judged on the cloud model. The phone's model is a backup for when there is no connection and for Free users who are out of allowance. Never design a feature around the phone's model, never offer a smaller on-phone version of a feature as a design option, and never hand a feature to the phone's model without telling the person. Older text that says local first, offline first or "Offline is the default" is struck out.
- Generic by default. Personal context only when the person turns it on.
- Experience first, notes after: a prominent button starts the experience its label names; "Write…" buttons are quiet.
- A devotional is never empty. The bundled reading is always the fallback.
- Every note gets its moment every time it is opened, including notes with no speech, typed notes, failed notes and sacred notes (founder decision, 2026-10-14). See `agents/PRODUCT.md`.
- Circle content lives on the server. Personal notes stay local.
- Learning is in the MVP (founder decision, 2026-11-16). Release 1 scope follows `design/learning-vertical-design-spec.md`: Learn, Library, Progress, Practice as a mode, Ask Learning. Exam prep is Release 2 and Teach-Back is 1.1; their code is kept but has no entry point.
- Learning runs on the Study design (`feature/learn/`, `design/study/`); the homes and study studio follow `design/learning-homes/` (approved 2026-12-02). Every Learning screen works in light and dark. Titles come from the note. Questions follow the subject's `SubjectStyle`, never template cards.

## Reporting

- Report facts with the command you ran and its result. Say what you could not verify, especially on a real device.
- Update `agents/STATUS.md` when you finish a task that changes what is merged, decided or blocked.
