// Sending Circles pushes with each person's preferences applied before anything leaves the Worker.
// Recipients come from the members collection, so someone who left or was removed is never sent anything.
import { w } from "./firestore.js";
import { pushDecision, hiddenBody, CHANNEL, burst } from "./notify.js";
import { LIMITS } from "./logic.js";

const C = (id) => `circles/${id}`;
export const maxPush = (env) => Math.max(0, parseInt(env?.NOTIFY_MAX || "30", 10) || 30);

/**
 * recipients: [{ uid, cat, legacyMuted?, thread? }]. A recipient with a thread is grouped per person and thread
 * (30 s): the first push goes at once, later ones in the window are held, and the next one says how many.
 * build(cat, waiting) -> { title?, body, data, tag? }. Returns { sent, held, skipped: { reason: n } }.
 */
export async function deliver({ db, fcm, kv, env, circleId, title, recipients, build, nowMs, windowMs = 30_000 }) {
  const out = { sent: 0, held: 0, skipped: {} };
  try {
    const seen = new Set();
    const list = recipients.filter((r) => r && r.uid && !seen.has(r.uid) && seen.add(r.uid));
    if (!list.length || !fcm) return out;
    const docs = await db.batchGet(list.map((r) => `users/${r.uid}`));
    const allowed = [];
    list.forEach((r, i) => {
      const d = docs[i]?.data;
      const decision = pushDecision(d?.notify, circleId, r.cat, nowMs, !!r.legacyMuted);
      if (!decision.send) { out.skipped[decision.reason] = (out.skipped[decision.reason] || 0) + 1; return; }
      const tokens = Array.isArray(d?.fcmTokens) ? d.fcmTokens : [];
      if (!tokens.length) { out.skipped.no_token = (out.skipped.no_token || 0) + 1; return; }
      allowed.push({ ...r, tokens, hidden: d?.notify?.preview === "hidden" });
    });
    // Bursts: one KV read and write per call, for the whole circle.
    const threaded = allowed.filter((r) => r.thread);
    let waiting = new Map();
    if (threaded.length && kv && circleId) {
      const key = `burst:${circleId}`;
      let state = {};
      try { state = JSON.parse((await kv.get(key)) || "{}"); } catch { state = {}; }
      const res = burst(state, threaded.map((r) => `${r.uid}|${r.thread}`), nowMs, windowMs);
      waiting = res.send;
      try { await kv.put(key, JSON.stringify(res.state), { expirationTtl: 3600 }); } catch { /* grouping is best effort */ }
    }
    const max = maxPush(env);
    const sends = [];
    for (const r of allowed) {
      let n = 0;
      if (r.thread && kv && circleId) {
        const k = `${r.uid}|${r.thread}`;
        if (!waiting.has(k)) { out.held++; continue; }
        n = waiting.get(k);
      }
      const m = build(r.cat, n, r.uid);
      if (!m) continue;
      const tag = m.tag ? String(m.tag).slice(0, 64) : null;
      const message = {
        title: m.title || title,
        body: r.hidden ? hiddenBody(r.cat) : m.body,
        // cat and tag travel in data too, so a push the app shows itself (app open) lands on the same channel and
        // replaces the same notification as one the system showed.
        data: { ...m.data, cat: r.cat, ...(tag ? { tag } : {}) },
        lane: CHANNEL[r.cat], // the Android notification channel
        tag,
      };
      for (const t of r.tokens) if (sends.length < max) sends.push({ uid: r.uid, token: t, message });
    }
    const results = await Promise.all(sends.map((s) => fcm.send(s.token, s.message)));
    const dead = new Map();
    results.forEach((res, i) => { if (res === "dead") dead.set(sends[i].uid, [...(dead.get(sends[i].uid) || []), sends[i].token]); });
    if (dead.size) await db.commit([...dead].map(([uid, toks]) => w.update(`users/${uid}`, {}, { removeFromArray: { fcmTokens: toks } })));
    out.sent = results.filter((x) => x === "ok").length;
  } catch { /* a push never fails the request that caused it */ }
  return out;
}

/** Every member but [excludeUid], with the old mute switch carried along. */
export async function circleMembers(db, circleId, excludeUid) {
  const ms = await db.query({ parent: C(circleId), collection: "members", limit: LIMITS.membersPerCircle });
  return ms.filter((m) => m.id !== excludeUid).map((m) => ({ uid: m.id, legacyMuted: m.data.muted === true, role: m.data.role }));
}
