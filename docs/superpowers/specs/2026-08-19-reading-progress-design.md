# Phase 4a — Reading Progress (Soft Stats): Design Spec

Status: Approved (user delegated remaining decisions to Claude)

## 1. Purpose

Implement the `reading_progress` half of `ARCHITECTURE_BACKEND.md` §5.4: per-(user, article)
tracking of time spent and furthest scroll position, buffered in Redis and flushed to Oracle
periodically rather than written on every heartbeat — the "encourage, don't surveil" framing
the doc calls for.

Private messaging (the other half of §5.4) is a separate sub-project — different technology
(WebSocket/STOMP vs REST), different security model (JWT must be validated at the STOMP
CONNECT frame, not per-request), no shared entities. Tackled next as Phase 4b.

## 2. Decisions Log

| # | Decision | Rationale |
|---|---|---|
| 1 | Completion rule: `lastPositionPercent >= 90` | User delegated the call; doc flagged this as needing a product decision. Scroll-threshold is the simplest, most common approach, needs no read-time estimation, and doesn't penalize fast readers. |
| 2 | "Per session" (doc's phrase) interpreted as "per (user, article) pair" | The API is stateless JWT, not HTTP-session-based; a running Redis-buffered total per (user, article) is the natural analogue and matches how the client would send heartbeats regardless of page reloads within a reading. |
| 3 | Client sends a **delta** (`secondsDelta`) per heartbeat, not a cumulative total | Lets the server accumulate via `HINCRBY` without a read-modify-write round trip, keeping the buffer write O(1) and race-tolerant. |
| 4 | `lastPositionPercent` in Redis is a running max, never decremented | Scrolling back up shouldn't erase "how far this reader got." |
| 5 | Dirty-tracking via a Redis Set instead of `KEYS`-scanning on flush | `KEYS` is an O(n) blocking scan and a known anti-pattern; a Set of "pending" `(user,article)` pairs makes the flush job O(dirty count) instead of O(all Redis keys). |
| 6 | Flush decrements the buffered seconds by exactly what was read (`HINCRBY -N`), not a blind reset to 0 | A heartbeat racing with the flush job would otherwise be silently dropped; decrementing by the exact drained amount preserves it for the next cycle. |
| 7 | `GET .../reading-progress/mine` merges the persisted DB row with the not-yet-flushed Redis buffer | Without this, a reader's own progress would appear to lag by up to one flush interval, which reads as broken rather than eventually-consistent. |
| 8 | Flush runs on a fixed 60-second rate (`@Scheduled(fixedRate = 60000)`), not a cron alignment | "Periodically" per the doc; a fixed rate is simpler than cron for a sub-minute cadence and doesn't need wall-clock alignment the way the daily trash job did. |
| 9 | Recording a heartbeat still requires the target article to be `PUBLISHED` | Same 404-not-leak invariant as every other engagement action in Phase 3. |

## 3. Data Model (migration `V6`)

**`reading_progress`** (new): `id`, `user_id` (FK, `ON DELETE CASCADE`), `article_id` (FK,
`ON DELETE CASCADE`), `seconds_spent NUMBER(19,0) DEFAULT 0`, `completed BOOLEAN DEFAULT FALSE`,
`last_position_percent NUMBER(3,0) DEFAULT 0`, `updated_at`. Unique `(user_id, article_id)`.

**Redis keys** (no schema, documented for implementers):
- `reading-progress:pending:{userId}:{articleId}` — Hash `{seconds, percent}`, the buffered-not-yet-flushed delta/max for that pair.
- `reading-progress:dirty` — Set of `"{userId}:{articleId}"` strings needing a flush pass.

## 4. API Surface

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/articles/{id}/reading-progress` | any authenticated | heartbeat: `{secondsDelta, positionPercent}`, buffered only |
| GET | `/articles/{id}/reading-progress/mine` | any authenticated | caller's merged (DB + buffer) progress |

No new `SecurityConfig` rule needed — these paths don't match any existing `permitAll`
wildcard, so they correctly fall through to `anyRequest().authenticated()`.

## 5. Testing Strategy

- `ReadingProgressBufferTest` — Redis interaction unit tests, mocking `StringRedisTemplate` +
  `HashOperations`/`SetOperations`, matching `TokenBlacklistServiceTest`'s existing mocking style.
- `ReadingProgressServiceTest` — heartbeat validation (article must be published), `getMine`
  merge arithmetic, completion-flag logic.
- `ReadingProgressFlushJobTest` — new-row creation, existing-row accumulation, completion
  threshold crossing, skip-when-empty.
- `ReadingProgressControllerTest` — status codes, `@Valid` bounds on the heartbeat DTO.
