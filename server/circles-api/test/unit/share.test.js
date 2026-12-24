import test from "node:test";
import assert from "node:assert/strict";
import { HANDLERS } from "../../src/handlers.js";
import { uploadMedia, sniffMime } from "../../src/media.js";
import { cleanShare } from "../../src/logic.js";
import { FakeDb, FakeKv, FakeFcm, FakeR2, makeCtx } from "./fakes.js";

const NOW = new Date("2026-10-09T14:03:22Z");
function world() {
  const db = new FakeDb(), kv = new FakeKv(), fcm = new FakeFcm(), r2 = new FakeR2();
  const call = async (uid, name, body) => {
    const { ctx, flush } = makeCtx(db, kv, fcm, uid, body, { env: { NOTIFY_MAX: "30", MEDIA: r2 }, now: NOW });
    const r = await HANDLERS[name](ctx); await flush(); return r;
  };
  const err = (uid, name, body) => call(uid, name, body).then(() => assert.fail("expected error"), (e) => e);
  return { db, kv, fcm, r2, call, err };
}
async function circle(W, template = "small_group", space) {
  const { circleId } = await W.call("owner", "createCircle", { name: "Cell", template, ...(space ? { space } : {}), displayName: "Olive", requestId: crypto.randomUUID() });
  return circleId;
}
const json = (o) => new TextEncoder().encode(JSON.stringify(o));
const m4a = () => new Uint8Array([0, 0, 0, 0x20, ...new TextEncoder().encode("ftyp"), ...Array(56).fill(1)]);
async function upload(W, circleId, kind, mime, data) {
  const t = await W.call("owner", "createUploadTicket", { circleId, kind, mime, bytes: data.byteLength });
  const req = new Request(`https://x/v1/media/upload/${t.ticketId}`, { method: "PUT", headers: { "Content-Type": mime }, body: data });
  return (await uploadMedia({ env: { MEDIA: W.r2 }, db: W.db, kv: W.kv, uid: "owner", now: NOW, request: req }, t.ticketId)).path;
}
const devotional = { kind: "devotional", title: "Rest that is given", summary: "Matthew 11:28-30", minutes: 6, voice: true };

test("sniff: JSON is an object, with or without a byte order mark", () => {
  assert.equal(sniffMime(json({ a: 1 }), "application/json"), true);
  assert.equal(sniffMime(new Uint8Array([0xef, 0xbb, 0xbf, 0x20, 0x7b, 0x7d]), "application/json"), true);
  assert.equal(sniffMime(new TextEncoder().encode("[1,2]"), "application/json"), false);
  assert.equal(sniffMime(new TextEncoder().encode("%PDF-"), "application/json"), false);
});

test("share card: kinds and lengths are checked", () => {
  assert.throws(() => cleanShare({ kind: "journal", title: "x" }), /kind/);
  assert.throws(() => cleanShare({ kind: "note", title: "" }), /short/);
  assert.equal(cleanShare({ kind: "note", title: "Notes", extra: "dropped" }).extra, undefined);
});

test("a devotional is shared with its words and its recording, in any faith circle, whatever its post types", async () => {
  const W = world();
  const id = await circle(W, "prayer_partners");
  const file = await upload(W, id, "share", "application/json", json({ v: 1, kind: "devotional", title: "Rest" }));
  const rec = await upload(W, id, "voice", "audio/mp4", m4a());
  const { postId } = await W.call("owner", "createPost", {
    circleId: id, type: "shared", body: "For anyone running on empty", anonymous: false, meta: { share: devotional },
    attachments: [{ path: file }, { path: rec, durationMs: 360000 }],
  });
  const post = W.db.dump(`circles/${id}/posts/${postId}`);
  assert.equal(post.type, "shared");
  assert.equal(post.meta.share.kind, "devotional");
  assert.deepEqual(post.attachments.map((a) => a.kind).sort(), ["share", "voice"]);
});

test("a shared post needs exactly one shared file; other posts can't carry one", async () => {
  const W = world();
  const id = await circle(W);
  const file = await upload(W, id, "share", "application/json", json({ v: 1 }));
  assert.equal((await W.err("owner", "createPost", { circleId: id, type: "shared", body: "x", anonymous: false, meta: { share: devotional } })).code, "bad_request");
  assert.equal((await W.err("owner", "createPost", { circleId: id, type: "testimony", body: "x", anonymous: false, attachments: [{ path: file }] })).code, "bad_request");
  assert.equal((await W.err("owner", "createPost", { circleId: id, type: "shared", body: "x", anonymous: false, attachments: [{ path: file }] })).code, "bad_request");
});

test("what can be shared depends on the kind of circle", async () => {
  const W = world();
  const work = await circle(W, "project_team", "work");
  const file = await upload(W, work, "share", "application/json", json({ v: 1 }));
  const e = await W.err("owner", "createPost", { circleId: work, type: "shared", body: "x", anonymous: false, meta: { share: devotional }, attachments: [{ path: file }] });
  assert.equal(e.code, "type_not_allowed");
  const file2 = await upload(W, work, "share", "application/json", json({ v: 1 }));
  const ok = await W.call("owner", "createPost", { circleId: work, type: "shared", body: "Sprint review", anonymous: false, meta: { share: { kind: "meeting", title: "Sprint review", count: 3 } }, attachments: [{ path: file2 }] });
  assert.ok(ok.postId);
});

test("sharing in chat goes through sendMessage with the share kind", async () => {
  const W = world();
  const id = await circle(W);
  const file = await upload(W, id, "share", "application/json", json({ v: 1, kind: "note" }));
  const { messageId } = await W.call("owner", "sendMessage", { circleId: id, kind: "share", uploadPath: file, text: "Notes from today" });
  const m = W.db.dump(`circles/${id}/messages/${messageId}`);
  assert.equal(m.kind, "share");
  assert.equal(m.attachment.mime, "application/json");
});

test("a sermon is shared in a faith circle and in a family circle, not in a work circle", async () => {
  const sermon = { kind: "sermon", title: "Whose house you are in", summary: "Psalm 27:4", count: 3 };
  for (const [template, ok] of [["small_group", true], ["family", true], ["project_team", false]]) {
    const W = world();
    const id = await circle(W, template);
    const file = await upload(W, id, "share", "application/json", json({ v: 1, kind: "sermon", title: "Whose house you are in" }));
    const body = { circleId: id, type: "shared", body: "", anonymous: false, meta: { share: sermon }, attachments: [{ path: file }] };
    if (ok) {
      const { postId } = await W.call("owner", "createPost", body);
      assert.equal(W.db.dump(`circles/${id}/posts/${postId}`).meta.share.kind, "sermon");
    } else {
      assert.equal((await W.err("owner", "createPost", body)).code, "type_not_allowed");
    }
  }
});
