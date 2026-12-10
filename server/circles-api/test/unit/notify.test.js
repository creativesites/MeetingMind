import test from "node:test";
import assert from "node:assert/strict";
import { HANDLERS } from "../../src/handlers.js";
import { normalizePrefs, applyGlobalPatch, applyCirclePatch, pushDecision, inQuiet, burst, hiddenBody, CATS } from "../../src/notify.js";
import { FakeDb, FakeKv, FakeFcm, makeCtx } from "./fakes.js";

const T0 = new Date("2026-10-09T14:03:22Z");
function world() {
  const db = new FakeDb(), kv = new FakeKv(), fcm = new FakeFcm();
  const call = async (uid, name, body, now = T0) => {
    const { ctx, flush } = makeCtx(db, kv, fcm, uid, body, { now });
    const r = await HANDLERS[name](ctx); await flush(); return r;
  };
  const err = async (uid, name, body) => call(uid, name, body).then(() => assert.fail("expected error"), (e) => e);
  return { db, kv, fcm, call, err };
}
async function circle(W, name = "Cell") {
  const { circleId } = await W.call("owner", "createCircle", { name, template: "small_group", settings: { prayerApproval: false }, displayName: "Olive", requestId: crypto.randomUUID() });
  return circleId;
}
async function joinAs(W, uid, circleId) {
  const { code } = await W.call("owner", "createInvite", { circleId });
  W.kv.m.clear();
  return W.call(uid, "join", { code, displayName: uid });
}
const tok = (uid) => `tok-${uid}-aaaaaaaaaaaaaaaaaaaa`;
function tokens(W, ...uids) { for (const u of uids) W.db.seed(`users/${u}`, { ...(W.db.dump(`users/${u}`) || {}), fcmTokens: [tok(u)] }); }
const sentTo = (W) => W.fcm.sent.map((s) => s.token.split("-")[1]).sort();
const later = (ms) => new Date(T0.getTime() + ms);

// ---------- pure ----------
test("prefs: defaults fill in, unknown keys drop, bad values fall back", () => {
  const p = normalizePrefs({ enabled: "yes", cats: { messages: false, nonsense: true }, quiet: { on: true, start: "25:00", tz: "Mars/Base" }, circles: { "bad id!": { mode: "muted" }, ok: { mode: "weird" } } });
  assert.equal(p.enabled, true);
  assert.equal(p.cats.messages, false);
  assert.equal("nonsense" in p.cats, false);
  assert.equal(p.quiet.start, "22:00");
  assert.equal(p.quiet.tz, "UTC");
  assert.deepEqual(Object.keys(p.circles), ["ok"]);
  assert.equal(p.circles.ok.mode, "all");
  assert.equal(p.cats.comments, false, "other people's comments are off by default");
});

test("prefs: patches validate", () => {
  assert.throws(() => applyGlobalPatch({}, { cats: { messages: "no" } }), /category/);
  assert.throws(() => applyGlobalPatch({}, { quiet: { start: "7am" } }), /HH:MM/);
  assert.throws(() => applyGlobalPatch({}, { quiet: { tz: "Nowhere/Land" } }), /time zone/);
  assert.throws(() => applyCirclePatch({}, "c1", { mode: "loud" }), /mode/);
  const p = applyGlobalPatch({}, { enabled: false, quiet: { on: true, tz: "Africa/Lusaka" }, preview: "hidden" });
  assert.equal(p.enabled, false); assert.equal(p.quiet.tz, "Africa/Lusaka"); assert.equal(p.preview, "hidden");
  const c = applyCirclePatch(p, "c1", { mode: "custom", cats: { messages: false } });
  assert.equal(c.circles.c1.cats.messages, false);
  assert.equal(c.circles.c1.cats.mentions, true);
  assert.equal("c1" in applyCirclePatch(c, "c1", { mode: "all" }).circles, false, "all is the default, so no entry is kept");
});

