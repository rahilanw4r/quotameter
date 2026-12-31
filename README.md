<h1 align="center"><img src=".github/assets/header.svg" width="100%" alt="QuotaMeter: Keep an eye on your AI usage" /></h1>

QuotaMeter is a native Android app for tracking AI subscription usage across Claude, ChatGPT, Codex and Google Antigravity.

**Stack:** Kotlin · Jetpack Compose · Material 3 · Room · Hilt

## Start here

**Use it**

There is no release yet, so build it from source.

**Get the code**

```bash
git clone https://github.com/rahilanw4r/quotameter.git
cd quotameter
./gradlew assembleDebug   # on Windows: gradlew.bat assembleDebug
```

Needs Java 17 and the Android SDK.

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
- Settings screen with explicit availability and privacy disclosures, CSV export, and opt-in usage-estimate alerts. Alerts request Android notification permission and fire when a saved manual estimate first crosses 80%; they are clearly labelled estimates, not live provider warnings.
- Provider API-key verification for Claude, OpenAI, Codex API-key access and Gemini API access.
- Optional Anthropic/OpenAI organization Admin API authentication and provider-reported daily token usage.
- Saved credentials are re-verified automatically when the app opens; users can also run Verify / Sync manually.
- WorkManager schedules network-constrained background synchronization every six hours and retries transient network/server failures with exponential backoff.
- Optional local notifications alert when a manually entered estimate first reaches 80%; notifications are off by default and never represent provider-confirmed quota data.
- A home-screen widget shows the most recently saved quota window, its Live / Estimated / Unavailable state, and reset time when available. It refreshes after manual usage is saved; it does not infer or fetch unsupported subscription quotas.
- Connection cards show relative last-checked time; failed or revoked credentials are marked for reconnection.
- Analytics requests follow provider pagination cursors rather than assuming the first response contains all rows.
- Bottom navigation, Material 3 light/dark system theme, and responsive Compose layouts.

The app starts with an honest empty state. Added accounts begin unavailable until a value is entered. Accounts, manual usage snapshots, provider-reported API token records and usage history are stored locally in Room. Manual entries remain labelled as estimates.

### Authenticated API usage (Milestone 4)

The app accepts provider API keys for Claude, OpenAI, Codex API-key mode and Gemini API access. Codex credentials are verified separately and are not incorrectly presented as OpenAI organization usage. It validates standard API keys against each provider's documented models endpoint. Anthropic organization Admin/Analytics keys and OpenAI organization Admin keys can additionally read official organization-level API token usage. Standard API keys are verified as connected but do not expose organization analytics. Credentials are encrypted at rest with AES-GCM using a key held by Android Keystore; they are not written to Room. Saved credentials are re-verified on app launch and through the Verify / Sync action. API usage is stored locally and displayed separately from manual subscription quota estimates.

This is not a consumer subscription-quota integration. Anthropic API analytics requires an eligible Claude Console/Enterprise organization credential; an individual claude.ai Pro/Max account cannot use the Console Admin API. OpenAI organization usage requires an Admin API key. These credentials can have broad organization privileges. Storing them on a phone reduces casual exposure but cannot protect them from a compromised/rooted device or a malicious build. For a public multi-user release, move privileged credentials to a backend using scoped short-lived authorization rather than collecting Admin API keys in the app.

Important distinction: this is API-key authentication, not OAuth sign-in to a consumer account. ChatGPT Plus/Pro, Codex subscription entitlements, Claude.ai Pro/Max, and Antigravity personal-plan quota are not available through the documented public API-key endpoints used here. A Gemini API key verifies Google AI Studio / Gemini Developer API access; it does not sign in to Antigravity. A Codex API key uses pay-as-you-go OpenAI Platform billing, not included ChatGPT plan credits. Do not treat API token totals as subscription-plan quota.

## Provider integration status

| Provider | Current state | Next requirement |
|---|---|---|
| Claude.ai Pro/Max | Consumer sign-in/quota unavailable; standard Anthropic API key verifies API access | Official consumer quota authorization/data source |
| Claude API | Anthropic API key verifies; Admin/Analytics key reads daily org token analytics | Eligible Claude Console/Enterprise Admin/Analytics credential |
| ChatGPT subscription | Consumer sign-in/quota unavailable; standard OpenAI API key verifies API access | Official consumer quota authorization/data source |
| OpenAI API | Standard API key verifies; Admin API key reads daily org token usage | Organization Admin API key with usage access |
| Codex subscription | OpenAI API key can verify API-key mode only; no Codex subscription sign-in or quota data | Official Codex subscription usage authorization |
| Antigravity plan | Gemini Developer API key verifies separately; no Antigravity plan quota | Documented external quota API / approved integration path |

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

The project uses Gradle Kotlin DSL, the committed Gradle 8.11.1 wrapper, and Java 17. From a machine with Android SDK installed:

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew test
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

The release task currently produces an unsigned APK. It is suitable for CI build validation only, not direct installation/distribution as a signed release or Play Store upload. Release signing and distribution are intentionally not configured in the repository; signing credentials must be managed outside source control. The Gradle wrapper pins Gradle 8.11.1, and CI uses the same wrapper for reproducible Gradle-version selection.

GitHub Actions builds and uploads both the debug APK and unsigned release APK as separate artifacts, and runs the unit tests.

## Roadmap

1. Validate provider key verification and organization analytics with real eligible credentials.
2. Add provider cost analytics, export, onboarding and connection management.
3. Investigate official subscription quota sources for Claude.ai, ChatGPT, Codex and Antigravity; do not use private endpoints or reuse another product's OAuth client.
4. Add periodic background sync, notifications, history charts, widgets and release hardening.

## Privacy

API usage sync sends read-only requests directly to official Anthropic/OpenAI organization analytics endpoints when the user supplies an eligible Admin/Analytics key. Credentials and usage history remain on-device. Manual-only accounts make no provider requests. Do not add analytics or send account/usage data to a QuotaMeter-operated server.

## License

MIT. See [LICENSE](LICENSE).

<p align="center"><img src=".github/assets/footer.svg" width="100%" alt="Made by Rahil Anwar" /></p>
