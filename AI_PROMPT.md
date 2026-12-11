# Copy-paste prompts

Paste one of these into Claude Code, Codex, Antigravity or any coding agent that has access to this repository.

---

## Prompt 1: Kickoff (start here)

```
You are building QuotaMeter, a native Android app (Kotlin + Jetpack Compose + Material 3) that gives me one dashboard for all my AI subscription limits: Claude, ChatGPT, Codex and Google Antigravity.

Before writing code:
1. Read README.md fully. It is the product spec.
2. Read AGENTS.md. It contains the working rules you must follow.

Then do Milestone 1 (Foundation) from the README:
- Create the Android project with the module layout from the README (at least app, core/designsystem, core/data, core/network, core/security, and feature/dashboard to start).
- Set up Hilt, Room, DataStore, WorkManager, Compose Navigation, and a Material 3 theme with dark and light modes.
- Build the core data model (Account, UsageWindow, UsageSnapshot, QuotaEvent) in Room.
- Define the UsageProvider interface and ProviderResult sealed type exactly as described, with a FakeProvider that returns realistic sample data so the dashboard works without any real login.
- Build the Dashboard screen: one card per platform with account label, remaining and consumed percent, a live reset countdown, a Live / Estimated / Unavailable badge, last synced time, and pull-to-refresh.
- Add an account switcher on each card.

Design requirements: minimal, original, not generic AI-looking UI. One accent color, neutral surfaces, tabular numerals for numbers, thin progress rings or bars, Material Symbols outlined icons, no emoji icons, no copyrighted brand logos, no gradients or glassmorphism. Must look good in both themes and with large font scale.

Rules: never fabricate data, never log secrets, do not call Google's internal Antigravity APIs.

Work in small commits. When Milestone 1 builds and runs, stop and summarize what exists, what you assumed, and what you recommend next. Do not start Milestone 2 until I say so.
```

---

## Prompt 2: Provider spike (verify endpoints before coding an adapter)

```
Read README.md section 6 and 11 and AGENTS.md.

Research the current, real behaviour of the usage/limit data for <Claude | ChatGPT+Codex> so we can write its adapter:
- Which official ways exist to see usage (CLI command, settings page)?
- What undocumented endpoint do existing open-source trackers use, and what is the current response shape (fields for used percent, reset time, window length, model caps, credits)?
- What authentication does it need, and what is an acceptable sign-in flow on Android?
- What rate limits or error codes (401, 429) should we handle?

Write findings to docs/providers/<name>.md with sanitized sample payloads (no real tokens or IDs). Clearly mark anything you could not verify. Do not write adapter code yet. Do not call anything that could risk the user's account.
```

---

## Prompt 3: Implement a provider

```
Read README.md and AGENTS.md, then docs/providers/<name>.md.

Implement the <name> provider behind the UsageProvider interface:
- Auth flow and secure token storage (Keystore-backed)
- fetchUsage with defensive parsing: unknown fields ignored, missing fields become Unavailable
- Mapping to UsageWindow / UsageSnapshot
- Handling for 401 (NeedsReauth), 429 (RateLimited with backoff), and schema drift (EndpointChanged, no crash)
- Parser unit tests using sanitized fixtures, and MockWebServer tests for the error cases
- Wire it into the dashboard and the platform detail page

Do not break other providers. Build, run the tests, and summarize results.
```

---

## Prompt 4: Notifications and state machine

```
Read README.md sections 4 and 5, then implement milestone 5:
- WorkManager background sync with user-configurable interval and exponential backoff
- A quota state machine per account and window that detects: 80%, 90%, 100%, partial restore, full reset, and unexpected early reset
- Each threshold notifies once per window
- Notification channels per alert type, per-account and per-platform toggles, quiet hours
- Re-authentication alert when a provider returns NeedsReauth
- Unit tests covering every transition, including duplicates and out-of-order snapshots
```

---

## Prompt 5: Design pass

```
Review every screen against README.md section 7. Remove anything that looks generic or AI-generated: decorative gradients, inconsistent icons, emoji, unnecessary borders, random colors. Make typography, spacing and color purposeful. Verify tabular numerals, TalkBack labels, 48dp targets, AA contrast, dark and light themes, and 2x font scale. Fix issues and list what you changed.
```
