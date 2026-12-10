import test, { before, after, beforeEach } from "node:test";
import { readFileSync } from "node:fs";
import { initializeTestEnvironment, assertFails, assertSucceeds } from "@firebase/rules-unit-testing";
import { doc, getDoc, setDoc, updateDoc, deleteDoc, getDocs, collection, serverTimestamp, Timestamp } from "firebase/firestore";

const rules = readFileSync(new URL("./firestore.rules", import.meta.url), "utf8");
const [host, port] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8089").split(":");
let env;
before(async () => { env = await initializeTestEnvironment({ projectId: "demo-circles", firestore: { rules, host, port: Number(port) } }); });
after(async () => { await env?.cleanup(); });

const C = "c1", P = "p1";
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `circles/${C}`), { name: "Cell", ownerUid: "owner", memberCount: 3 });
    await setDoc(doc(db, `circles/${C}/members/owner`), { role: "owner", displayName: "O" });
    await setDoc(doc(db, `circles/${C}/members/admin`), { role: "admin", displayName: "A" });
    await setDoc(doc(db, `circles/${C}/members/member`), { role: "member", displayName: "M" });
    await setDoc(doc(db, `circles/${C}/posts/${P}`), { type: "prayer", body: "pray", anonymous: true, deleted: false, counts: { prayed: 0 } });
    await setDoc(doc(db, `circles/${C}/posts/gone`), { type: "prayer", body: "", deleted: true });
    await setDoc(doc(db, `circles/${C}/posts/${P}/comments/cm1`), { authorUid: "member", body: "x", createdAt: new Date() });
    await setDoc(doc(db, `circles/${C}/postAuthors/${P}`), { authorUid: "member" });
    await setDoc(doc(db, `circles/${C}/pending/pp`), { type: "prayer", body: "wait", anonymous: true });
    await setDoc(doc(db, `circles/${C}/posts/${P}/prayers/member`), { createdAt: new Date() });
    await setDoc(doc(db, `circles/${C}/posts/${P}/prayers/other`), { createdAt: new Date() });
    await setDoc(doc(db, `circles/${C}/messages/m1`), { authorUid: "member", displayName: "M", kind: "text", text: "hello", createdAt: new Date(), deleted: false });
    await setDoc(doc(db, `circles/${C}/messages/mp`), { authorUid: "admin", kind: "poll", text: "Night?", pollId: "pl1", createdAt: new Date(), deleted: false });
    await setDoc(doc(db, `circles/${C}/polls/pl1`), { question: "Night?", options: [{ id: "o0", text: "Tue" }, { id: "o1", text: "Thu" }, { id: "o2", text: "Sat" }], optionIds: ["o0", "o1", "o2"], multi: false, closed: false });
    await setDoc(doc(db, `circles/${C}/polls/plm`), { question: "Pick", options: [], optionIds: ["o0", "o1", "o2"], multi: true, closed: false });
    await setDoc(doc(db, `circles/${C}/polls/plc`), { question: "Done", optionIds: ["o0", "o1"], multi: false, closed: true });
    await setDoc(doc(db, `circles/${C}/chains/ch1`), { title: "Sam", hours: 24, endsAt: new Date(Date.now() + 3_600_000) });
    await setDoc(doc(db, `circles/${C}/chains/old`), { title: "Old", hours: 24, endsAt: new Date(Date.now() - 3_600_000) });
    await setDoc(doc(db, `circles/${C}/chains/ch1/slots/5`), { authorUid: "admin", displayName: "A", createdAt: new Date() });
    await setDoc(doc(db, `invites/GRACE-7K2Q`), { circleId: C });
    await setDoc(doc(db, `userMeta/member`), { circleCount: 1 });
    await setDoc(doc(db, `users/member`), { displayName: "M", fcmTokens: ["t"] });
  });
});
const as = (uid) => env.authenticatedContext(uid).firestore();
const anon = () => env.unauthenticatedContext().firestore();

