import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';
import { AppError } from '../models/app-error.model';

/**
 * Normalizes every failed request into an AppError, parsed from the
 * backend's RFC 7807 ProblemDetail body. Runs outermost in the chain so it
 * sees whatever authInterceptor didn't already resolve via token refresh.
 */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      const body = error.error as { title?: string; detail?: string; fieldErrors?: Record<string, string> } | null;
      const appError: AppError = {
        status: error.status,
        title: body?.title ?? 'Something went wrong',
        detail: body?.detail ?? 'Please try again in a moment.',
        fieldErrors: body?.fieldErrors,
      };
      return throwError(() => appError);
    }),
  );
};