test("decision: global off, muted circle, break-through, custom, legacy mute", () => {
  const now = T0.getTime();
  assert.equal(pushDecision({ enabled: false }, "c", "mentions", now).reason, "all_off");
  const muted = { circles: { c: { mode: "muted" } } };
  assert.equal(pushDecision(muted, "c", "messages", now).send, false);
  assert.equal(pushDecision(muted, "c", "mentions", now).send, true);
  assert.equal(pushDecision({ ...muted, breakThrough: false }, "c", "mentions", now).send, false);
  assert.equal(pushDecision(muted, "other", "messages", now).send, true, "muting one circle leaves the others alone");
  const custom = { circles: { c: { mode: "custom", cats: { messages: false, mentions: true } } } };
  assert.equal(pushDecision(custom, "c", "messages", now).send, false);
  assert.equal(pushDecision(custom, "c", "mentions", now).send, true);
  assert.equal(pushDecision({}, "c", "messages", now, true).reason, "circle_muted");
  assert.equal(pushDecision({ circles: { c: { mode: "all" } } }, "c", "messages", now, true).send, true, "a person's own setting beats the old switch");
  assert.equal(pushDecision({}, "c", "comments", now).send, false);
  for (const c of CATS) assert.equal(typeof hiddenBody(c), "string");
});

test("quiet hours: same-day and overnight windows in the person's time zone", () => {
  // 14:03 UTC is 16:03 in Lusaka (UTC+2).
  assert.equal(inQuiet({ on: true, start: "16:00", end: "17:00", tz: "Africa/Lusaka" }, T0.getTime()), true);
  assert.equal(inQuiet({ on: true, start: "16:00", end: "17:00", tz: "UTC" }, T0.getTime()), false);
  assert.equal(inQuiet({ on: true, start: "22:00", end: "07:00", tz: "UTC" }, Date.parse("2026-10-09T23:30:00Z")), true);
  assert.equal(inQuiet({ on: true, start: "22:00", end: "07:00", tz: "UTC" }, Date.parse("2026-10-09T06:59:00Z")), true);
  assert.equal(inQuiet({ on: true, start: "22:00", end: "07:00", tz: "UTC" }, Date.parse("2026-10-09T07:00:00Z")), false);
  assert.equal(inQuiet({ on: false, start: "00:00", end: "23:59", tz: "UTC" }, T0.getTime()), false);
});

test("burst: first goes, the rest wait, the next after the window carries the count", () => {
  let r = burst({}, ["a|chat", "b|chat"], 0);
  assert.deepEqual([...r.send], [["a|chat", 0], ["b|chat", 0]]);
  r = burst(r.state, ["a|chat"], 5_000); assert.equal(r.send.size, 0);
  r = burst(r.state, ["a|chat"], 9_000); assert.equal(r.send.size, 0);
  r = burst(r.state, ["a|chat"], 31_000); assert.equal(r.send.get("a|chat"), 2);
  r = burst(r.state, ["a|chat"], 4_000_000); assert.equal(r.send.get("a|chat"), 0, "an old entry is forgotten");
});

// ---------- end to end through the handlers ----------
test("scenario: a muted circle sends nothing for messages, its unread still exists, mentions get through", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id); await joinAs(W, "bob", id);
  tokens(W, "ann", "bob", "owner");
  await W.call("bob", "setCircleNotify", { circleId: id, mode: "muted" });
  assert.equal(W.db.dump(`circles/${id}/members/bob`).muted, true, "the old switch follows");
  W.db.seed(`circles/${id}/messages/m1`, { authorUid: "ann", kind: "text", text: "hi", deleted: false });
  W.fcm.sent.length = 0;
  await W.call("ann", "notifyChat", { circleId: id, messageId: "m1" });
  assert.deepEqual(sentTo(W), ["owner"]);
  // The message is still there for bob's unread count: nothing about muting touches messages.
  assert.ok(W.db.dump(`circles/${id}/messages/m1`));
  W.db.seed(`circles/${id}/messages/m2`, { authorUid: "ann", kind: "text", text: "@bob", mentions: ["bob"], deleted: false });
  W.fcm.sent.length = 0;
  await W.call("ann", "notifyChat", { circleId: id, messageId: "m2" }, later(1000));
  const toBob = W.fcm.sent.filter((s) => s.token === tok("bob"));
  assert.equal(toBob.length, 1);
  assert.equal(toBob[0].msg.body, "ann mentioned you");
  assert.equal(toBob[0].msg.lane, "circles_mentions");
  assert.equal(toBob[0].msg.data.messageId, "m2");
});

