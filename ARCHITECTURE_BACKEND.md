# Backend Architecture — Narrative Blogging Platform

Status: **Draft for review** — Phase 1 (Identity & Access) is fully specified and ready to implement. Phases 2-4 are outlined at schema/business-rule depth and will be detailed further, and possibly adjusted, when we reach them.

## 1. Vision

An elegant, scalable backend for a narrative blogging platform: writers get a beautiful, low-friction space to publish long-form work (drafts, private diary-style entries, themed series); readers get a calm reading experience built around genuine engagement (completed reads, saved collections) rather than vanity metrics.

## 2. Architectural Patterns

- **Layered architecture**: `controller` → `service` → `repository`, each layer with a single, well-defined responsibility. Controllers never touch repositories directly; services never depend on Spring MVC types.
- **DTOs at the boundary**: entities never cross into request/response bodies. Java `record`s are used for DTOs (immutable, concise, free `equals`/`toString`). Small hand-written mapper components (`XxxMapper`) convert entity ⇄ DTO — no MapStruct/codegen dependency for a domain this size.
- **RFC 7807 error responses**: a single `@RestControllerAdvice` translates exceptions (validation errors, not-found, access-denied, business-rule violations) into Spring's built-in `ProblemDetail`, so every error response has the same shape.
- **Stateless REST + JWT**: no server-side session state for the API itself; horizontal scaling is trivial.
- **Database migrations via Flyway**, replacing `ddl-auto: update`. Hand-written, versioned SQL migrations (`V1__baseline.sql`, `V2__identity_and_access.sql`, ...) are the source of truth for schema — this is the one addition beyond what we discussed; flagging it explicitly since `ddl-auto` was the status quo. It's the standard way to keep schema changes reviewable and reproducible across environments, and it's much cheaper to start now than to retrofit once there's real data.
- **RBAC via method security**: `@PreAuthorize` on service methods (not just controllers), so authorization rules live next to the business logic they protect, not scattered across routing.
- **Package-by-feature inside each layer** stays package-by-layer for now (`controller`, `service`, `repository`, `model`, `dto`, `security`) — the codebase is small enough that feature-packaging would be premature; revisit if it grows past Phase 2.

## 3. Tech Stack

| Concern | Choice |
|---|---|
| Framework | Spring Boot 4.1, Java 17 |
| Persistence | Spring Data JPA + Oracle (existing `docker-compose.yml`) |
| Migrations | Flyway |
| Caching / ephemeral state | Redis (token blacklist now; read-progress buffering, feed caching later) |
| Auth | Spring Security + JWT (`jjwt` library) |
| Validation | Jakarta Bean Validation |
| API docs | springdoc-openapi (already present) |
| Realtime (Phase 4) | Spring WebSocket / STOMP (already present) |
| Boilerplate reduction | Lombok (`@Getter`/`@Setter` on entities, kept as-is) |

## 4. A naming note: "Collections" means two different things

Your notes use "Collections" for two distinct concepts: an **author** grouping their own articles by theme, and a **reader** saving other people's articles to revisit. Keeping one name for both would collide in the API (`/api/collections` meaning two different things) and in the domain model. I'm splitting them:

- **`Series`** — author-owned, groups that author's own articles under a theme (e.g. "Chapters of my life"). Phase 2.
- **`Collection`** — reader-owned, a named list of saved/favorited articles (e.g. "Read later", "Favorites"). A default `Favorites` collection is auto-created per reader. Phase 3.

## 5. Domain Model (full target schema)

### 5.1 Identity & Access — Phase 1

**`users`**

| Column | Type | Notes |
|---|---|---|
| id | BIGINT PK | |
| username | VARCHAR, unique | |
| email | VARCHAR, unique | |
| password | VARCHAR | BCrypt hash |
| role | VARCHAR | `READER` \| `AUTHOR` \| `ADMIN`, default `READER` |
| enabled | BOOLEAN | default true; false = banned/deactivated |
| created_at | TIMESTAMP | |
| updated_at | TIMESTAMP | |

Portfolio fields (`displayName`, `bio`, `avatarUrl`) are deferred to Phase 3 — not needed until public author profiles exist (YAGNI).

**`refresh_tokens`**

| Column | Type | Notes |
|---|---|---|
| id | BIGINT PK | |
| user_id | FK → users | |
| token_hash | VARCHAR | SHA-256 of the token; raw token never stored |
| expires_at | TIMESTAMP | |
| revoked | BOOLEAN | set on logout / rotation |
| created_at | TIMESTAMP | |

**`author_requests`**

| Column | Type | Notes |
|---|---|---|
| id | BIGINT PK | |
| user_id | FK → users | requester |
| status | VARCHAR | `PENDING` \| `APPROVED` \| `REJECTED` |
| motivation | TEXT | why they want to become an author |
| reviewed_by | FK → users, nullable | admin who decided |
| reviewed_at | TIMESTAMP, nullable | |
| created_at | TIMESTAMP | |

