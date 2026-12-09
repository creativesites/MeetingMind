---
name: circles-backend
description: Work on the Circles Cloudflare Worker, the Gemini proxy or Firestore rules in server/, run their tests, or prepare a deploy. Use for any change under server/ or firestore.rules.
---
# Backend (server/)

Read `agents/BACKEND.md` first: what runs where, endpoints, secrets, deploy steps.

- Worker tests: `cd server/circles-api && npm test` (no network). Rules tests: `npm run test:rules` (needs Java).
- Secrets never enter the repo: the service account is set with `npx wrangler secret put`.
- Deploys are the owner's unless they ask you: `npx wrangler deploy`, then `npx firebase-tools deploy --only firestore:rules --project meetingmind-mobile`. Check `GET /health` and `/ready` afterwards.