test("non-member and signed-out cannot read circle, posts, comments, members", async () => {
  for (const db of [as("stranger"), anon()]) {
    await assertFails(getDoc(doc(db, `circles/${C}`)));
    await assertFails(getDoc(doc(db, `circles/${C}/posts/${P}`)));
    await assertFails(getDocs(collection(db, `circles/${C}/posts`)));
    await assertFails(getDocs(collection(db, `circles/${C}/posts/${P}/comments`)));
    await assertFails(getDocs(collection(db, `circles/${C}/members`)));
  }
});
test("member can read circle, posts, comments, members; cannot list circles", async () => {
  const db = as("member");
  await assertSucceeds(getDoc(doc(db, `circles/${C}`)));
  await assertSucceeds(getDocs(collection(db, `circles/${C}/posts`)));
  await assertSucceeds(getDocs(collection(db, `circles/${C}/posts/${P}/comments`)));
  await assertSucceeds(getDocs(collection(db, `circles/${C}/members`)));
  await assertFails(getDocs(collection(db, "circles")));
});
test("nobody can read or write postAuthors (member, admin, owner)", async () => {
  for (const u of ["member", "admin", "owner"]) {
    await assertFails(getDoc(doc(as(u), `circles/${C}/postAuthors/${P}`)));
    await assertFails(getDocs(collection(as(u), `circles/${C}/postAuthors`)));
    await assertFails(setDoc(doc(as(u), `circles/${C}/postAuthors/new`), { authorUid: u }));
  }
});
test("pending readable by admins only, and carries no author", async () => {
  await assertSucceeds(getDoc(doc(as("admin"), `circles/${C}/pending/pp`)));
  await assertSucceeds(getDoc(doc(as("owner"), `circles/${C}/pending/pp`)));
  await assertFails(getDoc(doc(as("member"), `circles/${C}/pending/pp`)));
  await assertFails(getDoc(doc(as("stranger"), `circles/${C}/pending/pp`)));
  await assertFails(setDoc(doc(as("member"), `circles/${C}/pending/mine`), { body: "x", authorUid: "member" }));
  await assertFails(setDoc(doc(as("admin"), `circles/${C}/pending/mine`), { body: "x" }));
  // Admins can read it, and the Worker never writes author fields there (unit-tested); sanity-check the shape admins see.
  const snap = await getDoc(doc(as("admin"), `circles/${C}/pending/pp`));
  if ("authorUid" in snap.data() || "authorName" in snap.data()) throw new Error("pending doc exposes an author");
});
test("clients cannot write circles, members, roles, posts, counters directly", async () => {
  const db = as("member");
  await assertFails(setDoc(doc(db, "circles/new"), { name: "x", ownerUid: "member" }));
  await assertFails(updateDoc(doc(db, `circles/${C}`), { memberCount: 1 }));
  await assertFails(updateDoc(doc(db, `circles/${C}/members/member`), { role: "owner" }));
  await assertFails(setDoc(doc(db, `circles/${C}/members/stranger`), { role: "member" }));
  await assertFails(setDoc(doc(db, `circles/${C}/posts/new`), { type: "prayer", body: "x", authorUid: "member" }));
  await assertFails(updateDoc(doc(db, `circles/${C}/posts/${P}`), { "counts.prayed": 99 }));
  await assertFails(deleteDoc(doc(db, `circles/${C}/posts/${P}`)));
  await assertFails(updateDoc(doc(as("admin"), `circles/${C}/posts/${P}`), { deleted: true }));
  await assertFails(deleteDoc(doc(as("owner"), `circles/${C}/members/member`)));
});
test("invites, userMeta, prayerTally unreadable and unwritable", async () => {
  for (const p of ["invites/GRACE-7K2Q", "userMeta/member", "prayerTally/x"]) {
    await assertFails(getDoc(doc(as("member"), p)));
    await assertFails(setDoc(doc(as("member"), p), { circleCount: 0 }));
  }
  await assertFails(setDoc(doc(as("stranger"), "invites/HOPE-2222"), { circleId: C }));
});
test("comments: own authorUid ok; spoofing / extra fields / non-members / bad time rejected", async () => {
  const path = (id) => `circles/${C}/posts/${P}/comments/${id}`;
  await assertSucceeds(setDoc(doc(as("member"), path("a")), { authorUid: "member", body: "amen", createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("member"), path("b")), { authorUid: "admin", body: "spoof", createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("member"), path("c")), { authorUid: "member", body: "x", createdAt: serverTimestamp(), role: "admin" }));
  await assertFails(setDoc(doc(as("member"), path("d")), { authorUid: "member", body: "x", createdAt: new Date("2020-01-01") }));
  await assertFails(setDoc(doc(as("stranger"), path("e")), { authorUid: "stranger", body: "x", createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("member"), path("f")), { authorUid: "member", body: "", createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("member"), path("g")), { authorUid: "member", body: "x".repeat(2001), createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("member"), `circles/${C}/posts/gone/comments/h`), { authorUid: "member", body: "x", createdAt: serverTimestamp() }));
  // Anonymous-author comments are written by the Worker (no authorUid, `author` flag). Clients can't forge that shape.
  await assertFails(setDoc(doc(as("member"), path("w1")), { author: true, body: "x", createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("member"), path("w2")), { authorUid: "member", author: true, body: "x", createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("member"), path("w3")), { body: "x", createdAt: serverTimestamp() }));
  // ...but members can read them, and nobody can edit one (no authorUid to match).
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), path("anon1")), { body: "thanks", displayName: "Requester", author: true, createdAt: new Date() });
  });
  await assertSucceeds(getDoc(doc(as("member"), path("anon1"))));
  await assertFails(updateDoc(doc(as("member"), path("anon1")), { body: "hax" }));
  await assertSucceeds(deleteDoc(doc(as("admin"), path("anon1"))));
  // edit/delete: only own text; authorUid immutable
  await assertSucceeds(updateDoc(doc(as("member"), path("cm1")), { body: "edited" }));
  await assertFails(updateDoc(doc(as("member"), path("cm1")), { authorUid: "admin" }));
  await assertFails(updateDoc(doc(as("admin"), path("cm1")), { body: "hax" }));
  await assertSucceeds(deleteDoc(doc(as("admin"), path("cm1"))));
});
test("reactions: own only, valid kind, spoofing rejected", async () => {
  const r = (uid) => `circles/${C}/posts/${P}/reactions/${uid}`;
  await assertSucceeds(setDoc(doc(as("member"), r("member")), { authorUid: "member", kind: "amen", createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("member"), r("admin")), { authorUid: "admin", kind: "amen", createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("admin"), r("admin")), { authorUid: "member", kind: "amen", createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("admin"), r("admin")), { authorUid: "admin", kind: "evil", createdAt: serverTimestamp() }));
  await assertFails(getDocs(collection(as("member"), `circles/${C}/posts/${P}/reactions`)));
});
test("prayers: a member sees only their own marker, never who else prayed", async () => {
  await assertSucceeds(getDoc(doc(as("member"), `circles/${C}/posts/${P}/prayers/member`)));
  await assertFails(getDoc(doc(as("member"), `circles/${C}/posts/${P}/prayers/other`)));
  await assertFails(getDocs(collection(as("owner"), `circles/${C}/posts/${P}/prayers`)));
  await assertFails(setDoc(doc(as("admin"), `circles/${C}/posts/${P}/prayers/admin`), { createdAt: new Date() }));
});
test("profile: own displayName/photoUrl only; fcmTokens, others' docs, extra keys denied", async () => {
  await assertSucceeds(getDoc(doc(as("member"), "users/member")));
  await assertFails(getDoc(doc(as("admin"), "users/member")));
  await assertSucceeds(updateDoc(doc(as("member"), "users/member"), { displayName: "New" }));
  await assertFails(updateDoc(doc(as("member"), "users/member"), { fcmTokens: ["x"] }));
  await assertFails(updateDoc(doc(as("admin"), "users/member"), { displayName: "hax" }));
  await assertSucceeds(setDoc(doc(as("fresh"), "users/fresh"), { displayName: "F" }));
  await assertFails(setDoc(doc(as("fresh2"), "users/fresh2"), { displayName: "F", fcmTokens: ["x"] }));
  await assertFails(setDoc(doc(as("fresh3"), "users/fresh3"), { displayName: "x".repeat(41) }));
});
test("reports readable by admins only; old encrypted events path is denied; default deny", async () => {
  await env.withSecurityRulesDisabled((c) => setDoc(doc(c.firestore(), `circles/${C}/reports/r1`), { postId: P }));
  await assertSucceeds(getDoc(doc(as("admin"), `circles/${C}/reports/r1`)));
  await assertFails(getDoc(doc(as("member"), `circles/${C}/reports/r1`)));
  await assertFails(setDoc(doc(as("member"), `circles/${C}/events/e1`), { uid: "member", ts: 1, iv: "a", ciphertext: "b" }));
  await assertFails(getDoc(doc(as("member"), "anything/else")));
});

