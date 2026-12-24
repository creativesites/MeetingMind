# Work: audit, the ideal, and the way there

2026-12-24. Status: **findings. The plan that follows from them is `WORK_MASTER_PLAN_2026-12-24.md`, which replaces sections 4 to 6 and 8.**

Code audited: `claude/admiring-heisenberg-daf60a` at `a6381d24` (the newest Work, with the 3D rooms). It is 48 commits ahead of `main` and not merged. Paths below are under `app/src/main/java/com/craftflowtechnologies/meetingmind/` on that branch.

How it was checked: reading the code and earlier plans, looking at the recorded screenshots, and running six small tests for the worst problems (section 7). It was **not** run on a phone or against the live model, so nothing here judges how good Zuri's real answers are.

## 1. The verdict

Most of the parts exist. The loop that joins them does not.

Work should do one thing: *you put something in, Zuri understands it, files it, updates the project, and tells you what to do next.* Today that loop breaks at almost every join. Work has been redesigned five times (home, alive, ready, town, rooms), mostly on the surface, while the joins underneath stayed broken. More scenes will not fix it.

The five causes that matter most:

1. **The Zuri you meet in Work can't do anything.** The newest pages connect "Ask Zuri anything" to a read-only question box. The Zuri that can act is still in the app, on the old screens.
2. **Writing a note in a project does almost nothing.** Tasks, decisions and questions in typed notes are never picked up.
3. **There are two answers to "what are this project's tasks?"** Zuri and the page can disagree, because they look in different places.
4. **Pasting loses the original,** and puts other people's tasks under your name.
5. **You can't properly edit a task** in the new Work. The full task page exists but is not linked.

## 2. What you asked for, against what happens

| You want to | Today | State |
|---|---|---|
| Create notes in a project | Works | Good |
| Have Zuri understand them | Reads facts, steps, tools and ideas, only when you open the project, 8 notes at a time. Skips notes under 80 characters | Partial |
| Have tasks and decisions in notes picked up | Only from meetings and pastes | **Missing** |
| Have messy information cleaned up | A paste is split into pieces and the original is thrown away | **Harmful** |
| Tell Zuri to change something | The bar on new pages only answers | **Disconnected** |
| See a page that builds itself | Yes, from a fixed set of parts in a fixed order. You can't correct, move or add a part | Partial |
| Have pages with charts and tables | A second, separate page system has charts. Once made, those pages aren't listed on the new project page | Split |
| Know what to do today | Home shows what is late, not what is due today | Partial |
| Update a task properly | Done, nudge, and five preset dates | **Too thin** |
| Trust it | Good base: sources, Undo, confidential projects, the Watch / Propose / Handle dial | Good |

## 3. The findings

### A. Zuri is disconnected
- Ask bars on the new pages open `RoomAsk` (`feature/work/room/RoomRoutes.kt:812`), which calls `ScopedAsk`: one question, one answer, no follow-up, no actions. The acting assistant (`AssistantSheet` with `ZuriWorkTools`) is reachable from the old list, the old project screen and Prepare.
- Even the acting Zuri can't create a project, record a decision, risk or question, set a priority or reminder, clear a date, or make or change a page (`ai/assistant/Assistant.kt:27-73`). The approved plan says "one agent places everything, pages included".

### B. Typed notes are barely processed
- The note reader tells the model not to list tasks, decisions, risks or questions because "the app reads those separately" (`ai/work/KnowledgeReader.kt:78`). For typed notes, nothing else does.
- Reading starts when you open a project page, or after a paste is filed. Home shows old information until then.
- "Keep it moving" updates existing work only after meetings, and only from a 9,000-character excerpt (`ai/work/KeepItMoving.kt:52`), so much of a long meeting is not considered.

### C. Pasting loses things
- The page says "It is kept word for word". The original is never saved unless you choose "Keep as one note".
- "Keep as one note", and the split used when the AI is unavailable, both forget the project you were in.
- From a project's Add page, Record, Say it and Files also forget the project (`RoomRoutes.kt:935-960`).
- Pasting from home isn't compared with what a project already holds, so duplicates are likely.

### D. Two definitions of a project's tasks
- Meeting tasks are tied to the project through their note. Pasted, typed and Zuri-made tasks are tied through a list.
- Zuri's task list, project progress, Tidy, paste matching, agendas and page figures look only at the list, so they **miss meeting tasks**. Old project screens look only at the note, so they **miss everything else**. The new project page looks at both.

