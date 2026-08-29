# Deployment Notes

This document exists for whoever (human or LLM) deploys this app next, without the
context of having built it. Read the "Critical facts" section first — every item
there is something that is invisible from just skimming the `backend/` and
`frontend/` folders, and each one will cause a confusing failure if missed.

Target environment assumed below: a single Ubuntu Server host you control directly
(matches the current deployment plan). Adjust if deploying to managed
infra/containers instead — the facts still apply, only the mechanics change.

## Critical facts (read this before doing anything)

1. **The database must be Oracle 23ai or newer — not "any Oracle".**
   Migrations `V3`, `V4`, `V5`, and `V7` use native `BOOLEAN` columns, a type Oracle
   only supports from 23ai onward. Older Oracle (19c, 21c, older XE) will fail to
   apply these migrations.

   Local development already runs Oracle this way via **`docker-compose.yml` at the
   repo root**, which pulls `gvenzl/oracle-free:latest` (the official Oracle
   Database Free / 23ai community image) plus a Redis container. Reuse this exact
   compose file on the server — installing Oracle natively on Ubuntu is a much
   harder path and there is no need for it here.

2. **Redis is a hard runtime dependency, not optional caching.** It backs two
   things directly:
   - The refresh-token blacklist (`TokenBlacklistService`) — logout and token
     rotation depend on it.
   - Buffering reading-progress heartbeats before they're flushed to Oracle
     (`ReadingProgressBuffer`).
   If Redis is unreachable, auth rotation and reading-progress silently misbehave.
   It's the `cache` service in the same `docker-compose.yml`.

3. **Hibernate does not create schema.** `ddl-auto: validate` — Flyway is the only
   thing that creates/updates tables, and it runs automatically on Spring Boot
   startup (`spring.flyway.enabled: true`). A fresh database just needs the right
   credentials; the app will apply all 9 migrations on first boot. No manual SQL
   step is needed. Watch the startup logs for "Successfully applied N migrations".

4. **Migration `V9__seed_demo_content.sql` seeds 10 demo author accounts that all
   share the password `Password123!`.** This is real demo/portfolio content
   (articles, likes, comments) seeded automatically like any other migration —
   there is no separate "dev only" flag on it. Decide *before* first boot:
   - Keep it if this is a demo/portfolio deployment and public demo logins are fine.
   - Otherwise, remove/neutralize this migration file before building, or delete
     those 10 users after first boot, before exposing the server publicly.

