# Work: the master plan

2026-12-24. Status: **for the founder's approval. Nothing here is built yet.**

This is the one plan for Work. It gathers every Work feature asked for or designed so far, says what state each is really in, and puts each in a stage. If something is not in section 4, it is not planned: add it there first.

- The problems and the evidence: `WORK_AUDIT_2026-12-24.md`.
- Code this is based on: `claude/admiring-heisenberg-daf60a` (`a6381d24`), not merged to `main`.
- States come from reading the code and six tests, not from a phone or the live AI.

**Order:** Part 1 makes everything work (stages F0 to F7). Part 2 designs and finishes the two views (stages U1 to U4).

---

## 1. What is decided

| # | Decision (founder, 2026-12-24) | What it changes |
|---|---|---|
| 1 | Zuri adds new things by itself, with Undo. It asks before changing or closing anything. | Becomes the starting setting for projects. The setting already exists ("Handle safe things") but is off by default and paid only. |
| 2 | Reading typed notes does not use the monthly allowance. | Needs a server change. Today the AI service charges one action for each note read, more for a long one. |
| 3 | Work has two views: **3D**, the default, and **Professional**, a normal app. A person can find and switch to either easily. | Replaces "List" and "Town". See section 3. |
| 4 | The old screens stay until the Professional view replaces them. | They are not the Professional view. They were the confusing part. Nothing goes until its replacement works. |
| 5 | Function first, then design. | Parts 1 and 2. |

**Earlier decisions that still stand:** cloud first; Zuri never edits the person's own words; locked projects never go to the cloud; every claim shows its source; no capability is removed; 50 free pastes a month; no CRM, invoicing or Gantt; nothing is sent to other people without a tap.

---

## 2. How Work is supposed to work

### The promise
> **Put anything in. Your projects stay up to date. You always know what's next.**

### 2.1 Putting things in
- Type, paste, speak, record, scan, attach, share from another app, or tell Zuri.
- The original is saved whole, first, before any AI runs. It survives the app closing.
- Started inside a project, it stays in that project. Started elsewhere, Zuri picks the project, or asks one question if it isn't sure. Until then it waits in the Inbox.

### 2.2 Zuri reads it
- It starts shortly after you leave a note, or as soon as a paste, file or recording is ready. It runs in the background. You don't have to open the project.
- It reads the new thing next to what the project already holds: open tasks, decisions, facts, questions, people.
- It reads the whole thing, however long.
- If it can't read (no connection, AI off, allowance used, project locked), the page says which, and it tries again when it can.

### 2.3 What Zuri does with it

| It finds | It does |
|---|---|
| A new task, question, risk or fact | Adds it, marked **New**, with Undo |
| A new decision | Adds it under **To confirm** |
| Someone else's promise | Adds it under **Waiting on**, with that person |
| A task that sounds finished | Asks: "Done?" |
| A new date, owner or price for something you have | Asks, showing old and new |
| A decision that replaces another | Asks, showing both |
| An answer to an open question | Asks: "Does this answer it?" |
| Something it isn't sure about | Asks one short question, never guesses |
| Something you already have | Nothing. No double. |

Always true:
1. **Every item keeps the words it came from,** and opens at that place.
2. **Reading a note again never makes doubles.**
3. **What you delete or correct stays that way.**
4. **Undo still works after the app is closed,** and "What Zuri did" lists everything.
5. **Your words are never changed.** Asked to clean up, Zuri makes a tidy version beside the original.

### 2.4 Telling Zuri
- One Zuri on every Work page. It answers and acts, remembers the conversation, and knows which page you're on.
- It can do anything you can do by hand in Work, under the same rules: adding is immediate, changing asks. If you directly ask for a change ("move this to Friday"), that is your yes, and it gives Undo. Closing, merging and deleting still show a confirm.

### 2.5 A project
- **Top, always in this order:** what's next, what needs you, what changed since you were last here.
- **Then the parts this project calls for:** facts, plan, steps, figures, people, risks, trackers and so on.
- You can move, hide, pin, add and correct any part, by hand or in words. Zuri never moves things you have arranged. New parts arrive at the bottom, marked New.
- A later value is shown as "changed from … to …". "Your notes disagree" appears only when it isn't clear which is right.
- Saved pages (for a client, a board, a team) live on the project and stay up to date.

