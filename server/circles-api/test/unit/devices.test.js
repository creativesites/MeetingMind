// Nobody loses their circles to a reinstall or a new phone, and no circle is left without someone to run it.
// The founder: "a user [must never] lose all the access to all their circles … we will have circles where there is no
// more admin". See docs/CIRCLES_ACCOUNT_RECOVERY.md.
import test from "node:test";
import assert from "node:assert/strict";
import { HANDLERS } from "../../src/handlers.js";
import { deviceDecision, maskEmail, isGoogle } from "../../src/devices.js";
import { pickSteward } from "../../src/stewards.js";
import { FakeDb, FakeKv, FakeFcm, makeCtx } from "./fakes.js";

const GUEST = { firebase: { sign_in_provider: "anonymous" } };
const RESTORED = { firebase: { sign_in_provider: "custom" } };
const google = (email) => ({ email, firebase: { sign_in_provider: "google.com", identities: { "google.com": ["1"] } } });
const PHONE = { androidId: "3f2a9c1b7d4e6a80", secret: "k".repeat(43) };

function world(now = new Date("2026-10-09T14:03:22Z")) {
  const db = new FakeDb(), kv = new FakeKv(), fcm = new FakeFcm();
  const minted = [];
  const call = async (uid, name, body, claims = GUEST, at = now) => {
    const { ctx, flush } = makeCtx(db, kv, fcm, uid, body, { claims, now: at, mintToken: async (u) => { minted.push(u); return `token-for:${u}`; } });
    const r = await HANDLERS[name](ctx); await flush(); return r;
  };
  return { db, kv, call, minted };
}
const make = (W, uid, name, claims) => W.call(uid, "createCircle", { name, template: "small_group", displayName: "Ann", requestId: crypto.randomUUID() }, claims).then((r) => r.circleId);

test("reinstall as a guest: the phone comes back as the same account, circles and owner role intact", async () => {
  const W = world();
  const id = await make(W, "guest-old", "Tuesday group");
  assert.equal((await W.call("guest-old", "registerDevice", PHONE)).status, "registered");

  // Uninstall, reinstall: a brand-new guest account on the same phone.
  const r = await W.call("guest-new", "registerDevice", PHONE);
  assert.equal(r.status, "restore");
  assert.equal(r.token, "token-for:guest-old");
  // Nothing moved: the old account still owns its circle, so signing back in as it is all it takes.
  assert.equal(W.db.dump(`circles/${id}`).ownerUid, "guest-old");
  assert.equal(W.db.dump(`circles/${id}/members/guest-old`).role, "owner");

  // Signed back in (custom token): the phone registers as that account again.
  assert.equal((await W.call("guest-old", "registerDevice", PHONE, RESTORED)).status, "registered");
});

test("the device id alone (no Block Store) still brings a guest back on the same phone", async () => {
  const W = world();
  await make(W, "guest-old", "Choir");
  await W.call("guest-old", "registerDevice", PHONE);
  const r = await W.call("guest-new", "registerDevice", { androidId: PHONE.androidId });
  assert.equal(r.status, "restore");
  assert.equal(r.token, "token-for:guest-old");
});

test("a new phone with the backed-up device key finds the guest account too", async () => {
  const W = world();
  await make(W, "guest-old", "Choir");
  await W.call("guest-old", "registerDevice", PHONE);
  const r = await W.call("guest-new", "registerDevice", { androidId: "aaaabbbbccccdddd", secret: PHONE.secret });
  assert.equal(r.status, "restore");
});

test("a Google account is never handed out by device: the phone offers Continue as, with a masked email", async () => {
  const W = world();
  await make(W, "g-ann", "Leaders", google("christmentor@gmail.com"));
  await W.call("g-ann", "registerDevice", PHONE, google("christmentor@gmail.com"));
  const r = await W.call("guest-new", "registerDevice", PHONE);
  assert.equal(r.status, "google");
  assert.equal(r.emailHint, "c•••r@gmail.com");
  assert.equal(r.token, undefined);
  assert.deepEqual(W.minted, []);
});