### E. Wrong owners and missing sources
- A pasted "Sam: write the script" links Sam but doesn't mark the task as Sam's (`core/agent/ChangeApplier.kt:132`). It appears under **You owe**. Changing an owner through Zuri has the same fault.
- Pasted tasks and decisions keep no link to their source, so the page says "No source is kept".
- Commitments and questions filed from a paste are stored as unreviewed, and some lists show only reviewed ones, so they vanish there.
- "Something you owe Sam", added on Sam's page, is saved without Sam and never appears on that page.

### F. Tasks can't be managed
- `PromisePage` has no rename, notes, priority, subtasks, reminder, repeat, project, delete or date picker. `feature/tasks/TaskPage.kt` has them, and no new Work page links to it.
- Ticking a task elsewhere doesn't refresh the home or project until you return to it.

### G. The dynamic page is split and rigid
- There are two systems: the automatic picture, and composed pages with charts.
- Facts match only on the exact label. "Launch date: 14 October" and "Release date: 21 October" are shown as two separate facts, with no warning.
- The reverse is also true: any later value under the same label is flagged as "Your notes disagree", even when it is plainly an update.
- Every project is told "No price or cost", whether or not price matters to it.

### H. Labels that aren't true
- "Rename, pause or delete" only renames. Work has no way to archive or delete a project.
- "Not decided" on a decision does nothing, and it comes back next visit.
- "Ask who should" opens Add a task.
- Open questions on the page can't be answered there.

### I. Old and new side by side
- The town, the old list, the old project screen, and old inbox, people, board and timeline screens are all live. Useful tools are divided between them.
- Home offers about 16 ways in. Tidy, the dial and Make a page are hidden under ⋯.

### J. The AI may have been off when you tested
- The v65 dev build was made with no AI keys or proxy address. Without a key typed into Settings, pasting falls back to splitting on headings and bullets, and notes aren't read.
- Onboarding pre-selects Internet mode, but the stored default without it is on-phone, which never uses the cloud. **Check this first:** it could explain much of "it never really worked", though not problems A to I.

## 4. How Work should work

### The promise
> **Put anything in. Your projects stay up to date. You always know what's next.**

### Three things to learn
1. **Today**: what needs you.
2. **Projects**: each one a page that keeps itself current.
3. **Zuri**: one bar, always at the bottom. Ask it or tell it. Paste, talk or attach there too.

People, decisions, promises and the board remain, as views inside a project and in search. They stop being separate places to learn. The 3D world becomes the picture at the top of Today and of each project. It shows state (a project that is late, or changed), but nobody needs it to find or do anything.

### One loop for everything
Notes, pastes, voice, files, meetings and chat all go through the same steps:

1. **Keep.** The original is saved whole, in the project, before anything else happens.
2. **Read.** Zuri reads it alongside what the project already holds: open tasks, decisions, facts, questions.
3. **Work out changes.** New tasks, finished tasks, moved dates, decisions, answers, facts. Each one carries the exact words it came from.
4. **Place.** The dial decides what is filed and what waits for you.
5. **Show.** The page updates, with one line: "From *Call with Acme*: 2 tasks added, launch moved to 21 October. Undo."

Three rules make this safe to leave running:
- **Reading twice never makes doubles.** Editing a note updates what came from it.
- **What you delete or correct stays that way.** Zuri doesn't bring it back.
- **Zuri never edits your words.** Cleaning up makes a tidy version beside the original.

### Example
You type into *Atlas*: "Spoke to Sam. API is done. Launch slips to the 21st because of the security review. Need to tell Acme. Do we still need SSO?"

A moment after you leave the note, Atlas shows:
- **Done?** "Finish the API". *Yes / No*
- **Launch date** 14 → 21 October, "because of the security review"
- **New task** Tell Acme about the new date
- **Open question** Do we still need SSO?

You typed one note and tapped once or twice.

### The project page
- **Fixed top, always in this order:** what's next, what needs you, what changed since you last looked.
- **Below, parts that suit the project.** Several dated facts make a timeline, several prices make a cost table, steps make a checklist, people make a who's-who.
- **It never rearranges itself under you.** A new part arrives at the bottom marked New, to keep or hide.
- **You're in charge of it.** Move, hide, pin, or correct any part. Or say it: "Add a budget table", "Put money first".
- **One system.** Today's composed pages become saved views on the project.

