# Backend

A Spring Boot REST + WebSocket API for a boutique blogging platform ("Narrative").

## Tech stack

| Concern | Choice |
|---|---|
| Language / runtime | Java 17, Spring Boot 4.1 |
| Build | Maven (`./mvnw`) |
| Database | Oracle 23ai+ (uses native `BOOLEAN` columns — older Oracle won't work). Run via `docker-compose.yml` (`gvenzl/oracle-free` image), never installed natively. |
| Schema | Flyway, 9 migrations under `src/main/resources/db/migration`, auto-applied on boot. Hibernate is `ddl-auto: validate` — it never creates schema itself. |
| Cache / buffering | Redis — used for the refresh-token blacklist and for buffering reading-progress heartbeats before flushing to Oracle. Hard dependency, not optional. |
| Auth | JWT (HS256, `jjwt`), rotating refresh tokens, BCrypt passwords, RBAC via `@PreAuthorize` |
| Realtime | STOMP over raw WebSocket (`/ws`), JWT validated at the CONNECT frame |
| Errors | RFC 7807 `ProblemDetail` responses everywhere |
| Container | `backend/Dockerfile`, multi-stage (Maven build → `eclipse-temurin:17-jre-alpine` runtime, non-root, healthcheck on `/api/categories`) |

## Domain model / business logic

- **Identity & access** — register/login/refresh/logout. Roles: `READER`, `AUTHOR`, `ADMIN`. A `READER` can submit an `AuthorRequest` (with a motivation); an `ADMIN` approves/rejects it, approval promotes the user to `AUTHOR`. First `ADMIN` account is auto-created on startup if none exists (`AdminBootstrapRunner`, controlled by `ADMIN_*` env vars).
- **Articles** — lifecycle `DRAFT → PUBLISHED ⇄ PRIVATE`, plus `TRASH` (with a `previousStatus` to restore from). Slugged, categorized, tagged, optionally grouped into an author's `Series`. `commentsEnabled` toggle per article.
- **Categories / Tags** — flat reference data, seeded via migration.
- **Series** — an author-owned ordered grouping of their own articles.
- **Comments** — flat (no threading), owned by the commenter; deletable by the author or an `ADMIN`. Only allowed on `PUBLISHED` articles.
- **Likes** — one per (user, article) pair.
- **Collections ("Private Notes")** — private, per-user bookmark lists. A default "Favorites" collection is created automatically on registration.
- **Reading progress** — the frontend sends periodic heartbeats (`secondsDelta`, `positionPercent`); a Redis buffer accumulates seconds and tracks max percent per (user, article) before periodic flush to Oracle, to avoid a DB write on every heartbeat.
- **Messaging** — 1:1 conversations between two users. Sending a message is a normal REST call; the backend then pushes it to the recipient in realtime via `convertAndSendToUser(...)` over STOMP, so only the *recipient's* open connection receives a live push (the sender already has the REST response).

## Security notes

- `SecurityConfig` permits `GET` on `/api/articles*`, `/api/categories`, `/api/tags`, `/api/authors/**` without auth; everything else requires a valid JWT.
- The WebSocket endpoint (`/ws`) itself accepts any origin at the transport level (`setAllowedOriginPatterns("*")`) but every STOMP action still requires the JWT set in the CONNECT frame's `Authorization` header — not an auth bypass, just worth knowing.
- CORS origins are controlled by `CORS_ALLOWED_ORIGINS` — since the frontend now deploys to Vercel (a different origin from this backend), this **must** include your real Vercel URL (e.g. `https://your-app.vercel.app`) or every browser request from it will be blocked.

## Running it

```bash
cp .env.example .env   # fill in every value — see comments in the file
docker compose up -d --build
```

This brings up Oracle, waits for it to report healthy, brings up Redis, then builds and starts the backend — one command, nothing else to install (no local JDK/Maven needed). First boot applies all 9 Flyway migrations automatically; watch `docker compose logs -f backend`.

Demo/seed data (`V9__seed_demo_content.sql`) creates 10 demo author accounts (all sharing the password `Password123!`) with 10+ published articles, likes, and comments — useful for trying the app immediately, but decide before a real deployment whether you want that publicly-known-password data live or not.

### A gotcha worth knowing

`AdminBootstrapRunner` and the Oracle image's own user-creation both only run **once**, the first time. Changing `ADMIN_PASSWORD` or `DB_PASSWORD` in `.env` later does **not** retroactively change a password already stored in an existing database — you'll get `ORA-01017` / a failed login even though `.env` "looks right". Either keep using whatever password things were actually first created with, or explicitly update it (`ALTER USER ... IDENTIFIED BY ...` for Oracle; a direct `UPDATE users SET password = '<bcrypt hash>'` for the app's own users table). A fresh database (`docker compose down -v` then back up) never has this problem.

## Deployment

Runs on your own server (Ubuntu or otherwise) via the containerized `backend` + `database` + `cache` services in `docker-compose.yml`. The frontend is deployed separately (Vercel) — see `ARCHITECTURE_FRONTEND.md` — so this backend needs to be reachable from the public internet on its own (its own domain/subdomain or IP:port), with `CORS_ALLOWED_ORIGINS` pointing at the Vercel URL.
