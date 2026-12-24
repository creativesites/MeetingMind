// Endpoint handlers. Every handler: (ctx) => result object. ctx = { env, db, fcm, kv, uid, ip, now, body, defer }.
import { ApiError } from "./errors.js";
import { FirestoreError, w } from "./firestore.js";
import { hmacHex } from "./crypto.js";
import { parseServiceAccount } from "./google.js";
import { deliver, circleMembers } from "./deliver.js";
import { applyGlobalPatch, applyCirclePatch, forgetCircle, normalizePrefs } from "./notify.js";
import { hit, check, record } from "./ratelimit.js";
import { createUploadTicket, sendMessage, deleteMedia, checkPostAttachments, checkCover, avatarField, removeAvatar } from "./media.js";
import { registerDevice } from "./devices.js";
import { ensureSteward } from "./stewards.js";
import {
  LIMITS, RATE, REACTIONS, POST_TYPES, TEMPLATES, validId, cleanText, cleanVerseRef, normalizeSettings,
  generateCode, extractCodes, CHAT, shapePoll, shapeCelebration, clampInvite, joinDecision, canInvite, isAdmin, canModerate, shapePost, publishFromPending, assertNoAuthorLeak,
  cleanTitle, cleanEvent, RSVP_STATES, DECISION_STATUSES, cleanBringList, isWorkCircle, SHARE_KINDS_BY_SPACE,
} from "./logic.js";

const C = (id) => `circles/${id}`;
const forbidden = () => new ApiError(403, "not_a_member", "You're not a member of this circle.");
const notFound = (what = "That") => new ApiError(404, "not_found", `${what} wasn't found.`);
const bad = (code, msg) => new ApiError(400, code, msg);

function newId() {
  const A = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
  const b = crypto.getRandomValues(new Uint8Array(40));
  let s = ""; for (const x of b) { if (x < 248 && s.length < 20) s += A[x % 62]; }
  return s.length === 20 ? s : newId();
}
const name = (v) => cleanText(v ?? "Member", "displayName", { max: 40 });
// Merge, not replace: userMeta may hold other fields (for example push tokens), so only the quota fields are written.
const userMetaWrite = (uid, data) => w.update(`userMeta/${uid}`, data, { mustExist: false });
const str = (b, k) => validId(b[k], k);

async function load(ctx, circleId) {
  const [circle, member] = await ctx.db.batchGet([C(circleId), `${C(circleId)}/members/${ctx.uid}`]);
  if (!circle || !member || circle.data.closed) throw forbidden();
  return { circle: circle.data, member: member.data };
}
async function livePost(ctx, circleId, postId) {
  const p = await ctx.db.get(`${C(circleId)}/posts/${postId}`);
  if (!p || p.data.deleted) throw notFound("That post");
  return p.data;
}
async function requireAuthor(ctx, circleId, postId) {
  const a = await ctx.db.get(`${C(circleId)}/postAuthors/${postId}`);
  // Same answer whether the post doesn't exist or isn't yours.
  if (!a || a.data.authorUid !== ctx.uid) throw new ApiError(403, "forbidden", "Only the author can do that.");
  return a.data;
}
/**
 * Pushes to every member but [excludeUid], each checked against their own settings first. [cat] is the category;
 * [relations] (uid -> category) lifts some people to mentions or replies. [thread] groups bursts per person.
 */
async function notifyMembers(ctx, circleId, excludeUid, message, { cat = "posts", relations = null, thread = null, tag = null, groupRelations = false } = {}) {
  const members = await circleMembers(ctx.db, circleId, excludeUid);
  return deliver({
    db: ctx.db, fcm: ctx.fcm, kv: ctx.kv, env: ctx.env, circleId, title: message.title, nowMs: ctx.now.getTime(),
    recipients: members.map((m) => {
      const rel = relations?.get(m.uid);
      return { uid: m.uid, legacyMuted: m.legacyMuted, cat: rel || cat, thread: rel && !groupRelations ? null : thread };
    }),
    build: (c, waiting, uid) => (typeof message.build === "function" ? message.build(c, waiting, uid) : { body: message.body, data: message.data, tag: tag || message.tag || null }),
  });
}
/** Owners and admins only, as "important". */
async function notifyAdmins(ctx, circleId, message) {
  const ms = await ctx.db.query({ parent: C(circleId), collection: "members", where: [["role", "in", ["owner", "admin"]]], limit: 50 });
  return notifyUsers(ctx, circleId, ms.map((m) => m.id), "important", message);
}
/** Named people in a circle (still members), all in one category. */
async function notifyUsers(ctx, circleId, uids, cat, message) {
  const want = new Set(uids);
  const members = (await circleMembers(ctx.db, circleId, null)).filter((m) => want.has(m.uid));
  return deliver({
    db: ctx.db, fcm: ctx.fcm, kv: ctx.kv, env: ctx.env, circleId, title: message.title, nowMs: ctx.now.getTime(),
    recipients: members.map((m) => ({ uid: m.uid, legacyMuted: m.legacyMuted, cat })),
    build: () => ({ body: message.body, data: message.data, tag: message.tag || null }),
  });
}

const SHARE_LABEL = { devotional: "a devotional", sermon: "a sermon", prayer: "a prayer request", plan: "a reading plan", verse: "a verse", meeting: "a meeting", cards: "practice cards", lesson: "a lesson", note: "a note" };
function postNotificationBody(post) {
  if (post.anonymous) return "Someone shared a prayer request";
  const who = post.authorName || "Someone";
  switch (post.type) {
    case "testimony": return `${who} shared a testimony`;
    case "prayer": return `${who} shared a prayer request`;
    case "devotional": return `${who} shared a devotional`;
    case "encouragement": return `${who} shared a word of encouragement`;
    case "study": return `${who} shared a study note`;
    case "announcement": return `${who} posted an announcement`;
    case "verse": return post.verseRef ? `${who} shared ${post.verseRef}` : `${who} shared a scripture verse`;
    case "task": return `${who} added a task`;
    case "decision": return `${who} logged a decision`;
    case "brief": return `${who} shared a brief`;
    case "standup": return `${who} posted an update`;
    case "blocker": return `${who} flagged a blocker`;
    case "shared": return `${who} shared ${SHARE_LABEL[post.meta?.share?.kind] || "something"}`;
    default: return `${who} shared something new`;
  }
}

const postMsg = (circleName, post, id, circleId) => ({
  title: circleName,
  body: postNotificationBody(post),
  data: { kind: "post", circleId, postId: id },
  // One notification per post: its comments replace it, and the app clears it once the post has been seen.
  tag: `post_${id}`,
});

// ---------- circles ----------
const SPACE_BY_TEMPLATE = {
  project_team: "work",
  client_engagement: "work",
  exec_board: "work",
  department: "work",
  custom_work: "work",
  study_group: "learning",
  course_cohort: "learning",
  exam_prep_room: "learning",
  custom_learning: "learning",
  friends_group: "general",
  community_club: "general",
  book_club: "general",
  custom_general: "general",
};

async function createCircle(ctx) {
  const b = ctx.body;
  const template = typeof b.template === "string" ? b.template : "";
  if (!TEMPLATES[template]) throw new ApiError(400, "bad_request", "Unknown template");
  const rawSpace = typeof b.space === "string" ? b.space.trim().toLowerCase() : "";
  const mappedSpace = rawSpace === "community" ? "general" : rawSpace;
  const space = (mappedSpace === "work" || mappedSpace === "learning" || mappedSpace === "general" || mappedSpace === "faith")
    ? mappedSpace
    : (SPACE_BY_TEMPLATE[template] || "faith");
  const nm = cleanText(b.name, "name", { max: LIMITS.nameMax });
  const defaultVocab = space === "work" ? "Team" : space === "learning" ? "Study group" : space === "general" ? "Group" : "Circle";
  const vocab = cleanText(b.vocab, "vocab", { min: 0, max: 40, optional: true }) ?? defaultVocab;
  const settings = normalizeSettings(b.settings, template, space);
  const description = cleanText(b.description, "description", { min: 0, max: LIMITS.descriptionMax, optional: true }) ?? "";
  const displayName = name(b.displayName);
  // Older app builds do not send a key yet; keep them working, while newer builds
  // reuse a stable key across retries to make the create operation idempotent.
  const requestId = b.requestId == null ? crypto.randomUUID()
    : typeof b.requestId === "string" && /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(b.requestId)
      ? b.requestId.toLowerCase() : null;
  if (!requestId) throw new ApiError(400, "bad_request", "A valid request ID is required.");
  const idempotencyPath = `userMeta/${ctx.uid}/circleCreateRequests/${requestId}`;
  const prior = await ctx.db.get(idempotencyPath);
  if (prior?.data.circleId) return { circleId: prior.data.circleId };
  // Checked before the write, counted only after it succeeds: a failed attempt must not use up the hourly allowance.
  const rateKey = `rl:createCircle:${ctx.uid}`;
  await check(ctx.kv, rateKey, RATE.createCircle);
  const id = newId();
  let resultId = id;
  await ctx.db.runTx(async (tx) => {
    const priorRequest = await tx.get(idempotencyPath);
    if (priorRequest?.data.circleId) { resultId = priorRequest.data.circleId; return []; }
    const meta = await tx.get(`userMeta/${ctx.uid}`);
    const n = meta?.data.circleCount || 0;
    if (n >= LIMITS.circlesPerUser) throw new ApiError(409, "too_many_circles", "You're in the maximum of 10 circles. Leave one to create another.");
    return [
      w.create(C(id), { name: nm, template, space, vocab, description, settings, ownerUid: ctx.uid, memberCount: 1, orgId: null, closed: false, createdAt: ctx.now }),
      w.create(`${C(id)}/members/${ctx.uid}`, { role: "owner", displayName, joinedAt: ctx.now, muted: false, ...avatarField(meta) }),
      userMetaWrite(ctx.uid, { circleCount: n + 1, circleIds: [...(meta?.data.circleIds || []), id] }),
      w.create(idempotencyPath, { circleId: id, createdAt: ctx.now }),
    ];
  });
  if (resultId === id) await record(ctx.kv, rateKey, RATE.createCircle);
  return { circleId: resultId };
}

