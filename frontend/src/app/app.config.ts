import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { provideRouter, withViewTransitions } from '@angular/router';

import { routes } from './app.routes';
import { errorInterceptor } from './core/interceptors/error.interceptor';
import { authInterceptor } from './core/interceptors/auth.interceptor';
import { AuthStore } from './features/auth/data/auth.store';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withViewTransitions()),
    // errorInterceptor first (outermost) so it normalizes whatever authInterceptor
    // (innermost) doesn't already resolve via a silent token refresh.
    provideHttpClient(withFetch(), withInterceptors([errorInterceptor, authInterceptor])),
    // The role shown in the UI comes from the access token, which can outlive a
    // role change made by someone else (an admin approving an author request).
    // Re-check it on startup and whenever the tab regains focus.
    provideAppInitializer(() => {
      const authStore = inject(AuthStore);
      authStore.syncRole();
      window.addEventListener('focus', () => authStore.syncRole());
    }),
  ],
};
