export interface Student {
  id: string;
  fullName: string;
  preferredName: string | null;
  birthDate: string;
  enrollmentNumber: string;
  schoolYear: number;
  gradeLevel: string;
  className: string;
  cpf: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
  version?: number;
}

export interface StudentRequest {
  fullName: string;
  preferredName: string | null;
  birthDate: string;
  enrollmentNumber: string;
  schoolYear: number;
  gradeLevel: string;
  className: string;
  cpf: string;
  version?: number;
}
