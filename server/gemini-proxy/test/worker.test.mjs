import test from 'node:test';
import assert from 'node:assert/strict';
import { handle, UsageLedger, Founders } from '../worker.js';

const NOW = Date.UTC(2026, 9, 14, 12);
const INSTALL = '123e4567-e89b-12d3-a456-426614174000';

/** A Durable Object namespace in memory: one instance per name. */
function namespace(Cls) {
  const instances = new Map();
  return {
    idFromName: (n) => n,
    get(id) {
      if (!instances.has(id)) {
        const store = new Map();
        const state = { storage: { get: async (k) => store.get(k), put: async (k, v) => { store.set(k, structuredClone(v)); } } };
        instances.set(id, new Cls(state));
      }
      const inst = instances.get(id);
      return { fetch: (url, init) => inst.fetch(new Request(url, init)) };
    }
  };
}

function makeEnv(extra = {}) {
  return {
    GEMINI_API_KEY: 'REALKEY',
    RC_SECRET_KEY: 'rc_secret',
    ALLOWED_MODELS: 'gemini-3.5-transcribe,gemini-3.6-flash',
    PLAN_ALLOWANCES: JSON.stringify({ free: { audioSeconds: 0, actions: 2 }, pro: { audioSeconds: 100, actions: 3 } }),
    FOUNDER_LIMIT: '0',
    LEDGER: namespace(UsageLedger),
    FOUNDERS: namespace(Founders),
    ...extra
  };
}

/** Records every upstream call; answers from a route table. */
function upstream(routes = {}) {
  const calls = [];
  const fn = async (input, init = {}) => {
    const u = String(input);
    calls.push({ url: u, init });
    for (const [prefix, answer] of Object.entries(routes)) if (u.startsWith(prefix)) return typeof answer === 'function' ? answer(u, init) : answer.clone();
    return new Response('{}', { status: 200 });
  };
  fn.calls = calls;
  return fn;
}

const rcAnswer = (entitlements) => new Response(JSON.stringify({ subscriber: { entitlements } }), { status: 200 });
const proEnt = { pro: { expires_date: '2026-11-14T00:00:00Z' } };

const textBody = JSON.stringify({ contents: [{ parts: [{ text: 'summarise' }] }] });
const audioBody = JSON.stringify({ contents: [{ parts: [{ fileData: { fileUri: 'u' } }] }], generationConfig: { audioTranscriptionConfig: {} } });
const genUrl = 'https://proxy.test/v1beta/models/gemini-3.6-flash:generateContent';
const req = (url, init = {}, headers = {}) => new Request(url, { ...init, headers: { 'X-Install-Id': INSTALL, ...headers } });
const generate = (body, headers = {}) => req(genUrl, { method: 'POST', body }, headers);

test('without its secrets or allowances the proxy refuses to serve', async () => {
  assert.equal((await handle(generate(textBody), makeEnv({ GEMINI_API_KEY: '' }), { now: NOW, fetch: upstream() })).status, 503);
  assert.equal((await handle(generate(textBody), makeEnv({ PLAN_ALLOWANCES: undefined }), { now: NOW, fetch: upstream() })).status, 503);
});

test('unknown routes and bad ids are rejected before anything is spent', async () => {
  const f = upstream();
  assert.equal((await handle(req('https://proxy.test/v1beta/models'), makeEnv(), { now: NOW, fetch: f })).status, 404);
  assert.equal((await handle(new Request(genUrl, { method: 'POST', body: textBody }), makeEnv(), { now: NOW, fetch: f })).status, 400);
  assert.equal((await handle(generate(textBody, { 'X-RC-User': 'bad id!' }), makeEnv(), { now: NOW, fetch: f })).status, 400);
  assert.equal(f.calls.length, 0);
});

test('a free install cannot use audio at all, and Google is never called', async () => {
  const f = upstream();
  const res = await handle(generate(audioBody), makeEnv(), { now: NOW, fetch: f });
  assert.equal(res.status, 402);
  assert.equal((await res.json()).error, 'upgrade_required');
  assert.equal(res.headers.get('X-Allowance'), 'exhausted');
  assert.equal(f.calls.length, 0);
});

