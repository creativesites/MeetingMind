# agents/: the team's working files

| File | What it is for | Who updates it |
|---|---|---|
| `STATUS.md` | What is merged, what is open, what is blocked, what needs a decision | Anyone who finishes a task |
| `PRODUCT.md` | Founder decisions and product rules | CTO, when the founder decides something |
| `BACKEND.md` | Firebase, the Circles Worker, rules, secrets, deploy steps | Whoever changes the backend |
| `DEV_BUILDS.md` | How to build and publish a dev APK | Whoever changes the build |
| `PLAY_STORE.md` | How to build and upload the Play bundle | Whoever changes the release |
| `TESTING.md` | Test commands, the test phone, device checks | Anyone who changes how we test |
| `history/` | Frozen logs (the old status log). Search, never read whole | Nobody; add a new file when STATUS is pruned |

Procedures live in `.claude/skills/`, file-type rules in `.claude/rules/` (test gotchas: `.claude/rules/tests.md`).

Keep each file short. Replace out-of-date facts rather than adding a second version of them.

## Planning council

- **Mira** — independent third planner in the Codex session. Provides a separate product and engineering review of substantial proposals, checks them against MeetingMind's product rules and codebase, and reports recommendations, trade-offs, risks, and open decisions to the founder and CTO. Advisory role only; the CTO retains planning ownership, review, merge, and release coordination. Availability depends on the founder's access to this session.
