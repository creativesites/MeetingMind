# Paywall timing: when an offer may appear

Current behaviour, as implemented. The design rationale and the test plan are on the design canvas,
`design/paywall/Timing.dc.html` ("Rules that stop it nagging"). Revenue tests are judged per install at day 35.

## Invited and uninvited

- **Invited** (the person asked for it): `PREMIUM_ACTION` (they tapped a Pro feature), `USAGE_EXHAUSTED`
  (the allowance ran out), `CHURCH`. Always allowed for free users. No cap, no cooldown.
- **Uninvited** (the app starts it): `FIRST_RESULT`, `ONBOARDING`, `WEEKLY_REVIEW`, `SECOND_LOOK`,
  `USAGE_NEAR_LIMIT`. Every rule below applies to these.
- `SETTINGS` (Plans opened from Settings or the menu) is always allowed, including for payers.

Defined in `app/src/main/java/com/craftflowtechnologies/meetingmind/core/billing/PaywallPolicy.kt`
(`PaywallTrigger.uninvited`, `PaywallPolicy.shouldShow`, `PaywallPolicy.uninvitedAllowed`).

## Rules for uninvited offers

| Rule | Value | Where |
|---|---|---|
| One uninvited offer a week | `COOLDOWN_MS` = 7 days, from the last uninvited offer | `PaywallPolicy.uninvitedAllowed` |
| At most three in the first 30 days | counted from the first uninvited offer ever shown | `PaywallPolicy.WINDOW_MS`, `MAX_UNINVITED_IN_WINDOW` |
| Never twice in one app session | in-memory flag | `PaywallSession`, `PaywallState.shownThisSession` |
| Nothing in the first 60 s after the app opened | except `ONBOARDING` | `PaywallPolicy.SESSION_QUIET_MS` |
| Three dismissals in a row pause for 30 days | count resets on pause, purchase or tapping buy | `PaywallPolicy.afterDismissal`, `UserPreferencesManager.recordPaywallDismissed`, `markPaywallEngaged` |
| `FIRST_RESULT`, `ONBOARDING`, `WEEKLY_REVIEW`: once ever | | `PaywallPolicy.ONCE_EVER` |
| `SECOND_LOOK`: at least 3 recordings, no offer seen for 14 days, not paused | recordings from the meetings table | `PaywallPolicy.SECOND_LOOK_MIN_RECORDINGS`, `SECOND_LOOK_QUIET_MS` |
| `USAGE_NEAR_LIMIT`: never a pop-up | the usage meter line does this job | `PaywallPolicy.uninvitedAllowed` |
| Paying people: no uninvited offer | any entitlement with `isPaid` | `PaywallPolicy.shouldShow` |

Closed-testing builds (`TieringMode.CLOSED_TESTING`) show only `SETTINGS`. A build with no billing
configured never shows an offer.

## Who calls what

- `PaywallGate` (`core/billing/PaywallGate.kt`) is the one entry point:
  - `mayShow(context, trigger)`: reads the saved history and the recording count, applies the policy.
  - `markShown(context, trigger)`: records the offer. Call it when an uninvited moment shows its offer.
  - `markDismissed(context)` and `markEngaged(context)`.
  - `onEntitlementsChanged(context, entitlements)`: a paid person starts clean.
- The paywall screen records only invited triggers (`PaywallViewModel.shown`), so an uninvited offer is
  counted once. Tapping buy calls `markEngaged`.
- History is stored in `UserPreferencesManager` (`core/datastore/UserPreferences.kt`): last offer time,
  once-ever set, uninvited times, dismissal count and pause end.

## Trial reminder

- With a running trial that the store will renew, the app sends ONE notification at
  `TrialInfo.remindAtMs` (two days before the end, `TrialTerms.REMIND_DAYS_BEFORE`).
  Files: `core/billing/Trial.kt` (`TrialStatus`), `core/billing/TrialReminder.kt`.
- Quiet hours (`WorkSettings.quietHoursOn`) move it to the end of quiet hours, if that is still before
  the trial ends. Otherwise it stays where it was.
- Scheduling is a unique WorkManager job, `meetmind-trial-reminder`. The sent trial end is stored, so
  the same trial never gets a second reminder. Entitlements are observed in
  `MeetingMindApp` (`observeEntitlements`).
- Tap opens the paywall at Settings (`DeepLink.Paywall`). The action "Manage or cancel" opens the Play
  subscriptions page. Channel: `meetmind_trial` (`core/notify/AppNotifications.kt`).

## Payment problem

`core/billing/BillingNotice.kt`: `BillingNotice.of(entitlements)` returns a `PAYMENT_PROBLEM` notice
in the `GRACE` state, otherwise null. The banner itself is shown by the screen work.

## Tests

- `PaywallPolicyTest`: every rule above.
- `TrialReminderTest`: timing, quiet hours, cancelled and paid trials.
- `BillingNoticeTest`.

## Where each moment lives

| Trigger | Where it appears | File |
| --- | --- | --- |
| `ONBOARDING` | The last onboarding screen, Free and Pro side by side | `feature/onboarding/OnboardingOfferStep.kt` |
| `FIRST_RESULT` | A card over the first real notes, after about 10 s of reading | `feature/paywall/PaywallMoments.kt` (`PostResultOfferHost`) |
| `PREMIUM_ACTION` | Tapping a Pro feature: the paywall opens on a preview of that feature (`PaywallFeature`) | call sites pass `Routes.paywallRoute(trigger, feature)` |
| `USAGE_EXHAUSTED` | A sheet with Pro, notes on this phone, or wait for the reset | `feature/paywall/UsageWarning.kt` |
| `WEEKLY_REVIEW` | One line under the first weekly review | `feature/paywall/WeeklyReviewOffer.kt` |
| `SECOND_LOOK` | The paywall, after 20 s on Home | `feature/paywall/PaywallMoments.kt` (`SecondLookHost`) |
| `CHURCH` | A faith circle gets its second leader; the sermon pack | `CircleHomeViewModel`, sermon-pack gate |
| `SETTINGS` | Plans in Settings, always | Settings |
