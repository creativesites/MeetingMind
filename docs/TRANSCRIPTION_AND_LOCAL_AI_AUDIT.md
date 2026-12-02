# Transcription and local AI: audit and plan

Date: 2026-12-02. Scope: offline transcription (VAD, ASR, audio decode) and the on-device LLM that turns transcripts into notes. Read from the code on `main` (version 54). Nothing here was run on a device; items marked **verify** need the S20+.

## Summary

The pipeline's design is careful (honest failures, grounding, cited sources, checkpointed resume). The quality problems come from how the models are **driven**, not from the overall design:

1. **The on-device LLM runs with default settings that are wrong for this job.** No chat template, sampling at temperature 0.8, no output limit, no way to switch off DeepSeek's thinking. Small models handle all four badly.
2. **DeepSeek-R1 Distill is the wrong model for structured notes.** It writes a long `<think>` block first. That uses up its 4,096-token budget, the JSON gets cut off, and the fallback then saves the *thinking text* as the summary.
3. **The audio decoder can misread a recording.** It ignores the decoder's real output format, holds whole recordings in memory, and never evens out volume. Any of these can produce an empty or garbled transcript.
4. **Different stages pick different models.** Your chosen LLM writes the summary. Cleanup, note sections, sermons and lectures pick "the Recommended tier" on their own. So one note can mix two models, and what you select is not what runs.

There is no Gemma model in the app's catalog on any branch. The ~2.5 GB Gemma you used was most likely **Gemma 4 E2B (2.58 GB)** in Google's AI Edge Gallery, or a different model from this app. Please confirm which one you mean. It matters for the plan, because Gemma-class models on LiteRT-LM are where this should go.

---

## Part 1: Findings

### A. Local LLM (summaries, action items, notes)

| # | Finding | Where | Effect |
|---|---|---|---|
| A1 | **No chat template.** Prompts go to `engine.generateResponse(prompt)` as raw text, with no `<|im_start|>user … <|im_end|><|im_start|>assistant` wrapper. The docs give no sign that MediaPipe adds it, and Google's own examples add turn markers by hand. **Verify** with one raw-vs-templated prompt on device. | `llm/MediaPipeLanguageModel.kt:558` | An instruct model fed raw text acts like a text-completion model. It rambles, repeats the prompt and ignores "JSON only". This is likely the single biggest quality loss. |
| A2 | **Sampling left at MediaPipe defaults** (temperature 0.8, top-k 40). No `LlmInferenceSession` and no sampling options are used anywhere. | same | JSON extraction needs a temperature of about 0–0.2. At 0.8 a 1.5B model drifts, invents keys and breaks JSON. Results also differ between runs, which feels like "it got worse". |
| A3 | **`maxOutputTokens` is ignored.** The comment says so. The engine's only limit is the whole 4,096-token context. | `MediaPipeLanguageModel.kt:544` | A run that loops is never stopped. The chunker's 700-token output reserve is not enforced. |
| A4 | **DeepSeek-R1 Distill emits `<think>…</think>` first, and nothing strips it.** `salvagePlainSummary` then keeps the thinking text as the chunk summary. | `ModelCatalog.kt` (deepseek entry), `llm/MeetingIntelligenceJsonParser.kt:163` | You get summaries like "Okay, let me figure out what the user wants…", or empty lists because the JSON was cut off. Matches your report. |
| A5 | **Model choice differs by stage.** Summary and extraction use your selection (`ProcessingScheduler` → `llmModelId`). Cleanup, polish, sermon, lecture, scenes and Learning call `resolveLocal(..., RECOMMENDED)`, which prefers Qwen 1.5B whatever you picked. | `pipeline/MeetingProcessingPipeline.kt:1212, 1456, 1487, 1503, 1558`; `routing/LanguageModelFactory.kt:107` | Picking Phi-4 does not improve the note body. With only DeepSeek installed, DeepSeek runs every stage, including transcript cleanup. |
| A6 | **Segment ids in prompts are long ids.** Every line costs `[<id>] ` tokens, and small models copy ids badly. The parser drops any item whose id doesn't match exactly. | `RealMeetingIntelligenceEngine.kt:293`, parser `toValidIds` | Fewer real lines per chunk, and correct action items silently lose their source (or get dropped downstream). Use short line numbers (`L12`) and map them back. |
| A7 | **Token counts are guessed** (3.5 chars/token). An over-long prompt fails the whole chunk. The 700-token "overhead" allowance is smaller than the real extraction prompt once signal guidance is added. | `llm/TranscriptChunker.kt` | Chunks fail with "input too long" and are skipped (`continue`), so parts of the meeting go missing from the notes. |
| A8 | **Too many sequential LLM passes on CPU.** One recording can trigger: AI cleanup → N extractions → synthesis → title (+retry) → polish → sermon/lecture extraction. The engine is reloaded between stages (`LlmEngineManager.release()` after each). The backend is always CPU. | pipeline, `LlmEngineManager.kt:460` | Long processing, timeouts on the cleanup budget, and battery drain. Loading a 1.6–3.9 GB model takes seconds and happens several times per recording. |
| A9 | **The runtime is deprecated.** MediaPipe LLM Inference is in maintenance mode, and Google points to LiteRT-LM, which adds GPU/NPU support, built-in chat templates and current models (Gemma 3n, Gemma 4 E2B/E4B, Qwen). The app's own AI doc notes `LlmInference` is `@Deprecated`. | `gradle/libs.versions.toml` (`mediapipeTasksGenai = 0.10.35`) | No path to newer models or hardware acceleration. |
| A10 | **The catalog's models are old or weak for this task.** Qwen2.5 0.5B/1.5B is from 2024 and the 0.5B build has a 1,280-token context. DeepSeek-R1 1.5B is a maths reasoner. Phi-4-mini (3.9 GB) is good but heavy. Gemma was ruled out only because the Hugging Face repos are gated. The Gemma licence allows redistribution, so the app can host the file itself. | `ModelCatalog.kt` | The best model for the job is not offered. |

