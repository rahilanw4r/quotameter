package com.bootscreen.quotameter.core.data.model

enum class Platform { CLAUDE, CHATGPT, CODEX, ANTIGRAVITY }
enum class DataState { LIVE, ESTIMATED, UNAVAILABLE }
enum class ConnectionStatus { CONNECTED, SYNCING, STALE, ERROR, NEEDS_REAUTH }
enum class WindowKind { SESSION_5H, DAILY, WEEKLY, MODEL_WEEKLY, CREDITS }
enum class QuotaEventType { WARN80, WARN90, EXHAUSTED, PARTIAL_RESTORE, RESET, REAUTH }
