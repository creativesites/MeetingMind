import test from "node:test";
import assert from "node:assert/strict";
import { HANDLERS } from "../../src/handlers.js";
import { runDigest } from "../../src/digest.js";
import { FakeDb, FakeKv, FakeFcm, makeCtx } from "./fakes.js";

function world() {
  const db = new FakeDb(), kv = new FakeKv(), fcm = new FakeFcm();
  const call = async (uid, name, body) => { const { ctx, flush } = makeCtx(db, kv, fcm, uid, body); const r = await HANDLERS[name](ctx); await flush(); return r; };
  const err = async (uid, name, body) => call(uid, name, body).then(() => assert.fail("expected error"), (e) => e);
  return { db, kv, fcm, call, err };
}
async function circle(W, extra = {}) {
  const { circleId } = await W.call("owner", "createCircle", { name: "Cell", template: "small_group", settings: extra, displayName: "Olive", requestId: crypto.randomUUID() });
  return circleId;
}
async function joinAs(W, uid, circleId, name = uid) {
  const { code } = await W.call("owner", "createInvite", { circleId });
  return W.call(uid, "join", { code: `Join us!\n${code}\nthanks`, displayName: name });
}

test("create circle: owner member, 10 circle cap", async () => {
  const W = world();
  const id = await circle(W);
  assert.equal(W.db.dump(`circles/${id}/members/owner`).role, "owner");
  W.kv.m.clear();
  for (let i = 1; i < 10; i++) { W.kv.m.clear(); await W.call("owner", "createCircle", { name: "c" + i, template: "custom", requestId: crypto.randomUUID() }); }
  W.kv.m.clear();
  assert.equal((await W.err("owner", "createCircle", { name: "x", template: "custom", requestId: crypto.randomUUID() })).code, "too_many_circles");
});

test("create circle retry with the same request ID returns the original circle", async () => {
  const W = world();
  const request = { name: "Retry safe", template: "custom", requestId: "8d1333a4-6d8c-4d4e-92db-09f708916ccd" };
  const first = await W.call("owner", "createCircle", request);
  const second = await W.call("owner", "createCircle", request);
  assert.equal(second.circleId, first.circleId);
  assert.equal(W.db.dump("userMeta/owner").circleCount, 1);
  assert.equal(W.db.dump(`circles/${first.circleId}`).memberCount, 1);
});

test("join: pasted message, replay, already_member, 50 cap, expiry, revoke", async () => {
  const W = world();
  const id = await circle(W);
  const { code } = await W.call("owner", "createInvite", { circleId: id, maxUses: 2 });
  const r = await W.call("u1", "join", { code: `hey ${code.toLowerCase()} :)` });
  assert.equal(r.circleId, id);
  assert.equal(W.db.dump(`circles/${id}`).memberCount, 2);
  assert.equal((await W.err("u1", "join", { code })).code, "already_member");
  await W.call("u2", "join", { code });
  assert.equal((await W.err("u3", "join", { code })).code, "full"); // maxUses spent
  assert.equal((await W.err("u3", "join", { code: "nothing here" })).code, "not_found");
  const c2 = (await W.call("owner", "createInvite", { circleId: id })).code;
  await W.call("owner", "revokeInvite", { code: c2 });
  assert.equal((await W.err("u3", "join", { code: c2 })).code, "revoked");
  const c3 = (await W.call("owner", "createInvite", { circleId: id })).code;
  W.db.dump(`invites/${c3}`).expiresAt = new Date(1);
  assert.equal((await W.err("u3", "join", { code: c3 })).code, "expired");
  W.db.dump(`circles/${id}`).memberCount = 50;
  const c4 = (await W.call("owner", "createInvite", { circleId: id })).code;
  const e = await W.err("u3", "join", { code: c4 });
  assert.equal(e.code, "full");
  assert.equal(W.db.dump(`circles/${id}`).memberCount, 50);
});

test("join: too_many_circles and failed-attempt throttling", async () => {
  const W = world();
  const id = await circle(W);
  W.db.seed("userMeta/u1", { circleCount: 10 });
  const { code } = await W.call("owner", "createInvite", { circleId: id });
  assert.equal((await W.err("u1", "join", { code })).code, "too_many_circles");
  const W2 = world();
  for (let i = 0; i < 10; i++) await W2.err("bot", "join", { code: "GRACE-2222" });
  assert.equal((await W2.err("bot", "join", { code: "GRACE-2222" })).code, "rate_limited");
});

test("non-members cannot act; members can't escalate", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "m1", id);
  assert.equal((await W.err("stranger", "createPost", { circleId: id, type: "testimony", body: "hi", anonymous: false })).code, "not_a_member");
  assert.equal((await W.err("m1", "setRole", { circleId: id, targetUid: "m1", role: "admin" })).status, 400);
  assert.equal((await W.err("m1", "removeMember", { circleId: id, targetUid: "owner" })).code, "forbidden");
  assert.equal((await W.err("m1", "createInvite", { circleId: id })).code, "forbidden"); // admins-only default
  assert.equal((await W.err("m1", "approvePost", { circleId: id, postId: "x" })).code, "forbidden");
});

