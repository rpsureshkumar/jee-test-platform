import { api } from "./client";

export type TargetExam = "MAIN" | "ADVANCED" | "BOTH";

export interface Student {
  id: number;
  displayName: string;
  email: string;
  targetExam: TargetExam;
  targetYear: number;
  parentName: string;
  parentEmail: string;
  parentPhone: string | null;
  status: string;
  plan: string;
  mustChangePassword: boolean;
  consentStatus: ConsentStatus;
  consentedAt: string | null;
}

export type ConsentStatus = "WAITING" | "GIVEN" | "WITHDRAWN";

export interface StudentInput {
  displayName: string;
  email: string;
  targetExam: TargetExam;
  targetYear: number;
  parentName: string;
  parentEmail: string;
  parentPhone?: string;
}

export const studentsApi = {
  list: () => api.get<Student[]>("/admin/students"),
  add: (input: StudentInput) =>
    api.post<{ student: Student; temporaryPassword: string }>("/admin/students", input),
  update: (id: number, input: StudentInput) => api.put<Student>(`/admin/students/${id}`, input),
  resetPassword: (id: number) =>
    api.post<{ temporaryPassword: string }>(`/admin/students/${id}/reset-password`),
  disable: (id: number) => api.post<Student>(`/admin/students/${id}/disable`),
  resendConsentLink: (id: number) => api.post<void>(`/admin/students/${id}/consent-link`),
  withdrawConsent: (id: number) => api.post<void>(`/admin/students/${id}/consent/withdraw`),
};

export const consentApi = {
  mine: () => api.get<{ given: boolean }>("/me/consent"),
};
