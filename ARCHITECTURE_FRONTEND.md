# Frontend Architecture — Narrative Blogging Platform

Status: **Foundational** — design system, core infra, app shell, and the auth flow are built and wired to the real API. Feature pages beyond that (article editor, reading view, messaging, reading-progress UI) follow the same established patterns and are the next increments.

## 1. Vision

The frontend mirrors the backend's own framing: a calm, editorial reading and writing experience — not a feed optimized for engagement metrics. Visually: a high-fashion boutique portfolio, not a "blogging app." Soft dusty pinks, creamy off-whites, a serif/sans editorial type pairing, and deliberate, unhurried motion.

## 2. Tech Stack

| Concern | Choice |
|---|---|
| Framework | Angular 21, **standalone components only** (no NgModules), signals-first |
| Styling | Tailwind CSS v4 (CSS-first `@theme` config, already wired via PostCSS) + a hand-written design-token layer |
| State | Hand-rolled **signal stores** (`@Injectable({providedIn:'root'})` services exposing `signal`/`computed`), no NgRx/`@ngrx/signals` dependency |
| HTTP | `HttpClient` via `provideHttpClient(withFetch(), withInterceptors([...]))`, **functional** interceptors |
| Routing | Angular Router, lazy `loadComponent` routes, functional guards (`CanActivateFn`), native **View Transitions API** for page transitions (`withViewTransitions()`) |
| Forms | Reactive Forms (typed) |
| Realtime | Native `WebSocket` + a hand-rolled minimal STOMP frame layer (no `@stomp/stompjs` dependency needed for our simple CONNECT/SUBSCRIBE/SEND-less usage — see §7) |
| Testing | Vitest (Angular 21 default), component tests alongside components |
| Icons | Bespoke inline SVG, no icon-font/library dependency |
| Fonts | Google Fonts CDN: Playfair Display (display/serif) + Inter (body/UI) |

**Why no NgRx / component library:** the domain has real complexity (auth, articles, collections, likes, comments, messaging, reading-progress) but each slice is simple CRUD-shaped. A hand-rolled signal store per feature is ~20 lines and keeps state fully transparent and debuggable — the same "don't reach for an abstraction the domain doesn't need yet" call the backend made (no MapStruct, no codegen). A component library (Material/PrimeNG) was rejected outright: the brief calls for a bespoke, distinctive aesthetic that a generic design system actively fights against.