### Today
Late, due today, needs your answer, and waiting on others, in one short list. Tick, swipe to move, tap to open the full task. "Plan my day" fits it around your calendar.

## 5. The way there

Each stage is useful by itself. Don't start the next until its check passes on your phone.

### Stage 0: See the real thing
Build with the managed AI connected, and show one plain line in Work whenever AI is off, saying why. Merge the current Work branch so there is one version to fix.
**Check:** paste a real pile on your phone, and Zuri sorts it using the cloud.

### Stage 1: Stop the harm (bug fixes, no redesign)
- One shared answer for "tasks in this project", used everywhere (D).
- Save the original paste, and link every piece to it (C, E).
- Correct owners, and no more hidden items (E).
- Keep the project through every kind of Add (C).
- Open the full task page from every task (F).
- Make the labels true, and add archive and delete for projects (H).
- Refresh when tasks change (F).

**Check:** the first five tests in section 7 pass. Zuri, the page and the board give the same count.

### Stage 2: Reconnect Zuri
- Every bar opens the Zuri that can both answer and act, already knowing which project you're in, with follow-ups.
- Add the missing actions: create project, decision, question, risk, reminder, priority, change page.

**Check:** 20 everyday requests, such as "move the Acme call to Friday", done correctly from any page with the live model.

### Stage 3: The loop
- One reader for notes, pastes, files and meetings, running in the background shortly after you stop writing.
- The three safety rules above, plus fact names that match and "changed" told apart from "disagree".
- Whole meetings read, not an excerpt.

**Check:** the Atlas example works. Editing that note three times creates no doubles.

### Stage 4: Today and the living page
- Today as described, with reminders.
- The two page systems become one, with move, hide, pin, correct, and changes in words.

**Check:** someone who has never seen the app adds a note, finds their next task and corrects a fact without help.

### Stage 5: One Work
Move the remaining tools across, then remove the old list and old screens. Nothing goes until its replacement exists.
**Check:** every action on the old screens has a named home in the new one.

## 6. New features

**Worth adding, in this order**
1. **Since you were last here.** Reopen a project after two weeks and get three lines.
2. **Send to a project from any app,** plus a home-screen widget for quick notes. Most project information starts elsewhere.
3. **Trackers.** "Track every supplier quote" makes a table that fills itself from your notes.
4. **Brief my AI.** Copy a project's current state, with sources, into any other AI tool. Already designed, not built.
5. **Weekly review.** What moved, what is stuck, what to drop. This can grow from the Friday sweep.

**Not yet:** more 3D scenes, team features, and connections to Slack or Jira. Each multiplies whatever the loop does, so the loop has to be right first.

## 7. Tests run

Six tests, each stating what a person would expect, run on a simulated Android device against the audited code with a stand-in model. **All six failed**, which confirms the problems. The five existing paste tests passed in the same run.

| Expected | What happened |
|---|---|
| Sam's pasted task counts as Sam's | It counts as yours |
| The original paste is kept | No note was saved |
| A pasted task links to its source | No link |
| "Keep as one note" stays in the project | The project was dropped |
| Zuri counts both tasks in a project that has one pasted and one meeting task | Zuri counted 1. The old project query also counted 1, and it was the other task |
| "Launch date" and "Release date" with different dates are compared | Two separate facts, no warning |

The tests are in `docs/planning/work-audit/AuditProbeTest.kt.txt`. In Stage 1 they go next to `DropItInViewModelTest.kt`. The last one belongs to Stage 3.

Everything else in section 3 comes from reading the code. The full test suite was not run.

## 8. Decisions for the founder

1. **How much may Zuri do alone?** Suggested: file new things itself, marked New and with Undo; always ask before changing or closing something that exists. Today's default asks for everything, and the current rule is that nothing big applies without a tap.
2. **Should reading typed notes count against the monthly allowance?** Suggested: no, with a fair-use limit. People shouldn't hesitate to write a note. The cost per note needs measuring in Stage 0.
3. **May the old list and old project screens go,** once everything in them has moved? Suggested: yes.
4. **Pause new 3D work until Stage 3 is done?** Suggested: yes.