test('a free install gets its small action allowance, then 429', async () => {
  const env = makeEnv();
  const f = upstream({ 'https://generativelanguage.googleapis.com/v1beta/models': new Response('{"candidates":[]}', { status: 200 }) });
  for (let i = 0; i < 2; i++) assert.equal((await handle(generate(textBody), env, { now: NOW, fetch: f })).status, 200);
  const res = await handle(generate(textBody), env, { now: NOW, fetch: f });
  assert.equal(res.status, 429);
  assert.equal((await res.json()).error, 'allowance_used_up');
});

test('a paying person is recognised, charged per action, and sees their usage', async () => {
  const env = makeEnv();
  const f = upstream({
    'https://api.revenuecat.com': () => rcAnswer(proEnt),
    'https://generativelanguage.googleapis.com/v1beta/models': new Response('{"candidates":[]}', { status: 200 })
  });
  const res = await handle(generate(textBody, { 'X-RC-User': '$RCAnonymousID:abc' }), env, { now: NOW, fetch: f });
  assert.equal(res.status, 200);
  assert.equal(res.headers.get('X-Plan'), 'pro');
  assert.equal(res.headers.get('X-Usage-Actions-Used'), '1');
  assert.equal(res.headers.get('X-Usage-Actions-Limit'), '3');
  const usage = await (await handle(req('https://proxy.test/usage', {}, { 'X-RC-User': '$RCAnonymousID:abc' }), env, { now: NOW, fetch: f })).json();
  assert.equal(usage.plan, 'pro');
  assert.equal(usage.usage.actions, 1);
});

test('the Google key is added server-side and never sent by the client', async () => {
  const f = upstream({ 'https://generativelanguage.googleapis.com/v1beta/models': new Response('{}', { status: 200 }) });
  await handle(generate(textBody), makeEnv(), { now: NOW, fetch: f });
  const call = f.calls.find((c) => c.url.includes('generateContent'));
  assert.ok(call.url.includes('key=REALKEY'));
  assert.ok(!JSON.stringify(call.init.headers ?? {}).includes('Install'));
});

test('audio is charged by the seconds Gemini billed, once per operation id', async () => {
  const env = makeEnv();
  const answer = () => new Response(JSON.stringify({ usageMetadata: { promptTokensDetails: [{ modality: 'AUDIO', tokenCount: 1600 }] } }), { status: 200 });
  const f = upstream({
    'https://api.revenuecat.com': () => rcAnswer(proEnt),
    'https://generativelanguage.googleapis.com/v1beta/models': answer
  });
  const h = { 'X-RC-User': 'u1', 'X-Operation-Id': 'op-aaaaaaaa' };
  const first = await handle(generate(audioBody, h), env, { now: NOW, fetch: f });
  assert.equal(first.headers.get('X-Usage-Audio-Used'), '50');
  const retry = await handle(generate(audioBody, h), env, { now: NOW, fetch: f });
  assert.equal(retry.headers.get('X-Usage-Audio-Used'), '50', 'a retried operation is not charged twice');
  const next = await handle(generate(audioBody, { 'X-RC-User': 'u1', 'X-Operation-Id': 'op-bbbbbbbb' }), env, { now: NOW, fetch: f });
  assert.equal(next.headers.get('X-Usage-Audio-Used'), '100');
  const over = await handle(generate(audioBody, { 'X-RC-User': 'u1', 'X-Operation-Id': 'op-cccccccc' }), env, { now: NOW, fetch: f });
  assert.equal(over.status, 429);
});

test('a failed upstream call is passed on and not charged', async () => {
  const env = makeEnv();
  const f = upstream({ 'https://generativelanguage.googleapis.com/v1beta/models': new Response('{"error":"busy"}', { status: 503 }) });
  const res = await handle(generate(textBody), env, { now: NOW, fetch: f });
  assert.equal(res.status, 503);
  assert.equal(res.headers.get('X-Usage-Actions-Used'), '0');
});

test('models outside the allowlist are refused', async () => {
  const res = await handle(req('https://proxy.test/v1beta/models/gemini-ultra:generateContent', { method: 'POST', body: textBody }), makeEnv(), { now: NOW, fetch: upstream() });
  assert.equal(res.status, 403);
});