test("scenario: all Circles pushes off sends nothing, in any circle", async () => {
  const W = world();
  const a = await circle(W, "A"); const b = await circle(W, "B");
  await joinAs(W, "ann", a); await joinAs(W, "ann", b);
  tokens(W, "ann", "owner");
  await W.call("ann", "setNotifyPrefs", { prefs: { enabled: false } });
  W.fcm.sent.length = 0;
  await W.call("owner", "createPost", { circleId: a, type: "testimony", body: "x", anonymous: false });
  await W.call("owner", "createPost", { circleId: b, type: "testimony", body: "y", anonymous: false });
  assert.equal(W.fcm.sent.filter((s) => s.token === tok("ann")).length, 0);
  const prefs = (await W.call("ann", "getNotifyPrefs", {})).prefs;
  assert.equal(prefs.enabled, false, "kept on the server, so it survives a restart and reaches other phones");
});

test("scenario: messages off but mentions on in one circle", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id); await joinAs(W, "bob", id);
  tokens(W, "bob");
  await W.call("bob", "setCircleNotify", { circleId: id, mode: "custom", cats: { messages: false, mentions: true } });
  W.db.seed(`circles/${id}/messages/m1`, { authorUid: "ann", kind: "text", text: "hello", deleted: false });
  W.db.seed(`circles/${id}/messages/m2`, { authorUid: "ann", kind: "text", text: "@bob", mentions: ["bob"], deleted: false });
  W.fcm.sent.length = 0;
  await W.call("ann", "notifyChat", { circleId: id, messageId: "m1" });
  assert.equal(W.fcm.sent.length, 0);
  await W.call("ann", "notifyChat", { circleId: id, messageId: "m2" }, later(60_000));
  assert.equal(W.fcm.sent.length, 1);
  assert.equal(W.fcm.sent[0].msg.data.cat, "mentions");
});

test("scenario: a burst of messages is one push, then a count", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id);
  tokens(W, "owner");
  for (let i = 0; i < 5; i++) W.db.seed(`circles/${id}/messages/m${i}`, { authorUid: "ann", kind: "text", text: "x", deleted: false });
  W.fcm.sent.length = 0;
  for (let i = 0; i < 4; i++) await W.call("ann", "notifyChat", { circleId: id, messageId: `m${i}` }, later(i * 2000));
  assert.equal(W.fcm.sent.length, 1);
  await W.call("ann", "notifyChat", { circleId: id, messageId: "m4" }, later(40_000));
  assert.equal(W.fcm.sent.length, 2);
  assert.equal(W.fcm.sent[1].msg.body, "4 new messages");
  assert.equal(W.fcm.sent[0].msg.tag, W.fcm.sent[1].msg.tag, "the count replaces the first on the phone");
});

test("scenario: a reply reaches the person replied to; a spoofed message id does nothing special", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id); await joinAs(W, "bob", id);
  tokens(W, "ann", "bob");
  await W.call("bob", "setCircleNotify", { circleId: id, mode: "custom", cats: { messages: false } });
  W.db.seed(`circles/${id}/messages/q`, { authorUid: "bob", kind: "text", text: "question", deleted: false });
  W.db.seed(`circles/${id}/messages/r`, { authorUid: "ann", kind: "reply", text: "answer", replyTo: "q", deleted: false });
  W.fcm.sent.length = 0;
  await W.call("ann", "notifyChat", { circleId: id, messageId: "r" });
  assert.equal(W.fcm.sent.find((s) => s.token === tok("bob"))?.msg.body, "ann replied to you");
  W.fcm.sent.length = 0;
  await W.call("owner", "notifyChat", { circleId: id, messageId: "r" }, later(60_000));
  assert.equal(W.fcm.sent.filter((s) => s.token === tok("bob")).length, 0, "only the author of a message can claim its mentions and replies");
});