async function updateCircle(ctx) {
  const id = str(ctx.body, "circleId");
  const { circle, member } = await load(ctx, id);
  if (!isAdmin(member.role)) throw new ApiError(403, "forbidden", "Only admins can change this.");
  const data = {};
  if (ctx.body.name !== undefined) data.name = cleanText(ctx.body.name, "name", { max: LIMITS.nameMax });
  if (ctx.body.vocab !== undefined) data.vocab = cleanText(ctx.body.vocab, "vocab", { max: 40 });
  if (ctx.body.description !== undefined) data.description = cleanText(ctx.body.description, "description", { min: 0, max: LIMITS.descriptionMax });
  if (ctx.body.coverPath !== undefined) data.coverPath = await checkCover(ctx, id, ctx.body.coverPath ?? null);
  const space = circle.space || circle.settings?.space || "faith";
  if (ctx.body.settings !== undefined) data.settings = normalizeSettings({ ...circle.settings, ...ctx.body.settings }, circle.template, space);
  if (!Object.keys(data).length) throw new ApiError(400, "bad_request", "Nothing to change");
  await ctx.db.commit([w.update(C(id), data)]);
  return {};
}

/** The caller's circle ids (so a fresh install on a linked account can find its circles; rules forbid listing circles). */
async function myCircles(ctx) {
  const meta = await ctx.db.get(`userMeta/${ctx.uid}`);
  const ids = (meta?.data.circleIds || []).slice(0, LIMITS.circlesPerUser);
  const members = ids.length ? await ctx.db.batchGet(ids.map((id) => `${C(id)}/members/${ctx.uid}`)) : [];
  const mine = ids.filter((_, i) => members[i]);
  // Opening Circles is what "active" means for admin succession (stewards.js); written at most every six hours.
  const seen = meta?.data.lastSeenAt;
  const seenMs = seen instanceof Date ? seen.getTime() : seen ? new Date(seen).getTime() : 0;
  if (ctx.now.getTime() - seenMs > 6 * 3_600_000) await ctx.db.commit([userMetaWrite(ctx.uid, { lastSeenAt: ctx.now })]);
  // Every circle keeps someone who can run it. Best effort: a failure here never hides the list.
  for (const id of mine) { try { await ensureSteward(ctx, id); } catch (e) { console.error("steward", e?.message); } }
  return { circleIds: mine };
}

const ROLE_RANK = { owner: 3, admin: 2, member: 1 };

/**
 * Moves the circles of the guest (anonymous) account this phone used before signing in over to the signed-in account.
 * Signing in with a Google account that already exists switches the phone to that account; without this, a circle made
 * before sign-in would stay with the abandoned guest account and vanish from the list. The caller proves it held the
 * guest account with that account's ID token, taken just before switching (valid for an hour). Membership, ownership
 * and the circle list move; the only thing removed is the guest's member record, which the new one replaces.
 */
async function adoptGuestCircles(ctx) {
  const token = ctx.body.guestToken;
  if (typeof token !== "string" || !token) throw new ApiError(400, "bad_request", "Missing guestToken");
  let guest;
  try { guest = await ctx.verifyToken(token); } catch { throw new ApiError(403, "forbidden", "That earlier sign-in couldn't be confirmed."); }
  // A guest is anonymous, or a guest brought back to this phone by registerDevice (a custom token, still no Google).
  const gf = guest?.claims?.firebase || {};
  const isGuest = gf.sign_in_provider === "anonymous" || (gf.sign_in_provider === "custom" && !(gf.identities && gf.identities["google.com"]));
  if (!isGuest) throw new ApiError(403, "forbidden", "Only a guest sign-in can be moved.");
  if (guest.uid === ctx.uid) return { moved: [], skipped: [] };
  await hit(ctx.kv, `rl:adopt:${ctx.uid}`, RATE.createCircle);
  const guestMeta = await ctx.db.get(`userMeta/${guest.uid}`);
  const ids = (guestMeta?.data.circleIds || []).slice(0, LIMITS.circlesPerUser);
  const moved = new Set();
  const skipped = new Set();
  for (const id of ids) {
    await ctx.db.runTx(async (tx) => {
      moved.delete(id); skipped.delete(id);
      const circle = await tx.get(C(id));
      const old = await tx.get(`${C(id)}/members/${guest.uid}`);
      const mine = await tx.get(`${C(id)}/members/${ctx.uid}`);
      const myMeta = await tx.get(`userMeta/${ctx.uid}`);
      const gMeta = await tx.get(`userMeta/${guest.uid}`);
      if (!circle || circle.data.closed || !old) return [];
      const myIds = myMeta?.data.circleIds || [];
      if (!mine && myIds.length >= LIMITS.circlesPerUser) { skipped.add(id); return []; }
      const writes = [w.del(`${C(id)}/members/${guest.uid}`)];
      const circleUpdate = {};
      if (circle.data.ownerUid === guest.uid) circleUpdate.ownerUid = ctx.uid;
      if (mine) {
        // Already a member: keep the stronger role, and the circle has one member fewer.
        if ((ROLE_RANK[old.data.role] || 0) > (ROLE_RANK[mine.data.role] || 0)) writes.push(w.update(`${C(id)}/members/${ctx.uid}`, { role: old.data.role }));
        circleUpdate.memberCount = Math.max(1, (circle.data.memberCount || 1) - 1);
      } else {
        writes.push(w.create(`${C(id)}/members/${ctx.uid}`, { ...old.data, ...avatarField(myMeta) }));
        writes.push(userMetaWrite(ctx.uid, { circleCount: myIds.length + 1, circleIds: [...myIds.filter((x) => x !== id), id] }));
      }
      if (Object.keys(circleUpdate).length) writes.push(w.update(C(id), circleUpdate));
      const gIds = (gMeta?.data.circleIds || []).filter((x) => x !== id);
      writes.push(userMetaWrite(guest.uid, { circleCount: gIds.length, circleIds: gIds }));
      moved.add(id);
      return writes;
    });
  }
  return { moved: [...moved], skipped: [...skipped] };
}

// ---------- invites ----------
async function createInvite(ctx) {
  const id = str(ctx.body, "circleId");
  const { circle, member } = await load(ctx, id);
  if (!canInvite(member.role, circle.settings)) throw new ApiError(403, "forbidden", "Only admins can invite to this circle.");
  const { days, uses } = clampInvite(ctx.body);
  await hit(ctx.kv, `rl:createInvite:${ctx.uid}`, RATE.createInvite);
  const expiresAt = new Date(ctx.now.getTime() + days * 86_400_000);
  const space = circle.space || circle.settings?.space || "faith";
  for (let i = 0; i < 6; i++) {
    const code = generateCode(undefined, space);
    try {
      await ctx.db.commit([w.create(`invites/${code}`, { circleId: id, createdBy: ctx.uid, expiresAt, maxUses: uses, uses: 0, revoked: false, createdAt: ctx.now })]);
      return { code, expiresAt: expiresAt.toISOString(), maxUses: uses };
    } catch (e) {
      if (!(e instanceof FirestoreError && e.code === "ALREADY_EXISTS")) throw e; // collision: try another
    }
  }
  throw new ApiError(503, "try_again", "Couldn't make a code just now. Try again.");
}

async function createEmailInvite(ctx) {
  const id = str(ctx.body, "circleId");
  const emailRaw = ctx.body.email;
  if (typeof emailRaw !== "string" || !/^[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}$/i.test(emailRaw.trim())) {
    throw new ApiError(400, "bad_request", "A valid email address is required.");
  }
  const email = emailRaw.trim().toLowerCase();
  if (email.length > 120) throw new ApiError(400, "bad_request", "Email is too long.");
  const { circle, member } = await load(ctx, id);
  if (!canInvite(member.role, circle.settings)) throw new ApiError(403, "forbidden", "Only admins can invite to this circle.");
  const { days, uses } = clampInvite(ctx.body);
  await hit(ctx.kv, `rl:createInvite:${ctx.uid}`, RATE.createInvite);
  const expiresAt = new Date(ctx.now.getTime() + days * 86_400_000);
  const space = circle.space || circle.settings?.space || "faith";
  for (let i = 0; i < 6; i++) {
    const code = generateCode(undefined, space);
    try {
      await ctx.db.commit([
        w.create(`invites/${code}`, {
          circleId: id,
          email,
          createdBy: ctx.uid,
          expiresAt,
          maxUses: uses,
          uses: 0,
          revoked: false,
          createdAt: ctx.now
        })
      ]);
      return { code, email, expiresAt: expiresAt.toISOString(), maxUses: uses };
    } catch (e) {
      if (!(e instanceof FirestoreError && e.code === "ALREADY_EXISTS")) throw e;
    }
  }
  throw new ApiError(503, "try_again", "Couldn't make an email invite just now. Try again.");
}

