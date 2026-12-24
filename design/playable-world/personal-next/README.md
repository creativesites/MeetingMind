# Personal, polished: playable design

Waiting for the founder's review. Nothing here is in the app yet. All pages, people and practices are made up.

Open `index.html` through a local web server (`python3 -m http.server`). The plan, build order and open choices are on the page itself ("The plan" on a phone, beside the world on a wide screen).

Built on `../journal-next/`, same engine, so it ports to `feature/world/` the same way (`../SPEC.md`).

| File | What it adds |
|---|---|
| `core.js` | Zuri's looks, talking mouth, eyes that follow, cup and umbrella; grass that parts |
| `play.js` | The toys, light and weather, slimmer cards |
| `soul.js` | Tea with Zuri: consent, ready-made lines, live replies, quote check, off limits, The Tea newspaper |
| `review.js`, `polish.css` | The plan page and its choices; card, dock and talk styles |

## Rules the port must keep
- Zuri reads journal pages only after a yes. Locked gate: no titles, quotes or tea, and nothing but the chat itself in a prompt (no pages, lantern answers, ideas or practices). Sealed pages are never sent.
- A sentence with a quote that is not in the person's words is dropped.
- Heavy words stop the jokes. Possible danger points to real people.
- Every gesture has a button. No points, streaks or loss.
- `docs/DATA_SAFETY.md` and the privacy text change in the same release as the tea.

## Differences from the app
- Live replies here use the preview's own model. The app will use its cloud model, so tone needs its own test.
- The ready-made lines are written by hand for the sample pages.

Checked in headless Chromium at 360, 412, 700 and 1200 px, with reduced motion, with the journal locked, and with a stand-in model that invents a quote. **Not tried on a phone.**
