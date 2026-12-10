# AI quality, transcription and reliability overhaul: audit and changes (2026-12-10)

Branch `ccr-1277c1d7-rlwx13`. This is the record of what was found, what was changed, and what is still open.
It sits beside `docs/AI_ARCHITECTURE.md` (how the AI layer is built) and `docs/TRANSCRIPTION_OVERHAUL.md`
(the canonical transcript). Prices and model facts are in section 6, each marked **verified**, **estimate** or
**assumption**.

## 1. Architecture map (as found)

| Layer | Where | Notes |
|---|---|---|
| Model registry | `ai/routing/AiModelRouter.kt` (`DefaultAiModelRouter`) | The one place model ids live. Offline routes are local only. Before this work, 5 ids were hard-coded elsewhere (live, TTS, image). |
| Cloud route choice | `ai/cloud/GeminiRoute.kt` (`GeminiRoutes.resolve`) | Own key (BYOK-capable plan or closed testing) → managed proxy (`GEMINI_PROXY_URL`) → tester key (private builds only). Release builds carry no Google key. |
| Managed service | `server/gemini-proxy` (Cloudflare Worker) | Holds the Google key, checks RevenueCat entitlements, meters audio seconds and actions in a Durable Object ledger, charges an `X-Operation-Id` once. |
| Text / transcription | `GeminiHttpTransport` | Uses `GeminiRoutes`, so managed users were already served. |
| Live voice | `ai/live/GeminiLiveVoice` (Pray With Me), `OkHttpLiveTransport` + `LiveVoiceAudioBridge` + `AssistantSession` (companion / Zuri voice) | Before this work: **own key only**. |
| Speech and images | `ai/cloud/GeminiInteractions` (Read to Me Gemini voices, devotional audio, Learning diagrams, share backgrounds) | Before this work: **own key only**; the proxy had no route for it. |
| Canonical transcript | `ai/transcript/*` | SpeechRegion → AsrWindow → CanonicalWord → SpeakerTurn → Utterance → Paragraph → `TranscriptSegment` (one per paragraph). |
| Offline ASR | `SherpaParakeetSpeechRecognizer`, `AsrModelResolver` | Parakeet TDT 0.6B v3 INT8 for English, Whisper for other languages, Omnilingual for African languages. Greedy search; vocabulary hints ignored. |
| Offline diarization | sherpa-onnx pyannote segmentation 3.0 + 3D-Speaker CAM++, in the `:diarizer` process | Unchanged in this work; see section 5. |
| Entitlements | `core/billing` (`Entitlements.effective`, `FeatureGate`, `RevenueCatBillingGateway`) | Offline cache, 7-day staleness. |

## 2. Confirmed bug register

