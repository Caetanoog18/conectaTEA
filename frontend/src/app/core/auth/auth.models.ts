export interface LoginRequest {
  email: string;
  password: string;
}

export interface SessionProfile {
  email: string;
  role: string;
  institutionId: string | null;
  schoolName: string | null;
  contextId: string;
}
