import {ComponentFixture, TestBed} from '@angular/core/testing';
import {provideRouter} from '@angular/router';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {StudentForm} from './student-form';
import {StudentService} from '../../data-access/student.service';
import {HttpErrorResponse} from '@angular/common/http';
import {of, throwError} from 'rxjs';
import {ActivatedRoute, convertToParamMap} from '@angular/router';

describe('StudentForm', () => {
  let component: StudentForm;
  let fixture: ComponentFixture<StudentForm>;

  const studentServiceMock = {
    findById: vi.fn(),
    create: vi.fn(),
    update: vi.fn()
  };

  beforeEach(async () => {
    vi.clearAllMocks();

    await TestBed.configureTestingModule({
      imports: [
        StudentForm
      ],
      providers: [
        provideRouter([]),
        {
          provide: StudentService,
          useValue: studentServiceMock
        }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(StudentForm);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should start in create mode without student id', () => {
    expect(component.editMode).toBeFalsy();
    expect(component.studentId).toBeNull();
  });

  it('should keep the form invalid when required fields are empty', () => {
    component.form.patchValue({
      fullName: '',
      birthDate: '',
      enrollmentNumber: '',
      gradeLevel: '',
      className: ''
    });

    expect(component.form.invalid).toBeTruthy();
  });

  it('should require a valid CPF', () => {
    const cpf = component.form.controls.cpf;

    cpf.setValue('');
    expect(cpf.hasError('required')).toBe(true);

    cpf.setValue('11111111111');
    expect(cpf.hasError('cpf')).toBe(true);

    cpf.setValue('529.982.247-25');
    expect(cpf.valid).toBe(true);
  });
});

describe('StudentForm concurrency', () => {
  let component: StudentForm;
  let fixture: ComponentFixture<StudentForm>;

  const student = {
    id: 'student-001',
    fullName: 'Estudante de Teste',
    preferredName: null,
    birthDate: '2015-03-12',
    enrollmentNumber: 'MAT-001',
    schoolYear: 2026,
    gradeLevel: '5º ano',
    className: 'Turma A',
    cpf: '52998224725',
    active: true,
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
    version: 3
  };

  const studentServiceMock = {
    findById: vi.fn(),
    create: vi.fn(),
    update: vi.fn()
  };

  beforeEach(async () => {
    vi.resetAllMocks();

    studentServiceMock.findById.mockReturnValue(of(student));

    await TestBed.configureTestingModule({
      imports: [StudentForm],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              paramMap: convertToParamMap({
                studentId: student.id
              })
            }
          }
        },
        {
          provide: StudentService,
          useValue: studentServiceMock
        }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(StudentForm);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should submit the loaded student version', () => {
    studentServiceMock.update.mockReturnValue(
      throwError(() => new HttpErrorResponse({status: 400}))
    );

    component.save();

    expect(studentServiceMock.update).toHaveBeenCalledWith(
      student.id,
      expect.objectContaining({version: 3})
    );
  });

  it('should identify a version conflict', () => {
    studentServiceMock.update.mockReturnValue(
      throwError(() => new HttpErrorResponse({
        status: 409,
        error: {code: 'STUDENT_VERSION_CONFLICT'}
      }))
    );

    component.save();

    expect(component.versionConflict()).toBe(true);
    expect(component.errorMessage()).toContain('outro usuário');
  });

  it('should preserve local changes after a conflict', () => {
    studentServiceMock.update.mockReturnValue(
      throwError(() => new HttpErrorResponse({
        status: 409,
        error: {code: 'STUDENT_VERSION_CONFLICT'}
      }))
    );

    component.form.controls.fullName.setValue('Alteração local');
    component.save();

    expect(component.form.controls.fullName.value)
      .toBe('Alteração local');
  });

  it('should prevent another submission while outdated', () => {
    studentServiceMock.update.mockReturnValue(
      throwError(() => new HttpErrorResponse({
        status: 409,
        error: {code: 'STUDENT_VERSION_CONFLICT'}
      }))
    );

    component.save();
    component.save();

    expect(studentServiceMock.update).toHaveBeenCalledTimes(1);
  });

  it('should distinguish duplicate CPF from version conflicts', () => {
    studentServiceMock.update.mockReturnValue(
      throwError(() => new HttpErrorResponse({
        status: 409,
        error: {title: 'CPF already in use'}
      }))
    );

    component.save();

    expect(component.versionConflict()).toBe(false);
    expect(component.errorMessage()).toContain('CPF');
  });

  it('should reload the current version after confirmation', () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true);

    try {
      component.versionConflict.set(true);
      studentServiceMock.findById.mockReturnValue(
        of({...student, version: 4, fullName: 'Cadastro atualizado'})
      );

      component.reloadStudent();

      expect(component.versionConflict()).toBe(false);
      expect(component.form.controls.fullName.value)
        .toBe('Cadastro atualizado');
    } finally {
      confirm.mockRestore();
    }
  });
});