async function revokeInvite(ctx) {
  const codes = extractCodes(String(ctx.body.code ?? ""), 1);
  if (!codes.length) throw notFound("That code");
  const inv = await ctx.db.get(`invites/${codes[0]}`);
  if (!inv) throw notFound("That code");
  const { member } = await load(ctx, inv.data.circleId);
  if (!isAdmin(member.role) && inv.data.createdBy !== ctx.uid) throw new ApiError(403, "forbidden", "Only admins can turn off a code.");
  await ctx.db.commit([w.update(`invites/${codes[0]}`, { revoked: true })]);
  return {};
}

async function join(ctx) {
  const codes = extractCodes(String(ctx.body.code ?? ""));
  const displayName = name(ctx.body.displayName);
  await check(ctx.kv, `rl:joinfail:u:${ctx.uid}`, RATE.joinFailUser);
  await check(ctx.kv, `rl:joinfail:ip:${ctx.ip}`, RATE.joinFailIp);
  const failed = async (code, msg, status = 409) => {
    await Promise.all([record(ctx.kv, `rl:joinfail:u:${ctx.uid}`, RATE.joinFailUser), record(ctx.kv, `rl:joinfail:ip:${ctx.ip}`, RATE.joinFailIp)]);
    return new ApiError(status, code, msg);
  };
  let found = null;
  for (const c of codes) { const d = await ctx.db.get(`invites/${c}`); if (d) { found = d; break; } }
  if (!found) throw await failed("not_found", "That code wasn't found. Check it and try again.", 404);
  const code = found.id;
  let result;
  try {
    await ctx.db.runTx(async (tx) => {
      const invite = (await tx.get(`invites/${code}`))?.data;
      const circleDoc = invite && (await tx.get(C(invite.circleId)));
      const memberDoc = invite && (await tx.get(`${C(invite.circleId)}/members/${ctx.uid}`));
      const meta = await tx.get(`userMeta/${ctx.uid}`);
      const circle = circleDoc?.data;
      const err = joinDecision({
        invite, nowMs: ctx.now.getTime(), memberCount: circle?.memberCount ?? 0, userCircleCount: meta?.data.circleCount || 0,
        alreadyMember: !!memberDoc, circleClosed: !circle || circle.closed,
      });
      if (err) throw new ApiError(err[0] === "not_found" ? 404 : err[0] === "expired" || err[0] === "revoked" ? 410 : 409, err[0], err[1]);
      result = { circleId: invite.circleId, name: circle.name };
      if (circle.settings?.joinApproval === true) {
        // The invite is not used up until an admin lets the person in.
        result.pending = true;
        const requestPath = `${C(invite.circleId)}/joinRequests/${ctx.uid}`;
        if (await tx.get(requestPath)) return [];
        return [w.create(requestPath, { displayName, createdAt: ctx.now, inviteCode: code })];
      }
      return [
        w.create(`${C(invite.circleId)}/members/${ctx.uid}`, { role: "member", displayName, joinedAt: ctx.now, muted: false, ...avatarField(meta) }),
        w.update(C(invite.circleId), { memberCount: circle.memberCount + 1 }),
        w.update(`invites/${code}`, {}, { inc: { uses: 1 } }),
        userMetaWrite(ctx.uid, { circleCount: (meta?.data.circleCount || 0) + 1, circleIds: [...(meta?.data.circleIds || []), invite.circleId] }),
      ];
    });
  } catch (e) {
    if (e instanceof ApiError && e.code !== "already_member") throw await failed(e.code, e.message, e.status);
    if (e instanceof FirestoreError && e.code === "ALREADY_EXISTS") throw new ApiError(409, "already_member", "You're already in this circle.");
    throw e;
  }
  return result;
}

/**
 * What an invite code is for, before the person joins. No membership, counter or invite writes. Shares the join
 * failure budget and the same codes (not_found, revoked, expired, full) as join.
 */
async function previewInvite(ctx) {
  const codes = extractCodes(String(ctx.body.code ?? ""));
  await check(ctx.kv, `rl:joinfail:u:${ctx.uid}`, RATE.joinFailUser);
  await check(ctx.kv, `rl:joinfail:ip:${ctx.ip}`, RATE.joinFailIp);
  const failed = async (code, msg, status = 409) => {
    await Promise.all([record(ctx.kv, `rl:joinfail:u:${ctx.uid}`, RATE.joinFailUser), record(ctx.kv, `rl:joinfail:ip:${ctx.ip}`, RATE.joinFailIp)]);
    return new ApiError(status, code, msg);
  };
  let found = null;
  for (const c of codes) { const d = await ctx.db.get(`invites/${c}`); if (d) { found = d; break; } }
  if (!found) throw await failed("not_found", "That code wasn't found. Check it and try again.", 404);
  const invite = found.data;
  const circleDoc = await ctx.db.get(C(invite.circleId));
  const circle = circleDoc?.data;
  const err = joinDecision({
    invite, nowMs: ctx.now.getTime(), memberCount: circle?.memberCount ?? 0, userCircleCount: 0,
    alreadyMember: false, circleClosed: !circle || circle.closed,
  });
  if (err) throw await failed(err[0], err[1], err[0] === "not_found" ? 404 : err[0] === "expired" || err[0] === "revoked" ? 410 : 409);
  const inviter = invite.createdBy ? await ctx.db.get(`${C(invite.circleId)}/members/${invite.createdBy}`) : null;
  return {
    circleId: invite.circleId,
    name: circle.name,
    space: circle.space || circle.settings?.space || "faith",
    template: circle.template ?? null,
    memberCount: circle.memberCount ?? 0,
    coverPath: circle.coverPath ?? null,
    inviterName: inviter?.data.displayName ?? null,
  };
}

// ---------- membership ----------
/** Owner and admins mark a person as external (outside the organisation). Work circles only. */
async function setExternal(ctx) {
  const circleId = str(ctx.body, "circleId");
  const targetUid = str(ctx.body, "uid");
  if (typeof ctx.body.external !== "boolean") throw bad("bad_request", "external must be true or false");
  const { circle, member } = await load(ctx, circleId);
  if (!isAdmin(member.role)) throw new ApiError(403, "forbidden", "Only admins can mark people as external.");
  if (!isWorkCircle(circle)) throw new ApiError(409, "not_work_circle", "External members are only for work circles.");
  const target = await ctx.db.get(`${C(circleId)}/members/${targetUid}`);
  if (!target) throw notFound("That person");
  await ctx.db.commit([w.update(`${C(circleId)}/members/${targetUid}`, { external: ctx.body.external })]);
  return {};
}

/** An admin lets a waiting person in (approve) or turns them away (reject). */
async function decideJoin(ctx) {
  const circleId = str(ctx.body, "circleId");
  const targetUid = str(ctx.body, "uid");
  const approve = ctx.body.approve === true;
  const requestPath = `${C(circleId)}/joinRequests/${targetUid}`;
  await ctx.db.runTx(async (tx) => {
    const circleDoc = await tx.get(C(circleId));
    const actorDoc = await tx.get(`${C(circleId)}/members/${ctx.uid}`);
    if (!circleDoc || !actorDoc || circleDoc.data.closed) throw forbidden();
    if (!isAdmin(actorDoc.data.role)) throw new ApiError(403, "forbidden", "Only admins can let people in.");
    const request = await tx.get(requestPath);
    if (!request) throw notFound("That request");
    if (!approve) return [w.del(requestPath)];
    if (await tx.get(`${C(circleId)}/members/${targetUid}`)) return [w.del(requestPath)];
    const circle = circleDoc.data;
    if (circle.memberCount >= LIMITS.membersPerCircle) throw new ApiError(409, "full", "This circle is full.");
    const meta = await tx.get(`userMeta/${targetUid}`);
    const n = meta?.data.circleCount || 0;
    if (n >= LIMITS.circlesPerUser) throw new ApiError(409, "too_many_circles", "That person is in the maximum of 10 circles.");
    const code = request.data.inviteCode;
    const inviteDoc = code ? await tx.get(`invites/${code}`) : null;
    const writes = [
      w.create(`${C(circleId)}/members/${targetUid}`, { role: "member", displayName: request.data.displayName, joinedAt: ctx.now, muted: false, ...avatarField(meta) }),
      w.update(C(circleId), { memberCount: circle.memberCount + 1 }),
      w.del(requestPath),
      userMetaWrite(targetUid, { circleCount: n + 1, circleIds: [...(meta?.data.circleIds || []), circleId] }),
    ];
    if (inviteDoc) writes.push(w.update(`invites/${code}`, {}, { inc: { uses: 1 } }));
    return writes;
  });
  return {};
}

