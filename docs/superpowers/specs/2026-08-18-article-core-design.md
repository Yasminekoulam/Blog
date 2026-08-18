# Phase 2 — Article Core: Design Spec

Status: Approved (user delegated remaining decisions; see Decisions Log)

## 1. Purpose

Replace the pre-Phase-1 `Article` scaffolding (raw entity exposed via
controller, hardcoded author, no lifecycle) with a real implementation of
`ARCHITECTURE_BACKEND.md` §5.2 (Article Core) and the `Series` grouping
concept from §4, following the same layered/DTO/RFC-7807/`@PreAuthorize`
conventions established in Phase 1.

Out of scope (separate future specs): `Collection` (reader-saved articles),
`Like`, `Comment` business rules beyond the entity already present,
author public profiles, messaging, reading-progress tracking.

## 2. Decisions Log

Decisions made collaboratively, then remaining calls delegated to Claude
by the user ("I give you the authority to choose whatever you think is
right... I need you to keep developing the project") partway through
clarification:

| # | Decision | Chosen |
|---|---|---|
| 1 | Category/Tag scope | Read-only listing endpoints only; creation deferred |
| 2 | Slug generation | Server-generated from title on create; collision → numeric suffix |
| 3 | Article read endpoints | Two endpoints: public `GET /api/articles` (PUBLISHED only) + `GET /api/articles/mine` (owner, any status) |
| 4 | Lookup key | Numeric `id` everywhere (slug is a stored field only, not a route key) |
| 5 | Pagination | Spring Data `Pageable` on both list endpoints |
| 6 | Admin moderation scope | Admin can trash/restore any article and read any article regardless of status; cannot edit another author's content fields |
| 7 | Restore mechanism | New `previous_status` column captures the status just before a TRASH transition, used to restore |
| 8 | Manual hard-delete | Removed. Deletion is soft (→ TRASH) plus the scheduled 30-day hard-delete job the doc specifies. No direct hard-delete endpoint. |
| 9 | Series visibility (this phase) | Owner + ADMIN only. Public visibility arrives with Phase 3's author profile work. |
| 10 | Series deletion vs referencing articles | `articles.series_id` FK is `ON DELETE SET NULL` — deleting a series detaches its articles rather than cascading. |
| 11 | List response shape | `ArticleSummaryResponse` (excerpt, no body) for list endpoints; `ArticleResponse` (full content) for single-article GET — standard blog list/detail split. |
| 12 | Publish content requirement | `POST /publish` rejects blank `content` with 409; DRAFT articles may otherwise be empty (auto-save flow can create a title-only draft). |

## 3. Data Model Changes

### 3.1 `articles` table (migration `V4`)

Drop: `published` (replaced by `status`).

Add:
| Column | Type | Notes |
|---|---|---|
| slug | VARCHAR2(255) UNIQUE NOT NULL | server-generated |
| excerpt | VARCHAR2(500) NULL | |
| cover_image_url | VARCHAR2(1000) NULL | |
| status | VARCHAR2(20) NOT NULL | `DRAFT`\|`PRIVATE`\|`PUBLISHED`\|`TRASH`, default `DRAFT` |
| previous_status | VARCHAR2(20) NULL | set on trash, cleared on restore |
| comments_enabled | BOOLEAN DEFAULT TRUE NOT NULL | |
| published_at | TIMESTAMP NULL | set once, on first publish |
| trashed_at | TIMESTAMP NULL | set on trash, cleared on restore |
| series_id | NUMBER(19,0) NULL, FK → series, ON DELETE SET NULL | |
| updated_at | TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL | |

`content` is already nullable in the existing schema (V1), which already
supports title-only drafts — no change needed there.

### 3.2 `series` table (new, migration `V4`)

`id`, `title`, `slug` (unique), `description` (nullable), `author_id` (FK →
users), `created_at`.

## 4. API Surface

All under `/api`. JSON, RFC 7807 errors, consistent with Phase 1.

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/articles` | public | paginated PUBLISHED articles, newest first |
| GET | `/articles/mine` | AUTHOR | paginated, caller's own articles, any status |
| GET | `/articles/{id}` | varies | PUBLISHED → anyone; DRAFT/PRIVATE/TRASH → owner or ADMIN only (else 404) |
| POST | `/articles` | AUTHOR | create a DRAFT |
| PATCH | `/articles/{id}` | owner | partial edit of content fields; 409 if status=TRASH |
| POST | `/articles/{id}/publish` | owner | DRAFT\|PRIVATE → PUBLISHED |
| POST | `/articles/{id}/make-private` | owner | DRAFT\|PUBLISHED → PRIVATE |
| POST | `/articles/{id}/trash` | owner or ADMIN | any non-TRASH → TRASH |
| POST | `/articles/{id}/restore` | owner or ADMIN | TRASH → previous_status |
| GET | `/categories` | public | list all |
| GET | `/tags` | public | list all |
| POST | `/series` | AUTHOR | create |
| GET | `/series/mine` | AUTHOR | list caller's own |
| GET | `/series/{id}` | owner or ADMIN | get one |
| PATCH | `/series/{id}` | owner | update title/description |
| DELETE | `/series/{id}` | owner | delete (articles detached, not deleted) |

Invalid status transitions → 409 via a new `InvalidArticleStatusTransitionException`.

## 5. Business Rules

- Status transitions enforced in `ArticleService`, matching doc §5.2:
  `DRAFT → PRIVATE|PUBLISHED`, `PRIVATE ⇄ PUBLISHED`, any non-TRASH `→ TRASH`,
  `TRASH → previous_status` only.
- `publishedAt` is stamped only the first time an article becomes
  PUBLISHED; later PRIVATE/PUBLISHED cycles don't reset it.
- A daily `@Scheduled` job (`ArticleTrashCleanupJob`) hard-deletes any
  article with `status = TRASH` and `trashed_at` older than 30 days.
- Ownership: an AUTHOR may only mutate their own articles/series. ADMIN
  may trash/restore any article (moderation) and read any article
  regardless of status, but cannot edit content fields it doesn't own.
- Slug collisions resolved by appending `-2`, `-3`, ... to the slugified
  title until unique (both Article and Series).

## 6. Testing Strategy

Same shape as Phase 1: Mockito unit tests for `ArticleService`/
`SeriesService` (transition rules, ownership, RBAC edge cases),
`@WebMvcTest` slices for the three controllers, plus one
`@SpringBootTest` smoke assertion that the scheduled job bean wires up.