test("a fresh guest never takes over a phone record that still protects circles", async () => {
  const W = world();
  await make(W, "guest-old", "Choir");
  await W.call("guest-old", "registerDevice", PHONE);
  await W.call("guest-new", "registerDevice", PHONE); // offered restore, not registered
  await W.call("guest-newer", "registerDevice", PHONE);
  assert.equal(W.minted.at(-1), "guest-old");
});

test("an account with no circles left lets the phone move on, and remembers who had it", async () => {
  const W = world();
  await W.call("guest-old", "registerDevice", PHONE);
  assert.equal((await W.call("guest-new", "registerDevice", PHONE)).status, "registered");
  const docs = [...W.db.docs].filter(([p]) => p.startsWith("devices/")).map(([, d]) => d);
  assert.equal(docs.length, 2);
  for (const d of docs) { assert.equal(d.uid, "guest-new"); assert.deepEqual(d.previousUids, ["guest-old"]); }
  // Raw ids are never stored.
  assert.ok(!JSON.stringify([...W.db.docs]).includes(PHONE.androidId));
  assert.ok(!JSON.stringify([...W.db.docs]).includes(PHONE.secret));
});

test("signing in with Google on a phone whose guest still has circles leaves the guest recoverable", async () => {
  const W = world();
  await make(W, "guest-old", "Choir");
  await W.call("guest-old", "registerDevice", PHONE);
  assert.equal((await W.call("g-bo", "registerDevice", PHONE, google("bo@x.org"))).status, "kept");
  assert.equal((await W.call("guest-new", "registerDevice", PHONE)).token, "token-for:guest-old");
});

test("a restored guest can still carry a guest's circles into Google later (adoptGuestCircles accepts it)", async () => {
  const W = world();
  const id = await make(W, "guest-old", "Choir");
  const { ctx } = makeCtx(W.db, W.kv, new FakeFcm(), "g-ann", { guestToken: "t" }, {
    verifyToken: async () => ({ uid: "guest-old", claims: RESTORED }),
  });
  const r = await HANDLERS.adoptGuestCircles(ctx);
  assert.deepEqual(r.moved, [id]);
  assert.equal(W.db.dump(`circles/${id}/members/g-ann`).role, "owner");
});

test("bad proofs are refused", async () => {
  const W = world();
  await assert.rejects(W.call("u", "registerDevice", {}), (e) => e.status === 400);
  await assert.rejects(W.call("u", "registerDevice", { androidId: "not hex!" }), (e) => e.status === 400);
  await assert.rejects(W.call("u", "registerDevice", { secret: "short" }), (e) => e.status === 400);
});

test("decision table", () => {
  const g = (uid, linked, hasCircles = true) => ({ uid, linked, hasCircles });
  assert.equal(deviceDecision(null, { uid: "a", linked: false }), "register");
  assert.equal(deviceDecision(g("a", false), { uid: "a", linked: false }), "register");
  assert.equal(deviceDecision(g("a", false, false), { uid: "b", linked: false }), "register");
  assert.equal(deviceDecision(g("a", false), { uid: "b", linked: false }), "restore");
  assert.equal(deviceDecision(g("a", true), { uid: "b", linked: false }), "google");
  assert.equal(deviceDecision(g("a", false), { uid: "b", linked: true }), "keep");
  assert.equal(deviceDecision(g("a", true), { uid: "b", linked: true }), "register");
  assert.equal(maskEmail("ab@x.com"), "a•••@x.com");
  assert.equal(maskEmail(null), null);
  assert.ok(isGoogle(google("a@b.c")));
  assert.ok(!isGoogle(RESTORED));
});

// ---------- admin succession ----------
const DAY = 86_400_000;
const NOW = Date.parse("2026-12-01T00:00:00Z");

test("pickSteward: an active admin means nothing changes", () => {
  const members = [{ uid: "o", role: "owner", joinedAt: 1 }, { uid: "m", role: "member", joinedAt: 2 }];
  assert.equal(pickSteward({ members, seen: new Map([["o", NOW - 2 * DAY], ["m", NOW]]), nowMs: NOW, since: NOW - 90 * DAY }), null);
});