const M = (id) => `circles/${C}/messages/${id}`;
const msg = (over = {}) => ({ authorUid: "member", displayName: "M", kind: "text", text: "hi", createdAt: serverTimestamp(), deleted: false, ...over });

test("chat: members only read; only members write; author == uid; time and size checked", async () => {
  await assertSucceeds(getDocs(collection(as("member"), `circles/${C}/messages`)));
  await assertFails(getDocs(collection(as("stranger"), `circles/${C}/messages`)));
  await assertFails(getDoc(doc(anon(), M("m1"))));
  await assertSucceeds(setDoc(doc(as("member"), M("n1")), msg()));
  await assertFails(setDoc(doc(as("stranger"), M("n2")), msg({ authorUid: "stranger" })));
  await assertFails(setDoc(doc(as("member"), M("n3")), msg({ authorUid: "admin" })));
  await assertFails(setDoc(doc(as("member"), M("n4")), msg({ createdAt: new Date("2020-01-01") })));
  await assertFails(setDoc(doc(as("member"), M("n5")), msg({ text: "" })));
  await assertFails(setDoc(doc(as("member"), M("n6")), msg({ text: "x".repeat(2001) })));
  await assertSucceeds(setDoc(doc(as("member"), M("n7")), msg({ text: "x".repeat(2000) })));
  await assertFails(setDoc(doc(as("member"), M("n8")), msg({ role: "admin" })));
  await assertFails(setDoc(doc(as("member"), M("n9")), msg({ deleted: true })));
  await assertFails(setDoc(doc(as("member"), M("n10")), msg({ displayName: "x".repeat(41) })));
});