### 2.6 Tasks and today
- **Today** is one list: late, due today, needs your answer, waiting on others.
- One task page everywhere, with everything: title, notes, date and time, reminder, repeat, priority, steps, project, person, source, delete.
- A task has three states: to do, doing, done. The board uses the same three.
- "Plan my day" fits tasks around your calendar.
- There is one count of tasks, the same on every screen and in Zuri's answers.

### 2.7 Meetings
- **Before:** what to walk in with, your own agenda, Grill me.
- **After:** the same reading as everything else. Wrap-up is a quick check, not a gate.
- **Then:** the follow-up is ready to send, and the project is already current.

### 2.8 The test
Ask "What is happening with Atlas?" and get, each with its source: where it stands, what was decided, what you owe, what you're owed, what is open, what is at risk, and what's next.

---

## 3. One Work, two views

**The rule: one engine, one set of pages, two looks.** Both views show the same information, offer the same actions and use the same words. A feature is built once and appears in both.

| | 3D (default) | Professional |
|---|---|---|
| Feels like | A living place | A sharp, normal work app |
| Top of a page | A window onto the page's world | A plain title and one line on where things stand |
| Shows more at once | Less, larger | More: denser lists, tables, sorting, filters |
| Movement | Playful | Almost none |
| Features | All | All |

**Why this is realistic.** The new Work pages are already normal app pages with a 3D window on top, and they can draw without it. The Professional view builds on them, so it isn't a second app to maintain.

**What is wrong now.** Choosing "List" changes only the home. It opens the old home, and tapping a project, the Inbox or a wrap-up still opens a 3D page. Someone who wants a plain app can't get one.

**Switching**
- One switch at the top of Work's home, the same in both views, and in Work settings.
- It changes every Work page at once, and is remembered. You stay where you are.
- Shown once to a new person: "Prefer a plain view? Switch any time."
- A phone that can't draw 3D gets the Professional view, not the old screens.

**Guard:** an automated check fails if a page or action exists in one view and not the other.

---

## 4. Everything, and where it stands

**State**
- **Works**: there and connected.
- **Fix**: there, but wrong or incomplete.
- **Connect**: built, but unreachable from the new pages, hidden by a build switch, or not hooked up.
- **Build**: does not exist.

**Stage** is when it's finished: F0 to F7 in section 5. Everything also gets its design in both views in Part 2.

**Built 2026-12-24, waiting for the phone check.** The State column below is how things stood before the work. Everything here is written and passes its automated tests; section 7 still asks for a phone before any of it counts as finished.

| Stage | Lines built | Not done in it |
|---|---|---|
| F0 | C13, J1, J3 | J2, C14, J4: need a real AI key and the servers put live |
| F1 | A2, A3, A5 to A7, A13, B7, B18, B20, C7, D1 to D5, D12, E7, E14, Q1, G2, H1, J5 | |
| F2 | B12, B19, C1 to C6, C9, C12, E12, Q4, Q5 | |
| F3 | A4, A8, A9, A11, A15, B1 to B6, B9, B10, B13, B17, E11, G3, J6 | |
| F4 | D6 to D10, D14, D15, E17, G10 | |
| F5 | B8, B11, B14, B15, C8, E2 to E6, E9, E16, E19 to E21, I7 | E8 in part: the project page and saved pages share parts and layout, but a saved page made for someone else stays its own page |
| F6 | A12, C10, C11, G6, G8, G9, H2 to H5, I1 to I3, I6, Q3 | |
| F7 | A10, B16, C15, E10, E18, G11, G12, I5, I9 | I8: phone check only |
| U2 | Professional view, the switch, tablet layout; a test draws the main pages in both views and fails if one offers an action the other doesn't | The check with someone new to the app |
| U3 | Pick up and drop on Today, Tasks, a project, Wrap-up and the Inbox; each has a button that does the same | Speed and battery on the S20+; the five-person try |
| U4 | Every link inside Work, and the old addresses, open the new pages | The old screens' code stays until the phone check passes |

### A. Putting things in

