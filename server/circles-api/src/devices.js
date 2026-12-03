// Keeping people in their circles across reinstalls and new phones (docs/CIRCLES_ACCOUNT_RECOVERY.md).
//
// Each phone proves itself with two things it keeps outside the app's data:
//   - androidId: Settings.Secure.ANDROID_ID. Unique per phone, app signing key and user; survives uninstall and
//     reinstall; changes only on a factory reset.
//   - secret: 32 random bytes the app keeps in Google Play services Block Store. Survives reinstall on the same phone
//     and, with Google backup on, is restored to a new phone during setup.
// Neither is stored raw: the Worker keeps keyed hashes (DEVICE_PEPPER) in devices/{hash} -> { uid, linked, ... }.
//
// registerDevice runs after every sign-in. When this phone last belonged to another account that still has circles:
//   - a guest (not Google) account comes back as itself: the Worker returns a sign-in token for that account's uid,
//     so every membership, role and ownership is simply still there (nothing is copied or moved);
//   - a Google account is named (masked email) so the app can offer "Continue as …"; Google sign-in is its proof.
// A device record is never pointed at another account while it still protects circles, except by that account itself.
import { ApiError } from "./errors.js";
import { hmacHex } from "./crypto.js";
import { w } from "./firestore.js";
import { hit } from "./ratelimit.js";

export const DEVICE_RATE = { limit: 30, ttl: 3600 };
const MAX_PREVIOUS = 5;
const ANDROID_ID = /^[0-9a-fA-F]{8,64}$/;
const SECRET = /^[A-Za-z0-9_-]{32,128}$/;

/** True when the caller's token is a Google account (linked or signed in with Google). */
export function isGoogle(claims) {
  const f = claims?.firebase || {};
  return f.sign_in_provider === "google.com" || !!(f.identities && f.identities["google.com"]);
}

/** "christ@gmail.com" -> "c•••t@gmail.com". Enough to recognise, not enough to collect. */
export function maskEmail(email) {
  if (typeof email !== "string" || !email.includes("@")) return null;
  const [user, domain] = email.split("@");
  if (!user || !domain) return null;
  const shown = user.length <= 2 ? user[0] : `${user[0]}•••${user[user.length - 1]}`;
  return `${shown}${user.length <= 2 ? "•••" : ""}@${domain}`.slice(0, 80);
}

/**
 * What to do when this phone was last used by [prev] and is now signed in as the caller. Pure.
 * prev: { uid, linked, hasCircles } | null. caller: { uid, linked }.
 * -> "register" (point the phone at the caller), "restore" (sign back in as prev.uid), "google" (offer prev's Google
 *    account), or "keep" (leave the record with prev: it still protects a guest account's circles).
 */
export function deviceDecision(prev, caller) {
  if (!prev || prev.uid === caller.uid || !prev.hasCircles) return "register";
  if (!caller.linked) return prev.linked ? "google" : "restore";
  return prev.linked ? "register" : "keep";
}

export function readDeviceProof(body) {
  // 9774d56d682e549c is the id a batch of old phones and emulators share: never an identity.
  const aid = typeof body.androidId === "string" && ANDROID_ID.test(body.androidId) ? body.androidId.toLowerCase() : null;
  const androidId = aid === "9774d56d682e549c" ? null : aid;
  const secret = typeof body.secret === "string" && SECRET.test(body.secret) ? body.secret : null;
  if (!androidId && !secret) throw new ApiError(400, "bad_request", "A device id or device key is required.");
  return { androidId, secret };
}

export async function deviceKeys(env, { androidId, secret }) {
  // Set DEVICE_PEPPER once, before the first deploy, and never change it: the keys are derived from it.
  const pepper = env.DEVICE_PEPPER || "meetingmind-circles-devices-v1";
  return {
    a: androidId ? await hmacHex(pepper, `aid:${androidId}`) : null,
    s: secret ? await hmacHex(pepper, `sec:${secret}`) : null,
  };
}

async function hasCircles(db, uid) {
  const meta = await db.get(`userMeta/${uid}`);
  const ids = meta?.data.circleIds || [];
  if (!ids.length) return false;
  const members = await db.batchGet(ids.slice(0, 10).map((id) => `circles/${id}/members/${uid}`));
  return members.some(Boolean);
}

/**
 * POST /v1/registerDevice { androidId?, secret? }
 * -> { status: "registered" | "restore" | "google" | "kept", token?, emailHint? }
 */
export async function registerDevice(ctx) {
  const proof = readDeviceProof(ctx.body);
  await hit(ctx.kv, `rl:device:${ctx.uid}`, DEVICE_RATE);
  await hit(ctx.kv, `rl:device:ip:${ctx.ip}`, { limit: 120, ttl: 3600 });
  const keys = await deviceKeys(ctx.env, proof);
  const paths = [keys.a, keys.s].filter(Boolean).map((k) => `devices/${k}`);
  const docs = await ctx.db.batchGet(paths);
  const byPath = new Map(paths.map((p, i) => [p, docs[i]]));
  // This phone's own record first; the backed-up key finds the account on a new phone.
  const found = (keys.a && byPath.get(`devices/${keys.a}`)) || (keys.s && byPath.get(`devices/${keys.s}`)) || null;
  const callerLinked = isGoogle(ctx.claims);
  const prev = found ? { uid: found.data.uid, linked: !!found.data.linked, hasCircles: await hasCircles(ctx.db, found.data.uid) } : null;
  const decision = deviceDecision(prev, { uid: ctx.uid, linked: callerLinked });

  if (decision === "restore") {
    const token = await ctx.mintToken(prev.uid);
    log(ctx, "device_restore", { to: "guest" });
    return { status: "restore", token };
  }
  if (decision === "google") return { status: "google", emailHint: found.data.emailHint || null };
  if (decision === "keep") return { status: "kept" };

  const emailHint = callerLinked ? maskEmail(ctx.claims?.email) : null;
  const writes = [];
  for (const [kind, key] of [["android", keys.a], ["secret", keys.s]]) {
    if (!key) continue;
    const cur = byPath.get(`devices/${key}`)?.data;
    const previousUids = cur && cur.uid !== ctx.uid ? [cur.uid, ...(cur.previousUids || []).filter((u) => u !== ctx.uid)].slice(0, MAX_PREVIOUS) : (cur?.previousUids || []);
    writes.push(w.set(`devices/${key}`, {
      uid: ctx.uid, linked: callerLinked, emailHint, kind, previousUids,
      createdAt: cur?.createdAt || ctx.now, updatedAt: ctx.now,
    }));
  }
  writes.push(w.update(`userMeta/${ctx.uid}`, { lastSeenAt: ctx.now }, { mustExist: false }));
  await ctx.db.commit(writes);
  if (found && found.data.uid !== ctx.uid) log(ctx, "device_reassigned", { linked: callerLinked });
  return { status: "registered" };
}

function log(ctx, event, extra) {
  try { console.log(JSON.stringify({ event, requestId: ctx.requestId, ...extra })); } catch { /* ignore */ }
}
