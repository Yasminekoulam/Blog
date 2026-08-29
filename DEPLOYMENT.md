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
   Database Free / 23ai community image). That same file now also builds and
   runs Redis, the backend, and the frontend (see fact #10) — reuse it as-is
   on the server; installing Oracle natively on Ubuntu is a much harder path
   and there is no need for it here.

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
   and `wsUrl: '/ws'` — relative paths, not full URLs, baked into the JS bundle
   at *build* time (not runtime-configurable via env vars). This means
   whatever sits in front on the public hostname **must** route `/` to the
   frontend and `/api/**` + `/ws` to the backend under that same hostname. If
   backend and frontend end up on different domains/ports without this, the
   frontend's API calls silently go to the wrong place and the app looks
   broken with no obvious error pointing at the real cause. (This is also the
   direct answer to "can I split frontend/backend across different hosts,
   e.g. Vercel + my own server" — you *can*, but it means rebuilding the
   frontend with full absolute URLs instead of relative ones, plus loosening
   CORS for that origin. Keeping both on one host, as set up here, avoids all
   of that.)

7. **The WebSocket proxy needs explicit `Upgrade`/`Connection` header handling.**
   This is the single most commonly forgotten reverse-proxy step for this kind
   of app — REST endpoints will work perfectly while the realtime messaging
   feature quietly fails to connect, because a default proxy block does not
   upgrade the connection to the WebSocket protocol. Whatever public-facing
   proxy you put in front of the `backend` container's `/ws` needs this
   explicitly.

8. **Both frontend and backend are containerized now** — see fact #11 below
   for the full picture. Nothing outside Docker needs to know about
   `frontend/dist/frontend/browser/` or an SPA `try_files` fallback anymore;
   `frontend/nginx.conf` (baked into the frontend image) already handles both.

9. **`spring-boot-devtools` is a dependency of the backend.** In local dev, it
   auto-restarts the app (and re-runs Flyway) whenever a file under
   `src/main/resources` changes — this is how new seed migrations got applied
   automatically during development. Spring Boot's repackage step normally
   excludes devtools from the runnable production jar automatically (the
   backend Dockerfile's build stage runs the same `mvn package`, so this
   applies inside the container too), but worth double-checking the built jar
   doesn't include it.

10. **The whole stack is containerized**: `database`, `cache`, `backend`, and
    `frontend` are all services in one `docker-compose.yml`, on one shared
    network. Both `Dockerfile`s are multi-stage (build tools in stage one,
    a minimal runtime image in stage two — `eclipse-temurin:17-jre-alpine`
    for the backend, `nginx:alpine` for the frontend), both run as non-root,
    both have a `HEALTHCHECK`. `depends_on: condition: service_healthy` makes
    the backend wait for Oracle's own healthcheck rather than crash-looping
    while Oracle is still initializing on a fresh volume (which can take a
    couple of minutes). All of this was built and boot-tested end to end
    while writing this doc — both images build, the backend connects to
    Oracle and Redis over the Docker network and serves real data with a
    working login, and the frontend correctly serves the SPA (including the
    `try_files` fallback for deep links like `/articles/5`) with far-future
    cache headers on hashed static assets.

    What's still missing: a public-facing reverse proxy / TLS terminator in
    front of the `frontend` and `backend` containers (see fact #6/#7) — that
    part is still up to you (nginx on the host, Caddy, Traefik, Cloudflare
    Tunnel, whatever you prefer), since it depends on how you're exposing the
    server to the internet in the first place.

11. **No CI/CD pipeline exists.** Deployment today is entirely manual, end to end.

12. **Backend listens on port 8080, frontend container listens on port 80**
    (mapped to host `4200` in `docker-compose.yml`) — neither has an
    actuator/health-endpoint-style URL beyond what's already used for the
    Docker healthchecks (`/api/categories` for the backend, `/` for the
    frontend).

13. **Branch state as of writing**: `main` has everything merged up through the
    demo-content seed and this deployment documentation. Containerizing the
    whole stack (both Dockerfiles, the `backend`/`frontend` services in
    `docker-compose.yml`, the `${DB_HOST}` config change) is on
    `yasmine_backend_containerize`, PR pending. Deploy from `main` once that's
    merged too.

## Suggested architecture on the Ubuntu server

```
Internet
   │
   ▼
 A public-facing entry point handling TLS — nginx, Caddy, Traefik, or a
 Cloudflare Tunnel. Not part of docker-compose.yml; see "Getting reached
 from the internet" below for why, and which option fits your situation.
   │
   ├── /              → http://localhost:4200  (frontend container)
   ├── /api/*          → http://localhost:8080  (backend container)
   └── /ws (Upgrade)   → http://localhost:8080  (backend container, WS headers)
   │
   ▼
 docker compose (single project, one shared network) — everything below
 comes up with one `docker compose up -d --build`
   │
   ├── frontend (nginx + Angular static build, from frontend/Dockerfile, port 4200→80)
   ├── backend  (Spring Boot, from backend/Dockerfile, port 8080)
   ├── database (Oracle Free, port 1521)
   └── cache    (Redis, port 6379)
```

(The alternative non-Docker backend path — jar + systemd — is documented
above but no longer the recommended one now that everything is containerized.)

**`docker compose up` alone does not give you a fully working app at
`localhost:4200`.** The frontend container only serves static files; it has
no idea the backend exists (fact #6 — that's what the reverse proxy layer is
for). Browsing straight to `:4200` will load the page but `/api/*` calls will
404 against the frontend's own nginx, not reach the backend on `:8080`. This
is by design, not a bug — the proxy layer that unifies both under one origin
is Phase 2 below, deliberately kept outside `docker-compose.yml` since it
depends on how *you* choose to expose the server.

## Getting reached from the internet ("any device, any network")

This is a separate problem from containerizing the app, and it's the part
most likely to trip up a first home-server deployment. A laptop on a home
network has no public address by default — something has to bridge that gap.
Two real options:

- **Port forwarding on your router**, pointing 80/443 at the server's LAN IP,
  plus Dynamic DNS if your ISP doesn't give a fixed IP (most don't). This
  only works if your ISP actually routes a public IP to your router at all —
  many home/mobile/fiber ISPs use CGNAT (carrier-grade NAT), where this is
  not possible no matter how the router is configured. Check by comparing
  "what's my IP" from a browser on the server against the router's own
  WAN-IP page; if they don't match, you're behind CGNAT.
- **A tunnel** (Cloudflare Tunnel is the common free option): the server
  makes an outbound connection out to the tunnel provider, which then routes
  public traffic back through it. Works from behind CGNAT or any restrictive
  router, no port forwarding needed, and gets you free TLS as a side effect.
  For a home laptop acting as a server, this is usually the more reliable
  choice.

Either way, the tunnel/reverse-proxy layer is what terminates TLS and routes
`/`, `/api`, `/ws` to the two containers above — it sits in front of, not
inside, `docker-compose.yml`.

## Roadmap (high-level phases)

**Phase 0 — Server prep**
- Install Docker + Docker Compose. That's it for the app itself — no JDK,
  Maven, or Node.js needed on the server; both Dockerfiles build everything
  they need inside the image.
- Decide which internet-exposure option from above fits your connection, and
  install whatever it requires (nginx/Caddy for port-forwarding, or the
  `cloudflared` daemon for a tunnel).

**Phase 1 — Whole app, via Docker Compose**
- Copy the repo to the server.
- Copy `.env.example` → `.env`, fill in every value (`DB_SYS_PASSWORD`,
  `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_*`, `CORS_ALLOWED_ORIGINS` — the last one
  should be the public URL you land on at the end of Phase 2). Nothing should
  be left at a placeholder.
- Decide the `V9` seed-data question (critical fact #4) before first boot.
- `docker compose up -d --build`. Oracle comes up, reports healthy, then Redis,
  then the backend and frontend build and start — the whole app, one command.
  First boot applies all 9 Flyway migrations automatically; confirm success
  with `docker compose logs -f backend` before moving on.
- Sanity check from the server itself: `curl http://localhost:4200` and
  `curl http://localhost:8080/api/categories` should both respond before
  moving to Phase 2.

**Phase 2 — Expose it to the internet**
- Set up whichever option you picked in Phase 0 (port forwarding + DDNS, or a
  tunnel), routing `/` → `:4200`, `/api/*` and `/ws` → `:8080` (with
  `Upgrade`/`Connection` headers on the `/ws` route — fact #7). TLS here,
  before exposing login to the public internet, since JWTs otherwise travel
  in the clear over plain HTTP.

**Phase 3 — Verify end to end**
- From a real device on a *different* network (e.g. your phone on mobile
  data, not the same Wi-Fi as the server) hitting the public URL: register an
  account, confirm CORS doesn't block anything, confirm likes/comments work,
  and specifically confirm realtime messaging connects (this is the one
  feature that silently fails if the WebSocket headers were missed in
  Phase 2).
