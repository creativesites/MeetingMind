# Work agent: Zuri does the work (plan, 2026-12-08)

Founder brief (2026-12-08): Work looks good now, but the person still has to do too much. Add an AI
inside Work that acts: it queries and searches notes, tidies a project (reads every note, pulls
out what matters, updates notes and tasks so nothing goes stale), and builds a living page for a
project from a library of components (charts and more). Also fix note writing: a template
shouldn't stand between a person and the notes they already have, often written in ChatGPT or
Claude and just pasted in.

Status: **approved 2026-12-08** with the design canvas in `design/work-agents/` (artifact `4a86c504-667a-4904-b765-39e5550970c2`). Where this text and the canvas differ, the canvas and §10 win. Calendar write is approved.

## 1. The idea, cleaned up

One agent, the person's own companion (Zuri, Nas, Wren or Page), with four jobs in Work:

| Job | What the person says or taps | What happens |
|---|---|---|
| **Ask and act** | "What did Acme decide about pricing?" / "Move Sam's tasks to next week" | Answers with sources, then does it. Small changes apply at once with Undo. |
| **Tidy this project** | One button on the project page | Reads everything in the project and comes back with one list of proposed changes, each with its source. The person applies all of them, some of them or none. |
| **Make a page** | "Make a status page for the board" / "A client update for Acme" | Builds a page for the project from the component library: status, charts, decisions, risks, owners, timeline. The figures come from the app's own data, so they stay right. |
| **Keep it moving** | Nothing: on after each meeting, or weekly if they opt in | After a meeting in a project, proposes updates to tasks that already exist ("Sam said the migration is done → close *Migration plan*?"), not only new tasks. |

The rule behind all four: **the AI proposes, the person disposes, and every change shows where it
came from.** Nothing destructive happens silently, and a change with no source is never proposed.

## 2. Is it feasible? Yes. About half of it is built.

| Piece needed | Already in the app | Gap |
|---|---|---|
| Agent loop with tools | `ai/assistant/Assistant.kt`: `AssistantEngine` with native Gemini function calling, 5 rounds, READ / WRITE / CONFIRM tools, action cards with Undo, a local-model fallback (3 rounds) | Its scope is a note or the whole library, never a project. Its only task tools are list, create and complete. |
| Tools on notes | read_note, search_notes, read_transcript, insert / replace / delete blocks, create_note | create_note can't file into a project; no "file this note", no rename |
| Project data | Projects are notebooks (`isProject`); decisions, risks, questions and requirements with evidence (`items`, `item_evidence`, `item_events`); cited briefs (`briefs`); members; the Overview, Timeline and Notes tabs (`ProjectScreen.kt`) | No tools for any of it |
| Cited answers in Work | `ai/assistant/ScopedAsk.kt`: project- and person-scoped Ask; an uncited answer is dropped | Read-only |
| After-meeting automation | `ai/automation/PostSessionAutopilot.kt` | Creates new items; never updates existing tasks |
| AI building a page from blocks | Study Studio (`ai/learning/StudyStudio.kt`, `feature/learn/StudyBlocks.kt`): the model returns JSON blocks, a parser drops bad ones, rules check them, native views render them (Chart and Table included) | A Work component set, data bindings, a saved page per project, edit mode |
| Search | FTS over notes, tasks, transcripts and document pages | No search over decisions and risks as such |
| Pasting | A paste becomes Markdown blocks (`BlockEditing.pasteMarkdown`, `HtmlToMarkdown`); the app is a share target for `text/*` | Hidden behind the template step (§7) |

So this is mostly an extension: give the existing engine a project scope and Work tools, add a
"change set" review, and port the Study Studio pattern to Work pages.

## 3. Tools the agent gets (W1)

Reads (free to call):
- `read_project`: name, status, members, counts, the latest "Where it stands".
- `list_project_items {kind}`: decisions, risks, questions and requirements, each with an id, status and source.
- `list_tasks {project, person, status, overdue}`: today's `list_tasks`, filtered.
- `search_project {query}`: notes, transcripts and items in the project, with excerpts and ids.
- `read_note {note_id}`: any note, not only the open one.

Writes (apply at once, with Undo):
- `create_note {title, markdown, project_id}`, filed where asked.
- `create_task {…, project_id}`.
- `update_task {task_id, due, owner, status, project_id, title}`: reschedule, reassign, rename, move.
- `file_note {note_id, project_id}`.
- `append_to_note {note_id, markdown}`.

