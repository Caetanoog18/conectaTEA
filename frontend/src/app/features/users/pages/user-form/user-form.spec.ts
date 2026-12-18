import {TestBed} from '@angular/core/testing';
import {provideRouter} from '@angular/router';
import {HttpErrorResponse} from '@angular/common/http';
import {of, Subject, throwError} from 'rxjs';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {UserForm} from './user-form';
import {UserService} from '../../data-access/user.service';

describe('UserForm', () => {
  const service = {
    sendInvitation: vi.fn()
  };

  let component: UserForm;

  beforeEach(async () => {
    vi.resetAllMocks();

    service.sendInvitation.mockReturnValue(of(undefined));

    await TestBed.configureTestingModule({
      imports: [UserForm],
      providers: [
        provideRouter([]),
        {
          provide: UserService,
          useValue: service
        }
      ]
    }).compileComponents();

    const fixture = TestBed.createComponent(UserForm);

    component = fixture.componentInstance;

    fixture.detectChanges();
  });

  it('should reject an incomplete invitation', () => {
    component.save();

    expect(service.sendInvitation).not.toHaveBeenCalled();
    expect(component.form.invalid).toBe(true);
  });

  it('should reject an invalid email', () => {
    component.form.setValue({
      email: 'invalid',
      role: 'TEACHER'
    });

    component.save();

    expect(service.sendInvitation).not.toHaveBeenCalled();
  });

  it('should send an invitation without a password', () => {
    component.form.setValue({
      email: 'Teacher@example.org',
      role: 'TEACHER'
    });

    component.save();

    expect(service.sendInvitation).toHaveBeenCalledWith({
      email: 'teacher@example.org',
      role: 'TEACHER'
    });

    expect(component.successMessage()).toBeTruthy();
  });

  it('should display registration conflicts', () => {
    service.sendInvitation.mockReturnValue(
      throwError(() => new HttpErrorResponse({status: 409}))
    );

    component.form.setValue({
      email: 'teacher@example.org',
      role: 'TEACHER'
    });

    component.save();

    expect(component.errorMessage()).toContain('cadastrado');
  });

  it('should display mail delivery failures', () => {
    service.sendInvitation.mockReturnValue(
      throwError(() => new HttpErrorResponse({status: 503}))
    );

    component.form.setValue({
      email: 'teacher@example.org',
      role: 'TEACHER'
    });

    component.save();

    expect(component.errorMessage()).toContain('indisponível');
  });

  it('should prevent duplicate submissions', () => {
    const response = new Subject<void>();

    service.sendInvitation.mockReturnValue(response);

    component.form.setValue({
      email: 'teacher@example.org',
      role: 'TEACHER'
    });

    component.save();
    component.save();

    expect(service.sendInvitation).toHaveBeenCalledTimes(1);

    response.next();
    response.complete();

    expect(component.saving()).toBe(false);
  });
});