/** Set or clear a person's display title. Admins only. The title is a label; roles still decide permissions. */
async function setTitle(ctx) {
  const circleId = str(ctx.body, "circleId");
  const targetUid = str(ctx.body, "targetUid");
  const { member } = await load(ctx, circleId);
  if (!isAdmin(member.role)) throw new ApiError(403, "forbidden", "Only admins can set titles.");
  const target = await ctx.db.get(`${C(circleId)}/members/${targetUid}`);
  if (!target) throw notFound("That person");
  await ctx.db.commit([w.update(`${C(circleId)}/members/${targetUid}`, { title: cleanTitle(ctx.body.title) })]);
  return {};
}

/** Pin one post to the top of the circle, or unpin with a null postId. Admins only. */
async function pinPost(ctx) {
  const circleId = str(ctx.body, "circleId");
  const { member } = await load(ctx, circleId);
  if (!isAdmin(member.role)) throw new ApiError(403, "forbidden", "Only admins can pin posts.");
  const postId = ctx.body.postId == null ? null : str(ctx.body, "postId");
  if (postId !== null) {
    const post = await ctx.db.get(`${C(circleId)}/posts/${postId}`);
    if (!post || post.data.deleted) throw notFound("That post");
  }
  await ctx.db.commit([w.update(C(circleId), { pinnedPostId: postId })]);
  return {};
}

// Pins one chat message at the top of the chat (null unpins). Admins only; the message must exist and be live.
async function pinMessage(ctx) {
  const circleId = str(ctx.body, "circleId");
  const { member } = await load(ctx, circleId);
  if (!isAdmin(member.role)) throw new ApiError(403, "forbidden", "Only admins can pin messages.");
  const messageId = ctx.body.messageId == null ? null : str(ctx.body, "messageId");
  if (messageId !== null) {
    const msg = await ctx.db.get(`${C(circleId)}/messages/${messageId}`);
    if (!msg || msg.data.deleted) throw notFound("That message");
  }
  await ctx.db.commit([w.update(C(circleId), { pinnedMessageId: messageId })]);
  return {};
}

// ---------- events ----------
async function createEvent(ctx) {
  const circleId = str(ctx.body, "circleId");
  const { member } = await load(ctx, circleId);
  if (!canModerate(member.role)) throw new ApiError(403, "forbidden", "Only admins and moderators can add events.");
  const event = cleanEvent(ctx.body);
  const bringList = cleanBringList(ctx.body.bringList);
  const id = newId();
  await ctx.db.commit([w.create(`${C(circleId)}/events/${id}`, {
    ...event, bringList, status: "scheduled", createdBy: ctx.uid, createdByName: member.displayName, createdAt: ctx.now, updatedAt: ctx.now,
  })]);
  return { eventId: id };
}

async function liveEvent(ctx, circleId, eventId) {
  const doc = await ctx.db.get(`${C(circleId)}/events/${eventId}`);
  if (!doc) throw notFound("That event");
  return doc;
}

async function updateEvent(ctx) {
  const circleId = str(ctx.body, "circleId");
  const eventId = str(ctx.body, "eventId");
  const { member } = await load(ctx, circleId);
  if (!canModerate(member.role)) throw new ApiError(403, "forbidden", "Only admins and moderators can change events.");
  const current = await liveEvent(ctx, circleId, eventId);
  if (current.data.status === "cancelled") throw new ApiError(409, "event_cancelled", "This event was cancelled.");
  const event = cleanEvent({ ...current.data, ...ctx.body });
  const prior = Array.isArray(current.data.bringList) ? current.data.bringList : [];
  const bringList = ctx.body.bringList === undefined ? prior : cleanBringList(ctx.body.bringList, prior);
  await ctx.db.commit([w.update(`${C(circleId)}/events/${eventId}`, { ...event, bringList, updatedAt: ctx.now })]);
  return {};
}

async function cancelEvent(ctx) {
  const circleId = str(ctx.body, "circleId");
  const eventId = str(ctx.body, "eventId");
  const { member } = await load(ctx, circleId);
  if (!canModerate(member.role)) throw new ApiError(403, "forbidden", "Only admins and moderators can cancel events.");
  await liveEvent(ctx, circleId, eventId);
  await ctx.db.commit([w.update(`${C(circleId)}/events/${eventId}`, { status: "cancelled", updatedAt: ctx.now })]);
  return {};
}

/** Any member can say going, maybe or no. One answer per person, stored under the event. */
async function rsvp(ctx) {
  const circleId = str(ctx.body, "circleId");
  const eventId = str(ctx.body, "eventId");
  const { member } = await load(ctx, circleId);
  if (!RSVP_STATES.includes(ctx.body.status)) throw new ApiError(400, "bad_request", "Answer going, maybe or no.");
  const event = await liveEvent(ctx, circleId, eventId);
  if (event.data.status === "cancelled") throw new ApiError(409, "event_cancelled", "This event was cancelled.");
  await ctx.db.commit([w.set(`${C(circleId)}/events/${eventId}/rsvps/${ctx.uid}`, {
    status: ctx.body.status, displayName: member.displayName, updatedAt: ctx.now,
  })]);
  return {};
}

/**
 * The Table: any member claims an unclaimed bring item, or releases their own claim. Admins may release anyone's.
 * The claim is read and written in one transaction, so two people can't both bring the same thing.
 */
async function claimBringItem(ctx) {
  const circleId = str(ctx.body, "circleId");
  const eventId = str(ctx.body, "eventId");
  const itemId = str(ctx.body, "itemId");
  if (typeof ctx.body.claim !== "boolean") throw bad("bad_request", "claim must be true or false");
  const { member } = await load(ctx, circleId);
  const eventPath = `${C(circleId)}/events/${eventId}`;
  await ctx.db.runTx(async (tx) => {
    const ev = await tx.get(eventPath);
    if (!ev) throw notFound("That event");
    if (ev.data.status === "cancelled") throw new ApiError(409, "event_cancelled", "This event was cancelled.");
    const items = Array.isArray(ev.data.bringList) ? ev.data.bringList : [];
    const idx = items.findIndex((x) => x.id === itemId);
    if (idx === -1) throw notFound("That item");
    const holder = items[idx].claimedByUid || null;
    let next;
    if (ctx.body.claim) {
      if (holder === ctx.uid) return [];
      if (holder) throw new ApiError(409, "already_claimed", "Someone already said they'd bring that.");
      next = items.map((x, i) => (i === idx ? { ...x, claimedByUid: ctx.uid, claimedByName: member.displayName } : x));
    } else {
      if (!holder) return [];
      if (holder !== ctx.uid && !isAdmin(member.role)) throw new ApiError(403, "forbidden", "Only the person who claimed it, or an admin, can release it.");
      next = items.map((x, i) => (i === idx ? { id: x.id, text: x.text } : x));
    }
    return [w.update(eventPath, { bringList: next })];
  });
  return {};
}

async function removeFromCircle(ctx, circleId, targetUid, authorize) {
  await ctx.db.runTx(async (tx) => {
    const circle = await tx.get(C(circleId));
    const actor = await tx.get(`${C(circleId)}/members/${ctx.uid}`);
    const target = await tx.get(`${C(circleId)}/members/${targetUid}`);
    if (!circle || !actor) throw forbidden();
    if (!target) throw notFound("That member");
    authorize(actor.data.role, target.data.role, circle.data);
    const meta = await tx.get(`userMeta/${targetUid}`);
    const user = await tx.get(`users/${targetUid}`);
    const left = circle.data.memberCount - 1;
    const prefs = user?.data.notify?.circles?.[circleId] ? [w.update(`users/${targetUid}`, { notify: forgetCircle(user.data.notify, circleId) })] : [];
    return [
      ...prefs,
      w.del(`${C(circleId)}/members/${targetUid}`),
      w.update(C(circleId), left <= 0 ? { memberCount: 0, closed: true } : { memberCount: left }),
      userMetaWrite(targetUid, { circleCount: Math.max(0, (meta?.data.circleCount || 1) - 1), circleIds: (meta?.data.circleIds || []).filter((x) => x !== circleId) }),
    ];
  });
  return {};
}
const leave = (ctx) => {
  const id = str(ctx.body, "circleId");
  return removeFromCircle(ctx, id, ctx.uid, (_a, role, circle) => {
    if (role === "owner" && circle.memberCount > 1) throw new ApiError(409, "owner_must_transfer", "Make someone else the owner before you leave.");
  });
};
const removeMember = (ctx) => {
  const id = str(ctx.body, "circleId"); const target = str(ctx.body, "targetUid");
  if (target === ctx.uid) throw new ApiError(400, "bad_request", "Use leave to remove yourself.");
  return removeFromCircle(ctx, id, target, (actorRole, targetRole) => {
    if (!isAdmin(actorRole)) throw new ApiError(403, "forbidden", "Only admins can remove members.");
    if (targetRole === "owner" || (targetRole === "admin" && actorRole !== "owner")) throw new ApiError(403, "forbidden", "You can't remove that person.");
  });
};

