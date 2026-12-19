export type ObservationAudience =
  | 'TEACHER'
  | 'AEE_TEACHER'
  | 'PSYCHOLOGIST'
  | 'PEDAGOGICAL_COORDINATOR'
  | 'PHYSICIAN';

export type ObservationPurpose =
  | 'EDUCATIONAL_SUPPORT'
  | 'MULTIPROFESSIONAL_MONITORING';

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
}
