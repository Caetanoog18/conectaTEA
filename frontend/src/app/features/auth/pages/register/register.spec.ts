import {TestBed} from '@angular/core/testing';
import {ActivatedRoute, provideRouter} from '@angular/router';
import {HttpErrorResponse} from '@angular/common/http';
import {of, Subject, throwError} from 'rxjs';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {Register} from './register';
import {UserService} from '../../../users/data-access/user.service';

describe('Register', () => {
  const token = 'a'.repeat(43);

  const service = {
    acceptInvitation: vi.fn()
  };

  let component: Register;

  beforeEach(async () => {
    vi.resetAllMocks();

    service.acceptInvitation.mockReturnValue(of(undefined));

    await TestBed.configureTestingModule({
      imports: [Register],
      providers: [
        provideRouter([]),
        {
          provide: UserService,
          useValue: service
        },
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              fragment: token
            }
          }
        }
      ]
    }).compileComponents();

    const fixture = TestBed.createComponent(Register);

    component = fixture.componentInstance;

    fixture.detectChanges();
  });

  function fillForm(): void {
    component.form.setValue({
      fullName: ' Maria da Silva ',
      cpf: '529.982.247-25',
      password: 'StrongPassword123!',
      confirmPassword: 'StrongPassword123!'
    });
  }

  it('should reject an incomplete registration', () => {
    component.save();

    expect(service.acceptInvitation).not.toHaveBeenCalled();
  });

  it('should reject invalid CPF', () => {
    fillForm();

    component.form.controls.cpf.setValue('11111111111');

    component.save();

    expect(service.acceptInvitation).not.toHaveBeenCalled();
  });

  it('should reject mismatched passwords', () => {
    fillForm();

    component.form.controls.confirmPassword.setValue(
      'DifferentPassword123!'
    );

    component.save();

    expect(component.form.hasError('passwordMismatch')).toBe(true);
    expect(service.acceptInvitation).not.toHaveBeenCalled();
  });

  it('should submit registration using the invitation token', () => {
    fillForm();

    component.save();

    expect(service.acceptInvitation).toHaveBeenCalledWith({
      token,
      fullName: 'Maria da Silva',
      cpf: '52998224725',
      password: 'StrongPassword123!'
    });

    expect(component.completed()).toBe(true);
    expect(component.form.controls.password.value).toBe('');
  });

  it('should handle an expired invitation', () => {
    service.acceptInvitation.mockReturnValue(
      throwError(() => new HttpErrorResponse({status: 410}))
    );

    fillForm();

    component.save();

    expect(component.invalidInvitation()).toBe(true);
  });

  it('should prevent duplicate registrations', () => {
    const response = new Subject<void>();

    service.acceptInvitation.mockReturnValue(response);

    fillForm();

    component.save();
    component.save();

    expect(service.acceptInvitation).toHaveBeenCalledTimes(1);

    response.next();
    response.complete();

    expect(component.saving()).toBe(false);
  });
});