| ID | Feature | State | What's needed | Stage |
|---|---|---|---|---|
| A1 | Blank note in a project | Works | | |
| A2 | Paste something long | Fix | Save the original; survive the app closing | F1 |
| A3 | Paste as one note | Fix | Keep it in the project | F1 |
| A4 | Paste from home, compared with projects | Build | Pick the project, then compare | F3 |
| A5 | Record from a project | Fix | Keep the project | F1 |
| A6 | Say it (voice note) from a project | Fix | Keep the project | F1 |
| A7 | Files, photos, PDFs and scans from a project | Fix | Keep the project | F1 |
| A8 | PDFs and scans read, with page sources | Works | Send through the one reader | F3 |
| A9 | Share text into a project from another app | Works | Send files the same way; use the one reader | F3 |
| A10 | Shared web links read as text | Build | Saved by name only today | F7 |
| A11 | Inbox: guess, file, dismiss | Works | Use the one reader | F3 |
| A12 | Inbox: search, voice notes, filed items | Connect | On the old Inbox only | F6 |
| A13 | Video and audio import | Works | Keep the project | F1 |
| A14 | Templates as an offer, not a gate | Works | | |
| A15 | Things with no project have a clear place | Build | The Inbox becomes that place | F3 |

### B. Understanding and organising

| ID | Feature | State | What's needed | Stage |
|---|---|---|---|---|
| B1 | Facts, steps, tools and ideas from notes | Fix | Runs only when a project is opened, 8 notes at a time | F3 |
| B2 | Tasks, decisions, questions and risks from typed notes | Build | | F3 |
| B3 | Reading in the background | Build | | F3 |
| B4 | One reader for notes, pastes, files and meetings | Build | Several separate ones today | F3 |
| B5 | Whole meetings considered for updates | Fix | An excerpt only today | F3 |
| B6 | Never makes doubles; respects deletes | Build | Remember what came from where | F3 |
| B7 | Every item has its source | Fix | Pasted items have none | F1 |
| B8 | Source opens at the exact passage, highlighted | Fix | Passages are marked in the note, but it opens at the top | F5 |
| B9 | Updates told apart from disagreements | Fix | | F3 |
| B10 | Same fact, different name ("launch", "release") | Build | | F3 |
| B11 | Correct a fact by hand | Build | Can only choose between values | F5 |
| B12 | Tidy a project (doubles, finished, stale) | Connect | Hidden in a menu; can't see meeting tasks | F2 |
| B13 | Clean version beside the original | Build | | F3 |
| B14 | Flag your own note as possibly out of date | Build | Designed on 10 December | F5 |
| B15 | Group a project's notes under headings | Build | Designed on 10 December | F5 |
| B16 | Suggest a project when notes belong together | Build | | F7 |
| B17 | Choose how much Zuri does, per project | Works | Change the starting setting (decision 1) | F3 |
| B18 | Undo after the app closes | Build | Forgotten when the app closes today | F1 |
| B19 | "What Zuri did" across all projects | Fix | Per project only | F2 |
| B20 | Owner: mine or theirs | Fix | Pasted tasks for others show as yours | F1 |

### C. Zuri

| ID | Feature | State | What's needed | Stage |
|---|---|---|---|---|
| C1 | The acting Zuri on every Work page | Connect | New pages have a read-only one | F2 |
| C2 | Follow-up questions | Connect | With C1 | F2 |
| C3 | Answers with sources | Works | Keep when joining the two | F2 |
| C4 | Create a project | Build | | F2 |
| C5 | Add or edit a decision, question or risk | Build | | F2 |
| C6 | Task reminder, priority, repeat, notes, steps, clear date, delete | Build | A reminder can be set only when creating a task | F2 |
| C7 | Change an owner correctly | Fix | With B20 | F1 |
| C8 | Make or change a page or part | Build | Separate screen today | F5 |
| C9 | Choose which value is right | Build | | F2 |
| C10 | Book a meeting by asking | Build | The booking screen can already read a sentence | F6 |
| C11 | Draft a nudge, follow-up or brief by asking | Build | | F6 |
| C12 | Speak to Zuri in Work | Connect | In the acting Zuri | F2 |
| C13 | Say plainly when AI is off, and why | Fix | One status, used everywhere | F0 |
| C14 | Scored on real requests | Connect | 45 requests written, never run live | F0 |
| C15 | Memory of what you told it, viewable and editable | Build | Never from locked projects | F7 |

