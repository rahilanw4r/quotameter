# QuotaMeter

**One native Android dashboard for every AI subscription limit you have.**

QuotaMeter tracks remaining usage, session / daily / weekly limits, model-specific caps and exact reset times for **Claude, ChatGPT, Codex and Google Antigravity**, across multiple accounts, in one fast and minimal app. No more opening four different apps to find out whether you can keep working.

> **If you are an AI coding agent (Claude Code, Codex, Antigravity, etc.) reading this:** this file is the product spec. Read it fully, then read `AGENTS.md` for working rules. A ready-to-paste kickoff prompt is in `AI_PROMPT.md`.

---

## 1. The problem

Every AI platform has its own limit system, hidden in a different settings page:

- 5-hour rolling windows, weekly caps, daily caps, per-model caps
- Reset times that differ per account and per plan
- Surprise lockouts in the middle of work

There is no single place to see it all. QuotaMeter is that place.

## 2. Goals

1. One unified dashboard for all platforms and all accounts.
2. Reliable, honest data. Always show whether a number is **Live**, **Estimated**, or **Unavailable**.
3. Timely alerts: 80%, 90%, 100%, reset, partial restore, re-auth needed.
4. History and trends, not just a snapshot.
5. Native Android, fast, minimal, good looking. Dark and light themes.

### Non-goals

- Not a chat client. QuotaMeter never sends prompts or generates content.
- Not a way to bypass, extend or reset limits.
- No ads, no analytics SDKs, no third-party servers holding user credentials.

---

## 3. Supported platforms

| Platform | What we track | Data source | Reliability |
|---|---|---|---|
| **Claude** | 5-hour session, weekly limit, model-scoped weekly caps, reset times | Undocumented usage endpoint used by Claude Code / claude.ai settings, via the user's own OAuth login | Live (unofficial) |
| **ChatGPT** | 5-hour and weekly windows, credits, feature quotas | Internal `chatgpt.com/backend-api/wham/usage` endpoint, user's own session | Live (unofficial) |
| **Codex** | 5-hour and weekly windows, credits, plan | Same ChatGPT usage endpoint (Codex limits are part of the ChatGPT account usage) | Live (unofficial) |
| **Google Antigravity** | Per-model-group quota (Gemini; Claude/GPT shared), 5-hour and weekly windows, reset times | **No public API. Google states third-party quota access is not supported.** See section 6 | Companion / manual / estimated |

All endpoints above must be **verified against current behaviour before implementing**. They are undocumented and can change without notice. Treat every adapter as replaceable (see section 5).

---

## 4. Features

### Dashboard
- Card per platform showing the account, remaining %, consumed %, and the **next reset with a live countdown**.
- Account switcher on each card (multiple accounts per platform).
- Overall status strip: total accounts, how many are healthy, near limit, exhausted, or need re-auth.
- Pull-to-refresh plus a manual refresh button. "Last synced" timestamp on every card.

### Platform detail pages
- Every model-specific quota and its reset schedule.
- Session (5-hour), daily and weekly meters shown separately where the platform reports them.
- Credits / extra usage balance if reported.
- Connection status, last successful sync, plan name.
- Per-account history chart.

### Data trust indicators (required)
Every number carries one of three states, visible in the UI:

- **Live**: fetched successfully within the sync interval.
- **Estimated**: derived from the last known value plus elapsed time and observed pace. Clearly labelled.
- **Unavailable**: no data. Never show a fake number.

Also show connection state: Connected, Syncing, Stale, Error, Needs re-authentication.

### Quota state detection
The app detects and records these transitions per account and per window:

- Healthy → Warning (80%) → Critical (90%) → Exhausted (100%)
- Exhausted → Partially restored → Fully reset
- Unexpected reset (reset earlier than the scheduled time)

### Notifications
- Usage reaches 80%, 90%, 100%
- Quota resets, or partially restores
- Account needs re-authentication
- Per-account and per-platform toggles, quiet hours, and thresholds configurable
- Each threshold notifies once per window (no spam)

### History and analytics
- Stored snapshots per account, window and model
- Daily and weekly analytics
- Reset history (when it reset, how much was used before)
- Consumption trends, burn rate, and a projection like "limit in about 1h 40m at current pace"

### Sync
- Background sync with WorkManager (user-configurable interval, battery-aware)
- Manual refresh anytime
- Backoff on failures and on HTTP 429 (some usage endpoints rate-limit aggressively, so never poll faster than about 5 minutes per token)

