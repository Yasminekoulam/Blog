import { CanActivateFn, Router } from '@angular/router';
import { inject } from '@angular/core';
import { AuthStore } from '../../features/auth/data/auth.store';
import { UserRole } from '../../features/auth/data/auth.model';

/** Requires a logged-in session AND one of the given roles, mirroring the backend's RBAC matrix. */
export function roleGuard(...allowedRoles: UserRole[]): CanActivateFn {
  return () => {
    const authStore = inject(AuthStore);
    const router = inject(Router);

    if (!authStore.isAuthenticated()) {
      return router.createUrlTree(['/login']);
    }
    const role = authStore.role();
    return role !== null && allowedRoles.includes(role) ? true : router.createUrlTree(['/']);
  };
}
