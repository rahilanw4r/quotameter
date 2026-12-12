# Decision 0004: Consumer subscription quota integration boundaries

**Date:** 2026-12-13  
**Status:** Accepted for Milestone 3 research

## Context

QuotaMeter's roadmap calls for investigating official subscription quota sources for Claude.ai, ChatGPT, Codex, and Google Antigravity. A successful sign-in, API key, or inference entitlement is not by itself permission to read subscription quota telemetry.

The existing provider research establishes that:
- OpenAI's documented Sign in with ChatGPT integration is for identity and eligible app inference authorization; it is not a general subscription-usage API.
- OpenAI's Codex user-facing `/status` command can show status to the signed-in user, but the app must not inspect private Codex credential stores.
- Anthropic's documented Console/Admin analytics APIs concern API organization usage, not Claude.ai Pro/Max subscription limits. The community-observed Claude Code usage endpoint remains undocumented and is not an approved integration contract.
- A Gemini Developer API key provides access to Gemini API usage/quota, not Google Antigravity personal-plan quota.
- No documented, approved third-party read-only Antigravity subscription quota API has been established in this research.

## Decision

Do not add consumer-subscription network adapters until the provider publishes or explicitly authorizes both:
1. A read-only usage/quota interface with a documented response contract.
2. An authorization flow that explicitly permits a third-party quota-monitoring app to access that data.

Do not use private web-app endpoints, private OAuth clients/scopes, browser cookies, session tokens, password collection, or local credential-store scraping. Do not infer subscription quota from API billing, model request access, identity claims, or an inference entitlement.

## Provider disposition

| Product | Supported data path today | Consumer subscription quota disposition |
|---|---|---|
| Claude.ai Pro/Max | Manual entry; separate Anthropic API organization analytics for eligible Admin/Analytics credentials | Unavailable until Anthropic documents an approved consumer quota interface |
| ChatGPT subscription | Manual entry; official user can review Settings → Usage | Unavailable until OpenAI documents an approved third-party quota interface |
| Codex subscription | Manual entry; user can inspect Codex CLI `/status` | Unavailable; do not inspect local Codex credentials |
| Google Antigravity | Manual entry only; Gemini Developer API access is a separate product | Unavailable until Google documents an approved Antigravity quota interface |

## Required product behavior

- No documented and authorized source: show **Unavailable**.
- User-entered values: show **Estimated**, with the entry timestamp.
- Provider-reported data from a documented and authorized endpoint: show **Live**, and preserve source timestamps/reset metadata.
- Keep API usage and consumer subscription quota in separate data models and UI sections.
- Never populate a consumer quota card with API token totals or API billing data.

## Official documentation starting points

- OpenAI Sign in with ChatGPT: https://developers.openai.com/siwc
- OpenAI Sign in with ChatGPT quickstart: https://developers.openai.com/siwc/quickstart
- OpenAI Sign in with ChatGPT terms: https://openai.com/policies/sign-in-with-chatgpt-terms/
- Anthropic OAuth apps: https://platform.claude.com/docs/en/manage-claude/oauth-apps/endpoints-and-parameters
- Anthropic Claude Code plan usage: https://support.claude.com/en/articles/11145838-use-claude-code-with-your-pro-max-or-ultra-plan
- Google Gemini API rate limits: https://ai.google.dev/gemini-api/docs/rate-limits

These documentation links describe adjacent supported products and capabilities; they do not establish consumer quota-read permission for QuotaMeter. Re-check official documentation before implementing any provider adapter.
