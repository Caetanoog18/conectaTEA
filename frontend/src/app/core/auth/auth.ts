import {inject, Injectable, signal} from '@angular/core';
import {HttpClient} from '@angular/common/http';
import {Observable, tap} from 'rxjs';

import {
  JwtPayload,
  LoginRequest,
  TokenResponse
} from './auth.models';

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private readonly http = inject(HttpClient);

  private readonly tokenKey = 'conectatea.access-token';

  private readonly schoolKey = 'conectatea.school-name';
  readonly schoolName = signal(this.getInstitutionId() ? sessionStorage.getItem(this.schoolKey) : null);

  login(request: LoginRequest): Observable<TokenResponse> {
    return this.http
      .post<TokenResponse>('/api/auth/login', request)
      .pipe(
        tap((response) => {
          this.clearSchool();
          sessionStorage.setItem(
            this.tokenKey,
            response.accessToken
          );
        })
      );
  }

  getInstitutionId(): string | null {
    return this.getPayload()?.institution_id ?? null;
  }

  selectInstitution(id: string, name: string): Observable<TokenResponse> {
    const previous = this.getAccessToken();

    return this.http.post<TokenResponse>('/api/me/institutions/' + id + '/select', {}).pipe(
      tap(response => {
        const payload = this.decodePayload(response.accessToken);
        if (!previous || previous !== this.getAccessToken() || payload.institution_id !== id ||
          payload.sub !== this.getCurrentUserEmail() || this.isExpired(response.accessToken)) {
          throw new Error('Invalid school session');
        }

        sessionStorage.setItem(this.tokenKey, response.accessToken);
        sessionStorage.setItem(this.schoolKey, name);
        this.schoolName.set(name);
      })
    );
  }

  logout(): void {
    sessionStorage.removeItem(this.tokenKey);
    this.clearSchool();
  }

  private clearSchool(): void {
    sessionStorage.removeItem(this.schoolKey);
    this.schoolName.set(null);
  }

  getAccessToken(): string | null {
    const token = sessionStorage.getItem(this.tokenKey);

    if (!token) {
      return null;
    }

    if (this.isExpired(token)) {
      this.logout();
      return null;
    }

    return token;
  }

  isAuthenticated(): boolean {
    return this.getAccessToken() !== null;
  }

  getCurrentUserEmail(): string | null {
    return this.getPayload()?.sub ?? null;
  }

  getCurrentUserRoles(): string[] {
    return this.getPayload()?.roles ?? [];
  }

  private getPayload(): JwtPayload | null {
    const token = sessionStorage.getItem(this.tokenKey);

    if (!token) {
      return null;
    }

    try {
      const encodedPayload = token.split('.')[1];

      if (!encodedPayload) {
        return null;
      }

      const normalizedPayload = encodedPayload
        .replace(/-/g, '+')
        .replace(/_/g, '/')
        .padEnd(
          Math.ceil(encodedPayload.length / 4) * 4,
          '='
        );

      return JSON.parse(
        atob(normalizedPayload)
      ) as JwtPayload;
    } catch {
      return null;
    }
  }

  private isExpired(token: string): boolean {
    try {
      const payload = this.decodePayload(token);

      if (!payload.exp) {
        return true;
      }

      return Date.now() >= payload.exp * 1000;
    } catch {
      return true;
    }
  }

  private decodePayload(token: string): JwtPayload {
    const encodedPayload = token.split('.')[1];

    if (!encodedPayload) {
      throw new Error('Invalid JWT');
    }

    const normalizedPayload = encodedPayload
      .replace(/-/g, '+')
      .replace(/_/g, '/')
      .padEnd(
        Math.ceil(encodedPayload.length / 4) * 4,
        '='
      );

    return JSON.parse(
      atob(normalizedPayload)
    ) as JwtPayload;
  }
}
