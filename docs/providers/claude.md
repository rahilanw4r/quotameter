# Claude provider verification notes

**Verification date:** 2026-12-11

## Endpoint observed in current community implementations

`GET https://api.anthropic.com/api/oauth/usage`

Observed headers:
- `Authorization: Bearer <OAuth access token>`
- `anthropic-beta: oauth-2025-04-20`

The response commonly exposes `limits[]` entries with `kind`, `percent`, `resets_at`, and optional `scope.model.display_name`. Older observed shapes expose `five_hour.utilization` and `seven_day.utilization`. This is not an Anthropic public API contract.

## Reliability and risk

- Endpoint and schema are undocumented; treat them as replaceable and fail closed on unknown data.
- Community implementations report rate limiting; do not poll faster than once every five minutes per token.
- HTTP 401/403 must become Needs re-authentication; 429 must become Rate limited.
- API-key billing does not provide subscription session/weekly quotas through this endpoint.
- No account identifiers or access tokens may be logged.

## Authentication blocker

Anthropic's public OAuth documentation describes OAuth app flows for API/workspace integrations. It does not document a supported third-party flow for the subscription OAuth scope used by Claude Code's usage endpoint. The project must not embed Claude Code's private OAuth client ID, copy a private login flow, or ask users to paste long-lived secrets as a workaround.

The adapter is therefore implemented behind `ClaudeAccessTokenSource`, but no production token source or sign-in UI is wired. This is intentional until Anthropic's permitted auth path is established.

## Sources reviewed

- https://github.com/acrdlph/cclimits — documents the current community-observed endpoint, request headers, and its undocumented status.
- https://github.com/unitcraft/claude-limits — corroborates the `limits[]` response fields and legacy top-level fields.
- https://platform.claude.com/docs/en/manage-claude/oauth-apps/endpoints-and-parameters — official OAuth documentation; does not establish subscription-usage scope access.
- https://support.claude.com/en/articles/11145838-use-claude-code-with-your-pro-max-or-ultra-plan — official explanation of session and weekly plan limits.

These sources are implementation research, not authorization from Anthropic to use the undocumented endpoint.
