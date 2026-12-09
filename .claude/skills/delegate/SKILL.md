---
name: delegate
description: Split a large MeetingMind change into worktree tasks for sub-agents and merge them back. Use when a task spans several screens or areas, or when AGENTS.md says the CTO should delegate bulk work.
---
# Delegate to worktree sub-agents

The main session plans, reviews and merges; workers do bulk edits.

1. **Plan the cut.** One task per area with no file overlap. Shared code (models, colours, strings) is built first, by you or one worker, and merged before the rest start.
2. **Worktree per task:**
   ```sh
   git worktree add -b wt-<task> /home/user/mm-<task> HEAD
   cp local.properties /home/user/mm-<task>/
   ```
3. **Spawn** with the Agent tool, `subagent_type: "worker"` (its model is set to the project's Haiku tier), in the background, several in one message. The brief holds: the worktree path, files to touch, what "done" means (tests to run), what is out of scope, the commit trailer. Point at files; do not paste them.
4. **Review** each report, then the diff (`git -C /home/user/mm-<task> diff HEAD~1 --stat`, then only the parts that matter).
5. **Merge, never rebase:** `git merge --no-ff wt-<task>`. Resolve conflicts by keeping both sides' intent.
6. **Verify** once after all merges with `android-test` (+ guards, + `screenshots` if UI).
7. **Clean up:** `git worktree remove /home/user/mm-<task> && git branch -d wt-<task>`.

Gradle runs one at a time across worktrees (the wrapper's lock), so parallel workers queue their builds; keep their test sets small.
