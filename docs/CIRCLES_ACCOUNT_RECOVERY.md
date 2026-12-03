# Circles: nobody loses their circles or their admin role

Founder request, 2026-12-03: reinstalling the app, or moving to a new phone, must never cost anyone their circles. Signing in must bring back the circles you had. The phone itself must be tied to the account. A circle must never be left without an admin.

This document covers three things: what went wrong, what is now built (app and Worker, branch `ccr-193c8c6b-bozoxb`), and **what has to be done on the backend** (section 4).

## 1. What went wrong

| # | Cause | Effect |
|---|---|---|
| 1 | Circles identity is the Firebase uid. Everyone starts as an **anonymous** Firebase user. | Uninstalling deletes the anonymous session. A reinstall creates a new uid, and the old memberships belong to an account nobody can sign in to again. |
| 2 | Even a Google-linked user signs in **anonymously first** after a reinstall. Getting back needs a manual "Sign in with Google", then the conflict dialog, then "Switch". | People who skipped this (or never saw it) created new circles under the new guest account. |
| 3 | A re-invite always joins as `member`. The lost uid stays in the circle as a ghost, still holding `owner` or `admin`. | The real admin comes back as a plain member. If the ghost was the only owner or admin, **nobody can run the circle**. |
| 4 | There was no admin succession. | Circles could stay without an active admin forever. |

## 2. What the fix does (what people see)

- **Same phone, guest account.** Open the reinstalled app and Circles is simply back: same circles, same owner and admin roles. Nothing to tap. The app signs back in as the *same* account (same uid), so nothing on the server has to move.
- **Same phone (or a restored new phone), Google account.** Circles shows "Welcome back. This phone used Circles as c•••r@gmail.com…" with **Continue with Google**. One tap signs back in to that account. Anything made on the phone in the meantime comes along.
- **Any phone, Google account.** Sign in with Google and the account's circles load (this already worked). Circles made before signing in now come along too (`adoptGuestCircles`).
- **A new phone, guest account, with Google backup on.** The device key is restored from the backup during phone setup, so the guest account comes back as well.
- **A circle whose owner and admins have been away 30 days.** The most senior active member becomes the owner: a moderator first, then whoever joined earliest. The old owner stays an **admin**, so if they come back they can still run the circle. The new owner gets a push.

## 3. How it works

### 3.1 The phone's identity

The app sends two values. The Worker stores neither raw; it keeps only keyed hashes (HMAC-SHA256 with `DEVICE_PEPPER`).