test("anonymous prayer: pending has no author; approve publishes anonymously; author can edit; others can't", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id, "Ann");
  await joinAs(W, "bob", id, "Bob");
  const { postId, status } = await W.call("ann", "createPost", { circleId: id, type: "prayer", body: "Please pray", anonymous: true });
  assert.equal(status, "pending");
  const pend = W.db.dump(`circles/${id}/pending/${postId}`);
  assert.doesNotMatch(JSON.stringify(pend), /ann|Ann/);
  assert.equal(W.db.dump(`circles/${id}/postAuthors/${postId}`).authorUid, "ann");
  assert.equal(W.db.dump(`circles/${id}/posts/${postId}`), undefined);
  await W.call("owner", "approvePost", { circleId: id, postId });
  const post = W.db.dump(`circles/${id}/posts/${postId}`);
  assert.doesNotMatch(JSON.stringify(post), /ann|Ann/);
  assert.equal(W.db.dump(`circles/${id}/pending/${postId}`), undefined);
  assert.equal((await W.err("bob", "editPost", { circleId: id, postId, body: "hijack" })).code, "forbidden");
  assert.equal((await W.err("owner", "editPost", { circleId: id, postId, body: "admin edit" })).code, "forbidden");
  await W.call("ann", "editPost", { circleId: id, postId, body: "edited" });
  await W.call("ann", "addUpdate", { circleId: id, postId, body: "update" });
  assert.equal(W.db.dump(`circles/${id}/posts/${postId}`).counts.updates, 1);
  await W.call("ann", "markAnswered", { circleId: id, postId });
  assert.equal(W.db.dump(`circles/${id}/posts/${postId}`).status, "answered");
  // admin can delete without learning the author; content is blanked
  await W.call("owner", "deletePost", { circleId: id, postId });
  const del = W.db.dump(`circles/${id}/posts/${postId}`);
  assert.equal(del.deleted, true); assert.equal(del.body, "");
});

test("prayed: once per user, author gets no different answer; counter; digest counts only", async () => {
  const W = world();
  const id = await circle(W, { prayerApproval: false });
  await joinAs(W, "ann", id); await joinAs(W, "bob", id);
  W.db.seed("users/ann", { fcmTokens: ["tok-ann-aaaaaaaaaaaaaaaa"] });
  const { postId, status } = await W.call("ann", "createPost", { circleId: id, type: "prayer", body: "p", anonymous: true });
  assert.equal(status, "published");
  assert.equal((await W.call("bob", "prayed", { circleId: id, postId })).alreadyPrayed, false);
  assert.equal((await W.call("bob", "prayed", { circleId: id, postId })).alreadyPrayed, true);
  assert.equal((await W.call("owner", "prayed", { circleId: id, postId })).alreadyPrayed, false);
  assert.equal(W.db.dump(`circles/${id}/posts/${postId}`).counts.prayed, 2);
  const { ctx } = makeCtx(W.db, W.kv, W.fcm, "x", {});
  W.fcm.sent.length = 0;
  const r = await runDigest({ db: W.db, fcm: W.fcm, env: ctx.env });
  assert.equal(r.authors, 1);
  assert.equal(W.fcm.sent.length, 1);
  assert.equal(W.fcm.sent[0].msg.body, "2 people prayed for you today");
  assert.equal(W.db.dump(`prayerTally/${id}_${postId}`).today, 0);
});

test("notifications: published post skips author and muted members", async () => {
  const W = world();
  const id = await circle(W, { prayerApproval: false });
  await joinAs(W, "ann", id); await joinAs(W, "bob", id);
  W.db.seed("users/ann", { fcmTokens: ["tok-ann-aaaaaaaaaaaaaaaa"] });
  W.db.seed("users/bob", { fcmTokens: ["tok-bob-bbbbbbbbbbbbbbbb"] });
  W.db.seed("users/owner", { fcmTokens: ["tok-own-cccccccccccccccc"] });
  await W.call("owner", "setMute", { circleId: id, muted: true });
  W.fcm.sent.length = 0;
  await W.call("ann", "createPost", { circleId: id, type: "prayer", body: "p", anonymous: true });
  assert.deepEqual(W.fcm.sent.map((s) => s.token), ["tok-bob-bbbbbbbbbbbbbbbb"]);
  assert.doesNotMatch(JSON.stringify(W.fcm.sent), /ann|Ann/);
});

test("leave frees the slot; owner must transfer; removeMember rules; report is idempotent and unattributed", async () => {
  const W = world();
  const id = await circle(W, { prayerApproval: false });
  await joinAs(W, "m1", id); await joinAs(W, "m2", id);
  assert.equal((await W.err("owner", "leave", { circleId: id })).code, "owner_must_transfer");
  await W.call("m1", "leave", { circleId: id });
  assert.equal(W.db.dump(`circles/${id}`).memberCount, 2);
  assert.equal(W.db.dump("userMeta/m1").circleCount, 0);
  await W.call("owner", "setRole", { circleId: id, targetUid: "m2", role: "admin" });
  await W.call("owner", "removeMember", { circleId: id, targetUid: "m2" });
  await joinAs(W, "m3", id);
  const { postId } = await W.call("m3", "createPost", { circleId: id, type: "testimony", body: "t", anonymous: false });
  await W.call("owner", "report", { circleId: id, postId, reason: "x" });
  await W.call("owner", "report", { circleId: id, postId, reason: "x" });
  assert.equal(W.db.dump(`circles/${id}/posts/${postId}`).counts.reports, 1);
  const rep = [...W.db.docs].filter(([p]) => p.includes("/reports/"));
  assert.equal(rep.length, 1); assert.doesNotMatch(JSON.stringify(rep), /owner/);
});