test("scenario: comments reach the post's author and thread, not the whole circle", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id); await joinAs(W, "bob", id); await joinAs(W, "cy", id);
  tokens(W, "ann", "bob", "cy", "owner");
  const { postId } = await W.call("ann", "createPost", { circleId: id, type: "testimony", body: "x", anonymous: false });
  W.db.seed(`circles/${id}/posts/${postId}/comments/c1`, { authorUid: "cy", body: "Amen" });
  W.fcm.sent.length = 0;
  await W.call("cy", "syncCounts", { circleId: id, postId });
  assert.deepEqual(sentTo(W), ["ann"]);
  assert.equal(W.fcm.sent[0].msg.body, "cy commented on your post");
  W.db.seed(`circles/${id}/posts/${postId}/comments/c2`, { authorUid: "bob", body: "Yes" });
  W.fcm.sent.length = 0;
  await W.call("bob", "syncCounts", { circleId: id, postId }, later(60_000));
  assert.deepEqual(sentTo(W), ["ann", "cy"]);
});

test("scenario: leaving a circle stops its pushes and tidies its settings", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id);
  tokens(W, "ann");
  await W.call("ann", "setCircleNotify", { circleId: id, mode: "custom", cats: { posts: true } });
  assert.ok(W.db.dump("users/ann").notify.circles[id]);
  await W.call("ann", "leave", { circleId: id });
  assert.equal(W.db.dump("users/ann").notify.circles[id], undefined);
  W.fcm.sent.length = 0;
  await W.call("owner", "createPost", { circleId: id, type: "testimony", body: "x", anonymous: false });
  assert.equal(W.fcm.sent.length, 0);
  assert.equal((await W.err("ann", "setCircleNotify", { circleId: id, mode: "all" })).code, "not_a_member");
});

test("scenario: hidden previews carry no names; quiet hours hold pushes", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id); await joinAs(W, "bob", id);
  tokens(W, "ann", "bob");
  await W.call("ann", "setNotifyPrefs", { prefs: { preview: "hidden" } });
  await W.call("bob", "setNotifyPrefs", { prefs: { quiet: { on: true, start: "14:00", end: "15:00", tz: "UTC" } } });
  W.fcm.sent.length = 0;
  await W.call("owner", "createPost", { circleId: id, type: "testimony", body: "x", anonymous: false });
  assert.deepEqual(sentTo(W), ["ann"]);
  assert.equal(W.fcm.sent[0].msg.body, "New post");
  assert.doesNotMatch(JSON.stringify(W.fcm.sent[0].msg), /Olive/);
});

test("scenario: announcements are important, and break through a mute", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id);
  tokens(W, "ann");
  await W.call("ann", "setCircleNotify", { circleId: id, mode: "muted" });
  W.fcm.sent.length = 0;
  W.db.dump(`circles/${id}`).settings.allowedTypes.push("announcement");
  await W.call("owner", "createPost", { circleId: id, type: "announcement", body: "Meeting moved", anonymous: false });
  assert.equal(W.fcm.sent.length, 1);
  assert.equal(W.fcm.sent[0].msg.lane, "circles_important");
});

test("a new post's push carries its tag in data too, so the app can replace and clear the same notification", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "m1", id);
  tokens(W, "m1");
  W.fcm.sent.length = 0;
  const { postId } = await W.call("owner", "createPost", { circleId: id, type: "testimony", body: "Thank you all", anonymous: false });
  const push = W.fcm.sent.find((s) => s.msg.data.postId === postId);
  assert.ok(push, "member got a push");
  assert.equal(push.msg.tag, `post_${postId}`);
  assert.equal(push.msg.data.tag, `post_${postId}`);
  assert.equal(push.msg.data.cat, "posts");
});
