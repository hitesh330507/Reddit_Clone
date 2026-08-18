import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { BehaviorSubject, Observable, of, throwError } from 'rxjs';
import { catchError, finalize, map, shareReplay, tap } from 'rxjs/operators';
import { LoginRequest, RegisterRequest, User, UserResponse } from '../models/user.model';
import { ApiResponse } from '../models/api-response.model';

/**
 * AuthService
 * 100% Secure session & token management using HttpOnly Cookies.
 * No access tokens or refresh tokens are ever exposed or stored in JavaScript.
 */
@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private readonly USER_KEY = 'reddit_user';

  // Deduplication observable for concurrent in-flight silent refresh requests
  private refreshInProgress$: Observable<User> | null = null;

  // Reactive user profile state
  private currentUserSubject = new BehaviorSubject<User | null>(this.getStoredUser());
  public currentUser$ = this.currentUserSubject.asObservable();

  constructor(private http: HttpClient, private router: Router) {}

  /**
   * Returns current user snapshot or null
   */
  public get currentUserValue(): User | null {
    return this.currentUserSubject.value;
  }

  /**
   * Returns true if user is logged in
   */
  public isAuthenticated(): boolean {
    return this.currentUserSubject.value !== null;
  }

  /**
   * Register a new user and initialize session via HttpOnly cookies
   */
  register(request: RegisterRequest): Observable<User> {
    return this.http.post<ApiResponse<UserResponse> | UserResponse>('/api/v1/auth/register', request, { withCredentials: true }).pipe(
      map((res: any) => res?.data || res),
      map(userResp => {
        const user: User = {
          id: userResp.id ?? 0,
          username: userResp.username,
          email: userResp.email,
          roles: userResp.roles ?? ['ROLE_USER'],
          createdAt: userResp.createdAt || new Date().toISOString()
        };
        this.setUser(user);
        return user;
      })
    );
  }

  /**
   * Login user and initialize session via HttpOnly cookies
   */
  login(request: LoginRequest): Observable<User> {
    return this.http.post<ApiResponse<UserResponse> | UserResponse>('/api/v1/auth/login', request, { withCredentials: true }).pipe(
      map((res: any) => res?.data || res),
      map(userResp => {
        const user: User = {
          id: userResp.id ?? 0,
          username: userResp.username,
          email: userResp.email,
          roles: userResp.roles ?? ['ROLE_USER'],
          createdAt: userResp.createdAt || new Date().toISOString()
        };
        this.setUser(user);
        return user;
      })
    );
  }

  /**
   * Fetch current user profile (/api/v1/auth/me)
   */
  fetchCurrentUser(): Observable<User> {
    return this.http.get<ApiResponse<UserResponse> | UserResponse>('/api/v1/auth/me', { withCredentials: true }).pipe(
      map((res: any) => res?.data || res),
      map(userResp => {
        const user: User = {
          id: userResp.id,
          username: userResp.username,
          email: userResp.email,
          roles: userResp.roles,
          createdAt: userResp.createdAt
        };
        this.setUser(user);
        return user;
      })
    );
  }

  /**
   * Refresh JWT access token silently using the secure HttpOnly refresh cookie.
   * Deduplicates multiple concurrent requests so only one HTTP call is dispatched.
   */
  refresh(): Observable<User> {
    if (this.refreshInProgress$) {
      return this.refreshInProgress$;
    }

    this.refreshInProgress$ = this.http.post<ApiResponse<UserResponse> | UserResponse>('/api/v1/auth/refresh', {}, { withCredentials: true }).pipe(
      map((res: any) => res?.data || res),
      map(userResp => {
        const user: User = {
          id: userResp.id,
          username: userResp.username,
          email: userResp.email,
          roles: userResp.roles,
          createdAt: userResp.createdAt
        };
        this.setUser(user);
        return user;
      }),
      finalize(() => {
        this.refreshInProgress$ = null;
      }),
      shareReplay(1),
      catchError(err => {
        this.clearSession();
        return throwError(() => err);
      })
    );

    return this.refreshInProgress$;
  }

  /**
   * Logout user, clear HttpOnly cookies on backend, and clear local UI state
   */
  logout(): void {
    this.http.post('/api/v1/auth/logout', {}, { withCredentials: true }).subscribe({
      next: () => {},
      error: () => {}
    });

    this.clearSession();
    this.router.navigate(['/login']);
  }

  public setUser(user: User): void {
    localStorage.setItem(this.USER_KEY, JSON.stringify(user));
    this.currentUserSubject.next(user);
  }

  private getStoredUser(): User | null {
    try {
      const userJson = localStorage.getItem(this.USER_KEY);
      return userJson ? JSON.parse(userJson) : null;
    } catch {
      return null;
    }
  }

  public clearSession(): void {
    localStorage.removeItem(this.USER_KEY);
    this.currentUserSubject.next(null);
  }
}