test("path injection and rate limit on posts", async () => {
  const W = world();
  const id = await circle(W, { prayerApproval: false });
  assert.equal((await W.err("owner", "createPost", { circleId: "a/b", type: "prayer", body: "x", anonymous: false })).code, "bad_request");
  for (let i = 0; i < 10; i++) await W.call("owner", "createPost", { circleId: id, type: "prayer", body: "x", anonymous: false });
  assert.equal((await W.err("owner", "createPost", { circleId: id, type: "prayer", body: "x", anonymous: false })).code, "rate_limited");
});

test("polls: shape validated, message created, only creator/admin closes, rate limited", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id, "Ann"); await joinAs(W, "bob", id, "Bob");
  const bad = (o) => W.err("ann", "createPoll", { circleId: id, ...o });
  assert.equal((await bad({ question: "Q?", options: ["only one"] })).code, "bad_request");
  assert.equal((await bad({ question: "Q?", options: ["a", "A"] })).code, "bad_request");
  assert.equal((await bad({ question: "Q?", options: ["1", "2", "3", "4", "5", "6", "7"] })).code, "bad_request");
  assert.equal((await bad({ question: "", options: ["a", "b"] })).code, "bad_request");
  assert.equal((await W.err("stranger", "createPoll", { circleId: id, question: "Q?", options: ["a", "b"] })).code, "not_a_member");
  const { pollId, messageId } = await W.call("ann", "createPoll", { circleId: id, question: "Which night?", options: ["Tue", "Thu"], multi: true });
  const poll = W.db.dump(`circles/${id}/polls/${pollId}`);
  assert.deepEqual(poll.optionIds, ["o0", "o1"]); assert.equal(poll.multi, true); assert.equal(poll.closed, false);
  const msg = W.db.dump(`circles/${id}/messages/${messageId}`);
  assert.equal(msg.kind, "poll"); assert.equal(msg.pollId, pollId); assert.equal(msg.authorUid, "ann"); assert.equal(msg.deleted, false);
  assert.equal((await W.err("bob", "closePoll", { circleId: id, pollId })).code, "forbidden");
  await W.call("ann", "closePoll", { circleId: id, pollId });
  assert.equal(W.db.dump(`circles/${id}/polls/${pollId}`).closed, true);
  await W.call("owner", "closePoll", { circleId: id, pollId }); // idempotent, admin allowed
  assert.equal((await W.err("ann", "closePoll", { circleId: id, pollId: "nope" })).code, "not_found");
  for (let i = 0; i < 9; i++) await W.call("ann", "createPoll", { circleId: id, question: "Q" + i, options: ["a", "b"] });
  assert.equal((await W.err("ann", "createPoll", { circleId: id, question: "x", options: ["a", "b"] })).code, "rate_limited");
});

test("prayer chain: 24h window, needs prayer type, linked post must be a live prayer, rate limited", async () => {
  const W = world();
  const id = await circle(W, { prayerApproval: false });
  await joinAs(W, "ann", id, "Ann");
  const { postId } = await W.call("ann", "createPost", { circleId: id, type: "prayer", body: "p", anonymous: true });
  const r = await W.call("ann", "startChain", { circleId: id, title: "For Sam's surgery", postId });
  const chain = W.db.dump(`circles/${id}/chains/${r.chainId}`);
  assert.equal(chain.endsAt.getTime() - chain.startsAt.getTime(), 24 * 3_600_000);
  assert.equal(W.db.dump(`circles/${id}/messages/${r.messageId}`).kind, "chain");
  // anonymity: a chain on an anonymous request must not carry the starter's link to the author in the post
  assert.equal(W.db.dump(`circles/${id}/posts/${postId}`).authorUid, undefined);
  assert.equal((await W.err("ann", "startChain", { circleId: id, title: "x", postId: "missing" })).code, "not_found");
  assert.equal((await W.err("stranger", "startChain", { circleId: id, title: "x" })).code, "not_a_member");
  await W.call("ann", "startChain", { circleId: id, title: "two" });
  await W.call("ann", "startChain", { circleId: id, title: "three" });
  assert.equal((await W.err("ann", "startChain", { circleId: id, title: "four" })).code, "rate_limited");
  const W2 = world();
  const id2 = await circle(W2, { allowedTypes: ["study"] });
  assert.equal((await W2.err("owner", "startChain", { circleId: id2, title: "x" })).code, "type_not_allowed");
});

