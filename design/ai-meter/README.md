# Glow, the AI time meter (approved 2026-12-02)

Source of truth for the AI usage meter. From the approved canvas "MeetingMind: AI meter". Each `.dc.html` is one
phone screen (390 dp). Build with `MM` tokens; the orb's liquid colours are fixed palette entries in `ui/theme`.
Every screen works in light and dark.

| File | What | Compose |
|---|---|---|
| Main.dc.html | Home header: Glow replaces the home switcher; tap shows a peek card; a strip while AI works | `core/ui/mm/glow`, `feature/today/HomeHeroHeader.kt` |
| States.dc.html | Every orb state (plenty, low, nearly out, working, resting, Pro, dark) | `core/ui/mm/glow/GlowOrb.kt` |
| Orb.dc.html | The orb component | `core/ui/mm/glow/GlowOrb.kt` |
| Sheet.dc.html, SheetPro.dc.html | "Your AI time": meters, what's left gets you, where it went, make it last, plan | `feature/aitime` |
| Preflight.dc.html | Before a long cloud job: phone listens + cloud writes / all on phone / all in cloud | `feature/aitime` + processing |
| OutOfTime.dc.html | When the time runs out: what still works, refill countdown, plans | `feature/aitime` |

Model: `core/usage/AiTime.kt` (`AiTime`, `GlowMood`, `AiActivity`).

Defaults taken (founder to confirm): the free 30 minutes refill monthly (server behaviour); the 30 free AI
actions stay a second meter ("Thinking"); "Switch home" moves to the app menu and a long-press on the avatar.
