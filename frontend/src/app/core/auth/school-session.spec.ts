import {provideHttpClient} from '@angular/common/http';
import {HttpTestingController, provideHttpClientTesting} from '@angular/common/http/testing';
import {TestBed} from '@angular/core/testing';
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest';
import {AuthService} from './auth';

describe('School session', () => {
  let auth: AuthService;
  let http: HttpTestingController;

  function token(id?: string): string {
    const claims = {
      sub: 'teacher@example.org',
      exp: Math.floor(Date.now() / 1000) + 300,
      institution_id: id
    };
    return 'header.' + btoa(JSON.stringify(claims)) + '.signature';
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()]
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
    auth.login({email: 'teacher@example.org', password: 'test'}).subscribe();
    http.expectOne('/api/auth/login').flush({accessToken: token()});
  });

  afterEach(() => {
    auth.logout();
    http.verify();
  });

  it('should store the selected school and clear it on logout', () => {
    auth.selectInstitution('a', 'Alpha').subscribe();
    http.expectOne('/api/me/institutions/a/select').flush({accessToken: token('a')});
    expect(auth.getInstitutionId()).toBe('a');
    expect(auth.schoolName()).toBe('Alpha');
    auth.logout();
    expect(auth.getInstitutionId()).toBeNull();
    expect(auth.schoolName()).toBeNull();
  });

  it('should reject a token for another school', () => {
    const error = vi.fn();
    auth.selectInstitution('a', 'Alpha').subscribe({error});
    http.expectOne('/api/me/institutions/a/select').flush({accessToken: token('b')});
    expect(error).toHaveBeenCalledOnce();
    expect(auth.getInstitutionId()).toBeNull();
  });

  it('should ignore a late response after logout', () => {
    const error = vi.fn();
    auth.selectInstitution('a', 'Alpha').subscribe({error});
    auth.logout();
    http.expectOne('/api/me/institutions/a/select').flush({accessToken: token('a')});
    expect(error).toHaveBeenCalledOnce();
    expect(auth.isAuthenticated()).toBe(false);
  });
});
