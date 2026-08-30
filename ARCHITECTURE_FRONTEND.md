# Frontend

An Angular single-page app for "Narrative" — a calm, editorial, boutique blogging experience.

**Not containerized.** Unlike the backend, this frontend has no Dockerfile and isn't part of `docker-compose.yml`. It's a pure static build (no server-side rendering, no Node runtime needed to serve it) deployed directly to **Vercel**, separately from the backend.

## Tech stack

| Concern | Choice |
|---|---|
| Framework | Angular 21, standalone components only (no NgModules) |
| State | Angular Signals — hand-rolled signal stores (`AuthStore`, `CollectionsStore`, `NotesDrawerStore`), no NgRx |
| Styling | Tailwind CSS v4 (CSS-first `@theme`, see `src/design/theme.css`), boutique editorial palette (dusty rose, cream, gold accents), Playfair Display + Inter |
| Routing | Angular Router, lazy-loaded routes, functional guards (`authGuard`, `roleGuard`) |
| HTTP | `HttpClient` with functional interceptors — `authInterceptor` (attaches JWT, refreshes on 401), `errorInterceptor` (normalizes RFC 7807 errors into `AppError`) |
| Realtime | `@stomp/stompjs`, connects to the backend's `/ws` with the JWT set as a native STOMP header |
| Tests | Vitest |
| Animations | View Transitions API + a few CSS keyframes (heart-bounce like button, soft fade-ins) — no `@angular/animations` package |

## Structure

```
src/app/
  core/        — API config, guards, interceptors, shared models
  features/    — one folder per domain area (auth, articles, authors, series,
                 collections, messaging, author-requests, home), each with
                 data/ (models + API services) and pages/ or ui/
  layout/      — nav, footer, app shell
  shared/ui/   — the design-system component kit (Button, Card, Input, Avatar,
                 Badge, Spinner, Drawer)
```

Every page component matches a backend feature 1:1 — e.g. `features/articles` covers the article list/detail/editor pages backed by `ArticleApi`.

## Talking to the backend

`src/environments/environment.ts` (dev) and `environment.production.ts` (prod) define `apiUrl`/`wsUrl`. Because the frontend (Vercel) and backend (your own server) are on **different origins**, `environment.production.ts` uses full absolute URLs (`https://.../api`, `wss://.../ws`) — not relative paths. **You must fill in your real backend domain there before deploying**, and the backend's `CORS_ALLOWED_ORIGINS` must in turn include your Vercel URL, or every request gets blocked by the browser.

## Running it locally

```bash
npm install
npm start        # ng serve, defaults to http://localhost:4200
```

Points at `environment.ts` — by default `http://localhost:8080/api` / `ws://localhost:8080/ws`, i.e. the backend from `docker compose up` in the `backend/` setup.

## Deploying to Vercel

1. Fill in the real backend URL in `frontend/src/environments/environment.production.ts`.
2. Connect the GitHub repo to a new Vercel project, with **`frontend/`** as the project root.
3. Framework preset: Angular. Build command: `ng build`. Output directory: `dist/frontend/browser` (note the `browser` subfolder — Vercel's Angular preset usually detects this automatically, but worth checking if the deploy serves a blank page).
4. Vercel handles TLS, CDN, and rebuilding on every push automatically — nothing else to configure on the frontend side.