test('if RevenueCat cannot be asked, a paying person is not treated as free', async () => {
  const f = upstream({ 'https://api.revenuecat.com': new Response('boom', { status: 500 }) });
  const res = await handle(generate(textBody, { 'X-RC-User': 'u1' }), makeEnv(), { now: NOW, fetch: f });
  assert.equal(res.status, 503);
  assert.equal((await res.json()).error, 'entitlement_check_failed');
});

test('the upload start hands the client a proxy URL with no API key in it', async () => {
  const env = makeEnv();
  const f = upstream({
    'https://api.revenuecat.com': () => rcAnswer(proEnt),
    'https://generativelanguage.googleapis.com/upload/v1beta/files': () => new Response('{}', {
      status: 200,
      headers: { 'x-goog-upload-url': 'https://generativelanguage.googleapis.com/upload/v1beta/files?key=REALKEY&upload_id=abc&upload_protocol=resumable' }
    })
  });
  const res = await handle(req('https://proxy.test/upload/v1beta/files', { method: 'POST', body: '{"file":{}}' }, { 'X-RC-User': 'u1', 'X-Goog-Upload-Command': 'start' }), env, { now: NOW, fetch: f });
  const handed = res.headers.get('X-Goog-Upload-URL');
  assert.ok(handed.startsWith('https://proxy.test/upload-session?u='));
  assert.ok(!handed.includes('REALKEY'));
});

test('the upload-session route will not reach anywhere but Google uploads', async () => {
  const f = upstream({ 'https://api.revenuecat.com': () => rcAnswer(proEnt) });
  const evil = `https://proxy.test/upload-session?u=${encodeURIComponent('https://evil.example/upload/v1beta/files')}`;
  const res = await handle(req(evil, { method: 'POST', body: 'x' }, { 'X-RC-User': 'u1' }), makeEnv(), { now: NOW, fetch: f });
  assert.equal(res.status, 400);
  assert.ok(!f.calls.some((c) => c.url.includes('evil.example')));
});

test('the first N paying people get the founder bonus, later ones do not', async () => {
  const env = makeEnv({ FOUNDER_LIMIT: '1', FOUNDER_DAYS: '90' });
  const f = upstream({
    'https://api.revenuecat.com': () => rcAnswer({ pro: { expires_date: '2027-12-01T00:00:00Z' } }),
    'https://generativelanguage.googleapis.com/v1beta/models': new Response('{}', { status: 200 })
  });
  const first = await handle(generate(textBody, { 'X-RC-User': 'early' }), env, { now: NOW, fetch: f });
  assert.equal(first.headers.get('X-Usage-Actions-Limit'), '4'); // 3 x 1.5, floored
  assert.equal(first.headers.get('X-Founder-Until'), String(NOW + 90 * 86_400_000));
  const late = await handle(generate(textBody, { 'X-RC-User': 'late' }), env, { now: NOW, fetch: f });
  assert.equal(late.headers.get('X-Usage-Actions-Limit'), '3');
  assert.equal(late.headers.get('X-Founder-Until'), null);
  // The founder keeps it on later visits, and it ends on its date.
  const again = await handle(generate(textBody, { 'X-RC-User': 'early' }), env, { now: NOW + 1000, fetch: f });
  assert.equal(again.headers.get('X-Usage-Actions-Limit'), '4');
  const ended = await handle(generate(textBody, { 'X-RC-User': 'early' }), env, { now: NOW + 91 * 86_400_000, fetch: f });
  assert.equal(ended.headers.get('X-Usage-Actions-Limit'), '3');
});