| Value | What it is | Survives |
|---|---|---|
| `androidId` | `Settings.Secure.ANDROID_ID` (16 hex). Android 8+ makes it unique per phone, per app signing key and per user. | Uninstall and reinstall. It changes on a factory reset, or if the app's signing key changes. |
| `secret` | 32 random bytes kept in Google Play services **Block Store** (`shouldBackupToCloud = true`). | Reinstall on the same phone (community-verified, not promised in Google's docs). Copied to a new phone by Google backup when it is on and the phone has a screen lock. |

App code: `core/circles2/DeviceProof.kt` (`AndroidDeviceProof`). The shared emulator ID `9774d56d682e549c` is ignored on both sides.

### 3.2 `POST /v1/registerDevice`

Called once per launch, before the Circles list loads (`CirclesRepository.checkDevice`). It is called again after every account change (link, switch, restore).

Body: `{ androidId?, secret? }`; at least one is required. The Worker reads `devices/{hmac(androidId)}`, falling back to `devices/{hmac(secret)}`, to find `prev`: the account this phone last belonged to, and whether that account still has circles.

| prev | caller | Answer | Effect |
|---|---|---|---|
| none, or same uid, or prev has **no** circles | anyone | `registered` | Device docs now point to the caller; the old uid is kept in `previousUids`. |
| guest with circles | guest (fresh install) | `restore` + `token` | The Worker mints a **Firebase custom token for prev's uid**. The app signs in with it (`signInWithCustomToken`) and is that account again. The device record is **not** changed. |
| Google with circles | guest | `google` + `emailHint` | No token: Google sign-in is the proof for Google accounts. The app shows "Welcome back… Continue with Google". |
| guest with circles | Google | `kept` | The record stays with the guest, so the guest account remains recoverable on this phone. This happens when someone else signs in on a shared phone. |
| Google with circles | another Google account | `registered` | A shared phone. The earlier account is still recoverable by its own Google sign-in. |

Rule: **a device record is never pointed at a different account while it still protects a guest account's circles**, except by that same account.

After a `restore`, the app carries anything the fresh guest made into the restored account (`adoptGuestCircles`). The Worker now accepts a restored guest, whose sign-in provider is `custom` with no Google identity, as a guest there too. The app then calls `registerDevice` again and gets `registered`.

Rate limits: 30 calls an hour per uid and 120 an hour per IP (KV).

### 3.3 Custom tokens

`mintCustomToken` in `src/google.js` signs the JWT locally with the service account already in `SERVICE_ACCOUNT_JSON`. The token has:
- `iss` and `sub` set to the service account email;
- `aud` set to the Identity Toolkit audience;
- `uid`;
- a one-hour expiry.

Firebase Auth accepts custom tokens without any console setting. There is no IAM call and no extra network request.

In the app, a user restored this way is not anonymous to Firebase: the provider is `custom`. Circles therefore decides "linked" by whether a **Google provider** is attached (`CirclesAuth.isAnonymous` means "not tied to Google"). That keeps the "Keep your circles on any phone" offer showing until the person really links Google.

### 3.4 Admin succession (`src/stewards.js`)

- `myCircles` (called whenever Circles opens) writes `userMeta/{uid}.lastSeenAt`, at most every 6 hours.
- For each of the caller's circles, at most once a day (`circles/{id}.stewardCheckedAt`), it runs `pickSteward`:
  - If any owner or admin has been seen within `STEWARD_IDLE_DAYS` (default 30, minimum 7), nothing happens.
  - Otherwise the best active non-admin is chosen: a moderator first, then the earliest `joinedAt`, then uid. That person gets `role: "owner"`, `circles/{id}.ownerUid` is set to them, and the previous owner becomes `admin`.
  - An audit doc is written to `circles/{id}/audit/steward-<ms>`, and the new owner gets a push.
- Missing `lastSeenAt` counts as "seen when watching started" (`circles/{id}.stewardWatchSince`, set on the first check). Deploying this therefore **cannot** promote anyone for the first 30 days.

## 4. Backend checklist (what you need to do)

The Worker code and its tests are in this branch (`server/circles-api`). `npm test` runs 131 tests, all passing. To ship:

1. **Set the device pepper. Do this once, before deploying, and never change it.** Changing it orphans every device record.
   ```
   cd server/circles-api
   openssl rand -base64 48 | npx wrangler secret put DEVICE_PEPPER
   ```
2. **Check the service account.** `SERVICE_ACCOUNT_JSON` must be a key for a service account **in the same Firebase project** as the app (it already is if Circles works today). Custom tokens need no extra IAM role, because the Worker signs them with the key itself.
3. **Optional: change the succession window.** `npx wrangler secret put STEWARD_IDLE_DAYS`, or a `[vars]` entry. The default is 30; values below 7 are ignored.
4. **Deploy:** `npx wrangler deploy`.
5. **Firestore:**
   - No rules change. `devices/*` and `circles/*/audit/*` are Worker-only through the existing catch-all `allow read, write: if false`.
   - No new composite indexes. The members query has no filter.
   - Optionally, add a TTL policy on `circles/*/audit` (for example 1 year).
6. **Smoke test** on a real phone (release-signed build, because ANDROID_ID depends on the signing key):
   1. Install, open Circles, and create a circle. In Firestore, check that `devices/<hash>` docs exist with your uid.
   2. Uninstall, reinstall, and open Circles. The circle should be back with you as owner, with no prompt.
   3. Link Google, uninstall, reinstall, and open Circles. "Welcome back… Continue with Google" should appear; tap it, and you should be back as owner.
7. **Update the Play Console Data safety form.**
   - Declare **Device or other IDs**: collected, not shared, used for *Account management* and *Fraud prevention, security and compliance*.
   - Note that the ID is hashed before storage.
   - The privacy policy needs the same line.

### 4.1 People who already lost circles (before this ships)

Device records only exist from the first time someone opens Circles on this version. Accounts already orphaned **cannot be found automatically**. Two ways to help them:

- **Succession** gives every stranded circle an active owner within 30 days. That new owner can promote the returning person.
- **Manual support merge** (until we build a tool). If a person can name their old circle and you can confirm they are the same person, an operator can move the old uid's membership to the new uid, using the same writes as `adoptGuestCircles`:
  - delete `circles/{id}/members/{old}`;
  - create `circles/{id}/members/{new}` with the old document's data;
  - update `ownerUid` if it pointed at the old uid;
  - fix `memberCount` if both uids were members;
  - move the circle id between the two `userMeta.circleIds` arrays.

  Tell me if you want this as an admin-only endpoint (`supportMergeAccounts`, protected by a separate secret) and I'll add it.

## 5. Data model added

```
devices/{hmac}          { uid, linked, emailHint, kind: "android"|"secret", previousUids[≤5], createdAt, updatedAt }
userMeta/{uid}          + lastSeenAt
circles/{id}            + stewardCheckedAt, stewardWatchSince
circles/{id}/audit/{id} { kind: "steward_promoted", uid, previousOwner, at }
```

## 6. Security notes and trade-offs

- **ANDROID_ID alone restores a guest account on the same phone.** This is what makes the same-phone case work even when Block Store is empty.
  - The ID is 64-bit and random. Other apps cannot read our value, because it is scoped to our signing key.
  - Getting it means running code as our app, or having root on the phone. Someone with that access already has the account's session.
  - It can never hand out a Google account: those always need Google sign-in.
- **Masked emails only.** `emailHint` is like `c•••r@gmail.com`, enough to recognise the account but not to collect it.
- **Abuse.** A forged request needs a valid Firebase ID token plus the hash input, and both are rate-limited. Possible hardening later:
  - require a Play Integrity verdict on `registerDevice`;
  - move to the newer Credential Manager *Restore Credentials* API once it is out of beta on our minSdk.

## 7. Deliberately not done

- **Restoring a role when someone left a circle on purpose.** Leaving gives the role up. The role problem the founder hit comes from a *lost account*, which is now fixed by coming back as the same uid.
- **Blocking new circles while a welcome-back is pending.** It isn't needed: anything made in the meantime is carried into the account when the person continues with Google.