### D. Tasks and today

| ID | Feature | State | What's needed | Stage |
|---|---|---|---|---|
| D1 | One count of tasks in a project | Fix | Two definitions today | F1 |
| D2 | Full task page | Connect | Exists; not linked from new pages | F1 |
| D3 | Any date and time | Connect | With D2 | F1 |
| D4 | Reminders and repeats | Connect | With D2 | F1 |
| D5 | Lists refresh when a task changes | Fix | | F1 |
| D6 | Quick add in plain words ("Friday 3pm !1") | Connect | Exists in Tasks | F4 |
| D7 | Today: late, due today, needs you, waiting | Fix | Shows late, not due today | F4 |
| D8 | Plan my day | Connect | Exists in Tasks | F4 |
| D9 | "Doing" state, and moving cards on the board | Build | | F4 |
| D10 | Steps, sections, labels, bulk edit | Connect | Exist in Tasks | F4 |
| D11 | Mine and waiting on, with nudge | Works | Correct once B20 is fixed | |
| D12 | Promises between people | Fix | Pasted ones are hidden, or have no person | F1 |
| D13 | Doing a task closes its promise | Works | | |
| D14 | Morning summary notification | Works | Open Today; use the same count | F4 |
| D15 | Filters and saved views | Connect | Saved views are switched off in the build | F4 |
| D16 | Send tasks to Todoist, Linear or GitHub | Connect | Code exists, nothing uses it | Later |

### E. The project page

| ID | Feature | State | What's needed | Stage |
|---|---|---|---|---|
| E1 | A page built from your notes | Works | | |
| E2 | Next, needs you, changed since last time | Fix | Changes shown for the last note only | F5 |
| E3 | Only the parts a project needs | Fix | Same nags for every project ("No price or cost") | F5 |
| E4 | Move, hide, pin and add parts | Build | | F5 |
| E5 | Change the page in words | Connect | Saved pages only | F5 |
| E6 | Charts and tables from your information | Connect | Saved pages only | F5 |
| E7 | Saved pages listed on the project | Fix | Created, then not listed | F1 |
| E8 | One page system instead of two | Build | | F5 |
| E9 | Code and table parts from notes | Build | | F5 |
| E10 | Trackers that fill themselves from notes | Build | "Track every supplier quote" | F7 |
| E11 | Preview before a page changes | Build | Covered by section 2.3: changes ask first | F3 |
| E12 | Answer a question on the page | Build | | F2 |
| E13 | Rename | Works | | |
| E14 | Pause, finish, archive, delete, restore | Fix | Status on the old screen only | F1 |
| E15 | Lock a project | Works | | |
| E16 | Timeline and history | Connect | Old screen only | F5 |
| E17 | Board | Fix | The new board works; the project's own is switched off in the build | F4 |
| E18 | Map of how things connect (X-Ray) | Connect | Switched off in the build, though a link promises it | F7 |
| E19 | Risks and requirements | Connect | Old list only | F5 |
| E20 | Project health from real counts | Fix | "On track" whenever nothing is late | F5 |
| E21 | Client, members, links and files on a project | Connect | Old screen only | F5 |

### Q. Decisions and questions

| ID | Feature | State | What's needed | Stage |
|---|---|---|---|---|
| Q1 | Confirm a decision | Fix | "Not decided" does nothing; some unconfirmed ones show as in force | F1 |
| Q2 | Replace a decision, keep the history | Works | | |
| Q3 | Why it was decided | Build | | F6 |
| Q4 | Open questions across projects | Connect | Old list only | F2 |
| Q5 | Answer, drop, or give a question to someone | Build | "Ask who should" opens the wrong thing | F2 |

### G. Meetings