### Appearance
- Native Material 3, dark and light themes, plus follow-system
- Optional dynamic color
- Home-screen widget (Glance) showing the most constrained quota

---

## 5. Architecture

**Language and UI:** Kotlin, Jetpack Compose, Material 3. Fully native. No cross-platform layer.

**Pattern:** single-activity, MVVM with unidirectional data flow, repository pattern, clean module boundaries.

| Concern | Choice |
|---|---|
| DI | Hilt |
| Async | Kotlin Coroutines + Flow |
| Networking | Ktor client or Retrofit + OkHttp, kotlinx.serialization |
| Local DB | Room |
| Settings | DataStore |
| Secrets | Android Keystore, EncryptedSharedPreferences / Tink for tokens |
| Background | WorkManager |
| Notifications | NotificationManager channels, one per alert type |
| Charts | Compose Canvas or a small, well-maintained Compose chart library |
| Widget | Jetpack Glance |
| Testing | JUnit, MockK, Turbine, Compose UI tests, MockWebServer |
| Min SDK | 26 (Android 8.0). Target latest stable |

### Provider adapter pattern (most important design decision)

Each platform is a plugin behind one interface, so a broken endpoint only breaks one adapter:

```kotlin
interface UsageProvider {
    val platform: Platform
    suspend fun authenticate(): AuthResult          // OAuth / device-link flow
    suspend fun fetchUsage(account: Account): ProviderResult
}

sealed interface ProviderResult {
    data class Live(val snapshot: UsageSnapshot) : ProviderResult
    data class Unavailable(val reason: Reason) : ProviderResult   // incl. NeedsReauth, RateLimited, EndpointChanged
}
```

The UI never talks to an endpoint directly. Parsing is defensive: unknown fields are ignored, missing fields become "Unavailable", never a crash and never a made-up value.

### Core data model (sketch)

```
Account(id, platform, label, plan, status, lastSyncAt)
UsageWindow(id, accountId, kind[SESSION_5H|DAILY|WEEKLY|MODEL_WEEKLY|CREDITS], modelGroup?, usedPercent, resetAt, dataState)
UsageSnapshot(id, accountId, takenAt, windows[])      // append-only history
QuotaEvent(id, accountId, windowKind, type[WARN80|WARN90|EXHAUSTED|PARTIAL_RESTORE|RESET|REAUTH], at)
NotificationRule(accountId?, platform?, thresholds, quietHours, enabled)
```

### Suggested module layout

```
app/                     entry point, navigation, theme
core/designsystem/       theme, components, icons
core/data/               repositories, Room, DataStore
core/network/            HTTP client, interceptors
core/security/           token storage (Keystore)
feature/dashboard/
feature/platform-detail/
feature/accounts/        add / switch / re-auth
feature/history/         analytics and trends
feature/settings/
feature/notifications/
provider/claude/
provider/chatgpt/        also serves Codex
provider/antigravity/
widget/
```

---

## 6. Platform-specific notes and risks

### Claude
- Official ways to check: `/usage` in Claude Code, Settings > Usage on claude.ai.
- No documented subscription-usage API. Existing community trackers read an OAuth usage endpoint, which Anthropic rate-limits per token.
- Auth: the user signs in with their own account via OAuth. Store tokens in Keystore. Never log them.
- Model-scoped weekly caps appear in a `limits` array in the response (shape must be verified).

### ChatGPT and Codex
- Official ways to check: `chatgpt.com/codex/settings/usage`, ChatGPT Settings > Usage, `/status` in Codex CLI.
- Internal endpoint `GET /backend-api/wham/usage` with bearer token and `chatgpt-account-id` header. Community tools report `rate_limit.primary_window` (5h) and `secondary_window` (weekly) with `used_percent`, `reset_at`, `limit_window_seconds`, plus `additional_rate_limits` and `credits`. **Verify the current shape.**
- Known quirk: Codex can block requests while the usage panel still shows remaining quota. Show server-reported values but allow the user to mark an account "limit hit" manually.

### Google Antigravity (high risk)
- Google has stated that third-party read-only quota access is **not supported or permitted**. There is no public quota API or third-party OAuth scope. Calling Google's internal Cloud Code endpoints from a third-party app is unsupported and at least one project removed this because it could put users' accounts at risk.
- **Do not call Google's internal quota APIs from the Android app.**
- Supported fallbacks, in order of preference:
  1. **Companion mode**: a tiny script on the user's PC runs the official Antigravity CLI `/usage` (alias `/quota`) and pushes the result to the user's own storage (e.g. their Firebase project or a local-network endpoint). The app reads it and marks it **Live (via companion)**.
  2. **Manual entry**: user types in remaining % and reset time. Marked **Estimated**.
  3. **Official Remote Control web dashboard** shortcut that opens in the browser.
