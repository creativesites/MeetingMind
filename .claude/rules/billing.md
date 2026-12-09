---
paths:
  - "app/src/main/**/billing/**"
  - "app/src/main/**/paywall/**"
  - "app/src/main/**/onboarding/**"
  - "app/src/main/res/values/strings_paywall.xml"
---
# Billing and paywall rules (loaded when you touch billing, paywall or onboarding)

- Honesty: these are FREE and must never be sold or implied paid: Ask across meetings, Speaker ID, Read to Me, Circles, local recording, notes, search, export. Paid: a larger managed cloud allowance, BYOK, integrations, automation/autopilot, deep synthesis, church org workflows, Learning/Personal extras (`agents/PRODUCT.md`).
- Trial: 14 days on yearly Pro, our own reminder 2 days before (`core/billing/Trial.kt`). Prices never say "(test)".
- When the paywall may appear is decided only by `PaywallPolicy` / `PaywallGate`; rules in `docs/PAYWALL_TIMING.md`. Do not add a new uninvited trigger without updating both and `PaywallPolicyTest`.
- Closed testing (`meetingmind.closedTestingAllAccess`) unlocks everything; only the SETTINGS trigger shows then.
