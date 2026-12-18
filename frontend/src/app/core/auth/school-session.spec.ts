import {
  provideHttpClient,
  withInterceptors
} from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting
} from '@angular/common/http/testing';
import {TestBed} from '@angular/core/testing';
import {provideRouter, Router} from '@angular/router';
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi
} from 'vitest';
import {authInterceptor} from '../http/auth-interceptor';
import {AuthService} from './auth';

describe('School session', () => {
  const profile = {
    email: 'teacher@example.org',
    role: 'TEACHER',
    contextId: 'first',
    institutionId: null,
    schoolName: null
  };

  let auth: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(
          withInterceptors([authInterceptor])
        ),
        provideHttpClientTesting()
      ]
    });

    vi.spyOn(
      TestBed.inject(Router),
      'navigate'
    ).mockResolvedValue(true);

    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);

    auth.login({
      email: profile.email,
      password: 'test'
    }).subscribe();

    const login = http.expectOne('/api/session/login');

    expect(
      login.request.headers.get('X-Session-Context')
    ).toBe('restore');

    expect(
      login.request.headers.has('Authorization')
    ).toBe(false);

    login.flush(profile);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    http.verify();
  });

  it('should share one refresh between simultaneous callers', async () => {
    vi.stubGlobal('navigator', {});

    const received = vi.fn();

    auth.refresh().subscribe(received);
    auth.refresh().subscribe(received);

    http.expectOne('/api/session/current').flush(null, {
      status: 401,
      statusText: 'Unauthorized'
    });

    await Promise.resolve();

    http.expectOne('/api/session/refresh').flush(profile);

    await vi.waitFor(() => {
      expect(received).toHaveBeenCalledTimes(2);
    });
  });

  it('should use the server school and clear it after logout', () => {
    auth.selectInstitution('a').subscribe();

    const select = http.expectOne('/api/session/schools/a');

    expect(
      select.request.headers.get('X-Session-Context')
    ).toBe('first');

    select.flush({
      ...profile,
      schoolName: 'Alpha',
      contextId: 'second',
      institutionId: 'a'
    });

    expect(auth.schoolName()).toBe('Alpha');
    expect(auth.context()).toBe('second');

    expect(
      sessionStorage.getItem('conectatea.access-token')
    ).toBeNull();

    auth.logout();

    http.expectOne('/api/session/logout').flush(null);

    expect(auth.isAuthenticated()).toBe(false);

    expect(
      TestBed.inject(Router).navigate
    ).toHaveBeenCalledWith(['/login']);
  });

  it('should retain the session when logout fails', () => {
    auth.logout();

    http.expectOne('/api/session/logout').flush(null, {
      status: 500,
      statusText: 'Error'
    });

    expect(auth.logoutError()).toBe(true);
    expect(auth.isAuthenticated()).toBe(true);
  });

  it('should discard a late selection after logout', () => {
    const error = vi.fn();

    auth.selectInstitution('a').subscribe({error});

    auth.logout();

    http.expectOne('/api/session/logout').flush(null);

    http.expectOne('/api/session/schools/a').flush({
      ...profile,
      institutionId: 'a'
    });

    expect(error).toHaveBeenCalledOnce();
    expect(auth.isAuthenticated()).toBe(false);
  });
});