| # | Severity | Feature | Symptom | Root cause | Fix (this branch) | Test |
|---|---|---|---|---|---|---|
| B1 | Critical | Pray With Me | Pro users asked for their own Gemini key | `PrayWithMeViewModel` checked `GeminiCredentialStore.getApiKey()`; release builds have no system key and live voice had no managed route | Proxy `POST /v1beta/live-token` mints a single-use Google **ephemeral token** after the entitlement check; `LiveEndpoints.resolve` picks own key → managed token → tester key; availability uses the same order. The Google key never reaches the phone. | proxy `worker.test.mjs` (5 live-token tests), `LiveEndpointTest` (6) |
| B2 | Critical | Companion / Zuri voice | Same key prompt for Pro users | `OkHttpLiveTransport` read the key directly | Transport takes an endpoint resolver; `LiveVoiceAudioBridge` resolves per conversation with a conversation id, so reconnects are not charged twice | `OkHttpLiveTransportTest`, `LiveEndpointTest` |
| B3 | Critical | Companion mic | After a mic error the input never recovered until restart | (a) `AssistantSession.stopVoice()` left `_liveError` set, so the dock stayed in error; (b) a dropped socket while audio was live never released the mic; (c) a failed connect left the bridge half-started; (d) permission denial left the stage waiting; (e) a stale start could overwrite a newer one | `stopVoice` clears the error and bumps a generation; `startVoice` goes to CONNECTING at once, stops any old bridge first, and ignores stale starts; the bridge releases mic/speaker/audio mode when the socket drops, stops itself on connect failure, and gives up setup after 20 s with a clear message; denial shows how to turn the mic on | targeted live tests (see section 8) |
| B4 | High | Pray With Me | Mic or speaker failure showed an error but kept the socket open in LISTENING | `startAudio()` emitted Failed without failing the session | Audio failure now ends the session through `failWith` | covered by build; needs device check |
| B5 | High | Read to Me Gemini voices, devotional audio, Learning diagrams, share backgrounds | Unavailable to managed (Pro) users on release builds | `GeminiInteractions` sent only a raw key; the proxy had no Interactions route | Proxy `POST /v1beta/interactions` (model allow-list, one action on 2xx only, op-id dedupe); client resolves through `GeminiRoutes`, own key in `x-goog-api-key` header, never the URL | proxy test, `GeminiRouteInteractionsTest` (2) |
| B6 | High | Cloud transcripts | One speaker split into many short paragraphs | Cloud words went through the offline paragraph engine, whose 1.5 s gap rule is tuned for VAD regions; Gemini's word timings include natural pauses well above that | `ReadableParagraphEngine` for cloud words: speaker changes always break, a sentence is never cut, gaps are judged against the speaker's own pause rhythm, size and duration ceilings per recording type | `CloudParagraphsTest` (8) |
| B7 | Medium | Cloud transcripts | Unlabelled words between two turns of the same speaker left as "unknown" | No gap filling | `GeminiTranscriptParser.fillUnlabelled`: filled only between the same speaker, marked LOW confidence; between different speakers left unknown | `CloudParagraphsTest` |
| B8 | High | Billing | A store grace period past the expiry date was treated as lapsed on the phone; the proxy ignored `grace_period_expires_date` | `Entitlements.effective()` lapsed any plan past `expiresAtMs`; proxy used only `expires_date` | GRACE ends only through staleness on the phone; the proxy honours the later of `expires_date` and `grace_period_expires_date`. Cancelled subscriptions keep access until the paid-through date (already true; now tested) | `BillingModelTest` (+3), `logic.test.mjs` |
| B9 | Low | Copy | Errors told managed users to "check your key" or "add a key"; quota called "free quota" | Copy written for BYOK only | Live, Read to Me, Learning and share copy no longer asks for a key unless one is the only route | n/a |
| B10 | Low | Registry | Live, TTS and image model ids duplicated outside the router | Organic growth | All read from `DefaultAiModelRouter` (`GEMINI_IMAGE_MODEL` added) | compile |

## 3. Suspected defects (not fixed, evidence incomplete)

- **Live socket method name.** Google's ephemeral-token page does not name the WebSocket method for tokens; the proxy
  defaults to `BidiGenerateContentConstrained` (v1beta) and lets `LIVE_WS_URL` override it. Must be checked with a real
  key before release (proxy README, "Known limits").
- **Long live conversations** are charged a flat `LIVE_SESSION_ACTIONS` (5). Google's token expiry (30 min) bounds
  the cost; see section 6.3 for the worst case.
- **Image model id** `gemini-3.1-flash-lite-image` is not on the model list checked on 2026-12-10. Allowed in the proxy
  because the app already used it; uncharged on failure.
- **Offline vocabulary.** Parakeet runs greedy search and ignores vocabulary hints. Hotwords need modified beam search,
  which the bundled model and our native wrapper have not been tested with (a native failure exits the process). Left
  off on purpose.

## 4. AI feature inventory (routing after this work)

| Area | Feature | Cloud model (router) | Own key | Managed (Pro) | Offline |
|---|---|---|---|---|---|
| Meetings | Transcription | `GEMINI_TRANSCRIBE_MODEL` | yes | yes | Parakeet / Whisper / Omnilingual |
| Meetings | Summary, actions, Ask | `GEMINI_INTELLIGENCE_MODEL` | yes | yes | on-device model where installed |
| Meetings | Translation | `GEMINI_INTELLIGENCE_MODEL` | yes | yes | no |
| Horizons | Companion voice (Zuri) | `GEMINI_LIVE_MODEL` | yes | **yes (new)** | phone TTS for the stage only |
| Faith | Pray With Me | `GEMINI_LIVE_MODEL` | yes | **yes (new)** | no |
| Faith | Devotional audio | `GEMINI_TTS_MODEL` | yes | **yes (new)** | phone TTS |
| Learning | Diagram images | `GEMINI_IMAGE_MODEL` | yes | **yes (new)** | no |
| Read to Me | Gemini voices | `GEMINI_TTS_MODEL`, `GEMINI_TTS_LITE_MODEL` | yes | **yes (new)** | phone TTS |
| Share | Card backgrounds | `GEMINI_IMAGE_MODEL` | yes | **yes (new)** | no |
| Work / Personal | Zuri tools, Drop it in, Keep it moving, Tidy, pages | `GEMINI_INTELLIGENCE_MODEL` / deep | yes | yes | deterministic fallbacks; confidential projects never sent |
| Search | Embeddings | `gemini-embedding-001` (`NeuralEmbeddingEngine`) | yes | yes | local index |

