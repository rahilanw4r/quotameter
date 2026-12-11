# ChatGPT and Codex provider verification

**Verification date:** 2026-12-11

## Decision

Do not implement the community-observed private endpoint
`GET https://chatgpt.com/backend-api/wham/usage` in QuotaMeter.

The endpoint is not a documented public usage API. The repository's previous proposal to send ChatGPT session credentials or cookies to it is not an acceptable production integration. Do not collect passwords, browser cookies, local Codex credentials, or session tokens. Do not reverse engineer private authentication flows or attempt to bypass usage limits.

Until OpenAI documents or approves a read-only subscription-usage interface, ChatGPT and Codex quota values must be **Unavailable** unless the user enters them manually. Manual values must be marked **Estimated** and must never be represented as provider-verified Live data.

## Official integration capabilities reviewed

### Sign in with ChatGPT

OpenAI's Sign in with ChatGPT is a supported OAuth/OpenID Connect integration. Identity scopes can provide verified account identity. Separate authorization can permit eligible apps to make eligible Responses API requests using the user's ChatGPT plan.

That plan-use permission is not a general-purpose account-data permission and does not expose ChatGPT conversations, memories, API keys, or subscription quota telemetry. QuotaMeter is a monitoring app, not an AI inference client, so it must not request plan-use permission merely to inspect usage.

For identity-only sign-in, request only the scopes required by the official identity integration. Do not infer plan usage or remaining quota from the presence of an identity token.

### Usage visibility

OpenAI directs users to ChatGPT **Settings → Usage** to review usage by connected apps and manage app limits. QuotaMeter may provide a clearly labelled external shortcut to that page. The shortcut is navigation only; it does not imply that QuotaMeter can read the page or its values.

Official reference:
- https://developers.openai.com/siwc/quickstart
- https://developers.openai.com/siwc
- https://developers.openai.com/cookbook/articles/sign-in-with-chatgpt
- https://developers.openai.com/siwc/token-sharing-open-source/profiles-and-sessions
- https://openai.com/policies/sign-in-with-chatgpt-terms/

### Codex

Codex subscription usage is associated with the user's ChatGPT plan and workspace. Official Codex sign-in documentation describes ChatGPT sign-in and API-key sign-in for Codex clients; it does not define a third-party quota-monitoring API.

The Codex CLI's own `/status` command is an official user-facing way to inspect local account and usage status. QuotaMeter must not read or parse private Codex credential stores. A future user-initiated import can be considered only if it uses a documented, stable export or explicit copy/paste flow and is clearly labelled Estimated.

Official reference:
- https://learn.chatgpt.com/docs/auth

## Milestone 3 implementation boundary

Allowed:
1. Add a ChatGPT/Codex provider module that returns Unavailable when no approved usage source is configured.
2. Add user-entered usage windows and reset times, marked Estimated.
3. Add an external action that opens ChatGPT Settings → Usage.
4. Keep ChatGPT and Codex as distinct dashboard identities if the user wants separate labels, while avoiding double-counting shared plan limits.
5. Add parser and validation tests for user-entered values.

Not allowed:
1. Calling `/backend-api/wham/usage` or other undocumented ChatGPT endpoints.
2. Requesting ChatGPT plan-use OAuth scopes for quota monitoring.
3. Collecting passwords, browser cookies, session tokens, or private Codex credentials.
4. Showing sample or manually entered values as Live.
5. Claiming that Sign in with ChatGPT grants quota-read access.

## Required data-state behavior

- Official provider quota API unavailable: `Unavailable`.
- User-entered percentage/reset: `Estimated`.
- A future documented and authorized provider response: `Live`, only after its schema and authorization are verified.

No production network adapter should be enabled until an official read-only usage interface and its permitted authorization flow are documented.