5. **Every secret currently defaults to an insecure, literal dev value baked into
   `backend/src/main/resources/application.yaml`.** All of them are read via
   `${ENV_VAR:default}`, so overriding via environment variables is already
   supported — just make sure every one of these is actually set in production:

   | Env var | Dev default | Why it matters |
   |---|---|---|
   | `JWT_SECRET` | `a-dev-only-change-me-secret-key...` (literal string in the yaml) | **Highest priority.** Anyone with this value can forge valid login tokens for any user. Generate a long random secret. |
   | `DB_USERNAME` / `DB_PASSWORD` | `blog_admin` / `BlogSecret2026!` | DB access |
   | `ADMIN_USERNAME` / `ADMIN_EMAIL` / `ADMIN_PASSWORD` | `admin` / `admin@example.com` / `Admin123!` | Auto-creates a real ADMIN account on first boot if none exists yet (`AdminBootstrapRunner`) — with these defaults if not overridden |
   | `CORS_ALLOWED_ORIGINS` | `http://localhost:4200` | If not set to the real frontend origin, the browser will block every API call with a CORS error |

   Separately: `WebSocketConfig` sets `setAllowedOriginPatterns("*")` on the `/ws`
   STOMP endpoint — this is *not* controlled by `CORS_ALLOWED_ORIGINS` and is wide
   open regardless. STOMP connections still require a valid JWT to do anything, so
   it's not an auth bypass, but it's worth tightening for a real deployment.

   **Ready-made template for all of this** (committed, no real secrets inside):
   `.env.example` (root) → copy to `.env`, fill in every value. `docker-compose.yml`
   reads it automatically and now runs Oracle, Redis, **and** the backend itself
   (see fact #11 — the backend is containerized). The real, filled-in `.env` is
   gitignored — never commit it.

   `backend/.env.production.example` and `backend/narrative-blog.service.example`
   are kept as an **alternative**, non-Docker path (run the jar directly via
   systemd instead of the `backend` container) — use one approach or the other,
   not both.

   ⚠️ **Gotcha we hit ourselves while testing this**: the `gvenzl/oracle-free`
   image only reads `APP_USER_PASSWORD` the *first time* it initializes a fresh
   database volume. If your Oracle container already existed before you filled
   in `.env` (e.g. you'd been running it locally with the compose file's
   fallback defaults), changing `DB_PASSWORD` in `.env` does **not** change the
   password already stored in that database — you'll get `ORA-01017: invalid
   credential` even though `.env` "looks right". Either rotate the real DB
   password to match (`ALTER USER blog_admin IDENTIFIED BY "new-password";` via
   `sqlplus ... AS SYSDBA`), or just keep using whatever password the DB was
   actually initialized with. A brand-new Oracle volume never has this problem.

6. **The Angular production build expects to be served from the *same origin* as
   the API, via a reverse proxy — not a separate domain.**
   `frontend/src/environments/environment.production.ts` sets `apiUrl: '/api'`
   and `wsUrl: '/ws'` — relative paths, not full URLs. This means nginx (or
   whatever sits in front) **must** serve the Angular app and proxy `/api/**` and
   `/ws` to the Spring Boot backend under the same public hostname. If backend and
   frontend end up on different domains/ports without this proxy, the frontend's
   API calls silently go to the wrong place and the app looks broken with no
   obvious error in the browser console pointing at the real cause.

7. **The WebSocket proxy needs explicit `Upgrade`/`Connection` header handling.**
   This is the single most commonly forgotten nginx step for this kind of app —
   REST endpoints will work perfectly while the realtime messaging feature quietly
   fails to connect, because a default reverse-proxy block does not upgrade the
   connection to the WebSocket protocol.

8. **The Angular static build output lives in `frontend/dist/frontend/browser/`,
   not `frontend/dist/frontend/`.** Point nginx's `root` at the `browser`
   subfolder specifically — the parent folder also contains `3rdpartylicenses.txt`
   and a `prerendered-routes.json` that are not meant to be served directly.

9. **Client-side routing needs an nginx fallback**: `try_files $uri $uri/
   /index.html;`. Without it, a direct load or refresh on a deep link like
   `/articles/5` 404s instead of letting Angular's router handle it.

10. **`spring-boot-devtools` is a dependency of the backend.** In local dev, it
    auto-restarts the app (and re-runs Flyway) whenever a file under
    `src/main/resources` changes — this is how new seed migrations got applied
    automatically during development. Spring Boot's repackage step normally
    excludes devtools from the runnable production jar automatically, but
    double-check the built jar doesn't include it, and don't run the backend via
    `mvn spring-boot:run` with a live filesystem watch in production.

11. **The backend is containerized** (`backend/Dockerfile`, multi-stage:
    Maven build → slim `eclipse-temurin:17-jre-alpine` runtime, non-root user,
    built-in healthcheck hitting `/api/categories`). It's wired into
    `docker-compose.yml` as the `backend` service, on the same network as
    `database`/`cache`, reached by service name (`DB_HOST=database`,
    `REDIS_HOST=cache` — this is *why* `application.yaml`'s datasource URL
    became `${DB_HOST:localhost}` instead of a hardcoded `localhost`). Built
    and boot-tested end to end while writing this doc: image builds, connects
    to both Oracle and Redis over the Docker network, serves real data, and a
    login succeeds. `depends_on: condition: service_healthy` makes the backend
    wait for Oracle's own healthcheck rather than crash-looping while Oracle is
    still initializing on a fresh volume (which can take a couple of minutes).

    The **frontend** still has no Dockerfile — it's a static build (see fact
    #6), simplest served directly by nginx rather than containerized.

12. **No CI/CD pipeline exists.** Deployment today is entirely manual, end to end.

13. **Backend listens on port 8080** (no `server.port` override configured), and
    **there is no health/actuator endpoint**. For a systemd or load-balancer
    health check, hit a real public endpoint instead, e.g. `GET /api/categories`
    (publicly accessible, returns the seeded category list).

14. **Branch state as of writing**: `main` has everything merged up through the
    demo-content seed and this deployment documentation. Containerizing the
    backend (`backend/Dockerfile`, the `backend` service in
    `docker-compose.yml`, the `${DB_HOST}` config change) is on
    `yasmine_backend_containerize`, PR pending. Deploy from `main` once that's
    merged too.

## Suggested architecture on the Ubuntu server

```
Internet
   │
   ▼
 nginx  (TLS termination, reverse proxy, serves Angular static files)
   │
   ├── /              → frontend/dist/frontend/browser/ (static files)
   ├── /api/*          → proxy_pass to http://localhost:8080
   └── /ws (Upgrade)   → proxy_pass to http://localhost:8080, with WS headers
   │
   ▼
 docker compose (single project, one shared network)
   │
   ├── backend  (Spring Boot, built from backend/Dockerfile, port 8080)
   ├── database (Oracle Free, port 1521)
   └── cache    (Redis, port 6379)
```

(The alternative non-Docker path — jar + systemd — is documented above but no
longer the recommended one now that the backend is containerized.)

## Roadmap (high-level phases)

**Phase 0 — Server prep**
- Install Docker + Docker Compose — this now covers Oracle, Redis, *and* the
  backend, no JDK/Maven install needed on the server at all.
- Install nginx.
- Node.js is only needed on the server if you intend to build the Angular app
  there; otherwise build it elsewhere and copy over `dist/frontend/browser/`.

**Phase 1 — Data + backend (one step, via Docker Compose)**
- Copy the whole repo (or at minimum `docker-compose.yml`, `.env.example`, and
  `backend/`) to the server.
- Copy `.env.example` → `.env`, fill in every value (`DB_SYS_PASSWORD`,
  `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_*`, `CORS_ALLOWED_ORIGINS`). Nothing
  should be left at a placeholder.
- Decide the `V9` seed-data question (critical fact #4) before first boot.
- `docker compose up -d --build`. This brings up Oracle, waits for it to
  report healthy, brings up Redis, then builds and starts the backend — all
  three, one command. First boot applies all 9 Flyway migrations
  automatically; confirm success with `docker compose logs -f backend` before
  moving on.

**Phase 2 — Frontend**
- `ng build` (production config is already the default build target).
- Deploy the contents of `dist/frontend/browser/` as static files — nothing else
  from `dist/frontend/` needs to be served.

**Phase 3 — nginx**
- One server block: static root at the Angular `browser/` output with the
  `try_files` SPA fallback, a `location /api/` proxy block, and a
  `location /ws` proxy block with `Upgrade`/`Connection` headers set.
- TLS via Let's Encrypt/certbot once a real domain points at the server — do this
  before exposing login to the public internet, since JWTs otherwise travel in
  the clear over plain HTTP.

**Phase 4 — Verify end to end**
- From a real browser hitting the public URL (not `localhost`): register an
  account, confirm CORS doesn't block anything, confirm likes/comments work,
  and specifically confirm realtime messaging connects (this is the one feature
  that silently fails if the WebSocket proxy headers were missed in Phase 3).