test("chat: mentions (at most 20) and forwardedFrom (at most 64) on text and reply messages only", async () => {
  await assertSucceeds(setDoc(doc(as("member"), M("mn1")), msg({ mentions: ["admin", "owner"] })));
  await assertSucceeds(setDoc(doc(as("member"), M("mn2")), msg({ kind: "reply", replyTo: "m1", mentions: ["admin"] })));
  await assertSucceeds(setDoc(doc(as("member"), M("mn3")), msg({ forwardedFrom: "m1" })));
  await assertSucceeds(setDoc(doc(as("member"), M("mn4")), msg({ forwardedFrom: "x".repeat(64) })));
  await assertFails(setDoc(doc(as("member"), M("mn5")), msg({ mentions: Array.from({ length: 21 }, (_, i) => `u${i}`) })));
  await assertFails(setDoc(doc(as("member"), M("mn6")), msg({ mentions: "admin" })));
  await assertFails(setDoc(doc(as("member"), M("mn7")), msg({ forwardedFrom: "x".repeat(65) })));
  await assertFails(setDoc(doc(as("member"), M("mn8")), msg({ forwardedFrom: "" })));
  await assertFails(setDoc(doc(as("member"), M("mn9")), msg({ forwardedFrom: 42 })));
  // The card itself is valid (templateId, text), so these fail only because of mentions / forwardedFrom on a card.
  const card = { templateId: "x", text: "y", mood: "z" };
  await assertSucceeds(setDoc(doc(as("member"), M("mnc0")), msg({ kind: "card", text: "", card })));
  await assertFails(setDoc(doc(as("member"), M("mn10")), msg({ kind: "card", text: "", card, mentions: ["admin"] })));
  await assertFails(setDoc(doc(as("member"), M("mn11")), msg({ kind: "card", text: "", card, forwardedFrom: "m1" })));
});

test("chat: Worker-only kinds (poll, celebration, chain) cannot be forged by clients", async () => {
  for (const kind of ["poll", "celebration", "chain", "system"]) {
    await assertFails(setDoc(doc(as("member"), M("f" + kind)), msg({ kind, pollId: "pl1" })));
  }
  await assertFails(setDoc(doc(as("owner"), M("fowner")), msg({ authorUid: "owner", kind: "poll" })));
});