### B. Transcription (audio → words)

| # | Finding | Where | Effect |
|---|---|---|---|
| B1 | **The decoder ignores `INFO_OUTPUT_FORMAT_CHANGED`.** It assumes the output channel count and sample rate match the input track. Some AAC decoders (Exynos/Samsung among them) output stereo for mono, or a different rate. **Verify** on the S20+ (Exynos 990). | `core/audio/AudioFormatConverter.kt:120-125` | Audio decoded at the wrong speed or pitch: garbled, or no transcript at all. This is the most likely cause of the recording that transcribed nothing. |
| B2 | **Whole recordings are decoded into memory, twice** (once for VAD, once for ASR). A 60-minute recording is about 115 MB of shorts plus 230 MB of floats, copied several times. | `AudioFormatConverter.decodeToMono16k`, `SileroVadDetector`, every recogniser | Long meetings and lectures hit `OutOfMemoryError` and end as "Failed". Should stream from a 16 kHz WAV decoded once to disk. |
| B3 | **No volume normalisation, and a fixed VAD threshold of 0.5.** A phone on a table across the room records quiet speech. Silero misses it, and only VAD regions are transcribed. | `vad/SileroVadDetector.kt` | Whole stretches missing from the transcript, with no error. |
| B4 | **Whisper gets the app's 3-letter codes** (`sna`, `afr`, `swa`) but needs 2-letter ones (`sn`, `af`, `sw`). `AsrModelResolver.normalizeLanguage` exists but isn't used here. | `asr/SherpaWhisperSpeechRecognizer.kt:64` | Whisper on an African-language recording can throw at load, and the run fails. |
| B5 | **Whisper word times are probably all zero.** The code reads `result.timestamps` per token. If sherpa-onnx returns none for Whisper (**verify**), every word gets the window's start time. The overlap reconciler and speaker attribution are both time-based. | `SherpaWhisperSpeechRecognizer.buildWords` | Duplicated or dropped words at window overlaps, and wrong speakers. |
| B6 | **No guard against Whisper hallucination.** Nothing catches repeated lines or "Thank you for watching" on silence or music. | Whisper recogniser | Junk lines in the transcript, which then feed the summary. |
| B7 | **Omnilingual CTC can be picked for English.** If the selection is missing and the language is `auto`, the resolver ranks by tier, so the 1B model wins. It outputs lowercase text with no punctuation. | `modelmanagement/AsrModelResolver.kt` (`fit` → WORKS for all on blank/auto) | An unreadable transcript and worse summaries. |
| B8 | **Recording uses `AudioSource.MIC`, AAC at 16 kHz, 128 kbps.** The device's AGC and noise processing vary by phone, and the audio is lossy before ASR. | `core/audio/AudioRecorder.kt:111-115` | Fine in most cases. `VOICE_RECOGNITION` (tuned for ASR) or `UNPROCESSED` plus the app's own gain gives more consistent input. |
| B9 | **Greedy decoding only, 2 threads, CPU.** Vocabulary hints are collected but unused by every local engine. | recognisers | Accuracy and speed left unused. sherpa-onnx supports `modified_beam_search` plus hotwords for transducers. |
| B10 | **No quality check before the LLM step.** A near-empty or garbage transcript is still summarised, and the model then pads around nothing. | pipeline | Bad notes from bad transcripts. `TranscriptQualityEvaluator` exists but doesn't gate anything. |

