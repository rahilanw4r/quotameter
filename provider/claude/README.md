# Claude provider

This adapter reads subscription usage from `GET https://api.anthropic.com/api/oauth/usage`.

**This is an undocumented Anthropic endpoint, not a supported public API.** Its schema and availability can change without notice. The adapter is read-only, isolated from the UI, and fails closed when it cannot parse a known quota window.

Request headers:
- `Authorization: Bearer <user OAuth access token>`
- `anthropic-beta: oauth-2025-04-20`
- `Accept: application/json`

Handled responses:
- `200`: parse known `limits[]` entries; legacy `five_hour` / `seven_day` fields are a fallback.
- `401` / `403`: Needs re-authentication.
- `429`: Rate limited.
- Other HTTP/network failures: unavailable.

The parser recognizes `session`, `weekly_all`, and `weekly_scoped`. Unknown kinds and malformed percentages are ignored. No usage values are synthesized.

## Authentication status

The adapter accepts a token-source abstraction, but this milestone does **not** ship a sign-in flow. Anthropic's documented OAuth app flow is for API/workspace integrations and does not establish that a third-party Android app can obtain the subscription OAuth scope used by Claude Code. Do not embed Claude Code's private client identifier or imitate its login without an approved integration path. Until that is resolved, the provider returns Needs re-authentication when no token source is configured.

Before enabling this provider in a release build:
1. Confirm an approved OAuth client and permitted subscription-usage scope with Anthropic.
2. Implement PKCE and refresh-token rotation using the approved flow.
3. Store credentials using Android Keystore-backed encryption, excluded from backups.
4. Verify sanitized current response fixtures against an account the developer is authorized to use.
5. Add MockWebServer coverage for 401, 403, 429, server errors, and schema drift.
