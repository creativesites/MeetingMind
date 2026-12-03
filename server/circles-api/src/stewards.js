// A circle always has someone who can run it (docs/CIRCLES_ACCOUNT_RECOVERY.md, "Admin succession").
//
// When no owner or admin has opened Circles for STEWARD_IDLE_DAYS, the most senior active member becomes the owner:
// a moderator first, then whoever joined earliest. The previous owner stays an admin, so if they come back they can
// still run the circle. Checked at most once a day per circle, when any member opens Circles (myCircles).
import { w } from "./firestore.js";
import { pushToUsers } from "./fcm.js";

export const STEWARD_IDLE_DAYS = 30;
const DAY = 86_400_000;
const STEWARD = new Set(["owner", "admin"]);
const RANK = { moderator: 0, member: 1 };
const ms = (d) => (d instanceof Date ? d.getTime() : typeof d === "number" ? d : d ? new Date(d).getTime() : NaN);

/**
 * Who should become the owner, or null when the circle is fine. Pure.
 * members: [{ uid, role, joinedAt }]; seen: Map uid -> last seen (Date|ms|undefined);
 * since: when this circle started being watched (a member never seen counts as seen then, so nobody is promoted
 * just because the Worker started tracking).
 */
export function pickSteward({ members, seen, nowMs, since, idleDays = STEWARD_IDLE_DAYS }) {
  const cutoff = nowMs - idleDays * DAY;
  const active = (uid) => {
    const t = ms(seen.get(uid));
    return (Number.isFinite(t) ? t : ms(since)) >= cutoff;
  };
  if (members.some((m) => STEWARD.has(m.role) && active(m.uid))) return null;
  const candidates = members
    .filter((m) => !STEWARD.has(m.role) && active(m.uid))
    .sort((a, b) => (RANK[a.role] ?? 1) - (RANK[b.role] ?? 1) || (ms(a.joinedAt) || 0) - (ms(b.joinedAt) || 0) || (a.uid < b.uid ? -1 : 1));
  return candidates[0]?.uid ?? null;
}

/** Runs the check for one circle if it is due. Returns the promoted uid, or null. */
export async function ensureSteward(ctx, circleId) {
  const path = `circles/${circleId}`;
  const nowMs = ctx.now.getTime();
  let promoted = null;
  let circleName = "";
  await ctx.db.runTx(async (tx) => {
    promoted = null;
    const circle = await tx.get(path);
    if (!circle || circle.data.closed) return [];
    if (nowMs - (ms(circle.data.stewardCheckedAt) || 0) < DAY) return [];
    const since = circle.data.stewardWatchSince || ctx.now;
    const members = (await tx.query({ parent: path, collection: "members", limit: 50 })).map((m) => ({ uid: m.id, ...m.data }));
    const metas = await ctx.db.batchGet(members.map((m) => `userMeta/${m.uid}`));
    const seen = new Map(members.map((m, i) => [m.uid, metas[i]?.data.lastSeenAt]));
    const pick = pickSteward({ members, seen, nowMs, since, idleDays: idleDaysOf(ctx.env) });
    const writes = [w.update(path, { stewardCheckedAt: ctx.now, stewardWatchSince: since })];
    if (!pick) return writes;
    promoted = pick;
    circleName = circle.data.name || "";
    const previousOwner = circle.data.ownerUid;
    writes.push(w.update(`${path}/members/${pick}`, { role: "owner" }));
    writes.push(w.update(path, { ownerUid: pick, stewardCheckedAt: ctx.now, stewardWatchSince: since }));
    if (previousOwner && previousOwner !== pick && members.some((m) => m.uid === previousOwner)) {
      writes.push(w.update(`${path}/members/${previousOwner}`, { role: "admin" }));
    }
    writes.push(w.create(`${path}/audit/steward-${nowMs}`, { kind: "steward_promoted", uid: pick, previousOwner: previousOwner || null, at: ctx.now }));
    return writes;
  });
  if (promoted && ctx.fcm && ctx.defer) {
    ctx.defer(pushToUsers({
      db: ctx.db, fcm: ctx.fcm, uids: [promoted], max: 5,
      message: { title: circleName || "Your circle", body: "Its admins have been away a while, so you now look after it.", data: { kind: "role", circleId } },
    }));
  }
  return promoted;
}

function idleDaysOf(env) {
  const n = parseInt(env?.STEWARD_IDLE_DAYS || "", 10);
  return Number.isFinite(n) && n >= 7 ? n : STEWARD_IDLE_DAYS;
}