test("celebrate: self only; answered needs a named, answered request you wrote; never unmasks anonymous", async () => {
  const W = world();
  const id = await circle(W, { prayerApproval: false });
  await joinAs(W, "ann", id, "Ann"); await joinAs(W, "bob", id, "Bob");
  const b = await W.call("bob", "celebrate", { circleId: id, kind: "birthday", text: "Turning 30!", companion: "zuri" });
  const m = W.db.dump(`circles/${id}/messages/${b.messageId}`);
  assert.equal(m.kind, "celebration"); assert.equal(m.authorUid, "bob"); assert.equal(m.companion, "zuri"); assert.equal(m.celebration, "birthday");
  assert.equal((await W.err("bob", "celebrate", { circleId: id, kind: "party" })).code, "bad_request");
  assert.equal((await W.err("bob", "celebrate", { circleId: id, kind: "streak", companion: "dragon" })).code, "bad_request");
  const anon = (await W.call("ann", "createPost", { circleId: id, type: "prayer", body: "p", anonymous: true })).postId;
  await W.call("ann", "markAnswered", { circleId: id, postId: anon });
  assert.equal((await W.err("ann", "celebrate", { circleId: id, kind: "answered", postId: anon })).code, "bad_request");
  const named = (await W.call("ann", "createPost", { circleId: id, type: "prayer", body: "p2", anonymous: false })).postId;
  assert.equal((await W.err("ann", "celebrate", { circleId: id, kind: "answered", postId: named })).code, "not_answered");
  assert.equal((await W.err("bob", "celebrate", { circleId: id, kind: "answered", postId: named })).code, "forbidden");
  await W.call("ann", "markAnswered", { circleId: id, postId: named });
  await W.call("ann", "celebrate", { circleId: id, kind: "answered", postId: named });
  assert.equal((await W.err("stranger", "celebrate", { circleId: id, kind: "birthday" })).code, "not_a_member");
});

test("myCircles lists the caller's circles and forgets left ones", async () => {
  const W = world();
  const a = await circle(W); const b = (await W.call("owner", "createCircle", { name: "Two", template: "custom", requestId: crypto.randomUUID() })).circleId;
  await joinAs(W, "ann", a, "Ann");
  assert.deepEqual((await W.call("owner", "myCircles", {})).circleIds.sort(), [a, b].sort());
  assert.deepEqual((await W.call("ann", "myCircles", {})).circleIds, [a]);
  await W.call("ann", "leave", { circleId: a });
  assert.deepEqual((await W.call("ann", "myCircles", {})).circleIds, []);
  assert.deepEqual((await W.call("stranger", "myCircles", {})).circleIds, []);
});

test("reportMessage: members only, idempotent, reporter unattributed", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id, "Ann");
  W.db.seed(`circles/${id}/messages/mm1`, { authorUid: "ann", kind: "text", text: "rude", deleted: false });
  await W.call("owner", "reportMessage", { circleId: id, messageId: "mm1", reason: "rude" });
  await W.call("owner", "reportMessage", { circleId: id, messageId: "mm1", reason: "rude" });
  const rep = [...W.db.docs].filter(([p]) => p.includes("/reports/m_"));
  assert.equal(rep.length, 1); assert.doesNotMatch(JSON.stringify(rep), /owner/);
  assert.equal((await W.err("owner", "reportMessage", { circleId: id, messageId: "nope" })).code, "not_found");
  assert.equal((await W.err("stranger", "reportMessage", { circleId: id, messageId: "mm1" })).code, "not_a_member");
});

test("commentAsAuthor: hidden author comments without authorUid; others and named posts refused", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "ann", id, "Ann");
  await joinAs(W, "bob", id, "Bob");
  const { postId } = await W.call("ann", "createPost", { circleId: id, type: "prayer", body: "Please pray", anonymous: true });
  await W.call("owner", "approvePost", { circleId: id, postId });
  const r = await W.call("ann", "commentAsAuthor", { circleId: id, postId, body: "Thank you all" });
  const c = W.db.dump(`circles/${id}/posts/${postId}/comments/${r.commentId}`);
  assert.equal(c.body, "Thank you all");
  assert.equal(c.author, true);
  assert.ok(!("authorUid" in c));
  assert.doesNotMatch(JSON.stringify(c), /"ann"|Ann/);
  // reply to a top-level comment is allowed; reply to a reply is not
  const r2 = await W.call("ann", "commentAsAuthor", { circleId: id, postId, body: "reply", parentId: r.commentId });
  assert.equal(W.db.dump(`circles/${id}/posts/${postId}/comments/${r2.commentId}`).parentId, r.commentId);
  assert.equal((await W.err("ann", "commentAsAuthor", { circleId: id, postId, body: "x", parentId: r2.commentId })).code, "not_found");
  // others (even admins) cannot use it; non-members neither
  assert.equal((await W.err("bob", "commentAsAuthor", { circleId: id, postId, body: "x" })).code, "forbidden");
  assert.equal((await W.err("owner", "commentAsAuthor", { circleId: id, postId, body: "x" })).code, "forbidden");
  assert.equal((await W.err("eve", "commentAsAuthor", { circleId: id, postId, body: "x" })).code, "not_a_member");
  // empty body rejected
  assert.equal((await W.err("ann", "commentAsAuthor", { circleId: id, postId, body: "  " })).code, "bad_request");
  // a named post is refused: use the normal comment path
  const named = await W.call("bob", "createPost", { circleId: id, type: "testimony", body: "Hi", anonymous: false });
  assert.equal((await W.err("bob", "commentAsAuthor", { circleId: id, postId: named.postId, body: "x" })).code, "bad_request");
});