test('streaming generate passes SSE upstream untouched and charges once on 200', async () => {
  const env = makeEnv({ ALLOWED_MODELS: 'gemini-3.8-flash' });
  const sseBody = 'data: {"candidates":[{"content":{"parts":[{"text":"Hello"}]}}]}\n\n';
  const f = upstream({
    'https://api.revenuecat.com': () => rcAnswer(proEnt),
    'https://generativelanguage.googleapis.com/v1beta/models': new Response(sseBody, {
      status: 200,
      headers: { 'content-type': 'text/event-stream' }
    })
  });
  const res = await handle(
    req('https://proxy.test/v1beta/models/gemini-3.8-flash:streamGenerateContent?alt=sse', { method: 'POST', body: textBody }, { 'X-RC-User': 'u_stream', 'X-Operation-Id': 'op-stream-1' }),
    env,
    { now: NOW, fetch: f }
  );
  assert.equal(res.status, 200);
  assert.ok(res.headers.get('content-type').includes('text/event-stream'));
  assert.equal(res.headers.get('X-Usage-Actions-Used'), '1');
  assert.equal(await res.text(), sseBody);
  const call = f.calls.find((c) => c.url.includes('streamGenerateContent'));
  assert.ok(call.url.includes('alt=sse'));
  assert.ok(call.url.includes('key=REALKEY'));
});

test('usage resets with the calendar month', async () => {
  const env = makeEnv();
  const f = upstream({ 'https://generativelanguage.googleapis.com/v1beta/models': new Response('{}', { status: 200 }) });
  for (let i = 0; i < 2; i++) await handle(generate(textBody), env, { now: NOW, fetch: f });
  assert.equal((await handle(generate(textBody), env, { now: NOW, fetch: f })).status, 429);
  const nextMonth = await handle(generate(textBody), env, { now: Date.UTC(2026, 10, 2), fetch: f });
  assert.equal(nextMonth.status, 200);
});

test('right after a purchase, /usage with X-Plan-Refresh skips the five-minute plan cache', async () => {
  const kv = new Map();
  const CACHE = { get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, v); } };
  const env = makeEnv({ CACHE });
  let entitlements = {};
  const f = upstream({ 'https://api.revenuecat.com': () => rcAnswer(entitlements) });
  const usage = (headers) => handle(req('https://proxy.test/usage', {}, { 'X-RC-User': '$RCAnonymousID:abc', ...headers }), env, { now: NOW, fetch: f }).then((r) => r.json());
  assert.equal((await usage()).plan, 'free');
  entitlements = proEnt; // the person buys Pro
  assert.equal((await usage()).plan, 'free', 'a plain call still reads the cache');
  assert.equal((await usage({ 'X-Plan-Refresh': '1' })).plan, 'pro');
  assert.equal((await usage()).plan, 'pro', 'the fresh answer replaced the cache');
});

test('X-Plan-Refresh is ignored outside /usage, so generate calls keep using the cache', async () => {
  const kv = new Map([['rc:$RCAnonymousID:abc', 'free']]);
  const CACHE = { get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, v); } };
  const f = upstream({ 'https://api.revenuecat.com': () => rcAnswer(proEnt), 'https://generativelanguage.googleapis.com/v1beta/models': new Response('{"candidates":[]}', { status: 200 }) });
  const res = await handle(generate(textBody, { 'X-RC-User': '$RCAnonymousID:abc', 'X-Plan-Refresh': '1' }), makeEnv({ CACHE }), { now: NOW, fetch: f });
  assert.equal(res.headers.get('X-Plan'), 'free');
  assert.equal(f.calls.filter((c) => c.url.startsWith('https://api.revenuecat.com')).length, 0);
});

// --- Live voice tokens (Pray with me, the companion, Zuri voice) ---
const liveUrl = 'https://proxy.test/v1beta/live-token';
const liveReq = (body, headers = {}) => req(liveUrl, { method: 'POST', body: JSON.stringify(body) }, headers);
const liveEnv = (extra = {}) => makeEnv({ ALLOWED_MODELS: 'gemini-3.8-live', LIVE_SESSION_ACTIONS: '2', PLAN_ALLOWANCES: JSON.stringify({ free: { audioSeconds: 0, actions: 0 }, pro: { audioSeconds: 100, actions: 3 } }), ...extra });

