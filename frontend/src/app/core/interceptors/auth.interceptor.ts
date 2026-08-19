import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthStore } from '../../features/auth/data/auth.store';
import { API_BASE_URL } from '../config/api.config';

const PUBLIC_AUTH_PATHS = /\/auth\/(register|login|refresh)$/;

/**
 * Attaches the Bearer access token to every API request, and on a 401,
 * transparently rotates the refresh token once and retries — mirroring the
 * backend's own rotate-on-refresh design. Positioned innermost (last) in
 * the interceptor chain so it sees the raw HttpErrorResponse before
 * errorInterceptor normalizes it.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authStore = inject(AuthStore);
  const baseUrl = inject(API_BASE_URL);

  const isApiRequest = req.url.startsWith(baseUrl);
  const isPublicAuthEndpoint = PUBLIC_AUTH_PATHS.test(req.url);
  const shouldAttachToken = isApiRequest && !isPublicAuthEndpoint;

  const authedReq = shouldAttachToken ? withAuthHeader(req, authStore.accessToken()) : req;

  return next(authedReq).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status !== 401 || !shouldAttachToken) {
        return throwError(() => error);
      }
      return authStore.refreshAccessToken().pipe(
        switchMap(() => next(withAuthHeader(req, authStore.accessToken()))),
        catchError((refreshError) => {
          authStore.logout();
          return throwError(() => refreshError);
        }),
      );
    }),
  );
};

function withAuthHeader(req: Parameters<HttpInterceptorFn>[0], token: string | null) {
  return token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
}