test("create circle: a failed attempt does not use up the hourly allowance", async () => {
  const W = world();
  const realRunTx = W.db.runTx.bind(W.db);
  W.db.runTx = async () => { throw new Error("transient commit failure"); };
  for (let i = 0; i < 6; i++) {
    await W.err("owner", "createCircle", { name: "Flaky", template: "custom", requestId: crypto.randomUUID() });
  }
  assert.equal(W.kv.m.get("rl:createCircle:owner"), undefined, "failed attempts must not be counted");
  W.db.runTx = realRunTx;
  await W.call("owner", "createCircle", { name: "Works now", template: "custom", requestId: crypto.randomUUID() });
  assert.equal(W.kv.m.get("rl:createCircle:owner"), "1", "a successful create is counted");
});

test("create circle: the sixth successful create in an hour is rate limited", async () => {
  const W = world();
  for (let i = 0; i < 5; i++) {
    await W.call("owner", "createCircle", { name: "c" + i, template: "custom", requestId: crypto.randomUUID() });
  }
  assert.equal((await W.err("owner", "createCircle", { name: "x", template: "custom", requestId: crypto.randomUUID() })).code, "rate_limited");
});

test("userMeta writes merge: create and join keep unrelated fields", async () => {
  const W = world();
  W.db.seed("userMeta/owner", { pushTokens: ["tok-1"] });
  const id = await circle(W);
  assert.deepEqual(W.db.dump("userMeta/owner").pushTokens, ["tok-1"]);
  assert.equal(W.db.dump("userMeta/owner").circleCount, 1);
  W.db.seed("userMeta/friend", { pushTokens: ["tok-2"] });
  await joinAs(W, "friend", id);
  assert.deepEqual(W.db.dump("userMeta/friend").pushTokens, ["tok-2"]);
  assert.equal(W.db.dump("userMeta/friend").circleCount, 1);
});

test("description: stored on create, changed by an admin, capped at 300", async () => {
  const W = world();
  const { circleId } = await W.call("owner", "createCircle", { name: "Cell", template: "custom", description: "Breakfast every second Wednesday.", displayName: "Olive", requestId: crypto.randomUUID() });
  assert.equal(W.db.dump(`circles/${circleId}`).description, "Breakfast every second Wednesday.");
  await W.call("owner", "updateCircle", { circleId, description: "Bring a question." });
  assert.equal(W.db.dump(`circles/${circleId}`).description, "Bring a question.");
  const long = "x".repeat(301);
  assert.equal((await W.err("owner", "updateCircle", { circleId, description: long })).code, "bad_request");
  assert.equal((await W.err("owner", "createCircle", { name: "Too long", template: "custom", description: long, requestId: crypto.randomUUID() })).code, "bad_request");
});

test("description defaults to empty for circles created without one", async () => {
  const W = world();
  const id = await circle(W);
  assert.equal(W.db.dump(`circles/${id}`).description, "");
});

test("join approval: off by default, admins can turn it on, junk is refused", async () => {
  const W = world();
  const id = await circle(W);
  assert.equal(W.db.dump(`circles/${id}`).settings.joinApproval, false);
  await W.call("owner", "updateCircle", { circleId: id, settings: { joinApproval: true } });
  assert.equal(W.db.dump(`circles/${id}`).settings.joinApproval, true);
  assert.equal((await W.err("owner", "updateCircle", { circleId: id, settings: { joinApproval: "yes" } })).code, "bad_request");
});

test("free-form note: any circle, published at once, never anonymous", async () => {
  const W = world();
  const id = await circle(W, { allowedTypes: ["prayer"] }); // the circle does not list notes
  const { postId, status } = await W.call("owner", "createPost", { circleId: id, type: "note", body: "Breakfast photos are up.", anonymous: false });
  assert.equal(status, "published");
  assert.equal(W.db.dump(`${C(id)}/posts/${postId}`).type, "note");
  assert.equal((await W.err("owner", "createPost", { circleId: id, type: "note", body: "x", anonymous: true })).code, "bad_request");
});
const C = (id) => `circles/${id}`;

test("join approval: the request waits, the invite is kept, an admin lets the person in", async () => {
  const W = world();
  const id = await circle(W, { joinApproval: true });
  const { code } = await W.call("owner", "createInvite", { circleId: id });
  const r = await W.call("ann", "join", { code, displayName: "Ann" });
  assert.equal(r.pending, true);
  assert.equal(W.db.dump(`${C(id)}/members/ann`), undefined, "not a member yet");
  assert.equal(W.db.dump(`${C(id)}/joinRequests/ann`).displayName, "Ann");
  assert.equal(W.db.dump(`invites/${code}`).uses ?? 0, 0, "invite not used up while waiting");
  assert.equal(W.db.dump(C(id)).memberCount, 1);
  await W.call("owner", "decideJoin", { circleId: id, uid: "ann", approve: true });
  assert.equal(W.db.dump(`${C(id)}/members/ann`).role, "member");
  assert.equal(W.db.dump(C(id)).memberCount, 2);
  assert.equal(W.db.dump(`${C(id)}/joinRequests/ann`), undefined);
  assert.equal(W.db.dump(`invites/${code}`).uses, 1, "invite use counted when approved");
});