test('a Pro user gets a live token; the Google key never reaches the phone', async () => {
  const up = upstream({
    'https://api.revenuecat.com': rcAnswer(proEnt),
    'https://generativelanguage.googleapis.com/v1beta/auth_tokens': new Response(JSON.stringify({ name: 'auth_tokens/abc' }), { status: 200 })
  });
  const res = await handle(liveReq({ model: 'gemini-3.8-live' }, { 'X-RC-User': 'rc1', 'X-Operation-Id': 'conv-00000001' }), liveEnv(), { fetch: up, now: NOW });
  assert.equal(res.status, 200);
  const text = await res.text();
  assert.ok(!text.includes('REALKEY'));
  const out = JSON.parse(text);
  assert.equal(out.token, 'auth_tokens/abc');
  assert.match(out.wsUrl, /^wss:\/\/generativelanguage\.googleapis\.com\/ws\//);
  const call = up.calls.find((c) => c.url.includes('auth_tokens'));
  assert.equal(call.init.headers['x-goog-api-key'], 'REALKEY');
  const body = JSON.parse(call.init.body);
  assert.equal(body.uses, 1);
  assert.equal(body.bidiGenerateContentSetup.model, 'models/gemini-3.8-live');
  assert.equal(res.headers.get('X-Usage-Actions-Used'), '2');
});

test('one conversation is charged once however often it asks for a token', async () => {
  const env = liveEnv();
  const up = upstream({
    'https://api.revenuecat.com': rcAnswer(proEnt),
    'https://generativelanguage.googleapis.com/v1beta/auth_tokens': () => new Response(JSON.stringify({ name: 'auth_tokens/x' }), { status: 200 })
  });
  const h = { 'X-RC-User': 'rc1', 'X-Operation-Id': 'conv-00000002' };
  await handle(liveReq({ model: 'gemini-3.8-live' }, h), env, { fetch: up, now: NOW });
  const again = await handle(liveReq({ model: 'gemini-3.8-live' }, h), env, { fetch: up, now: NOW });
  assert.equal(again.status, 200);
  assert.equal(again.headers.get('X-Usage-Actions-Used'), '2');
});

test('a plan without actions is told to upgrade and no token is minted', async () => {
  const up = upstream();
  const res = await handle(liveReq({ model: 'gemini-3.8-live' }), liveEnv(), { fetch: up, now: NOW });
  assert.equal(res.status, 402);
  assert.equal(up.calls.filter((c) => c.url.includes('auth_tokens')).length, 0);
});

test('a live token for a model that is not allowed is refused', async () => {
  const up = upstream({ 'https://api.revenuecat.com': rcAnswer(proEnt) });
  const res = await handle(liveReq({ model: 'gemini-4-carbon' }, { 'X-RC-User': 'rc1' }), liveEnv(), { fetch: up, now: NOW });
  assert.equal(res.status, 403);
});

test('Google refusing the token is passed on as a failure and not charged', async () => {
  const up = upstream({
    'https://api.revenuecat.com': rcAnswer(proEnt),
    'https://generativelanguage.googleapis.com/v1beta/auth_tokens': new Response('{"error":{}}', { status: 400 })
  });
  const res = await handle(liveReq({ model: 'gemini-3.8-live' }, { 'X-RC-User': 'rc1' }), liveEnv(), { fetch: up, now: NOW });
  assert.equal(res.status, 502);
  assert.equal(res.headers.get('X-Usage-Actions-Used'), '0');
});

// --- Interactions (Gemini voices for Read to Me, devotional voice, Learning and share images) ---
test('a Pro user reaches the speech and image models through the proxy, charged one action', async () => {
  const up = upstream({
    'https://api.revenuecat.com': rcAnswer(proEnt),
    'https://generativelanguage.googleapis.com/v1beta/interactions': new Response('{"steps":[]}', { status: 200 })
  });
  const env = makeEnv({ ALLOWED_MODELS: 'gemini-3.8-flash-tts' });
  const r = await handle(req('https://proxy.test/v1beta/interactions', { method: 'POST', body: JSON.stringify({ model: 'gemini-3.8-flash-tts', input: 'hi' }) }, { 'X-RC-User': 'rc1' }), env, { fetch: up, now: NOW });
  assert.equal(r.status, 200);
  assert.equal(r.headers.get('X-Usage-Actions-Used'), '1');
  const call = up.calls.find((c) => c.url.includes('/interactions'));
  assert.equal(call.init.headers['x-goog-api-key'], 'REALKEY');
  assert.ok(!call.url.includes('key='));
  const denied = await handle(req('https://proxy.test/v1beta/interactions', { method: 'POST', body: JSON.stringify({ model: 'gemini-4-carbon' }) }, { 'X-RC-User': 'rc1' }), env, { fetch: up, now: NOW });
  assert.equal(denied.status, 403);
});

test('reading notes has its own meter and never uses the monthly actions', async () => {
  const env = makeEnv({ READ_LIMITS: '{"day":2,"month":3}' });
  const f = upstream();
  const read = (at) => handle(generate(textBody, { 'X-Purpose': 'note-read' }), env, { now: at, fetch: f });
  assert.equal((await read(NOW)).status, 200);
  const second = await read(NOW);
  assert.equal(second.status, 200);
  assert.equal(second.headers.get('X-Usage-Actions-Used'), '0');
  const third = await read(NOW);
  assert.equal(third.status, 429);
  assert.equal((await third.json()).error, 'read_limit');
  assert.equal(third.headers.get('X-Allowance'), null);
  // Actions are untouched, the next day reads again, and the month still has an end.
  assert.equal((await handle(generate(textBody), env, { now: NOW, fetch: f })).status, 200);
  assert.equal((await read(NOW + 86_400_000)).status, 200);
  assert.equal((await read(NOW + 2 * 86_400_000)).status, 429);
});

test('a purpose cannot move audio or a stream off its own meter', async () => {
  const env = makeEnv({ PLAN_ALLOWANCES: JSON.stringify({ free: { audioSeconds: 0, actions: 0 } }) });
  const f = upstream();
  const headers = { 'X-Purpose': 'note-read' };
  assert.equal((await handle(generate(audioBody, headers), env, { now: NOW, fetch: f })).status, 402);
  const stream = req('https://proxy.test/v1beta/models/gemini-3.6-flash:streamGenerateContent', { method: 'POST', body: textBody }, headers);
  assert.equal((await handle(stream, env, { now: NOW, fetch: f })).status, 402);
  assert.equal(f.calls.length, 0);
});

test('a tea of twenty short replies costs one action, and the twenty-first costs another', async () => {
  const env = makeEnv({ ALLOWED_MODELS: 'gemini-3.5-flash-lite', PLAN_ALLOWANCES: JSON.stringify({ free: { audioSeconds: 0, actions: 1 } }) });
  const f = upstream();
  const url = 'https://proxy.test/v1beta/models/gemini-3.5-flash-lite:streamGenerateContent?alt=sse';
  const small = JSON.stringify({ contents: [{ parts: [{ text: 'hi' }] }], generationConfig: { maxOutputTokens: 300 } });
  const pour = (i) => handle(req(url, { method: 'POST', body: small }, { 'X-Tea-Id': 'tea-00000001', 'X-Operation-Id': `op-tea-${1000 + i}` }), env, { now: NOW, fetch: f });
  for (let i = 0; i < 20; i++) {
    const res = await pour(i);
    assert.equal(res.status, 200, `reply ${i + 1}`);
    assert.equal(res.headers.get('X-Usage-Actions-Used'), '1');
  }
  assert.equal((await pour(20)).status, 429);
});

test('a tea id does nothing for a long request or another model', async () => {
  const env = makeEnv({ ALLOWED_MODELS: 'gemini-3.5-flash-lite,gemini-3.6-flash', PLAN_ALLOWANCES: JSON.stringify({ free: { audioSeconds: 0, actions: 1 } }) });
  const f = upstream();
  const send = (model, maxOutputTokens, op) => handle(
    req(`https://proxy.test/v1beta/models/${model}:streamGenerateContent?alt=sse`, {
      method: 'POST', body: JSON.stringify({ contents: [{ parts: [{ text: 'hi' }] }], generationConfig: { maxOutputTokens } })
    }, { 'X-Tea-Id': 'tea-00000002', 'X-Operation-Id': op }), env, { now: NOW, fetch: f });
  assert.equal((await send('gemini-3.5-flash-lite', 8000, 'op-long-0001')).status, 200);
  assert.equal((await send('gemini-3.5-flash-lite', 8000, 'op-long-0002')).status, 429);
  assert.equal((await send('gemini-3.6-flash', 300, 'op-other-001')).status, 429);
});
