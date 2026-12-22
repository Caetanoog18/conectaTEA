import {ChangeDetectionStrategy, Component, inject, signal} from '@angular/core';
import {NonNullableFormBuilder, ReactiveFormsModule, Validators} from '@angular/forms';
import {ActivatedRoute, Router, RouterLink} from '@angular/router';
import {HttpErrorResponse} from '@angular/common/http';
import {finalize} from 'rxjs';
import {StudentService} from '../../data-access/student.service';
import {StudentRequest} from '../../data-access/student.models';
import {cpfValidator, normalizeCpf} from '../../../../shared/validators/cpf.validator';
import { BrazilianDateDirective } from '../../../../shared/directives/brazilian-date.directive';

@Component({
  selector: 'app-student-form',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    BrazilianDateDirective
  ],
  templateUrl: './student-form.html',
  styleUrl: './student-form.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class StudentForm {
  private readonly formBuilder =
    inject(NonNullableFormBuilder);

  private readonly studentService =
    inject(StudentService);

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly studentId =
    this.route.snapshot.paramMap.get('studentId');

  readonly editMode = this.studentId !== null;

  private studentVersion: number | undefined;
  readonly versionConflict = signal(false);

  readonly loading = signal(this.editMode);
  readonly saving = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly form = this.formBuilder.group({
    fullName: [
      '',
      [
        Validators.required,
        Validators.maxLength(150)
      ]
    ],
    preferredName: [
      '',
      Validators.maxLength(100)
    ],
    birthDate: [
      '',
      Validators.required
    ],
    enrollmentNumber: [
      '',
      [
        Validators.required,
        Validators.maxLength(50)
      ]
    ],
    schoolYear: [
      new Date().getFullYear(),
      [
        Validators.required,
        Validators.min(2000),
        Validators.max(2100)
      ]
    ],
    gradeLevel: [
      '',
      [
        Validators.required,
        Validators.maxLength(50)
      ]
    ],
    className: [
      '',
      [
        Validators.required,
        Validators.maxLength(50)
      ]
    ],
    cpf: ['', [Validators.required, cpfValidator]],
  });

  constructor() {
    if (this.studentId) {
      this.loadStudent(this.studentId);
    }
  }

  save(): void {
    if (this.loading() || this.saving()) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (this.versionConflict()) {
      this.errorMessage.set('Recarregue o cadastro antes de tentar salvar novamente.');
      return;
    }

    if (this.editMode && this.studentVersion == null) {
      this.errorMessage.set('Não foi possível identificar a versão do cadastro. Recarregue a página.');
      return;
    }

    const value = this.form.getRawValue();

    const request: StudentRequest = {
      fullName: value.fullName.trim(),
      preferredName: value.preferredName.trim() || null,
      birthDate: value.birthDate,
      enrollmentNumber: value.enrollmentNumber.trim(),
      schoolYear: value.schoolYear,
      gradeLevel: value.gradeLevel.trim(),
      className: value.className.trim(),
      cpf: normalizeCpf(value.cpf),
      ...(this.editMode ? {version: this.studentVersion} : {})
    };

    this.saving.set(true);
    this.errorMessage.set(null);

    const operation = this.studentId
      ? this.studentService.update(this.studentId, request)
      : this.studentService.create(request);

    operation
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => {
          void this.router.navigate(['/students']);
        },
        error: (error: HttpErrorResponse) => {
          this.errorMessage.set(
            this.resolveErrorMessage(error)
          );
        }
      });
  }

  hasError(
    fieldName: keyof typeof this.form.controls,
    errorName: string
  ): boolean {
    const control = this.form.controls[fieldName];

    return control.touched && control.hasError(errorName);
  }

  private loadStudent(studentId: string): void {
    this.studentService
      .findById(studentId)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: student => {
          this.studentVersion = student.version;
          this.versionConflict.set(false);
          this.form.patchValue({
            fullName: student.fullName,
            preferredName:
              student.preferredName ?? '',
            birthDate: student.birthDate,
            enrollmentNumber:
            student.enrollmentNumber,
            schoolYear: student.schoolYear,
            gradeLevel: student.gradeLevel,
            className: student.className,
            cpf: student.cpf,
          });
        },
        error: (error: HttpErrorResponse) => {
          this.errorMessage.set(
            this.resolveErrorMessage(error)
          );
        }
      });
  }

  private resolveErrorMessage(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'Não foi possível conectar ao servidor.';
    }

    if (error.status === 404) {
      return 'Estudante não encontrado.';
    }

    if (error.status === 409) {
      if (error.error?.code === 'STUDENT_VERSION_CONFLICT') {
        this.versionConflict.set(true);

        return 'Este cadastro foi alterado por outro usuário. ' +
          'Suas alterações ainda não foram salvas.';
      }

      if (error.error?.title === 'CPF already in use') {
        return 'Este CPF já está sendo utilizado.';
      }

      if (error.error?.title === 'Enrollment number already in use') {
        return 'Esta matrícula já está sendo utilizada.';
      }

      return 'O CPF ou a matrícula já está sendo utilizado em outro cadastro.';
    }

    if (error.status === 400) {
      return error.error?.detail ?? 'Verifique os dados informados.';
    }

    return error.error?.detail ?? 'Não foi possível salvar o estudante.';
  }
  reloadStudent(): void {
    if (!this.studentId || this.loading() || this.saving()) {
      return;
    }

    const confirmed = window.confirm(
      'Ao recarregar, as alterações locais serão descartadas. Deseja continuar?'
    );

    if (!confirmed) {
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);
    this.loadStudent(this.studentId);
  }
}
