# Phase 4b — Private Messaging: Design Spec

Status: Approved (user delegated remaining decisions to Claude)

## 1. Purpose

Implement the messaging half of `ARCHITECTURE_BACKEND.md` §5.4: private, persisted
conversations between two users, with realtime delivery over STOMP/WebSocket. The doc's
open-items list (§10) explicitly flags "exact shape of realtime delivery... STOMP topic
naming, presence" as unresolved — this spec resolves it.

Out of scope: presence/online indicators (doc flags this as a separate open item, not
required for persisted messaging to work); group conversations (doc says "private
messaging," singular pattern, and nothing in the codebase suggests multi-party need);
a moderation queue for reported messages (doc ties this to a future, not-yet-designed
Phase, and it isn't messaging-specific).

## 2. Decisions Log

| # | Decision | Rationale |
|---|---|---|
| 1 | 1:1 conversations only, no group chat | Doc says "private messaging" with no group-chat signal anywhere in the architecture doc; simplest model that satisfies the stated requirement. |
| 2 | `conversations` stores `participant_a_id`/`participant_b_id` directly (canonically ordered, lower user id first), not a join table | With exactly two fixed participants per conversation, a join table adds a join for no benefit; canonical ordering makes "does a conversation between X and Y exist" a single indexed lookup regardless of who's asking. |
| 3 | **Sending a message is a REST call, not a STOMP `SEND`**; STOMP/WebSocket is used only for realtime *delivery* (server → subscribed client) | Keeps the write path inside the existing controller → service → repository → RBAC pattern (testable the same way as everything else), and avoids needing a second, parallel authorization mechanism for inbound STOMP frames. STOMP is used for exactly what the doc asks for — realtime delivery — and nothing more. |
| 4 | STOMP `CONNECT` frames are authenticated via a `ChannelInterceptor` reading a `Bearer` token from the STOMP `Authorization` native header, validated with the existing `JwtService` | Browsers can't set custom headers on the raw WebSocket handshake, but STOMP.js and equivalent clients can set `connectHeaders` on the CONNECT frame — this is the standard, documented Spring approach and reuses `JwtService`/`CustomUserDetailsService` instead of inventing new auth machinery. |
| 5 | Delivery uses Spring's simple broker + `convertAndSendToUser(username, "/queue/messages", ...)` | Per-user destinations are Spring's built-in idiom for "push to this specific logged-in user" and need no manual topic-per-conversation bookkeeping. |
| 6 | `/ws/**` is `permitAll` at the `SecurityConfig` filter-chain level | The HTTP upgrade handshake itself carries no JWT (see decision 4) — real authentication happens one level up, inside the STOMP CONNECT frame via the channel interceptor, not the HTTP layer. |
| 7 | Message history ordered oldest-first (`createdAt ASC`) | Matches natural chat-reading order; the doc frames messages as being "persisted for history." |
| 8 | A user cannot start a conversation with themselves | Same self-referential nonsense guard as everywhere else that models a relationship between two users. |
| 9 | No read receipts, no message editing/deletion | Not mentioned anywhere in the doc; adding them now would be scope creep beyond "conversations + messages... persisted for history." |

## 3. Data Model (migration `V7`)

**`conversations`** (new): `id`, `participant_a_id` (FK → users), `participant_b_id` (FK →
users), `created_at`. Unique `(participant_a_id, participant_b_id)`.

**`messages`** (new): `id`, `conversation_id` (FK, `ON DELETE CASCADE`), `sender_id` (FK →
users), `content VARCHAR2(4000)`, `created_at`.

## 4. API Surface

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/conversations` | any authenticated | `{recipientUsername}` → start or return existing conversation |
| GET | `/conversations/mine` | any authenticated | paginated, own conversations + last-message preview |
| GET | `/conversations/{id}/messages` | participant only | paginated history, oldest first |
| POST | `/conversations/{id}/messages` | participant only | `{content}` → persist + push to recipient over STOMP |
| WS | `/ws` (STOMP CONNECT) | Bearer token in STOMP `Authorization` header | realtime channel; client subscribes to `/user/queue/messages` |

`SecurityConfig` needs one new rule: `/ws/**` → `permitAll`.

## 5. Testing Strategy

- `ConversationServiceTest` / `MessageServiceTest` — start-or-get idempotency, self-message
  rejection, participant-only access, ordering.
- `ConversationControllerTest` / `MessageControllerTest` — status codes, validation, wiring
  (role gating not exercised in `@WebMvcTest` slices, per the established Phase 2 finding).
- `StompAuthChannelInterceptorTest` — unit test constructing a fake STOMP CONNECT `Message`
  with an `Authorization` header, verifying the resulting `Principal` is set correctly (or
  left unset for a missing/invalid token), without needing a live WebSocket connection.
- Manual smoke test: a live two-browser-tab (or two-`curl`+one-STOMP-client) check that a
  message sent via REST by user A arrives in real time for a connected, subscribed user B.