Privacy rules are unchanged: Offline profile and keep-on-device notes never reach a cloud route; every new managed route
sits behind the same Internet-mode checks as before.

## 5. Transcription quality

### Cloud (changed)
- The cloud path keeps its own segmentation: Gemini transcribe returns turns with word timestamps; chunks of 25 min
  with 20 s overlap stay under the 30-minute limit for diarization and word timestamps.
- Paragraphs now come from `ReadableParagraphEngine` when most words are cloud words
  (`CanonicalTranscriptAssembler.structureEngineFor`). Offline words keep `DeterministicTranscriptStructureEngine`.
- Backchannels ("Yes.", "Right.") stay their own speaker's paragraph because a speaker change always breaks.
- Measured on the synthetic 20-sentence lecture fixture in `CloudParagraphsTest`: the offline engine produced 7
  paragraphs (mean 28 words) for one speaker; the cloud engine produces 4 (mean 50 words), with every word and its
  timing preserved and no paragraph ending mid-sentence. This is a fixture, not a field measurement: a golden set of real recordings is still needed (section 9).

### Offline ASR (evaluated, not changed)
- **Parakeet TDT 0.6B v3 INT8** stays the English default: best speed/accuracy on the S20+ class of phone, punctuated
  output, CC-BY-4.0.
- **Whisper (turbo INT8)** stays the route for languages Parakeet does not cover; slower, more prone to hallucinating on
  silence (VAD in front of it already limits that).
- **Omnilingual** stays for African languages; its output is unpunctuated, so the readable-paragraph engine must not be
  applied to it.
- Language routing is in `AsrModelResolver` and was already correct: the person's model wins if it fits.

### Offline diarization (evaluated, not changed)
- Current: pyannote segmentation 3.0 (MIT) + 3D-Speaker CAM++ (Apache-2.0) through sherpa-onnx, in its own process.
- Alternatives considered: NeMo Sortformer (better on overlap, too heavy for the phone today), WeSpeaker ResNet34
  embeddings (similar quality, larger). No change: the current pair is the practical choice, and turns with weak evidence
  are already left unattributed rather than guessed.

## 6. Models and prices

All prices are USD per 1M tokens unless stated; **verified** means read on Google's official pricing and model pages on
2026-12-10.

### 6.1 Verified
| Model | Status | Input | Output | Batch | Notes |
|---|---|---|---|---|---|
| `gemini-3.5-transcribe` | stable | audio $2.00 ($0.003/min) | $12.00 ($0.002/min) | none | ≤1 h audio; ≤30 min with diarization or word timestamps; ≤8 speakers; 85+ languages |
| `gemini-3.5-transcribe-live` | | audio $3.50 ($0.005/min) | $21.00 | none | no timestamps or diarization; 10-min sessions |
| `gemini-3.8-flash` | stable, 1,048,576 in / 65,536 out | $0.75 → **$1.50 from 2027-01-01** | $3.75 → **$7.50** | half | current intelligence model |
| `gemini-3.5-flash-lite` | stable | $0.30 | $2.50 | | |
| `gemini-4-hydrogen` | 1M context | $1.50 | $7.50 | $0.75 / $3.75 | text, image, audio, video, documents in |
| `gemini-4-neon` | | $3.00 | $15.00 | $1.50 / $7.50 | |
| `gemini-4-carbon` | | $4.00 | $20.00 | $2.00 / $10.00 | `gemini-4-argon` is deprecated and reroutes to Carbon after 2026-12-15 |
| `gemini-3.8-live`, `gemini-4-live` | 128K context (4 Live) | text $0.75, audio $3.00 ($0.005/min) | text $4.50, audio $12.00 ($0.018/min) | | |
| `gemini-3.8-flash-tts` | | text $0.50 → $1.00 | audio $9 → $18 | | 2027 price in arrow |
| `gemini-3.8-flash-lite-tts` | | | audio $6 → $12 | | |
| `gemini-embedding-001` | | $0.15 | | $0.075 | |

