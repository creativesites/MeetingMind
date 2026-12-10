# Circles notifications and unread: validation report

Date: 10 Dec 2026. Companion to `circles-notifications-audit.md` (the audit, gaps and model).

**No phone or emulator was attached to this session.** Nothing below was tried on a real device. Each scenario says
what proves it today (unit tests on the Worker, the Firestore rules emulator, app unit tests) and what still needs a
person with a phone. The device checklist at the end is what to run before release.

## What was built

| Layer | What |
|---|---|
| Worker | `users/{uid}.notify` settings, `setNotifyPrefs`, `setCircleNotify`, `getNotifyPrefs`; `pushDecision` before every push; per-person burst grouping (30 s) with one replacing notification per circle (`chat_<id>`, `post_<id>`, `mention_<id>_<msg>`); category channels; hidden previews; quiet hours; mention and reply targeting from `notifyChat {messageId}`; tidy-up on leave and removal. |
| Rules | A member may move only their own `readChatAt` / `readFeedAt` forward (never past the server time) and keep `feedSeen` (≤ 60 ids). Settings on the user doc stay Worker-only. |
| App data | `NotifyPrefs` (mirror of the Worker's model), `CircleUnread` / `ReadState` (the arithmetic), live listeners for my member doc and settings, `setReadCursors`, message ids on send. |
| App screens | Circles list: per-circle counts, muted bell, one summary line, settings from the bell. Circle: the ⋯ › Notifications sheet (Everything, Custom, Muted) with the daily rhythm; the full settings screen. Chat: read follows what is on screen; fixed "New messages" divider; opens at the first unread; stays at the newest message when the keyboard opens. Updates: posts on screen count as seen; opening one post marks only that post. |
| Android | Five channels in a "Circles" group (chat, mentions and replies, posts, prayer and reminders, announcements); the person's own channel choices are never overwritten; tag-based replace and clear; summary only when a circle has two or more; reading clears that chat's or post's notifications; leaving clears the circle's; sign-out clears all. |

## Acceptance scenarios

| # | Scenario | Proven by | Device check needed |
|---|---|---|---|
| 1 | Three circles, two with something new: the list shows counts on two, a calm row on the third | `CircleUnreadTest` "three circles, two with something new" | Look at the list |
| 2 | A muted circle still updates its count | Counts never read settings (`ReadState.count` has no settings input); Worker test "muted circle" | Mute, receive, see the count |
| 3 | All Circles pushes off: no pushes, counts still work | Worker `pushDecision` "all_off"; `CircleUnreadTest` "all off" | |
| 4 | Mentions only | Worker "mentions-only custom"; app "mentions only" | |
| 5 | Reading some versus all | `advanceChat` / `advanceFeed` tests; "Mark as read" sets both cursors | Scroll halfway, leave, come back |
| 6 | A burst becomes one notification | Worker "burst of 5 gives one push then 4 new messages with the same tag" | Watch the shade during a burst |
| 7 | Tapping opens the right place | `PushRoutingTest`; `CircleUnreadTest` "a mention push opens the chat at that message"; missing message says so | Tap from background and from killed |
| 8 | Restart keeps read state | Cursors live on the server (`members/{uid}`) with a local floor | Kill the app, reopen |
| 9 | Two devices agree | Cursors and settings are live listeners; rules forbid moving a cursor back | Two phones, one account |
| 10 | Losing membership stops pushes and clears state | Worker "leaving tidies prefs and stops pushes"; app clears the circle's notifications | Be removed by an admin |
| 11 | Permission denied | Settings screen reads the permission and each channel each time it comes to the front, and links to Android's page | Deny, then fix from the screen |
| 12 | Feed-only unread | `CircleUnreadTest` (circle b) | |
| 13 | Chat-only unread | `CircleUnreadTest` (circle a) | |
| 14 | Opening one post doesn't clear others | `CircleUnreadTest` "opening one post marks only that post read" | |

## Known limits

- The tail of a burst: the first message notifies at once; later ones within 30 s are held and announced with the next
  message. If no message follows, the held ones are not pushed separately; the count in the app shows them.
- Comments are tracked per post (the post's own "New replies"), not counted on the Circles list.
- Counts look at the newest 50 messages and 30 posts per circle; beyond that the list says "50+".
- Quiet hours use the phone's time zone when they were last saved.
- A chat message written while offline is announced by `notifyChat` once sent; if the Worker can't see the message
  yet it falls back to an ordinary message push (no mention targeting) for that one.

## Device checklist (before release)

1. Fresh install on Android 13+: the first circle asks for permission once; "Don't allow" leaves the in-app counts working and the settings screen says what to do.
2. Turn off "Circle chat" in Android settings: chat pushes stop; mentions still arrive; the settings screen names the blocked channel.
3. Three circles, messages from a second account in two: counts and the summary line match; no red badges.
4. Burst of ten messages: one notification that ends as "10 new messages"; opening the chat clears it.
5. Mention while muted: arrives on "Mentions and replies"; tap opens the chat at that message.
6. App in front on Updates of the same circle: no system notification for that circle's posts.
7. Kill the app; tap a post notification: opens the post. Tap a removed post's notification: the thread says the post was removed.
8. Second phone on the same account: read on one, the count drops on the other within seconds.
9. Admin removes you: notifications for that circle clear; no more arrive.
10. Light and dark, large font, TalkBack: switches read as "Chat messages, on, switch"; counts read as "3 messages".

## Sharing (same round)

| What | Proven by | Device check needed |
|---|---|---|
| Share file v1 (devotional, meeting, note kinds) round-trips; newer versions refused plainly; junk never crashes | `CircleShareTest` (15) | |
| What each kind of circle takes matches the Worker (faith and general: devotional, prayer, plan, verse, note; work: meeting, note; learning: meeting, cards, lesson, plan, note) | `CircleShareTest`; Worker `share.test.js` | |
| "shared" posts need exactly one share file and at most one recording | Worker `share.test.js` | |
| Before the Worker is deployed, sharing says "coming soon" | `CircleShareTest` "older Worker" | Share once against the old Worker |
| Keep a devotional: it joins the archive, never replaces today's; a shared recording plays; shared voice settings are used when recording | Not unit-tested (Room and files) | Keep one, open it from the archive, play it, Undo |
| Save a meeting or note: a new note with "Shared by …"; Undo moves it to the Trash | Not unit-tested | Save, open, Undo |

Screenshots (light and dark, `app/build/outputs/roborazzi/`): `circles_premium_notify_settings_*`, `circles_premium_ring_*`,
`circles_premium_shared_cards_*` from `CirclesNotifyShareScreenshotTest`.

## Backend to deploy

Nothing here is live until both are deployed. Until then the app reads "coming soon" for sharing, and the settings
screen says the settings can't be loaded.

1. **Worker** (`server/circles-api`, `wrangler deploy`): new endpoints `getNotifyPrefs`, `setNotifyPrefs`,
   `setCircleNotify`; `notifyChat` takes `messageId`; pushes carry `cat` and `tag`; the "shared" post type, the `share`
   media kind (JSON, 2 MB), voice on shared posts, `share` chat messages. Tests: `node --test "test/unit/*.test.js"`
   (152 pass).
2. **Firestore rules** (`firebase deploy --only firestore:rules`): members may move their own `readChatAt`,
   `readFeedAt` and `feedSeen` forward; notification settings on the user doc stay Worker-only. Rules tests: 28 pass.

No new secrets, KV namespaces or buckets.

## Changed files (this round)

Server: `src/notify.js` (new), `src/deliver.js` (new), `src/fcm.js`, `src/handlers.js`, `src/logic.js`, `src/media.js`,
`src/digest.js`; tests `test/unit/notify.test.js` (new), `test/unit/share.test.js` (new), `test/unit/handlers.test.js`,
`test/rules/firestore.rules.test.js`; `firestore.rules`.

App core (`core/circles2`): `NotifyPrefs.kt`, `CircleUnread.kt`, `CircleShare.kt`, `CircleSharing.kt`,
`ShareBridge.kt` (all new); `CircleDeepLinks.kt`, `Circles2.kt`, `CirclesApi.kt`, `CirclesData.kt`,
`CirclesModels.kt`, `CirclesNotifier.kt`, `CirclesParsing.kt`, `CirclesRepository.kt`, `FirestoreCirclesData.kt`,
`PushRouting.kt`, `PushTokens.kt`. Devotional: `DevotionalRepository.kt`, `DevotionalVoice.kt`.

App screens (`feature/circles2`): `NotifySettings.kt`, `CirclesRing.kt`, `SharedViews.kt`, `ShareTray.kt` (all new);
`ChatTab.kt`, `ChatViewModel.kt`, `CircleDock.kt`, `CircleHomeDigest.kt`, `CircleHomeScreen.kt`, `CircleHomeTab.kt`,
`CircleHomeViewModel.kt`, `CircleRhythm.kt`, `CircleSettingsScreen.kt`, `CirclesListScreen.kt`,
`CirclesListViewModel.kt`, `FeedSheets.kt`, `FeedTab.kt`, `ShareArtifactToCircleSheet.kt` (now `ShareToCirclesSheet`).
Callers: `feature/devotional/DevotionalScreen.kt`, `feature/notes/editor/NoteEditorScreen.kt`.

Tests: `CircleUnreadTest` (18), `CircleShareTest` (15), `CirclesNotifyShareScreenshotTest` (3, new);
`CirclesParsingTest` (the youth template now means every type you can pick; "shared" is never picked).
Docs: `design/circles-notifications-audit.md`, this file.

## Redesign items not built this round

Message-arrival and reaction-arc motion, seats filling on events, the dock pill glide, and "Since this morning"
styling on the list. Practice cards, lessons, reading plans and verse cards can be received and kept, but the app has
no place to share them from yet: today you share devotionals (Devotional page or the ＋ tray), meetings and notes (note
menu or the ＋ tray).
