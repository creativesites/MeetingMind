# Work, alive

The Work vertical's redesign, approved by the founder on 2026-12-03. The boards here are the spec; the published canvas
is the same set of files.

**Concept: your day as a skyline.** Meetings are towers (width is the length, windows light once recorded, the next one
carries a beacon). Projects are buildings whose floors are their meetings. A person is a balance of promises. The week
is five towers. Same tokens, type and companion as the Horizon home.

| Board | Screen | Code |
|---|---|---|
| Main, Live, After, Friday, FirstDay, FullScroll | Work > Today | `feature/work/WorkPageHome.kt`, `home/`, `WorkPageScreen.kt` |
| Tasks | Work > Tasks (a two-sided ledger) | `WorkPageTasks.kt`, `AliveTasksLedger.kt` |
| Notes | Work > Notes (audio cards) | `WorkPageNotes.kt` |
| Projects | Work > Projects (city, People, Organisations) | `WorkPageProjects.kt` |
| Decisions | Work > Decisions (confirm, then in force) | `WorkDecisionsPane.kt` |
| Prepare | Prepare a meeting (one design for screen and sheet) | `PrepareScreen.kt`, `PrepareSheet.kt` |
| WrapUp, WrapUpDone | Wrap-up as a card deck, then the lit tower | `WrapUpScreen.kt`, `FollowUpSheet.kt` |
| Project, Person | Project, person and organisation pages | `ContextScreen.kt` |
| Inbox, InboxItem | Inbox and an item | `InboxScreen.kt`, `inbox/` |
| Ask, Brief | Ask (one design for screen and sheet), Brief | `AskScreen.kt`, `ScopedAskSheet.kt`, `BriefScreen.kt` |
| WeeklyReview, Settings | Weekly review, Work settings | `WeeklyReviewScreen.kt`, `WorkSettingsScreen.kt` |

Shared parts: `feature/work/alive/AliveParts.kt` (cards, chips, segmented control, pulse strip, source quotes, toast)
and `feature/work/alive/Skyline.kt` (towers, buildings, balance beam, week). Scenery colours:
`ui/theme/WorkAliveColors.kt`.

Rules that hold on every page: every fact opens the moment it came from; nothing is sent, filed or decided without a
tap; quick actions undo; touch targets at least 44 dp; light and dark; reduced motion starts everything at rest.

Out of scope: the Professional home style (`ProfessionalHome.kt`) is an app home style, not a Work page, and is
unchanged.
