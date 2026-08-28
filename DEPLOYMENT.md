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

   **Ready-made templates for all of this** (committed, no real secrets inside):
   - `.env.example` (root) → copy to `.env`, fill in, used automatically by
     `docker-compose.yml` for Oracle/Redis.
   - `backend/.env.production.example` → copy to `backend/.env.production`,
     fill in every value, use as a systemd `EnvironmentFile=`.
   - `backend/narrative-blog.service.example` → template systemd unit that
     wires the jar to that env file; copy to
     `/etc/systemd/system/narrative-blog.service` and adjust paths.

   All three `*.example` files are safe to commit. The real, filled-in
   `.env` / `backend/.env.production` are already gitignored — never commit
   those.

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

11. **No Dockerfile exists for the app itself** — only `docker-compose.yml` for
    Oracle + Redis. The Spring Boot backend and Angular frontend have no
    containerization yet. Either containerize them as part of this deployment, or
    run the backend as a systemd-managed jar and the frontend as plain static
    files — both are fine, neither currently exists.

12. **No CI/CD pipeline exists.** Deployment today is entirely manual, end to end.

13. **Backend listens on port 8080** (no `server.port` override configured), and
    **there is no health/actuator endpoint**. For a systemd or load-balancer
    health check, hit a real public endpoint instead, e.g. `GET /api/categories`
    (publicly accessible, returns the seeded category list).

14. **Branch state as of writing**: the working history is split across
    `yasmine` (backend, merged), `yasmine_frontend` (frontend, mostly merged, one
    PR pending), and `yasmine_backend_seed` (the `V9` demo-content migration,
    PR pending). Make sure whatever you deploy is built from a branch/commit that
    actually includes `V9__seed_demo_content.sql` if you want the demo content —
    or excludes it per point 4 if you don't.

## Suggested architecture on the Ubuntu server

```
Internet
   │
   ▼
 nginx  (TLS termination, reverse proxy, serves Angular static files)
   │
   ├── /              → frontend/dist/frontend/browser/ (static files)
   ├── /api/*          → proxy_pass to Spring Boot :8080
   └── /ws (Upgrade)   → proxy_pass to Spring Boot :8080, with WS headers
   │
   ▼
 Spring Boot backend (systemd service, port 8080)
   │
   ├── Oracle Free (docker-compose "database" service, port 1521)
   └── Redis        (docker-compose "cache" service, port 6379)
```

## Roadmap (high-level phases)

**Phase 0 — Server prep**
- Install Docker + Docker Compose (for Oracle Free + Redis — reuse the existing
  `docker-compose.yml`, don't install Oracle natively).
- Install a JDK 17 to run the Spring Boot jar (or plan to containerize the backend
  too, in which case a multi-stage Docker build works fine).
- Install nginx.
- Node.js is only needed on the server if you intend to build the Angular app
  there; otherwise build it elsewhere and copy over `dist/frontend/browser/`.

**Phase 1 — Data layer**
- Copy `docker-compose.yml` and `.env.example` to the server. Copy
  `.env.example` → `.env`, fill in real generated values for
  `DB_SYS_PASSWORD` / `DB_PASSWORD` (docker-compose reads `.env` automatically).
  `docker compose up -d`.
- Decide the `V9` seed-data question (critical fact #4) before first backend boot.

**Phase 2 — Backend**
- `mvn clean package -DskipTests` to produce the runnable jar
  (`backend/target/blog-0.0.1-SNAPSHOT.jar`).
- Copy `backend/.env.production.example` → `backend/.env.production`, fill in
  every value (the `DB_PASSWORD` must match Phase 1's `.env`). None should be
  left at its placeholder.
- Use `backend/narrative-blog.service.example` as a starting point for a
  systemd unit — copy it to `/etc/systemd/system/narrative-blog.service`,
  adjust the paths/user, point `EnvironmentFile=` at the filled-in
  `.env.production`, then `systemctl daemon-reload && systemctl enable --now
  narrative-blog`.
- First boot applies all 9 Flyway migrations automatically; confirm success
  with `journalctl -u narrative-blog -f` before moving on.

**Phase 3 — Frontend**
- `ng build` (production config is already the default build target).
- Deploy the contents of `dist/frontend/browser/` as static files — nothing else
  from `dist/frontend/` needs to be served.

**Phase 4 — nginx**
- One server block: static root at the Angular `browser/` output with the
  `try_files` SPA fallback, a `location /api/` proxy block, and a
  `location /ws` proxy block with `Upgrade`/`Connection` headers set.
- TLS via Let's Encrypt/certbot once a real domain points at the server — do this
  before exposing login to the public internet, since JWTs otherwise travel in
  the clear over plain HTTP.

**Phase 5 — Verify end to end**
- From a real browser hitting the public URL (not `localhost`): register an
  account, confirm CORS doesn't block anything, confirm likes/comments work,
  and specifically confirm realtime messaging connects (this is the one feature
  that silently fails if the WebSocket proxy headers were missed in Phase 4).