### C. Testing gap

There is no fixed "golden" set of recordings with known-good transcripts and notes that runs on every change. `ai/benchmark/` holds benchmark code, but nothing ties it to a release. That is why quality can slip without anyone noticing. It is the most important structural fix.

---

## Part 2: Plan

Each phase ships on its own and is measured against the golden set (Phase 0).

### Phase 0: Measure first (1–2 days)
- **Pull evidence from the S20+:** `adb logcat -s MeetMindPerf MeetMindTranscriptQuality` plus the Gemini/breadcrumb logs for the recordings that failed. This confirms which of B1–B4 hit you.
- **Golden set:** 8–10 real recordings in `testdata/` (quiet room, phone across the table, 2–4 speakers, a lecture, a sermon, a Shona/English mix, a 60-minute recording), each with a hand-checked transcript and the notes a person would want.
- **Device harness:** an instrumented test, or a debug-screen button, that runs the golden set and writes WER, coverage (share of the audio that produced words), JSON validity, number of grounded items and time per stage. Make it a release gate.

### Phase 1: Stop the bleeding (about 1 week, small and low-risk changes)
1. **LLM driving** (A1–A4):
   - Wrap every prompt in the model's chat template, kept in one `PromptFormat` per catalog entry.
   - Move to `LlmInferenceSession` with temperature 0.1–0.2 and top-k 1–10 for extraction and titles, and about 0.6 for Ask.
   - Stop generation at the real output budget.
   - Strip `<think>…</think>` before parsing or salvaging anything.
2. **Hide DeepSeek-R1** from the summary model list. If it stays, keep it for Ask only.
3. **One model per run** (A5): pass the user's resolved LLM to every stage of the recording instead of letting each stage pick a tier. Load it once and release it at the end.
4. **Short line ids** (A6): `L1…Ln` in prompts, mapped back to segment ids by the parser.
5. **Audio decode** (B1, B4):
   - Read the decoder's actual output format.
   - Normalise the language code before passing it to Whisper.
   - Never pick Omnilingual for English, auto or unknown when Parakeet or Whisper is installed.
6. **Quiet audio** (B3): peak/RMS normalise before VAD, and fall back to a lower VAD threshold (about 0.3) when VAD finds less than ~20% speech in a recording that clearly has audio energy.

Expected result: summaries return to the quality you remember, and the empty-transcript failure goes away. All of this is checkable against the golden set.