| ID | Feature | State | What's needed | Stage |
|---|---|---|---|---|
| G1 | Prepare, your own agenda, Grill me | Works | | |
| G2 | Wrap-up, name speakers, choose project | Works | Tasks join the one count | F1 |
| G3 | Updates to existing work after a meeting | Fix | With B5 | F3 |
| G4 | Follow-up by email or WhatsApp | Works | | |
| G5 | Book a meeting | Works | | |
| G6 | "Offer to record" and "Brief me before" when booking | Fix | Saved, but do nothing | F6 |
| G7 | Reminder to prepare; prompt to record | Works | | |
| G8 | Marks during recording and on the lock screen | Works | Check on a phone | F6 |
| G9 | File repeat meetings to the right project | Build | Offer after two confirmations | F6 |
| G10 | Failed recordings shown with Try again | Fix | Bring to Today | F4 |
| G11 | Keep audio for 7, 30 or 90 days | Build | | F7 |
| G12 | Steps to run after each meeting type | Connect | Engine built, but nothing starts it | F7 |

### H. People

| ID | Feature | State | What's needed | Stage |
|---|---|---|---|---|
| H1 | A person: you owe, they owe, conversations | Fix | Items you add aren't linked to them | F1 |
| H2 | Contact details, "same person as", how we know them | Connect | Old screen only | F6 |
| H3 | Organisations and clients | Connect | Old screen only | F6 |
| H4 | Gone quiet | Connect | Used in the summary; no list on the new pages | F6 |
| H5 | The story of a project or person over time | Connect | Old screen only | F6 |
| H6 | Recognise voices you have named | Works | Off by default | |

### I. Finding, sharing and rhythm

| ID | Feature | State | What's needed | Stage |
|---|---|---|---|---|
| I1 | Search inside Work | Connect | New pages open the whole-app search | F6 |
| I2 | Library: every note, sorted and filtered | Fix | Compare with the old Notes tab and bring the rest | F6 |
| I3 | Brief: client, team, board, one page | Works | Bring tone, language, Word and Markdown over | F6 |
| I4 | Share a page: PDF, image, text, Circle | Works | | |
| I5 | Brief my AI | Build | Copy a project into ChatGPT, Claude or Gemini | F7 |
| I6 | Weekly review, Friday wrap, Friday tidy | Works | Join into one "This week" | F6 |
| I7 | Since you were last here | Fix | With E2 | F5 |
| I8 | Next meeting widget | Works | Check on a phone | F7 |
| I9 | Quick capture and Today widgets for Work | Build | | F7 |
| I10 | Your words: client, matter, case | Works | Use in both views | U2 |
| I11 | Email context (Gmail, Outlook) | Connect | Switched off; a trust decision | Later |
| I12 | Drive, Slack, Zoom, Meet | Build | | Later |
| I13 | Work with other people in a project | Build | Circles cover sharing for now | Later |
| I14 | App lock for Work | Build | | Later |

### J. Foundations

| ID | Item | State | Stage |
|---|---|---|---|
| J1 | All Work code in one branch | Fix | F0 |
| J2 | Test build with the real AI connected | Build | F0 |
| J3 | Note reading outside the allowance, with a fair-use limit | Build | F0 |
| J4 | Measured cost of reading a note | Build | F0 |
| J5 | True labels on every button | Fix | F1 |
| J6 | Home knows about new information without opening projects | Fix | F3 |
| J7 | Tried on a real phone | Build | Every stage |

**Not planned:** sales pipelines, invoicing, resource planning, dependency Gantt charts, sending anything automatically, an automation builder.

---

## 5. Part 1: make it work

During Part 1, screens change only as much as a feature needs. No restyling. Each stage ends on your phone, and the next doesn't start until its check passes.

### F0: One base, real AI
J1, J2, J3, J4, C13, C14.
- Bring the newest Work into one branch.
- Give note reading its own meter on the server, with its own limit, so it can't use up the allowance and can't be abused. This needs a server deploy.
- Run the 45 requests against the live AI for a starting score.

**Check:** on your phone, a paste is sorted by the cloud AI. With AI off, Work says so. Reading a note leaves the allowance unchanged.

### F1: Nothing lost, nothing wrong
A2, A3, A5, A6, A7, A13, B7, B18, B20, C7, D1 to D5, D12, E7, E14, Q1, G2, H1, J5.

**Check:** the first five audit tests pass. Zuri, the project page and the board give the same count. Undo works after restarting the app. No button promises something it doesn't do.