A user may have at most one `PENDING` request at a time (enforced in service logic, not a DB constraint, since "at most one pending" isn't expressible as a simple unique index).

### 5.2 Article Core — Phase 2 (outline)

**`articles`** (extends the existing entity): `id`, `title`, `slug` (unique, URL-friendly), `excerpt`, `content`, `cover_image_url`, `status` (`DRAFT` \| `PRIVATE` \| `PUBLISHED` \| `TRASH`), `comments_enabled`, `published_at`, `trashed_at`, `author_id`, `category_id`, `series_id` (nullable), `created_at`, `updated_at`.

**`series`**: `id`, `title`, `slug`, `description`, `author_id`, `created_at`.

**Lifecycle rules**:
- Valid transitions: `DRAFT → PRIVATE|PUBLISHED`, `PRIVATE ⇄ PUBLISHED`, any non-`TRASH` state `→ TRASH`, `TRASH → ` previous state (restore).
- Moving to `TRASH` stamps `trashed_at`; a scheduled job (`@Scheduled`, daily) hard-deletes anything in `TRASH` for more than 30 days.
- "Auto-save" is a frontend concern hitting a normal `PATCH /api/articles/{id}` on a `DRAFT` — no special backend machinery needed, just an idempotent partial update.

### 5.3 Reader Engagement — Phase 3 (outline)

- **`collections`** (`id`, `user_id`, `name`, `created_at`) + **`collection_articles`** (join table) — reader-saved articles, see §4.
- **`likes`** (`user_id`, `article_id`, `created_at`, unique on the pair).
- **`comments`** (existing entity kept, gains nothing structurally yet — threading is deferred until asked for). Commenting is rejected at the service layer if the target article has `comments_enabled = false`.
- Author public profile: read-only projection over `users` (Phase 1 fields) + their `PUBLISHED` articles + `series` — no new tables, just new queries/DTOs.

### 5.4 Messaging & Soft Stats — Phase 4 (outline)

- **`conversations`** + **`messages`** for private messaging, delivered over STOMP/WebSocket, persisted for history.
- **`reading_progress`** (`user_id`, `article_id`, `seconds_spent`, `completed`, `last_position_percent`, `updated_at`, unique on the pair) — the "soft statistics" data source. High write volume (scroll/heartbeat events) is buffered in Redis per session and flushed to Postgres periodically rather than writing on every event — keeps the "encourage, don't surveil" framing scalable.

## 6. RBAC Matrix (Phase 1 scope)

| Action | READER | AUTHOR | ADMIN |
|---|---|---|---|
| Read published articles | ✅ | ✅ | ✅ |
| Submit author request | ✅ | — | — |
| Review author requests | — | — | ✅ |
| Manage own articles | — | ✅ | ✅ (moderation) |
| Ban/unban users | — | — | ✅ |

Enforced with `@PreAuthorize("hasRole('ADMIN')")` etc. at the service layer.

## 7. Authentication Flow (Phase 1)

1. `POST /api/auth/register` — creates a `READER`, hashes password with BCrypt.
2. `POST /api/auth/login` — verifies credentials, issues a short-lived **access token** (JWT, ~15 min, carries `sub`, `role`) and a long-lived **refresh token** (opaque random string; only its hash is persisted in `refresh_tokens`).
3. Each request: `JwtAuthFilter` validates the access token's signature/expiry and populates the `SecurityContext`.
4. `POST /api/auth/refresh` — rotates: validates the presented refresh token against its stored hash, revokes it, issues a new access + refresh pair. Rotation means a stolen, already-used refresh token is inert.
5. `POST /api/auth/logout` — revokes the current refresh token; the still-valid access token is pushed onto a Redis blacklist (TTL = remaining token lifetime) so it stops working immediately instead of waiting out its own expiry.

## 8. API Design (Phase 1)

Base path `/api`. JSON everywhere. Errors as `ProblemDetail` (RFC 7807).

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/auth/register` | public | create a READER account |
| POST | `/auth/login` | public | obtain access+refresh tokens |
| POST | `/auth/refresh` | public (valid refresh token) | rotate tokens |
| POST | `/auth/logout` | authenticated | revoke refresh token, blacklist access token |
| GET | `/users/me` | authenticated | current user profile |
| POST | `/author-requests` | READER | submit a request to become an AUTHOR |
| GET | `/author-requests` | ADMIN | list pending requests |
| PATCH | `/author-requests/{id}/approve` | ADMIN | approve → promotes user to AUTHOR |
| PATCH | `/author-requests/{id}/reject` | ADMIN | reject |

## 9. Testing Strategy

- **Unit tests** for service-layer business rules (state transitions, RBAC edge cases, token rotation logic) with Mockito.
- **Slice tests** (`@WebMvcTest`) for controllers — request validation, status codes, error shape.
- **Integration tests** (`@SpringBootTest` + Testcontainers-style or the existing Oracle container) for the full auth flow end-to-end.

## 10. Open Items for Later Phases

- Exact shape of realtime delivery for private messages (STOMP topic naming, presence).
- Whether "completed read" is threshold-based (e.g. ≥90% scroll) or time-based — needs a product decision, not just an engineering one.
- Moderation queue beyond author requests (reported comments/articles) — not specified yet, will design in Phase 4.