test("join approval: rejecting removes the request; members cannot decide", async () => {
  const W = world();
  const id = await circle(W, { joinApproval: true });
  const { code } = await W.call("owner", "createInvite", { circleId: id });
  await W.call("bob", "join", { code, displayName: "Bob" });
  assert.equal((await W.err("bob", "decideJoin", { circleId: id, uid: "bob", approve: true })).code, "not_a_member", "a waiting person is not a member");
  await joinAs(W, "cy", id, "Cy");
  await W.call("owner", "decideJoin", { circleId: id, uid: "cy", approve: true });
  assert.equal((await W.err("cy", "decideJoin", { circleId: id, uid: "bob", approve: true })).code, "forbidden", "a member cannot let people in");
  await W.call("owner", "decideJoin", { circleId: id, uid: "bob", approve: false });
  assert.equal(W.db.dump(`${C(id)}/joinRequests/bob`), undefined);
  assert.equal(W.db.dump(`${C(id)}/members/bob`), undefined);
});

test("join without approval is unchanged: member straight away", async () => {
  const W = world();
  const id = await circle(W);
  const r = await joinAs(W, "dee", id, "Dee");
  assert.equal(r.pending, undefined);
  assert.equal(W.db.dump(`${C(id)}/members/dee`).role, "member");
});

test("titles: admins set and clear them, members cannot, length is capped", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "pat", id, "Pat");
  await W.call("owner", "setTitle", { circleId: id, targetUid: "pat", title: "Pastor" });
  assert.equal(W.db.dump(`${C(id)}/members/pat`).title, "Pastor");
  assert.equal((await W.err("pat", "setTitle", { circleId: id, targetUid: "pat", title: "Boss" })).code, "forbidden");
  assert.equal((await W.err("owner", "setTitle", { circleId: id, targetUid: "pat", title: "x".repeat(41) })).code, "bad_request");
  await W.call("owner", "setTitle", { circleId: id, targetUid: "pat", title: null });
  assert.equal(W.db.dump(`${C(id)}/members/pat`).title, null);
});

test("pinning: admins pin a live post, unpin with null, members cannot", async () => {
  const W = world();
  const id = await circle(W, { allowedTypes: ["prayer"] });
  const { postId } = await W.call("owner", "createPost", { circleId: id, type: "note", body: "Read this", anonymous: false });
  await joinAs(W, "eve", id, "Eve");
  assert.equal((await W.err("eve", "pinPost", { circleId: id, postId })).code, "forbidden");
  await W.call("owner", "pinPost", { circleId: id, postId });
  assert.equal(W.db.dump(C(id)).pinnedPostId, postId);
  await W.call("owner", "pinPost", { circleId: id, postId: null });
  assert.equal(W.db.dump(C(id)).pinnedPostId, null);
  assert.equal((await W.err("owner", "pinPost", { circleId: id, postId: "nope123" })).code, "not_found");
});

test("pinning a message: admins pin a live message, unpin with null, members and deleted messages refused", async () => {
  const W = world();
  const id = await circle(W, {});
  await joinAs(W, "eve", id, "Eve");
  W.db.seed(`${C(id)}/messages/m1`, { authorUid: "eve", kind: "text", text: "Pray for Sam", deleted: false });
  W.db.seed(`${C(id)}/messages/gone`, { authorUid: "eve", kind: "text", text: "", deleted: true });
  assert.equal((await W.err("eve", "pinMessage", { circleId: id, messageId: "m1" })).code, "forbidden");
  await W.call("owner", "pinMessage", { circleId: id, messageId: "m1" });
  assert.equal(W.db.dump(C(id)).pinnedMessageId, "m1");
  assert.equal((await W.err("owner", "pinMessage", { circleId: id, messageId: "gone" })).code, "not_found");
  assert.equal((await W.err("owner", "pinMessage", { circleId: id, messageId: "nope123" })).code, "not_found");
  await W.call("owner", "pinMessage", { circleId: id, messageId: null });
  assert.equal(W.db.dump(C(id)).pinnedMessageId, null);
});