async function setRole(ctx) {
  const id = str(ctx.body, "circleId"); const target = str(ctx.body, "targetUid"); const role = ctx.body.role;
  if (!["owner", "admin", "moderator", "member"].includes(role)) throw new ApiError(400, "bad_request", "Invalid role");
  if (target === ctx.uid) throw new ApiError(400, "bad_request", "You can't change your own role.");
  await ctx.db.runTx(async (tx) => {
    const actor = await tx.get(`${C(id)}/members/${ctx.uid}`);
    const tm = await tx.get(`${C(id)}/members/${target}`);
    if (!actor) throw forbidden();
    if (actor.data.role !== "owner") throw new ApiError(403, "forbidden", "Only the owner can change roles.");
    if (!tm) throw notFound("That member");
    const ws = [w.update(`${C(id)}/members/${target}`, { role })];
    if (role === "owner") ws.push(w.update(`${C(id)}/members/${ctx.uid}`, { role: "admin" }), w.update(C(id), { ownerUid: target }));
    return ws;
  });
  return {};
}

async function setMute(ctx) {
  const id = str(ctx.body, "circleId");
  if (typeof ctx.body.muted !== "boolean") throw new ApiError(400, "bad_request", "muted must be true or false");
  await load(ctx, id);
  await ctx.db.runTx(async (tx) => {
    const cur = (await tx.get(`users/${ctx.uid}`))?.data.notify;
    return [
      w.update(`${C(id)}/members/${ctx.uid}`, { muted: ctx.body.muted }),
      w.update(`users/${ctx.uid}`, { notify: applyCirclePatch(cur, id, { mode: ctx.body.muted ? "muted" : "all" }) }, { mustExist: false }),
    ];
  });
  return {};
}

// ---------- posts ----------
async function createPost(ctx) {
  const b = ctx.body;
  const circleId = str(b, "circleId");
  const { circle, member } = await load(ctx, circleId);

  // Idempotency check: if client provides a requestId, repeat calls return the existing post
  const requestId = b.requestId == null ? null
    : typeof b.requestId === "string" && /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(b.requestId)
      ? b.requestId.toLowerCase() : null;
  if (requestId) {
    const idempotencyPath = `userMeta/${ctx.uid}/postRequests/${requestId}`;
    const prior = await ctx.db.get(idempotencyPath);
    if (prior?.data?.postId) return { postId: prior.data.postId, status: prior.data.status ?? "published" };
  }

  const hasPhotos = Array.isArray(b.attachments) && b.attachments.length > 0;
  const body = cleanText(b.body ?? "", "body", { min: hasPhotos ? 0 : 1, max: LIMITS.bodyMax });
  const verseRef = cleanVerseRef(b.verseRef);
  if (b.type === "announcement" && !isAdmin(member.role)) throw new ApiError(403, "forbidden", "Only admins can post announcements.");
  const { pending, post, authorDoc } = shapePost({
    type: b.type,
    body,
    verseRef,
    anonymous: b.anonymous === true ? true : b.anonymous === false ? false : undefined,
    uid: ctx.uid,
    authorName: member.displayName,
    settings: circle.settings,
    now: ctx.now,
    meta: b.meta
  });
  // A new decision may replace a live decision in this circle; that one is marked replaced in the same write.
  const replacesPostId = post.meta?.replacesPostId ?? null;
  if (replacesPostId) {
    const old = await livePost(ctx, circleId, replacesPostId);
    if (old.type !== "decision") throw bad("bad_request", "Only a decision can be replaced.");
    if (old.meta?.decisionStatus === "replaced") throw new ApiError(409, "already_replaced", "That decision was already replaced.");
  }
  if (post.meta?.share) {
    const space = circle.space || circle.settings?.space || (isWorkCircle(circle) ? "work" : "faith");
    const allowed = SHARE_KINDS_BY_SPACE[space] || SHARE_KINDS_BY_SPACE.faith;
    if (!allowed.includes(post.meta.share.kind)) throw new ApiError(403, "type_not_allowed", "This kind of circle doesn't take that.");
  }
  await hit(ctx.kv, `rl:createPost:${ctx.uid}`, RATE.createPost);
  const attachments = await checkPostAttachments(ctx, circleId, b.attachments, { shared: b.type === "shared" });
  const shareFiles = attachments.filter((a) => a.kind === "share").length;
  if (b.type === "shared" ? shareFiles !== 1 : shareFiles !== 0) throw bad("bad_request", b.type === "shared" ? "A shared post carries exactly one shared file." : "Only shared posts carry a shared file.");
  if (attachments.filter((a) => a.kind === "voice").length > (b.type === "shared" ? 1 : 0)) throw bad("bad_request", "Only a shared post can carry one recording.");
  const id = newId();
  let doc = post;
  if (pending) { doc = { ...post }; delete doc.authorUid; delete doc.authorName; }
  // attachmentPaths lets the media sweep find which photos a post still uses.
  if (attachments.length) { doc.attachments = attachments; doc.attachmentPaths = attachments.map((a) => a.path); }
  if (post.anonymous) assertNoAuthorLeak(doc, ctx.uid);

  const writes = [
    w.create(`${C(circleId)}/postAuthors/${id}`, authorDoc),
    w.create(`${C(circleId)}/${pending ? "pending" : "posts"}/${id}`, doc),
  ];
  if (replacesPostId) writes.push(w.update(`${C(circleId)}/posts/${replacesPostId}`, { "meta.decisionStatus": "replaced", "meta.replacedByPostId": id }));
  if (requestId) {
    writes.push(w.set(`userMeta/${ctx.uid}/postRequests/${requestId}`, {
      postId: id,
      circleId,
      status: pending ? "pending" : "published",
      createdAt: ctx.now
    }));
  }
  await ctx.db.commit(writes);
  ctx.defer(pending
    ? notifyAdmins(ctx, circleId, { title: circle.name, body: "A prayer request is waiting for approval", data: { kind: "pending", circleId } })
    : notifyMembers(ctx, circleId, ctx.uid, postMsg(circle.name, post, id, circleId), { cat: post.type === "announcement" ? "important" : "posts" }));
  return { postId: id, status: pending ? "pending" : "published" };
}

async function decide(ctx, approve) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  const { circle, member } = await load(ctx, circleId);
  if (!isAdmin(member.role)) throw new ApiError(403, "forbidden", "Only admins can do that.");
  let published, authorUid;
  await ctx.db.runTx(async (tx) => {
    const pend = await tx.get(`${C(circleId)}/pending/${postId}`);
    const auth = await tx.get(`${C(circleId)}/postAuthors/${postId}`);
    if (!pend || !auth) throw notFound("That request");
    authorUid = auth.data.authorUid;
    if (!approve) return [w.del(`${C(circleId)}/pending/${postId}`), w.del(`${C(circleId)}/postAuthors/${postId}`)];
    published = publishFromPending(pend.data, auth.data, ctx.now);
    return [w.create(`${C(circleId)}/posts/${postId}`, published), w.del(`${C(circleId)}/pending/${postId}`)];
  });
  ctx.defer((async () => {
    await notifyUsers(ctx, circleId, [authorUid], "important", approve
      ? { title: circle.name, body: "Your prayer request was shared with the circle", data: { kind: "approved", circleId, postId } }
      : { title: circle.name, body: "Your prayer request wasn't shared this time", data: { kind: "rejected", circleId } });
    if (approve) await notifyMembers(ctx, circleId, authorUid, postMsg(circle.name, published, postId, circleId), { cat: "posts" });
  })());
  return {};
}
const approvePost = (ctx) => decide(ctx, true);
const rejectPost = (ctx) => decide(ctx, false);

async function editPost(ctx) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  await load(ctx, circleId);
  await requireAuthor(ctx, circleId, postId);
  await livePost(ctx, circleId, postId);
  const data = { body: cleanText(ctx.body.body, "body", { max: LIMITS.bodyMax }), editedAt: ctx.now };
  if (ctx.body.verseRef !== undefined) data.verseRef = cleanVerseRef(ctx.body.verseRef);
  await ctx.db.commit([w.update(`${C(circleId)}/posts/${postId}`, data)]);
  return {};
}

async function addUpdate(ctx) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  await load(ctx, circleId);
  await requireAuthor(ctx, circleId, postId);
  const post = await livePost(ctx, circleId, postId);
  if (post.type !== "prayer") throw new ApiError(400, "bad_request", "Only prayer requests have updates.");
  if ((post.counts?.updates || 0) >= LIMITS.maxUpdates) throw new ApiError(409, "too_many_updates", "That request has too many updates.");
  const id = newId();
  await ctx.db.commit([
    w.create(`${C(circleId)}/posts/${postId}/updates/${id}`, { body: cleanText(ctx.body.body, "body", { max: LIMITS.bodyMax }), createdAt: ctx.now }),
    w.update(`${C(circleId)}/posts/${postId}`, {}, { inc: { "counts.updates": 1 } }),
  ]);
  return { updateId: id };
}

