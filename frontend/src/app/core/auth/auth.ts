import {computed, inject, Injectable, signal} from '@angular/core';
import {HttpClient, HttpErrorResponse} from '@angular/common/http';
import {Router} from '@angular/router';
import {
  defer,
  finalize,
  firstValueFrom,
  from,
  Observable,
  shareReplay,
  tap
} from 'rxjs';
import {LoginRequest, SessionProfile} from './auth.models';

@Injectable({providedIn: 'root'})
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly profile = signal<SessionProfile | null>(null);

  private pending?: Observable<SessionProfile>;
  private generation = 0;

  readonly schoolName = computed(
    () => this.profile()?.schoolName ?? null
  );

  readonly context = computed(
    () => this.profile()?.contextId ?? 'restore'
  );

  readonly logoutError = signal(false);

  async restore(): Promise<void> {
    sessionStorage.removeItem('conectatea.access-token');
    sessionStorage.removeItem('conectatea.school-name');

    try {
      await firstValueFrom(this.refresh());
    } catch {
      this.profile.set(null);
    }
  }

  login(request: LoginRequest): Observable<SessionProfile> {
    return this.accept(
      this.http.post<SessionProfile>(
        '/api/session/login',
        request
      )
    );
  }

  selectInstitution(id: string): Observable<SessionProfile> {
    return this.accept(
      this.http.post<SessionProfile>(
        '/api/session/schools/' + encodeURIComponent(id),
        {}
      )
    );
  }

  refresh(): Observable<SessionProfile> {
    if (!this.pending) {
      const expected = this.context();

      const request = defer(
        () => from(this.synchronize(expected))
      );

      this.pending = this.accept(request).pipe(
        finalize(() => this.pending = undefined),
        shareReplay({
          bufferSize: 1,
          refCount: false
        })
      );
    }

    return this.pending;
  }

  private async synchronize(
    expected: string
  ): Promise<SessionProfile> {
    const renew = async () => {
      if (this.context() !== expected) {
        throw new Error('Session changed');
      }

      try {
        return await firstValueFrom(
          this.http.get<SessionProfile>(
            '/api/session/current'
          )
        );
      } catch (error) {
        if (
          !(error instanceof HttpErrorResponse)
          || error.status !== 401
          || this.context() !== expected
        ) {
          throw error;
        }

        return firstValueFrom(
          this.http.post<SessionProfile>(
            '/api/session/refresh',
            {}
          )
        );
      }
    };

    return navigator.locks
      ? navigator.locks.request('ct-session', renew)
      : renew();
  }

  private accept(
    source: Observable<SessionProfile>
  ): Observable<SessionProfile> {
    const version = this.generation;

    return source.pipe(
      tap(profile => {
        if (version !== this.generation) {
          throw new Error('Session changed');
        }

        this.profile.set(profile);
      })
    );
  }

  expire(): void {
    this.generation++;
    this.profile.set(null);

    void this.router.navigate(['/login']);
  }

  logout(): void {
    this.logoutError.set(false);

    this.http.post<void>(
      '/api/session/logout',
      {}
    ).subscribe({
      next: () => this.expire(),
      error: () => this.logoutError.set(true)
    });
  }

  getInstitutionId(): string | null {
    return this.profile()?.institutionId ?? null;
  }

  isAuthenticated(): boolean {
    return this.profile() !== null;
  }

  getCurrentUserEmail(): string | null {
    return this.profile()?.email ?? null;
  }

  getCurrentUserRoles(): string[] {
    const profile = this.profile();

    return profile ? [profile.role] : [];
  }
}
