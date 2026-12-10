// Who may be notified about what. Pure: no I/O. Preferences live on users/{uid}.notify (owner-readable, Worker-written),
// so other members never see who muted what, and one read per recipient (already made for tokens) decides delivery.
// Model and reasons: design/circles-notifications-audit.md.
import { ApiError } from "./errors.js";

/** The categories a person can turn on or off. Each maps to pushes that really exist. */
export const CATS = ["messages", "mentions", "replies", "posts", "comments", "prayer", "important"];
/** Categories that reach a muted circle when breakThrough is on. */
export const BREAK_THROUGH = ["mentions", "replies", "important"];
export const MODES = ["all", "custom", "muted"];
export const DEFAULT_CATS = { messages: true, mentions: true, replies: true, posts: true, comments: false, prayer: true, important: true };
export const DEFAULTS = Object.freeze({
  v: 1, enabled: true, cats: DEFAULT_CATS, breakThrough: true,
  quiet: { on: false, start: "22:00", end: "07:00", tz: "UTC" }, preview: "names", circles: {},
});
const MAX_CIRCLES = 40;
const HHMM = /^([01][0-9]|2[0-3]):[0-5][0-9]$/;
const CIRCLE_ID = /^[A-Za-z0-9_-]{1,40}$/;

/** Android channel per category. Channel ids are created by the app (CirclesNotifier). */
export const CHANNEL = {
  messages: "circles_chat", mentions: "circles_mentions", replies: "circles_mentions",
  posts: "circles_posts", comments: "circles_posts", prayer: "circles", important: "circles_important",
};

const bad = (msg) => new ApiError(400, "bad_request", msg);
const bool = (v, d) => (typeof v === "boolean" ? v : d);

function cats(raw, base = DEFAULT_CATS) {
  const out = {};
  for (const c of CATS) out[c] = bool(raw?.[c], base[c]);
  return out;
}

export function validTz(tz) {
  if (typeof tz !== "string" || tz.length > 64 || !/^[A-Za-z0-9_+\-/]+$/.test(tz)) return false;
  try { new Intl.DateTimeFormat("en-GB", { timeZone: tz }); return true; } catch { return false; }
}

/** Fills defaults and drops anything unknown. Safe on any stored value, including none. */
export function normalizePrefs(raw) {
  const r = raw && typeof raw === "object" ? raw : {};
  const q = r.quiet && typeof r.quiet === "object" ? r.quiet : {};
  const circles = {};
  if (r.circles && typeof r.circles === "object") {
    for (const [id, c] of Object.entries(r.circles).slice(0, MAX_CIRCLES)) {
      if (!CIRCLE_ID.test(id) || !c || typeof c !== "object") continue;
      circles[id] = { mode: MODES.includes(c.mode) ? c.mode : "all", cats: cats(c.cats) };
    }
  }
  return {
    v: 1,
    enabled: bool(r.enabled, true),
    cats: cats(r.cats),
    breakThrough: bool(r.breakThrough, true),
    quiet: {
      on: bool(q.on, false),
      start: HHMM.test(q.start) ? q.start : DEFAULTS.quiet.start,
      end: HHMM.test(q.end) ? q.end : DEFAULTS.quiet.end,
      tz: validTz(q.tz) ? q.tz : "UTC",
    },
    preview: r.preview === "hidden" ? "hidden" : "names",
    circles,
  };
}

/** Applies a validated patch of the global settings (not the per-circle ones). Throws 400 on a bad value. */
export function applyGlobalPatch(current, patch) {
  if (!patch || typeof patch !== "object") throw bad("prefs must be an object");
  const next = normalizePrefs(current);
  if ("enabled" in patch) { if (typeof patch.enabled !== "boolean") throw bad("enabled must be true or false"); next.enabled = patch.enabled; }
  if ("breakThrough" in patch) { if (typeof patch.breakThrough !== "boolean") throw bad("breakThrough must be true or false"); next.breakThrough = patch.breakThrough; }
  if ("preview" in patch) { if (!["names", "hidden"].includes(patch.preview)) throw bad("preview must be names or hidden"); next.preview = patch.preview; }
  if ("cats" in patch) {
    if (!patch.cats || typeof patch.cats !== "object") throw bad("cats must be an object");
    for (const [k, v] of Object.entries(patch.cats)) {
      if (!CATS.includes(k) || typeof v !== "boolean") throw bad(`Unknown or bad category: ${k}`);
      next.cats[k] = v;
    }
  }
  if ("quiet" in patch) {
    const q = patch.quiet;
    if (!q || typeof q !== "object") throw bad("quiet must be an object");
    if ("on" in q) { if (typeof q.on !== "boolean") throw bad("quiet.on must be true or false"); next.quiet.on = q.on; }
    if ("start" in q) { if (!HHMM.test(q.start)) throw bad("quiet.start must be HH:MM"); next.quiet.start = q.start; }
    if ("end" in q) { if (!HHMM.test(q.end)) throw bad("quiet.end must be HH:MM"); next.quiet.end = q.end; }
    if ("tz" in q) { if (!validTz(q.tz)) throw bad("quiet.tz must be a time zone"); next.quiet.tz = q.tz; }
  }
  return next;
}