async function markAnswered(ctx) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  const { circle, member } = await load(ctx, circleId);
  const post = await livePost(ctx, circleId, postId);

  if (post.type === "prayer") {
    await requireAuthor(ctx, circleId, postId);
    if (post.status === "answered") return {};
    await ctx.db.commit([w.update(`${C(circleId)}/posts/${postId}`, { status: "answered", answeredAt: ctx.now })]);
    ctx.defer((async () => {
      const prayers = await ctx.db.query({ parent: `${C(circleId)}/posts/${postId}`, collection: "prayers", limit: LIMITS.membersPerCircle });
      await notifyUsers(ctx, circleId, prayers.map((p) => p.id).filter((u) => u !== ctx.uid), "prayer",
        { title: circle.name, body: "A prayer you prayed for was answered", data: { kind: "answered", circleId, postId } });
    })());
    return {};
  }

  if (post.type === "task" || post.type === "blocker") {
    const auth = await ctx.db.get(`${C(circleId)}/postAuthors/${postId}`);
    const isAuthor = auth?.data?.authorUid === ctx.uid || post.authorUid === ctx.uid;
    const isAssignee = Boolean(post.meta?.assigneeUid && post.meta.assigneeUid === ctx.uid);
    const isMod = canModerate(member.role);
    if (!isAuthor && !isAssignee && !isMod) {
      throw new ApiError(403, "forbidden", "Only the creator, assignee, or a moderator can update status.");
    }
    if (post.status === "answered") return {};
    await ctx.db.commit([w.update(`${C(circleId)}/posts/${postId}`, { status: "answered", answeredAt: ctx.now })]);
    return {};
  }

  throw new ApiError(400, "bad_request", "Only prayer requests, tasks, or blockers can be resolved.");
}

async function setWorkStatus(ctx) {
  const circleId = str(ctx.body, "circleId");
  const postId = str(ctx.body, "postId");
  const status = ctx.body.status;
  if (!["open", "in_progress", "answered"].includes(status)) {
    throw bad("bad_request", "Unknown status.");
  }
  const { member } = await load(ctx, circleId);
  const post = await livePost(ctx, circleId, postId);
  if (post.type !== "task" && post.type !== "blocker") {
    throw new ApiError(400, "bad_request", "Only tasks or blockers have a workflow status.");
  }
  const auth = await ctx.db.get(`${C(circleId)}/postAuthors/${postId}`);
  const isAuthor = auth?.data?.authorUid === ctx.uid || post.authorUid === ctx.uid;
  const isAssignee = Boolean(post.meta?.assigneeUid && post.meta.assigneeUid === ctx.uid);
  const isMod = canModerate(member.role);
  if (!isAuthor && !isAssignee && !isMod) {
    throw new ApiError(403, "forbidden", "Only the creator, assignee, or a moderator can update status.");
  }
  await ctx.db.commit([w.update(`${C(circleId)}/posts/${postId}`, {
    status,
    answeredAt: status === "answered" ? ctx.now : null,
  })]);
  return {};
}

/** A decision's status. The post's author, an admin or a moderator may change it. Decision posts only. */
async function setDecisionStatus(ctx) {
  const circleId = str(ctx.body, "circleId");
  const postId = str(ctx.body, "postId");
  const status = ctx.body.status;
  if (!DECISION_STATUSES.includes(status)) throw bad("bad_request", "Unknown decision status.");
  const { member } = await load(ctx, circleId);
  const post = await livePost(ctx, circleId, postId);
  if (post.type !== "decision") throw bad("bad_request", "Only decisions have a status.");
  const auth = await ctx.db.get(`${C(circleId)}/postAuthors/${postId}`);
  const isAuthor = auth?.data?.authorUid === ctx.uid || post.authorUid === ctx.uid;
  if (!isAuthor && !canModerate(member.role)) {
    throw new ApiError(403, "forbidden", "Only the author, an admin or a moderator can change a decision's status.");
  }
  // Dotted paths merge into meta, so the other meta fields are left alone.
  await ctx.db.commit([w.update(`${C(circleId)}/posts/${postId}`, { "meta.decisionStatus": status })]);
  return {};
}

/**
 * "I'll take it": any member puts their own name on an action nobody owns. Read and written in one transaction, so two
 * people can't both take it.
 */
async function claimTask(ctx) {
  const circleId = str(ctx.body, "circleId");
  const postId = str(ctx.body, "postId");
  const { member } = await load(ctx, circleId);
  await livePost(ctx, circleId, postId);
  const path = `${C(circleId)}/posts/${postId}`;
  await ctx.db.runTx(async (tx) => {
    const post = (await tx.get(path))?.data;
    if (!post) throw notFound("That post");
    if (post.type !== "task") throw bad("bad_request", "Only an action can be taken on.");
    if (post.status === "answered") throw new ApiError(409, "already_done", "That action is already done.");
    if (post.meta?.assigneeUid === ctx.uid) return [];
    if (post.meta?.assigneeUid || post.meta?.assigneeName?.trim()) throw new ApiError(409, "already_claimed", "Someone already has that one.");
    return [w.update(path, { "meta.assigneeUid": ctx.uid, "meta.assigneeName": member.displayName })];
  });
  return {};
}

async function toggleChecklistItem(ctx) {
  const circleId = str(ctx.body, "circleId");
  await load(ctx, circleId);
  const postId = cleanText(ctx.body.postId, "postId", { max: 80 });
  const itemId = cleanText(ctx.body.itemId, "itemId", { max: 40 });
  const post = await livePost(ctx, circleId, postId);
  const checklist = Array.isArray(post.meta?.checklist) ? post.meta.checklist : [];
  const targetIndex = checklist.findIndex((item) => item.id === itemId);
  if (targetIndex === -1) throw notFound("That checklist item");
  const currentItem = checklist[targetIndex];
  const nextDone = typeof ctx.body.done === "boolean" ? ctx.body.done : !currentItem.done;
  const updatedChecklist = checklist.map((item, idx) =>
    idx === targetIndex ? { ...item, done: nextDone } : item
  );
  const updatedMeta = { ...(post.meta || {}), checklist: updatedChecklist };
  const postPath = `${C(circleId)}/posts/${postId}`;
  if (typeof ctx.db.update === "function") {
    await ctx.db.update(postPath, { meta: updatedMeta });
  } else {
    await ctx.db.commit([w.update(postPath, { meta: updatedMeta })]);
  }
  return { ok: true, checklist: updatedChecklist };
}

async function deletePost(ctx) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  const { member } = await load(ctx, circleId);
  const auth = await ctx.db.get(`${C(circleId)}/postAuthors/${postId}`);
  if (!auth) throw notFound("That post");
  const isAuthor = auth.data.authorUid === ctx.uid;
  if (!isAuthor && !canModerate(member.role)) throw new ApiError(403, "forbidden", "Only the author, an admin or a moderator can delete this.");
  const pend = await ctx.db.get(`${C(circleId)}/pending/${postId}`);
  if (pend) { // withdrawing / removing a request that was never published
    await ctx.db.commit([w.del(`${C(circleId)}/pending/${postId}`), w.del(`${C(circleId)}/postAuthors/${postId}`)]);
    if (ctx.env?.MEDIA && Array.isArray(pend.data.attachmentPaths)) {
      await Promise.all(pend.data.attachmentPaths.map((p) => ctx.env.MEDIA.delete(p)));
    }
    return {};
  }
  const post = await livePost(ctx, circleId, postId);
  await ctx.db.commit([w.update(`${C(circleId)}/posts/${postId}`, { deleted: true, body: "", verseRef: null, attachments: [], attachmentPaths: [] })]);
  if (ctx.env?.MEDIA && Array.isArray(post.attachmentPaths)) {
    await Promise.all(post.attachmentPaths.map((p) => ctx.env.MEDIA.delete(p)));
  }
  return {};
}

async function prayed(ctx) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  await load(ctx, circleId);
  await livePost(ctx, circleId, postId);
  // No special case for the author: a different answer would unmask anonymous requesters.
  try {
    await ctx.db.commit([
      w.create(`${C(circleId)}/posts/${postId}/prayers/${ctx.uid}`, { createdAt: ctx.now }),
      w.update(`${C(circleId)}/posts/${postId}`, {}, { inc: { "counts.prayed": 1 } }),
      w.update(`prayerTally/${circleId}_${postId}`, { circleId, postId }, { inc: { today: 1 }, mustExist: false }),
    ]);
  } catch (e) {
    if (e instanceof FirestoreError && e.code === "ALREADY_EXISTS") return { alreadyPrayed: true };
    throw e;
  }
  return { alreadyPrayed: false };
}