test("chat: replies must point at an existing message; cards must be well-formed", async () => {
  await assertSucceeds(setDoc(doc(as("member"), M("r1")), msg({ kind: "reply", replyTo: "m1" })));
  await assertFails(setDoc(doc(as("member"), M("r2")), msg({ kind: "reply", replyTo: "ghost" })));
  await assertFails(setDoc(doc(as("member"), M("r3")), msg({ kind: "reply" })));
  await assertFails(setDoc(doc(as("member"), M("r4")), msg({ replyTo: "m1" }))); // replyTo only on kind reply
  const card = { templateId: "dawn", text: "Be still", mood: "calm" };
  await assertSucceeds(setDoc(doc(as("member"), M("c1")), msg({ kind: "card", text: "", card })));
  await assertFails(setDoc(doc(as("member"), M("c2")), msg({ kind: "card", text: "" })));
  await assertFails(setDoc(doc(as("member"), M("c3")), msg({ kind: "card", text: "", card: { ...card, extra: 1 } })));
  await assertFails(setDoc(doc(as("member"), M("c4")), msg({ kind: "card", text: "", card: { templateId: "dawn", text: "x".repeat(601) } })));
  await assertFails(setDoc(doc(as("member"), M("c5")), msg({ card }))); // card on a text message
  // Create-studio cards carry a verse reference and its words
  const studio = { templateId: "create:dawn", text: "Be still", mood: "peaceful", verseRef: "Psalm 46:10 · NIV", verseText: "Be still, and know that I am God." };
  await assertSucceeds(setDoc(doc(as("member"), M("c6")), msg({ kind: "card", text: "", card: studio })));
  await assertFails(setDoc(doc(as("member"), M("c7")), msg({ kind: "card", text: "", card: { ...studio, verseRef: "x".repeat(65) } })));
  await assertFails(setDoc(doc(as("member"), M("c8")), msg({ kind: "card", text: "", card: { ...studio, verseText: "x".repeat(601) } })));
});

test("chat: edit own text only; soft-delete own; admins and moderators soft-delete any; clears attachment; no hard delete", async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `circles/${C}/members/mod`), { role: "moderator", displayName: "Mod" });
    await setDoc(doc(db, `circles/${C}/messages/matt`), { authorUid: "member", displayName: "M", kind: "image", text: "pic", attachment: { path: `circles/${C}/media/x`, mime: "image/jpeg", bytes: 10 }, createdAt: new Date(), deleted: false });
    await setDoc(doc(db, `circles/${C}/posts/${P}/comments/cm_mod`), { authorUid: "member", body: "spam", createdAt: new Date() });
  });
  await assertSucceeds(updateDoc(doc(as("member"), M("m1")), { text: "edited", editedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as("member"), M("m1")), { text: "edited" })); // editedAt required
  await assertFails(updateDoc(doc(as("member"), M("m1")), { text: "", editedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as("member"), M("m1")), { authorUid: "admin", text: "x", editedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as("admin"), M("m1")), { text: "admin edit", editedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as("stranger"), M("m1")), { deleted: true, text: "" }));
  await assertFails(updateDoc(doc(as("member"), M("mp")), { deleted: true, text: "" })); // not theirs
  await assertFails(updateDoc(doc(as("member"), M("m1")), { deleted: true, text: "still here" }));
  await assertSucceeds(updateDoc(doc(as("admin"), M("m1")), { deleted: true, text: "" }));
  await assertSucceeds(updateDoc(doc(as("mod"), M("matt")), { deleted: true, text: "", attachment: null }));
  await assertSucceeds(deleteDoc(doc(as("mod"), `circles/${C}/posts/${P}/comments/cm_mod`)));
  await assertFails(updateDoc(doc(as("member"), M("m1")), { text: "zombie", editedAt: serverTimestamp() })); // deleted: no edits
  await assertSucceeds(updateDoc(doc(as("owner"), M("mp")), { deleted: true, text: "" }));
  await assertFails(deleteDoc(doc(as("owner"), M("mp"))));
  await assertFails(deleteDoc(doc(as("member"), M("m1"))));
});