test("moderator: events and removing others' posts; admins keep every power; everything else stays admin-only", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "mo", id, "Mo");
  await joinAs(W, "ad", id, "Ad");
  await joinAs(W, "eve", id, "Eve");
  // only the owner can set roles; a member cannot promote anyone
  assert.equal((await W.err("eve", "setRole", { circleId: id, targetUid: "mo", role: "moderator" })).code, "forbidden");
  assert.equal((await W.err("owner", "setRole", { circleId: id, targetUid: "mo", role: "superuser" })).code, "bad_request");
  await W.call("owner", "setRole", { circleId: id, targetUid: "mo", role: "moderator" });
  await W.call("owner", "setRole", { circleId: id, targetUid: "ad", role: "admin" });
  assert.equal(W.db.dump(`circles/${id}/members/mo`).role, "moderator");

  // events: moderator and admin can create, edit and cancel; a plain member cannot
  const { eventId } = await W.call("mo", "createEvent", { circleId: id, ...eventBody() });
  await W.call("mo", "updateEvent", { circleId: id, eventId, title: "Breakfast (moved)" });
  await W.call("ad", "createEvent", { circleId: id, ...eventBody({ title: "Lunch" }) });
  assert.equal((await W.err("eve", "createEvent", { circleId: id, ...eventBody() })).code, "forbidden");
  assert.equal((await W.err("eve", "updateEvent", { circleId: id, eventId, title: "x" })).code, "forbidden");
  await W.call("mo", "cancelEvent", { circleId: id, eventId });
  assert.equal(W.db.dump(`circles/${id}/events/${eventId}`).status, "cancelled");

  // removing others' posts: a moderator can; a member cannot; the author can always
  const { postId } = await W.call("eve", "createPost", { circleId: id, type: "note", body: "Hello", anonymous: false });
  await W.call("ad", "pinPost", { circleId: id, postId }); // admins still pin
  assert.equal((await W.err("mo", "pinPost", { circleId: id, postId })).code, "forbidden"); // moderators do not
  await W.call("mo", "deletePost", { circleId: id, postId });
  assert.equal(W.db.dump(`circles/${id}/posts/${postId}`).deleted, true);
  const { postId: second } = await W.call("eve", "createPost", { circleId: id, type: "note", body: "Again", anonymous: false });
  assert.equal((await W.err("stranger", "deletePost", { circleId: id, postId: second })).code, "not_a_member");
  await W.call("eve", "deletePost", { circleId: id, postId: second }); // the author can always delete

  // what a moderator cannot do stays admin-only
  await joinAs(W, "pat", id, "Pat");
  assert.equal((await W.err("mo", "setTitle", { circleId: id, targetUid: "pat", title: "Deacon" })).code, "forbidden");
  assert.equal((await W.err("mo", "removeMember", { circleId: id, targetUid: "eve" })).code, "forbidden");
  assert.equal((await W.err("mo", "setRole", { circleId: id, targetUid: "eve", role: "admin" })).code, "forbidden");
  assert.equal((await W.err("mo", "pinMessage", { circleId: id, messageId: "nope123" })).code, "forbidden");

  // a demoted moderator loses the event powers
  await W.call("owner", "setRole", { circleId: id, targetUid: "mo", role: "member" });
  assert.equal((await W.err("mo", "createEvent", { circleId: id, ...eventBody() })).code, "forbidden");
});

const eventBody = (over = {}) => ({
  title: "Breakfast", description: "Café Lumen", location: "214 Maple St", onlineUrl: "https://meet.example.org/breakfast",
  startsAt: 1_800_000_000_000, endsAt: 1_800_003_600_000, timeZone: "America/New_York", ...over,
});

test("events: admins create, edit and cancel; members cannot; RSVP to a cancelled event is refused", async () => {
  const W = world();
  const id = await circle(W);
  await joinAs(W, "fay", id, "Fay");
  assert.equal((await W.err("fay", "createEvent", { circleId: id, ...eventBody() })).code, "forbidden");
  const { eventId } = await W.call("owner", "createEvent", { circleId: id, ...eventBody() });
  assert.equal(W.db.dump(`${C(id)}/events/${eventId}`).status, "scheduled");
  await W.call("owner", "updateEvent", { circleId: id, eventId, title: "Breakfast (moved)" });
  assert.equal(W.db.dump(`${C(id)}/events/${eventId}`).title, "Breakfast (moved)");
  assert.equal(W.db.dump(`${C(id)}/events/${eventId}`).timeZone, "America/New_York", "fields not sent are kept");
  await W.call("fay", "rsvp", { circleId: id, eventId, status: "going" });
  assert.equal(W.db.dump(`${C(id)}/events/${eventId}/rsvps/fay`).status, "going");
  await W.call("owner", "cancelEvent", { circleId: id, eventId });
  assert.equal(W.db.dump(`${C(id)}/events/${eventId}`).status, "cancelled");
  assert.equal((await W.err("fay", "rsvp", { circleId: id, eventId, status: "maybe" })).code, "event_cancelled");
  assert.equal((await W.err("owner", "updateEvent", { circleId: id, eventId, title: "x" })).code, "event_cancelled");
});

test("events: bad times, zones and links are refused with a plain message", async () => {
  const W = world();
  const id = await circle(W);
  const bad = async (over) => (await W.err("owner", "createEvent", { circleId: id, ...eventBody(over) })).code;
  assert.equal(await bad({ endsAt: 1_800_000_000_000 }), "bad_request");
  assert.equal(await bad({ startsAt: "soon" }), "bad_request");
  assert.equal(await bad({ timeZone: "Mars/Olympus" }), "bad_request");
  assert.equal(await bad({ onlineUrl: "http://insecure.example.org" }), "bad_request");
  assert.equal(await bad({ onlineUrl: "javascript:alert(1)" }), "bad_request");
  assert.equal(await bad({ title: "" }), "bad_request");
  assert.equal(await bad({ title: "x".repeat(81) }), "bad_request");
});

test("rsvp: one answer per member, a junk answer is refused", async () => {
  const W = world();
  const id = await circle(W);
  const { eventId } = await W.call("owner", "createEvent", { circleId: id, ...eventBody({ onlineUrl: "" }) });
  await W.call("owner", "rsvp", { circleId: id, eventId, status: "maybe" });
  await W.call("owner", "rsvp", { circleId: id, eventId, status: "no" });
  assert.equal(W.db.dump(`${C(id)}/events/${eventId}/rsvps/owner`).status, "no");
  assert.equal((await W.err("owner", "rsvp", { circleId: id, eventId, status: "yes please" })).code, "bad_request");
});