async function react(ctx) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  const kind = ctx.body.kind;
  const { circle } = await load(ctx, circleId);
  if (kind !== null && !(REACTIONS.includes(kind) && circle.settings.reactions.includes(kind))) throw new ApiError(400, "bad_request", "Unknown reaction");
  await livePost(ctx, circleId, postId);
  const rp = `${C(circleId)}/posts/${postId}/reactions/${ctx.uid}`;
  await ctx.db.runTx(async (tx) => {
    const old = (await tx.get(rp))?.data.kind ?? null;
    if (old === kind) return [];
    const inc = {};
    if (old) inc[`counts.reactions.${old}`] = -1;
    if (kind) inc[`counts.reactions.${kind}`] = 1;
    return [kind ? w.set(rp, { authorUid: ctx.uid, kind, createdAt: ctx.now }) : w.del(rp), w.update(`${C(circleId)}/posts/${postId}`, {}, { inc })];
  });
  return {};
}

/**
 * A new comment on a post. The post's author and everyone who commented there hear about it as "replies"; the rest
 * of the circle as "comments" (off unless they turn it on). Grouped per person and post. [who] null keeps the
 * commenter unnamed (the hidden author of an anonymous prayer request).
 */
async function notifyComment(ctx, circle, circleId, postId, who) {
  try {
    const [author, comments] = await Promise.all([
      ctx.db.get(`${C(circleId)}/postAuthors/${postId}`),
      ctx.db.query({ parent: `${C(circleId)}/posts/${postId}`, collection: "comments", limit: 200 }),
    ]);
    const authorUid = author?.data.authorUid || null;
    const relations = new Map();
    for (const c of comments) { const u = c.data.authorUid; if (u && u !== ctx.uid) relations.set(u, "replies"); }
    if (authorUid && authorUid !== ctx.uid) relations.set(authorUid, "replies");
    const name = who || "Someone";
    await notifyMembers(ctx, circleId, ctx.uid, {
      title: circle.name,
      build: (cat, waiting, uid) => ({
        body: waiting > 0 ? `${waiting + 1} new comments${uid === authorUid ? " on your post" : ""}`
          : uid === authorUid ? `${name} commented on your post`
          : cat === "replies" ? `${name} replied in a conversation you're in`
          : who ? `${name} commented on a post` : "Someone added a reply on a prayer request",
        data: { kind: "comment", circleId, postId },
        tag: `post_${postId}`,
      }),
    }, { cat: "comments", relations, thread: `post:${postId}`, groupRelations: true });
  } catch { /* never fails the comment */ }
}

/** Clients write comments directly (rules); this recomputes the counters from the truth. Idempotent. */
async function syncCounts(ctx) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  const { circle, member } = await load(ctx, circleId);
  const post = await livePost(ctx, circleId, postId);
  const last = post.countsSyncedAt instanceof Date ? post.countsSyncedAt.getTime() : 0;
  if (ctx.now.getTime() - last < 20_000) return { counts: post.counts };
  const parent = `${C(circleId)}/posts/${postId}`;
  const comments = await ctx.db.count({ parent, collection: "comments" });
  const prevComments = post.counts?.comments || 0;
  const reactions = {};
  for (const k of REACTIONS) reactions[k] = await ctx.db.count({ parent, collection: "reactions", where: [["kind", "==", k]] });
  await ctx.db.commit([w.update(parent, { "counts.comments": comments, "counts.reactions": reactions, countsSyncedAt: ctx.now })]);
  if (comments > prevComments && ctx.defer) ctx.defer(notifyComment(ctx, circle, circleId, postId, member.displayName));
  return { counts: { ...post.counts, comments, reactions } };
}

/**
 * The hidden author of an ANONYMOUS prayer request comments on it. Clients can't do this themselves: a
 * client-written comment must carry authorUid (rules), which would unmask them. The Worker resolves the
 * author via postAuthors and writes the comment as the service account with NO authorUid, only an
 * `author: true` flag so everyone sees "Requester".
 */
async function commentAsAuthor(ctx) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  const { circle } = await load(ctx, circleId);
  await requireAuthor(ctx, circleId, postId);
  const post = await livePost(ctx, circleId, postId);
  if (!post.anonymous) throw new ApiError(400, "bad_request", "Comment on your own named post the normal way.");
  const text = cleanText(ctx.body.body, "body", { max: 2000 });
  let parentId = null;
  if (ctx.body.parentId !== undefined && ctx.body.parentId !== null) {
    parentId = str(ctx.body, "parentId");
    const parent = await ctx.db.get(`${C(circleId)}/posts/${postId}/comments/${parentId}`);
    if (!parent || parent.data.parentId) throw notFound("That comment");
  }
  await hit(ctx.kv, `rl:comment:${ctx.uid}`, RATE.comment);
  const id = newId();
  const doc = { body: text, displayName: "Requester", author: true, parentId, createdAt: ctx.now };
  await ctx.db.commit([w.create(`${C(circleId)}/posts/${postId}/comments/${id}`, doc)]);
  if (ctx.defer) ctx.defer(notifyComment(ctx, circle, circleId, postId, null));
  return { commentId: id };
}

async function report(ctx) {
  const circleId = str(ctx.body, "circleId"); const postId = str(ctx.body, "postId");
  await load(ctx, circleId);
  await livePost(ctx, circleId, postId);
  const reason = cleanText(ctx.body.reason, "reason", { min: 0, max: 500, optional: true }) ?? "";
  await hit(ctx.kv, `rl:report:${ctx.uid}`, RATE.report);
  // Reporter identity is stored only as a keyed hash: admins can count reports but not unmask reporters.
  const h = (await hmacHex(parseServiceAccount(ctx.env).private_key, `${ctx.uid}:${postId}`)).slice(0, 24);
  try {
    await ctx.db.commit([
      w.create(`${C(circleId)}/reports/${postId}_${h}`, { postId, reason, createdAt: ctx.now }),
      w.update(`${C(circleId)}/posts/${postId}`, {}, { inc: { "counts.reports": 1 } }),
    ]);
  } catch (e) {
    if (!(e instanceof FirestoreError && e.code === "ALREADY_EXISTS")) throw e;
  }
  return {};
}

// ---------- chat & fun ----------
// Clients write text/card/reply messages themselves (rules). Polls, prayer chains and celebrations
// are created here so their shape, rate limits and notifications can't be forged.
function systemMessage(ctx, member, fields) {
  return { authorUid: ctx.uid, displayName: member.displayName, deleted: false, createdAt: ctx.now, editedAt: null, ...fields };
}

async function createPoll(ctx) {
  const circleId = str(ctx.body, "circleId");
  const { circle, member } = await load(ctx, circleId);
  const shaped = shapePoll({
    ...ctx.body,
    closesAt: ctx.body.closesAt ?? null,
    correctOptionId: ctx.body.correctOptionId ?? null,
    correctIndex: ctx.body.correctIndex ?? null,
    explanation: ctx.body.explanation ?? null,
  });
  await hit(ctx.kv, `rl:createPoll:${ctx.uid}`, RATE.createPoll);
  const pollId = newId(); const messageId = newId();
  await ctx.db.commit([
    w.create(`${C(circleId)}/polls/${pollId}`, { ...shaped, closed: false, createdBy: ctx.uid, createdAt: ctx.now, messageId }),
    w.create(`${C(circleId)}/messages/${messageId}`, systemMessage(ctx, member, { kind: "poll", text: shaped.question, pollId })),
  ]);
  ctx.defer(notifyMembers(ctx, circleId, ctx.uid, { title: circle.name, body: `${member.displayName} started a poll`, data: { kind: "poll", circleId, messageId } }, { cat: "messages", tag: `chat_${circleId}` }));
  return { pollId, messageId };
}

async function closePoll(ctx) {
  const circleId = str(ctx.body, "circleId"); const pollId = str(ctx.body, "pollId");
  const { member } = await load(ctx, circleId);
  const poll = await ctx.db.get(`${C(circleId)}/polls/${pollId}`);
  if (!poll) throw notFound("That poll");
  if (poll.data.createdBy !== ctx.uid && !isAdmin(member.role)) throw new ApiError(403, "forbidden", "Only the person who made the poll, or an admin, can close it.");
  if (!poll.data.closed) await ctx.db.commit([w.update(`${C(circleId)}/polls/${pollId}`, { closed: true, closedAt: ctx.now })]);
  return {};
}

async function startChain(ctx) {
  const circleId = str(ctx.body, "circleId");
  const { circle, member } = await load(ctx, circleId);
  if (!circle.settings.allowedTypes.includes("prayer")) throw new ApiError(403, "type_not_allowed", "This circle doesn't use prayer requests.");
  const title = cleanText(ctx.body.title, "title", { max: CHAT.chainTitleMax });
  let postId = null;
  if (ctx.body.postId !== undefined && ctx.body.postId !== null) {
    postId = str(ctx.body, "postId");
    const post = await livePost(ctx, circleId, postId);
    if (post.type !== "prayer") throw new ApiError(400, "bad_request", "A prayer chain is for a prayer request.");
  }
  await hit(ctx.kv, `rl:startChain:${ctx.uid}`, RATE.startChain);
  const chainId = newId(); const messageId = newId();
  const endsAt = new Date(ctx.now.getTime() + CHAT.chainHours * 3_600_000);
  await ctx.db.commit([
    w.create(`${C(circleId)}/chains/${chainId}`, { title, postId, hours: CHAT.chainHours, startsAt: ctx.now, endsAt, createdBy: ctx.uid, createdByName: member.displayName, messageId }),
    w.create(`${C(circleId)}/messages/${messageId}`, systemMessage(ctx, member, { kind: "chain", text: title, chainId })),
  ]);
  ctx.defer(notifyMembers(ctx, circleId, ctx.uid, { title: circle.name, body: `${member.displayName} started a 24-hour prayer chain`, data: { kind: "chain", circleId, chainId } }, { cat: "messages" }));
  return { chainId, messageId, endsAt: endsAt.toISOString() };
}

