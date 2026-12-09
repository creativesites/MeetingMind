# Agent rules: MeetingMind

These rules apply to every agent working in this repository, human or AI. Keep this file short. Detail lives in `agents/`.

## Team and models

- **The CTO agent (the main session) plans, reviews and merges.** It does not do bulk work itself.
- **The Haiku-tier model is the project's default, for the CTO and every sub-agent.** Use another tier only when the founder asks for it for a specific task. Set it explicitly on every sub-agent call.
- Repo files never name a model version, per the commit-attribution rule. Say "Haiku-tier" if you must refer to it.
- Sub-agents run one focused task each, in their own git worktree, and report back in at most 200 words.

## Git

- Work, commit and push on the branch your session was assigned (cloud sessions name it at start). No branch named: ask. Older branches and what they hold: `agents/history/`.
- Merge, never rebase, on any shared branch. Never force-push, except to the `apk-downloads` publish branch (see `agents/DEV_BUILDS.md`).
- Before pushing: `git fetch`, then confirm the remote is an ancestor of HEAD, then `git push -u`.
- Commit messages: one focused message, a body where it helps, and only the `Claude-Session` trailer. No model names, no `Co-Authored-By` lines naming a model.
- Do not open pull requests unless asked.
- Worktrees and delegation: the `delegate` skill. Commit and push steps: the `ship` skill.

## Work discipline

- **Gradle runs locally** (founder decision, 2026-11-16) through `tools/gradle/gw.sh` (the `android-test` skill): one Gradle at a time per machine, memory-safe flags, a short summary instead of the full log. On the founder's 8 GB Mac only one session builds; others ask it (see `agents/TESTING.md`).
- **A real device is available:** the founder's Samsung Galaxy S20+ (SM-G985F), over wireless debugging (`adb`), on request: install builds, run the app, record the screen, read logs. See `agents/TESTING.md`. Never wipe its data or uninstall without asking.
- Run the tests that match your change first. Run the full suite before the APK, not for every small change.
- Never weaken or delete a test to get green. Fix the cause, or report it.
- Before deleting, overwriting or publishing anything, look at it first.

## Context discipline (keeps sessions fast and cheap)

- Load detail only when needed: skills in `.claude/skills/` (procedures), path rules in `.claude/rules/` (load when you touch matching files), docs in `docs/` (index: `docs/README.md`).
- Never read a whole large file: `agents/history/`, `docs/AI_ARCHITECTURE.md`, `docs/PLAN_*`, and Kotlin files over 1,000 lines. Grep for the symbol, then read that range.
- Never print a full Gradle log or test XML; the wrapper summarises them.
- Hand broad searches and bulk edits to sub-agents; keep their reports short.
- Keep this file and `agents/STATUS.md` short: replace facts, do not append second versions.

## Product rules that must not be broken

Full list: `agents/PRODUCT.md`. The short version:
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