test("createPost: devotional type, metadata sanitization, and requestId idempotency", async () => {
  const W = world();
  const id = await circle(W);
  const requestId = "7b2e3f56-9a21-4f51-b842-123456789abc";
  const postBody = {
    circleId: id,
    type: "devotional",
    body: "Morning devotional reading and reflection on Psalm 23.",
    verseRef: "Psalm 23:1",
    anonymous: false,
    requestId,
    meta: {
      sourceKind: "Devotional",
      sourceId: "psalm-23",
      assigneeName: "Prayer Team",
      dueText: "Today"
    }
  };

  const first = await W.call("owner", "createPost", postBody);
  assert.ok(first.postId);
  assert.equal(first.status, "published");

  const stored = W.db.dump(`circles/${id}/posts/${first.postId}`);
  assert.equal(stored.type, "devotional");
  assert.equal(stored.verseRef, "Psalm 23:1");
  assert.equal(stored.meta.sourceKind, "Devotional");
  assert.equal(stored.meta.sourceId, "psalm-23");

  // Retry with same requestId returns identical postId
  const retry = await W.call("owner", "createPost", postBody);
  assert.equal(retry.postId, first.postId);
});

test("notifications: type-specific post copy, notifyChat cooldown & mentions bypass, and comment push", async () => {
  const W = world();
  const id = await circle(W, { prayerApproval: false });
  await joinAs(W, "ann", id); await joinAs(W, "bob", id);
  W.db.seed("users/ann", { fcmTokens: ["tok-ann-aaaaaaaaaaaaaaaa"] });
  W.db.seed("users/bob", { fcmTokens: ["tok-bob-bbbbbbbbbbbbbbbb"] });
  W.db.seed("users/owner", { fcmTokens: ["tok-own-cccccccccccccccc"] });
  await W.call("owner", "setMute", { circleId: id, muted: true });

  // Named testimony post gets type-specific message (no post body leak)
  W.fcm.sent.length = 0;
  const { postId } = await W.call("ann", "createPost", { circleId: id, type: "testimony", body: "Secret praise detail", anonymous: false });
  assert.deepEqual(W.fcm.sent.map((s) => s.token), ["tok-bob-bbbbbbbbbbbbbbbb"]);
  assert.match(W.fcm.sent[0].msg.body, /shared a testimony/);
  assert.doesNotMatch(W.fcm.sent[0].msg.body, /Secret praise detail/);

  // notifyChat sends once, then groups: a second message inside the window sends nothing more to that person
  // (the burst is held per person now, not per circle), unless hasMentions is true.
  W.fcm.sent.length = 0;
  const r1 = await W.call("ann", "notifyChat", { circleId: id, hasMentions: false });
  assert.equal(r1.notified, true);
  assert.equal(W.fcm.sent.length, 1);
  assert.equal(W.fcm.sent[0].msg.data.kind, "chat");
  assert.equal(W.fcm.sent[0].msg.tag, `chat_${id}`);

  await W.call("ann", "notifyChat", { circleId: id, hasMentions: false });
  assert.equal(W.fcm.sent.length, 1);

  const r3 = await W.call("ann", "notifyChat", { circleId: id, hasMentions: true });
  assert.equal(r3.notified, true);
  assert.equal(W.fcm.sent.length, 2);

  // New comment detected via syncCounts notifies non-muted members
  W.fcm.sent.length = 0;
  W.db.seed(`${C(id)}/posts/${postId}/comments/c1`, { authorUid: "bob", displayName: "Bob", body: "Amen!" });
  await W.call("bob", "syncCounts", { circleId: id, postId });
  assert.deepEqual(W.fcm.sent.map((s) => s.token), ["tok-ann-aaaaaaaaaaaaaaaa"]);
  assert.equal(W.fcm.sent[0].msg.data.kind, "comment");
});

test("fcm: send uses HIGH android priority and circles_posts channel", async () => {
  const { Fcm } = await import("../../src/fcm.js");
  let sentBody = null;
  const mockFetch = async (url, init) => {
    if (String(url).includes("oauth2.googleapis.com")) {
      return new Response(JSON.stringify({ access_token: "at-1", expires_in: 3600 }), { status: 200 });
    }
    sentBody = JSON.parse(init.body);
    return new Response(JSON.stringify({ name: "msg/1" }), { status: 200 });
  };
  const sa = JSON.stringify({
    client_email: "svc@example.iam.gserviceaccount.com",
    private_key: (await import("node:crypto")).generateKeyPairSync("rsa", { modulusLength: 2048 }).privateKey.export({ type: "pkcs8", format: "pem" }),
  });
  const fcm = new Fcm({ projectId: "demo", env: { SERVICE_ACCOUNT_JSON: sa }, fetchImpl: mockFetch });
  const res = await fcm.send("tok-device-1", { title: "Grace", body: "Ann shared a testimony", data: { kind: "post" } });
  assert.equal(res, "ok");
  assert.equal(sentBody.message.android.priority, "HIGH");
  assert.equal(sentBody.message.android.notification.channel_id, "circles_posts");
});
