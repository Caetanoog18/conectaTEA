import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  signal
} from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators
} from '@angular/forms';
import {HttpErrorResponse} from '@angular/common/http';
import {ActivatedRoute, RouterLink} from '@angular/router';
import {Location} from '@angular/common';
import {takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {finalize} from 'rxjs';
import {UserService} from '../../../users/data-access/user.service';
import {cpfValidator, normalizeCpf} from '../../../../shared/validators/cpf.validator';

function passwordsMatch(control: AbstractControl): ValidationErrors | null {
  const password = control.get('password')?.value;
  const confirmation = control.get('confirmPassword')?.value;

  return password === confirmation
    ? null
    : {passwordMismatch: true};
}

function passwordByteLength(control: AbstractControl): ValidationErrors | null {
  const value = control.value ?? '';

  return new TextEncoder().encode(value).length <= 72
    ? null
    : {passwordByteLength: true};
}

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './register.html',
  styleUrl: './register.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class Register {
  private readonly formBuilder = inject(NonNullableFormBuilder);
  private readonly userService = inject(UserService);
  private readonly route = inject(ActivatedRoute);
  private readonly location = inject(Location);
  private readonly destroyRef = inject(DestroyRef);

  private token = this.route.snapshot.fragment ?? '';

  readonly saving = signal(false);
  readonly completed = signal(false);

  readonly invalidInvitation = signal(
    !/^[A-Za-z0-9_-]{43}$/.test(this.token)
  );

  readonly errorMessage = signal<string | null>(null);

  readonly form = this.formBuilder.group({
    fullName: [
      '',
      [
        Validators.required,
        Validators.pattern(/\S/),
        Validators.maxLength(120)
      ]
    ],
    cpf: [
      '',
      [
        Validators.required,
        cpfValidator
      ]
    ],
    password: [
      '',
      [
        Validators.required,
        Validators.pattern(/\S/),
        Validators.minLength(12),
        Validators.maxLength(64),
        passwordByteLength
      ]
    ],
    confirmPassword: ['', Validators.required]
  }, {
    validators: passwordsMatch
  });

  constructor() {
    this.location.replaceState('/register');
  }

  save(): void {
    if (
      this.saving() ||
      this.completed() ||
      this.invalidInvitation()
    ) {
      return;
    }

    this.errorMessage.set(null);

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const values = this.form.getRawValue();

    this.saving.set(true);

    this.userService.acceptInvitation({
      token: this.token,
      fullName: values.fullName.trim(),
      cpf: normalizeCpf(values.cpf),
      password: values.password
    }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.saving.set(false))
    ).subscribe({
      next: () => {
        this.token = '';
        this.form.reset();
        this.completed.set(true);
      },
      error: (error: HttpErrorResponse) => {
        this.handleError(error);
      }
    });
  }

  private handleError(error: HttpErrorResponse): void {
    if (error.status === 410) {
      this.token = '';
      this.form.reset();
      this.invalidInvitation.set(true);
      return;
    }

    if (error.status === 409) {
      this.errorMessage.set('Já existe uma conta com os dados informados.');
      return;
    }

    if (error.status === 400) {
      this.errorMessage.set('Confira o nome, o CPF e os requisitos da senha.');
      return;
    }

    this.errorMessage.set('Não foi possível concluir o cadastro. Tente novamente.');
  }
}
