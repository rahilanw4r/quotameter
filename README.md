# QuotaMeter

QuotaMeter is a native Android app for tracking AI subscription usage across Claude, ChatGPT, Codex and Google Antigravity.

**Stack:** Kotlin · Jetpack Compose · Material 3 · Room · Hilt

## Product principles

- One dashboard for multiple providers and multiple accounts.
- Every usage value is explicitly labelled **Live**, **Estimate**, or **Unavailable**.
- Manual values are always estimates. Never present demo or user-entered values as provider readings.
- Read-only integrations only. No prompt interception, limit bypassing, or credential scraping.
- Provider connections are separate modules and will be enabled only after their authorization and data-access paths are approved.

## Current UI

The current UI build includes:
- Overview dashboard with per-provider quota cards, remaining percentage, usage bar, and reset countdown.
- Account management UI with provider, account label, optional plan, editing, and confirmed removal.
- Manual usage entry with percentage, reset duration, and quota-window selection.
- Locally persisted usage history screen showing each saved reading and timestamp.
- Settings screen with explicit availability and privacy disclosures for appearance, notifications, and provider connections.
- Bottom navigation, Material 3 light/dark system theme, and responsive Compose layouts.

The app starts with an honest empty state. Added accounts begin unavailable until a value is entered. Accounts, manual usage snapshots and usage history are stored locally in Room. Manual entries remain labelled as estimates.

## Provider integration status

| Provider | Current state | Next requirement |
|---|---|---|
| Claude | Adapter scaffold only; no authentication or live request | Written provider authorization and documented permitted usage access |
| ChatGPT | Safe unavailable adapter scaffold; manual estimate UI | Officially supported usage-data authorization/source |
| Codex | Shares the ChatGPT provider module; manual estimate UI | Officially supported usage-data authorization/source |
| Antigravity | Manual estimate UI | Approved companion or documented integration path |

QuotaMeter does not use private ChatGPT endpoints, browser cookies, session-token extraction, or credential-store scraping. Sign-in/identity authorization alone is not treated as permission to read subscription quota telemetry. Anthropic Claude.ai credentials and sessions are not collected or proxied by this app.

## Architecture

- `:app`: application entry point and app-level state.
- `:core:designsystem`: Material 3 theme.
- `:core:data`: shared quota models, Room entities and provider contracts.
- `:core:network`: networking foundation.
- `:core:security`: security foundation.
- `:feature:dashboard`: dashboard, account, history, settings and manual-entry UI.
- `:provider:fake`: deterministic demo data, clearly marked Estimated.
- `:provider:claude`: isolated Claude adapter scaffold.
- `:provider:chatgpt`: ChatGPT/Codex safe adapter scaffold and manual-entry model.

## Build

The project uses Gradle Kotlin DSL and Java 17. From a machine with Android SDK installed:

```bash
gradle :app:assembleDebug
gradle test
```

A Gradle wrapper is not yet committed. CI will use a pinned Gradle distribution.

## Roadmap

1. Complete and validate the app UI and local Room persistence.
2. Add account editing, export, onboarding and per-provider disclosures.
3. Add authorized provider integrations only after approvals are obtained.
4. Add background sync, notifications, history charts, widgets and release hardening.

## Privacy

The current UI-only/manual-entry build makes no provider usage requests and does not require provider credentials. Do not add analytics or send account/usage data to a QuotaMeter-operated server.