- Antigravity limits are described as a 5-hour window plus a weekly cap, per model group (Gemini, and Claude/GPT shared). Extra resets are announced occasionally and are not on a fixed schedule, so detect "unexpected reset" from data, do not predict it.

### Legal and ethical
- Using undocumented endpoints may conflict with a provider's terms. State this plainly in the app's first-run screen and let the user opt in per platform.
- Read-only. Only GET usage data. Never send prompts.
- Tokens stay on the device (or the user's own backend). No QuotaMeter-operated server ever sees them.

---

## 7. Design principles ("no AI slop")

The UI should feel designed by a person who cares, not generated.

- **Minimal.** One clear thing per card. Whitespace over borders. No gradients-on-everything, no glassmorphism, no emoji as icons, no decorative blobs.
- **Real iconography.** Use Material Symbols (outlined) or a consistent single icon set. Simple original monochrome marks for each platform; **do not ship copyrighted brand logos**. Use neutral glyphs or each service's name in text if unsure.
- **Typography.** One family (system or a clean variable font), a tight type scale, tabular numerals for percentages and countdowns so numbers do not jitter.
- **Color with purpose.** Neutral surfaces, one accent. Status colors (healthy, warning, critical, exhausted) used only for state, and never as the only signal (add icon or label for accessibility).
- **Motion.** Subtle: meter fills, countdown ticks, shared-element transitions to detail pages. Respect reduced-motion.
- **Data first.** Big readable numbers, thin progress rings or bars, compact charts with direct labels instead of heavy legends.
- **Fast.** Cold start under 1s on mid-range devices, 60fps scrolling, skeleton states instead of spinners, cached data shown instantly then refreshed.
- **Accessible.** Min 48dp touch targets, contrast AA+, TalkBack labels like "Claude, work account, 72 percent used, resets in 2 hours 10 minutes".
- **Empty and error states** are written with care: say what happened and what the user can do.

### Key screens
1. Onboarding and per-platform opt-in disclosure
2. Dashboard
3. Platform detail (per account, per model)
4. Accounts (add, switch, reorder, re-authenticate, remove)
5. History and analytics
6. Notification settings
7. Settings (theme, sync interval, data and privacy, export)

---

## 8. Security and privacy

- Tokens encrypted at rest with Keystore-backed keys. Excluded from backups.
- No analytics, no ad SDKs, no crash reporter that captures request bodies.
- Redact tokens and account IDs from logs. Release builds log nothing sensitive.
- Certificate pinning is optional; do **not** disable TLS verification.
- Local data export (CSV or JSON) and one-tap "delete all data".
- Biometric lock option for the app.

---

## 9. Milestones

1. **Foundation**: project setup, design system, navigation, Room schema, token storage, theme.
2. **Claude provider**: auth, fetch, parse, dashboard card, detail page.
3. **ChatGPT + Codex provider**: same, with the shared endpoint.
4. **Accounts**: multiple accounts per platform, switcher, re-auth flow.
5. **Sync and events**: WorkManager, state-transition detection, notifications.
6. **History**: snapshots, daily/weekly analytics, reset history, trend and projection.
7. **Antigravity**: manual entry first, then companion mode.
8. **Widget, export, polish, accessibility pass, release build.**

Ship in order. Each milestone must build, run and be usable on its own.

---

## 10. Testing and quality bar

- Unit tests for parsers using recorded sample payloads (sanitized fixtures).
- Unit tests for the state machine: threshold crossing fires once, partial restore detected, unexpected reset detected.
- MockWebServer tests for 401 (re-auth), 429 (backoff), schema drift (Unavailable, no crash).
- Compose UI tests for the dashboard and account switching.
- No feature is "done" until it works in both themes and with large font scale.

---

## 11. Open questions (verify before building)

- Exact current response shapes for the Claude and ChatGPT usage endpoints.
- Which OAuth client / device-link flow is acceptable on Android for each service.
- Whether Codex limits are fully separate from ChatGPT limits in the response.
- Best transport for Antigravity companion mode (Firebase vs LAN vs file sync).

Resolve these with a small spike per provider before locking the adapter code.

---

## 12. License

TBD (suggest MIT or Apache-2.0).
