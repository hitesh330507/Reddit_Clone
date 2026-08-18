import { Injectable } from '@angular/core';
import {
  HttpRequest,
  HttpHandler,
  HttpEvent,
  HttpInterceptor,
  HttpErrorResponse
} from '@angular/common/http';
import { Observable, throwError, BehaviorSubject } from 'rxjs';
import { catchError, filter, switchMap, take } from 'rxjs/operators';
import { AuthService } from '../services/auth.service';

/**
 * AuthInterceptor
 * Ensures withCredentials: true is set on all API calls so HttpOnly cookies are passed automatically.
 * Silently handles token refresh transparently on 401 Unauthorized without exposing any token strings in JavaScript.
 */
@Injectable()
export class AuthInterceptor implements HttpInterceptor {
  private isRefreshing = false;
  private refreshTokenSubject: BehaviorSubject<boolean | null> = new BehaviorSubject<boolean | null>(null);

  constructor(private authService: AuthService) {}

  intercept(request: HttpRequest<unknown>, next: HttpHandler): Observable<HttpEvent<unknown>> {
    // Attach withCredentials: true so HttpOnly cookies are automatically sent with API requests
    const authReq = request.clone({
      withCredentials: true
    });

    return next.handle(authReq).pipe(
      catchError((error: HttpErrorResponse) => {
        // Only intercept 401 Unauthorized for application API endpoints (not auth endpoints)
        if (error.status === 401 && !request.url.includes('/api/v1/auth/')) {
          return this.handle401Error(request, next);
        }
        return throwError(() => error);
      })
    );
  }

  private handle401Error(request: HttpRequest<unknown>, next: HttpHandler): Observable<HttpEvent<unknown>> {
    if (!this.isRefreshing) {
      this.isRefreshing = true;
      this.refreshTokenSubject.next(null);

      return this.authService.refresh().pipe(
        switchMap(() => {
          this.isRefreshing = false;
          this.refreshTokenSubject.next(true);

          const retryReq = request.clone({ withCredentials: true });
          return next.handle(retryReq);
        }),
        catchError(err => {
          this.isRefreshing = false;
          this.refreshTokenSubject.next(false);
          this.authService.clearSession();
          return throwError(() => err);
        })
      );
    }

    // If already refreshing, wait until refreshTokenSubject emits
    return this.refreshTokenSubject.pipe(
      filter(status => status !== null),
      take(1),
      switchMap(success => {
        if (!success) {
          return throwError(() => new Error('Session expired'));
        }
        const retryReq = request.clone({ withCredentials: true });
        return next.handle(retryReq);
      })
    );
  }
}
