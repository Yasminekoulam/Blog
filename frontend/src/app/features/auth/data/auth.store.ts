import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, finalize, of, switchMap, tap, throwError } from 'rxjs';
import { AppError } from '../../../core/models/app-error.model';
import { AuthApi } from './auth.api';
import { AuthResponse, LoginRequest, RegisterRequest } from './auth.model';
import { decodeJwtClaims } from './jwt.util';

const ACCESS_TOKEN_KEY = 'narrative.accessToken';
const REFRESH_TOKEN_KEY = 'narrative.refreshToken';

/**
 * Single source of truth for the current session. Holds the raw tokens,
 * derives identity (username/role) from the access token's own claims, and
 * is the only place in the app that mutates auth state.
 */
@Injectable({ providedIn: 'root' })
export class AuthStore {
  private readonly api = inject(AuthApi);

  readonly accessToken = signal<string | null>(localStorage.getItem(ACCESS_TOKEN_KEY));
  readonly refreshToken = signal<string | null>(localStorage.getItem(REFRESH_TOKEN_KEY));
  readonly loading = signal(false);
  readonly error = signal<AppError | null>(null);

  private syncingRole = false;

  private readonly claims = computed(() => {
    const token = this.accessToken();
    return token ? decodeJwtClaims(token) : null;
  });

  readonly isAuthenticated = computed(() => !!this.accessToken());
  readonly username = computed(() => this.claims()?.sub ?? null);
  readonly role = computed(() => this.claims()?.role ?? null);

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.submit(this.api.register(request));
  }

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.submit(this.api.login(request));
  }

  private submit(request: Observable<AuthResponse>): Observable<AuthResponse> {
    this.loading.set(true);
    this.error.set(null);
    return request.pipe(
      tap((response) => this.applyTokens(response)),
      catchError((err: AppError) => {
        this.error.set(err);
        return throwError(() => err);
      }),
      finalize(() => this.loading.set(false)),
    );
  }

  logout(): void {
    const refreshToken = this.refreshToken();
    this.clearTokens();
    if (refreshToken) {
      this.api.logout({ refreshToken }).subscribe({ error: () => undefined });
    }
  }

  /**
   * Re-reads the current role from the server and, if it no longer matches the
   * access token's claim (e.g. an admin just approved this user's author
   * request), rotates the tokens so the claims, the nav and the route guards
   * catch up without forcing the user to sign out and back in.
   */
  syncRole(): void {
    if (!this.isAuthenticated() || this.syncingRole) return;
    this.syncingRole = true;
    this.api
      .me()
      .pipe(
        switchMap((me) => (me.role !== this.role() ? this.refreshAccessToken() : of(null))),
        finalize(() => (this.syncingRole = false)),
      )
      .subscribe({ error: () => undefined });
  }

  /** Rotates the tokens: used by the auth interceptor on a 401, and by syncRole(). */
  refreshAccessToken(): Observable<AuthResponse> {
    const refreshToken = this.refreshToken();
    if (!refreshToken) {
      return throwError(() => new Error('No refresh token available'));
    }
    return this.api.refresh({ refreshToken }).pipe(tap((response) => this.applyTokens(response)));
  }

  private applyTokens(response: AuthResponse): void {
    this.accessToken.set(response.accessToken);
    this.refreshToken.set(response.refreshToken);
    localStorage.setItem(ACCESS_TOKEN_KEY, response.accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEY, response.refreshToken);
  }

  private clearTokens(): void {
    this.accessToken.set(null);
    this.refreshToken.set(null);
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
  }
}