/** Sets one circle's settings. mode "all" with no custom categories removes the entry (the default). */
export function applyCirclePatch(current, circleId, patch) {
  if (!CIRCLE_ID.test(circleId || "")) throw bad("Invalid circleId");
  if (!patch || typeof patch !== "object" || !MODES.includes(patch.mode)) throw bad("mode must be all, custom or muted");
  const next = normalizePrefs(current);
  const prev = next.circles[circleId];
  let c;
  if (patch.cats !== undefined) {
    if (!patch.cats || typeof patch.cats !== "object") throw bad("cats must be an object");
    c = cats(prev?.cats || next.cats);
    for (const [k, v] of Object.entries(patch.cats)) {
      if (!CATS.includes(k) || typeof v !== "boolean") throw bad(`Unknown or bad category: ${k}`);
      c[k] = v;
    }
  } else c = cats(prev?.cats || next.cats);
  if (patch.mode === "all") delete next.circles[circleId];
  else {
    if (!prev && Object.keys(next.circles).length >= MAX_CIRCLES) throw bad("Too many circle settings");
    next.circles[circleId] = { mode: patch.mode, cats: c };
  }
  return next;
}

export function forgetCircle(current, circleId) {
  const next = normalizePrefs(current);
  delete next.circles[circleId];
  return next;
}

/** Minutes since local midnight in [tz] at [nowMs]. */
export function localMinutes(nowMs, tz) {
  try {
    const parts = new Intl.DateTimeFormat("en-GB", { timeZone: tz, hour: "2-digit", minute: "2-digit", hourCycle: "h23" }).formatToParts(new Date(nowMs));
    const h = Number(parts.find((p) => p.type === "hour")?.value);
    const m = Number(parts.find((p) => p.type === "minute")?.value);
    return h * 60 + m;
  } catch {
    const d = new Date(nowMs); return d.getUTCHours() * 60 + d.getUTCMinutes();
  }
}
const mins = (hhmm) => Number(hhmm.slice(0, 2)) * 60 + Number(hhmm.slice(3, 5));

/** True inside quiet hours. A window that crosses midnight (22:00 to 07:00) works; start == end means none. */
export function inQuiet(quiet, nowMs) {
  if (!quiet?.on) return false;
  const s = mins(quiet.start); const e = mins(quiet.end);
  if (s === e) return false;
  const t = localMinutes(nowMs, quiet.tz);
  return s < e ? t >= s && t < e : t >= s || t < e;
}

/**
 * Whether one push may be sent. [prefs] is users/{uid}.notify (any shape), [circleId] null for pushes about no one
 * circle (the prayer digest), [legacyMuted] the old members.muted switch, used until the person has their own
 * setting for that circle. -> { send, reason }.
 */
export function pushDecision(rawPrefs, circleId, cat, nowMs, legacyMuted = false) {
  if (!CATS.includes(cat)) return { send: false, reason: "unknown_category" };
  const p = normalizePrefs(rawPrefs);
  if (!p.enabled) return { send: false, reason: "all_off" };
  if (inQuiet(p.quiet, nowMs)) return { send: false, reason: "quiet_hours" };
  const c = circleId ? p.circles[circleId] : null;
  const mode = c ? c.mode : legacyMuted ? "muted" : "all";
  if (mode === "muted") {
    if (p.breakThrough && BREAK_THROUGH.includes(cat) && p.cats[cat]) return { send: true, reason: "break_through" };
    return { send: false, reason: "circle_muted" };
  }
  if (mode === "custom") return c.cats[cat] ? { send: true, reason: "circle_custom" } : { send: false, reason: "circle_category_off" };
  return p.cats[cat] ? { send: true, reason: "on" } : { send: false, reason: "category_off" };
}

/** What a hidden preview says: the circle's name stays as the title, nobody's name is shown. */
export function hiddenBody(cat) {
  switch (cat) {
    case "messages": return "New messages";
    case "mentions": return "You were mentioned";
    case "replies": return "New reply for you";
    case "posts": return "New post";
    case "comments": return "New comments";
    case "prayer": return "Prayer update";
    default: return "Something needs you";
  }
}

/**
 * Groups bursts per person and thread. [state] is { "<uid>|<thread>": [lastSentMs, waiting] } for one circle.
 * Returns { send: Map<key, waitingCount>, state } — keys that may send now (with how many were held back since
 * the last one), and the next state to store. Entries older than an hour are dropped.
 */
export function burst(state, keys, nowMs, windowMs = 30_000) {
  const next = {};
  for (const [k, v] of Object.entries(state || {})) if (Array.isArray(v) && nowMs - v[0] < 3_600_000) next[k] = v;
  const send = new Map();
  for (const k of keys) {
    const cur = next[k];
    if (cur && nowMs - cur[0] < windowMs) next[k] = [cur[0], (cur[1] || 0) + 1];
    else { send.set(k, cur ? cur[1] || 0 : 0); next[k] = [nowMs, 0]; }
  }
  return { send, state: next };
}