Need a confirm:
- `close_tasks {task_ids, reason}`, `set_item_status {item_id, status, reason}` (decided, superseded, resolved).
- `replace_in_note` / `delete_in_note` (today's replace and delete, for any note).
- `merge_tasks {keep_id, merge_ids}`.

Every write records an `item_events` row ("Changed by Zuri", with the source). The project
Timeline shows it, so the person can see what the agent did and when.

## 4. Tidy this project (W2 + W3)

**Input, cheap first.** The app reads what it has already extracted: open tasks, items with
evidence, each note's summary, and what changed since the last tidy. Raw transcripts are read only
when a claim needs checking. This keeps a 40-note project to a few model calls, not 40 long ones.

**What it looks for.**
- Tasks that are done according to a later meeting: propose to close them, citing the moment.
- Overdue tasks that were rescheduled in a meeting: propose the new date.
- Tasks with no owner where a meeting named one: propose the owner.
- Duplicates ("Send quote" and "Send Acme the revised quote"): propose a merge.
- Decisions overturned later: mark the old one superseded and link the two.
- Questions answered later: mark resolved, with the answer.
- Notes about this project filed elsewhere or nowhere: propose filing them.
- A stale "Where it stands": write a new one, marked suggested.

**Output: one change set.** A review sheet groups the changes by kind. Each row has a plain
sentence, the source (tap to hear the moment), and a tick. Then "Apply 9 changes" and "Undo all".
Nothing applies before the person taps. A change whose ids or sources don't check out
(`TidyRules`, like `StudyStudioRules`) is dropped before the person sees it.

**Entry points.** A "Tidy up" button in the project header. A Needs you card on Work Today when a
project has drifted, for example "Acme has 4 tasks a meeting already settled".

## 5. Project pages (W4)

**The split that makes it trustworthy: the AI chooses and writes; the app counts.** The model
picks components, orders them and writes the prose (cited, like briefs). Every figure, chart and
list is a **binding**: a named query the app runs on its own data. A page is therefore always
current, refreshing its numbers costs no AI, and a chart can't show a number the model invented.

**Component library v1:**

| Component | Shows | Data |
|---|---|---|
| Status header | Name, status, health (on track / at risk / off track), next milestone | project + AI judgement (cited) |
| Metric tiles | Open tasks, overdue, decisions this month, meetings | binding |
| Where it stands | A cited paragraph | AI (brief) |
| Chart | Bar, line or donut: tasks by owner or status, tasks done per week, meetings per week | binding |
| Task list | Filtered: overdue, by owner, due this week | binding |
| Decision log | Decisions with date, source and what they replaced | binding |
| Risks and questions | Open items, by severity | binding |
| Timeline | Milestones and changes | binding |
| People | Members, what each owes and is owed | binding |
| Quote | A key moment, playable | evidence id |
| Callout / text | Free prose | AI or the person |
| Table | Any of the bindings as a table | binding |

**The spec.** `ProjectPage { id, projectId, title, purpose, components: [{type, binding,
options, text, citations}] }`, stored as JSON, one or more per project (for example "Board status"
and "Client update"). Parser plus `PageRules`: unknown types, unknown bindings and uncited claims
are dropped, as in Study Studio.

**Using it.**
- "Make a page" asks only *who is it for* (me, the team, the client, the board). The purpose changes the choice of components and the tone.
- Edit mode: add, remove and reorder components; switch a chart between bar, line and donut; change a binding's filter. No AI is needed for any of that.
- "Refresh the words" re-runs only the prose. Numbers are always live.
- Share: PDF and image now; to a Work circle later. A confidential project can't be shared, as the existing rule says.

## 6. Keep it moving (W5)

- After a meeting in a project, `PostSessionAutopilot` also proposes updates to existing tasks and items, using the same change-set sheet, reached from the wrap-up.
- An opt-in weekly sweep per project (Friday afternoon) that only *prepares* a change set and says so in one quiet notification. It never applies anything on its own.

## 7. Fix: paste-first notes (W0, first; small)

**The problem today.**
- "Write a note" in a project or in Work opens `RecordTypeSheet`, a sheet titled *"What are you recording?"*, even though nothing is being recorded.
- The chosen type then creates the note from that type's template (`NoteRepository.createNote(useTemplate = true)`), so the person lands in empty headings to fill in.
- People increasingly bring notes from elsewhere (ChatGPT, Claude, email, docs). They want to paste, not type into a template.

**The fix.**
1. **Write a note opens a blank note at once**, filed to the project, with the cursor in the body. There's no type sheet and no template. The type defaults to a plain note and can be changed from a quiet chip ("Note ▾") at the top.
2. **Paste is a first-class action.** "Paste notes" sits next to Record and Write, and shows a preview of what's on the clipboard. It creates the note from the Markdown (`pasteMarkdown` and `HtmlToMarkdown` already handle ChatGPT and Claude output) and takes the title from the first heading.
3. **"Tidy and file" after a paste (optional, one tap).** The agent pulls tasks, decisions and dates out of the pasted note into the project, citing the pasted note. It runs the same change-set review as §4.
4. **Templates become an offer, not a gate.** An empty note shows "Use a template" as a chip. Untouched template sections already drop out of recording notes (`EmptyTemplateSections`); do the same for written notes.
5. **Sharing into the app lands in a project.** The app is already a share target for text. Add "Which project?" to that flow, so a chat answer shared from another app becomes a filed note in two taps.

**Tests.** Write a note creates no template blocks. A ChatGPT-style paste (headings, lists, a table, code) becomes the right blocks with the right title. The shared-text flow files to the chosen project.

## 8. Decisions for the founder

1. **Which AI.** Tidy and pages need the cloud model (Gemini through the metered proxy). The phone's model (Qwen 1.5B) can answer and make single changes, but it can't reliably read a whole project and plan many changes. Proposal: Ask and act works on both; Tidy and Make a page need Internet mode and say so plainly.
2. **Confidential projects.** A project marked confidential, or with "keep on this phone" on, never goes to the cloud. ~~Proposal: on those projects Tidy and pages run on the phone's model in a smaller form, or don't run,~~ **Struck out 2026-12-10 (founder: cloud first; see `agents/PRODUCT.md`).** No smaller on-phone form. with a calm "This project stays on your phone" card. **Founder's call.**
3. **Plans.** Proposal, using the existing gates:
   - Ask and act, and single changes: free, within the allowance.
   - Tidy this project and project pages: Pro (`DEEP_SYNTHESIS`).
   - Weekly sweeps: Pro (`AUTOMATION_RECIPES`).
   - Free users see what Tidy would change (a count and two examples) before See plans. Never a dead end.
4. **Autonomy.** Proposal: the agent never applies a tidy or sweep without a tap. Small writes the person asked for in chat apply at once with Undo.
5. **Order.** Proposal: W0 paste-first (days), then W1 tools, W2 change sets, W3 Tidy, W4 pages, W5 keep moving. W0 and W1 each ship on their own.

## 9. Slices

| Slice | Contents | Depends on |
|---|---|---|
| W0 | Paste-first notes (§7) | none |
| W1 | Project scope and Work tools (§3); Work's Ask becomes the agent | none |
| W2 | Change sets: model, review sheet, apply / undo all, `item_events` audit | W1 |
| W3 | Tidy this project (§4): gather, propose, `TidyRules`, project button and Needs you card | W2 |
| W4 | Project pages (§5): components, bindings, spec, `PageRules`, renderer, edit mode, PDF | W1 |
| W5 | Keep it moving (§6) | W2 |

Each slice: unit tests with a fake transport (as the assistant tests do now), Roborazzi shots for
new UI, and a design canvas for founder approval before W2–W4 UI is built.

## 10. Approved build (2026-12-08)

Founder decisions: the app is cloud first and paid. Agents run on the cloud AI; the phone's model only
answers short questions and makes single changes and says "This needs Internet mode" for the rest.
The plan split is the table on the canvas's Main board (`design/work-agents/Main.dc.html`). Pro gates
use existing capabilities: Tidy, pages beyond one, unlimited drops = `DEEP_SYNTHESIS`; keep-it-moving and
the Friday sweep = `AUTOMATION_RECIPES`. Free: drops 3 a month, one page, Tidy shows the count and two
examples. Confidential projects never go to the cloud. Nothing big applies without a tap. The scheduler
writes to the phone's calendar provider (`WRITE_CALENDAR`), so invites come from the person's own
account. Bytes replace Needs you on Work home (the list stays one tap away). The skyline is Work's signature.

| Slice | What | Canvas board |
|---|---|---|
| S1 | Paste-first notes: Write opens a blank note (no type sheet, no template), Paste notes action, title from first heading, "Use a template" chip, shared text asks which project | PasteNote |
| F1 | Change sets: `core/agent/ChangeSet` (typed changes with a source each), `ChangeApplier` (apply, undo all, `item_events` "By Zuri"), Work operations (create/update/close/merge tasks, file notes, item status) | Tidy, DropZone |
| S9 | Scheduler: calendar write, free-slot finder, agenda from open items, Calendar screen, book and undo | Scheduler |
| S5a | Work stats: project health, done-vs-scope series, owners, streak, momentum, Bytes builder (deterministic, AI wording optional) | WorkHome, Bytes, Project |
| S2 | Zuri everywhere: Work tools and project scope in `AssistantEngine`, one global entry on every screen, space chip and Everything | Agent, SpaceAgents |
| S4 | Drop it in: split pasted or shared text into pieces, review, file; Free 3 a month | DropZone |
| S5b | Work home: skyline, streak, Bytes row and viewer, next meeting, momentum, Drop it in bar, Calendar tab | WorkHome, Bytes |
| S6 | Project page and Tidy up | Project, Tidy |
| S8 | Make a page: component library, live bindings, AI composer, edit, PDF (Room 36) | PageBuilder |
| S10 | Keep it moving after meetings, Friday sweep, Friday wrap | Insights |
