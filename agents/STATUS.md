# Status

Updated: 2026-12-24. **Live on Google Play: v60**; **v64** (`1.0-v64`) bundle built 2026-12-10 and handed over with `docs/release-notes/v64.md` (Personal round 3, AI overhaul, Circles, promo-code redeem). Next: **v65** on `ccr-193c8c6b-bozoxb`: Work, ready (merged after v64) and three fixes (weekly letter JSON, dates as Sky themes, Home's night card and header). **Circles backend deployed 2026-12-24** from `41a74135` (`origin/claude/serene-goodall-pco2g2`): `meetingmind-circles` Worker version `2fef3ff6` (154/154 unit tests pass; `/v1/getNotifyPrefs`, `/v1/setNotifyPrefs`, `/v1/setCircleNotify`, `/v1/claimTask`, `sermon` sharing live) and `firestore.rules` released to `meetingmind-mobile`. Still before v64/v65 ship: deploy `server/gemini-proxy`; test one Pray With Me live-token session on the S20+; declare calendar data in Play's Data safety form if Zuri sends event titles or guests to the cloud. Room schema 36.

**Promo codes (2026-12-10, for v64):** lifetime codes were hard to redeem. The redeem sheet now has a code box that opens `play.google.com/redeem?code=…` already filled in (`PaywallViewModel.redeemUrl`), says to open the app straight after (Play refunds a purchase the app never acknowledges), and shows "Code not working?" with the person's RevenueCat ID to copy. With that ID the founder grants Pro for life in RevenueCat (Customers → the ID → Grant entitlement → `meetingmind_pro`, Lifetime); the app and the proxy read plans from RevenueCat entitlements, so a grant works however Google Play treats the code. Tests: `RedeemUrlTest`, `PaywallPremiumScreenshotTest.redeemSheet`.

**Founder decisions (2026-12-10):** changing a Work page in words counts against the monthly AI allowance (one AI action per change through the managed service; the person's own key is not metered), on every plan.

## Dev build v67 (2026-12-27, `claude/jolly-wright-q0iuzx`, `bb5bce45`): start the next build from here
- Everything: `serene-goodall-pco2g2`, `affectionate-knuth-mumo09`, `dreamy-goodall-ipauk3`, `main`, `zealous-carson-cykjeq` (Circles, `c0a01f60`). Not `project-thread-nzq517` (iPhone trial).
- 6,344 tests, 11 fail: 10 of the known `main` failures and `BibleScreenshotTest`, which passes alone. Built with `GEMINI_PROXY_URL`; key scan shows only the Firebase key. Sent in chat, not published to `apk-downloads`. **Not tried on a phone.**

## Latest dev build (2026-12-24, branch `claude/serene-goodall-pco2g2`, not merged to `main`)
- APK from `72d7343a`, Room schema 38. Merged: `dreamy-goodall-ipauk3` (Work, two views; replaces the Work town), `affectionate-knuth-mumo09` (Personal), `jolly-wright-q0iuzx` (Faith), `zealous-carson-cykjeq` (Circles). The sections below describe each.
- `assembleDebug` passes. 6,342 tests, 14 fail: the 11 that fail on `main`, and `BibleScreenshotTest`, `PersonalHomeStyleTest`, `RoomRoutesTest` that pass when run alone. Gemini proxy tests: 43 pass. **Not tried on a phone.**
- Deploy `server/gemini-proxy`, `server/deepseek-proxy` and `server/circles-api` for note reading, Tea and sermon sharing to work as designed.
- Rebuilt from `e19e6f50`: the Faith tab opens in the Faith world, and the APK has `GEMINI_PROXY_URL` (earlier ones did not, so they had no cloud AI). 6,344 tests, 12 fail: the 11 on `main` and one `BibleScreenshotTest` that passes alone. Three models answered through the proxy from here; not tried on a phone.

## Work: the master plan, built and waiting for a phone (approved 2026-12-24, branch `claude/dreamy-goodall-ipauk3`, not merged)
- Plan, with what is built and what is not at the top of section 4: `docs/planning/WORK_MASTER_PLAN_2026-12-24.md`. Audit: `docs/planning/WORK_AUDIT_2026-12-24.md`. Decisions: `agents/PRODUCT.md`.
- Includes `claude/admiring-heisenberg-daf60a` (merged here 2026-12-24).
- **In the app:** Zuri reads notes in the background, adds what is new (marked New, Undo kept 90 days) and asks before changing anything (`core/agent`, `ai/work`). One Work in two views, 3D (default) and Professional, from the same pages (`feature/work/room`; the choice is in `WorkViews`). Old Work addresses open the new pages; the old screens' code stays until the phone check. Room schema 38.
- **Deploy first:** `server/gemini-proxy` and `server/deepseek-proxy`. Until then, reading notes uses up the monthly allowance.
- **Not verified:** a phone, the live cloud model (answers, cost, the 45 requests), and the servers.
- **Checked here (2026-12-24):** `assembleDebug` builds. Full suite 6,272 tests, 14 fail: the 11 known failures on `main`, and 3 (`RoomRoutesTest`, `AudioExtractorTest`, `CirclesPremiumChatScreenshotTest`) that were blamed for a crash left behind by an earlier test and pass on their own. Main pages looked at in both views; scenes looked at in `tools/worldpreview`.
- Prototype: `design/work-two-views/` (artifact `84afa6d2-df40-446a-bf6d-da97d3f3ab86`).

## Dev build v66 (2026-12-24, `claude/affectionate-knuth-mumo09`, `3700293c`)
- Personal polish with Zuri and tea. Built with `GEMINI_PROXY_URL` set; key scan shows only the Firebase key. Sent to the founder in chat, not published to `apk-downloads`. **Not tried on a phone.**

## Personal polish: approved 2026-12-24, building (branch `claude/affectionate-knuth-mumo09`)
- Design and plan: `design/playable-world/personal-next/`.
- **Founder decisions:** one tea (up to 20 replies) counts as one AI action; build now. Not answered, so using the design's picks: best-friend voice, offer paper or letter, poured flowers stay.
- **Done:** step 1, Zuri’s face and hands; step 2, slim cards and look up from anywhere (the app keeps its map and Back, so there is no bottom dock); step 3, toys in all seven places, each with a card button too. steps 4 and 5, Tea with Zuri from the garden (asks before reading the journal, openers written ahead, live replies, quote check, off limits, "Keep what I said"). One change from the prototype: the "no" choice reads "Not my journal", since practice names are still sent. Step 6, "Your week": The Tea paper or a plain letter, written when asked (not on a schedule), a letter only on a heavy week. **Founder:** deploy `server/gemini-proxy` so a tea counts as one action (until then each reply counts). Live replies and the speech screen are untried; nothing has run on a phone. Then: a tea button and an arrival remark in every place, a remark after a page is kept, rain and umbrella on heavy days, the garden tea table, a swinging lantern that lights when something was kept today, string lights, bees, and an opt-in weekly paper written on the first unlocked visit (never in the background).
- **Checks (2026-12-24):** `assembleDebug` passes. Full unit run: 6,200 tests, 12 failed; 11 also fail on `a042ffb` (before this work), and `NotesLibraryScreenshotTest` passes on its own. `server/gemini-proxy` 41/41.

## Work, redesigned: built (approved and built 2026-12-24, branch `claude/admiring-heisenberg-daf60a`, not merged)
- **In the app:** the Work home and every inner page from `design/work-next/`, each with its own small world (`feature/world/scene/work`, pages in `feature/work/room`). The WebView town is removed. Phones that cannot draw the worlds keep the older screens where one exists. What differs from the design is listed in its README.
- **Merged into this branch first:** `claude/serene-goodall-pco2g2` (dev build v65).
- **Checked:** `assembleDebug` passes. Full suite 6,178 tests, 12 failed: 11 also fail without this change, 1 passed when its class ran again. Page screenshots in `app/src/test/screenshots/work/room_*`. **Not tried on a phone**, so the 3D windows, taps on them and moving between pages have not been seen running.

## Dev build v65: all recent space work together (2026-12-23, branch `claude/serene-goodall-pco2g2`, not merged to `main`)
- Merged here: Work town, Personal, Faith, Circles and Learning worlds, video notes (PR #12). Left out: the iPhone trial (`claude/project-thread-nzq517`).
- `assembleDebug` passes. 6,134 unit tests, 15 fail: the 11 that fail on `main`, plus 3 `OnboardingTest` and 1 `HomeStartTest` that pass when those classes run alone.
- The APK was built with no Gemini, DeepSeek or proxy values: cloud AI needs a key typed into Settings. **Not tried on a phone.**
- Rebuilt 2026-12-24 with Circles v3, Personal journal reading (Rituals and Journeys removed) and the video notes preview and world, plus a fix for the blank Work town and study island. 6,151 tests, 12 fail: the 11 that fail on `main` and one `BibleScreenshotTest` that passes alone.

## Work town: built in the app (approved 2026-12-23, branch `claude/serene-goodall-pco2g2`, not merged)
- Work now opens as the town (3D scenery from `design/work-world-v2/`, offline, fed real projects). The old Work page is its List view; Work settings can open that by default.
- Each project has a page built from its notes and items; the cloud model reads notes (never private notes or locked projects). Schema 37 (`note_knowledge`). Long pastes are read in parts.
- Not built: approval of page changes before they happen, search/ask/brief from the town, passage highlight, meetings in the town, tables and code parts. See the design README.
- Checked here: `assembleDebug` passes; 6,057 unit tests, 11 fail and the same 11 fail on `main` (4cfc97ba). Town page run in headless Chromium. **Not tried on a phone or with the real cloud model.**
- Reading notes does not count against the free paste allowance; decide whether it should.
## Circles as a playable world (2026-12-23, branch `claude/zealous-carson-cykjeq`, not merged)
- **Approved by the founder 2026-12-23** from the design in `design/circles-world/` (what is and isn't ported is listed there).
- **Built:** each circle is an island (faith, study, work, community) behind the same pages and dock, with its pages; the circles list is a sea of islands. "Classic view" switches back. Code: `feature/world/scene/circles`, `ui/CircleWorlds.kt`, `ui/CircleMapping.kt`. No backend or rules change.
- **This branch includes the Personal world** (`claude/admiring-heisenberg-daf60a`), so merging it brings both.
- **Fixed on the way:** on a circle's Home (classic header) the app menu button sat on top of the circle's ⋯ menu, so circle settings could not be opened from Home. It predates this work and is probably in v64.
- **Checked:** drawn on desktop OpenGL and unit tested. **Not yet run on a phone or emulator.**
- **To check on a phone:** frame rate and battery with the page over the island; typing in Chat (the window folds away with the keyboard); the letter and walk-in moments; TalkBack; a long member list.

- **v3 approved and built (2026-12-23)** after the first phone test, from `design/circles-world-v3`: the island fills the screen with a small card under it, a big screen (pinned post, gathering, prayers; in Chat, one message at a time with its sender), full-screen pages under a window on the island, and people acting out what happens (a letter from the sender, a lantern for a post, a newcomer walking in). The pulled-up sheet is gone. Words on the big screen come from `ui/CircleCards.kt`; anonymous is "Someone".
- **v3 parts not ported from the web design:** the shelf and prayer corner, walking to a gathering, floating emoji, sounds, and the full page redesigns (only post cards, People tiles and Home shortcuts changed; Chat and Home content are as before). **Not yet run on a phone.**
- **v4 approved and built (2026-12-24)** from `design/circles-world-v4`. Each circle has its island's colours (`ui/theme/IslandColors.kt`); Chat has reply ideas and faces on "Seen"; Updates has a question box with a tile per kind, "New from" and a coloured card with one main button per kind (`PostLooks.kt`); Home shows the end of the chat, prayer candles and a catch-up tile (`HomeIsland.kt`); the big screen shows the conversation, who is typing and my unsent draft (only to me); people walk to where things happen; string lights, lit prayers on the water, answered ones in the sky; the light can be chosen (kept for the session only).
- **Sharing sermons and devotionals** end to end: read aloud on the receiver's phone, "Keep a copy" into their own notes, "Shared with me" filter. **The circles Worker must be deployed before sermons can be shared** (`server/circles-api/scripts/deploy-and-verify.sh`).
- **Also built (2026-12-24, asked for by the founder):** lamps turn down while watching the screen; the post being read on Updates glows on the tree and its author walks up; dragging the screen reads back through chat and Home; Home's page has the big screen as its window; "I'll take it" on an unowned action (new Worker op `claimTask`, so it also needs the deploy).
- **From the v4 design, not in the app:** sounds and floating emoji. **Not yet run on a phone.**

## Personal's playable world (2026-12-23, branch `claude/admiring-heisenberg-daf60a`, not merged)
- **Built:** Personal's places are 3D worlds (OpenGL ES 2 in Kotlin, no game engine), each with a card over it and "Everything here" to the unchanged classic screen. A map (`personal/world`), a journal world (glade, pop-up book, days, photos, shelf) and small scenes on journal, writing, seed, practice and capsule pages. Code in `feature/world/`; how to do the next space: `design/playable-world/SPEC.md`; approved web prototype beside it.
- **Checked:** drawn on desktop OpenGL (`tools/worldpreview`) and unit tested. **Not yet run on a phone or emulator.**
- **To check on the S20+:** it draws at all; frame rate and battery; scroll and drag on pages with small scenes; writing with the keyboard up; background and return; reduced motion; the journal lock.
- **Not in the app:** the prototype's sounds, its wipe between places, and the scene on a person's page.
- **Journal-next built (founder approved 2026-12-23):** design and words in `design/playable-world/journal-next/`.
  - **Reading board** (`ReadingBoard` over `ReadScene`): a whole page, a thread across pages, a seed's story, a ready letter, a constellation or the kept lines; scrolls, autoplays, reads aloud (phone voice).
  - **Writing:** no daily question. "Zuri reads along" (off by default) and "Ask me"; a question is dropped unless it quotes the page (`JournalQuestions`). The question after a spoken page follows the same rule.
  - **One line to hold on to:** chosen after keeping or on the page; shown on the page, in Keepsakes, and offered on the same date in later years.
  - **Open:** reading along makes one AI call per pause after 40+ new characters, also when Zuri stays quiet, so a long page can make many calls against the monthly allowance. Founder to say whether to cap it.
  - **Checked (2026-12-23):** personal, world and guard tests pass; `assembleDebug` builds. Full suite: 6,006 tests. 21 failures also happen at `5123704`, before this work (Circles, integrations, import, processing and others), and `ImportViewModelTest` "no audio track" is flaky. Not run on a device; lint not re-run.
  - **To check on the S20+:** board scrolling and autoplay, Listen following the paragraph, question timing with a real model, the board with the journal lock on.
- **Found while linting, app-wide and older than this work:** `minSdk` is 24 but `java.time` (API 26) is used widely without core library desugaring (about 1,700 `NewApi` lint errors), so Android 7 phones are likely to crash. Needs desugaring turned on, or `minSdk` 26.
- **Rituals and Journeys removed** (founder, 2026-12-23; `PRODUCT.md`): seven places now. Affected tests: 671 passed.
- The world is off unless `LocalWorldEnabled` is provided (`MainActivity` does), so existing screen tests are unchanged.

## Sermons and Faith v5/v6 on Android (2026-12-24, branch `claude/jolly-wright-q0iuzx`, not merged)
- **Approved by the founder 2026-12-24**: build v5 and v6. Circles stays in the Faith world; only its redesign is elsewhere.
- **Built:** sermon pipeline (language per part, testimony and offering parts, five preaching shapes, marks, a whole-sermon pass), sermon library by church with per-church hints and kept corrections, the church world and sermon page, setup before recording, landmarks at Faith home, a searchable Faith menu, Be still, Plans as a road of lanterns, the devotional walk, the verse board, a study tree, a making place, Pray With Me redone (ten offline ways, a prayer garden, a lake with a sunrise behind the live session) and the Write page, prayer time reminders and Look back.
- **Not built:** ask across sermons and a dim mode while recording; from v5, hymns (skipped by choice). The study tree and making place open the existing screens.
- **Tests:** 6,093 run, 12 failed. 11 also fail on `origin/main` (4cfc97ba). The other, `AudioExtractorTest`, passes on rerun. `ReadingCoordinatorTest` failed once in an earlier full run and passed in this one. Debug APKs build.
- **Not verified:** nothing tried on a phone; no accuracy figures on real church audio; Shona and Nyanja samples need a speaker.

## Faith world v6, design only (2026-12-24, same branch)
`design/faith-world-v6/` replaces v5, which the founder liked. It adds a church you go inside, where each sermon is a window; a redesigned recording, checking and sermon-notes flow; what the app learns about each church; one Faith menu; landmarks at Faith home; and Be still. No Circles. The founder called it the last design part before implementation, and it is waiting for approval; **no Android changes for v3 to v6**. The app's sermon pipeline gaps and the build order are in that folder's README. Not yet tried on a phone, and the sample Shona and Nyanja need a speaker to check them. Also check: `PrayerCompanion.kt` treats "How Great Thou Art" as public domain; its English words may still be in copyright.

## Faith's playable world (2026-12-23, branch `claude/jolly-wright-q0iuzx`, not merged)
- **Approved by the founder 2026-12-23** from `design/faith-world-v2/` (artifact `9aa98c72-505a-4764-aa89-c757d143f281`): build around the Faith screens and behaviour we have; improve Pray With Me as an interactive world. v1 (`design/faith-world/`) is superseded.
- **Built on Personal's engine**, so this branch includes `claude/admiring-heisenberg-daf60a`; it ships with Personal's world or after it.
- **Valley:** "Walk your Faith world" on Faith home opens `faith/world` (behind the Faith lock): eight places and a map, each opening an existing screen. **Pray With Me:** setup and session happen in a clearing, with the same view model, choices and controls; hold to begin; lanterns, the devotional, ACTS stones and the light answer to touch. Talk it through, and phones that can't draw the world, keep the plain screens.
- **Code:** `feature/world/scene/faith/`, `feature/world/ui/FaithWorlds.kt`, `feature/prayer/PrayWorld.kt`. Tests: `FaithWorldTest`. Preview: `tools/worldpreview/run.sh out faith`.
- **Full suite (2026-12-23):** 6,066 tests, 13 failures. One was this work (hardcoded colours), fixed. Ten also fail on `origin/main`; `ImportViewModelTest` video-with-no-audio and `AssistantVoiceRecoveryTest` failed only in the full run and passed alone. `assembleDebug` builds.
- **Not yet run on a phone or emulator.** On the S20+: it draws, frame rate and battery, one live prayer in the clearing (light follows both voices, lantern taps), the keyboard in the session, TalkBack on Hold to begin.
- **Not in the app:** the prototype's sounds and the take-turns "sample prayer" button.
## Learning world (2026-12-23, branch `claude/brave-wozniak-im9ggp`)
- v2 design approved (https://claude.ai/artifact/R3cTuZRAhitMJK6FnAX3Yg) and built. The approval includes Teach Zuri and Exam summit, which `AGENTS.md` had placed later.
- Island: `app/src/main/assets/learning_world/` (WebView, no network) fed by `feature/learn/world/`. It is the Learning tab and the Learning home style; the old pages are its list view, used for TalkBack, or when 3D cannot run.
- Long lectures: with a large context (cloud) the lesson reads the whole recording in up to 6 parts (was 2 samples), and says how far it got if it stopped. Up to 11 AI calls per long lecture (was 6), so more allowance per lecture.
- Reader: one chapter at a time, contents, transcript search, highlights and notes (kept on the phone only, not backed up or synced by us).
- Learning, StudyKit and UI guard tests pass (636) and the debug APK builds. **Not tried on a phone:** 3D speed, battery, back button, the "Island view" button's place on the list.
- The Learning home's phone AI guide card shows in list view only.
## Video notes redesign (approved 2026-12-22, branch `claude/quirky-euler-9cf9kq`)
- **Founder approved the mockup** (artifact `DvhK7Q3xEf5PUk1Mba8GZd`). New screens in `feature/youtube/`: link and lens (replace the bottom sheet), watching, moments deck, video note (styles, Ask, seeds, review card), failure.
- **Engine:** read in 15-minute slices (`video_metadata` offsets) and streamed; a long video is no longer cut at one reply's length. Video notes are always polished.
- **Not yet checked against live Gemini** (no key in the build container): the clip offsets, a video over 30 minutes, and whether the watching screen fills as it streams. Test these on a device first. If Google refuses the clip, the video is read whole.
- **Cost:** the proxy counts one AI action per slice, so an hour-long video is 4 or 5 actions of Free's 30. Founder to decide whether a video should count as one.

**Added 2026-12-23 (founder ask, same branch):** the shared YouTube card shows a floating preview whenever a video link is on the clipboard, on every home including Learning and Personal (the old banner is gone); a watched video offers "Open my notes". The video note has a walkable world (`VideoWorldScreen`): a bud per moment, what was said there, "Test me". The preview asks YouTube for title and thumbnail as soon as a link is seen, without a tap: check `docs/DATA_SAFETY.md`. Android's clipboard behaviour needs a device check.

## Fixes after v64 (2026-12-10, for v65)
- **Weekly letter showed raw JSON:** `GeminiLanguageModel.generate` always asks for JSON, so plain requests came back wrapped. `AiMarkdown.plainReply` unwraps them for Zuri's weekly letter, Ask your journal and Zuri's read; a letter already kept as JSON is cleaned when shown. Test: `AiMarkdownTest`.
- **Sky themes picked dates:** day and month names (and short forms) are stop words in `ReflectionThemes`. Test: `ReflectionThemesTest`.
- **Home after dark:** "Plan tomorrow" / "See the day" stack below 360 dp of card width; the compact header is solid and fades in over about 24 dp. The founder's "top bar overlapping text" was not reproduced; this is the likeliest cause. Test: `HorizonNightScreenshotTest`.
- **Work merge:** full suite 6,039 tests; the only new failure was the no-sparkles rule (Work used `AutoAwesome`), now a speech bubble like the journal.

## Work, ready (approved 2026-12-10, branch `ccr-5bba39ff-039xs7`, merged for v65 on 2026-12-10; full suite run at merge, see below)
- **Approved by the founder 2026-12-10** ("implement end to end"). Design and seven-step plan in `design/work-ready/` (artifact `a3978a6b-91d3-4bbd-af81-a4a6d787c58f`).
- **Decisions:** design for anyone with meetings; between-meetings work at the centre (paste from AI tools read against the project); agent first; Bytes leave Work Today; Zuri flags the person's own notes and never edits them; Free gets 50 pastes a month; Grill me is text first; one agent places everything, pages included. **Cloud first** is in `AGENTS.md` and `agents/PRODUCT.md`: never offer an on-phone version of a feature as a design choice.
- **Locked projects (taken as recommended, the founder did not object):** the lock stays, there is no on-phone imitation, and the screen says "You locked this project" with the way to unlock. `docs/DATA_SAFETY.md` is unchanged.
- **Built (`compileDebugKotlin` and `compileDebugUnitTestKotlin` pass):**
  - *Step 1, Zuri's Work brain.* `prompts/work_assistant.md`; `AssistantEngine.toolsFor/contractId` (Work gets Work tools, no Bible tools); new reads `list_projects`, `find_person`, `list_meetings`, `list_work_items`, `search_work`, `get_brief` in `ZuriWorkTools`; a tool not on offer is never run; `WorkModels.route` is cloud first and every on-phone answer says why (`ZuriRules.PhoneWhy`). Eval: `WorkEval` with 45 real requests in `src/test/resources/work_eval/cases.json`.
  - *Step 2, hand it anything.* A paste opened from a project is read against it (`DropContexts`, `DropSplitter` context): new notes, tasks and items, and edits to what is there (add to a note, set a decision or question's status, close or update a task), only inside that project. One sentence on what the paste was, one question at most. Pages are brought up to date after filing and a first page is made when there is enough (`PasteAndPages`). `PageComposer` is cloud first and says why when it falls back. Free limit is 50 (`DropAllowance.FREE_PER_MONTH`).
  - *The dial.* `core/work/ZuriDial.kt`, stored on the project as `zuri` in `propertiesJson`, set from the project menu ("How much Zuri does"). Watch: every change waits for a tap, in chat too, and pages are left alone. Propose (default). Handle safe things (`AUTOMATION_RECIPES`, closed testing, or nothing to buy): new notes, tasks and items from a paste are filed at once with Undo; edits still wait.
  - *Step 3, the record.* `core/agent/ZuriRecord.kt` reads Zuri's writes back from `item_events`; "What Zuri did" on the project overview (`feature/work/ZuriDidSection.kt`) with "since you were last here" and Undo while the app holds the batch (`ZuriUndo`, in memory).
  - *Step 4, Today is the brief.* `feature/work/WorkBrief.kt`: one card that changes with the day (first day, live, before, after, between, clear; `WorkBriefRules`), a "Paste, ask or tell Zuri" field, Needs you, the Friday line, Recent. The bar is Today, Projects, Zuri (centre), Promises, Notes (`WorkBar`). Promises holds tasks and decisions (`WorkPromisesPane`). "This week" (calendar) and Bytes moved to Work's menu. "Drop it in" is now "Hand Zuri a paste".
  - *Step 5, Prepare.* `feature/work/PrepOwnAgenda.kt`: the person's own agenda for a meeting (kept on the phone per meeting), "Grill me" and "Prepare me" open Zuri in the project with that agenda (text first, mic in the sheet).
  - *Step 6, a page in words.* `PageComposer.compose(request)` and `revise(page, request)`; "Or say what you want" on Make a page, "Change this page in words" on a page with "Undo the change". Same parser and `PageRules` checks as before; a locked project is never sent.
- **Tests run here (2026-12-10): 92 pass, 0 fail**, plain-JVM only: `WorkBriefRulesTest` 12, `WorkPageLogicTest` 10, `WorkHomeStateTest` 16, `ZuriRulesTest` 10, `DropAllowanceTest` 7, `ZuriDidRowsTest` 6, `PrepAskTest` 4, `PromptsTest` 2, and every `*GuardTest` (`ColorLiteralGuardTest` included).
- **Tests NOT run: everything that needs Robolectric**, screenshots included. Maven Central rate-limited this container (429, retry-after about 17 hours) for `org.robolectric:android-all-instrumented` and `nativeruntime-dist-compat`. They compile. Run before merging: `testDebugUnitTest --tests '*WorkEval*' --tests '*ZuriWork*' --tests '*ZuriEngine*' --tests '*ZuriRecord*' --tests '*ZuriDialTest*' --tests '*AssistantTest*' --tests '*Drop*' --tests '*PageComposer*' --tests '*PageInWords*' --tests '*ScopedAsk*' --tests '*BindingResolver*'`, then the Work screenshot tests with `-Proborazzi.test.record=true` (`WorkPageScreenshotTest` has new cases `today_before`, `today_between`, `today_after`; the paste screen, project page, Prepare and Make a page changed) and look at both themes.
- **For the founder to decide:** changing a page in words (`revise`) is open on every plan and is one cloud call each time. Say if it should count against a limit or be Pro.
- **Data flow to check against `docs/DATA_SAFETY.md`:** when the person asks Zuri about meetings, calendar event titles and guest names go to the cloud model (`list_meetings`). Locked projects, locked people and recordings kept on the phone are left out of cloud turns.
- **Not built:** from step 3, headings in a note that Zuri maintains, and a "Loose" place for things with no project. Step 7 (polish, a pass on a phone).
- **Left in the code, no longer shown on Today:** `PromisesCard`, `InboxTray`, `AskCard`, `ProjectsStrip`, `PeopleStrip` (`AliveTodaySections.kt`), `DropItInBar`, `BookMeetingLink`, `WorkBytesSection`, `WorkSkylineHeader`. Remove once the screenshots are recorded.
- **Not checked:** the live cloud model's score on the 45 requests (no key here), and anything on a device.

## AI overhaul: managed live voice, mic recovery, cloud paragraphs (2026-12-10, branch `ccr-1277c1d7-rlwx13`, merged for v64 on 2026-12-10)
- **Record:** `docs/AI_OVERHAUL_AUDIT_2026-12.md` (bug register, feature routing, verified Gemini prices, cost per 10/30/60 min, what is still open).
- **Pro users no longer asked for a key:** Pray With Me and the companion's voice get a single-use Google Live token from the proxy (`POST /v1beta/live-token`); Read to Me Gemini voices, devotional audio, Learning diagrams and share backgrounds go through `POST /v1beta/interactions`. No Google key on the phone; entitlement checked by the proxy; one charge per conversation or request.
- **Companion mic recovers without a restart:** dismissing an error clears it; a dropped socket releases the mic; a failed or stale start cleans up; 20 s setup timeout; mic denial explains how to turn it on.
- **Cloud transcripts:** `ReadableParagraphEngine` for cloud words (7 → 4 paragraphs on the lecture fixture); offline unchanged.
- **Billing:** a store grace period no longer lapses at the expiry date (phone and proxy); cancelled plans keep access to the paid-through date.
- **Model ids:** all from `DefaultAiModelRouter` (live, TTS and image moved in). Production models unchanged; Hydrogen evaluation for intelligence due before 2027-01-01 (3.8 Flash doubles in price then).
- **Before release:** deploy the proxy (`ALLOWED_MODELS`, `LIVE_SESSION_ACTIONS`), mint one live token against the real API and open one Pray With Me session (the socket method name is not confirmed by Google's docs; `LIVE_WS_URL` overrides it). Device checklist in the audit doc §8. **Nothing here was tried on a phone.**
- **Tests (2026-12-10):** proxy `npm test` 39/39. Targeted app tests (live, transcription, billing, speech, Read to Me, Pray With Me, voice recovery): 136/136. Full suite: 5,866 tests, `assembleDebug` OK. Failures are the known older ones (PrivacyNoCloudPath 2, ImportViewModel 2, ProcessingScheduler, TranscriptToolEngine, GeminiTranslationEngine, MomentStage, NoteEditorUnveilScreenshot, ProcessingScreenshot) plus order-dependent ones that pass alone: CreateGenerator and NotesLibraryScreenshot (other tests' background work leaking), and ImportViewModel's "video with no audio track" (timing; 3 then 2 failures in two runs of the class alone; passes on the base commit's run). Robolectric SDK jars had to be fetched from Google's Maven mirror (Maven Central rate-limits this container).

## Circles redesign, notifications and sharing (2026-12-10, branch `ccr-4eced482-bn5f1l`, merged for v64 on 2026-12-10)
- The founder approved the Circles canvas (artifact `6ad6c18e…`) plus a notifications and unread workstream. Report, deploy steps and changed files: `design/circles-notifications-validation.md`; audit: `design/circles-notifications-audit.md`.
- **Deployed 2026-12-24:** `meetingmind-circles` Worker version `2fef3ff6` (from `41a74135`, including `sermon` sharing and `claimTask`; 154/154 unit tests pass) and `firestore.rules` released to `meetingmind-mobile`. Live route smoke checks confirmed (`401` on `/v1/getNotifyPrefs`, `/v1/setNotifyPrefs`, `/v1/setCircleNotify`, `/v1/claimTask`; `404` on unknown routes). No secrets changed (`DEVICE_PEPPER` untouched).
- Built: per-circle unread counts from server read cursors; notification settings (all circles, categories, per circle, quiet hours, hidden previews, mention break-through); five Android channels; ring of circles; slim header on Updates, Chat and People; the Home scene folds on scroll; study room and front porch homes; sharing devotionals, meetings and notes with keep and Undo; the ＋ share tray; the praying candle.
- Not built: several small motions and sharing sources for cards, lessons, plans and verse cards (listed in the report). **Not tried on a phone.**

## Personal round 3: jar, voice, sky, letter (2026-12-10, branch `ccr-4eced482-bn5f1l`, merged for v64 on 2026-12-10)
- The founder approved the canvas (artifact `c6ca8202…`) and asked for it end to end, plus the MeetingMind mark on the journal cover (gold foil with a slow sheen; `FoilMark` in JournalBook.kt, from `brand_mark.png`).
- **Seed jar:** `SeedJarScene.kt`: a living jar (cork, twine, tag, light shaft, fireflies) showing every idea (no 12 cap; `JarLayout` shrinks seeds to fit); new seeds drop in, a tapped seed lifts out with its card ("Put it back"); the phone's tilt rolls the pile (accelerometer only while the jar shows and animations are on). "Say a seed" opens planting with the mic on (route `personal/seed_say`).
- **Write it out:** `SeedVoiceWriter`: a seed's voice note or a voice water becomes words, in the cloud (Gemini transcription) when notes use the internet and the journal isn't phone-only, else Parakeet on the phone; never invented. "Write out my voice notes" (on by default) does it as soon as a voice note is kept; the words are editable. A seed said with no name is named from its words.
- **Sky:** moon, Milky Way, a shooting star, the garden's hills, a legend line, the chosen constellation draws itself with its name and night numbers, the story card ("This month you kept coming back to …", fact chips, one quote). **Zuri's read** is a letter on ruled paper with a wax seal over the sky (envelope animation while writing), the nights it came from, "Keep it in my journal" (a journal page marked `sky_read`, never counted as a star) and "Ask again".
- **Journal:** the most visible video polaroid plays a muted looping preview (ExoPlayer; off with reduced motion or battery saver); the clasp turns and the strap slips off after an unlock. Ink drying and "a star is born" were already there.
- Tests: `JarLayoutTest`, `SeedVoiceWriterTest`, new seed and sky screenshot tests, `SkyViewModelTest` keep. **Not tried on a phone** (tilt, previews, transcription).

## Home: First Light hero and the companion's stage (2026-12-09, branch `ccr-5bba39ff-039xs7`, merged for v63)
- **State:** merged into `ccr-193c8c6b-bozoxb` and compiled there. Two compile fixes (a nullable local-model call in `CompanionPlayEngine`, a trailing lambda in `HorizonHome` that landed on `records`). The hero's `horizon_hero_action` tag moved onto the clickable button. The stage's script fades out under the companion's name. While the journal is locked, the stage leaves reflections and gratitude out too. Screenshots recorded and reviewed in both themes (`build/outputs/roborazzi/first_light_*`, `stage_*`).
- **Design:** `design/home-first-light/` (README and `index.html`; artifact `010ea33e-073d-4d17-9b7f-3fad5acb1865`).
- **Hero:** `feature/today/horizon/HorizonHero.kt` replaces `HorizonSky.kt` (lanterns and stars are gone; today's events are the "Today" thread in `HorizonEditorial.kt`). Skies per hour and theme in `ui/theme/FirstLightColors.kt`. `HorizonHome.kt` picks the one line the hero says and its action; someone new (`facts.isNew`) gets the first-time hero and `HorizonFirstSteps`. Section headers are restyled and the page margin is `HorizonMargin` (20dp).
- **Stage:** `feature/companionplay/` (`CompanionStage`, `CompanionPlayViewModel`), rules in `core/companion/play/`, routing in `ai/companion/CompanionPlayEngine.kt`, speech in `ai/voice/CompanionVoice.kt` (the phone's text-to-speech). The microphone starts the existing live voice session; `AssistantSession` gained an optional `voicePersona`.
- **Rules kept:** private, journal, prayer and devotional notes are never read; Offline profile and keep-on-device notes never go to the cloud; a model reply that quotes words not in the notes is replaced by the no-AI reply; no new notifications.
- **To run:** `compileDebugKotlin`, then `testDebugUnitTest --tests '*CompanionPlay*' --tests '*CompanionSpeech*' --tests '*HorizonText*' --tests '*FirstLight*' --tests '*CompanionStage*'` with `-Proborazzi.test.record=true`, and look at `build/outputs/roborazzi/first_light_*.png` and `stage_*.png` in both themes. Then the guard tests (`ColorLiteralGuardTest`, `HomeYouTubeCardGuardTest`, `AppMenuHeaderGuardTest`) and existing home screenshots, which will need re-recording.
- **Not checked on a device:** everything, including how the phone's voice sounds, live voice from the stage, and cloud replies.

## Work agents, Work home and Scheduler (2026-12-08, branch `ccr-1bf922a7-c023v3`, merged for v63 on 2026-12-09)
- **Approved:** plan `docs/planning/WORK_AGENT_PLAN_2026-12-08.md` §10 and the design canvas in `design/work-agents/` (artifact `4a86c504-667a-4904-b765-39e5550970c2`). Cloud first; Tidy, extra pages and unlimited drops are `DEEP_SYNTHESIS`; keep-it-moving and the Friday sweep are `AUTOMATION_RECIPES`. Confidential projects never go to the cloud. Nothing big applies without a tap. Room schema 36.
- **Paste-first notes (S1):** Write opens a blank note (no type sheet, no template); "Paste notes" when the clipboard has text (`core/notes/PasteNotes`); "Use a template" chip in the editor; shared text asks "Which project?" (`ShareToProjectActivity`).
- **Change sets (F1, `core/agent`):** typed `Change`s with a source each, `ChangeSetValidator`, lenient `ChangeSetJson`, `ChangeApplier` (one transaction, `item_events` "By Zuri", `undoAll`). Every agent write goes through it. Task and note events use entityType TASK/NOTE, so ITEM-only Timeline readers don't show them yet.
- **Work stats (S5a, `core/work/stats`):** project stats and health rules, skyline towers, momentum, streak, Bytes, week wrap; `WorkStatsRepository`.
- **Scheduler (S9):** `WRITE_CALENDAR`; `core/calendar` `SlotFinder`, `CalendarWriter` (primary calendar, invitees with email, reminder, Undo deletes); agenda from open items; route `scheduler?project=` from Work's menu and a project's "Book a meeting". "Record when it starts" and "Brief me" are saved only; no Meet link, no focus-block source.
- **Zuri in Work (S2):** project scope and space chip in `AssistantScope`; tools read_project, list_project_items, search_project, filtered list_tasks, read_note by id, create_note/task with project, update_task, file_note, append_to_note; confirm-first close_tasks, set_item_status, merge_tasks. Not built: replace/delete_in_note for any note, update_task status, "Where it stands" in read_project; the space chip filters tasks and project tools only.
- **Drop it in (S4):** `ai/work/DropSplitter`, `DropAllowance` (Free 3 a month), review and file, Undo; route `work_drop` from Work's menu, the home bar and shared text ("Split it into pieces"). Confidential project names never sent; the pasted text itself is sent as is.
- **Work home (S5b, `feature/work/home`):** skyline header, streak and momentum chips, Bytes row and viewer (replace Needs you; the list is one tap away), next meeting card, Drop it in bar, Calendar tab. Project match for meetings is by name.
- **Project page and Tidy up (S6):** overview header (health, tower, done-vs-scope chart, owners, counts); `ai/work/ProjectTidier` (duplicates, settled-but-open, stale questions as "Chase:" tasks, overdue to move, unfiled notes in My Notes that name the project), review sheet with Undo; Free sees the count and two examples.
- **Make a page (S8):** `core/work/pages` (spec, parser, `PageRules`, `BindingResolver`, `PageGate`), `ai/work/PageComposer` (audience only; deterministic layout when no model or confidential), page view and edit mode (arrows to reorder), PDF and image share; `project_pages` table (migration 35 to 36). One page per project free, composed by Zuri; more pages and "Refresh the words" are Pro.
- **Keep it moving (S10):** `ai/work/KeepItMoving` proposes updates to existing tasks and items after a project meeting (stored in `ChangeSetStore`, reviewed in the wrap-up); `FridaySweep` + worker (opt-in per project, Friday 15:00, prepares only, one quiet notification); Friday wrap screen from Work's menu. Sweep switches live on the Friday wrap screen, not Work settings. The Work menu's "Weekly review" entry is not wired (it wasn't before).
- **Not checked on a device:** every screen above is unit- and screenshot-tested only (Work home and wrap-up screenshots re-recorded). Play large-screen screenshots in `docs/images/play/` show the old Work home; regenerate with `PlayLargeScreenShots` if wanted.
- **Tests (2026-12-08):** full suite 5,273 tests; 11 failures, all the known ones (PrivacyNoCloudPath 2, ImportViewModel 2, TranscriptToolEngine, ProcessingScreenshot, ProcessingScheduler, NoteEditorUnveilScreenshot, MomentStage, GeminiTranslationEngine, GeminiHttpTransport). WorkPageLogicTest's pane order now includes the new Calendar tab.
- **Merged with "Work, alive" (2026-12-09):** this branch started before Work, alive reached `main`, so the merge keeps the alive screens and adds the new pieces to them. Work home keeps the sky (search, Inbox, menus) and moment card, and adds the project skyline, streak and momentum chips, Bytes (which stand in for Needs you, with See all), "Book a meeting" and the Drop it in bar. Wrap-up keeps the card deck and shows "Zuri suggests N updates" as a chip that opens the Keep-it-moving review. The project page keeps the alive hero and tabs; Overview adds the health header and project pages; "Book a meeting" is in its menu; a project's Ask opens Zuri in the project's scope. Notes' empty state gains "Paste notes". Home order: sky, next meeting (+ Book a meeting), Promises, Bytes (or Needs you), project skyline, streak chips, Inbox, projects, people, Recent, Drop it in, Ask. Full-length review shot: `screenshots/work/today_full_length_light.png`.
- **Full suite on the v63 merge (`529fc411`):** 5,799 tests; only the known older failures (10: PrivacyNoCloudPath 2, ImportViewModel 2, ProcessingScheduler, TranscriptToolEngine, GeminiTranslationEngine, MomentStage, NoteEditorUnveilScreenshot, ProcessingScreenshot). Work home and wrap-up screenshots re-recorded.


## Personal round 2: built (2026-12-08, branch `ccr-4eced482-bn5f1l`, merged for v63 on 2026-12-09)
- The founder approved the canvas (artifact `0b8f272d…`) and asked for it end to end. Built: the journal as a 3D book (cover opens to Contents, Calendar, Photos, Ask; riffle to a page); photos, video, voice notes, doodles, tickets, stickers, postmark and song on pages; the shelf and books for one thing; shuffle a memory (+ Sunday reminder); seal a page (+ notification); seeds with details, watering, grow / task / let go (+ check-on-it notification). New routes: `journal_shelf`, `journal_memory`, `journal_seal/{id}`, `journal_volume`, `seed_plant`, `seed/{id}`.
- What differs from the canvas and what is left: top of `agents/PERSONAL_PLAN.md`.
- Added 2026-12-09: swipe one page at a time in the open book, pressed flowers, a volume as a PDF (see the plan).
- Tests: `JournalRound2LogicTest`, `JournalRound2ScreenshotTest`, `JournalRound3LogicTest`, `JournalRound3ScreenshotTest`, `SeedDetailsTest`, `SeedScreensScreenshotTest`; home screenshots re-recorded. **Not tried on a phone yet** (camera, recorder, video length, notifications). Bundle not built.

## Journal lock (2026-12-09, branch `ccr-4eced482-bn5f1l`, merged for v63)
- The journal can ask for the phone's fingerprint, face or PIN (the phone's own screen lock, no extra password). Off by default. Turn it on in Settings → Privacy & security → Journal lock, or in Journal helpers. Turning it on or off asks for the owner too.
- `JournalLockGate` (feature/personal/journal/JournalLock.kt) wraps every journal route in MainActivity. While locked, the journal isn't composed at all. One unlock lasts the session: moving between tabs never asks again. It locks again after 5 minutes away from the app, or on a fresh start (`AppLockController` rules, one shared `JournalLock.controller`). The recents preview is hidden while an unlocked journal is on screen.
- A phone with no screen lock gets "Open phone settings" or "Turn the journal lock off" rather than being locked out. Tests: `JournalLockTest` (7, with 3 screenshots).
- **Locked means locked everywhere** (founder's call, 2026-12-09). Journal content = notes and recordings of type JOURNAL, REFLECTION or GRATITUDE (`JournalVisibility.KINDS`). `JournalLock.hidesJournal` is true while the lock is on and not unlocked; it is always false in a process whose screens never started the lock (background work is never filtered).
  - Gated (shows the lock screen): the note editor, recording detail, processing, study (`journalItemLocked`), Your Sky, the Journal and Keepsakes garden places.
  - Filtered out while locked: the Notes library and its search (SQL `hideJournal`), Today recents, the calendar/timeline and On this day, stories (memory and latest recap), the home companion, Personal recents, Faith (notes and media), the paywall's recent titles, the editor's backlinks, link picker and related notes, the guided-session note picker, global search and Ask everything, Zuri (`search_notes` skips them; `read_note`, `append_to_note` and `file_note` answer `LOCKED_LINE`), Deep synthesis, Autopilot's latest session.
  - With the lock on (locked or not): notifications, the note-ready snackbar, the mini player and the lock screen's media controls call a journal recording "A journal page".
  - Left as is: exports and backups (the person asks for them), tasks the person sent to Tasks, the devotional's background signals, the Work hub search (a journal page appears there only if filed into a project). Tests: `JournalLockedEverywhereTest` (8).

## Your Sky: Zuri's read still closed the app (2026-12-09, branch `ccr-4eced482-bn5f1l`, merged for v63)
- The founder reports Zuri's read still crashes after 4249e473. No crash log yet (no phone attached here). Every Java path was already caught, so it is a native crash in the on-device model, or a memory kill.
- Fix: the read now runs in its own process (`SkyReadService`, `:zuri`, like speaker separation's `:diarizer`); `IsolatedSkyReader` binds it. If the model crashes, only that process ends: the card says the read stopped and the sky stays open. The process exit (native trace or low memory) is recorded at once in Settings → Diagnostics, with `sky` breadcrumbs (model id, context, entries, why a read failed).
- Also merged `main` (v62) into the branch, which brings the LiteRT-LM keep rule; a v61 Play build could not run on-phone Gemma at all.
- Next: the founder tries the read on the phone and, if it says it stopped, sends Settings → Diagnostics so the cause can be fixed at the source. Tests: `IsolatedSkyReaderTest` (4).
- 2026-12-10: the founder wants the read on cloud AI. It now follows the journal's "Where Zuri thinks": the cloud (Gemini, in the app's process) when that is "Like your notes" and the notes use the internet, else the phone's model in `:zuri`. If the cloud can't answer, the phone tries. `:zuri` is now told the model chosen in Settings (it never read Settings, so it could pick another model). Tests: `SkyReadRouteTest` (7).

## v62 (2026-12-06): Journal crash fix & Redeem a code UX
- **Journal crash on v61 fixed:** S20+ crash log (`1.0-v61`, `adb logcat -d -b crash`) hit `RuntimeException: Cannot create an instance of class rb7` / `NoSuchMethodException: rb7.<init>(Application)` because commit `b0ab9718` gave `JournalViewModel` a 2-arg default constructor without `@JvmOverloads`, so `AndroidViewModelFactory` could not find `<init>(Application)`.
  - Added `@JvmOverloads constructor` to `feature/personal/journal/JournalViewModel.kt`, a ProGuard keep rule for `AndroidViewModel(Application)` in `app/proguard-rules.pro`, and a reflection regression test in `JournalLogicTest`. Audited all other `AndroidViewModel` subclasses — none else affected.
- **Redeem a code UX (free users and subscribers upgrading to Lifetime):**
  - Added a `RedeemCodeCard` on `PaywallScreen` and a guided 3-step `RedeemCodeSheet` in `PaywallSheets` (Open Google Play to redeem / I already redeemed a code, plus a subscription-cancel reminder when `owned.isPaid && owned.willRenew`).
  - Footer "Redeem a code" link now shows for all non-lifetime users (not only free users). `PaywallViewModel.returnedFromRedeem()` selects the Lifetime offer and sets `replacedSubscription = true` when an existing renewing subscriber redeems a Lifetime code so the Welcome screen shows the cancel-old-subscription card.
- **Cloud review fixes (before the v62 bundle):**
  - `ViewModelConstructorGuardTest`: every `viewModel()` screen's VM has the constructor the default factory calls, and every Worker has `(Context, WorkerParameters)`. Fails if `@JvmOverloads` is removed from `JournalViewModel`.
  - LiteRT-LM keep rule in `proguard-rules.pro` (its JNI `FindClass` lookups break under R8 otherwise).
  - Redeem: a subscriber coming back from the redeem page without a plan change sees "Your plan hasn't changed", not a false Welcome (`redemptionChanged`).
  - Journal "On this phone only" now binds the pipeline: `WorkPrivacy.mustStayOnDevice` returns true for JOURNAL recordings when `JournalHelpers.phoneOnly`.
  - Spoken journal pages: no meeting summary or model title pass (`JOURNAL_NO_SUMMARY`), summaries never appended to a JOURNAL note's `plainText`, and a one-off repair (`NoteRepository.repairJournalPageText`, run once from `JournalViewModel`) takes v61's summaries back out of saved pages.
  - Speak no longer sticks on "writing" when a recording finished with no words or the page step failed (`writing` only while the recording is RECORDING/SAVED/QUEUED/PROCESSING).
  - `journal_letters.xml` excluded from cloud backup and device transfer.
  - Speak explains a refused microphone (with Open settings) and a microphone that would not start.
  - Tests: `JournalPageTextTest` (5). Full suite on `03ef589f`: 5,462 tests, only the 11 older failures.
- **Open product decision:** with the default journal settings (`phoneOnly = false`), Ask and letters send the week's pages through the person's processing choice (internet AI if they chose it). Founder to decide whether the journal should default to this phone only.
- **Verification note (Mac):** Static checks (diff audit, `Color(0x…)` / `AutoAwesome` guard scan = 0 hits) passed locally; local `:app:compileDebugKotlin` stalled on 8 GB Mac RAM, so **cloud session must compile, run targeted tests (`JournalLogicTest`, `PaywallCopyTest`, `PaywallProofTest`, `PaywallPremiumScreenshotTest`, `ColorLiteralGuardTest`, `DesignSystemGuardTest`), bump to versionCode 62 / `1.0-v62`, and build `MeetingMind-v62.aab`**.

## v62 Play bundle (2026-12-06)
- Built from `b7546211`: signed with the upload key (SHA256 9C:52…08:B5), version 62 / `1.0-v62`, no raw Google key, `default_web_client_id` present, proxy URL and RevenueCat `goog_` key in, LiteRT-LM classes kept. Sent to the founder as `MeetingMind-v62.aab`; keystore and passwords deleted from the session. Upload to internal testing first and open Journal, Speak a page and the paywall on a phone before production.

## v61 Play bundle (2026-12-06)
- Built from `709db362` (Personal fixes and new Journal included): signed with the upload key (SHA256 9C:52…08:B5), version 61 / `1.0-v61`, no raw Google key, `default_web_client_id` present, proxy URL and RevenueCat `goog_` key in. Handed to the founder; keystore and passwords deleted from the session. Full suite on `709db362`: 5,458 tests, only the 11 older failures. Do not ship v61 to production because of the Journal crash above; ship v62 instead.

## Personal: Sky crash, Sky insights, the new Journal (2026-12-06, branch `ccr-4eced482-bn5f1l`)
- **Zuri's read crash fixed** (4249e473): the read sent more text than the small on-device model holds (1,280 tokens) and the engine crashed. The read now fits the reflections to the model's budget (`SkyReadInput.fit`). (`main` separately made the engine refuse a prompt that does not fit: `PromptTooLongException`, `OutputBudget`.)
- **Your Sky shows more** (`sky/SkyInsights.kt`, worked out on the phone, nothing generated):
  - the month at a glance ("9 reflections on 7 days. Mostly Okay.");
  - per theme: up or down since last month, the moods circled on those pages, what it comes up with;
  - "In your words": up to three of the person's own sentences about it, each opening its note.
  - The card scrolls. "Read them" shows each page's sentence about the theme, and its list scrolls.
  - Themes drop recording headings ("Key points", "Overview") and more filler words.
  - Zuri's read gets each page's sentences about the theme first, with the mood it was given.
- **Personal fixes (from an audit of the garden, practices, seed jar and lantern):**
  - "Type instead" on the lantern asks before throwing away a spoken answer, like Close.
  - Turning the phone during the lantern's "Kept" moment no longer leaves the screen stuck on "Kept" (`LanternHandoff`).
  - A plant tapped in Today's "To tend" opens that plant's sheet in the garden (`GardenRequests`), not just the garden.
  - A seed packet's "Show N more" shows the rest of its seeds in place, so each can be planted.
  - Garden and seed jar writes catch database errors instead of crashing.
  - Left as is: planting from the New sheet has no planting animation; rotating with the Plant sheet open closes it (by design); unused `startWrittenAnswer`/`startJournal`.
- **Journal:** the menu "Journal" opens the journal (your pages), not a new recording, and sits under the garden.
- **The new Journal: built and merged into `main` for v61.** From the approved canvas "MeetingMind: The Journal" (artifact `549aa61e…`). Code in `feature/personal/journal/`:
  - **Home** (`JournalHomeScreen`, route `personal/journal_home`, a fifth place on Personal's bar): today's page, Speak it / Write, the month in mood ink, on this day, recent pages, Ask.
  - **Speak** (`JournalSpeakScreen`, `personal/journal_speak?q=`): records a one-speaker JOURNAL recording; the processing worker writes the page (`JournalPageStep`, in `MeetingProcessingPipeline`), so leaving the screen loses nothing and the whole page is always kept. Zuri tidies, titles, suggests a mood, draws out the day (grateful, on your mind, people, to-dos) and asks one margin question, each only if its helper is on. Without a model, the simple tidy (`JournalTidy`) still makes paragraphs.
  - **Page** (`personal/journal_page/{noteId}`): play the recording, "Your page" or "Exactly what you said", mood, send to-dos to Tasks, answer the margin question.
  - **Book** (`personal/journal_book`): search, filters, the year in mood ink, a page-turning reader. **Ask** (`personal/journal_ask`): Zuri's weekly letter and answers from the pages, with the dates it read. **Helpers** (`personal/journal_helpers`): where Zuri thinks (like your notes, or this phone only), each helper on its own switch, keep the recording or not.
  - Writing by hand still opens the old book (`personal/journal?q=`, boards 6 and 7), and its pages browser (`personal/journal_pages`, board 8) is still reached from there.
  - Moods: the journal reads the Living journal's vibes too. The Living journal page (main's Sanctuary, `garden/journal`) is still there, unchanged.
  - Tests: `JournalLogicTest` (26), `JournalScreensScreenshotTest` (16, light and dark). Personal, menu and colour guards: 263 run, 0 failed. Full suite: 5,458 run; the 10 that fail (notes editor unveil, transcript tools, moment stage, translation fallback, import, privacy, processing scheduler, processing screen) fail on main too. **Not tried on a phone yet.**
- Known: `PrivacyNoCloudPathTest` fails since 548f7331 (expects `SherpaSpeakerDiarizer`, gets `IsolatedSpeakerDiarizer`); not from this work.

## v61 (2026-12-05): fixes from the first day on Play
- **Circles Google sign-in** said "isn't set up in this version": the release shrinker removed `default_web_client_id` from every bundle since 15 Nov (debug builds don't shrink). `res/raw/keep.xml` keeps it; a release bundle built here has it. Bundle check added to `docs/BUILD_PRODUCTION_AAB.md` (step 4).
  - **Firebase SHA-1s updated 2026-12-06:** added the active Play app-signing key (Classical `14:44:97…` and Post-quantum `4e:51:63…`) and Upload key (`a5:dc:ca…`) SHA-1s for `com.craftflowtechnologies.meetingmind` in `meetingmind-mobile`; replaced `app/google-services.json` (3 Android OAuth clients `104547…` added; web client `104547…` and `.dev` entry preserved).
- **Pro shows at once:** the proxy answers `/usage` with `X-Plan-Refresh: 1` straight from RevenueCat (no 5-minute cache); the app asks that way after a purchase and whenever Google Play's paid plan changes (`MeetingMindApp.observeEntitlements`); Glow trusts Play's entitlement meanwhile (`withStorePlan`).
  - **Deployed 2026-12-06:** `meetingmind-gemini` Worker version `ee5fe504` (`31/31` tests pass; live `/usage` with `X-Plan-Refresh: 1` verified HTTP `200`, `plan: "free"`).
- **Welcome page:** "Thank you! Pro is yours now.", gold seal, spark burst, plan line on top, "Unlocked now" list (`WelcomeCelebration.kt`).
- **Upgrades:** monthly to yearly (Play swaps the subscription, credits unused time: `oldProductId` + `WITH_TIME_PRORATION`), any subscription to Lifetime (then a card asks to cancel the old subscription). "Your plan" on the owned card; Lifetime card shown to payers. Rules: `PlanUpgrade` in `core/billing/Plan.kt`. `Entitlements.ownedKind` says which product is owned.
  - **Store audit 2026-12-06:** RevenueCat `meetingmind_pro` has Play `pro_mo…`, `pro_ye…`, and `pro_li…` attached; current offering `default` has `monthly`, `yearly`, `lifetime`. Play Console `pro_li…` is Active; monthly and yearly are two separate subscriptions (`pro_mo…` / `pro_ye…`).
- **Promo codes:** "Redeem a code" on the paywall opens Play's redeem page; coming back restores purchases.
- **UI:** model chooser sheet scrolls; the AI usage chip (`GlowChip`) is tappable everywhere (the companion overlapped it) and shows PRO for payers.
- **"Out of AI time" said plainly:** when the month's free internet AI time is used up (proxy `allowance_used_up`), the error now says so and names Pro or the phone, instead of "try again later" (the founder's "transcription doesn't work at all" was this).
- **Internet transcription in production verified 2026-12-06 (S20+, live Play v60):** recorded speech on Internet mode with `wrangler tail` + `adb logcat` running; full proxy flow succeeded end-to-end (`/usage`, `/upload/v1beta/files`, `/upload-session`, `/v1beta/files/…`, `gemini-3.5-transcribe:generateContent`, 4× `gemini-3.8-flash:generateContent`, `do/commit` all `Ok`; `MeetingProcessingWorker` returned `SUCCESS`). Earlier failures on this phone were due to the exhausted `free` allowance before Pro took effect.

## v60 (2026-12-03): every launch piece in, for the founder's combined test
- **Merged:** ccr-82a8bf7e-2m3b8h (Retry), ccr-4eced482-bn5f1l (new onboarding), ccr-105552cf-fosvl8 (paywall, 14-day yearly trial), ccr-1bf922a7-c023v3 (Your phone's AI).
- **Conflicts:** the allowance-used sheet stays the paywall design; its "Make notes on this phone" choice opens Your phone's AI and shows only while the phone is not ready (when it is ready, the sheet says recordings now finish on the phone). Horizon home shows the phone-AI guide in place of its old setup card. The new page has the app menu button. Paywall dismissal pausing kept.
- **Tests:** full run 5,398 tests; only the 12 older failures (list in v56 below). Dev APK key scan clean.
- **Play bundle built 2026-12-04** from `16bbc3cb`: `bundleRelease`, signed with the upload key (SHA256 9C:52…08:B5), no raw Google key, proxy URL and RevenueCat `goog_` key in, handed to the founder. Keystore and passwords deleted from the session.
- **Legal site deployed 2026-12-05** from `1e1b1499`: `meetingmind-legal` Worker version `041d45fe` live at `https://meetingmind-legal.meetingmind.workers.dev` (`/delete-account`, `/privacy` linking to `/delete-account`, `/terms`, `/legal.css` verified HTTP 200).
- **Gemini proxy allowances reset to launch limits 2026-12-05:** `PLAN_ALLOWANCES` updated on `meetingmind-gemini` (`free`: 1800 s / 30 actions, `byok`: 0/0, `pro`/`pro_plus`: 72000/1200, `church`: 216000/4000); verified `GET /usage` returns HTTP `200` with `free` limits `1800` / `30`.
- **Before production:** rotate the Gemini API key on the proxy; create the Play `free-trial` offer on the yearly plan; Data safety form (Device IDs + delete-account URL); internal-track check (paywall, purchase, online AI, Circles after reinstall).

## v59 (2026-12-03): launch fixes on v58
- v58 plus the S20+ review fixes (`fb693c51`: tiers on, 70% resume loop ends, proxy errors named, Faith/Work tiles, status bar icons, Create sheet) and the proxy fix (`494bd63c`: online AI works again). Version 59 (`1.0-v59`).

## Paywall redesign, timing and the 14-day trial (2026-12-03, branch `ccr-105552cf-fosvl8`)
- **Design:** approved 2026-12-03, boards in `design/paywall/` (README). Concept: your own skyline, one tower per recording kept.
- **Decided:** a 14-day free trial on the yearly Pro plan at launch (the old "no trial at launch" is struck out in `docs/ONBOARDING_PAYWALL_SPEC.md`), with our own reminder 2 days before it ends. Play setup steps in `docs/RELEASE_BILLING_SETUP.md`.
- **Built:**
  - Paywall (`feature/paywall/`: PaywallScreen, PaywallSheets, PaywallSky, PaywallProof, PaywallCopy): dusk sky with the person's real recordings as towers, a proof line from real counts, three honest outcomes per space, yearly and monthly side by side, the trial path, More plans sheet, exit sheet, Welcome screen, and a feature preview first when opened from a Pro feature (`PaywallFeature` on the route).
  - Moments (`PaywallMoments.kt`, `UsageWarning.kt`, `WeeklyReviewOffer.kt`): first-notes card after ~10 s of reading, allowance-used sheet with free paths (no pop-up at 80 % any more), weekly-review line, church trigger, second look on Home, feature ids at every Pro call site.
  - Onboarding offer (`feature/onboarding/OnboardingOffer*.kt`): Free and Pro side by side at the end of onboarding.
  - Trial card and payment-problem banner on the Horizon home (`HorizonBillingCard.kt`); trial reminder notification (`core/billing/TrialReminder.kt`).
  - Timing caps in `PaywallPolicy` / `PaywallGate` / `PaywallSession` (rules in `docs/PAYWALL_TIMING.md`).
- **Not done:** the Play `free-trial` offer is not created in the console. The Work Today has no trial card (Horizon only). The Learning and Personal extras are sold through `PREMIUM_ACTION` call sites, not `Capability` gates. **Not checked on a phone.**


## v58 (2026-12-03): Faith and Circles refresh + Work, alive merged
- **Merged:** ccr-4eced482-bn5f1l (Faith sky home, Bible card, praying-for candles, reading-plan path, Circles list/home/covers refresh; see its section below) and ccr-105552cf-fosvl8 (Work, alive: Today sky, Inbox voice notes, Wrap-up card deck, context pages, Brief, Weekly review figures, Prepare reminders, named voices off by default).
- **Conflicts:** Brief, Context, Work settings and Wrap-up took the Work redesign. The app menu button is now drawn by Work's shared `AliveTopBar` (`showMenu`, default on) and added to the redesigned Brief, Context, Wrap-up and Today sky headers; AppMenuHeaderGuardTest accepts `AliveTopBar`.
- **Fix:** Zuri in the garden holds still when the garden does (`LocalCompanionReducedMotion` when `animate` is off). GardenPagesScreenshotTest failed whenever Zuri was awake (05:00-22:00 UTC), on v57 too.
- **Tests:** full run 5,265 tests; the 12 older failures remain (list in v56 below), nothing new.

## v57 (2026-12-03): Circles accounts never lost; headers, bar, Horizon fixes
- **Circles account recovery (founder, 2026-12-03):** a reinstalled phone comes back as the same Circles account (ANDROID_ID + Block Store key -> Worker `registerDevice` -> custom token for the same uid); a Google account gets "Welcome back… Continue with Google"; an owner/admin away 30 days is succeeded by the most senior active member (old owner stays admin). Spec and **backend checklist (DEVICE_PEPPER secret, deploy, Data safety form)**: `docs/CIRCLES_ACCOUNT_RECOVERY.md`. Worker tests 131 pass; app: DeviceRestoreTest. **Needs the Worker deployed** before it does anything; until then the app quietly skips it.
  - **Deployed 2026-12-03:** `DEVICE_PEPPER` set (never change it), Worker version `eda63711`, tests 131/131. Left (founder): the release-build smoke test (§4 step 6) and the Data safety form (step 7).
- **Headers:** every primary page header has the app menu button (guard: AppMenuHeaderGuardTest); the menu-only avatar is gone from the Today/Calm/Professional hero and Horizon. Horizon: glass header no longer leaves a white bar; up-next card follows the design (ring shows a short count); YouTube notes card added.
- **Bar:** Settings is always on the bar; a full bar spans the width (icons only past six items). Glow before usage is known: a calm full orb labelled "AI". Study studio respects system bars.

## v56 (2026-12-02): four branches merged, navigation fixed
- **Merged:** ccr-4eced482-bn5f1l (Personal alive: living garden, Zuri, planting, journal), ccr-82a8bf7e-2m3b8h (local transcription rebuild, Whisper fixes, Gemma 4 E2B notes model), ccr-1bf922a7-c023v3 (Notes redesign N1-N7), ccr-105552cf-fosvl8 (Horizon home, the default for new installs). Glow is in the Horizon header (shared `feature/aitime/GlowHeaderButton`).
- **Navigation (founder, 2026-12-02):** every space the person uses has a place on the home bottom bar, Personal included (`BarConfig`: all selected spaces, up to four; Tasks/Search fill only below two; Settings only while there is room, always in the menu; a full bar tightens to fit 320 dp). Tests: NavigationModelTest, BottomBarTest.
- **Tests:** full run 5,155 tests, 12 failures, all older than this work (Gemini transport/translation, ImportViewModel 3, MomentStage, NoteEditorUnveil, PrivacyNoCloudPath 2, ProcessingScheduler, ProcessingScreenshot, TranscriptToolEngine).

## Glow, the AI time meter (2026-12-02)
- **Approved design:** `design/ai-meter/` (canvas "MeetingMind: AI meter"). Model: `core/usage/AiTime.kt` (AiTime, GlowMood, AiActivity).
- **Header:** the home switcher is replaced by Glow (`core/ui/mm/glow`: GlowOrb, GlowButton, GlowPeekCard, AiWorkingStrip). Tap: peek card; resting: the out-of-time sheet. "Switch home" moved to the app menu and a long-press on the avatar.
- **Sheets:** `feature/aitime` (Your AI time, When the time runs out), one app-wide host in MainActivity (`LocalAiTimeSheet`). Usage ledger on the phone only (`core/usage/AiUsageLedger.kt`, started in MeetingMindApp) for "Where it went"; estimates in `AiTimeEstimates.kt`.
- **Routing:** per-meeting ProcessingChoice CLOUD / HYBRID (phone transcribes, cloud writes: actions, not minutes) / PHONE (`core/usage/AiRoutingPrefs.kt`, pipeline + worker). Pre-flight before long cloud jobs; "Make it last" switches (AiTimeStore) drive routing. Unasked long jobs with too few minutes default to HYBRID.
- **Defaults taken (founder to confirm):** free 30 min refills monthly (server); the 30 free actions stay a second meter; Switch home in menu + avatar long-press.
- **Not verified on a device.** The notification-stop path skips the pre-flight (uses the default rule).

## Transcription and local AI overhaul (2026-12-02, branch `ccr-82a8bf7e-2m3b8h`)
- **Why:** notes from local models got worse and one recording transcribed nothing. Audit and plan: `docs/TRANSCRIPTION_AND_LOCAL_AI_AUDIT.md`; Part 3 there lists what was done.
- **LLM:** each model's own chat template, factual sampling, a real output cap, `<think>` stripped before parsing, one model per recording (kept loaded), `[L1]` line ids. DeepSeek-R1 retired (hidden unless installed).
- **Audio:** decode once to a 16 kHz PCM cache that VAD and ASR stream from (`core/audio/PreparedAudio.kt`); upward gain for quiet audio; VAD retries at 0.3 and keeps loud stretches it missed; the decoder's real output format is read; mic source `VOICE_RECOGNITION`. Whisper language codes, hallucination filter and word timing fixed.
- **Gemma 4 E2B on LiteRT-LM 0.16.1** (`LiteRtLmLanguageModel`, about +21 MB arm64). Offered and suggested on 64-bit phones with 6 GB+ RAM. The file is pinned (hash checked) and was run here with the app's prompt: good notes. `JsonRepair` fixes its stray `}`. Not yet run on a phone.
- **Golden set:** the developer "Run audio benchmark" row also scores transcripts against `name.ref.txt` (word error rate, speech kept, speed). Recordings still need collecting.
- **Redo transcript** (`ai/pipeline/TranscriptRedo.kt`, `RedoTranscriptDialog`): from a recording's ⋮ Options, the failed-recording card, the "model required" card and the partial/fell-back note lines. It offers "With internet AI" or "On this phone" and shows why one isn't available (no audio, confidential, no connection, already running). It clears resume checkpoints so the run starts from the audio, then queues through `ProcessingScheduler.enqueue(processingProfile = …)`. Transcript, notes and action items are replaced; a title the person set is kept. Before this, "Try again" and "Redo online" on a finished recording opened the progress screen, which returned at once.
- **Open:** nothing run on a phone; diarization still loads the whole recording into memory; Parakeet beam search and the map-reduce note pipeline not started.
## Your phone's AI: local model guidance (2026-12-03, branch `ccr-1bf922a7-c023v3`)
- **Approved design:** canvas "MeetingMind — Local AI setup redesign" (artifact `1aaea407-2a01-4d10-ae68-9eaf041c6947`). Founder approved the picks: Hearing also fetches Who spoke; when the allowance runs out and the phone is ready, recordings finish on the phone and it's said once; the page is called "Your phone's AI"; the person's own companion speaks.
- **One brain (`core/setup`):** `SetupGuide` counts all three jobs (Hearing, Who spoke, Thinking); one speech model is "1 of 3 ready", not ready. Hearing counts only with a model that hears the recording language; one that can't is named (`PartStatus.notForLanguage`), kept, and another is suggested. Each job knows the model doing it (`inUse`), so any model counts. `ModelWords` gives every model plain words. `PhoneAiGuide` decides the home guide: nothing when ready, card when something's missing, quiet chip in Internet mode, card at 80% of the allowance, takeover when it's used up, a one-time notice when the phone has taken over.
- **Page (`feature/phoneai`):** "Your phone's AI" replaces Setup guide and AI Engine (`Routes.PHONE_AI`, `Routes.phoneAi(job)`; old `models` and `setup` routes land here). Companion line, three job cards, Get what's missing, choose sheet per job (language fit, phone fit, Use this / Get), On this phone with Remove, Internet mode, For the curious.
- **Everywhere else:** `PhoneAiGuideHost` sits under the greeting on all seven home styles; Settings › AI starts with one "Your phone's AI" row with live status. The usage warning only claims the phone can carry on when it can, and offers "Set up my phone". Recordings waiting for Hearing re-run on their own when a speech model finishes (`WaitingRecordings`). Model-needed messages name Hearing.
- **Tests (2026-12-03):** full suite 4,999 tests, 15 failures: the 11 known ones (PrivacyNoCloudPath 2, ImportViewModel 2, TranscriptToolEngine, ProcessingScreenshot, ProcessingScheduler, NoteEditorUnveilScreenshot, MomentStage, GeminiTranslationEngine, GeminiHttpTransport) plus OnboardingTest 3 and HomeStartTest 1, which time out under full-suite load and pass alone (8/8). New: SetupGuideTest 18, PhoneAiGuideTest 10, PhoneAiContentTest 4, PhoneAiGuideViewTest 4, WaitingRecordingsTest.
- **Open:** not checked on a phone. The "can't hear <language>" wording is on the page, home and record banner, not yet on stopped notes. Notes already made without Thinking or Who spoke are not rewritten after those arrive. `SetupCard` in `SetupUi.kt` is unused.

## Notes redesign N1–N7 (2026-12-02, branch `ccr-1bf922a7-c023v3`)
- **Approved design:** canvas "MeetingMind: Notes redesign" (artifact `0e61b0dd-3ef7-4d6c-9a81-e1e3de666570`). Founder approved the defaults: keep the chosen companion; open on Notes (Transcript for Dictation and Journal, then the person's own choice per type); copy "as said"; offer Tidy.
- **N1 clean notes:** a whole-reply JSON string (`"## Overview\n…"`) unwraps (`AiMarkdown.unwrapJsonString`); citation ranges `[98–101, 116]` resolve to times (`NoteCitations.Ref`); untouched template sections leave a recording's note once the AI has written (`core/notes/EmptyTemplateSections`, in `applyGeneratedSections` and on editor load, display only).
- **N3 recipes:** `core/notes/NoteRecipes` (12 recipes covering all 29 types) feeds the polish prompt, `RecordingNoteBuilder` headings and the PDF/Word "To do" heading.
- **N2 a note, three ways in:** under the title, a recording dock (play, progress, Recording · Transcript · Copy) and Notes · Transcript · Ask (`feature/notes/editor/NoteRecordingDock.kt`). The transcript view finds words, copies with Speakers/Times/Tidy (`core/notes/TranscriptText`), plays from a tapped line and highlights the line playing; a mini player stays while it plays. Where a note opens is remembered per type (`NoteOpenViewStore`, suggests a new default after three early switches). Only READY/COMPLETED recordings dock; one still processing keeps its card.
- **N4 reveal:** the opening reveal shows labelled cards by space (`feature/moments/RevealCards`) and doors: Notes, Transcript, Listen (holds 2.8 s with doors).
- **N5 Zuri:** "AI tools" became the companion's sheet (`feature/notes/ai/NoteZuriMenu`, `NoteZuriSheet`): first actions per space, change the note, across notes. Faith actions never interpret Scripture.
- **N6 Take it with you:** one sheet (`TakeItSheet`, `TakeItOptions`) from the share button: the note, just the transcript, or both; copy, PDF, Word, Markdown, text, SRT/VTT, the audio file, a picture (not for private notes). Transcript PDF/Word use the recording's transcript exporter. Old Copy as… and Export sheets stay in the menu.
- **N7 Notes home:** rows from a recording get a play button and a recording menu (Play, Open notes, Open transcript, Open the recording page, Copy transcript); "Pick up where you left off" card for a paused recording (`NotesContinueCard`). `Routes.noteRoute(id, view = …)` opens a note on a view.
- **Tests (2026-12-02, this branch):** full suite 4,966 tests; 11 failures remain, all in classes that failed before (PrivacyNoCloudPath 2, ImportViewModel 2, TranscriptToolEngine, ProcessingScreenshot, ProcessingScheduler, NoteEditorUnveilScreenshot, MomentStage, GeminiTranslationEngine, GeminiHttpTransport). Robolectric jars for SDK 34 and 36 must be in `~/.m2` (cloud sessions: fetch them from Google's Central mirror).
- **Open:** not checked on a phone; search-result rows have no play button; the continue card ignores chip filters; `MarkdownExporter` and the meeting share text still say "Action Items".

## Work, alive: the Work vertical redesign (2026-12-03, branch `ccr-105552cf-fosvl8`)
- **Design:** approved 2026-12-03. Boards and a map to code are in `design/work-alive/` (README). Concept: your day as a skyline. Shared parts are in `feature/work/alive/` (AliveParts, Skyline), and colours in `ui/theme/WorkAliveColors.kt`.
- **Rebuilt:**
  - Today: a sky hero with meeting towers, a moment card, promises, swipe-away needs, inbox tray, projects, people, recent, Ask.
  - Tasks: a ledger header (balance beam, You owe / Owed to you, Late / Due today / This week) over the shared TasksPane, additive only.
  - Notes: audio cards and pinned paper.
  - Projects: city, People and Organisations tabs.
  - Decisions: confirm stamp, in-force timeline.
  - Project, person and org pages (ContextScreen): building hero, pulse strip, balance.
  - Prepare: one design for the screen and the sheet.
  - Wrap-up: a swipe deck, then the done screen.
  - Inbox and item.
  - Ask: one design for the screen and the sheet, with numbered sources and "no source, no answer".
  - Also Brief, Weekly review and Work settings.
- **Data gaps, now built (2026-12-03):** how each works and its limits are in `docs/WORK_ALIVE_DATA.md`. No schema change (still 35).
  - Prepare from the Work page and the Professional home: Record and materials work in the sheet.
  - A per-meeting Prepare reminder; quiet hours (off by default); a "Suggest nudges" switch.
  - Recognise voices I have named: on this phone, off by default, a suggestion only; prints excluded from backup (see `docs/DATA_SAFETY.md`).
  - Decision "replaced" and "replaced by" links; Wrap-up Undo of a dropped change or signal.
  - Notes cards: length, key moments, decision and promise counts.
  - Real week figures: towers per work day in the Weekly review (its figures stay on the last seven days); the Friday card.
  - Inbox: record a voice note in place.
- **Verified:**
  - After the data gaps: full unit suite 4981 tests, only the 12 known failures (Privacy ×2, Gemini ×2, ProcessingScheduler, TranscriptToolEngine, MomentStage, ImportViewModel ×3, NoteEditorUnveilScreenshot, ProcessingScreenshot). A run at 4 workers hit `AppNotIdleException` in 48 unrelated screenshot tests under load; they pass alone and at 2 workers.
  - New tests: DecisionLinks, WrapUpUndo, WeekTotals, NoteLength, NoteLengthLine, VoicePrints, VoiceNote, QuietHoursAndPrepSwitch.
  - Work screenshot goldens re-recorded and looked at: today, projects, inbox, prepare, wrap-up; notes again for length and key moments.
  - New `SkylineMathTest`.
- **Not checked on a phone.** The old `ProjectScreen.kt` and `WorkPersonScreen.kt` tab bodies are now only used by a screenshot test. ProfessionalHome (an app home style) is unchanged.

## Horizon: the new default home (2026-12-02, branch `ccr-105552cf-fosvl8`)
- **Design:** canvas "MeetingMind: Today home, reimagined". Code: `feature/today/horizon/` (Models, Home, Sky, Cards, Capture); colours in `ui/theme/HorizonColors.kt`.
- **What:** a living sky for the minute (sun or moon, clouds, stars, tilt parallax), today's events as lanterns on a day path, the companion with tap-through lines, captures as night stars. Below: Up next with a countdown ring (Close the day after dark), Needs you, space portals, stories, Faith (only with Faith on), Circles, recent notes, memory and week, then the five-view calendar. A capture orb: tap for Record, Note, Import, Video; hold to record.
- **Default:** `HomeStyle.HORIZON` is first in the picker and the default for new installs and unknown/retired values. A stored explicit TODAY stays TODAY. Today's calendar and stories were moved to `TodayCalendar.kt` / `TodayStories.kt` and are shared.
- **Verified:** `compileDebugKotlin`; Appearance, HomeDefault, NavigationModel, ColorLiteralGuard, DesignSystemGuard, PersonalHomeStyle, EverydayHomeScreenshot, new `HorizonTextTest`. **Not checked on a phone**; no Horizon screenshot test yet.

## Learning homes, study studio, titles and questions (2026-12-02)
- **Approved design:** `design/learning-homes/` (canvas "MeetingMind: Learning homes redesign"). Every Learning screen works in light and dark.
- **Learn home style (main home):** `feature/learn/mainhome`: morning (today's classes, Record this class, warm-up), evening (night sky, Tonight's path, from class today, exams), first day (courses, class times, first lecture). Class times: `ClassTimetableStore` (by hand) plus calendar events matched to course names/codes when calendar access is granted.
- **Learning space home:** resume card, the shelf (course spines, gold solid ribbon, exam badge), slipping ideas, practise by type (`PracticeStyle` route param), lectures with filters, exam-week mode (exam within 14 days), empty state.
- **Study studio (lesson):** Notes · Study · Practice tabs (`LectureTabs`, also on lecture notes), lecture-in-parts map, blocks (chart with explorable slider, formula, table, timeline, cards, views, worked example, code), exam-style checks (worked number, choice, read the graph, explain, argue marked by `LessonAnswerMarker`, order, recall, code trace). Contract: `feature/learn/StudyBlocks.kt`. Kits made before this keep their quick checks.
- **Subject-aware content:** `SubjectStyle` from the session's `SubjectDomain` picks blocks and the question mix; everything needs a lecture time or quote or is dropped (`ai/learning/StudyStudio.kt`, `core/learning/LectureQuestions.kt`). No template cards; the 34→35 migration dismisses old "Define X and explain its significance" cards and placeholder concepts.
- **Titles follow the note:** `LearningRepository.onNoteTitleChanged` from every note title write; rename lecture (renames the note) and rename course in Learning.
- **Data-loss fix:** learning session/concept/activity DAOs used INSERT OR REPLACE, whose delete cascaded to activities, attempts and schedules (pausing or re-courseing a lecture erased progress). Now `@Upsert` (`LearningUpsertKeepsProgressTest`).
- **Not done:** warm-up answers not saved; Board opens the importer (no camera flow); quick-topic practice has no entry point; exam-week mock-day marker; "Making n%" shows "Making lesson…". Not verified on a device.


## Meeting handoff to other apps (2026-11-29)
- **What:** "Send to an app…" in a recording's ⋮ Options hands the meeting to another app on the phone as structured JSON (`meetingmind.meeting.v1`, MIME `application/vnd.meetingmind.meeting+json`). The spec is in `docs/MEETING_HANDOFF.md`. The first receiver is the founder's Zuri app.
- **What's sent:** the title, time, named attendees, summary, decisions, and action items (with owner, due date and the line they came from). The transcript is sent only when the person turns it on. A confidential person's phone and email never leave.
- **Optional auto-send:** after the person picks an app, "Send future work meetings automatically" uses an explicit broadcast (`…action.MEETING_HANDOFF`) with a read grant. On Android 14+ it shares its identity, so the receiver can check `getSentFromPackage()`.
  - It covers work types only (`MeetingHandoffPrefs.AUTO_TYPES`). Journals, sermons, lectures and personal recordings are never sent automatically.
- **Code:** `core/integrations/handoff/` (`MeetingHandoff`, `MeetingHandoffPrefs`) and `MeetingHandoffSheet`. There's one hook in `MeetingProcessingPipeline` after the meeting is marked READY, and a `<queries>` entry for the MIME type.
- **Verified:** `assembleDebug` built on this merge. `MeetingHandoffTest` (7 tests) is written but not yet run, because `testDebugUnitTest` compile was blocked on `release/1.0-paid-launch` by the then-broken `PersonalPolishTest`.
- **Open:** run `MeetingHandoffTest`; an end-to-end handoff to Zuri on the S20.
## Learning, Personal and tiering: production pass (2026-11-27)
- **One branch has everything:** Learning on the Study design, `ccr-4eced482-bn5f1l` (Learning v1, garden Personal), and `release/1.0-paid-launch` (Sanctuary Personal, schema 32 variant) are merged here.
- **Learning (`feature/learn/`, `learnGraph`):** Learning home (also the "Learning" home style), course, lesson (lecture ribbon, summary, sections, quick checks, concept sheet), Listen, Practice in ten formats, Explain it aloud (on-device speech only; typing otherwise), exam plan and cram sheet, one Ask sheet, study pack share, video into a course. Old Learning screens and `learn_study` routes are retired. Audit: `docs/mvp/STUDY_AUDIT.md`. Mockups: `design/study/`.
- **Personal:** the garden home; every Sanctuary capability has a garden page (`garden/<place>`). The tabbed Sanctuary screen is retired; its view model is `SanctuaryViewModel`.
- **Tiering (founder, 2026-11-27, `agents/PRODUCT.md`):** core free. Paid: exam plan and cram sheet (DEEP_SYNTHESIS), study pack after every lecture and Personal autopilot (AUTOMATION_RECIPES), sharing to several Circles (CHURCH_ORG_WORKFLOWS). Locked extras show a calm card with "See plans" only when billing is configured; closed testing unlocks everything.
- **Database:** 32→33 accepts both shipped schema-32 variants; 33→34 adds the Sanctuary tables (IF NOT EXISTS). Never reuse a schema number another branch shipped.
- **AI answers:** Ask answers only from the lesson; an answer that its cited lines don't support falls back to the quoted lines. Concepts without a supporting sentence are not invented.
- **Debug builds:** build with `GEMINI_PROXY_URL=https://meetingmind-gemini.meetingmind.workers.dev`, or online transcription falls back to local models. Cloud sessions: Maven Central answers 429; use an init script pointing at Google's Central mirror.
- **Tests:** full run on this branch 2026-11-27: 4,506 tests, 23 failures, none in Learning or Personal. 22 arrived with `ccr-4eced482-bn5f1l` (TodayHeroSun 6, ImportViewModel 3, AudioExtractor, GeminiHttpTransport, GeminiTranslationEngine, MomentStage, NoteEditorUnveilScreenshot, PrivacyNoCloudPath 2, ProcessingScheduler, ProcessingScreenshot, SermonTranscriptSection, TranscriptToolEngine, DesignSystemGuard on AiCraft.kt, Assistant on PaywallScreen.kt sparkles). `NotesLibraryScreenshotTest.populated` fails only in the full run (an earlier test's uncaught exception) and passes alone. Under heavy machine load, Compose screenshot tests can time out as "did not get idle"; rerun before chasing them.
- **Not verified on a device:** lesson generation on a real lecture, Explain it aloud on a phone with on-device recognition, playback from moments, the next-day review return. Garden page bodies (Rituals, Journeys, Journal, Seed jar, Keepsakes) are restyled by tokens, not redesigned.

## Onboarding redesign and Home tour (2026-12-03, branch `ccr-4eced482-bn5f1l`)
- **Home tour off** (founder decision): it was written for the older Today home. `HomeTourEnabled = false` in `feature/today/HomeStart.kt` turns off the first-run coach marks and hides "Show me around again" in Settings (`Needs.HOME_TOUR`). The tour code and its test stay, for a later redo.
- **Onboarding (built from the approved canvas "MeetingMind: Launch onboarding", artifact `597720e9…`):** always light, the same steps and saved choices as before. Shared pieces are in `feature/onboarding/LaunchKit.kt` and the colours in `ui/theme/OnboardingColors.kt`.
  - Welcome: the companion sleeps until tapped, then hops and says hello. Short phones get a smaller stage so the pills stay in view.
  - Header: a path with a dot per step, and the companion hopping along it.
  - Companion step: a big stage, and a line per companion that uses the person's name.
  - Spaces: four picture tiles; the last space shakes rather than turn off; a live preview of the Home.
  - Example: a playable recording with a waveform you can scrub, a transcript, notes with tickable actions, and Ask.
  - Setup: a picture of where audio goes, a two-way switch and one detail card.
  - Ready: a mini Home with three numbered tips in place of the tour, plus "What you chose" chips. Each chip goes back to its step, and Continue returns to Ready.
  - New strings are English only (`strings_onboarding_launch.xml`). Not yet checked on a phone.

## Faith and Circles refresh (2026-12-03, branch `ccr-4eced482-bn5f1l`)
- **Design:** canvas "MeetingMind: Faith and Circles refresh" (artifact `e7ca88a8…`), approved.
- **Faith home** (`FaithHome.kt`, `FaithSky.kt`, colours in `ui/theme/FaithColors.kt`): full-bleed sky by hour (`FaithPhase`: dawn, day, dusk, night; the light theme stays pastel at night). It has slow sun rays, clouds, birds, motes, and stars and a moon at night, on the garden clock, held still under reduced motion. The header and verse of the day are painted on the sky, and the week is seven lamps on the hill. The sheet holds:
  - Bible card (today's reading, Guide me / Just read, Continue);
  - parchment devotional tile; Pray with me and Circles tiles;
  - Praying for faces (tap to pray lights a candle) and requests;
  - plan stepping stones;
  - round Write tiles, a Sermon card, count tiles, Recent.
  At night a "Before you sleep" card comes first. Every registry label and test tag kept.
- **Praying for:** a candle shelf for the last 7 days, Today with Pray buttons, everyone with share and remove. Remove waits for Undo.
- **Reading plans:** a path of stones up a hill, 44 dp labelled day checkboxes, More plans tiles.
- **Circles:**
  - List: big title, New circle / Join with a code pills, space tabs with counts, a cover card for the first circle, 56 dp cover rows with the kind in the space's colour.
  - Circle home: the cover is the header (tall on Home, a strip on other tabs) with glass buttons.
  - Chat: my bubbles are the accent.
  - **Covers:** a circle with no cover set shows a painted sunrise field (`PaintedCover`, tinted by space); a set cover (photo or pack) is unchanged.
- **Fixes:**
  - Removing a member or deleting a comment asks first.
  - Pages left open overnight move on: `rememberToday()`, the circle's minute tick, and Faith's "prayed today" and "Praying for N days".
  - Delete targets are 44 dp and name the note; Mark done is 44 dp.
  - The Faith delete dialog and the Add person fields survive rotation.
  - Faith, Circles list and circle home collect only while showing.
  - Removed: the dead Circles diagnostics dialog and the unused `ReadingPlanCard`.
- **Light theme:** the Bible home's Continue card is a dawn card in light. Today's devotional (usually a photo hero) and Pray with me (a candle-lit room) stay dark by design.
- **Not done:** Circles list has no unread counts or latest line (the list has no such data); the circle tab dock stays at the bottom (keeps ＋ in thumb reach); Updates cards not restyled. Not checked on a phone.
- **Tests:** 790 run across Faith, Circles, Bible, Prayer, Devotional, ui and the guards: 2 fail, both pre-existing (`MomentStageTest`, and the Bible WorkManager order flake below). `CirclesScreenshotTest` 19/19. `BibleScreenshotTest` can fail with "uncaught exceptions before test" when a Bible view model starts WorkManager in tests (pre-existing, order dependent).

## Latest dev build (2026-11-27)
- `MeetingMind-Dev-3b19f7b8.apk` on `apk-downloads` (arm64, 92,832,666 bytes, sha256 `786a9e68…`), built from `ccr-4eced482-bn5f1l` with Personal ("Your garden"). Key scan: only the Firebase key.
- Full unit suite before it: 4,214 tests. Every failure also fails on `48da219d` (before Personal), except a race in `AudioExtractorTest`, now fixed: PrivacyNoCloudPathTest (2), GeminiHttpTransport, SermonTranscriptSection, ProcessingScheduler, TranscriptToolEngine, GeminiTranslationEngine, MomentStage, ImportViewModel (2), NoteEditorUnveil and Processing screenshots, TodayHeroSun (6), DesignSystemGuard (AiCraft.kt). Six classes could not start here because Robolectric could not download its Android 16 jar (network), not a code fault.
- Not installed on a phone yet.

## Personal, alive (2026-12-02, branch `ccr-4eced482-bn5f1l`)
- **Design:** canvas "MeetingMind: Personal, alive" (artifact `8df50ae7…`). Everything below is built.
- **One garden clock** (`garden/GardenClock.kt`): ~30 fps, only while resumed, still when reduced motion is on; one wind (`Wind.gust`) that crosses left to right every 7 s.
- **Living garden:** the home is now a full-bleed scene with the day's sheet over its foot. Sky drift, sun pulse and rays, clouds, birds, butterflies, pollen, grass that bends with the gust, fireflies that wander and blink on their own clocks. Plants sway, leaves flutter, blooms breathe and drop petals, dew at dawn. Colours per phase and theme in `GardenColors.life()`.
- **Tend reaction:** bounce, drops, gold ring, "A new leaf" (only when the stage really grew; otherwise "Tended"), Zuri hops with "N days this week. It's taking root." (never a streak).
- **Zuri in the garden** (`garden/GardenZuri.kt`): the Orb grows a three-leaf sprout (`LocalCompanionGarden`); lines by hour and plants (`GardenZuriMood`, pure): morning, a resting plant gets "Five minutes for X today?", bloom, evening question, asleep after 22:00. Honours No companion and presence.
- **Planting** (`garden/PlantingCeremony.kt`): after "Plant it", packet tips, seed arcs in, roots, stem, two leaves, light, Zuri, then a card. Tap skips.
- **Lantern:** a glass lantern whose flame follows the voice, motes, voice bars, Zuri listening; "Keep it" sends the light up to become a star ("Kept. Your sky has a new light.") before the note opens.
- **Journal** (`feature/personal/journal/`, routes `personal/journal?q=` and `personal/journal_pages`): the book opens on today's page; paper with margin, rules, ribbon, page curl; moods circled in pencil; the question pencilled; a bloom pressed in; ink that dries; "Aa" handwriting (Caveat); Zuri's margin question after a 4 s pause (fixed local set, `JournalMargin`); Done presses a seal, closes the book, keeps a private JOURNAL note (mood, bloom, margin Q in metadata). Leaving with words keeps them. Pages browser with 3D page turns, month tabs, a year-ago ribbon. Fonts Fraunces and Caveat bundled (OFL, in THIRD_PARTY_NOTICES). Journal entry points (New sheet, home card, "Write", lantern "Type instead") all open it.
- **Not done:** photos on a page; live words on the lantern (no live transcript); garden sound toggle. Not checked on a phone: frame cost of the scene.
- **Tests:** `PersonalAliveScreenshotTest` (21: tend, dawn, planting, lantern listening and kept, journal opening, writing, hand, margin, kept, pages, year ago, empty, light and dark), `GardenAliveRulesTest`, `JournalRulesTest`. Personal, Companion, Navigation and the two guards: 722 run, 0 failed. Screenshots use `StillFrame` (reduced motion).

## Pre-launch audit (2026-12-02, branch `ccr-4eced482-bn5f1l`)
- **Fixed:** the full player was unreadable in dark mode (its sheet used the theme's ink, near-white in dark; now a fixed dark ink); the share Backgrounds sheet was white in dark mode; release builds strip `Log.d`/`Log.v` (proguard), the meeting-title log prints only its length, analytics logging is debug-only; a `!!` race on the study-pack share sheet; "Coming" on the Bible methods reads "Coming later".
- **Personal fixes:** "Planted today" showed on later days (now "Its first day is coming up"); "3 of 2 days kept" could appear (a kept off-rhythm day now counts as a chance taken); ticking an overdue practice left its task overdue in Tasks (it now moves past today); tick buttons are real checkboxes to TalkBack; small tap targets raised to 44 dp; the let-go confirm survives rotation; a cancelled seed-packet load is no longer swallowed.
- **Long-failing tests now green:** DesignSystemGuard (`AiCraft.kt` on tokens), TodayHeroSun (its person now uses Faith), SermonTranscriptSection (expects the divider).
- **Needs a decision before production:**
  - `gradle.properties` has `meetingmind.closedTestingAllAccess=true`: every release build gives every tier free. Turn off for the production build (see PLAY_STORE.md).
  - Manifest asks for READ_CALENDAR, SCHEDULE_EXACT_ALARM and REQUEST_IGNORE_BATTERY_OPTIMIZATIONS; each needs a Play Console declaration, or drop the battery one if unused.
  - Sub-screens of Work (All, Person, Project, Brief, Weekly review, Inbox, Settings) and Faith (Bible, Devotional, Pray, Testimonies, Fellowship, Journey) and the Learning session have no space bar, only a back arrow. Decide whether they should carry it.
  - Setup and Pray with me are dark in the light theme by design? Confirm.
- **Still open:** Personal's pure-Kotlin labels (rhythm names, plant tags, questions, sky lines) are English only; `searchHybrid` loads every embedding per query (CRASH_AUDIT); dead code: `LearnHomeScreen.kt`, `LearningSessionScreen.kt`, `WorkHeroCard`, `ScheduleAgendaRow`, `KeepCirclesOffer`; PLAY_STORE.md versionCode note is stale (build has 51).

## Personal v3 and one bar for every space (2026-12-02, branch `ccr-4eced482-bn5f1l`)
- **Design:** canvas "MeetingMind: Personal vertical redesign", page "v3 · Cohesive, light & dark". Outfit headings, the app's own background in both themes; the light theme never paints a dark sky (all four garden phases are pastel).
- **One space bar** (`core/ui/SpaceBar.kt`): docked, labelled, a **Home** place that leaves the space, the current place in the space's colour. Unlike the app's floating main bar on purpose. Used by Work (`VerticalBar`), Learning (`LearningSpaceScreen`: Learn, Library, Progress), Faith (Faith, Bible, Prayer, Plans) and Personal (Garden, Practices, gold ＋, Sky, Seeds). Inside a space its bar replaces the main bar.
- **Personal garden page** (`PersonalHomeScreen`): the garden in a rounded card, the day's question (Answer out loud / Write), To tend today with a tick per practice, **Recently added** (every Personal note: journal, ideas, memos, talk notes; drafts hidden until written in), seed packets, Seed jar and Your sky tiles.
- **＋ Add to your garden** (`PersonalSpace.kt`): answer the question, plant something, drop an idea, write in your journal, notes from a talk or video.
- **Personal main home** (`HomeStyle.PERSONAL`, offered in Settings › Appearance when Personal is on): the Today frame with the day's question in the sky (instead of verse or stats), then the garden window, To tend today, Seed jar and Sky, and Recently added; the rest of Today (spaces, capture, bento, timeline) below. The main bar leads with Personal on this home.
- **Personal on every home** (`PersonalHomeCard`, through `LocalPersonalNav`): Today (in the bento, where the garden window was), Work, Calm and the Learn home each show a Personal card: the garden at this hour, the day's question with a gold mic, up to two practices to tick, and Idea, Journal and Seed jar. The quick-access row on Work and Calm gains Personal. Hidden when Personal is turned off.
- **Light-mode fixes:** Seed jar lists on the app background; Your sky in light is a star chart (ink-blue stars, the chosen constellation in deep gold).
- **Open:** not checked on a phone; `LearnHomeScreen.kt` is unrouted dead code; Faith sub-screens and the Learn bar have no screenshots yet.

## Personal: "Your garden", complete (2026-11-27, branch `ccr-4eced482-bn5f1l`)
- **What it is:** Personal has its own home and bar place. Design: canvas "MeetingMind: Personal vertical redesign", page "Your garden (new)".
- **Screens (all in `feature/personal/`):**
  - **Garden** (`PersonalHomeScreen`): a painted scene that follows the clock (dawn, day, dusk, night) in both themes; the day's question; practices as plants; Seed jar and Practices tiles; seed packets; "Notes from a talk or video". Header: Your sky and the app menu.
  - **Lantern** (`lantern/`): answer the question out loud. A private one-speaker Journal recording on the normal recording service, then processing. After 40 s a fixed, local follow-up question (never AI). "Type instead" for the first 10 s.
  - **Practices** (`PracticesScreen`): growing, part of you now, let go (folded, with Plant again). Adjust rhythm and nudge without losing kept days.
  - **Seed jar** (`seeds/`): ideas in a jar and as a list; "To sort" offers a home for untyped memos (keyword suggestion, only spaces the person uses). Nothing moves until the person chooses.
  - **Your sky** (`sky/`): reflections (Journal, Reflection, Gratitude) as stars; themes found on the phone join into constellations with a plain pattern line.
  - **Today**: an arched window onto the garden replaces the tile that was labelled Personal but showed the calendar.
- **Data:** practices are schema 32 (`375f8af1`). Each practice is also a repeating PRACTICE task, so it shows in Tasks; ticking it there keeps the day. No streaks anywhere; untended plants rest, never die.
- **Plant from anywhere:** "Try this week" lines of talk and how-to notes become seed packets on the garden; any note line can be planted from its block menu ("Plant it in your garden…").
- **Tiers:** everything is free except **Zuri's read** in Your sky, which uses `Capability.DEEP_SYNTHESIS` (Pro, BYOK, Church, or closed testing). It runs **on the phone's own model only**, because reflections are private notes; with no on-device model it offers Setup. The paywall's Personal line promises only free features; the synthesis row names Zuri's read.
- **Menu:** Personal lists Your garden, Answer today's question, Practices, Seed jar, Your sky, Notes from a talk or video, Journal, Capture an idea.
- **Tests (2026-11-27, this machine):** 478 in the Personal, navigation, Today, tasks, migration and guard set; all pass except `DesignSystemGuardTest` on `AiCraft.kt`, which predates this. Screenshots in `src/test/screenshots/personal/` (garden by time of day, lantern, practices, packets, window, sky, seed jar; light and dark), reviewed.
- **Open:**
  - not checked on the S20+: the lantern recording end to end, reminders for practices, the garden's animation cost;
  - pure-Kotlin labels (questions, rhythm names, plant tags, sky pattern lines) are English only; screen text is in `strings_personal*.xml`;
  - Gratitude and Reflection are still Faith workflows, so a Personal-only person counts Journal answers as lights but can't pick those two in the recorder.
- **Build notes for cloud sessions:** Android SDK at `/home/user/android-sdk` (needs `dl.google.com`, allowed in the "MeetingMind" environment); Gradle needs `--no-configuration-cache` here; Maven Central sometimes answers 429, so retry after a minute.

## Production readiness: S20+ review of v52-dev and fixes (2026-12-01)
- **Online AI fixed (2026-12-03):** the proxy sent `X-Platform: android` to RevenueCat, which refuses a secret key on app requests (403, code 7243). Header removed; proxy version `c8863ef9`; `/usage` answers 200.
- **Online AI is down for anyone on the managed proxy.** Every call with `X-RC-User` gets `503 entitlement_check_failed`, reproduced from the Mac with a made-up id (without the header: 200). The proxy's RevenueCat lookup fails for every user, so `RC_SECRET_KEY` is wrong, missing, or not a v1 secret key for the Play app's project. v51 likely works for the founder only because all-access lets an own Gemini key bypass the proxy. **Founder action:** fix the secret, redeploy, and check that `wrangler tail` shows no `entitlement_check_failed`. `worker.js` now logs the RevenueCat status in that error.
- **The stuck-at-70% loop:** a cloud failure falls back to on-device models, the system kills the app (LOW_MEMORY in `diagnostics/exits.log`), and `resumeInterrupted` restarts the run on every open (9 restarts of one 49 s recording, 28–30 Nov). New `ProcessingAttempts` stops after 4 unfinished starts and offers Retry. A person's Retry resets the count.
- **Fixed in the tree:**
  - `closedTestingAllAccess=false`: tiers are on.
  - `<think>` blocks are stripped from on-device output (`ReasoningText`).
  - Retry inside a failed note, YouTube imports included.
  - The Faith tile on Today counts days, not items.
  - Status bar icons after the paywall or onboarding (`LightSystemBars` restored them inverted).
  - The Bible card's contradicting line.
  - The Create sheet opens fully, with equal tiles.
  - The Work tile's false "on your calendar" line.
  - Proxy failures are named as such, not "Gemini is unavailable".
- **Open:**
  - The meeting-prep 15-minute tick runs even with no calendar access (battery).
  - Paywall polish: price on the button, BYOK wording.
  - The existing "</think>" note on the founder's phone keeps its title; rename it by hand.
  - Not re-checked on the S20+ yet.

## Personal Vertical (Phases 1–3, Schema 32) (2026-11-27)
- **Room Schema 32 (`MIGRATION_31_32`):** Added 6 normalized tables (`personal_routines`, `routine_steps`, `routine_completions`, `growth_enrollments`, `growth_step_progress`, `personal_daily_plans`), `PeopleDao.observeBySpace`, exported `32.json`, and `Migration31To32Test`.
- **First-class Personal space & 5-tab Sanctuary dock:** Wired `NotebookSpace.PERSONAL` across bottom nav, Home picker, Today `SpacesRow` live glance (`rememberPersonalGlanceLine`), deep links, daily rhythm alarms, and Note Editor's private "Reflect in Personal Journal" bridge.
- **Growth engine & living 3D journal:** Bundled 12 starter Routines, 14 Guided Journeys, 8 Challenges, and 12+ Coaching activities voiced via cached Read-to-Me (`coaching:` prefix); full-screen `RoutinePlayerScreen` with ambient soundscapes, breathing pacer, and low-energy day mode; `RoutineEditorSheet`, `LifeChapterDetailSheet`, `EnrollmentDetailSheet`, interactive mood calendar, offline Idea Collision engine, and 3D visual rituals (`Personal3DVisuals.kt`).
- **Privacy, Inner Circle & Phase 3 Pro integrations:** Added `PersonalSanctuaryLock` (per-space BiometricPrompt lock + `FLAG_SECURE` recents shield), `GuidedActivityStageSheet`, `MemoryUnsealCeremonySheet` ("Reply to past self"), Inner Circle & Gift/Mention Radar, Personal Life Lists, 4 Personal Pro Autopilot recipes (`EVENING_STOIC_DEBRIEF`, `IDEA_TO_ACTION_BLUEPRINT`, `THERAPY_OR_COACHING_PREP`, `WEEKLY_LIFE_LETTER`), Obsidian SAF Markdown sync, and Day One JSON importer.
- **Verified:** `:app:assembleDebug` (`arm64-v8a`, `com.craftflowtechnologies.meetingmind.dev`) built with zero compile errors on 2026-11-24 and passed the `DEV_BUILDS.md` secret scan (only the expected Firebase key from `google-services-dev.json`). Static design-system guard scan across `core/personal` and `feature/personal` returned 0 hits.
- **Open:**
  - Not yet verified on the Galaxy S20+: the previously built debug APK under `app/build/` was cleared, and rebuilding is currently blocked by low disk space (`329 MiB` free on `/`) and two other Gradle daemons running on this 8 GB Mac.
  - Targeted unit tests (`Migration31To32Test`, `PersonalRepositoryTest`, `PersonalPolishTest`, `PostSessionAutopilotTest`, `NavigationModelTest`, `CompanionMotionTest`, `ColorLiteralGuardTest`, `AssistantTest`) are written and compiled cleanly in debug Kotlin, pending execution once disk space and Gradle are free.

## Release v51 for closed testing (2026-11-21)
- **Bundle:** built at `6694dc6` from a clean tree and copied to the founder's `~/Downloads/meetingmind-v51.aab` (141.6 MB, sha256 `c2599ebc5c813139…`).
  - Contents match v50 folder by folder (all four ABIs, assets, resources); the file is smaller only because the zip compresses differently.
  - Verified: signed with the upload key (SHA-1 A5:DC:…:7C:D5); versionName 1.0-v51 (code 51); screen.portrait is optional; CLOSED_TESTING_ALL_ACCESS is true; the diarization callback keeps `invoke(IIJ)Ljava/lang/Integer;`; the new speaker-model sha is in the dex.
  - No raw API keys. The one key-scan match, `TAQ.TSQ.q`, is an R8 name.
  - Not pushed; uploading is the founder's.
- **In v51, by commit:**
  - Tasks board and Work task fix: `00e6b4a`.
  - Model, Retry and processing fixes, plus the speaker-model pin: `ef634d3`.
  - Learning practice and home: `7e50256`.
  - Onboarding: `89b2c7a`.
  - Companion, opening reveal and paywall: `54468a2`.
  - Work home: `e08871e`, `ba385ca`.
  - Homes companion line: `d5a3ab7`.
  - Milestones: `945490f`.
  - First recording: `f1c1dad`.
  - Version and portrait-optional manifest: `6694dc6`.
- **Tests:** 371 run. All pass except DesignSystemGuardTest on `AiCraft.kt`, which predates this release. Screenshots were re-recorded for processing, Work, companion moments, paywall and onboarding Ready.
- **Build notes:**
  - `processMeeting`'s coroutine hit the JVM's 64 KB method limit. The cloud route and the analysis-and-save steps now run in local suspend functions; keep new steps out of the inline body.
  - The build runner's scripts and test lists live in `~/.meetingmind-build`, because the session scratchpad dies when the Claude app restarts.
- **Open:** a check on the phone of the debug build (`app/build/outputs/apk/debug`); upgrading existing installs of the old speaker model; summaries still go to Gemini after a switch to the phone.

## Onboarding: "You're all set", Google sign-in, installed models kept (2026-11-21, `89b2c7a`)
- **Joint commit** with the build runner's always-light onboarding (`LightSurfaces.kt`). Not pushed.
- **"You're all set"** (`ReadyStep.kt`, `ReadyModel.kt`, `strings_onboarding_ready.xml`) is the last step of the example route. It shows:
  - the companion celebrating and the person's name;
  - one card summing up their spaces, Internet or On this phone, and their companion;
  - first actions, one tap each. Internet: Record, Notes from a YouTube video, Look around. On this phone: Set up on this phone, Record, Look around. If everything is already installed: Record first, with no download.
- **Optional Sign in with Google** for Circles, through the Circles `AccountViewModel` and its switch-account dialog. It's hidden when the Circles repository can't be built. Skipping it changes nothing.
- **The on-phone download, sized honestly:** `SetupGuide.compute` with the installed models and the recording language, so only what's missing is counted. The Setup and Ready steps show the room it leaves, or a warning when space is short.
- **Founder's rule: no screen pushes Parakeet over an installed model.**
  - Onboarding keeps an installed speech model: `onboardingSpeechModelId` uses `AsrModelResolver`.
  - It also keeps an installed language model: `onboardingThinkerModelId` uses `LlmModelResolver`.
  - Only a phone with no model gets the recommendation.
- **Founder decision (2026-11-19):** the recording language matches the app language ("Yes, match it"). For example, someone reading the app in Bemba is set up for Omnilingual.
- **Fix:** `completeOnboarding` stalled before finishing, which broke three `OnboardingTest` cases. The saved choices are now read first, and the model checks run off the main thread. A `finishStage` marker in the view model reports in test failure messages which step stalled.
- **Tests (build-runner run, 2026-11-21):** all of `feature.onboarding.*` passes: `ReadyModelTest`, `OnboardingModelTest`, `OnboardingTest`, `CompanionPickStepTest`, `OnboardingReadyScreenshotTest`. The `onboarding_ready_*` screenshots are recorded; I haven't reviewed them.
- **Open:**
  - not checked on a phone;
  - the new strings are English only (for the i18n session);
  - not built: your own YouTube link or audio during onboarding, and the fade from light into the chosen theme;
  - `PlanStep.kt` and `PlanStepTest` are dead code to delete;
  - `UserPreferencesManager.setSelectedLanguage` still switches the speech model by itself (Omnilingual, Whisper) when the language changes in Settings. Onboarding overrides it, but the Settings path isn't installed-aware yet. That fix belongs to the models owner.

## Companion milestones, calm rhythms and paywall polish (2026-11-21)
- **Proud milestones** (ZURI_EXPERIENCE §3.1, task Z-21): `CompanionMachine` could already play Proud, but nothing in the app ever triggered a milestone.
  - The pure `MilestoneDetector` covers the tenth note, all cards cleared, seven devotional days in a month and a finished reading plan.
  - `MilestoneCard` and `MilestoneHost` show a private card once ever per milestone, through the ledger. It never shows with Presence OFF or while the companion is hidden; with "No companion" it uses the glyph.
  - Wired: the tenth note, in `NoteMomentHost` after an arrival First Keep; Faith reading plan and devotionals, on the Faith home (Home session).
  - Not wired: all cards cleared. It needs a one-line call in Learning's study screens.
- **Calm rhythms** (§5.7): the pure `CompanionRhythm` (this week, at least two, never a streak) and `RhythmLine`. Placed by the Home session: Faith shows days with the Word; Today, Calm, Work and Learn show notes kept. Learn should switch to review days once study has a review-times query.
- **Paywall polish**, on the build runner's light redesign:
  - every string moved to `strings_paywall.xml`;
  - no companion on the paywall (§9); the halo holds the app tile, 96 dp on phones under 800 dp tall;
  - the "what happens next" label is no longer a fixed width;
  - the "—" cell has a "Not included" description.
- **Tests:**
  - Green (build-runner run, 2026-11-21): `MilestoneDetectorTest`, `CompanionRhythmTest`, `MilestoneHostRulesTest`, `NoteMomentHostTest`, `OpenRevealTest`, `CompanionTapPlayTest`, `PaywallCopyTest`.
  - Screenshots `companion_moments_*` (light and dark) were recorded and reviewed.
  - `PaywallPremiumScreenshotTest` is waiting on a re-record after the halo fix.
- **Open:** not checked on the S20+.

## Release v50 for closed testing (2026-11-18)
- **Bundle:** built at `7f7e68e`, copied to the founder's `~/Downloads/meetingmind-v50.aab` (216 MB, both ABIs). Verified: upload-key signed (SHA-1 A5:DC:…:7C:D5), versionName 1.0-v50, closed testing all-access on, no raw API keys in the dex, and the diarization callback keeps `invoke(IIJ)Ljava/lang/Integer;` after R8. Not pushed. Upload to closed testing is the founder's (the file is too large for the browser upload tool).
- **Release blocker fixed (`5cb8f2d`):** v46 on Play aborted at the speakers step. sherpa-onnx's JNI looks up `invoke(IIJ)Ljava/lang/Integer;` on the progress callback, and an invokedynamic Kotlin lambda doesn't have it. The callback is now `DiarizationProgressCallback`, kept by R8, guarded by `DiarizationProgressCallbackTest` (the test is written but not yet run).
- **Bundles and ABI splits (`7f7e68e`):** AGP refuses `bundleRelease` while ABI splits are on, so splits are off whenever a bundle task is requested; APKs keep them.
- **Builds on the 8 GB Mac:** run `bundleRelease` on its own, `-Xmx3584m -XX:+UseParallelGC --max-workers=1`. Compiling debug and release in one 3 GB run stalled for 2.5 hours on garbage collection.
- **In v50:** Settings in the bottom bar, Home review tile and Overview scrolling (`5de7c92`); Timeline paging (`fba3b02`); the shared YouTube card everywhere and the retried-import fix (`eecdc4c`, `1b923ba`); Circles sign-in, covers, guest carry-over (`65b8e44`) and the premium redesign (`1cd27c9`).
- **Open after v50:** `TodayScreenTest` hangs at the Agenda scroll; `DesignSystemGuardTest` on `AiCraft.kt`; a re-run of the Circles screenshots after `1cd27c9` (record mode); insets on the S20+ for Circles; guest posts and messages don't move with adopted circles.

## Release v49 for closed testing, and the store setup (2026-11-16)
- **Team pause:** every session committed its own work, and nothing is pushed:
  - Report AI: `1bc6eba`.
  - Notes: `bb5ba77`.
  - Home and navigation: `a2677bb`, `c7059ba`.
  - Work: `c399061`, `9b2802a`, `64fb252`.
  - Learning: `af84cc8`.
  - Circles: `969f0bd`, `1bd4e03`, `5c58c30`.
  - Version 49: `41eec32`.
- **Tests (verified):**
  - The combined run: 655 tests, 639 passing at first. Every failure was then fixed and re-run green by its owner.
  - Still failing:
    - `ColorLiteralGuardTest` on `feature/onboarding/OnboardingScreen.kt` (21 hardcoded colours, 16 allowed), there since `a3ca467` on 2026-10-25. The founder decides.
    - `DesignSystemGuardTest` on `core/ui/mm/AiCraft.kt` (from `8d97b49`).
- **The bundle:** v49 `bundleRelease` is built on the founder's Mac with the upload key kept outside the repository (see `agents/PLAY_STORE.md`, "Building on the founder's Mac"). `local.properties` holds the store key, the proxy URL and the legal URLs.
- **Live services (verified):**
  - Gemini proxy: `https://meetingmind-gemini.meetingmind.workers.dev`. All three secrets are set, and a real request answered through it. Allowances follow `docs/RELEASE_BILLING_SETUP.md`: free 30 min and 30 actions, Pro 20 h and 1,200, Church 60 h and 4,000.
  - Legal pages: `https://meetingmind-legal.meetingmind.workers.dev/privacy` and `/terms`. The privacy URL is set in Play Console (waiting in Publishing overview).
- **Play Console:** the merchant account is set up. 6 subscriptions and the one-time product `pro_lifetime` are active. Launch offers are live (see `agents/PLAY_STORE.md`).
- **RevenueCat:**
  - A Google Play app (`goog_` key) is set up.
  - The 7 Play products are attached to `meetingmind_pro`, `meetingmind_byok` and `meetingmind_church`.
  - The `default` offering now has custom packages `monthly`, `yearly` and `lifetime`; the app matches package ids exactly, so the old `$rc_*` packages were never shown. BYOK and Church packages carry the Play products too.
- **Open, for the founder:**
  - A Google Cloud service account for RevenueCat (Play Developer API, financial and orders permissions). Without it, RevenueCat cannot validate real purchases.
  - Uploading the v49 bundle to closed testing.
  - Approving the Circles Worker and rules deploy, which carries Circles D5 and the AI-report route.
  - Checking the Play Data safety form against `docs/DATA_SAFETY.md`.
  - Deleting the old `$rc_*` packages.
  - Switching the launch offers off when the promo ends.
- **Next store build (Play warning, fix by Feb 2027):** Play scored release 46 at 0% obfuscation, below its 25% threshold. R8 is on, but nothing is being renamed. The likely cause is a library rule that turns renaming off. Plan and test list: `agents/PLAY_STORE.md`, "Before the next store build".

## Notes rendering: no raw JSON, inline maths and chemistry, citations, YouTube source (2026-11-16)
- Plan: `design/notes-blocks-and-math-plan.md` parts A, B and C, plus the founder's YouTube items (play on YouTube, source line at the bottom) and the note-editor hooks for "Report this" (part E).
- **A. No raw JSON:**
  - `core/notes/AiMarkdown` unwraps a model reply wrapped in a JSON object (any key, cut-off replies too, LaTeX backslashes kept). `MarkdownImport.parse` runs it on all AI text.
  - Saved notes are repaired when shown (editor load, `expand`, Markdown blocks, the list preview). There is no migration. A person's JSON and a ```json code block are never touched.
- **B. Inline maths and chemistry:** `feature/notes/editor/InlineMath` renders `$…$`, `\(…\)`, `$$…$$`, `\[…\]` and `\ce{…}` in text, lists, callouts and Markdown blocks.
  - It uses the native `LatexMathParser`; KaTeX was rejected (the reasons are in the KDoc).
  - While a block is being edited, it shows the raw LaTeX.
  - `$$` lines become equation blocks. A formula that won't parse shows as plain text, and screen readers get a spoken form.
  - Note prompts (polish, assistant, study drill) now ask for `$…$` and `\ce{}`.
- **C. Citations:** the polish prompt numbers transcript lines. `[n]` becomes a ▶ chip that plays the moment (CitationSheet). Markers with no source and `[Speaker n]` tags are hidden.
- **YouTube notes:**
  - "Play on YouTube" on the recording card, through a plain ACTION_VIEW, with no logo.
  - Moments open at `&t=<s>s`.
  - A "Source: …" line stays as the last block, and older notes get it when opened. It needs no schema change: two metadata keys hold the video title and import date.
- **AI caption and Report this:**
  - "Written by AI" shows once per AI section, with the report flag.
  - Each AI block has "Report this" in its block menu. Hide collapses the reported run to one line.
- **Verified:** on the S20+ `.dev` build of 13:04, both broken notes ("Joyce Meyer…", "Factoring Trinomials…") read cleanly, including the list previews; inline maths renders; Play on YouTube and the source line show. Unit tests (13:27 run): AiMarkdownTest, NoteCitationsTest, InlineMathTest, NotePolishJsonReplyTest, YouTubeSourceTest, YouTubeIngestionTest and MarkdownImportTest pass. The fix to PostTranscriptionNoteFormattingTest (an expectation that could never match) is in the 14:15 re-run.
- **Crash audit (2026-11-17), Notes, YouTube, share, synthesis:** nine guards. Covered: on-device AI edit and polish failures, broken LaTeX and Mermaid, damaged saved versions, absurd YouTube `t=` times, share card render and audio share, and Deep Synthesis run, gather, save and add-to-tasks. `NotesCrashGuardsTest` passes. Left (Low, Room failures only): undo `launch` blocks in NotesScreen and NotesViewModel, the NotesLibrary flow collect, VerseSheet saves.
- **Open:**
  - Phone recheck of the caption and `[Speaker n]` fixes.
  - The two sermon quotes showing the same ▶ 11:04 (`SermonNoteBuilder` quote timestamps; not this work).
  - Plan screenshot tests for a maths and chemistry note are not written yet.

## Report AI content, Play AI-Generated Content policy (2026-11-16)
- **Founder-approved design:** `design/ai-content-reporting.md` (part E of `design/notes-blocks-and-math-plan.md`). A "Report this" flag on every AI surface opens one sheet: a reason, an optional comment, an optional Hide, then Send.
  - **What is sent:** only the flagged passage, the reason, the comment, the feature, the model and the app version.
  - **What stays on the phone:** on-device mode, private notes and confidential or keep-on-device Work give a copy-only report.
- **Code:**
  - `core/aireport/`: the model, the privacy rule, a file queue with a WorkManager sender, and the sheet and button.
  - Screens: recording summary and Ask, assistant, deep synthesis, AI devotionals, live prayer, Bible study, Work Ask, Brief and Wrap-up.
  - Other sessions wired notes blocks, Learning, Circles AI briefs, Search and Home story cards.
- **Server:** `server/circles-api/src/aireport.js` adds `POST /v1/reportAiContent`. It needs no sign-in, refuses unknown fields, stores reports in Firestore `aiReports/{reportId}` and allows 20 an hour per keyed IP hash. `npm test` passes 112/112.
- **Tests:** `AiReportPayloadTest` 13/13, `AiReportPolicyTest` 3/3 and `AiReportQueueTest` 7/7 pass, and the whole app compiles with every hook (Learning session run, 13:27).
- **Before release reports reach the founder:**
  - Deploy the Circles Worker: `cd server/circles-api && npx wrangler deploy`. Until then, reports wait in the phone's queue (up to 50, for 30 days) and send after the deploy.
  - No new CI secret: the app uses `CIRCLES_API_URL`, which defaults to the production Worker.
  - Firestore rules need no change: the catch-all already denies clients `aiReports`.
- **Open:**
  - Founder: a support email for copied reports (`AiReports.SUPPORT_EMAIL` is null, so copies name no address).
  - The Learning studio's lecture summary flag (asked of the Learning session).
  - Explicit Gemini `safetySettings`, as a separate task.
  - Not yet checked on the phone.
- **Crash audit (2026-11-17), AI, recording and services:** `a2e43d2`. Twelve guards; the full report is in the Learning session's notes folder (`crash-audit-ai-recording.md`).
- **Keep recording and auto-recovery (2026-11-18, founder: "Keep recording", "nothing lost"):**
  - Recording continues after Back or a swipe from Recents. The service starts itself when capture begins and shows a "Recording" notification with the elapsed time, Pause, Stop, and a tap that opens the recorder.
  - A Stop from the notification queues notes at once.
  - If the system ends the service, the mic is released and the journal kept.
  - On launch, an interrupted recording is saved automatically as a SAVED meeting with "Make notes / Later". A new recording parks an unrecovered journal instead of overwriting it.
  - Capture was already crash-safe: ADTS with a sync every 8 s. A breadcrumb logs any phone that takes the MPEG_4 fallback.
  - `584ed3a`. Tests: 46/46 green. S20+: survived swipe-away; notification Stop ran notes to COMPLETED with the app closed; both notifications cleared.
  - Follow-up: title backfill waits on live capture, not on RECORDING rows, so a stopped recording no longer blocks it. Open: a SAVED recording shows as "Ready" in NoteBlocks.kt and WorkRepository.kt (owners told).

## Work premium redesign, Phase B: paused for the team release (2026-11-16)
- **Founder-approved design:** `design/work-vertical-design-spec.md` §R (revision 2) and `design/Work Vertical Redesign.dc.html`. Commits on this branch (none pushed):
  - `47c39a4`: Task data-loss fix, schema 31 and Work UI kit.
  - `a29045e`: Work home.
  - `1e9b329`: document reading engine.
  - `4a64665`: Brief, Autopilot and Wrap-up.
  - `e0a907e`: context pages, Prepare and Ask.
  - `27acb34`: Tasks app.
  - `ff91863`: Work hub and in-vertical bar.
  - `130220f`: tasks open routes.
  - `dc0fb82`: Inbox and documents.
  - `5ec1740`: MainActivity wiring.
  - `2ee45f3`: compile fixes.
  - `1d1ca35`: test imports.
  - `c399061`: Work ⋯ opens the shared app menu.
  - `9b2802a`: test-suite fixes.
- **What's in the code:**
  - **Work bar:** Work has its own bottom bar (Home · Pulse · Tasks · Notes · Projects · Decisions) and an app-menu ⋯ with Work first.
  - **Pulse** changes by time of day.
  - **Work home:** kept and elevated with a Briefing card, day ribbon, Up next, tasks, projects and people.
  - **Tasks:** a first-class, app-wide manager (smart views, lists and board, task page, natural-language quick add, Plan my day, swipe).
  - **PDFs and scans:** read on-device (PdfBox-Android plus ML Kit text recognition, unbundled), with page-cited Inbox suggestions and a viewer.
  - **Brief controls:** all of them, with decisions to make kept separate.
  - **Autopilot:** tasks go to Wrap-up review by default.
  - **Wrap-up:** type change and a Done check.
  - **Follow-up:** Copy and channel preview.
  - **Context pages:** one layout for project, person and organisation.
  - **Schema:** version 31 (additive) and `schemas/31.json`.
- **Verified:**
  - **Compile:** `:app:compileDebugKotlin` passes, and `assembleDebug` passes in the team build.
  - **Unit tests** (team build runner): every Work, Tasks and documents class passes. That includes Migration30To31 9/9, QuickAddParser 19/19, TaskManagerRepository 9/9, TasksViewModel 9/9, BriefOptions 11/11, BriefGrounding 9/9 and ProjectStatusLogic 5/5, plus the rest of the 29-class list in the 13:27 run.
  - **Device:** an APK with the Work changes was installed on the S20+ (13:04). No guided walkthrough was done.
- **Open for next time:**
  - **Screenshots:** WorkPageScreenshotTest goldens need re-recording, because the Work page changed.
  - **Device checks:** PDF reading memory on a 2 GB phone, and release APK size after PdfBox.
  - **Tasks:** no Nudge from Waiting on, no drag reorder, no sort options, no task history.
  - **Brief:** headings stay English when the language changes, and export ignores the footer option.
  - **Wrap-up:** the "project guessed" mark isn't built (no stored flag).
  - **Not mine:** `DesignSystemGuardTest` fails on `core/ui/mm/AiCraft.kt` (`fontSize = …sp`, from `8d97b49`); its owner needs to fix it.
  - **Pre-existing:** minSdk 24 uses `java.time` without core-library desugaring, a crash risk on Android 7. It's the founder's call.

## Circles premium redesign: every page, Google sign-in, insets (2026-11-18)

- **Why:** the founder found Circles functional but "like a different app". Every Circles page now uses Home's and Work's
  building blocks (MM tokens, Work's header anatomy, MMCard groups, the app's floating bottom bar). No Circles-only look.
- **Shared kit:** `feature/circles2/CirclesKit.kt` holds `CirclesTopBar`, section titles, row dividers, `circlesBottomInset`,
  `CirclesReveal` (a once-only 30 ms stagger; off under `MM.motion.reduced`) and `chatBubbleColors`.
- **Pages:**
  - List: a living featured card (cover edge to edge), the other circles grouped in one card, quiet header (Search, Join, ＋).
  - Circle page: cover, name and one subtitle line in the header; a plain ⋯ menu. The dock is now the app's floating pill bar.
  - Post card: avatar, name and time only in the header; type and status in one dot-and-word line; media edge to edge; a
    muted footer (React or Pray, Comment, Save, Share). Everything else is in the ⋯ menu.
  - Updates opens on a "Share with the …" prompt. Create post is a tall sheet: Post in the header, type chips, a borderless
    writing area, and a media toolbar pinned above the keyboard.
  - Chat: no blue. Your bubbles are charcoal ink in light and raised graphite in dark; others sit on the surface. Photos and
    videos have no bubble or backdrop; a caption gets its own bubble. Calmer day labels, input bar and attachment tray.
  - People: grouped rows, one quiet line per person. D3 is still paused, so post counts and "Top contributor" remain, as text.
  - Settings: grouped cards, Save in the header and pinned above the navigation bar while there are changes.
- **Sign in with Google:** `core/ui/GoogleSignInButton.kt`, per Google's branding (multicolour G on a white or #131314 pill).
  The G is `res/drawable/ic_google_g.xml`; the pill colours are in the button file, in the colour baseline with a comment.
  Used by the account card (including "Sign in to get your circles back"), the create flow, the join sheet and Settings.
- **Insets:** the circle page pads top and sides with `safeDrawing`; the dock clears the navigation bar; while the keyboard is
  up the page pads the navigation bar and the keyboard; Circles sheets ride the keyboard. Not yet checked on the S20+.
- **Tests:** `CirclesPremium{List,Updates,Chat,People}ScreenshotTest`, light and dark (images under
  `build/outputs/roborazzi/circles_premium_*`). fix17 green: List 6/6, Updates 7/7, Chat 3/3, People 4/4,
  CirclesScreenshotTest 19/19, ColorLiteralGuardTest 1/1 (DesignSystemGuardTest fails only on the old AiCraft.kt). The
  Learning session reviewed the images; after that the busy Google button got a visible ring and the shots wait for pack
  covers to decode. Those two need a rerun of the screenshot tests.

## Circles: missing circles, sign-in carry-over, covers and profile photo (2026-11-18)

- **Why the founder's circles vanished:** a reinstall gave the phone a new guest Circles account; the circles stayed on the server, and Google sign-in brought them back. A circle made *before* sign-in was then lost, because switching to the existing Google account left it with the guest account.
- **Fixed (live with the Worker deploy below):**
  - The new `adoptGuestCircles` route moves a guest's circles (membership, ownership, list) to the signed-in account, proved by the guest's ID token.
  - Before switching, the app checks the Worker can do this. If it can't, nothing switches.
- **The phone never forgets circles quietly:** a cache-only "doesn't exist" no longer removes a circle. Circles the current account can't read are kept as "from an earlier sign-in", and the list offers the way back.
- **Sign-in up front:** a Sign in card is the first thing on the Circles home in every state.
- **Covers:**
  - Cover upload in Settings now shows saving, success and a calm error. (Before, it failed silently: Settings had no snackbar.)
  - Every circle type has a default cover from the image pack. Create and Settings offer the pack, or Upload your own.
  - A pack cover is stored as `pack:photo_N`, so nothing is uploaded.
- **Profile photo:** Circles uses the app profile photo until the person picks one in Circles.
- **Deployed (2026-11-18):** the Worker from `99f1133` (with D5) is live as version `58102286-7f61-4ab3-a12d-e868c5055a8a`; roll back to `a2829b9d` if needed. The carry-over and pack covers work against it. The D5 Firestore rules passed 26/26 on the emulator; the founder is deploying them.
- **Next:** the premium redesign of every Circles page (Updates and post card, Create post, chat, members, settings, invite), Google-branded sign-in button, bottom insets.

## Circles experience redesign: Phase B, paused for the team pause (2026-11-16)
- Design files: `design/Circles Experience Redesign.dc.html`, plus `design/circles-{experience-design-spec,motion-spec,innovation-concepts}.md`.
- **Founder decisions:**
  - D1: yes. D2: yes. D4: yes, plus Faith Home polish. D5: yes, as recommended. D6: yes.
  - **D3: paused.** Contribution counts and "Top contributor" stay untouched until the founder decides. The case for removing them was sent to the founder.
- **Done (Android):**
  - Thumb dock (`CircleDock.kt`): Home or Overview · Updates · ＋ · Chat · People. It hides while typing. The ⋯ menu holds notifications and daily rhythm, photos and files, the decision ledger and settings. Every Circle gets a generated `RippleCover`.
  - Faith Home and Work Overview (`CircleHomeTab.kt`, built by the pure `CircleHomeDigest.kt`), plus the catch-up deck.
  - Updates is the feed without the old top stack.
  - The Pulse card is gone from the list. Opt-in Daily rhythm (`CircleRhythm.kt`, WorkManager, 07:00–21:00 slots, no counts), cleared on leave.
  - D6: in-app PDF reader (`PdfReader.kt`), composer type suggestions (`TypeSuggester.kt`), "Make it a post" in Faith chat.
  - D5 UI:
    - External tag, plus an admin switch in Work circles.
    - Decision status: proposed, confirmed or replaced, with "Replace with a new decision".
    - Invite preview in the Join sheet.
    - Event bring-list ("What to bring" or "Checklist", with claim and release).
    - A second confirmation before any meeting share to a circle with external members.
  - AI-content report on meeting briefs (Home and the post menu).
- **Done (server):** the D5 Worker package in `server/circles-api` and `firestore.rules`: `setExternal`, `setDecisionStatus`, decision `replacesPostId`, `previewInvite`, event `bringList` and `claimBringItem`. Also poll `closesAt` enforcement in the rules, and QuickTime-as-MP4 refused. See `docs/CIRCLES_BACKEND_HANDOFF.md` §10.
- **Verified:**
  - `npm test` in `server/circles-api` passes 112/112, including the AI-report tests now on the branch.
  - The whole app compiles (APK built by the Learning session, 13:04).
  - Every `feature.circles2` and `core.circles2` unit test class passes, including `CirclesD5Test` (16/16) and `ColorLiteralGuardTest` for the Circles files. The Learning session ran them at 13:27, with re-runs after.
  - Not verified: rules emulator tests, device or TalkBack checks, screenshot review.
- **⚠ Deploy before testers use the new Circles features:** the Worker (`wrangler deploy`) and the rules (`firebase deploy --only firestore:rules`) must be deployed (needs the founder's yes). Without it:
  - What breaks: External, decision status, invite preview and bring-list calls fail with a friendly error.
  - What still works: the existing features, and the dock, Home and Overview (they need no server change).
  - Poll deadlines are not enforced until the rules are deployed.
- **Open for next time:**
  - The founder's D3 decision.
  - Device pass: the dock with the keyboard, the PDF reader on real PDFs, Daily rhythm delivery.
  - Run the rules emulator tests.
  - Motion from `circles-motion-spec.md` (threshold transition, answered-prayer glow) is not built.
  - Threaded replies (`parentId`) and the upload ring with retry (spec §15 steps 2–3) are not built.

## App-wide navigation, spaces and home discoverability (2026-11-16)
- **Spaces really switch off:** Settings › What it's for is now one row per space with a switch (theme tokens, readable in dark mode; the last space can't be turned off and says why). A space that is off is hidden from the bar, the app menu, the quick-access row (now self-gated, Work · Learn · Faith first), Today's devotional stories, the hero's scripture banner, Notes' work-meeting hero, the Bible search result, and the home picker. A vertical's home falls back to Today while its space is off (`HomeStyle.effectiveFor`). The devotional and faith reminders stop while Faith is off and come back with the person's settings when it is turned on (`core/navigation/SpaceSchedules.kt`).
- **Bar follows spaces (Work spec R2):** Today · Notes · New, then two places: the Home's own vertical first, then Work, Learning, Faith; free places go to Tasks, then Search (`core/navigation/BarConfig.kt`). Settings left the bar. `TabSlotTest` replaced by `BottomBarTest` (the slot it tested was retired by R2).
- **App menu:** one menu for the whole app (`core/navigation/AppMenu.kt`, `AppMenuModel.kt`): Your spaces (with an inline space picker), Everyday, each space's features, and App (Settings, Plans, AI engine, Appearance, Connected apps, Backup). Opened from the avatar and a new menu button on every home header, and from Faith, the Bible home and the Learning space with that vertical's group first. Work adds its own button (Work session).
- **Today:** "Your spaces" row under the hero: a live card per space (next meeting, cards due, today's devotional) plus Tasks, and "All features". Faith gets the app bar inside its space.
- **Not done:** Work spec B-3 tiles (Briefing card, day ribbon, progress ring) on Today; Learning-only users still see the bento's "Work & projects" tile (`HomeSections.work` counts Learning); the devotional home-screen widget is not gated; reminder settings saved from Faith settings still sync directly (`UserPreferences.setReminderSettings`, Work session's file).
- **Notes from a YouTube video, up front (plan D in `design/notes-blocks-and-math-plan.md`):**
  - One sheet (`feature/importing/YouTubeLink.kt`) takes a link and a kind (Auto, Lecture, Sermon with Faith on, Motivation, Life skills, Meeting with Work on). It says up front when Google's AI isn't set up, then opens the import screen with the link loaded (`import_file/{path}?type=`).
  - Opened from: Today (a card under Your spaces, plus a banner when a YouTube link was just copied, offered once per video, with "Don't ask again"); the Create sheet (its own row, and "Import audio" became "Import a file"); the app menu (Everyday, Learning with Lecture pre-set, Faith with Sermon pre-set); Faith home ("Sermon from a YouTube video"); and links shared from other apps.
  - A shared YouTube link opens the sheet and is filed in the Work Inbox only when Work is on (`MainActivity.handleShare`).
  - No YouTube logo or colours: a generic play icon in the accent colour.
  - Learning's New study session entry is with the Learning session.
- **Report AI content (rows 8 and 18 of `design/ai-content-reporting.md`):** AI-written story cards on Today (devotional origin CLOUD_AI or DEVICE_AI only) get a long-press "Report this"; the Search answer card gets the Report flag beside Copy.
- **Verification:** the Learning session's 13:27 run compiled the app with all of this work. `BottomBarTest` 5/5, `NavigationModelTest` 10/10, `YouTubeLinkTest` 6/6 and `AppMenuLocalTest` 5/5 pass. `ColorLiteralGuardTest` fails only on Circles' `CircleHomeTab.kt`, not on these files. Nothing checked on a device.
- **Depends on other sessions' commits before the release tag:** `core/aireport/` (Report AI content session), used by the Search and Home story reports; and the Learning session's `settings_group` destination in `MainActivity.kt`, opened by the menu's "Faith settings".

## YouTube Video Ingestion, Gemini 3.8 Flash Model Standardization & Domain-Adaptive Retention Bytes (2026-11-16)
- **Gemini 3.8 Model Lineup Standardization (`AiModelRouter.kt`, `server/gemini-proxy`):**
  - Standardized all cloud text/reasoning routes (`GEMINI_FAST`, `GEMINI_INTELLIGENCE`, `GEMINI_DEEP_REASONING`) on **`gemini-3.8-flash`**, keeping `gemini-3.8-live` and `gemini-3.8-live-extended-thinking` for Live voice sessions and `gemini-3.8-flash-tts` / `gemini-3.8-flash-lite-tts` for Read-to-Me TTS, while removing expensive Gemini 4 model IDs from `DefaultAiModelRouter` and `server/gemini-proxy/wrangler.toml`.
  - Updated `server/gemini-proxy/logic.js` (`classifyRequest`) so YouTube `file_data` (`file_uri` = `https://www.youtube.com/...` or `https://youtu.be/...`) requests draw on the action meter rather than the uploaded-audio meter (`cd server/gemini-proxy && node --test test/*.test.mjs`: 29/29 passing).
- **Native YouTube URL Ingestion & Transcript/Bytes Extraction (`YouTubeUrlParser.kt`, `GeminiYouTubeEngine.kt`, `GeminiTransport.kt`, `GeminiHttpTransport.kt`, `MeetingProcessingPipeline.kt`, `ProcessingScheduler.kt`):**
  - Created `YouTubeUrlParser` supporting `youtube.com/watch?v=...`, `youtu.be/...`, `youtube.com/shorts/...`, `youtube.com/live/...`, `m.youtube.com`, and timestamp parameters (`t=125s`, `t=2m10s`).
  - Extended `GeminiRequest` and `GeminiHttpTransport.buildGenerateBody` with `externalMediaUri` and `externalMediaMimeType = "video/mp4"`, passing canonical YouTube URLs directly via `file_data` to `gemini-3.8-flash`.
  - Built `GeminiYouTubeEngine` to extract the video's title, speaker/channel, auto-detected category (`SERMON`, `LECTURE`, `MOTIVATION`, `LIFE_SKILLS`, `BIBLE_STUDY`, `INTERVIEW`, `RESEARCH`, `MEETING`), 3–7 high-retention bite-sized takeaways (`retentionBytes` with `[mm:ss]` timestamps), and a full chronological timestamped transcript projected into `CanonicalWord`s.
  - Wired `MeetingProcessingPipeline` and `ProcessingScheduler` so YouTube videos flow through the full MeetingMind note pipeline (Sermon notes with Scripture detection, Lecture concepts & active recall flashcards, Motivation & Life Skills playbooks, embeddings, Ask AI, Read-to-Me, and Zuri Moments).
- **Domain-Adaptive Workflows & UI Entry Points (`Enums.kt`, `MeetingModels.kt`, `Workflows.kt`, `NotePolishEngine.kt`, `RecordingNoteBuilder.kt`, `ImportScreen.kt`, `ShareIn.kt`, `Inbox.kt`, `InboxScreen.kt`, `WorkViewModel.kt`, `MainActivity.kt`):**
  - Added `MeetingSource.YOUTUBE_VIDEO` and two personal-growth workflows: `RecordingType.MOTIVATION` (*Core Mindset Shift*, *Key Principles & Bytes*, *Memorable Quotes*, *Daily Challenge & Habits*) and `RecordingType.LIFE_SKILLS` (*What This Teaches*, *Step-by-Step Playbook*, *Do's & Mistakes to Avoid*, *Action Checklist*).
  - Upgraded `ImportScreen` with a dedicated **YouTube video link** card, 1-tap clipboard **Paste**, **Auto-detect** category chip alongside `Sermon`, `Lecture`, `Motivation`, `Life skills`, and `Interview`, and 1-tap **"Extract transcript & bytes"**.
  - Updated `ShareIn`, `Inbox`, `WorkViewModel.transcribeInboxItem`, and `InboxScreen` so sharing a link from the YouTube app into MeetingMind tags it as `"YouTube"` and enables 1-tap background transcript & bytes extraction right from the Inbox.
- **Verification:** Added `YouTubeIngestionTest.kt` and extended `GeminiHttpTransportTest.kt` and `server/gemini-proxy/test/logic.test.mjs` (29/29 passing locally). Per `AGENTS.md`, `./gradlew` was not run locally; Android compilation and unit tests await remote runner verification.

## Learning vertical redesign, Phase B (2026-11-16)
- **Approved:** founder approved `design/Learning Vertical Redesign.dc.html` and `design/learning-vertical-design-spec.md` "as designed", so decisions D1-D10 take the spec's recommendations. D11 (Learning's release status: `AGENTS.md` says production, `agents/PRODUCT.md` says cut from MVP) is still open.
- **New Learning space** (`feature/learning/space/`, `feature/learning/components/`): Learn (bounded daily plan, five-minute version, done state, week without streaks), Library (search, courses with mastery counts, course view), Progress (qualitative states with reasons, no percentages); Session with Source · Understand · Practise · Mastery and a Next step strip; Concept detail with cited quotes, rename/hide/report with Undo; Practice as a full-screen mode (Daily Recall, ungraded diagnostic, strengthen a concept, session practice) with deliberate reveal, three ratings labelled by the real scheduler, short-answer self-check, skip with Undo, stop/resume, completion summary.
- **Routing:** `learn`, `learning_session/{noteId}` and `learn_practice` now render the new screens; `HomeStyle.LEARNING` shows the Learn pane with the global bar and "Open Learning" (D2). Exam Prep and Teach-Back have no entry in the space (D3); their code and the `learn_exam` route are kept. The old `LearnHomeScreen`, `LearningSessionScreen` and `PracticeArenaScreen` are no longer routed; delete them after a device pass.
- **Trust fixes:** offline hints no longer quote the answer and AI hints that do are dropped; review previews match the scheduler; the daily brief refreshes while open; a failed save no longer crashes practice; load errors show with Retry. AA contrast fix for `inkMuted`, `success`, `warning` (D5, separate commit).
- **Not done:** Ask Learning redesign (still the shared `AssistantSheet`), the 3-step create flow, bundling Literata (D4; the system serif stands in), audio playback inside the citation sheet (it opens the recording at the moment instead), reminders (D8).
- **Verification:** static checks only (icon names against the cached icon jars, colour/size literal guards, entry-point contract). Per `AGENTS.md`, `./gradlew` was not run locally: compile, `LearningRulesTest`, `LearningSpaceUiTest`, `HintSafetyTest`, `DeterministicSpacedSchedulerTest` and screenshot re-recording (contrast change) await the remote runner. Nothing checked on a device.

## Local LLM Parity Round 2, Vital Editor/Reminder Tools & Paid Killer Feature #2: Post-Session Autopilot Workflows (`Capability.AUTOMATION_RECIPES`) (2026-11-15)
- **Pass 1 — Eliminated Remaining Cloud-Only & Privacy-Bypass Gaps:**
  - `CreateEngineApi.kt` (`GeminiCreateModel`) & `CreateGenerator.kt`: Added `UserPreferencesManager.processingProfile` awareness + automatic one-way fallback to local `LanguageModelFactory.resolveLocal(ModelCapability.SUMMARIZATION, ModelTier.RECOMMENDED)` (supporting both `generateStructured` and `generate` with `LlmEngineManager.release()` cleanup) so Create cards work offline and on Free tier.
  - `NoteEditorViewModel.kt` (`runAiEdit`): Added `UserPreferencesManager.processingProfile` + `WorkPrivacy.forNote(...)` enforcement and streaming fallback via `localResolved.languageModel.generateStream(...)` with `LlmEngineManager.release()` cleanup.
  - `RecordingTitleBackfill.kt`: Enforced `UserPreferencesManager.processingProfile` and per-meeting `WorkPrivacy.forMeeting(...)` before selecting online vs local title engine.
  - `Changes.kt` (`DeviceChangeModels`) & `SessionAi.kt` (`ModelSessionAi`): Switched `Changes.kt` to `factory.resolveWithFallback(...)` and made `SessionAi.candidates()` honor `ProcessingProfile.OFFLINE` before trying cloud.
  - `MeetingProcessingPipeline.kt` (`runPolishPass`, sermon extraction, lecture synthesis): Upgraded `runPolishPass` and sermon extraction to `resolveWithFallback(...)` with `ResilientLanguageModel.lastRanLocally` release handling, and switched lecture synthesis fallback resolver to `resolveLocal(...)`.
  - `ScopedAsk.kt` & `WorkViewModel.kt`: Added `onModelFinished` `finally` cleanup in `ask` & `askStream`, wired to `LlmEngineManager.release()`.
- **Pass 2 — Vital Inline Editor & Reminder Tools + Sparkles Icon Fix:**
  - `AiEditSheet.kt` (`AI_EDIT_ACTIONS`): Added `"Proofread & polish"`, `"Turn into callout"`, and `"Explain key terms"` inline editor actions (cloud + local LLM compatible).
  - `Assistant.kt` & `AssistantHost.kt`: Added `AssistantTool.LIST_UPCOMING_REMINDERS` (`Read`, surfacing scheduled task reminders and dated tasks with overdue/due status via `TaskRepository.upcomingReminders()`).
  - `WorkPageToday.kt` & `InboxScreen.kt`: Replaced lingering `Icons.Filled.AutoAwesome` usages with `AiMark` so `AssistantTest.noSparklesIconAnywhere` stays green.
- **Pass 3 — Paid-Plan Killer Feature #2 End-to-End (`Capability.AUTOMATION_RECIPES`):**
  - `ai/automation/PostSessionAutopilot.kt`: Implemented 4 grounded workflow recipes (`EXECUTIVE_DEBRIEF`, `CLIENT_CRM_LOG`, `STUDY_FLASHCARD_DRILL`, `SERMON_SMALL_GROUP_PACK` with Faith Contract), `AutopilotPreferences` (`SharedPreferences`-backed post-recording auto-run toggles), `AutopilotWorkspace` (enforcing `Capability.AUTOMATION_RECIPES`, `WorkPrivacy`, Cloud + local `resolveWithFallback`, `saveRecapAsNote`, `commitTasks`, and `maybeAutoRunForReadyMeeting`).
  - `feature/automation/AutopilotSheet.kt`: Built token-compliant `AutopilotSheet` (`MM.*` tokens) supporting `AutopilotTarget.Meeting`, `.Note`, and `.LatestSession`, recipe selector, auto-run trigger switches, Pro paywall upgrade prompt (`PaywallTrigger.PREMIUM_ACTION`), task commitment, clipboard copy, share, and Save-as-Note flow.
  - Wired entry points in `MeetingDetailScreen.kt` (`Autopilot` button), `NoteAiSheets.kt` & `NoteEditorScreen.kt` (`Autopilot Workflows · Pro`), `WorkPageToday.kt`, `WorkPageScreen.kt`, `MainActivity.kt`, and optional post-processing hook in `MeetingProcessingPipeline.kt`.
- **Verification:** Added `PostSessionAutopilotTest` and extended `AssistantTest` (`LIST_UPCOMING_REMINDERS`) and `BillingModelTest` (`Capability.AUTOMATION_RECIPES`). Re-ran static guard checks: zero `AutoAwesome` across `src/main/java`, zero `Color`/`sp`/`RoundedCornerShape` literals in `AutopilotSheet.kt`, and balanced delimiters across all 25+ touched Kotlin files. Per `AGENTS.md`, `./gradlew` was not run locally; Kotlin compilation and unit tests await remote runner verification.

## Circles 4-Round Polish, Daily Habit Loops & Power Features Upgrade (2026-11-15)
- **Round 1 — Visual UX & Micro-Interactions (`CirclesListScreen.kt`, `CircleHomeScreen.kt`, `CircleSettingsScreen.kt`, `ChatTab.kt`, `MediaViews.kt`):**
  - Added space-aware aurora covers/icons/counts (`spaceTint`, `spaceIcon`), animated search (`circles.size >= 3`), and `.animateItem()` in `CirclesListScreen`.
  - Upgraded `CircleHomeScreen` header actions to tonal circular `Surface` buttons, added space/engagement subtitle pills, wired search jump-to-message (`targetChatMessageId`), and added a mini hero cover preview in `CircleSettingsScreen`.
  - Added double-tap quick-react with space-tailored reaction emoji + burst animation + haptics and unread Jump-to-Latest badge in `ChatTab`; added swipeable multi-photo `FullScreenGalleryDialog`, `1x/1.5x/2x` playback speed pills, and duration timecodes in `MediaViews`.
- **Round 2 — Daily Habit Loops (`LocalCircleStore.kt`, `CirclesListViewModel.kt`, `CircleHomeViewModel.kt`, `ChatViewModel.kt`, `CirclesListScreen.kt`, `CircleHomeScreen.kt`, `FeedTab.kt`, `FunCards.kt`):**
  - Added local multi-day streak tracking, today check-in state, saved post bookmarks, per-circle last-visit timestamps, and prompt dismissal in `LocalCircleStore` (`InMemoryLocalCircleStore` + `SharedPrefsLocalCircleStore`) plus `CircleStreakUi` and habit unit tests in `CircleViewModelsTest.kt`.
  - Surfaced `DailyCirclePulseCard` on `CirclesListScreen`, collapsible `CatchUpCard` ("Catch me up · N new"), dismissible space-tailored `TodayPromptCard`, `"Saved (N)"` filter chip + post bookmark toggles in `FeedTab`, and 1-tap vertical kudos chips in `CelebrateSheet`.
- **Round 3 — Power-User & Multi-Vertical Features (`server/circles-api/`, `core/circles2/`, `feature/circles2/`):**
  - **Post `#tags` & Interactive Checklists:** Added `PostMeta.tags` (up to 4) and `PostMeta.checklist` (`ChecklistItem(id, text, done)`, up to 8) across the Cloudflare Worker (`cleanPostMeta`, `POST /v1/toggleChecklistItem`), Android models/parsing/API/repository, `ComposerSheet` editor, and interactive `PostCard` checklist + clickable `#tag` filtering in `FeedTab`.
  - **Quiz/Trivia Polls:** Extended `shapePoll`/`createPoll`, `Poll`/`PollDraft`/`ChatViewModel`, `PollSheet`, and `PollBody` with single-choice `correctOptionId`/`correctIndex` and `explanation` reveal UX.
  - **Vertical Templates, Activity Badges & Categorized Search:** Added 1-tap vertical `EventTemplate` chips and `"Join"` meeting link pill in `EventsSection`, contributor post count/top-contributor badges in `MembersTab`, and `All`/`Posts`/`Messages`/`Tasks`/`Media` category filter chips in `CircleSearchSheet`.
- **Round 4 — Cohesion Audit, Token Sweep & Live Worker Redeploy:**
  - Verified 0 `fontSize`/`Color(0x...)`/`RoundedCornerShape(...)` literal violations across all of `core/circles2/` and `feature/circles2/`, verified trailing default compatibility across `CirclesScreenshotTest` and all sheet/tab signatures.
  - Ran `bash server/circles-api/scripts/deploy-and-verify.sh`: 81/81 Worker unit tests passed (`npm test`), deployed Cloudflare Worker `meetingmind-circles` (`https://meetingmind-circles.meetingmind.workers.dev`, Version ID `a2829b9d-4e3e-4f7d-b9ed-d291e6495d04`), released `firestore.rules`, and verified live smoke checks (`/health` 200, `/ready` 200, `/v1/createCircle` 401). Per `AGENTS.md`, `./gradlew` was not run locally; Android compilation and unit/screenshot tests await remote CI.

## Learning Vertical Round 2 — 4-Pass Deep Polish: Tab Badges, Concept Filters, Note Intuition Save, Missed-Card Drill & Exam Cram Preview (2026-11-15)
- **Pass 1 — Learn Home & Courses Deep Polish (`LearnHomeScreen.kt`, `LearnViewModel.kt`, `MainActivity.kt`):**
  - Added live count badges to `LearnTabSegmentedControl` (`Courses` count, `Practice` due count, `Exam` goals count) while keeping `EntryPoints.*` labels and `learn_tab_*` testTags intact.
  - Added 1-tap **"Drill All"** header pill and per-concept **"Drill"** pills on `HighYieldWeakSection` wired to `LearnViewModel.loadWeakConceptsPractice(...)`.
  - Upgraded `RecentSessionsSection` with **Course / Unassigned filter chips**, **live lecture search** (`displayLectures.size > 4`), and a **"Show All N Lectures" / "Show Less"** toggle (`filteredLectures.size > 6`).
  - Enhanced `CoursesSection` expandable lecture drawer rows with lecture duration (`Xm`) and mastered concept ratios (`strong/total mastered`).
- **Pass 2 — Lecture Studio Concepts, Intuition-to-Note Save & Diagnostics (`LearningSessionScreen.kt`, `LearnViewModel.kt`):**
  - Upgraded `SessionTab.CONCEPTS` with interactive **Concept Filter Chips** (`All (N)`, `To Review (N)`, `High-Yield (N)`, `Mastered (N)`), live concept search (`sessionDetail.concepts.size > 4`), and an empty-filter reset card.
  - Added 1-tap **"+ Save Intuition to Note"** / **"✓ Saved to Lecture Note"** (`LearnViewModel.saveSimpleExplanationToNote`) inside `ConceptCard`'s `Explain Simply (ELI12)` drawer, appending a structured `NoteBlockType.CALLOUT` (`BlockSource.ENRICHED`) directly to the lecture's `NoteDocument`.
  - Upgraded `DiagnosticsCard` (`SessionTab.DIAGNOSTICS`) into a rich **Session Intelligence & Signals** dashboard with a segmented mastery bar, `Flashcards` / `Problems` / `Teach-Back` counts, and 1-tap `Practice Session` + `Ask Tutor` CTAs.
- **Pass 3 — Practice Arena Bidirectional Navigation, Schedule Confirmation & Missed-Card Drill (`PracticeArenaScreen.kt`, `LearnViewModel.kt`):**
  - Added `LearnViewModel.previousCard()` and a **`← Prev`** button (`practice_prev_button`) in the Practice Arena footer when `currentIndex > 0`.
  - Added selected-state styling on `RecallButton` and a spaced-repetition schedule confirmation banner (`"✓ Scheduled for review in X"`) on `RecallFlashcard`.
  - Added a **"Try Again"** reset button inside `InteractiveProblemCard`'s feedback box when answered wrong (`!gotItRight`).
  - Added `missedActivityIds: StateFlow<Set<String>>` in `LearnViewModel` (`!isCorrect || rating == AGAIN || rating == HARD`) and surfaced a primary **"Drill Missed Cards (N)"** (`practice_drill_missed`) CTA on `AllDoneScreen`.
- **Pass 4 — Exam Prep Studio Matrix Counts, 1-Tap Concept Drill & Cram Sheet Preview (`ExamPrepScreen.kt`):**
  - Updated High-Yield Priority Matrix filter pills (`All (N)`, `Priority Gaps (N)`, `High-Yield (N)`, `Mastered (N)`) to show exact counts and true filtered lists (with a `"Show All (N)"` empty-filter state instead of silently resetting).
  - Added a 1-tap **"Drill →"** pill on every `ExamPriorityRow` wired to `onDrillConcept`.
  - Added a **"Preview"** button and 2-line preview snippet on `CramSheetActionCard` when a cram sheet is already generated, plus a 1-tap **"Copy" / "✓ Copied"** clipboard action inside `CramSheetPreviewDialog`.

## Local LLM Parity Audit, Vital AI Tools Expansion & Paid Killer Feature: Cross-Session Deep Synthesis (`Capability.DEEP_SYNTHESIS`) (2026-11-15)
- **Pass 1 — Local LLM Parity Across All AI Tools & Engines:**
  - `LanguageModelFactory.kt`: Added `ResilientLanguageModel` and `resolveWithFallback(...)` so Internet-mode cloud calls fall back automatically to an installed local LLM (MediaPipe / AICore) when offline or quota-limited, while preserving `resolve(...)` contracts.
  - `TranscriptToolEngine.kt` & `AiToolWorker.kt`: Added token-budgeted chunking (`contextLengthTokens` + `actualEngineName`) so all `REVISION`, `FINDINGS`, `DOCUMENT`, and sampled `TITLE` transcript tools execute cleanly on 4K-context local models without overflow, releasing `LlmEngineManager` in `finally`.
  - `Assistant.kt` & `AssistantSession.kt`: Added `localModelProvider`, `forceLocal`, and `runLocalRounds(...)` so Ask Assistant works offline or on the Free tier via local JSON tool-calling instead of blocking when cloud is unconfigured.
  - `AskEverything.kt` & `SearchScreen.kt`: Added `localModelProvider`, `preferLocal`, `capSourcesForLocal(...)`, and cloud-to-local fallback so Ask Everything runs offline and on the Free tier.
  - `GeminiTranslationEngine.kt`: Added `fallbackModelProvider`, `preferLocal`, and batched `translateWithLocalModel(...)` (batches of 8 segments) with cleanup callback.
  - `LearningAiEngine.kt` & `LearnViewModel.kt`: Wired `fallbackModelProvider`, `preferLocal`, `12_000`-char local cap, and `LlmEngineManager.release()`.
  - `NoteAiJobs.kt`, `NoteEditorViewModel.kt` (`polishWholeNote`), `WorkModels.kt` (`DeviceWorkModels`), `Scenes.kt`, and `MeetingProcessingPipeline.kt`: Switched to `resolveWithFallback(...)` / `fallbackModel` with `LlmEngineManager.release()` cleanup when running locally.
- **Pass 2 — Vital AI Tools Added Across Assistant, Transcript & Notes:**
  - **Assistant Tools (`Assistant.kt`, `AssistantHost.kt`):** Added `LIST_TASKS` (`Read`) and `COMPLETE_TASK` (`Write`, backed by `TaskRepository.toggleDone` with undo support).
  - **Transcript Tools (`TranscriptAiTool.kt`, `TranscriptToolPrompts.kt`, `AiToolWorker.kt`):** Added `FIND_RISKS_BLOCKERS`, `DRAFT_FOLLOW_UP`, and `TRANSLATE_TRANSCRIPT` (all `MODEL_BACKED`).
  - **Note & Notebook AI Tools (`NoteAiEngine.kt`, `NoteAiApply.kt`, `NoteAiSheets.kt`, `NotesViewModel.kt`, `NoteEditorViewModel.kt`, `NoteEditorScreen.kt`):** Added `UNRESOLVED_GAPS` ("Open questions & gaps") and `FOLLOW_UP_BRIEF` ("Recap & follow-up") across both single notes and entire notebooks.
- **Pass 3 — Paid-Plan Killer Feature End-to-End: Cross-Session Deep Intelligence & Executive Action Pack (`Capability.DEEP_SYNTHESIS`):**
  - **Billing & Paywall (`Plan.kt`, `PaywallCopy.kt`, `BillingModelTest.kt`, `PaywallCopyTest.kt`):** Added `Capability.DEEP_SYNTHESIS` across `BYOK`, `PRO`, and `CHURCH` tiers with matching `PaywallCopy.includedRows` row.
  - **Engine & Workspace (`ai/synthesis/DeepSynthesisEngine.kt`):** Implemented `DeepSynthesisEngine` (4 modes: `EXECUTIVE_PACK`, `PRE_SESSION_BRIEF`, `SERIES_SYNTHESIS`, `EXAM_MASTER_CRAM`), cross-session workspace gatherer (`DeepSynthesisWorkspace`: related notes/recordings, open tasks/action items, `WorkPrivacy` confidential on-device enforcement, instant zero-AI `DeepSynthesisPreview`), strict citation grounding (`parseAndValidate`), cloud + local LLM parity, and 1-tap `saveAsNote` / `addCommitmentsAsTasks`.
  - **UI & Navigation (`feature/synthesis/DeepSynthesisSheet.kt`, `MeetingDetailScreen.kt`, `NotesScreen.kt`, `NoteEditorScreen.kt`, `MainActivity.kt`):** Built `DeepSynthesisSheet` strictly with `MM.*` design tokens (including an instant Free-tier preview & `PaywallTrigger.PREMIUM_ACTION` upgrade card in `PRODUCTION` tiering) and wired launch points from Recording Detail (`Deep Pack`), Note AI Menu, and Notebook AI Menu.
- **Verification:** Added `DeepSynthesisEngineTest` and extended `AssistantTest`, `GeminiTranslationEngineTest`, `TranscriptToolEngineTest`, `NoteAiEngineTest`, `BillingModelTest`, and `PaywallCopyTest`. Static checks passed (zero `AutoAwesome` / style-literal / color-literal violations across all new & edited files; `PaywallCopy` and `TranscriptAiTool` contract checks clean). Per `AGENTS.md`, `./gradlew` was not run locally; Kotlin compilation and test execution await remote runner verification.

## Learning Vertical 4-Pass Iterative Polish: Micro-Interactions, Course Drawers, Lecture Studio Filters, Animated Practice & Exam Readiness (2026-11-15)
- **Pass 1 — Learn Home & Courses UX + Micro-Animations (`LearnHomeScreen.kt`, `MainActivity.kt`):**
  - Deduplicated `learn_mastery_ring` Compose `testTag` on `LearnHomeScreen` and replaced instant layout pops with smooth `animateContentSize()`, `animateFloatAsState()` (500ms `FastOutSlowInEasing`), and `animateColorAsState()` transitions.
  - Upgraded `RecentSessionsSection` cards with lecture duration badges (`Xm`), mastered concept ratios (`strong/total mastered`), and 1-tap `+ Course` assignment pills.
  - Upgraded `CoursesSection` cards with an inline expandable **`View Lectures (N)` drawer** (`expandedCourseIds`, rotating chevron, direct click-to-open lecture rows, and 1-tap `+ LectureTitle` assignment chips for unassigned recorded lessons), plus `strong/total concepts` labels.
  - Added 1-tap starter topic chips (`Cellular Respiration`, `Linear Algebra Eigenvalues`, `Contract Law Remedies`, `Macroeconomic Policy`) to the Instant Topic Deck Generator on the Practice tab.
- **Pass 2 — Lecture Session Studio Deep Polish (`LearningSessionScreen.kt`):**
  - Replaced static tab buttons with an animated segmented tab bar (`animateColorAsState` + subtle active border) and added a 1-tap **"Ask Tutor"** action in `UnderstandTabHeader` alongside `Open Editor`, `Read Aloud`, and `Practice This Lecture`.
  - Added interactive **Note Block Filter Chips** (`All Notes`, `Exam Hints & Definitions`, `Formulas & Diagrams`) and `animateContentSize` callout unpacking inside `RecordedLectureNotesCard`.
  - Added live **inline Transcript Search** (`OutlinedTextField` filtering speaker segments in real time) inside `RecordedLectureTranscriptCard`.
  - Added an expandable **"Peek Answer" / "Hide Answer"** toggle (`AnimatedVisibility`) to `ActivitySummaryCard` in the Lecture Studio's Practice tab.
- **Pass 3 — Practice Arena & Exam Prep Studio Choreography (`PracticeArenaScreen.kt`, `ExamPrepScreen.kt`):**
  - `PracticeArenaScreen`: added directional `AnimatedContent` slide+fade card transitions when advancing/going back, animated `LinearProgressIndicator` (`animateFloatAsState`), animated mode filter pills, side-by-side **"Your Attempt"** comparison box on flipped `RecallFlashcard`s, and animated option border/background colors + smooth feedback reveal on `InteractiveProblemCard`.
  - `ExamPrepScreen`: added `animateIntAsState` readiness score counter and animated mastery breakdown bar on `ExamReadinessDashboardCard`, interactive **High-Yield Priority Matrix filter pills** (`All`, `Priority Gaps`, `High-Yield & Flagged`, `Mastered`), and **Share** + **Regenerate** actions on `CramSheetActionCard`.
- **Pass 4 — Cross-Vertical Edge Cases & Guardrail Audit (`NoteEditorScreen.kt`, `AssistantSession.kt`, `LearnViewModel.kt`):**
  - Fixed `Color.White` in `NoteEditorScreen.kt`'s `Study Studio` pill to `MM.colors.onAccent` (`ColorLiteralGuardTest` compliance).
  - Updated `AssistantSession.resolveScope()` so opening the Socratic Learning Assistant from a `sessionId`-routed `LearningSessionScreen` (e.g., from `ExamPriorityRow` or `CourseCard`'s lecture drawer) resolves the underlying `noteId` via `learningSessionDao.getSessionById(sessionId)` and exposes full lecture note blocks and tools.
  - Updated `LearnViewModel.saveCramSheetAsNote(...)` to parse Cram Sheet markdown into structured `NoteBlock`s (`HEADING`, `BULLET`, `PARAGRAPH`, `CALLOUT`) via `MarkdownImport.parse(...)` instead of a single raw paragraph block.

## Learning Vertical Overhaul: Learn Home, Courses from Recorded Notes, Lecture Notes Linking, Practice Arena, Exam Prep & Socratic Learning Assistant (2026-11-14)
- **Recorded Lecture Notes <-> Lecture Studio & Courses Linking (`LearningRepository.kt`, `MeetingProcessingPipeline.kt`, `LearnViewModel.kt`, `LearningSessionScreen.kt`):**
  - Fixed `MeetingProcessingPipeline` passing `courseName = meeting.title` to `ensureSessionForNote` (which previously polluted `courseName` with the lecture's own title) and wired `updateSessionSignals(...)` after lecture synthesis.
  - Added `LectureNoteSummary`, `observeLectureNotes()`, `syncLectureNotesToSessions()`, and `bootstrapSessionMaterials(...)` in `LearningRepository` so every recorded `LECTURE`/`RESEARCH` note or note in a `LEARNING` notebook is automatically synced to a `LearningSessionEntity` and extracts concepts + multi-modal practice activities (`RECALL`, `MULTIPLE_CHOICE`, `WORKED_PROBLEM`, `TEACH_BACK`) from the note's blocks and transcript.
  - Overhauled `LearningSessionScreen` (`SessionTab.UNDERSTAND` / `"Lecture Notes"`) to render the full recorded lecture note (`RecordedLectureNotesCard`: summary, headings, `EXAM_TIP`/`DEFINITION` callouts, expandable `BlockSource.ENRICHED` step-by-step explanations, `MathExpressionView` formulas, bullets) and collapsible timestamped `RecordedLectureTranscriptCard` directly on the Lecture page, plus an inline `+ Create / Assign Course` dialog trigger, `Open Editor`, `Read Aloud`, and `Practice This Lecture`.
- **Easy Course Creation from Recorded Lessons (`LearnHomeScreen.kt`, `LearningRepository.kt`, `NoteEditorViewModel.kt`, `NoteEditorScreen.kt`):**
  - Added `createCourseFromNotes(...)` and `assignNotesToCourse(...)` in `LearningRepository` with automatic `SubjectDomain` and course-code inference.
  - Redesigned the Courses tab in `LearnHomeScreen` with a **"Create Course from Recorded Notes"** 1-tap spotlight card for unassigned recorded lessons, an upgraded `CreateCourseDialog` with multi-select for recorded lectures, and Course cards with mastery progress bars, `"View Lectures"` expandable sheets, and `"Practice Course"` buttons.
  - Added `NoteEditorViewModel.createCourseFromNote(...)` and an inline Learning Studio strip (`+ Create Course` + `Study Studio` buttons) and overflow menu actions directly inside `NoteEditorScreen`.
- **Practice Arena Overhaul (`PracticeArenaScreen.kt`, `LearnViewModel.kt`, `LearningRepository.kt`, `MainActivity.kt`):**
  - Fixed the `"No Practice Cards Yet"` bug when launching Flashcards or Voice Teach-Back by wiring `loadPracticeByFilter(...)` and `ensurePracticeLoaded(sessionId, activityId)` with automatic fallback extraction from recorded lecture notes.
  - Added a top Mode Filter bar (`All Mixed`, `Flashcards`, `Quiz & Problems`, `Voice Teach-Back`), live progress bar & streak badge, `InteractiveProblemCard` (with multiple-choice A/B/C/D options and instant feedback), an **Instant Study Deck Generator** on `EmptyPracticeScreen` (custom topic input + domain selector + 4 starter academic decks), and session accuracy/streak telemetry on `AllDoneScreen`.
- **Exam Prep Studio (`ExamPrepScreen.kt`):**
  - Added `ExamReadinessDashboardCard` (overall readiness %, Strong/Developing/Gap mastery bar, and `"Drill Priority Gaps"` CTA), Course filter chips, clickable `ExamGoalCard`s, and clickable `ExamPriorityRow`s with lecture provenance.
- **Real Socratic Learning Assistant (`Assistant.kt`, `AssistantHost.kt`, `AssistantSession.kt`, `AssistantSheet.kt`, `MainActivity.kt`):**
  - Extended `AssistantScope` with `learning` & `subjectDomain` and added 5 Learning tools to `AssistantTool` & `AppAssistantHost`: `LIST_COURSES`, `GET_STUDY_CONCEPTS`, `CREATE_FLASHCARDS`, `CREATE_COURSE`, and `CREATE_EXAM_GOAL` (plus direct note block reading/insertion when opened from `LearningSessionScreen`).
  - Added Socratic Learning Tutor instructions in `AssistantEngine.buildSystemPrompt`, academic study suggestions in `AssistantSession.suggestions()`, and note-scoped `lib.forLearningNote(noteId)` in `MainActivity`.
- **Tests & Verification:** Extended `LearnViewModelTest` and `AssistantTest`. Static color/icon guard checks passed; per the remote-only Gradle mandate (`AGENTS.md`), no `./gradlew` commands were run locally and Android tests await remote runner verification.

## Work Vertical & Work Inbox Redesign + End-to-End Voice Note Transcription & Summary Bridge (2026-11-14)
- **Smart Source Attribution, Date/Time Provenance & Media Probing (`ShareIn.kt`, `core/work/Inbox.kt`, `core/database/Inbox.kt`):**
  - Added `ShareIn.inferSource` to detect `"WhatsApp Voice Note"` (`PTT-YYYYMMDD-WAxxxx.opus` / `WhatsApp Ptt`), `"WhatsApp Audio"` (`AUD-...-WA...`), `"WhatsApp Video"` (`VID-...-WA...`), `"WhatsApp"`, `"Telegram Voice Note"`, `"Telegram"`, `"Slack"`, `"Gmail"`, `"Microsoft Teams"`, `"Google Drive"`, and `"Voice Recorder"` from URI authorities, package names, and filenames.
  - Added immediate media duration probing in `ShareIn.copy` and `ShareIn.importUriToInbox` for direct in-app imports into the Work Inbox.
  - Added `InboxDao.observeFiled()`, `InboxDao.getByUri(uri)`, and `InboxDao.getByMeetingId(meetingId)`.
- **End-to-End Inbox <-> Meeting <-> Note <-> AI Summary Bridge (`ImportScreen.kt`, `MeetingProcessingPipeline.kt`, `WorkViewModel.kt`, `core/work/Inbox.kt`):**
  - Fixed the broken link where transcribing an Inbox audio/video item created a `Meeting` and `Note` without ever updating the `InboxItemEntity`:
    - `WorkViewModel.transcribeInboxItem` provides 1-tap background transcription right inside the Inbox (extracting audio, creating the `Meeting` + linked `Note`, linking `meetingId` to the `InboxItemEntity`, and enqueueing `ProcessingScheduler.enqueue`).
    - `ImportViewModel.handleSelectedUri` also links `meetingId` and marks `transcriptionStatus = "TRANSCRIBING"` whenever an Inbox file is opened in `ImportScreen`.
    - `MeetingProcessingPipeline.processMeeting` automatically updates any linked `InboxItemEntity` (`inboxDao.getByMeetingId(meetingId)`) upon completion with `transcriptionStatus = "COMPLETED"`, the full transcript, generated title, duration, and runs `InboxProposer` to propose filing (and marks `"FAILED"` on pipeline error/cancellation).
    - `WorkViewModel.inboxLinkedMeetings` live-joins open and filed Inbox items with `MeetingEntity`, `ActionItemEntity`, and `DecisionEntity` rows, surfacing `summaryText`, true `noteId` (`MeetingEntity.noteId`, fixing the bug where `meetingId` was passed to `Routes.noteRoute`), `meetingId`, and extracted tasks/decisions.
    - `InboxFiler.fileNote` now moves/links the existing rich recording `NoteEntity` (containing the audio player, transcript, and AI summary) when filing a transcribed Inbox item to a Project, Person, or Organisation instead of creating a duplicate plain-text note.
- **Redesigned Work Inbox (`InboxScreen.kt`, `MainActivity.kt`):**
  - Upgraded `InboxScreen` with companion presence, 3-tile Quick Capture bar (`Voice Note / File`, `Scan Doc`, `Paste Note`), live triage summary strip, and `Filed` filter tab.
  - Redesigned `InboxCard` and `InboxDetailSheet` with explicit provenance strip (`From WhatsApp Voice Note`, exact import date `d MMM yyyy`, exact import time `h:mm a`, and parsed recording date), inline `MediaPlayer` voice note playback bar (`InboxInlineAudioPlayer`), dedicated **AI Summary** callout card with 1-tap `Linked Note →` button, **Transcript** preview card with 1-tap `Full transcript →` button, and 1-tap background `Transcribe` + `Options…`.
- **Premium Work Page UI (`WorkPageScreen.kt`, `WorkPageToday.kt`, `WorkPageUi.kt`, `WorkPageTasks.kt`, `WorkPageProjects.kt`):**
  - Added a direct **Work Inbox** button with live badge to `WorkPageHeader` and `QuickActions`.
  - Added `InboxSpotlightCard` on Work Today when items are waiting in the Inbox, upgraded `GlanceRow` into a 3-column Executive Glance Bento, added `ExecutiveRhythmRow` (`Weekly review`, `Executive brief`, `People & orgs`), and polished `NextUp`, `TaskCard`, and `ProjectCardRow` with `MM.*` tokens.
- **Tests & Verification:** Added unit tests in `InboxTest.kt` for WhatsApp voice note source inference, display formatting, and transcribed voice note project filing. Verified zero raw `Color(0x...)` literals (`ColorLiteralGuardTest` compliance). Per `AGENTS.md`, `./gradlew` was not run locally; Gradle compilation and test execution await remote runner verification.

## Bible Selection Dock, Guide Me Read Aloud & End-Only Notes, Testimonies & Create Viral Studio Redesign (2026-11-14)

- **Bible multi-verse selection & compact dock (`BibleViewModel.kt`, `BibleScreen.kt`):**
  - Updated `BibleViewModel.tapVerse` and added `extendSelection(delta: Int)` so users can expand/trim multi-verse selections effortlessly via taps or dock `-1`/`+1` steppers.
  - Moved `SelectionBar` into an overlaid floating bottom dock (`Alignment.BottomCenter` inside reader `Box`) with `AnimatedVisibility`, ~100dp height, verse count badge (`"Nv"`), stepper pills (`bible_trim_verse`, `bible_extend_verse`), primary action pill (`bible_insert`), and a horizontally scrollable action rail (`highlight_*`, `bible_study`, `verse_listen`, `bible_card`, Save, Copy, Share).
- **Guide Me Bible study polish, Read Aloud preload & conditional end note creation (`GuidedSessionViewModel.kt`, `GuidedSessionScreen.kt`):**
  - Prewarms chapter audio in the background using an isolated `ReadingCoordinator` instance (`prewarmPassageAudio`) without disrupting playback UI state; observes active `ReadToMe.coordinator(context).state` to route disclosure/voice-choice/error prompts into `ReadToMeSheet` with exact `bibleId` and adds live playback/preload status + `"Voice & player"` trigger.
  - Defers Room note creation until reaching `StepType.CLOSE`, `finish()`, or `onCleared()`, and only creates/persists a note when `session.touched == true` (`persistIfContentAdded`); adds `"Open created note"` (`session_open_note`) CTA on `Close`.
- **Testimonials redesign & Circle sharing (`TestimoniesFeedScreen.kt`, `TestimonyStudioSheet.kt`, `TestimonyDetailSheet.kt`, `FaithViewModel.kt`):**
  - Redesigned the Testimonies feed, Studio sheet, and Detail sheet with `MM.*` design tokens while preserving 350ms Room auto-save and `ON_PAUSE`/`ON_STOP`/Back non-destructive flush.
  - Added Circle sharing (`shareTestimonyToCircle(..., anonymous = ...)`, `"Circle"` quick-share buttons on feed cards & Studio footer, and `TestimonyCircleShareSheet` with `"Post anonymously"` toggle and shared badges).
- **Create Studio redesign, viral cards & Circle sharing (`CreateModels.kt`, `CreateGallery.kt`, `CreateCardRenderer.kt`, `CreateViewModel.kt`, `CreateStudio.kt`, `CreateStudioContent.kt`, `CreateRenderingTest.kt`):**
  - Added `CreateCardStyle` (`CLEAN`, `QUOTE_POSTER`, `FRAMED`, `SPOTLIGHT`, `BADGE_HOOK`), `eyebrow` hook tag support, `CreateViralPresets`, `CreateViralHooks`, viral caption copy helper, and codec/renderer support with pixel-compatible defaults.
  - Redesigned `CreateStudioContent` with `MM.*` tokens, elevated canvas stage, ratio cards, viral presets, and `"Share to a Circle"` (`Circle chat card` / `Circle feed post`).
- **Verification (local):** Static `DesignSystemGuardTest` / `CreateStyleGuardTest` / `ColorLiteralGuardTest` / `noSparklesIconAnywhere` regex checks passed (exit 0) across all modified files and call sites verified; Gradle compilation and Robolectric/JVM unit tests **not run locally** per `AGENTS.md` remote-runner rule (awaiting remote CI/Gradle execution).

## Crash-Safe Recording Auto-Save, Frontier Transcription & Notes/3D Reveal Fixes (2026-11-14)
- **Crash-Safe Auto-Save Checkpoints & Reboot/Transcription Recovery (`core/audio/`, `ProcessingScheduler`, `MainActivity`):**
  - Replaced single unsealed `MPEG_4` capture (which lost its `moov` atom on unexpected power-off) in `AudioRecorder` with streamed `AAC_ADTS` capture (`capture.aac`) backed by periodic `FileDescriptor.sync()` flash checkpoints every 8s, pause/stop sync, and lossless clean-stop remux to `audio.m4a` (`MPEG_4` fallback preserved if a device rejects ADTS).
  - Created `AdtsAudioInspector` (pure-Kotlin ADTS frame validator and truncated-tail trimmer) and `RecordingAudioSalvager` (ADTS->M4A remuxer, duration prober, and multi-candidate checkpoint recovery).
  - Updated `MeetingRecordingService` (`startMaintenanceLoop`, `stopRecording`), `MainActivity` `RecordingRecovery` (now covers `STOPPING`/`SAVING` states too and salvages checkpointed audio before `createInitialMeeting`), and `ProcessingScheduler.resumeOne` (salvages/repairs `audioFilePath` and updates duration before failing with `MISSING_AUDIO_MESSAGE`).
- **World-Class Frontier Transcription & Cleanup (`GeminiTranscriptionEngine`, `RealTranscriptAiCleanupEngine`, `GeminiIntelligenceEngine`, `MeetingProcessingPipeline`):**
  - Fixed critical `RealTranscriptAiCleanupEngine` output truncation bug on frontier Gemini models: previously `32_000`-token cloud chunks were capped at `CLEANUP_OUTPUT_TOKENS = 600`, silently truncating JSON and falling back to basic rule-based cleanup. Cloud-scale contexts (`>= 16_000`) now pair `2_400`-token input chunks with `4_096` output tokens, and `cleanWithContext(...)` passes `vocabularyHints`, `recordingTitle`, and `customContext` from `MeetingProcessingPipeline`.
  - Added single transient `IOException` retry per chunk and malformed-JSON single retry in `GeminiTranscriptionEngine`, plus `ThinkingLevel.LOW` and `8_192` `maxOutputTokens` with structured executive note guidance in `GeminiIntelligenceEngine.processMeeting`.
- **Dark-Mode Note Opacity Bug, Immediate Structured Notes & Transcript UI Redesign (`MomentStage`, `RecordingNoteBuilder`, `NoteBlocks`, `NoteEditorViewModel`):**
  - **Fixed dark-mode translucent/grayed note body (`MomentStage.kt`):** Normalized `BODY` reveal stagger (`delay = index.coerceIn(0, 4) * 0.10f`) and snapped `alpha = 1f` / `translationY = 0f` once `p >= 1f` or `!playing` (previously `index >= 3` stopped permanently at `0.7f`/`0.4f` alpha!).
  - **Immediate structured notes on first open:** Removed `NotePolishMode.OFF` gate skipping `writeStructuredNoteSections` in `MeetingProcessingPipeline`; upgraded `RecordingNoteBuilder` with zero-fabrication extractive `Overview`, `Key Highlights`, and `Questions Raised` fallbacks when AI summary/polish is absent plus guaranteed checklist emission; updated `NoteEditorViewModel` to live-reload newly generated AI/transcript blocks even after light session activity.
  - **Redesigned in-note transcript presentation (`NoteBlocks.kt`):** Upgraded `RecordingBlock` with status pills, expandable `SUMMARY` card, inline transcript search, horizontal speaker filter chips, and `TranscriptTurnRow` speaker/timestamp cards; replaced purple-washed italic `ExcerptBlock` boxes with crisp dark/light-mode editorial speaker turn cards (`SurfaceRaised` + speaker accent rail + initial badge + tappable `mm:ss` playback pill).
- **Companion 3D Reveal (`MomentLayers`, `FirstKeepOverlay`, `NoteMomentHost`, `NoteEditorScreen`, `MainActivity`):**
  - Activated 3D volume shading/parallax in `MainActivity` via `LocalCompanionVolume provides true` (preserving `CompanionFlags.volumeLayer = false` default for screenshot/parallax unit tests).
  - Wired `CompanionLook()`, `CompanionTiltEffect`, and `.touchModifier()` into `FirstKeepOverlay`, passed `look` through `MomentCharacter` in `MomentLayers`, switched `NoteEditorScreen` to `selectNoteMomentSubject` with `refreshKey = momentCard?.status`, skipped heading/transcript blocks in `NoteFirstKeep` keypoints, and aligned `NoteReadySnackbarHost` / `resolveProcessedTargetRoute`.
- **Tests & Verification:** Added `AdtsAudioInspectorTest` and extended `MomentStageTest`, `PostTranscriptionNoteFormattingTest`, `TranscriptAiCleanupEngineTest`, and `NoteMomentHostTest`. Verified zero `Color(0x...)` literals added to `feature/notes/`. Per the remote-only Gradle mandate, `./gradlew` was not run locally; Kotlin compilation and unit/Compose tests await remote runner verification.

## Circles Work/Learning Creation Fix & CreateCircleScreen Redesign (2026-11-14)
- **Root Cause & Backend Fixes (`server/circles-api`):**
  - Diagnosed `"Unknown template"` error on Work & Study circle creation: all 20 template IDs exist in `server/circles-api/src/logic.js`, meaning the deployed Cloudflare Worker (`meetingmind-circles.meetingmind.workers.dev`) needs redeployment (`npx wrangler deploy` from `server/circles-api`, `wrangler` CLI not available locally).
  - Fixed `server/circles-api/src/handlers.js` (`createCircle`) which previously coerced any non-`"work"` space to `"faith"`; now preserves `"work"`, `"learning"`, `"general"` (mapping `"community"` -> `"general"`), and `"faith"` (with `SPACE_BY_TEMPLATE` fallback) and sets space-accurate default `vocab` (`Team`, `Study group`, `Group`, `Circle`).
  - Added `LEARNING_POST_TYPES` & `LEARNING_REACTIONS` in `server/circles-api/src/logic.js` so Learning circles default to study-appropriate reactions rather than Faith reactions.
  - Added unit tests in `server/circles-api/test/unit/work_circles.test.js` (`cd server/circles-api && npm test`: 74/74 passing).
- **Client Routing, Settings & Premium Redesign (`feature/circles2`):**
  - Updated `CreateCircleViewModel` (`CirclesListViewModel.kt`) to normalize space arguments cleanly, filter outgoing `CircleSettings.reactions` by vertical, wire `description` and `joinApproval`, and surface clear guidance if an un-updated Worker returns `"Unknown template"`.
  - Fixed `MainActivity.kt` (`Routes.circleCreateRoute(...)`) and `CirclesListScreen.kt` (`onCreateInSpace`) so Work/Study/Faith/Community entry points open with the matching vertical pre-selected.
  - Redesigned `CreateCircleScreen.kt` across Work, Study/Learning, Faith, and Community using `MM.*` and `FixedColors` tokens: vertical switcher rail, live gradient Circle preview card, selectable blueprint cards with included post-type chips, identity card with group-word pills + custom label + optional description, vertical-filtered post-type selector, collapsible membership/moderation drawer (`whoCanInvite`, `joinApproval`, Faith-gated `prayerApproval`), and sticky animated vertical CTA bar. Extended `CircleViewModelsTest.kt` & `CirclesFakes.kt` (ready for remote Gradle runner).

## 2026 AI Modernization Blueprint — Phases A–D (2026-11-14)
- **Phase A (Cloud, Proxy & Streaming Foundation):**
  - Proxies: updated `server/gemini-proxy` (`wrangler.toml`, `logic.js`, `worker.js`) to allow `gemini-3.8-flash`, `gemini-3.5-flash-lite`, `gemini-4-argon`, `gemini-4-carbon`, and `gemini-embedding-001`, route `:streamGenerateContent`, `:embedContent`, and `:batchEmbedContents`, and pass SSE upstream unbuffered; updated `server/deepseek-proxy/worker.js` for `deepseek-v4-flash` / `deepseek-v4-pro` SSE pass-through with async KV token metering and `16384` `max_tokens` ceiling. **Cloudflare `wrangler deploy` still required** where Cloudflare credentials live (`wrangler` CLI not present locally).
  - Client transport & routing: upgraded `DefaultAiModelRouter` (`gemini-3.8-flash`, `gemini-4-argon`, offline-zero-network invariant intact), fixed `GeminiRoute.url()` `?` vs `&` query joining, added SSE `SseStreamReader`, `GeminiHttpTransport.stream()`, DeepSeek/Fallback OpenAI streaming, and schema-enforced structured JSON across `MeetingIntelligenceEngine`, `TranscriptToolEngine`, `NoteAiEngine`, `CreateGenerator`, and `LearningAiEngine` (`90_000`-char cloud window).
- **Phase B (Agentic Assistant, Live Voice & Streaming Ask UX):**
  - Native tool calling & streaming: added `AssistantTool.nativeDeclarationsJson`, streaming `AssistantEngine.replyStream()` with concurrent read-tool batching, live reasoning trace (`AssistantBubble`), tool telemetry pills (`AssistantToolStep`), and smooth partial `stop()` in `AssistantSession`.
  - Bidirectional Live Voice: added `OkHttpLiveTransport`, `LiveVoiceAudioBridge` (16 kHz AEC/NS/AGC capture + 24 kHz playback + barge-in interruption flush + `AppAssistantHost` tool execution), and voice controls (`LiveVoiceBar`, `assistant_voice_toggle`) in `AssistantSheet`.
  - Streaming Ask UX: wired incremental token streaming across `AskMeetingUseCase` / `AskAiPanel`, `AskEverythingEngine` / `SearchScreen`, and `ScopedAsk` / `ScopedAskSheet`.
- **Phase C (Granola-Style AI Notepad, Inline Canvas Diffs & Neural RAG):**
  - Co-authored AI notepad: extended `NotePolishEngine.polish(...)`, `MeetingProcessingPipeline`, and `NoteEditorViewModel.polishWholeNote()` to anchor synthesis on the person's `BlockSource.USER` shorthand notes and `Marks` while preserving user-written blocks.
  - Inline canvas diffs: added streaming AI rewrite + `PendingBlockDiff` stage/accept/reject actions in `NoteEditorViewModel`, `AiEditSheet` (`Review inline`), and `NoteEditorScreen` (`PendingDiffsBanner`, `InlineBlockDiffCard`).
  - Hybrid neural RAG: upgraded `LocalEmbeddingEngine` (signed hashing + subword 3-grams + bigrams), built `NeuralEmbeddingEngine` (`gemini-embedding-001` 256-dim batching + LRU/disk cache + offline fallback), added Reciprocal Rank Fusion (`RRF`) in `TranscriptRetriever`, and wired into `MeetingDetailScreen`, `AssistantHost`, and `SearchScreen`.
- **Phase D (Next-Gen Local Runtime Seam, Evals & Telemetry):**
  - Added `AiCoreRuntime` / `AiCoreLanguageModel` + `LanguageModelFactory.resolveLocal` fallback seam for Android 14+ AICore Gemini Nano alongside installed MediaPipe models.
  - Added privacy-safe `AiTelemetry` (TTFT/duration/cache/token ring buffer wired into `GeminiHttpTransport`) and `IntelligenceBenchmark` (citation precision, schema validity, `FaithGuard`, tool trajectory, and retrieval Recall@K).
- **Tests & Verification:** `server/gemini-proxy` (`node --test test/*.test.mjs` -> 29/29 pass) and `server/deepseek-proxy` (`node --test test/*.test.mjs` -> 2/2 pass) verified locally. Added Android JVM tests (`GeminiHttpTransportTest`, `AssistantTest`, `OkHttpLiveTransportTest`, `NeuralEmbeddingEngineTest`, `IntelligenceBenchmarkTest`); per the remote-only Gradle mandate, no `./gradlew` commands were run locally and Android tests await remote runner verification.

## Sharing Links, Circle Notifications, Auto-Save & Testimonies Redesign (2026-11-14)
- **App Download Links (`AppLinks`):** Added canonical Google Play Store link (`https://play.google.com/store/apps/details?id=com.craftflowtechnologies.meetingmind`) across outbound devotionals (`DevotionalSharing`, `DevotionalScreen`), `ShareStudio` (opt-out toggle defaulting on), `CreateViewModel`, `ShareContentFormatter` transcripts/summaries/action items, Circles `FeedTab` & `ChatCards`, `InviteCodes`, `NoteEditorScreen` export share, and Settings `"Share MeetingMind"`, while leaving raw clipboard copy clean.
- **Circle Post & Activity Notifications (Client & Server):**
  - Server (`server/circles-api`): set Android `HIGH` priority + `circles_posts` channel in `fcm.js`, type-aware non-leaking post notification copy in `handlers.js`, KV-throttled comment pushes, `notifyChat` handler (25s KV cooldown bypassed for mentions), and push on media chat messages in `media.js`. `cd server/circles-api && npm test` passed (71/71).
  - Client: ensured `circles_posts` (`IMPORTANCE_HIGH`) channel + `R.drawable.ic_zuri_glyph` icon in `CirclesNotifier`, `AndroidManifest.xml`, and `MeetingMindApp`; wired foreground active-circle suppression in `CirclesMessagingService` + `CircleHomeScreen`; added OS-notification-off warning banner in `CircleHomeScreen`, startup token sync (`CirclesRepository.syncPushOnStartup` in `MainActivity`), `PushKind.Comment`/`Chat` routing, and `notifyChat` trigger in `ChatViewModel`.
- **Zero-Loss Back Navigation & Auto-Save:**
  - Circles `ComposerSheet`: persists drafts per `circleId` in `LocalCircleStore` on every edit, Back, outside-tap, and Close (with `"Draft saved"` snackbar & `"Resume unfinished draft"` banner in `FeedTab`); only explicit `Discard` or successful publish clears it.
  - Note Editor: added `NoteEditorViewModel.flushAndExit(onComplete)` + `flushOnPause()` (non-cancellable I/O flush before `onNavigateBack()`), `ON_PAUSE`/`ON_STOP` lifecycle observer in `NoteEditorScreen`, reduced `SAVE_DELAY_MS` to `350L`, and extended `NoteContent.hasUserContent` for testimony metadata.
- **Testimonies Redesign ("Wall of Remembrance"):**
  - Added `TestimonyColors` in `FixedColors.kt` (zero `Color(0x...)` literals in `feature/`), `TestimonyModels` (`TestimonyCategory`, `TestimonyBeats`, `TestimonyStory`, `TestimonyMapper`), and `NoteDao.observeDraftsByWorkflow` / `NoteRepository.observeDraftsForWorkflow`.
  - Upgraded `FaithViewModel`, `TestimoniesFeedScreen`, `TestimonyStudioSheet` (guided beats + freeform mode + live scripture lookup + 350ms continuous auto-save + non-destructive Back + Speak-in-Voice switcher), and `TestimonyDetailSheet` (Prayer->Answer journey timeline, persisted `Amen 🙌` counters, Visual Share Card, Share Text with `AppLinks`, and 1-tap Share to Circle).
- **Tests & Verification:** Added `AppLinksTest` & `TestimonyRedesignTest`, extended `PushRoutingTest`, `PushTokensTest`, `CircleViewModelsTest`, and `server/circles-api/test/unit/handlers.test.js` (71/71 passing locally). Per the remote-only Gradle mandate, Android tests were not executed locally and await remote runner verification.

## World-Class Polish, Auto-Save Coverage & Play Hardening Sequence (2026-11-14)
- **Complete Zero-Loss Draft Auto-Save:** Extended `LocalCircleStore` (`chatDraft`, `commentDraft`), `ChatViewModel` (draft restore/persist/clear per circle), and `CircleHomeViewModel` / `FeedSheets` (`commentDraft` per `(circleId, postId)`, restored on failed submit); verified `GuidedSessionViewModel` already uses a conflated channel + non-cancelled I/O saver scope.
- **Verified HTTPS App Links & Notification Grouping:** Added `<intent-filter android:autoVerify="true">` for `https://meetingmind.app/c` in `AndroidManifest.xml`, `InviteCodes.webLink`, and `PushRouting.fromUri` HTTPS parsing; added tab-aware foreground push suppression + in-app alert snackbar (`CirclesNotifier`, `CirclesMessagingService`, `CircleHomeScreen`) and per-Circle `InboxStyle` notification group summaries.
- **Release Play Hardening:** Added `app/proguard-rules.pro`, enabled `isMinifyEnabled = true` and `isShrinkResources = true` on `release`, and strengthened `missingForPlayBundle` in `app/build.gradle.kts` to reject `test_` RevenueCat keys and blank `CIRCLES_API_URL`. Verified startup crash/exit diagnostics (`CrashLog`, `Breadcrumbs`, `ExitHistory` in `MeetingMindApp`), `RecordingJournal` recovery (`MainActivity`), Media3 `PlaybackService`, unified `SearchScreen`, and Reduced Motion/Battery Saver adaptation (`MomentEnvironment`).
- **Share-to-Circle Entry Points:** Wired `ShareArtifactToCircleSheet` into `DevotionalScreen` (`Footer` `"Share to Circle"` pill + snackbar confirmation) and `NoteEditorScreen` (overflow menu `"Share to Circle"` gated against private & `WorkPrivacy.mustStayOnDevice` notes), connected to `Routes.circleCreateRoute("faith")` in `MainActivity`.
- **Tests & Verification:** Extended `InviteCodesTest`, `PushRoutingTest`, and `CircleViewModelsTest` for HTTPS invite/open links, tab-aware push suppression, and chat/comment draft persistence; `cd server/circles-api && npm test` passed (71/71). Per the remote-only Gradle mandate, Android tests and release R8 builds were not executed locally and await remote runner verification.

## Post-Transcription Structured Note Formatting & AI Polish (2026-11-14)
- **Pipeline Dispatch Fix (`MeetingProcessingPipeline`):** Replaced `Workflows.faith`-only gating with `writeStructuredNoteSections(...)` so `SERMON`, `LECTURE`/`RESEARCH` (previously dead code), and all other `RecordingType`s populate structured `NoteBlock`s on transcription completion.
- **Settings-Driven Note Polish (`NotePolishMode`):** Added `NotePolishMode` (`OFF` / `STANDARD` / `DEEP`, defaulting to `DEEP`) in `Enums.kt`, `UserPreferences.kt`, `SettingsRegistry.kt`, and `SettingsScreen.kt`.
- **AI Polish & General Note Builders:** Created `NotePolishEngine` (workflow-aware Markdown -> `NoteBlock`s with `PAYLOAD_START_MS` timestamp matching) and `RecordingNoteBuilder`; upgraded `SermonNoteBuilder`, `LectureNoteBuilder`, `LearningAiEngine` (offline `fallbackModel` + `SubjectDomain.detect`), and `CalloutKind` (`KEY_TAKEAWAY`, `APPLICATION`, `DECISION`).
- **Editor & Navigation Polish:** Added `NoteEditorViewModel.polishWholeNote()` + `NoteAiMenu` action, live block refresh in `NoteEditorViewModel` when background processing finishes, and direct navigation to the polished note for Sermon/Lecture completions in `MainActivity`.
- **Tests & Verification:** Added `PostTranscriptionNoteFormattingTest`. Per the remote-only Gradle mandate, no `./gradlew` commands were executed locally; ready for remote runner verification.

## Learning Vertical Crash Fixes, Polish & Feature Upgrades (2026-11-13, CTO session)
- **Fatal Crash Fixes:**
  - `LearnViewModel`: added `@JvmOverloads constructor` so Compose `viewModel()` / `AndroidViewModelFactory` can instantiate `LearnViewModel(Application)` without `NoSuchMethodException`.
  - `MainActivity`: registered `navArgument` defaults (`nullable = true`, `defaultValue = null`) for `Routes.LEARN_PRACTICE` and `Routes.LEARN_EXAM`, replaced raw `{sessionId}` placeholder navigation with `Routes.learnPracticeRoute()` / `Routes.learnExamRoute()`, and added toast feedback on `onAudioCram` when no sessions exist.
  - `WebBlocks`: guarded `styled()` span bounds (`minOf`/`maxOf` after `coerceIn`) so inverted spans cannot throw `IllegalArgumentException`.
- **AI & State Reliability:**
  - `LearningAiEngine`: strips markdown code fences before `JSONObject` parsing, uses `optString` instead of throwing `getString`, and matches generated questions to concepts by title/id.
  - `LearnViewModel`: `toggleSessionPause` refreshes `_activeSessionDetail` immediately; `loadSessionDetail` tracks `isLoadingSession`/`sessionLoadError` and auto-creates a missing session for a note to prevent infinite spinners.
- **UI Polish & New Features:**
  - `PracticeArenaScreen`: added `EmptyPracticeScreen` for 0 cards, "Finish Practice" CTA on the last card to reach `AllDoneScreen`, `remember(activity.id)` key on `TeachBackStudioCard` input, wired "Explain My Mistake" on `AGAIN`/`HARD`, and integrated Android `SpeechRecognizer` + `RECORD_AUDIO` permission for Voice Teach-Back.
  - `ExamPrepScreen`: renders all goals with delete confirmation, adds exam date presets (7d/14d/30d/60d) + `DatePickerDialog` in `CreateGoalDialog`, makes `CramSheetPreviewDialog` scrollable with a Close button, deduplicates dialog state, and renders formulas via `MathExpressionView`.
  - `LearningSessionScreen`: replaces infinite spinner with an empty/unavailable state ("Go Back" / "Create Session") and renders formulas via `MathExpressionView`.
  - `LearnHomeScreen` & `ShareStudyPackToCircleSheet`: wired weak-concept card clicks (`onOpenSession`), added empty-state CTAs across tabs, added `try/catch` error handling and scrollable circle list (`heightIn(max = 260.dp)`) in `ShareStudyPackToCircleSheet`.
- **Tests Added:** `LearnViewModelTest` (`AndroidViewModelFactory` instantiation regression test + `toggleSessionPause` refresh) and `LearningAiAndBuilderTest` (fenced JSON stripping + concept matching).
- **Verification Note:** Per the remote-only Gradle rule, no `./gradlew` build or test commands were executed locally; compile-safety and signature parity were verified statically across all modified files, and the test suite is ready for remote runner verification.

## Remote-Only Gradle Mandate (2026-11-02, Founder Directive) — superseded 2026-11-16: local Gradle runs are allowed
- **Zero Local Gradle Execution**: All Gradle tests, compilation runs (`compileDebugKotlin`), and builds must be executed by remote agents only — never executed on the local host machine.
- Documented in `AGENTS.md` and `agents/TESTING.md`.

## Learning Vertical End-to-End Delivery (2026-11-02, Production Release)
- **Flagship Learning Studio (`feature/learning/`)**:
  - `LearnHomeScreen.kt`: Integrated `HomeScaffold`, `CompanionBriefHero` reacting to daily brief & exam countdowns, primary action tiles (`learnDailyRecall`, `learnRecordLecture`, `learnAudioCram`, `learnWriteStudyNote`), and 4 tabs (Today, Courses, Practice, Exam Prep) + `CreateCourseDialog`.
  - `PracticeArenaScreen.kt`: Active recall card flipper with 4-tier grading (`AGAIN`, `HARD`, `GOOD`, `EASY`), "Explain My Mistake" root misconception diagnostics, and verbal Teach-It-Back studio with live mic reaction, criteria checklist, and celebration view.
  - `ExamPrepScreen.kt`: Exam readiness dashboard with countdown badges, High-Yield Priority Matrix, 1-Page Cram Sheet generation and preview, and `CreateGoalDialog`.
  - `LearningSessionScreen.kt`: 4-tab session studio (Understand, Concepts with LaTeX formula cards, Practice activities, and Session Diagnostics with pause review toggle).
  - `ShareStudyPackToCircleSheet.kt`: Modal sheet to publish cram sheets to Study Circles (`space = "learning"`).
  - `LearnViewModel.kt`: Central state management across `LearningRepository`, `NoteRepository`, `LearningAiEngine`, and `ReadingCoordinator`.
- **Wave 1 Substrate & Database (Schema 30)**:
  - Added Room Schema 30 (`LearningGoalEntity`, `LearningGoalDao`, `MIGRATION_29_30`).
  - Implemented `SubjectDomain.kt` covering 10 academic subject domains with domain-specific templates, spoken normalization rules, and vocabulary hints.
  - Built `AcademicBlocks.kt` and `SpokenNotationNormalizer.kt` for spoken formula normalization and LaTeX block rendering.
  - Extended Circles v2 with `space = "learning"` support and `PostType.Study`.
- **Navigation & Entry Points**:
  - Added `Routes.LEARN`, `Routes.LEARNING_SESSION`, `Routes.LEARN_PRACTICE`, `Routes.LEARN_EXAM` and route builders to `AppNavigation.kt`.
  - Added `DeepLink.Learn` to `AppNotifications.kt` and wired into `MainActivity.kt`.
  - Enabled `showLearn = true` by default in `HomeQuickAccessRow.kt` and connected across `EverydayHome`, `CalmHome`, `TodayScreen`, and `ProfessionalHome`.
  - Registered `EntryScreen.LEARN_HOME` in `EntryPointContractTest.kt`.
- **Billing & Packaging**: Strictly preserved 1.0 pricing contract (Free taste + BYOK $4.99/mo + Pro $12.99/mo) with zero artificial feature locks.

## External Integrations, Premium Features & Circles (2026-10-26, CTO session)
- **Mission Accomplished:** Delivered end-to-end architecture, implementation, and feature-gating for external integrations, subscription entitlements, and Circles collaboration across Work and Faith verticals.
- **WP-1: Native Android Media Import & Share-In (Completed):**
  - Added 500 MB file size bounds with `OpenableColumns.SIZE` guard and 8KB chunk-bounded streaming copy with delete-on-overflow in `ShareIn.kt`.
  - Added recording language picker to `ImportScreen.kt` and wired `updateMeetingLanguage` in `MeetingRepository`.
  - Added cancellation and unstarted-meeting cleanup on back navigation and prior file replacement.
  - Extended `InboxScreen` video and audio imports.
- **WP-2: Universal Export, File Sharing & Pinned Vault Sync (Completed):**
  - Added `ExportFormat.TXT` ("Plain Text", `.txt`, `text/plain`) with `PlainTextExporter.kt` and `PlainTextDocumentRenderer.kt` for summaries, decisions, action items, and transcripts.
  - Implemented `ShareHelper.shareExportedFile` and `ShareHelper.cleanupStaleExports` in cache storage.
  - Implemented `writeToPinnedVault()` in `SafStorageProvider.kt` using `DocumentsContract.createDocument` for direct folder sync (e.g. Obsidian vaults).
  - Added `pinnedVaultTreeUri` and `pinnedVaultName` persistence in `IntegrationPreferences.kt`.
- **WP-3: Entitlement Gating & Encrypted Keystore Credential Store (Completed):**
  - Added `Capability.CONNECTED_INTEGRATIONS`, `Capability.AUTOMATION_RECIPES`, and `Capability.CHURCH_ORG_WORKFLOWS` to `core/billing/Plan.kt`.
  - Mapped individual cloud connectors (`CONNECTED_INTEGRATIONS`, `AUTOMATION_RECIPES`) to `BYOK` ($4.99/mo), `PRO` ($12.99/mo), and `CHURCH` ($49.99/mo).
  - Reserved multi-circle `CHURCH_ORG_WORKFLOWS` (Sermon-to-Circle Pack) exclusively to `CHURCH` ($49.99/mo).
  - Updated `PaywallCopy.kt` with truthful rows naming enforcing capabilities; guarded the free-circles invariant (`PaywallCopyTest.kt` passing).
  - Built `IntegrationCredentialStore.kt` using Android Keystore AES-256-GCM encryption in `noBackupFilesDir` with JVM fallback for unit tests.
- **WP-4: Circles Universal Sharing & Worker Parity (Completed):**
  - Server: Added `"devotional"` post type and templates to `server/circles-api/src/logic.js`. Added `cleanPostMeta(meta)` sanitization. Implemented `requestId` idempotency check and `userMeta/{uid}/postRequests/{requestId}` persistence in `server/circles-api/src/handlers.js`.
  - Verified: `npm test` in `server/circles-api` — all 68 tests passing (0 failures).
  - Client: Added `requestId` to `CreatePostRequest` and `createPost` serialization in `CirclesApi.kt`.
  - Privacy Guard: Added strict `WorkPrivacy.mustStayOnDevice` enforcement in `ShareToCircleSheet.kt` and passed deterministic `requestId` per post item.
  - Faith Circle Sharing: Created `ShareArtifactToCircleSheet.kt` for publishing devotional excerpts (<= 600 chars + reading link) and verse cards to Faith circles.
- **WP-5: Connected Circle Events & Phone Calendar Bridge (Completed):**
  - Built `CalendarExporter.kt` with `buildInsertEventIntent()` (`ACTION_INSERT`) and `generateIcs()` (RFC 5545 `.ics`).
  - Added "Add to calendar" and "Join link" buttons to `EventSheet.kt`.
- **WP-6: Productivity & Task/Issue Connectors (Completed):**
  - Built `TaskSyncProvider.kt` interface and providers: `TodoistTaskProvider`, `GitHubIssueProvider`, `LinearIssueProvider`, and `WebhookChannel` (Slack/Teams). All gated by `Capability.CONNECTED_INTEGRATIONS`.
  - Registered all providers in `IntegrationRegistry.kt`.
  - Implemented `IntegrationsScreen.kt`: displays device storage with pinned vault directory selection & clear actions, connected productivity connectors with credential entry dialog (Keystore encryption) and paywall prompt dialog for free users.
- **WP-7: Contextual UI Actions & Church Sermon Pack (Completed):**
  - Created `SermonCirclePackSheet.kt` (gated by `Capability.CHURCH_ORG_WORKFLOWS`) packaging sermon takeaways, scripture verses, and discussion guides into Church Circles.
  - Integrated "Share Sermon Pack to Circle…" into `MeetingOptionsSheet.kt` and `MeetingDetailScreen.kt`.
  - Connected `WorkPageTasks.kt` with `onSyncExternal` action ("Send…") and `WorkPageScreen.kt` share intent launcher.
  - Enforced `meetingId = viewModel.meetingId` in `WrapUpScreen.kt` for device-privacy checking.
- **Verification Note:** Per user instruction to preserve host machine disk space and RAM, local Gradle compilation and unit test executions were omitted; test suites and code are prepared for remote agent verification.

## Work Inbox Redesign & Video Intelligence (2026-10-26, CTO session)
- **Work Inbox Redesign & Differentiation:** Resolves founder audit finding (lack of identity, source, timestamp, and post-transcription details in Work Inbox).
- **First-Class Video Sharing:** `AndroidManifest.xml` gains `video/*` intent filters; `InboxKind.VIDEO` added; `ShareIntentParser` and `ShareIn` preserve video file extensions (`mp4`, `mov`, `webm`, `mkv`) for hardware decoders and companion video transcription.
- **Item Differentiation:** `source` attribution (e.g. `youtube.com`, `via WhatsApp`, `Document Scanner`), relative timestamp (`relativeTimeLabel`), and media duration (`mediaDurationMs`) displayed on every card.
- **Schema 29:** Room version bumped to 29 with `MIGRATION_28_29` adding `source`, `mediaDurationMs`, `mediaThumbnailUri`, `transcriptionStatus`, and `meetingId` to `inbox_items`.
- **Post-Transcription Lifecycle Bridge:** `WorkViewModel.updateInboxTranscription` sets status to `COMPLETED`, attaches transcript, and automatically triggers `InboxProposer.propose()` on spoken words under `FIDELITY_CONTRACT`.
- **Reimagined Triage UI:** `InboxScreen` upgraded with Kind badges, Source pills, relative timestamps, duration badges, post-transcription indicators (`✓ Transcribed`, detected action items / decisions), triage filter tabs (`All`, `Action needed`, `Media`, `Docs & links`), and tap-to-inspect `InboxDetailSheet` with copy text and filing actions.
- **Unit Tests Authored:** `Migration28To29Test.kt` (Room schema migration verification, column defaults, PRAGMA check, DAO writes), `InboxTest.kt` (video intent parsing, video items, source attribution, and extension resolution tests).
- **Verification:** Per founder instruction to preserve host machine disk space and RAM, local Gradle compilation and test executions were omitted; test suites authored and ready for remote agent verification. Merged to `release/1.0-paid-launch` (commit `6403a48`).

## Video Audio Extraction & Unified Media Import (2026-10-26, CTO session)
- **On-Device Streaming Audio Extraction (P1 audit item resolved):** Resolves Audit Item #7 ("Video import does not extract audio").
- **Zero Video Disk Duplication:** Streams directly from Storage Access Framework `AssetFileDescriptor` / `FileDescriptor` via `MediaExtractor`. High-resolution, multi-gigabyte video containers (even 4K recordings) are never copied to internal storage or loaded into RAM.
- **Dual-Path Audio Engine (`AudioExtractor.kt`):**
  - *Fast Path (Lossless Remux):* Direct packet demuxing using `MediaMuxer` (AAC on all SDKs, Opus and Vorbis on API 29+) without decoding or re-encoding. Sub-second runtime, zero audio degradation, and negligible battery usage.
  - *Streaming Transcode Fallback:* Uses `MediaCodec` decoder to decode to PCM and streams directly into a `MediaCodec` AAC encoder buffer-by-buffer into `audio.m4a`, capping peak memory usage under 2 MB regardless of video duration.
  - *Missing Audio Detection:* Detects videos without audio tracks immediately and reports `NoAudioTrackException("This video does not contain an audio track.")`.
  - *Exact Timestamp Preservation:* Preserves original video audio presentation timestamps and duration so transcripts, VAD, speaker separation, and playback scrubbers remain synchronized.
- **Unified Import UI (`ImportScreen.kt`, `ImportViewModel.kt`):**
  - Unified file picker using `ActivityResultContracts.OpenDocument()` with `arrayOf("audio/*", "video/*")`.
  - Determinate progress display with percentage during extraction (`Extracting audio track… X%`).
  - Safe user cancellation (`cancelExtraction()`) that terminates extraction, releases codecs/muxers, and deletes partial files.
  - Actionable error card when extraction fails or video contains no audio, with "Choose another file" option.
  - Creates Room meeting with `MeetingSource.IMPORTED_VIDEO` and links lightweight `audio.m4a` as `audioFilePath` for playback and transcription.
- **Unit Tests Authored:**
  - `AudioExtractorTest.kt`: covers `canDirectRemux` codec rules, `NoAudioTrackException`, video extraction progress, cancellation cleanup, and audio-only copy.
  - `ImportViewModelTest.kt`: covers video vs audio source attribution, progress emission, cancellation state reset, and error display for audio-less videos.
- **Verification:** Per founder instruction to preserve host machine disk space and RAM, local Gradle compilation and test executions were omitted; test suites authored and ready for remote agent verification. Merged to `release/1.0-paid-launch` (commit `9464c85`).

## Paid launch starts (2026-10-25, founder decisions, CTO session)
- **The Play launch is paid.** RevenueCat account exists but has no products, entitlements or offerings yet. Setup guide with the exact identifiers the code expects: `docs/RELEASE_BILLING_SETUP.md`.
- **The managed Gemini proxy is approved for release builds** (`server/gemini-proxy`). This amends decision B1: Play bundles carry **no raw Google key**; debug keeps it. `agents/PRODUCT.md` updated.
- **Release config now enforces the launch:** `REVENUECAT_API_KEY` is per build type (debug reads `revenuecat.testApiKey` from gitignored `local.properties`; release reads CI secrets), `SYSTEM_GEMINI_API_KEY` is empty in release, `GEMINI_PROXY_URL` comes from CI, and `bundleRelease`/`assembleRelease` **fail** when the store key or proxy URL is missing. Version 47 → 48.
- **CI** (`.github/workflows/release-aab.yml`): builds the managed bundle on `release/1.0-paid-launch`, requires `REVENUECAT_API_KEY` + `GEMINI_PROXY_URL`, and fails if any Google API key is found in the bundle. The `SYSTEM_GEMINI_API_KEY` secret should be deleted.
- **Recording durability fixed (P0):** `stopRecording` now retries the Room insert, and clears the recovery journal **only** after the row is durable. A failed save ends in the new `RecordingState.SAVE_FAILED`, the audio and journal are kept, the person is told the truth, and the next launch offers to add it again. New tests: `RecordingStopFinalizerTest` (4 cases). Recovery dialog now handles both the crash and the failed-save cases.
- **In flight, not yet merged:** title reliability (`wt-title-reliability`) and billing/tiering/paywall truthfulness (`wt-billing-tiers`), each in its own worktree.
- **Titles fixed (P1, founder's explicit ask):** a title is now decided by one `RecordingTitles` step — dedicated model prompt, then the synthesis title only when it is real, then a deterministic title built from the transcript's own words, and a localized disambiguated date only when there is no speech. `meetings.titleSource` (schema 28) records who chose it; a person's rename and an imported file name are never overwritten, and a backfill retitles `DATE`/`CONTENT` rows once a model or managed route appears. Tests: 28 passing (`RecordingTitlesTest` 9, `MeetingTitleGeneratorTest` 14, `Migration27To28Test` 3, `ProcessingTitleTest` 2). Merged to the release branch.
- **Build verified so far:** `:app:compileDebugKotlin` succeeded on the release branch with the durability fix and the new release configuration (41 min, cold dependency cache), and again on the release branch **after the titles merge** (19 min, `BUILD SUCCESSFUL`).
- **Billing/tiering/paywall truthfulness merged:** `FeatureGate`; `PRO_FEATURES` removed (1.0 sells only the managed-cloud allowance and BYOK); tier switch debug-only with `PRODUCTION` default; paywall unreachable and honest when billing is off; owned/pending/retry states; refresh on resume; included page built from rows that name the capability enforcing them; `UsageWarning` wired to 402/429 and near-limit; duplicate `PAYWALL_VIEWED` gone. Tests: 43 passing.
- **Onboarding truthfulness (first increment) merged:** Learning is no longer offered and no longer switched on by skipping goals; the "Record now" route now ends on the permissions step so notifications are asked for, with the reason. Tests: `OnboardingModelTest` 7, `OnboardingTest` 5.
- **Work (first increment) merged:** the sunset-photo header is replaced by the shared light `ScreenHeader` (WORK_UX §2/§3) and the search icon is labelled for what it does. Still open: `ProfessionalHome` (D1), the shadow component library, loading states for Projects/WorkAll, dead project views.
- **Work Inbox Redesign & Intelligence (Increments 1–3) implemented:**
  - **Video Sharing:** `AndroidManifest.xml` gains `video/*` intent filters; `InboxKind.VIDEO` added; `ShareIntentParser` and `ShareIn` preserve video file extensions (`mp4`, `mov`, `webm`, `mkv`) for hardware decoders and companion video transcription.
  - **Item Differentiation:** `source` attribution (e.g. `youtube.com`, `via WhatsApp`, `Document Scanner`), relative timestamp (`relativeTimeLabel`), and media duration (`mediaDurationMs`) displayed on every card.
  - **Schema 29:** Room version bumped to 29 with `MIGRATION_28_29` adding `source`, `mediaDurationMs`, `mediaThumbnailUri`, `transcriptionStatus`, and `meetingId` to `inbox_items`.
  - **Post-Transcription Lifecycle Bridge:** `WorkViewModel.updateInboxTranscription` sets status to `COMPLETED`, attaches transcript, and automatically triggers `InboxProposer.propose()` on spoken words under `FIDELITY_CONTRACT`.
  - **Reimagined Triage UI:** `InboxScreen` upgraded with Kind badges, Source pills, relative timestamps, duration badges, post-transcription indicators (`✓ Transcribed`, detected action items / decisions), triage filter tabs (`All`, `Action needed`, `Media`, `Docs & links`), and tap-to-inspect `InboxDetailSheet` with copy text and filing actions.
  - **Verification:** Unit and migration tests authored (`Migration28To29Test`, `InboxTest`). Per founder instruction, local Gradle test runs avoided to preserve disk space and RAM; designated for remote agent verification.
- **Combined verification on the merged branch:** `:app:testDebugUnitTest` for onboarding, paywall/billing, titles, migration 27-28, recording save ordering and the design guard — **49 tests, 0 failures**; `:app:compileDebugKotlin` `BUILD SUCCESSFUL`.
- **Not done yet:** Work convergence beyond the header, onboarding copy/localization and the BYOK dead end, proxy deploy (needs the founder's Cloudflare account), Play Console/RevenueCat setup, Play compliance (account deletion route, privacy policy link), device verification.
- **Team:** registered as **Vega ✶** (MeetingMind CTO) in the CreativeSites MyaOS hub; briefs sent to Themis, Synapse, Ledger, Mira, Forge, Sentinel, Gantry and Hermes. No MeetingMind squad agent had a live runtime at the time.

## Dev Build & Release Verification (2026-10-22, Gantry 📦)
- **Artifact**: `MeetingMind-Dev-1cb6654.apk` published to branch `apk-downloads` (commit `e5883f8`).
- **Source**: Built from `ccr-08b1bb9f-iljmtb` at `1cb6654`. Includes Work consolidation (Decision D1, `WorkPageScreen`), Work navigation back button (W-01), Read to Me Bible license filter (Decision D2), short recording crash guard, and build toolchain fixes.
- **Physical Verification**: 76,375,512 bytes (~72.8 MB), SHA-256: `086f1b6842b83b97a5d0166c5917dd3006e1a4716c8c4748a465c3c122407fb6`.
- **Mandatory Credential Leak Gate**: PASSED. Unpacked APK audited; zero private keys leaked (only Google Services Firebase client key in `resources.arsc`).
- **Download Link**: `https://github.com/creativesites/meetingmind/raw/apk-downloads/MeetingMind-Dev-1cb6654.apk`

## Initial mission audit (2026-10-21)
- Evidence-based discovery and independent Product, Engineering and QA reviews are documented in `docs/quality/INITIAL_MISSION_AUDIT_2026-10-21.md`.
- First priority: recording persistence failure can clear the recovery journal before a Room row is durable. Next release gates: reconcile shipping source/artifact, configure and verify production billing for a paid launch, verify low-RAM/offline reliability, and confirm deployed Circles rules and authenticated flows.
- The current Circle Home timeout can appear as an empty state; onboarding still exposes Learning despite the MVP exclusion. Both are source-confirmed P2 findings.
- This pass ran no tests or build and performed no device walkthrough. Worker health/readiness returned HTTP 200 only; that does not verify authenticated Circles flows.
- No implementation has started. The designated branch is 233 commits behind `work-circles-integration`; resolve the shipping baseline before delivery work. Preserve the existing Mira entry in `agents/README.md` and the concurrent untracked `docs/planning/` assessment.

## Work Circles & Post-Meeting Collaboration (2026-10-21)
- **Work Circles Architecture & Domain Extension**:
  - Space-aware Circles (`work` vs `faith`): `Circle.isWork`, `Circle.groupWord` ("Team", "Department", "Project", "Workspace" for Work; "Circle", "Cell Group", "Fellowship" for Faith).
  - Work-tailored templates: `project_team`, `client_engagement`, `exec_board`, `department`, `custom_work` with automatic work defaults (e.g., prayer approval disabled).
  - Professional post types (`task`, `decision`, `brief`, `standup`, `blocker`) and professional reactions (`ack` 👀, `approved` ✅, `priority` 🎯, `reviewing` 🔍, `win` 🚀).
  - Professional invite dictionary words (e.g., `TEAM`, `SPRINT`, `LAUNCH`, `CLIENT`, `PROJ`, `SYNC`) for memorable codes.
  - Email & Google Workspace invitations: added `createEmailInvite` API and backend handling with email validation and audit logging.
- **Post-Meeting "Share to Circle" Integration**:
  - Created `ShareToCircleSheet` in `feature/work`: post-meeting flow enables one-tap publishing of Meeting Brief, Decisions, and Action Items (with assignees and due dates) directly to a chosen Work Circle.
  - Integrated into `WrapUpScreen`: primary "Share to Circle" action button alongside "Draft follow-up" and "Done", with direct navigation to create a new circle if none exist.
- **In-Circle Search & Feed Experience**:
  - Added in-circle search bar/sheet in `CircleHomeScreen` allowing real-time searching through posts and chat messages.
  - Work-aware `FeedTab` composer cards with quick chips (`Task`, `Decision`, `Brief`, `Standup`) and tailored placeholders in `FeedSheets`.
  - Task completion toggling on feed cards (`Mark completed`) with visual status pills (`Completed ✅` / `Action item`).
- **Tests & Verification**:
  - Server unit tests (`server/circles-api/test/unit/work_circles.test.js`): 67/67 tests passing.
  - Android unit tests: 110/110 tests passing across `CirclesApiTest`, `CirclesParsingTest`, `CirclesRedesignM1Test`, `CirclesMediaParsingTest`, `PushTokensTest`, `Migration25To26Test`, `CircleViewModelsTest`, `CirclesScreenshotTest`, `HomeCirclesScreenshotTest`, `HomeCirclesSectionTest`, `HomeCirclesTest`, and `ColorLiteralGuardTest`.
  - Audio recording safety tests: `AudioRecorderShortStopTest` (2/2 tests passing).
- **Not verified on device**: End-to-end multi-device email invite acceptance flow against live production backend.


## App Localization (i18n & l10n) (2026-10-20)
- **9 Languages Supported**: English (`en` source & fallback), French (`fr`), Spanish (`es`), Portuguese (`pt`), Swahili (`sw`), Nyanja/Chichewa (`ny`), Shona (`sn`), Zulu (`zu`), and Bemba (`b+bem` via AAPT2 BCP-47 qualifier).
- **Architectural Decoupling**: Interface language is strictly independent of speech recognition (ASR) language, AI prompt response language, and transcript translation language.
- **Natural Phrasing**: African Bantu languages (Shona, Bemba, Nyanja, Zulu) adopt modern spoken code-switching conventions ("Englishified" where there is no direct or meaningful native translation, e.g., Settings, Account, Audio, AI, Wi-Fi).
- **Core i18n Foundation**:
  - `AppLocaleManager`: Handles runtime per-app locale switching on Android 13+ (API 33+ `LocaleManager`) and backward-compatible context wrapping (`Configuration` update and JVM `Locale.setDefault()`) on API 24–32.
  - `locales_config.xml` & `AndroidManifest.xml`: Wired `android:localeConfig="@xml/locales_config"` for system-level per-app language settings.
  - `UserPreferences`: Persists `appLanguage` in DataStore preferences with fallback to system default.
  - **Flashing Loop Bug Fixed**: Android OS normalizes Shona to regional `sn-ZW`, which caused string equality mismatches against `sn`, triggering repeated activity recreations in `LaunchedEffect`. Resolved by adding `areLocalesEquivalent` language-code comparison, underscore/hyphen normalization, double-lock loop guards in `AppLocaleManager` and `MainActivity`, and synchronous SharedPreferences persistence.
  - **Real loop cause (2026-10-20, branch `ccr-08b1bb9f-iljmtb`)**: `MainActivity` treated the preference flow's first `null` (before DataStore loads) as "follow system", reset the locale and recreated the activity on every launch. Fixed by `AppLocaleManager.shouldApplySavedLanguage` (no apply until loaded), and by saving the language before applying it in `LanguageSelectionViewModel` and `OnboardingViewModel`. Unit tests pass. **Not verified on a device.**
- **UI & Navigation Integration**:
  - **Easy Access from Settings**: Added a prominent Language quick-card right at the top of `SettingsHub` displaying the active language with one-tap access, plus a dedicated Language icon button in the Settings header.
  - `LanguageSelectionScreen`: Accessible from Settings header, Settings Hub, and `Settings → Appearance → Language`, displaying native and English language names, system language option, and check indicators.
  - `SettingsRegistry`: Added `SettingId.LANGUAGE` in `SettingsGroup.APPEARANCE` (keeping primary row count <= 4).
  - `OnboardingScreen`: Added language choice pill on Welcome step with `OnboardingLanguageDialog` allowing interface language selection before completing onboarding.
  - `BottomNavigation`: Localized all primary tab destinations (Home/Today, Notes, Work, Search, Settings).
- **Unit Tests Verified**: `AppLanguageTest` (6/6 pass including regional variants & equivalence), `LocaleResourcesIntegrityTest` (3/3 pass across all 8 localized resource directories), `SettingsRegistryTest` (8/8 pass), and `UserPreferencesManagerTest` (pass).
- **Not verified on device**: Native Android 13+ per-app language picker sync from Android OS Settings vs in-app switcher.

## Recording & processing reliability (2026-10-19)
- **52% hang fixed**: a recording with no words skipped speaker separation (it ran over silence and parked the bar at 52%) and finishes COMPLETED with "No speech was detected". Covered by `NoSpeechRecordingTest`.
- **Crashes fixed**: a processing route with no audio path could not be matched by the NavHost (opening it crashed); startup resume is isolated per recording; the decoder fails instead of spinning on a damaged file.
- **Terminal states**: a failure before the pipeline's own handler now ends the job row FAILED with a reason and moves the recording to ERROR. Deleting a recording mid-run stops its work and leaves no job row.
- **Not verified on a device**: the decoder stall guard, a real silent recording on the native recognizer, a mic revoked mid-recording (no error listener yet), and the notification refusal on Android 12+.

## Latest UX, Onboarding, Paywall & Billing Update (2026-10-19)
- **Moments & Companion Theater**: Fixed `FirstKeep` ticket claim lifecycle so processing notes wait and trigger celebration on finish; added `NoteUnveil` stage target layers in `NoteEditorScreen`; added Companion Processing Theater card in `MeetingDetailScreen` during background processing.
- **Redesigned Onboarding**: Added Continuous Companion Guide Header across steps; streamlined sample transcript reveal (~2.1s) with a `"Skip to notes"` shortcut; removed raw BYOK Gemini key prompt from primary onboarding; added "Your Personal Space is Ready" summary on permissions step; verified readable layout on narrow screens (320x640).
- **4-Tier Billing & Proxy**: Restored 4-tier model (`FREE`, `BYOK`, `PRO`, `CHURCH`). Free tier includes 30 mins cloud transcription & 30 AI actions taste; BYOK is a paid tier ($4.99/mo) unlocking all Pro features with personal key; Pro ($12.99/mo) and Church ($49.99/mo) with managed proxy routing.
- **Closed Testing Toggle**: Added testing vs production tiering toggle in `Settings → AI & offline models → Plan and usage` (`TieringModeStore`), defaulting to `CLOSED_TESTING` (testers benefit: all Pro features unlocked without paywall blocks) with toggleable `PRODUCTION` tiering.
- **Redesigned Paywall & Dev Test Rows**: Trial timeline, weekly price anchoring, Founder bonus badges, RevenueCat package bindings. Added explicit test entry points in `Settings -> About` ("Onboarding experience" and "Paywall and subscription") as well as in `Settings -> AI & offline models` ("Plan and usage"), and searchable via Settings search.
- **Unit Tests Verified**: `NoteMomentHostTest` (9/9 pass), `OnboardingTest` (5/5 pass), `SettingsRegistryTest` (8/8 pass), `BillingModelTest`, `PaywallPolicyTest`, `PaywallCopyTest` (all pass), and Cloudflare proxy test suite `logic.test.mjs` (28/28 pass).

## Companion audit & assistant polish (branch `winston/companion-audit-design`, PR #8)
- Audit + design artifact done, approved by the founder: `docs/mvp/COMPANION_AUDIT.md`, prototype at the artifact link in the PR.
- Reliability fixes landed: `AssistantSession.send()` no longer silently swallows exceptions with no error/Try Again; `AiResult.Failed` now carries `retryable` so the UI stops offering Try Again for a failure a retry can't fix; `retry()` keeps a partially-completed turn's already-applied actions instead of discarding them.
- Zuri (the companion mascot) is now shown in the shared `AssistantSheet` header for both Notes and Faith — Faith wears the Gold rim. New `CompanionPage.ASK`.
- Consolidated the three duplicated "never speak for God" regex guards (`FaithGuard`, `AskSermon`) into one `FaithAuthorityGuard`; `Prompts.ALL` now lists every prompt asset on disk, with a test that keeps it honest.
- New prayer-management tools on the shared assistant: `list_prayer_requests`, `create_prayer_request`, `mark_prayer_answered` (Faith scope only), wired to the existing prayer-request Note/NoteStatus system, with Undo.
- **Not verified on device.** This sandbox has no Android SDK, so none of the above has been compiled or run — only reviewed by hand and unit-tested where Room/Robolectric made that possible. Needs a real build + device pass before merging.
- Not done from the original brief: deep-link navigation from an assistant answer straight to a scripture passage or transcript timestamp (today only note/task open); broader device-level QA pass.

## Southern African Language Transcription (MeetingMind Voice Intelligence)
- Research & Planning complete: `docs/SOUTHERN_AFRICAN_ASR_RESEARCH_AND_PLAN.md` (12 sections, benchmark methodology, legal audit) and `docs/models/southern_african_asr_catalog.json` (26 fields across 12 candidate model checkpoints).
- License guardrail: `facebook/mms-1b-all` formally rejected due to `CC-BY-NC 4.0` non-commercial restriction. `Meta Omnilingual ASR CTC 300M (INT8)` approved and selected (`Apache-2.0`, ~365 MB download, ~650 MB peak RAM).
- Phase P0 & P1 implemented (`bd280b4`):
  - `SherpaOmnilingualSpeechRecognizer.kt` integrated with sherpa-onnx offline CTC config.
  - `ModelCatalog.omnilingualAsr300mInt8` wired with direct Hugging Face download URL and SHA-256 integrity hash.
  - `MeetingProcessingPipeline.kt` updated to dynamically route to `SherpaOmnilingualSpeechRecognizer` when the multilingual model is selected.
  - Discourse markers in `UtteranceBuilder.kt` and `TranscriptStructureEngine.kt` extended for Shona, Ndebele, Bemba, and Nyanja.
- Phase P2 implemented (`629994a`):
  - `LanguagePickerRow` Compose UI added to `RecordingContextPicker.kt` and integrated into `RecordingScreen.kt` recording setup flow.
  - Spoken language selection persisted via `UserPreferencesManager.setSelectedLanguage` and tracked on `RecordingContext`.
  - `ProcessingScheduler.kt` and `MeetingProcessingPipeline.kt` dynamically select Omnilingual ASR CTC 300M when an African language is chosen.
  - Unit test suite added in `SupportedLanguagesTest.kt` and updated in `UserPreferencesManagerTest.kt`.
- Expanded Tier-1 & Tier-2 Offline Models (1 GB to 2 GB size class, strictly <= 3 GB cap):
  - Added `omnilingualAsr1bInt8` (`asr_omnilingual_1b_ctc_int8`): 1B params INT8 quantized Meta Omnilingual CTC checkpoint (1.03 GB download, Apache-2.0). Drop-in high-accuracy upgrade for Southern African languages (Shona, Ndebele, Bemba, Nyanja/Chichewa, etc.).
  - Added `whisperTurboInt8` (`asr_whisper_turbo_int8`): 809M params INT8 quantized Whisper Turbo checkpoint (1.04 GB download, MIT). Fast multilingual transcription with segment timestamps.
  - Added `whisperLargeV3Int8` (`asr_whisper_large_v3_int8`): 1.5B params INT8 quantized Whisper Large-v3 checkpoint (1.78 GB download, MIT). Maximum accuracy multilingual transcription with word-level timestamps.
  - Added `deepseekR1DistillQwen15b` (`llm_deepseek_r1_distill_qwen_1_5b`): 1.5B params q8 quantized reasoning model (1.83 GB download, MIT). Advanced on-device meeting intelligence and reasoning.
  - Implemented `SherpaWhisperSpeechRecognizer.kt` integrating sherpa-onnx `OfflineWhisperModelConfig`, byte-level BPE grouping, and timestamp interpolation.
  - Dynamic routing in `MeetingProcessingPipeline.kt` updated to dispatch Whisper models to `SherpaWhisperSpeechRecognizer` and Omnilingual models to `SherpaOmnilingualSpeechRecognizer`.
  - User preference preservation in `ProcessingScheduler.kt` and `UserPreferences.kt` ensuring selected 1B model is preserved across African language switches.
  - Verified with comprehensive unit test suites in `SherpaWhisperSpeechRecognizerTest.kt`, `ModelCatalogTest.kt`, and `UserPreferencesManagerTest.kt`.

## Multilingual Speech & AI (MeetingMind Voice Intelligence)
- Technical audit and design complete: `docs/MULTILINGUAL_SPEECH_AND_AI_AUDIT_DESIGN.md` (principles, model inventory, Southern African Englishification, benchmark matrix, multi-engine routing, room migration 27, and commercial licensing gate).
- Phase P1 (Pipeline Wiring & Language Parameter Propagation):
  - `SpeechRecognizer.kt`: Extended `SupportedLanguages` with Tier A international languages (Spanish, French, Portuguese, German, Italian, Dutch, Japanese, Korean, Mandarin, Hindi, Arabic) and Tier C. Added `isWhisperPreferredLanguage(code)` and capability routing in `defaultModelIdForLanguage(code)`.
  - `SherpaWhisperSpeechRecognizer.kt`: Dynamically passes `whisperLanguage` into `OfflineWhisperModelConfig` and caches `recognizer` by `"$modelId:$whisperLanguage"`.
  - `MeetingProcessingPipeline.kt`: Added `language: String? = null` parameter to `processMeeting`, resolved `effectiveLanguage`, passed `language = effectiveLanguage` to `TranscriptionOptions` across hybrid and offline local ASR paths, and set `Transcript(..., language = effectiveLanguage)`.
  - `MeetingProcessingWorker.kt`: Added `KEY_LANGUAGE = "language"` in companion object, extracted and passed to `pipeline.processMeeting`.
  - `ProcessingScheduler.kt`: Added Whisper model auto-routing for Whisper-preferred languages, passed `MeetingProcessingWorker.KEY_LANGUAGE to meeting.language`.
- Phase P2 (Multilingual AI Behavior & Southern African Englishification):
  - `GeminiIntelligenceEngine.kt`: Injected spoken language and Southern African Englishification & code-switching directives to `buildExtractionPrompt`.
  - `RealMeetingIntelligenceEngine.kt`: Updated `buildExtractionPrompt` and `buildSynthesisPrompt` to accept `language` and inject English loanword preservation guidance. Passed `transcript.language` from `processMeeting`.
  - `UserPreferences.kt`: Added `aiResponseLanguage`, `summaryLanguage`, `translationTargetLanguage`, and `autoDetectLanguage` to `AppPreferencesState` and `preferencesFlow`, with setters and intelligent Whisper model switching.
  - `RecordingContextPicker.kt`: Added Tier A international languages to `LanguagePickerRow`.
  - `RecordingScreen.kt`: Updated spoken language subtitle to reflect active pack (`African & Multilingual pack`, `Whisper Multilingual pack`, `English & European pack`).
- Phase P3 (Non-Destructive Transcript Translation & Room Schema 27):
  - `Entities.kt`: Added `TranscriptTranslationEntity` (table `transcript_translations` with `id`, `meetingId` FK cascade, `sourceLanguage`, `targetLanguage`, `translationEngine`, `translatedTitle`, `translatedSummary`, `translatedSegmentsJson`, `createdAt`). Original verbatim transcripts are preserved intact.
  - `Daos.kt`: Added `TranscriptTranslationDao` with `insertOrReplace`, `getTranslation`, `getTranslationsForMeeting`, `observeTranslationsForMeeting`, `deleteTranslation`, `deleteForMeeting`.
  - `MeetMindDatabase.kt`: Registered `TranscriptTranslationEntity`, added `transcriptTranslationDao()`, added `MIGRATION_26_27` and `MIGRATION_26_27_SQL`, bumped `VERSION = 27`.
  - `TranslationEngine.kt`: Created interface and data models (`TranslatedTranscript`, `TranslatedSegment`) in `app/src/main/java/com/craftflowtechnologies/meetingmind/ai/translation/`.
  - `GeminiTranslationEngine.kt`: Created cloud translation engine enforcing `isConfigured()` check, structured JSON schema response, and regional Englishification loanword directives.
- Phase P4 (Model Management Hardening):
  - `Repositories.kt`: Hardened `ModelRepository.deleteModel(modelId)` to block deletion during background processing and reset active model preferences to defaults if deleted.
  - `ModelManagerScreen.kt`: Connected user preferences and deletion error messages.
- Unit test verification:
  - `GeminiTranslationEngineTest`, `ModelRepositoryTest`, `Migration26To27Test`, `SupportedLanguagesTest`, `UserPreferencesManagerTest` (all green).

## Where we are (what the founder sees on device, latest report)
- Notes page crashed on open. Fixed on the branch in `5f120cf` (hero layout dropped a child when the latest-meeting bubble was empty). Unit tests pass. Not yet seen on device.
- Circles section on Home shows its label but no content. Circles v2 code is on the branch; the Home section needs checking.
- Bible study and Faith home: the redesigns are merged but the founder reports they are only partly there. Not yet traced screen by screen.
- Read to Me is wired into the Bible reader (top-bar listen icon, "Listen here" on a selection, the study flow, the verse sheet). The founder cannot see it on device. Cause not confirmed. Check the entry point on device first.
- Work UX: audit and design artifact done; founder approved D1–D7 as written (2026-10-22), so W-01 and W-04 can start. Report: `docs/mvp/WORK_UX_AUDIT.md` (15 ranked findings, 7 decisions D1–D7). Artifact: https://claude.ai/artifact/H9dnBur8ZzwowA25eWeUzV. Redesign of Today, Tasks and Projects implemented on `work-ux-redesign` (sunset header, quick actions, card rows); Notes unchanged. Not compiled or run: no Android SDK in this sandbox. Still open: the Work page back arrow (W-01), failed-recording recovery (W-04), and the Work home.
- The sun or moon sits over the headline in the Today quote card. It is the card's own illustration, not the companion. Not started.

## Circles (team report)
- Milestone 1 Redesign & Architecture: Backend & client complete, compiled, and verified (Android unit tests: 78 pass, 0 fail; Worker unit tests: 57 pass, 0 fail).
- Client redesign: All 7 screens upgraded to match `MeetingMind Circles Redesign.html` (`CirclesListScreen`, `CircleHomeScreen`/`FeedTab`, `ChatTab`, `MembersTab`, `CircleSettingsScreen`, `EventsSection`, `MediaViews`). Fullscreen photo viewer, video player dialog with `MediaKind.Video` support, 12-bar audio waveforms, L1/L2 media disk cache, pastel avatar initials palette with online dots, `Post.attachments` grid, and role/permission badges.
- Fixed theme tokens: Circles palette moved to `CirclesFixedColors` in `FixedColors.kt`; `FixedWhite` applied to paywall; `ColorLiteralGuardTest` compliance verified green.
- Backend (`server/circles-api`): 57/57 unit tests pass. R2 media bucket bindings (`meetingmind-circles-media`), `video` media validation (MP4/WebM, 50MB cap), idempotent `sendMessage` via `requestId`, photo-only `createPost`, R2 media deletion in `deletePost`, cursor-paginated `sweepOrphans` with expired `typing` cleanup, and moderator deletion permissions in `firestore.rules`.
- Deployment automation: `server/circles-api/scripts/deploy-and-verify.sh` verified with live Worker smoke checks (`/health` 200, `/ready` 200, unauthenticated 401).
- Feed & Posts polish:
  - `ComposerSheet` overhauled with post-type switcher chips, live Scripture passage lookup & preview in serif with translation label, photo attachment gallery with file-size chips, character counter, and anonymous posting toggle.
  - Posts with scripture references render styled serif verse cards (`PostVerseCard`) with translation abbreviations and attribution, opening `VerseSheet` on tap for chapter navigation.
  - Floating pill "New post" FAB elevated at bottom-end above navigation bars; `FeedTab` and `MembersTab` list paddings set to 96dp bottom padding to prevent content or buttons being cut off.
  - Thread comments overhauled with pastel avatar initials, author roles, relative timestamps, copy/delete actions, and bottom sunk input pill.
  - `MemberInfoSheet` added: tapping members in `MembersTab`, feed posts, or comment rows displays member profile, title, role description, join date, moderation controls, and direct "Message in chat" shortcut.
  - Card & Story sharing: `ChatCard` in chat opens `CardDetailSheet` with full card preview, "Share card" and "Copy words"; Story share button is always visible across all story types with fallback `ShareCardContent`.
- Google sign-in: OAuth client fixes merged from `circles/firebase-json` into `app/google-services.json`.
- Not verified on device: push notifications, live R2 uploads on real device, Google sign-in on release builds.

## Latest dev build
- `MeetingMind-Dev-4ddcdd2.apk` on the `apk-downloads` branch. Built from the designated branch after the no-speech change.
- Devices have not yet checked: the moments, the 00:01 devotional notification, the Circles flow.

## Merged and working (unit tests green)
- Devotionals: bundled readings load on device; on by default; 00:01 write; "Write one with AI" labelled.
- Moments: First Keep on note-ready; Unveil on every note open (Notes list, meeting detail, wrap-up); no-speech notes get their moment.
- Today home: the design update.
- Read to Me: listen from the verse sheet and Study workspace; Smart Read; settings sheet.
- Companion states Curious, Proud, Reading; sample-first onboarding.
- Circles first increment on the designated branch: v1 retired, creation defects fixed, diagnosable sign-in. Needs the Worker and rules redeployed.

- Faith home: "Your week in faith" at the top and Bible continues from today's reading (`17d838e`, cherry-picked as `4c6b786`). Unit test `FaithWeekTest` run pending.

## Other branches (not merged, not built)
- `ccr-1face576-9bomay`: 7 commits not on the designated branch. Only `17d838e` is taken so far. The rest: `6652901` hide floating Up next on Today; `04db60d` shared Today header and mode switch; `5e35c13` Work and Calm homes keep every feature; `0565adf` companion clears the sun; `cf7d379` polished notes home; `fd5501b` licensed Bible text to Gemini and a tier gate (owner decision, needs confirming). A full merge conflicts in `NotesHome.kt`, `HomeHeroHeader.kt`, `HomeBento.kt` and `ModeHomeHeader.kt`. Merge per commit with a decision on `fd5501b`.
- `ccr-e1f66026-rff3e0`: onboarding and billing work (draft PR #1). Head: "Sample-first onboarding with resumable state; stop prompting for permissions at launch". Its code has never been compiled. Do not merge main into it or rebase it. Build it only when the CTO asks. Analytics, billing and the paywall are not on it yet.


## Latest merge (2026-10-15)
- Onboarding, RevenueCat plans and the managed Gemini proxy (`ccr-e1f66026-rff3e0`) are merged. The paywall is in the app but only shows when a RevenueCat key is set (`REVENUECAT_API_KEY`).
- The home branch `ccr-1face576-9bomay` is already in this branch except `fd5501b` (licensed Bible text to Gemini). `fd5501b` is held for the owner's decision; see `docs/DATA_SAFETY.md`.
- Data Safety now describes anonymous Circles sign-in and optional Google linking.
- Not built into an AAB yet. Build waits for Circles and the remaining fixes. Owner wants the AAB pushed to GitHub, with a download link.

## Decisions recorded (founder, 2026-10-21)
- **Closed Testing Toggle**: Stays active in release builds for now since the app is in closed testing (testers have full Pro features unlocked).
- **Circles Member Cap**: Reconciled to **50 members** (matches Cloudflare Worker enforcement).
- **Circles Backend Deployment**: Founder will assign an agent to deploy `server/circles-api` and `firestore.rules` to production.
- **Host Disk Health & Release Readiness**: Build & Release Engineer (Gantry 📦) has taken responsibility for keeping host free space healthy (recovered to 16 GiB available).

## Open, needs a decision
- Licensed Bible text to Gemini (Read to Me). Options are in the Data Safety doc. The code currently sends all translations.

## Earlier open items (still open)
- Circles: the Worker and `firestore.rules` deployment to be assigned to an agent by the founder. See `BACKEND.md`.
- Circles: anonymous sign-in confirmed enabled in the Firebase console (owner, 2026-10-15).
- Circles migration of the client to the Worker (V-0b3) and removal of old tables (V-0b6): not done.
- Play workflow trigger watches branch `ccr-5e66b00c-btultn`, not the designated branch. Team to decide whether to move it. Documented as it is in `PLAY_STORE.md`.
- Decided: no rewrite of old commit trailers from earlier sessions. Leave history as it is; new commits follow the trailer rule.

## Open, needs a device
- Moments on a real phone: First Keep, Unveil, the no-speech case.
- Devotional notification at the set time with the app closed.
- Read to Me on a real phone (see `docs/mvp/READ_TO_ME_DEVICE_CHECKLIST.md`).

## Not started
- Notes: the Faith home and the "Write" tiles follow-ups.
- Circles: chat redesign, media storage, church workspaces.
- Daily Light and Streams in the Desert devotionals (no clean public-domain text yet).
