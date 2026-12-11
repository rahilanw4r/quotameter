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
- Optional Anthropic/OpenAI organization Admin API key authentication and provider-reported daily token usage.
- Bottom navigation, Material 3 light/dark system theme, and responsive Compose layouts.

The app starts with an honest empty state. Added accounts begin unavailable until a value is entered. Accounts, manual usage snapshots, provider-reported API token records and usage history are stored locally in Room. Manual entries remain labelled as estimates.

### Authenticated API usage (Milestone 4)

The app can connect an Anthropic organization Admin/Analytics key or an OpenAI organization Admin API key and read official organization-level API token usage. Credentials are encrypted at rest with AES-GCM using a key held by Android Keystore; they are not written to Room. API usage is stored locally and displayed separately from manual subscription quota estimates.

This is not a consumer subscription-quota integration. Anthropic API analytics requires an eligible Claude Console/Enterprise organization credential; an individual claude.ai Pro/Max account cannot use the Console Admin API. OpenAI organization usage requires an Admin API key. These credentials can have broad organization privileges. Storing them on a phone reduces casual exposure but cannot protect them from a compromised/rooted device or a malicious build. For a public multi-user release, move privileged credentials to a backend using scoped short-lived authorization rather than collecting Admin API keys in the app.

ChatGPT Plus/Pro, Codex subscription limits and Antigravity plan quotas remain unavailable through supported public usage endpoints in this build. Do not treat API token totals as subscription-plan quota.

## Provider integration status

| Provider | Current state | Next requirement |
|---|---|---|
| Claude.ai Pro/Max | No supported consumer subscription quota API | Official consumer quota authorization/data source |
| Claude API | Anthropic organization Admin/Analytics key; daily token analytics | Eligible Claude Console/Enterprise organization credential |
| ChatGPT subscription | Manual estimate only; no supported subscription quota endpoint | Official consumer quota authorization/data source |\n| OpenAI API | OpenAI organization Admin API key; daily token usage | Organization Admin API key with usage access |
| Codex subscription | Manual estimate only; no supported subscription quota endpoint | Official consumer quota authorization/data source |
| Antigravity plan | Manual estimate only | Documented external quota API / approved integration path |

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

1. Validate authenticated API usage on real eligible Anthropic and OpenAI organization credentials.
2. Add provider cost analytics, export, onboarding and connection management.
3. Investigate official subscription quota sources for ChatGPT, Codex and Antigravity; do not use private endpoints.
4. Add scheduled sync, notifications, history charts, widgets and release hardening.

## Privacy

API usage sync sends read-only requests directly to official Anthropic/OpenAI organization analytics endpoints when the user supplies an eligible Admin/Analytics key. Credentials and usage history remain on-device. Manual-only accounts make no provider requests. Do not add analytics or send account/usage data to a QuotaMeter-operated server.
