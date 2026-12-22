import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  signal
} from '@angular/core';
import {HttpErrorResponse} from '@angular/common/http';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators
} from '@angular/forms';
import {RouterLink} from '@angular/router';
import {takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {finalize} from 'rxjs';
import {UserService} from '../../data-access/user.service';
import {USER_ROLE_OPTIONS, UserRole} from '../../data-access/user.models';

@Component({
  selector: 'app-user-form',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './user-form.html',
  styleUrl: '../../../../shared/styles/management.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class UserForm {
  private readonly userService = inject(UserService);
  private readonly formBuilder = inject(NonNullableFormBuilder);
  private readonly destroyRef = inject(DestroyRef);

  readonly roleOptions = USER_ROLE_OPTIONS;
  readonly saving = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  readonly form = this.formBuilder.group({
    email: [
      '',
      [
        Validators.required,
        Validators.email,
        Validators.maxLength(254)
      ]
    ],
    role: this.formBuilder.control<UserRole | ''>(
      '',
      Validators.required
    )
  });

  save(): void {
    if (this.saving()) {
      return;
    }

    this.errorMessage.set(null);
    this.successMessage.set(null);

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const {email, role} = this.form.getRawValue();

    if (!role) {
      return;
    }

    this.saving.set(true);

    this.userService.sendInvitation({
      email: email.trim().toLowerCase(),
      role
    }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.saving.set(false))
    ).subscribe({
      next: () => {
        this.successMessage.set(
          `Convite registrado para ${email}. O envio do e-mail poderá levar alguns instantes.`
        );

        this.form.reset();
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage.set(this.resolveError(error));
      }
    });
  }

  private resolveError(error: HttpErrorResponse): string {
    switch (error.status) {
      case 400:
        return 'Confira o e-mail e o perfil selecionado.';
      case 403:
        return 'Somente administradores podem enviar convites.';
      case 409:
        return 'O e-mail já está cadastrado ou ocorreu um conflito.';
      case 503:
        return 'O serviço de e-mail está indisponível.';
      case 0:
        return 'Não foi possível conectar ao servidor.';
      default:
        return 'Não foi possível enviar o convite.';
    }
  }
}
