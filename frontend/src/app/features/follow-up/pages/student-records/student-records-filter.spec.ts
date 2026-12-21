import {
  TestBed
} from '@angular/core/testing';

import {
  ActivatedRoute,
  convertToParamMap,
  provideRouter
} from '@angular/router';

import {
  beforeEach,
  describe,
  expect,
  it,
  vi
} from 'vitest';

import {of} from 'rxjs';

import {
  StudentRecords
} from './student-records';

import {
  AccessService
} from '../../../../core/auth/access.service';

import {
  StudentRecordsService
} from '../../data-access/student-records.service';

import {
  FollowUpService
} from '../../data-access/follow-up.service';

import {
  ReportDownloadService
} from '../../data-access/report-download.service';

import type {
  ReportAuthorProfile,
  StudentReport
} from '../../data-access/student-records.models';

describe('StudentRecords author filters', () => {

  let component: StudentRecords;

  const service = {
    findAll: vi.fn(),
    create: vi.fn(),
    generate: vi.fn(),
    generatePdf: vi.fn()
  };

  const followUp = {
    findById: vi.fn()
  };

  const download = {
    save: vi.fn()
  };

  const student = {
    id: 'student-1',
    fullName: 'Estudante Teste'
  };

  const report: StudentReport = {

    reportId: 'report-1',

    generatedAt: '2026-01-10T12:00:00Z',

    student: {
      id: student.id,
      fullName: student.fullName,
      enrollmentNumber: '20260001',
      schoolYear: 2026,
      gradeLevel: '5 ano'
    },

    generatedBy: {
      id: 'professional-1',
      fullName: 'Profissional Teste'
    },

    purpose: 'MULTIPROFESSIONAL_MONITORING',

    from: '2020-01-01T00:00:00Z',

    to: '2020-02-01T00:00:00Z',

    totalObservations: 0,

    observations: []
  };

  beforeEach(async () => {

    vi.resetAllMocks();

    followUp.findById.mockReturnValue(
      of(student)
    );

    service.findAll.mockReturnValue(
      of({
        content: [],
        page: 0,
        totalPages: 0,
        totalElements: 0
      })
    );

    service.generate.mockReturnValue(
      of(report)
    );

    service.generatePdf.mockReturnValue(
      of(
        new Blob(
          ['PDF'],
          {type: 'application/pdf'}
        )
      )
    );

    await TestBed.configureTestingModule({

      imports: [StudentRecords],

      providers: [

        provideRouter([]),

        {
          provide: StudentRecordsService,
          useValue: service
        },

        {
          provide: FollowUpService,
          useValue: followUp
        },

        {
          provide: ReportDownloadService,
          useValue: download
        },

        {
          provide: AccessService,
          useValue: {
            primaryRole: 'PHYSICIAN'
          }
        },

        {
          provide: ActivatedRoute,
          useValue: {
            paramMap: of(
              convertToParamMap({
                studentId: student.id
              })
            )
          }
        }
      ]

    }).compileComponents();

    const fixture =
      TestBed.createComponent(StudentRecords);

    component = fixture.componentInstance;

    fixture.detectChanges();

    component.reportForm.setValue({
      from: '01/01/2020',
      fromTime: '00:00',
      to: '01/02/2020',
      toTime: '00:00'
    });
  });

  it('should start without an author filter', () => {

    expect(component.authorProfile.value)
      .toBe('');

    expect(component.authorOptions)
      .toHaveLength(7);
  });

  it('should omit authorProfile when empty', () => {

    component.generateReport();

    expect(service.generate)
      .toHaveBeenCalledWith(student.id, {
        from: new Date(
          '2020-01-01T00:00'
        ).toISOString(),

        to: new Date(
          '2020-02-01T00:00'
        ).toISOString()
      });
  });

  const profiles: ReportAuthorProfile[] = [
    'ALL_TEACHERS',
    'TEACHER',
    'AEE_TEACHER',
    'PSYCHOLOGIST',
    'PEDAGOGICAL_COORDINATOR',
    'PHYSICIAN'
  ];

  it.each(profiles)(
    'should send profile %s to the backend',
    profile => {

      component.authorProfile.setValue(profile);

      service.generate.mockReturnValue(
        of({
          ...report,
          authorProfile: profile
        })
      );

      component.generateReport();

      expect(service.generate)
        .toHaveBeenCalledWith(
          student.id,

          expect.objectContaining({
            authorProfile: profile
          })
        );

      expect(component.report()?.authorProfile)
        .toBe(profile);
    }
  );

  it('should use the same filter for PDF', () => {

    component.authorProfile.setValue(
      'ALL_TEACHERS'
    );

    component.generateReport(true);

    expect(service.generatePdf)
      .toHaveBeenCalledWith(
        student.id,

        expect.objectContaining({
          authorProfile: 'ALL_TEACHERS'
        })
      );

    expect(download.save)
      .toHaveBeenCalledTimes(1);
  });

  it('should clear preview when profile changes', () => {

    component.generateReport();

    expect(component.report()).toBeTruthy();

    component.authorProfile.setValue('TEACHER');

    expect(component.report()).toBeNull();
  });

  it('should clear only author filter', () => {

    component.authorProfile.setValue('PHYSICIAN');

    component.clearAuthorProfile();

    expect(component.authorProfile.value)
      .toBe('');

    expect(component.reportForm.controls.from.value)
      .toBe('01/01/2020');
  });

  it('should clear all report filters', () => {

    component.authorProfile.setValue('TEACHER');

    component.clearReportFilters();

    expect(component.authorProfile.value)
      .toBe('');

    expect(component.reportForm.controls.from.value)
      .toBe('');

    expect(component.reportForm.controls.to.value)
      .toBe('');

    expect(component.report()).toBeNull();
  });

  it('should reject a mismatched profile', () => {

    component.authorProfile.setValue('TEACHER');

    service.generate.mockReturnValue(
      of({
        ...report,
        authorProfile: 'PHYSICIAN'
      })
    );

    component.generateReport();

    expect(component.report()).toBeNull();

    expect(component.reportError())
      .toContain('filtro selecionado');
  });

  it('should display the default label', () => {

    expect(component.authorProfileLabel(null))
      .toBe('Todos os perfis autorizados');
  });

  it('should display the combined teacher label', () => {

    expect(
      component.authorProfileLabel('ALL_TEACHERS')
    ).toBe('Professores regulares e do AEE');
  });

});
