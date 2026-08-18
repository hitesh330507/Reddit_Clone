import { inject } from '@angular/core';
import { Router, CanActivateFn } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Angular Concept: Functional Route Guards (CanActivateFn)
 *
 * In Angular 15+, functional route guards replace traditional class-based guards.
 * Uses `inject()` for dependency injection inside function scope.
 * If user is not authenticated, redirects to /login preserving target URL.
 */
export const authGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isAuthenticated()) {
    return true;
  }

  // Redirect to login with returnUrl
  return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};