test("chat reactions: one per member (doc id == uid), allowed emoji, readable by members", async () => {
  const r = (id, uid) => doc(as(id), `${M("m1")}/reactions/${uid}`);
  await assertSucceeds(setDoc(r("member", "member"), { authorUid: "member", emoji: "🙏", createdAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(r("member", "member"), { emoji: "❤️" }));
  await assertFails(setDoc(r("member", "admin"), { authorUid: "admin", emoji: "🙏", createdAt: serverTimestamp() }));
  await assertFails(setDoc(r("admin", "admin"), { authorUid: "member", emoji: "🙏", createdAt: serverTimestamp() }));
  await assertFails(setDoc(r("admin", "admin"), { authorUid: "admin", emoji: "💩", createdAt: serverTimestamp() }));
  await assertFails(setDoc(r("stranger", "stranger"), { authorUid: "stranger", emoji: "🙏", createdAt: serverTimestamp() }));
  await assertSucceeds(getDocs(collection(as("owner"), `${M("m1")}/reactions`)));
  await assertFails(getDocs(collection(as("stranger"), `${M("m1")}/reactions`)));
  await assertFails(deleteDoc(r("admin", "member")));
  await assertSucceeds(deleteDoc(r("member", "member")));
  await env.withSecurityRulesDisabled((c) => updateDoc(doc(c.firestore(), M("m1")), { deleted: true, text: "" }));
  await assertFails(setDoc(r("admin", "admin"), { authorUid: "admin", emoji: "🙏", createdAt: serverTimestamp() })); // deleted message
});

test("poll votes: doc id == uid, open polls only, valid options, single vs multi, no forged polls", async () => {
  const v = (poll, uid, as_ = uid) => doc(as(as_), `circles/${C}/polls/${poll}/votes/${uid}`);
  const vote = (choices, uid = "member") => ({ authorUid: uid, choices, updatedAt: serverTimestamp() });
  await assertSucceeds(setDoc(v("pl1", "member"), vote(["o1"])));
  await assertSucceeds(setDoc(v("pl1", "member"), vote(["o2"]))); // change vote
  await assertFails(setDoc(v("pl1", "member"), vote(["o0", "o1"]))); // single choice
  await assertFails(setDoc(v("pl1", "admin", "member"), vote(["o0"], "admin"))); // someone else's doc
  await assertFails(setDoc(v("pl1", "admin"), vote(["o0"], "member"))); // spoofed authorUid
  await assertFails(setDoc(v("pl1", "admin"), vote(["o9"], "admin"))); // not an option
  await assertFails(setDoc(v("pl1", "admin"), vote([], "admin")));
  await assertFails(setDoc(v("pl1", "stranger"), vote(["o0"], "stranger")));
  await assertFails(setDoc(v("plc", "member"), vote(["o0"]))); // closed
  await assertFails(setDoc(v("nope", "member"), vote(["o0"]))); // no such poll
  await assertSucceeds(setDoc(v("plm", "member"), vote(["o0", "o2"]))); // multi
  await assertFails(setDoc(v("plm", "admin"), vote(["o0", "o0"], "admin"))); // duplicate choices
  await assertFails(setDoc(v("plm", "owner"), { ...vote(["o0"], "owner"), extra: 1 }));
  await assertSucceeds(getDocs(collection(as("owner"), `circles/${C}/polls/plm/votes`)));
  await assertFails(getDocs(collection(as("stranger"), `circles/${C}/polls/plm/votes`)));
  await assertFails(setDoc(doc(as("admin"), `circles/${C}/polls/new`), { question: "x", optionIds: ["o0"], closed: false })); // polls are Worker-made
  await assertFails(updateDoc(doc(as("owner"), `circles/${C}/polls/pl1`), { closed: true }));
});

test("prayer chain slots: valid hour, open chain, claim once, release own, Worker-only chains", async () => {
  const s = (chain, hour, uid) => doc(as(uid), `circles/${C}/chains/${chain}/slots/${hour}`);
  const claim = (uid) => ({ authorUid: uid, displayName: uid, createdAt: serverTimestamp() });
  await assertSucceeds(setDoc(s("ch1", "6", "member"), claim("member")));
  await assertFails(setDoc(s("ch1", "6", "owner"), claim("owner"))); // already claimed (update denied)
  await assertFails(setDoc(s("ch1", "5", "member"), claim("member"))); // taken by admin
  await assertFails(setDoc(s("ch1", "24", "member"), claim("member"))); // bad hour
  await assertFails(setDoc(s("ch1", "07", "member"), claim("member")));
  await assertFails(setDoc(s("ch1", "8", "member"), claim("owner"))); // spoof
  await assertFails(setDoc(s("ch1", "9", "stranger"), claim("stranger")));
  await assertFails(setDoc(s("old", "1", "member"), claim("member"))); // chain ended
  await assertSucceeds(getDocs(collection(as("member"), `circles/${C}/chains/ch1/slots`)));
  await assertFails(getDocs(collection(as("stranger"), `circles/${C}/chains/ch1/slots`)));
  await assertFails(deleteDoc(s("ch1", "5", "member"))); // someone else's
  await assertSucceeds(deleteDoc(s("ch1", "6", "member")));
  await assertSucceeds(deleteDoc(s("ch1", "5", "owner"))); // admin clears
  await assertFails(setDoc(doc(as("owner"), `circles/${C}/chains/mine`), { title: "x", endsAt: new Date() }));
});

test("events: members read events and RSVPs; outsiders cannot; clients cannot write either", async () => {
  await env.withSecurityRulesDisabled(async (c) => {
    const db = c.firestore();
    await setDoc(doc(db, `circles/${C}/events/ev1`), { title: "Breakfast", status: "scheduled", startsAt: 1, endsAt: 2 });
    await setDoc(doc(db, `circles/${C}/events/ev1/rsvps/member`), { status: "going" });
  });
  await assertSucceeds(getDoc(doc(as("member"), `circles/${C}/events/ev1`)));
  await assertSucceeds(getDoc(doc(as("member"), `circles/${C}/events/ev1/rsvps/member`)));
  await assertFails(getDoc(doc(as("stranger"), `circles/${C}/events/ev1`)));
  await assertFails(setDoc(doc(as("member"), `circles/${C}/events/ev2`), { title: "Forged", status: "scheduled" }));
  await assertFails(updateDoc(doc(as("admin"), `circles/${C}/events/ev1`), { status: "cancelled" }));
  await assertFails(setDoc(doc(as("member"), `circles/${C}/events/ev1/rsvps/member`), { status: "going" }));
});

test("join requests: admins and the owner can read them; members, outsiders and every client write are refused", async () => {
  await env.withSecurityRulesDisabled((c) => setDoc(doc(c.firestore(), `circles/${C}/joinRequests/ann`), { displayName: "Ann" }));
  await assertSucceeds(getDoc(doc(as("admin"), `circles/${C}/joinRequests/ann`)));
  await assertSucceeds(getDocs(collection(as("admin"), `circles/${C}/joinRequests`)));
  await assertSucceeds(getDoc(doc(as("owner"), `circles/${C}/joinRequests/ann`)));
  await assertSucceeds(getDocs(collection(as("owner"), `circles/${C}/joinRequests`)));
  await assertFails(getDoc(doc(as("member"), `circles/${C}/joinRequests/ann`)));
  await assertFails(getDocs(collection(as("member"), `circles/${C}/joinRequests`)));
  await assertFails(getDocs(collection(as("stranger"), `circles/${C}/joinRequests`)));
  await assertFails(setDoc(doc(as("member"), `circles/${C}/joinRequests/member`), { displayName: "M" }));
  await assertFails(setDoc(doc(as("admin"), `circles/${C}/joinRequests/ann`), { displayName: "Changed" }));
  await assertFails(deleteDoc(doc(as("admin"), `circles/${C}/joinRequests/ann`)));
});

test("attachment messages are Worker-only: clients cannot create image, voice or file messages, or add an attachment", async () => {
  await assertFails(setDoc(doc(as("member"), M("att1")), msg({ kind: "image", text: "", attachment: { path: `circles/${C}/media/x`, mime: "image/jpeg", bytes: 10 } })));
  await assertFails(setDoc(doc(as("member"), M("att2")), msg({ kind: "voice", text: "", attachment: { path: `circles/${C}/media/x`, mime: "audio/mp4", bytes: 10 } })));
  await assertFails(setDoc(doc(as("member"), M("att3")), msg({ kind: "file", text: "", attachment: { path: `circles/${C}/media/x`, mime: "application/pdf", bytes: 10 } })));
  await assertFails(setDoc(doc(as("member"), M("att4")), msg({ attachment: { path: `circles/${C}/media/x`, mime: "image/jpeg", bytes: 10 } })));
  await assertSucceeds(setDoc(doc(as("member"), M("att5")), msg({ text: "plain text still works" })));
});

test("read receipts: a member sets only their own lastReadAt, to the server time", async () => {
  await assertSucceeds(updateDoc(doc(as("member"), `circles/${C}/members/member`), { lastReadAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as("member"), `circles/${C}/members/admin`), { lastReadAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as("member"), `circles/${C}/members/member`), { lastReadAt: serverTimestamp(), role: "admin" }));
  await assertFails(updateDoc(doc(as("member"), `circles/${C}/members/member`), { lastReadAt: new Date("2020-01-01") }));
  await assertFails(updateDoc(doc(as("stranger"), `circles/${C}/members/member`), { lastReadAt: serverTimestamp() }));
  await assertFails(setDoc(doc(as("member"), `circles/${C}/members/newbie`), { role: "member", lastReadAt: serverTimestamp() }));
});

test("read cursors: a member moves their own chat and feed cursors forward, never into the future or back", async () => {
  const me = () => doc(as("member"), `circles/${C}/members/member`);
  const t = (ms) => Timestamp.fromMillis(ms);
  const now = Date.now();
  await assertSucceeds(updateDoc(me(), { readChatAt: t(now - 60_000), readFeedAt: t(now - 120_000) }));
  await assertSucceeds(updateDoc(me(), { readChatAt: t(now - 30_000), feedSeen: ["p1", "p2"] }));
  await assertSucceeds(updateDoc(me(), { lastReadAt: serverTimestamp(), readChatAt: t(now - 10_000) }));
  await assertFails(updateDoc(me(), { readChatAt: t(now - 50_000) }));                 // moving back
  await assertFails(updateDoc(me(), { readFeedAt: t(now + 3_600_000) }));              // in the future
  await assertFails(updateDoc(me(), { readFeedAt: "yesterday" }));                    // not a time
  await assertFails(updateDoc(me(), { feedSeen: Array.from({ length: 61 }, (_, i) => `p${i}`) }));
  await assertFails(updateDoc(me(), { feedSeen: "p1" }));
  await assertFails(updateDoc(me(), { readChatAt: t(now - 5_000), muted: true }));      // mute goes through the Worker
  await assertFails(updateDoc(doc(as("member"), `circles/${C}/members/admin`), { readChatAt: t(now - 5_000) }));
  await assertFails(updateDoc(doc(as("stranger"), `circles/${C}/members/member`), { readChatAt: t(now - 5_000) }));
});

test("notification settings on the user doc are Worker-only", async () => {
  await assertFails(updateDoc(doc(as("member"), "users/member"), { notify: { enabled: false } }));
});

test("typing: members write only their own short-lived doc; name and expiry are capped", async () => {
  const typing = (uid) => doc(as(uid), `circles/${C}/typing/${uid}`);
  const now = () => Timestamp.fromMillis(Date.now() + 10_000);
  await assertSucceeds(setDoc(typing("member"), { displayName: "M", updatedAt: serverTimestamp(), expiresAt: now() }));
  await assertFails(setDoc(doc(as("member"), `circles/${C}/typing/admin`), { displayName: "A", updatedAt: serverTimestamp(), expiresAt: now() }));
  await assertFails(setDoc(typing("member"), { displayName: "x".repeat(41), updatedAt: serverTimestamp(), expiresAt: now() }));
  await assertFails(setDoc(typing("member"), { displayName: "M", updatedAt: serverTimestamp(), expiresAt: Timestamp.fromMillis(Date.now() + 120_000) }));
  await assertFails(setDoc(typing("member"), { displayName: "M", updatedAt: new Date("2020-01-01"), expiresAt: now() }));
  await assertFails(setDoc(typing("member"), { displayName: "M", updatedAt: serverTimestamp(), expiresAt: now(), role: "admin" }));
  await assertFails(setDoc(typing("stranger"), { displayName: "S", updatedAt: serverTimestamp(), expiresAt: now() }));
  await assertSucceeds(getDocs(collection(as("member"), `circles/${C}/typing`)));
  await assertFails(getDocs(collection(as("stranger"), `circles/${C}/typing`)));
  await assertSucceeds(deleteDoc(typing("member")));
  await assertFails(deleteDoc(doc(as("member"), `circles/${C}/typing/admin`)));
});

test("poll votes: a poll past its closesAt refuses votes; one still open accepts them", async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `circles/${C}/polls/plpast`), { question: "Late?", optionIds: ["o0", "o1"], multi: false, closed: false, closesAt: Date.now() - 60_000 });
    await setDoc(doc(db, `circles/${C}/polls/plfuture`), { question: "Soon?", optionIds: ["o0", "o1"], multi: false, closed: false, closesAt: Date.now() + 3_600_000 });
  });
  const vote = (uid) => ({ authorUid: uid, choices: ["o0"], updatedAt: serverTimestamp() });
  await assertFails(setDoc(doc(as("member"), `circles/${C}/polls/plpast/votes/member`), vote("member")));
  await assertSucceeds(setDoc(doc(as("member"), `circles/${C}/polls/plfuture/votes/member`), vote("member")));
});

test("external flag: a member cannot set or change it on their own member doc; only the Worker writes it", async () => {
  await assertFails(updateDoc(doc(as("member"), `circles/${C}/members/member`), { external: true }));
  await assertFails(updateDoc(doc(as("member"), `circles/${C}/members/member`), { lastReadAt: serverTimestamp(), external: true }));
  await assertFails(updateDoc(doc(as("admin"), `circles/${C}/members/admin`), { external: true }));
  await assertFails(setDoc(doc(as("member"), `circles/${C}/members/newbie`), { role: "member", external: true }));
  await assertSucceeds(getDoc(doc(as("member"), `circles/${C}/members/admin`)));
});
