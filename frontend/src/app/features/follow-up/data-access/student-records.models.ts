export type ObservationAudience =
  | 'TEACHER'
  | 'AEE_TEACHER'
  | 'PSYCHOLOGIST'
  | 'PEDAGOGICAL_COORDINATOR'
  | 'PHYSICIAN';

export type ObservationPurpose =
  | 'EDUCATIONAL_SUPPORT'
  | 'MULTIPROFESSIONAL_MONITORING';

export type ReportAuthorProfile =
  | ObservationAudience
  | 'ALL_TEACHERS';

export interface ReportAuthorOption {
  value: ReportAuthorProfile | '';
  label: string;
}

export const REPORT_AUTHOR_OPTIONS:
  ReadonlyArray<ReportAuthorOption> = [
  {
    value: '',
    label: 'Todos os perfis autorizados'
  },
  {
    value: 'ALL_TEACHERS',
    label: 'Professores regulares e do AEE'
  },
  {
    value: 'TEACHER',
    label: 'Professores regulares'
  },
  {
    value: 'AEE_TEACHER',
    label: 'Professores do AEE'
  },
  {
    value: 'PSYCHOLOGIST',
    label: 'Psicólogos'
  },
  {
    value: 'PEDAGOGICAL_COORDINATOR',
    label: 'Coordenação pedagógica'
  },
  {
    value: 'PHYSICIAN',
    label: 'Médicos'
  }
];

export interface Observation {
  visibleTo?: ObservationAudience[] | null;
  id: string;
  studentId: string;
  authorId: string;
  authorName: string;
  purpose: ObservationPurpose;
  title: string;
  content: string;
  occurredAt: string;
  createdAt: string;
}

export interface CreateObservationRequest {
  visibleTo?: ObservationAudience[];
  title: string;
  content: string;
  occurredAt: string;
}

export interface GenerateReportRequest {
  from: string;
  to: string;
  authorProfile?: ReportAuthorProfile;
}

export interface ReportStudentSummary {
  id: string;
  fullName: string;
  preferredName?: string | null;
  enrollmentNumber: string;
  schoolYear: number;
  gradeLevel: string;
  className?: string | null;
  age?: string;
  school?: string;
}

export interface ReportRequesterSummary {
  id: string;
  fullName: string;
}

export interface StudentReport {
  reportId: string;
  generatedAt: string;
  student: ReportStudentSummary;
  generatedBy: ReportRequesterSummary;
  purpose: ObservationPurpose;
  from: string;
  to: string;
  totalObservations: number;
  observations: Observation[];
  authorProfile?: ReportAuthorProfile | null;
}