Conflict to note: the pricing footnote counts audio at 25 tokens/s, the audio guide at 32 tokens/s. The proxy meters at
32 (the higher, so it never under-charges an allowance).

### 6.2 Cost per recording (estimate, transcription only)
`gemini-3.5-transcribe` at $0.005 per audio minute (input + output, from the per-minute figures above), plus ~1.3% for
chunk overlap:

| Length | Transcription | + summary on 3.8 Flash (now) | + summary (from 2027-01-01) |
|---|---|---|---|
| 10 min | ≈ $0.05 | ≈ $0.055 | ≈ $0.06 |
| 30 min | ≈ $0.15 | ≈ $0.16 | ≈ $0.17 |
| 60 min | ≈ $0.30 | ≈ $0.315 | ≈ $0.33 |

Summary estimate assumes ~200 transcript tokens per minute in and ~1,500 tokens out (**assumption**).

### 6.3 Live voice (estimate)
Mic audio streams in for the whole conversation ($0.005/min); spoken replies cost $0.018/min. A 10-minute prayer where
the model speaks half the time ≈ $0.05 + $0.09 = **$0.14**. A 30-minute conversation (token lifetime) with the model
speaking all the time is the worst case ≈ **$0.69**. Set `LIVE_SESSION_ACTIONS` and plan allowances from these numbers.

### 6.4 Routing decision
- **Transcription:** keep `gemini-3.5-transcribe`. It is the only option with word timestamps and diarization together,
  and it is the cheapest per minute.
- **Intelligence / deep reasoning:** keep `gemini-3.8-flash` for now. From 2027-01-01 it costs the same as
  `gemini-4-hydrogen`, so Hydrogen becomes the obvious candidate **if** it passes the summary and action-item evaluation
  (`TranscriptBenchmark` plus a review of 20 real summaries). Not switched without that evidence. `gemini-4-hydrogen`
  and `gemini-4-live` are on the proxy allow-list so an evaluation build can use them without a redeploy.
- **Routine short tasks** (titles, tags): `gemini-3.5-flash-lite` is a candidate at a fifth of the input price; same
  rule, evaluate first.
- **Live:** keep `gemini-3.8-live`; `gemini-4-live` costs the same per minute and can be trialled through the router.

## 7. Target architecture (after this work)
- One registry (`DefaultAiModelRouter`), one route resolver (`GeminiRoutes` for request/response, `LiveEndpoints` for
  sockets, same order), one managed service that holds the only Google key.
- Every managed call carries an operation id; retries and reconnects are charged once; failed upstream calls are never
  charged.
- Cloud and offline transcripts converge on the canonical transcript; each keeps the paragraph engine that fits how its
  words were segmented.

## 8. Tests run
- Proxy: `npm test` in `server/gemini-proxy`: **39 pass, 0 fail**.
- App, targeted (`CloudParagraphsTest`, `LiveEndpointTest`, `BillingModelTest`, `OkHttpLiveTransportTest`,
  `LiveSessionControllerTest`, `LiveReconnectTest`, `GeminiTranscriptionEngineTest`, `GeminiRouteInteractionsTest`,
  `GeminiSpeechClientTest`, `GeminiReadingEngineTest`, `VoiceTest`, `ReadingRecoveryTest`, `AssistantVoiceRecoveryTest`,
  `PrayWithMeTest`): **136 pass, 0 fail**.
- App, full suite: 5,866 tests; only the known older failures plus order- or timing-dependent ones that pass when run
  alone (details in `agents/STATUS.md`). `assembleDebug` succeeds.
- **Not run:** anything on a phone. No device is attached to this environment; every live-voice and mic change needs the
  S20+ checklist below.

### Device checklist (S20+)
Pro user: Pray With Me and companion voice start without a key prompt. BYOK user: own key used. Free user: clear
"not included" message. Mic: first-time grant, deny, deny permanently; airplane mode; slow network; kill Wi-Fi mid-call;
leave and come back; start/stop 10 times quickly; switch voice ↔ text; background and resume. After each failure the mic
starts again without restarting the app.

## 9. Still open
1. Verify the live-token socket against the real API (section 3).
2. Golden set of 10 real recordings (lecture, meeting, phone call, sermon, two languages) with reference transcripts;
   measure WER, speaker error and fragmentation before and after on the cloud path.
3. Hydrogen evaluation for intelligence before 2027-01-01.
4. Set `PLAN_ALLOWANCES` and `LIVE_SESSION_ACTIONS` from section 6 before the managed service goes live.
