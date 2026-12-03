// Service-account OAuth2 (JWT bearer) with an in-isolate cached access token.
import { b64urlEncode, importPkcs8, signRs256 } from "./crypto.js";

const SCOPES = "https://www.googleapis.com/auth/datastore https://www.googleapis.com/auth/firebase.messaging";
let cached = { token: null, exp: 0, inflight: null };

export function parseServiceAccount(env) {
  let sa;
  try { sa = JSON.parse(env.SERVICE_ACCOUNT_JSON || ""); } catch { throw new Error("SERVICE_ACCOUNT_JSON is missing or not valid JSON"); }
  if (!sa.client_email || !sa.private_key) throw new Error("service account JSON lacks client_email/private_key");
  return sa;
}

export async function getAccessToken(env, fetchImpl = fetch) {
  const nowMs = Date.now();
  if (cached.token && nowMs < cached.exp - 60_000) return cached.token;
  if (cached.inflight) return cached.inflight;
  cached.inflight = (async () => {
    try {
      const sa = parseServiceAccount(env);
      const iat = Math.floor(Date.now() / 1000);
      const head = b64urlEncode(JSON.stringify({ alg: "RS256", typ: "JWT", kid: sa.private_key_id }));
      const claims = b64urlEncode(JSON.stringify({ iss: sa.client_email, scope: SCOPES, aud: "https://oauth2.googleapis.com/token", iat, exp: iat + 3600 }));
      const sig = await signRs256(await importPkcs8(sa.private_key), `${head}.${claims}`);
      const res = await Reflect.apply(fetchImpl, globalThis, ["https://oauth2.googleapis.com/token", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: `grant_type=${encodeURIComponent("urn:ietf:params:oauth:grant-type:jwt-bearer")}&assertion=${head}.${claims}.${sig}`,
      }]);
      if (!res.ok) throw new Error(`token exchange failed: ${res.status}`);
      const j = await res.json();
      cached.token = j.access_token;
      cached.exp = Date.now() + (j.expires_in || 3600) * 1000;
      return cached.token;
    } finally { cached.inflight = null; }
  })();
  return cached.inflight;
}

/**
 * A Firebase custom token for [uid], signed with the service account (no network). The app signs in with it to come
 * back as the same account (registerDevice). Firebase accepts it for an hour; it can't be used for anything else.
 */
export async function mintCustomToken(env, uid, nowSec = Math.floor(Date.now() / 1000)) {
  if (typeof uid !== "string" || !uid || uid.length > 128) throw new Error("bad uid");
  const sa = parseServiceAccount(env);
  const head = b64urlEncode(JSON.stringify({ alg: "RS256", typ: "JWT", ...(sa.private_key_id ? { kid: sa.private_key_id } : {}) }));
  const claims = b64urlEncode(JSON.stringify({
    iss: sa.client_email, sub: sa.client_email,
    aud: "https://identitytoolkit.googleapis.com/google.identity.identitytoolkit.v1.IdentityToolkit",
    iat: nowSec, exp: nowSec + 3600, uid,
  }));
  const sig = await signRs256(await importPkcs8(sa.private_key), `${head}.${claims}`);
  return `${head}.${claims}.${sig}`;
}