### Phase 2: Transcription engine rebuild (2–3 weeks)
- **Decode once, stream always:** convert to a 16 kHz mono WAV on disk at the end of recording, or once on import. VAD and ASR then read windows from the file. No whole-recording arrays, so a 3-hour lecture uses the same memory as a 3-minute note (B2).
- **Coverage guarantee:** after ASR, find stretches with audio energy but no words and re-decode them without VAD. Record the coverage percentage on the transcript.
- **Parakeet as the default English/European engine**, with `modified_beam_search` and hotwords from the vocabulary hints (B9). Use 4 threads on big cores.
- **Whisper:** confirm the timestamp behaviour (B5); if absent, add forced alignment or proportional timing per segment. Add hallucination filters (B6): a repetition detector, a no-speech check, and a blocklist of known silence phrases.
- **Recording input:** `VOICE_RECOGNITION` source, and test `UNPROCESSED` where the phone supports it (B8).
- **Optional live transcript while recording:** sherpa-onnx streaming Zipformer for a rough live view, then the offline pass for the final transcript.
- **Quality gate** (B10): if WER proxies or coverage are poor, say so on the note ("the audio was hard to hear") instead of summarising nonsense.

### Phase 3: New local LLM stack (3–4 weeks)
- **Move from MediaPipe LLM Inference to LiteRT-LM** (A9): its conversation API handles templates and sampling, GPU/NPU acceleration is available where the phone supports it, and it runs current models.
- **New catalog, by phone memory.** Re-check the current LiteRT community list at build time.
  - **6 GB phones:** Gemma 3n E2B or Gemma 4 E2B (~2.5 GB). Self-host the file on our own storage (Cloudflare R2, as the Gemini proxy already does) so the gated Hugging Face download is no longer a blocker. Gemma's terms allow redistribution with the notice.
  - **8 GB+ phones:** Gemma 4 E4B, or a 3–4B Qwen.
  - **Fallback for low-RAM phones:** the smallest Gemma 3 build.
  - Drop Qwen2.5-0.5B (its 1,280-token context is too small for notes) and DeepSeek-R1.
- **Rewrite the note pipeline as map-reduce:**
  1. Per chunk: one small JSON extraction (facts, decisions, actions, quotes with line numbers).
  2. Merge and deduplicate in code.
  3. One synthesis call over the merged facts.
  4. Title from the synthesis (no separate call).
  - Use constrained JSON decoding if LiteRT-LM exposes it. Otherwise keep strict parsing with one repair retry.
- **Use the real tokenizer** for chunk sizes (A7).
- **One engine load per recording**, with progress shown for each stage.

### Phase 4: Make it stay good
- The golden-set harness runs before every APK. Any drop in WER, coverage or grounded-item count blocks the release.
- Store `asrEngine`, `llmModel`, coverage % and parse-failure count on each transcript and note. "Why was this one bad?" then has an answer in the app's debug screen.

---

## Part 3: What was implemented (2026-12-02, branch `ccr-82a8bf7e-2m3b8h`)

Nothing below has been run on a phone yet. Unit tests cover the pure parts.

**Phase 1: done.**
- Chat templates per model (`ai/llm/LocalPromptFormat.kt`): ChatML for Qwen, Phi-4's own markers, and DeepSeek's template with an empty, closed thinking block so it answers straight away.
- `MediaPipeLanguageModel` now runs each request in an `LlmInferenceSession` with factual sampling (temperature 0.2, top-k 10, top-p 0.9, fixed seed). It counts prompt tokens with the model's own tokenizer and stops generation at the output budget. A prompt that is too long fails with `PromptTooLongException`, and only then is the chunk split in half (at most twice).
- `ModelOutputCleaner` removes `<think>` blocks and leftover turn markers before anything is parsed or saved. Reasoning text can no longer become a summary.
- DeepSeek-R1 is retired (`ModelCatalog.retiredLlmIds`). It is hidden from the list unless already installed, and used only when nothing else is installed.
- One model per run: every stage uses the person's chosen model (`LlmModelResolver.userSelectedModelId`). `LlmEngineManager.retained` keeps it loaded for the whole recording, then releases it once.
- Short line ids (`[L1]`…) in prompts, mapped back to real segment ids after parsing.
- Audio: the decoder's real output format is read (`INFO_OUTPUT_FORMAT_CHANGED`, float PCM). Quiet recordings get gain (only upward, limited by peak headroom, soft limiter). VAD retries at threshold 0.3 when it finds much less speech than the audio's energy suggests. Loud stretches VAD missed are added back (`SpeechCoverage`).
- Whisper: language codes normalised (`WhisperLanguage`), hallucination filter, word timing spread by word length when timestamps are coarse, 24–27 s windows. Blank or "auto" language never picks Omnilingual over Parakeet/Whisper.

