# Decision 0003: ChatGPT and Codex usage source

**Date:** 2026-12-11  
**Status:** Accepted for Milestone 3

## Context

The original roadmap proposed reading ChatGPT and Codex usage through an internal ChatGPT endpoint. That endpoint is undocumented. OpenAI's current supported Sign in with ChatGPT integration provides identity and optional authorization for eligible app inference requests; it does not grant general access to subscription quota telemetry.

## Decision

QuotaMeter will not call private ChatGPT usage endpoints or collect browser/session credentials. Milestone 3 will establish a compliant provider boundary and user-controlled fallback rather than ship an unauthorized network adapter.

Initial safe behavior:
- No approved usage source: Unavailable.
- User-entered values: Estimated.
- Usage review: open the official ChatGPT Settings → Usage page.
- Codex local status: user checks the official Codex CLI `/status` command; no private credential-store access.

## Consequences

- ChatGPT/Codex live quota cards remain unavailable until OpenAI documents or explicitly authorizes a read-only quota interface.
- Sign in with ChatGPT identity or plan-use permission must not be presented as quota-read permission.
- Manual values need validation, timestamps, and visible Estimated labels.
- Do not merge or double-count ChatGPT and Codex windows if they represent shared plan limits.