/** A member celebrates THEMSELVES (never someone else, so birthdays stay opt-in). */
async function celebrate(ctx) {
  const circleId = str(ctx.body, "circleId");
  const { circle, member } = await load(ctx, circleId);
  const c = shapeCelebration(ctx.body);
  if (c.kind === "answered") {
    // An answered prayer may be celebrated only by its named author. Anonymous requests can never be
    // celebrated by name, or this would unmask the requester.
    const postId = str(ctx.body, "postId");
    const post = await livePost(ctx, circleId, postId);
    if (post.anonymous) throw new ApiError(400, "bad_request", "Anonymous requests can't be celebrated by name.");
    await requireAuthor(ctx, circleId, postId);
    if (post.status !== "answered") throw new ApiError(409, "not_answered", "Mark the request answered first.");
  }
  await hit(ctx.kv, `rl:celebrate:${ctx.uid}`, RATE.celebrate);
  const messageId = newId();
  await ctx.db.commit([w.create(`${C(circleId)}/messages/${messageId}`, systemMessage(ctx, member, { kind: "celebration", text: c.text, celebration: c.kind, companion: c.companion }))]);
  ctx.defer(notifyMembers(ctx, circleId, ctx.uid, { title: circle.name, body: `${member.displayName} has something to celebrate`, data: { kind: "celebration", circleId, messageId } }, { cat: "messages", tag: `chat_${circleId}` }));
  return { messageId };
}

/** Report a chat message. Like post reports, the reporter is stored only as a keyed hash. */
async function reportMessage(ctx) {
  const circleId = str(ctx.body, "circleId"); const messageId = str(ctx.body, "messageId");
  await load(ctx, circleId);
  const m = await ctx.db.get(`${C(circleId)}/messages/${messageId}`);
  if (!m || m.data.deleted) throw notFound("That message");
  const reason = cleanText(ctx.body.reason, "reason", { min: 0, max: 500, optional: true }) ?? "";
  await hit(ctx.kv, `rl:report:${ctx.uid}`, RATE.report);
  const h = (await hmacHex(parseServiceAccount(ctx.env).private_key, `${ctx.uid}:${messageId}`)).slice(0, 24);
  try {
    await ctx.db.commit([w.create(`${C(circleId)}/reports/m_${messageId}_${h}`, { messageId, reason, createdAt: ctx.now })]);
  } catch (e) {
    if (!(e instanceof FirestoreError && e.code === "ALREADY_EXISTS")) throw e;
  }
  return {};
}

// ---------- devices ----------
function token(b) {
  const t = b.token;
  if (typeof t !== "string" || !/^[A-Za-z0-9_:.\-]{20,4096}$/.test(t)) throw new ApiError(400, "bad_request", "Invalid token");
  return t;
}
async function registerToken(ctx) {
  const t = token(ctx.body);
  await ctx.db.runTx(async (tx) => {
    const cur = (await tx.get(`users/${ctx.uid}`))?.data.fcmTokens || [];
    return [w.update(`users/${ctx.uid}`, { fcmTokens: [t, ...cur.filter((x) => x !== t)].slice(0, LIMITS.maxTokensPerUser) }, { mustExist: false })];
  });
  return {};
}
async function unregisterToken(ctx) {
  const t = token(ctx.body);
  await ctx.db.commit([w.update(`users/${ctx.uid}`, {}, { removeFromArray: { fcmTokens: [t] }, mustExist: false })]);
  return {};
}

/**
 * Called by the sender's phone after it writes a chat message. With [messageId] (a message the caller wrote), people
 * it @mentions hear "mentioned you" and the author of the message it replies to hears "replied to you", straight
 * away; everyone else gets a "messages" push grouped per person (one, then a count). Older apps send only
 * hasMentions: they get the grouped push for everyone.
 */
async function notifyChat(ctx) {
  const circleId = str(ctx.body, "circleId");
  const { circle, member } = await load(ctx, circleId);
  const relations = new Map();
  let messageId = null;
  if (typeof ctx.body.messageId === "string" && /^[A-Za-z0-9_-]{1,40}$/.test(ctx.body.messageId)) {
    const m = await ctx.db.get(`${C(circleId)}/messages/${ctx.body.messageId}`);
    if (m && m.data.authorUid === ctx.uid && !m.data.deleted) {
      messageId = ctx.body.messageId;
      if (typeof m.data.replyTo === "string" && m.data.replyTo) {
        const r = await ctx.db.get(`${C(circleId)}/messages/${m.data.replyTo}`);
        const to = r?.data.authorUid;
        if (to && to !== ctx.uid && !r.data.deleted) relations.set(to, "replies");
      }
      for (const u of Array.isArray(m.data.mentions) ? m.data.mentions.slice(0, 20) : []) if (typeof u === "string" && u !== ctx.uid) relations.set(u, "mentions");
    }
  }
  // An older app says only that someone was mentioned, not who: everyone hears it at once, as before.
  const legacyMention = !messageId && ctx.body.hasMentions === true;
  if (ctx.defer) ctx.defer(notifyChatMembers(ctx, circleId, circle.name, member.displayName, messageId, relations, null, legacyMention));
  return { notified: true };
}

/** The chat push for one new message. [label] overrides "sent a message" (media from sendMessage). */
export async function notifyChatMembers(ctx, circleId, circleName, who, messageId, relations = new Map(), label = null, legacyMention = false) {
  return notifyMembers(ctx, circleId, ctx.uid, {
    title: circleName,
    build: (cat, waiting) => {
      const data = { kind: "chat", circleId, ...(messageId ? { messageId } : {}) };
      if (cat === "mentions") return { body: `${who} mentioned you`, data, tag: `mention_${circleId}_${messageId || "x"}` };
      if (cat === "replies") return { body: `${who} replied to you`, data, tag: `mention_${circleId}_${messageId || "x"}` };
      if (legacyMention) return { body: `${who} mentioned someone in chat`, data, tag: `chat_${circleId}` };
      return { body: waiting > 0 ? `${waiting + 1} new messages` : `${who} ${label || "sent a message"}`, data, tag: `chat_${circleId}` };
    },
  }, { cat: "messages", relations, thread: legacyMention ? null : "chat" });
}

// ---------- notification settings ----------
/** POST /v1/setNotifyPrefs { prefs: { enabled?, cats?, breakThrough?, quiet?, preview? } } -> { prefs } */
async function setNotifyPrefs(ctx) {
  let saved;
  await ctx.db.runTx(async (tx) => {
    const cur = (await tx.get(`users/${ctx.uid}`))?.data.notify;
    saved = applyGlobalPatch(cur, ctx.body.prefs);
    return [w.update(`users/${ctx.uid}`, { notify: saved }, { mustExist: false })];
  });
  return { prefs: saved };
}

/** POST /v1/setCircleNotify { circleId, mode: all|custom|muted, cats? } -> { prefs }. Also keeps the old mute switch. */
async function setCircleNotify(ctx) {
  const circleId = str(ctx.body, "circleId");
  await load(ctx, circleId);
  let saved;
  await ctx.db.runTx(async (tx) => {
    const cur = (await tx.get(`users/${ctx.uid}`))?.data.notify;
    saved = applyCirclePatch(cur, circleId, { mode: ctx.body.mode, cats: ctx.body.cats });
    return [
      w.update(`users/${ctx.uid}`, { notify: saved }, { mustExist: false }),
      w.update(`${C(circleId)}/members/${ctx.uid}`, { muted: ctx.body.mode === "muted" }),
    ];
  });
  return { prefs: saved };
}

/** POST /v1/getNotifyPrefs -> { prefs } with every default filled in. */
async function getNotifyPrefs(ctx) {
  const cur = (await ctx.db.get(`users/${ctx.uid}`))?.data.notify;
  return { prefs: normalizePrefs(cur) };
}

export const HANDLERS = {
  createCircle, updateCircle, createInvite, createEmailInvite, revokeInvite, join, leave, removeMember, setRole, setMute,
  createPost, approvePost, rejectPost, editPost, addUpdate, markAnswered, setWorkStatus, claimTask, toggleChecklistItem, deletePost,
  prayed, react, syncCounts, commentAsAuthor, report, registerToken, unregisterToken, notifyChat,
  setNotifyPrefs, setCircleNotify, getNotifyPrefs,
  createPoll, closePoll, startChain, celebrate, myCircles, adoptGuestCircles, reportMessage,
  decideJoin, setTitle, pinPost, pinMessage, createEvent, updateEvent, cancelEvent, rsvp, claimBringItem,
  setExternal, setDecisionStatus, previewInvite,
  createUploadTicket, sendMessage, deleteMedia, removeAvatar, registerDevice,
};
export { POST_TYPES };