### F2: Zuri, connected
B12, B19, C1 to C6, C9, C12, E12, Q4, Q5.
- The two Zuris become one: it acts, keeps a conversation and cites sources.

**Check:** 30 everyday requests from any Work page, at least 27 done right with the live AI, and none that changes the wrong thing.

### F3: The loop
A4, A8, A9, A11, A15, B1 to B6, B9, B10, B13, B17, E11, G3, J6.
- The big one. Automatic adding turns on **last**, once sources, lasting Undo and "no doubles" are proven.

**Check:** write the Atlas note from the audit and close the app. A minute later the project is right. Edit the note three times: no doubles. Delete an added task: it stays deleted. On 20 real notes and pastes, at least 9 in 10 added items are ones you'd keep.

### F4: Tasks and today
D6 to D10, D14, D15, E17, G10.

**Check:** you run a full working week from Today without another task app.

### F5: The living project page
B8, B11, B14, B15, C8, E2 to E6, E8, E9, E16, E19 to E21, I7.

**Check:** three very different projects (software, a client, an event) each get a page that suits them. Rearranging one survives new notes. "Add a budget table" works.

### F6: Meetings, people and finding things
A12, C10, C11, Q3, G6, G8, G9, H2 to H5, I1 to I3, I6.

**Check:** the test in section 2.8 passes for a project, a person and a client.

### F7: New things worth having
A10, B16, C15, E10, E18, G11, G12, I5, I8, I9. In this order: Brief my AI, quick capture, trackers, then the rest.

**Check:** each one is used on a real project, or it doesn't ship.

---

## 6. Part 2: make it a pleasure

Design can start once F3 is done, because by then we know what the pages must show. Building waits for F6, so nothing is designed twice.

### U1: Design both views together
- Clickable designs of the Professional view for approval before any code: Today, Projects, a project, Tasks and board, a task, Notes, Meetings, a person, Add, Zuri, This week, Settings.
- Each is shown beside its 3D version, with real-looking busy, empty, AI-off and locked states, in light and dark.
- **Three things to learn in both views:** Today, Projects, Zuri. Everything else is one tap from those. Today's home has about 16 ways in; the aim is 6 or fewer.
- Plain words in both. "Late: 3 tasks", not "parcels across the river".

### U2: Build the Professional view
- Built from the shared pages, with the switch from section 3. It suits large text, TalkBack, small phones and tablets.

**Check:** someone who has never seen the app adds a note, finds their next task and corrects a fact without help, in each view.

### U3: Polish the 3D view
- Every movement means something real: late, changed, finished, waiting.
- The scene never hides or delays the information. The page is usable before the 3D has loaded.
- Smooth on your S20+, with sensible battery use and reduced motion respected.
- First run explains itself. Try it with five people before launch, since nobody else has seen it.

### U4: Retire the old screens
- Go through section 4 line by line. Each feature must work in both views first.
- Then remove the old list, project, Inbox and people screens.

---

## 7. How we make sure nothing is missed

1. **Section 4 is the checklist.** A line is finished only when it works on a phone, and it then gets the date and proof.
2. **Every new request gets an ID** here before it is built.
3. **Four numbers after each stage:** added items kept, doubles made, requests done right, and Undos used.
4. **A stage that fails its check isn't called done.**

## 8. Risks

| Risk | What we do |
|---|---|
| Zuri adds too much and people stop trusting it | Marked New, one-tap Undo, a high bar in F3, and the setting can be turned down |
| Reading every note costs too much | Measure in F0, wait until writing stops, read only what changed, fair-use limit |
| Two views double the work | One set of pages; the automated check in section 3 |
| 3D is slow on ordinary phones | Falls back to Professional, never to the old screens |
| Data changes damage existing notes | Only add to the database, test each upgrade on a copy of real data, keep a backup |

## 9. Still to decide

1. **Do Free users get automatic adding?** On 10 December it was for paid plans only. Suggested: everyone, because it is how Work works.
2. **Does automatic adding include meetings?** Today everything from a meeting waits in Wrap-up. Suggested: yes, marked New, with Wrap-up as the check. Anything with an unclear owner still waits.