test("pickSteward: admins away a month: a moderator first, then the earliest member", () => {
  const members = [
    { uid: "o", role: "owner", joinedAt: 1 }, { uid: "a", role: "admin", joinedAt: 2 },
    { uid: "m1", role: "member", joinedAt: 3 }, { uid: "mod", role: "moderator", joinedAt: 9 }, { uid: "m0", role: "member", joinedAt: 0 },
  ];
  const seen = new Map([["o", NOW - 40 * DAY], ["a", NOW - 31 * DAY], ["m1", NOW], ["mod", NOW], ["m0", NOW]]);
  assert.equal(pickSteward({ members, seen, nowMs: NOW, since: NOW - 90 * DAY }), "mod");
  seen.set("mod", NOW - 60 * DAY);
  assert.equal(pickSteward({ members, seen, nowMs: NOW, since: NOW - 90 * DAY }), "m0");
});

test("pickSteward: never promotes just because tracking started (unknown counts as seen when watching began)", () => {
  const members = [{ uid: "o", role: "owner", joinedAt: 1 }, { uid: "m", role: "member", joinedAt: 2 }];
  assert.equal(pickSteward({ members, seen: new Map([["m", NOW]]), nowMs: NOW, since: NOW - DAY }), null);
  assert.equal(pickSteward({ members, seen: new Map([["m", NOW]]), nowMs: NOW, since: NOW - 31 * DAY }), "m");
});

test("a circle whose owner vanished gets a new owner when a member opens Circles; the old owner stays an admin", async () => {
  const start = new Date(NOW - 45 * DAY);
  const W = world(start);
  const id = await make(W, "ghost", "Youth");
  const { code } = await W.call("ghost", "createInvite", { circleId: id }, GUEST, start);
  await W.call("bea", "join", { code, displayName: "Bea" }, GUEST, start);
  await W.call("cal", "join", { code, displayName: "Cal" }, GUEST, new Date(NOW - 44 * DAY));
  await W.call("ghost", "myCircles", {}, GUEST, start); // starts watching; owner seen
  await W.call("bea", "myCircles", {}, GUEST, new Date(NOW - 20 * DAY)); // owner away 25 days: not yet
  assert.equal(W.db.dump(`circles/${id}`).ownerUid, "ghost");

  await W.call("cal", "myCircles", {}, GUEST, new Date(NOW));
  const circle = W.db.dump(`circles/${id}`);
  assert.equal(circle.ownerUid, "bea"); // earliest active member
  assert.equal(W.db.dump(`circles/${id}/members/bea`).role, "owner");
  assert.equal(W.db.dump(`circles/${id}/members/ghost`).role, "admin");
  assert.ok([...W.db.docs.keys()].some((p) => p.startsWith(`circles/${id}/audit/`)));

  // Checked once a day at most.
  await W.call("cal", "myCircles", {}, GUEST, new Date(NOW + 1000));
  assert.equal(W.db.dump(`circles/${id}`).ownerUid, "bea");
});

test("the custom token is a service-account JWT Firebase accepts for that uid", async () => {
  const { mintCustomToken } = await import("../../src/google.js");
  const kp = await crypto.subtle.generateKey({ name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" }, true, ["sign", "verify"]);
  const der = Buffer.from(await crypto.subtle.exportKey("pkcs8", kp.privateKey)).toString("base64");
  const pem = `-----BEGIN PRIVATE KEY-----\n${der}\n-----END PRIVATE KEY-----\n`;
  const env = { SERVICE_ACCOUNT_JSON: JSON.stringify({ client_email: "w@p.iam.gserviceaccount.com", private_key: pem, private_key_id: "k1" }) };
  const t = await mintCustomToken(env, "guest-old", 1_000);
  const [h, c, s] = t.split(".");
  const claims = JSON.parse(Buffer.from(c, "base64url").toString());
  assert.equal(JSON.parse(Buffer.from(h, "base64url").toString()).alg, "RS256");
  assert.equal(claims.uid, "guest-old");
  assert.equal(claims.iss, "w@p.iam.gserviceaccount.com");
  assert.equal(claims.sub, claims.iss);
  assert.equal(claims.aud, "https://identitytoolkit.googleapis.com/google.identity.identitytoolkit.v1.IdentityToolkit");
  assert.equal(claims.exp - claims.iat, 3600);
  const ok = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", kp.publicKey, Buffer.from(s, "base64url"), new TextEncoder().encode(`${h}.${c}`));
  assert.ok(ok);
});
