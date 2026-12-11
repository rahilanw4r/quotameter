# AGENTS.md

Working rules for any AI coding agent on QuotaMeter. Read `README.md` first; it is the product spec.

## Project in one line
Native Android (Kotlin + Jetpack Compose) dashboard that tracks AI subscription limits and reset times for Claude, ChatGPT, Codex and Google Antigravity, across multiple accounts.

## Rules
1. **Follow the README milestones in order.** Each milestone must compile, run and be usable before moving on.
2. **Native only.** Kotlin, Compose, Material 3. No Flutter, React Native or WebView UI.
3. **Provider adapter pattern.** All platform access sits behind `UsageProvider`. The UI never calls an endpoint.
4. **Never fabricate data.** Every value is Live, Estimated or Unavailable. Missing or unknown fields become Unavailable, never a guess and never a crash.
5. **Antigravity:** do not call Google's internal quota APIs from the app. Use manual entry or companion mode only.
6. **Read-only.** Only fetch usage. Never send prompts or modify accounts.
7. **Secrets.** Tokens go in Keystore-backed storage. Never log, print, commit or hardcode tokens, account IDs or cookies. No real credentials in test fixtures.
8. **Verify endpoints** against current behaviour before coding an adapter. They are undocumented. Record findings in `docs/providers/<name>.md`.
9. **Design:** minimal, original, no AI-slop. Follow section 7 of the README. No copyrighted brand logos. No emoji as icons.
10. **Tests:** add parser tests with sanitized fixtures and state-machine tests alongside the feature.
11. **Both themes and large font scale** must work before a screen is considered done.
12. Ask before adding a heavy dependency. Prefer the standard Jetpack stack listed in the README.

## Commit style
Small, focused commits. Conventional-style messages (`feat:`, `fix:`, `refactor:`, `test:`, `docs:`).

## When unsure
State the assumption, pick the simpler option, and note it in `docs/decisions.md`.