**Phase 2: mostly done.**
- Decode once: `core/audio/PreparedAudio.kt` writes one 16 kHz mono PCM file per recording (cache dir, deleted when the run ends). VAD and every recognizer read windows from it. Memory no longer grows with recording length, except diarization, which still reads the whole recording (`decodeToMono16k`).
- Recording source is `VOICE_RECOGNITION`.
- Threads: 4 on phones with 6+ cores, else 2.
- **Not done:** beam search for Parakeet. sherpa-onnx's TDT beam-search support could not be confirmed, so greedy decoding stays. Live streaming transcript not started.
- Quality gate: an empty transcript already skips the model ("no speech"). No gate was added for short transcripts, because a 5-word voice memo ("remind me to call Sam") is a valid note.

**Phase 3: runtime done, model blocked.**
- LiteRT-LM 0.16.1 is in the app (`LiteRtLmLanguageModel`, sharing `LlmEngineManager` so only one model is ever loaded). `LocalLanguageModels.create` picks the runtime from the file type (`.litertlm` or `.task`). 0.16.1 is the newest release this project's Kotlin 2.2 can read; 0.17+ needs a Kotlin upgrade. It adds about 21 MB of arm64 native code; armeabi-v7a phones can't run it and get "This phone can't run the on-device model".
- **Gemma 4 E2B is offered** (`ModelCatalog.gemma4E2bInstruct`, 2.59 GB, Apache-2.0, not gated) and is the suggested model on 64-bit phones with 6 GB+ RAM. Qwen2.5 1.5B is suggested from 4.5 GB, and 0.5B below that. Its size and sha256 were pinned by downloading and hashing the file, which matches Hugging Face's etag. It was then run with LiteRT-LM 0.16.1 on a Linux CPU using the app's real extraction prompt: it loaded in 4 s and answered in 13 s (832 tokens), with correct, line-grounded decisions, action items and questions. Its JSON had a stray `}` after each list, which made the parser drop everything after the first list. `JsonRepair` now fixes that, and `JsonRepairTest` replays that exact answer. 32-bit phones don't see it in the model list.
- **Not done:** map-reduce rewrite of the note pipeline; constrained JSON decoding.

**Phase 4: started.**
- Each recording's `qualityMetricsJson` now also stores `notesModel`, `audioMs` and `vadSpeechMs`.
- Golden set: Settings → Developer → "Run audio benchmark" also transcribes every recording that has a `name.ref.txt` beside it. It writes `transcript-report.md` with word error rate, speech kept and speed (`ai/benchmark/TranscriptGoldenSet.kt`, `testdata/audio/README.md`). Recordings with reference text still need to be collected.

---

## Decisions for the founder
1. **Which Gemma did you use?** If it was Gemma 4 E2B in AI Edge Gallery and its notes were good, that confirms the Phase 3 direction.
2. **Self-hosting model files:** OK to put Gemma model files on our own storage (needs the Gemma terms notice in `THIRD_PARTY_NOTICES.md`)?
3. **Remove DeepSeek-R1** from the model list now (recommended)?
4. **Phase order:** start Phase 0 + Phase 1 together (recommended). They are small, and they tell us how much of Phase 2/3 is still needed.

## Sources
- LiteRT-LM overview: https://ai.google.dev/edge/litert-lm/overview
- LiteRT announcement (supported model families): https://developers.googleblog.com/litert-the-universal-framework-for-on-device-ai/
- MediaPipe LLM Inference (maintenance mode, default temperature 0.8, manual turn markers): https://developers.google.com/edge/mediapipe/solutions/genai/llm_inference/web_js