**Why no `@angular/animations`:** Angular 20+ treats the View Transitions API and signal-based `animate.enter`/`animate.leave` as the modern path; the old animations package is a heavier runtime dependency for the same outcome. CSS keyframes (via Tailwind's `@theme` extensions) cover every micro-interaction in this design.

## 3. Directory Structure (feature-folder / "screaming architecture")

```
src/app/
  core/                            # app-wide singletons
    interceptors/
      auth.interceptor.ts          # attaches Bearer token, handles 401 → refresh
      error.interceptor.ts         # normalizes RFC 7807 ProblemDetail → AppError
    guards/
      auth.guard.ts                # CanActivateFn — requires a logged-in user
      role.guard.ts                # CanActivateFn(role) — requires AUTHOR/ADMIN
    config/
      api.config.ts                # API_BASE_URL injection token
  design/
    theme.css                      # design tokens: color/type/spacing/motion, Tailwind @theme
  shared/
    ui/                            # dumb, reusable presentational components
      button/
      card/
      input/
      avatar/
      spinner/
      badge/
      icon/                        # thin wrapper around inline SVG icon set
    pipes/
    directives/
  layout/
    shell/                         # app-shell.ts — header, nav, footer, <router-outlet>
    nav/
  features/
    auth/
      data/  (auth.store.ts, auth.api.ts, auth.model.ts)
      pages/ (login.page.ts, register.page.ts)
    articles/
      data/  (article.store.ts, article.api.ts, article.model.ts)
      pages/ (article-list.page.ts, article-detail.page.ts, article-editor.page.ts, my-articles.page.ts)
      components/ (article-card.ts, status-badge.ts)
    authors/
      pages/ (author-profile.page.ts)
    collections/
      data/  (collection.store.ts, collection.api.ts)
      components/ (collection-drawer.ts — the "Private Notes" style save-to-collection dropdown)
    engagement/
      data/  (like.api.ts, comment.store.ts, comment.api.ts)
      components/ (like-button.ts, comment-thread.ts)
    messaging/
      data/  (conversation.store.ts, websocket.service.ts)
      pages/ (inbox.page.ts, conversation.page.ts)
    reading-progress/
      data/  (reading-progress.service.ts — heartbeat sender)
    home/
      pages/ (home.page.ts)
  app.ts / app.config.ts / app.routes.ts
```

Each feature's `data/` folder is its API boundary: an `*.api.ts` (thin `HttpClient` wrapper matching one backend controller), an `*.model.ts` (TypeScript interfaces mirroring the backend DTOs), and where the feature has real client-side state, an `*.store.ts` signal store. Pages and components inject the store or api directly — no repository/service indirection beyond that, mirroring the backend's "don't add a layer the domain doesn't need" stance.

## 4. Design System

Defined in `src/design/theme.css` via Tailwind v4's CSS-first `@theme` block, imported once from `src/styles.css`.

**Color tokens** (all also exposed as CSS custom properties for use outside Tailwind utilities):

| Token | Hex | Use |
|---|---|---|
| `cream` | `#FAF6F2` | primary background |
| `cream-soft` | `#FFFDFB` | card/surface background |
| `rose` | `#E8C4C4` | primary accent (buttons, active states) |
| `rose-deep` | `#C98A94` | emphasis / hover on primary accent |
| `blush` | `#F3DCD4` | secondary surface, subtle hover backgrounds |
| `gold` | `#D4AF8C` | dividers, highlights, "premium" accents |
| `ink` | `#2E2430` | primary text — warm charcoal-plum, never pure black |
| `ink-soft` | `#6B5B66` | secondary text |

**Type scale:** `font-display` (Playfair Display, headings + editorial moments) and `font-body` (Inter, everything else). A restrained scale (`text-sm` through a custom `text-display-xl`) — few sizes, used consistently, per the "crisp typography" brief.

**Motion tokens:** a single custom easing curve `--ease-soft: cubic-bezier(0.22, 1, 0.36, 1)` and duration scale (`--duration-fast: 200ms`, `--duration-base: 300ms`, `--duration-slow: 450ms`) used everywhere instead of ad-hoc per-component values, so all motion in the app feels like one system.

## 5. State Management Pattern

Every store follows the same shape:

```ts
@Injectable({ providedIn: 'root' })
export class ArticleStore {
  private readonly api = inject(ArticleApi);

  readonly articles = signal<ArticleSummary[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  readonly publishedCount = computed(() => this.articles().length);

  loadPublished(page = 0) { /* calls api, updates signals */ }
}
```

Components read state via the store's public signals directly in templates (`store.articles()`), never subscribe to raw Observables in components — the store is the only place `.subscribe()` appears, keeping components trivially testable.

## 6. HTTP / API Integration

- `API_BASE_URL` is an `InjectionToken<string>` set per-environment (`environment.apiUrl`), defaulting to `http://localhost:8080/api` in development.
- `authInterceptor` reads the access token from `AuthStore`, attaches `Authorization: Bearer <token>` to every request under `API_BASE_URL`, and on a `401` transparently calls `POST /auth/refresh` once and retries — mirroring the backend's rotating-refresh-token design.
- `errorInterceptor` catches non-2xx responses, parses the RFC 7807 `ProblemDetail` body (`{title, detail, status}`) the backend guarantees for every error, and re-throws a normalized `AppError` that components can render directly without knowing about HTTP.
- Pagination: the backend's `PagedModel` envelope (`{content: T[], page: {size, number, totalElements, totalPages}}`) gets a matching `Page<T>` TypeScript interface reused across every list page.

## 7. Realtime Messaging

The backend's STOMP protocol usage is intentionally minimal on the wire (CONNECT with a `Authorization` header, one `SUBSCRIBE /user/queue/messages`, receive `MESSAGE` frames — no client-initiated `SEND` frames, since sending goes over REST per the backend design). Rather than pull in `@stomp/stompjs` for that narrow a slice, `websocket.service.ts` speaks the STOMP text frame format directly over a native `WebSocket`: a `~30`-line encoder/decoder for exactly the CONNECT/CONNECTED/SUBSCRIBE/MESSAGE frames this app uses. Kept as its own isolated, tested unit so it can be swapped for a real STOMP client later with zero call-site changes if the protocol usage ever grows beyond this.

## 8. Animation System

| Interaction | Mechanism |
|---|---|
| Route/page transitions | `withViewTransitions()` on the router — soft cross-fade, no JS |
| Comment/notification list enter-leave | Angular signal `animate.enter`/`animate.leave` template bindings |
| Like button | CSS keyframe `heart-bounce` (scale 1 → 1.3 → 1) on click, plus a filled/outline SVG swap |
| Card hover (article cards, author cards) | `transition` on `transform` (soft lift, `-translate-y-1`) + `box-shadow`, `--duration-base` / `--ease-soft` |
| "Private Notes" collection drawer | height/opacity CSS transition (`grid-template-rows: 0fr → 1fr` trick) for a smooth accordion-style reveal, no layout jump |
| Nav link active state | an underline that draws in via `transform: scaleX()` transition, not a hard color swap |

All timings pull from the motion tokens in §4 — nothing is animated with a one-off duration.

## 9. Auth & RBAC on the Client

`AuthStore` holds the decoded JWT claims (`username`, `role`) and the access/refresh tokens (kept in memory + `localStorage` for persistence across reloads — acceptable here since the backend already treats a stolen refresh token as inert-after-first-use via rotation).

- `auth.guard.ts` — redirects to `/login` if no valid session.
- `role.guard.ts(role)` — redirects (or shows a friendly "not available to you yet" state) if the user's role doesn't match; mirrors the backend's RBAC matrix exactly (READER/AUTHOR/ADMIN) so the UI never shows an action the API would reject.

## 10. What's Built vs. Next

**Built this pass:** design tokens + global styles, environment config, HTTP interceptors, the app shell (header/nav/footer) with the editorial visual language fully expressed, the shared UI kit (Button, Card, Input, Spinner, Avatar), and the full Auth feature (store, api, login/register pages) wired to the real backend.

**Next increments** (same patterns, not yet built): article list/detail/editor pages, the author profile page, the collections "Private Notes" drawer, likes/comments, the messaging inbox + realtime wiring, and the reading-progress heartbeat sender.
