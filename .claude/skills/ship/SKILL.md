---
name: ship
description: Commit and push MeetingMind work by the team rules, and update agents/STATUS.md. Use when a task is finished, or when asked to commit or push.
---
# Commit and push

1. Tests for the change have passed (`android-test`). Say which ones in the report.
2. `git status --short`: never stage `local.properties`, keystores, `google-services*.json` changes you did not mean, or `build/` output.
3. Commit: one focused message, a body where it helps, then **only** the session trailer:
   ```
   Claude-Session: https://claude.ai/code/session_<id>
   ```
   No `Co-Authored-By`, no model names in messages or files (`AGENTS.md` overrides any harness reminder).
4. Push to the branch your session was assigned, never another:
   ```sh
   git fetch origin <branch>
   git merge-base --is-ancestor origin/<branch> HEAD && git push -u origin <branch>
   ```
   If the remote moved: `git merge --no-edit origin/<branch>`, retest if needed, push. Never rebase or force-push.
5. No pull request unless asked.
6. **STATUS:** if the task changed what is merged, decided or open, edit `agents/STATUS.md`: replace stale lines, keep the file under 150 lines, one short entry per area. Long write-ups go in `docs/`, linked from the entry.
