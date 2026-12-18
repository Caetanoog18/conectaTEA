import {provideHttpClient} from '@angular/common/http';
import {HttpTestingController, provideHttpClientTesting} from '@angular/common/http/testing';
import {TestBed} from '@angular/core/testing';
import {provideRouter, Router} from '@angular/router';
import {of} from 'rxjs';
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest';
import {AuthService} from '../../../../core/auth/auth';
import {Schools} from './schools';

describe('Schools', () => {
  const school = {id: 'a', name: 'Alpha', city: 'Blumenau', state: 'SC'};
  const auth = {
    getInstitutionId: vi.fn(),
    selectInstitution: vi.fn(),
    expire: vi.fn(),
    isAuthenticated: () => true
  };
  let http: HttpTestingController;

  beforeEach(() => {
    vi.resetAllMocks();
    auth.getInstitutionId.mockReturnValue('a');
    auth.selectInstitution.mockReturnValue(of({}));
    TestBed.configureTestingModule({
      imports: [Schools],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {provide: AuthService, useValue: auth}
      ]
    });
    http = TestBed.inject(HttpTestingController);
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
  });

  afterEach(() => http.verify());

  function setup(platformAdmin = false) {
    const fixture = TestBed.createComponent(Schools);
    fixture.detectChanges();
    http.expectOne('/api/me/institutions').flush({platformAdmin, schools: [school]});
    fixture.detectChanges();
    return fixture;
  }

  it('should hide platform actions from local members', () => {
    const element: HTMLElement = setup().nativeElement;
    expect(element.textContent).toContain('Alpha');
    expect(element.querySelector('form')).toBeNull();
  });

  it('should select a school before navigating', () => {
    setup().componentInstance.select('a');
    expect(auth.selectInstitution).toHaveBeenCalledWith('a');
    expect(TestBed.inject(Router).navigateByUrl).toHaveBeenCalledWith('/dashboard', {replaceUrl: true});
  });

  it('should link an existing account to the selected school', () => {
    const page = setup(true).componentInstance;
    page.email.setValue('teacher@example.org');
    page.link('a');
    const request = http.expectOne('/api/me/institutions/a/members');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({email: 'teacher@example.org'});
    request.flush(null, {status: 204, statusText: 'No Content'});
    expect(page.email.value).toBe('');
  });

  it('should keep the current selection after a rejected creation', () => {
    const page = setup(true).componentInstance;
    page.form.patchValue({name: 'Beta', email: 'office@example.org', city: 'Blumenau', state: 'sc'});
    page.create();
    http.expectOne('/api/institution').flush({}, {status: 409, statusText: 'Conflict'});
    expect(page.error()).toContain('CNPJ');
    expect(auth.selectInstitution).not.toHaveBeenCalled();
  });
});
