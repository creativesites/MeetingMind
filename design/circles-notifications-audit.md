# Circles notifications and unread activity: audit and model

Date: 10 Dec 2026. Scope: `core/circles2`, `feature/circles2`, `server/circles-api`, `firestore.rules`.

## 1. What exists today

| Piece | Where | How it works |
|---|---|---|
| Push tokens | `PushTokens.kt`, Worker `registerToken` / `unregisterToken` | Tokens live on `users/{uid}.fcmTokens` (max per user in `LIMITS`). Registered once the person uses Circles, removed on sign-out (`deactivate`) and account change. Dead tokens are pruned on send (`fcm.js`). |
| Sending | `fcm.js` `pushToUsers`, `handlers.js` `notifyMembers` / `notifyAdmins` | FCM HTTP v1 `notification` messages on channel `circles_posts`, priority HIGH. Recipients are members with `muted == false`. Text never carries post bodies. |
| What sends | `handlers.js` | Post published, prayer pending (admins), approved/rejected (author), answered (people who prayed), comment (whole circle, throttled 20 s per post), chat (`notifyChat`, called by the sender's phone, throttled 25 s per circle), poll, chain, celebration, daily prayer digest (cron). |
| Preferences | `members/{uid}.muted` via `setMute` | One switch per circle. Nothing global, no categories, no quiet hours. The Android permission is the only global control. |
| Android | `CirclesNotifier.kt`, `CirclesMessagingService.kt` | Channels `circles` (default) and `circles_posts` (high). Foreground pushes are drawn by the app and suppressed when that circle and tab are open. Background pushes are drawn by the system. Group key per circle. |
| Taps | `PushRouting.kt`, `CircleDeepLinks.kt` | `meetingmind://c/open?circle=&post=&tab=chat`, or launch-intent extras. Opens Feed (with the post's thread) or Chat. |
| Chat read state | `ChatViewModel.markRead`, `LocalCircleStore.read_*`, `members/{uid}.lastReadAt` | Opening the Chat tab marks every loaded message read, whether or not it was on screen. The local cursor is the newest message time; the server field is "now" and is used only for "Seen by" receipts. |
| Feed read state | `LocalCircleStore.feed_visit_*` | One local "last visit" time per device, set when the feed is left. |
| Circles list | `CirclesListViewModel` | No unread information at all. |

## 2. Gaps

1. **No unread on the Circles list.** You must open each circle to learn it has news.
2. **Chat is marked read on open**, not when messages are actually on screen. A long backlog is cleared by a glance.
3. **Read state is per device.** Feed uses a local time only; chat's real cursor is local. A second phone, a reinstall or clearing data shows everything as new or nothing as new.
4. **Preferences are one switch.** No global off, no categories, no mention or reply override, no quiet hours, no preview privacy.
5. **Over-notification.** Every comment notifies the whole circle. An @mention tells everyone "someone was mentioned"; the mentioned person gets nothing special.
6. **Under-notification.** The chat throttle is per circle, not per person: one burst silences everyone for 25 s, mentions aside.
7. **No replacing of bursts.** Each push is a new notification; nothing collapses a burst into "5 new messages".
8. **One high-importance channel for everything**, so Android's own per-channel controls can't separate chat from posts.
9. **Stale prefs on leave.** Membership removal stops pushes (recipients come from `members`), but nothing tidies prefs.

## 3. Model

### Preferences (server-enforced, synced)

Stored on `users/{uid}.notify`, which the owner can read (live sync across phones) and only the Worker can write (`setNotifyPrefs`, validated). Per-circle entries live on the same document, so other members never see who muted what, and one read per recipient (already done for tokens) answers eligibility.

```
notify: {
  v: 1,
  enabled: true,                       // all Circles pushes
  cats: { messages, mentions, replies, posts, comments, prayer, important },   // booleans
  breakThrough: true,                  // mentions, replies and important get through a muted circle
  quiet: { on: false, start: "22:00", end: "07:00", tz: "Africa/Lusaka" },
  preview: "names" | "hidden",          // hidden: "New activity in Grace cell group", no names
  circles: { "<circleId>": { mode: "all" | "custom" | "muted", cats: { … } } }
}
```

Categories match pushes that really exist:

| Category | Pushes |
|---|---|
| messages | chat text, cards, media, polls, prayer chains, celebrations |
| mentions | someone @mentioned you in chat |
| replies | someone replied to your chat message, or commented on your post or a thread you commented in |
| posts | a new post in Updates |
| comments | other comments on posts (off by default: replies covers your own threads) |
| prayer | someone prayed for your request (digest), a prayer you prayed for was answered |
| important | announcements, your post approved or not, requests waiting for you as an admin |

Eligibility is one pure function in the Worker, `logic.js` `pushDecision(prefs, circleId, category, nowMs)`, run before every send. Global off wins; quiet hours hold everything (the in-app badges still count); a muted circle lets through only mentions, replies and important when `breakThrough` is on; custom circles use their own categories. Legacy `members.muted == true` counts as `mode: muted` until the person sets prefs.

### Read cursors (server, synced)

On `members/{uid}` (client-writable, own doc only, by rules):

- `readChatAt`: the createdAt of the newest message that has been on screen. Chat is linear, so a cursor is exact. Unread = messages after it, not mine, not deleted.
- `readFeedAt` + `feedSeen` (≤ 60 ids): posts newer than the cursor that have been on screen. When every post up to a time is seen, the cursor moves and the list is pruned. Unread = posts after the cursor, not mine, not in `feedSeen`. Reading some posts leaves the rest unread.
- Comments are post-level: a post you take part in shows "New replies" from its comment count; they are not counted on the list (decision recorded here; push covers them).

The app keeps a local copy as a floor (offline, instant), and the server value wins when newer. Cursors only ever move forward.

### Delivery

- Per recipient burst grouping: the first chat message in a circle notifies at once; more within 30 s are counted (KV) and the next notification replaces the same one (`android.notification.tag = chat_<circleId>`) with "N new messages". Mentions and replies always send, with their own tag.
- Channels: `circles_chat` (messages), `circles_mentions` (mentions and replies, high), `circles_posts` (posts and comments, kept), `circles` (prayer, kept), `circles_important` (high). The settings screen reads each channel's state and links to Android's page for a channel the person turned off: an app setting can't turn a blocked channel back on.
- Tapping opens the circle and tab; chat taps land on the first unread message; a removed post shows "That post was removed".
- Reading a circle's chat clears its chat notification on this phone.
