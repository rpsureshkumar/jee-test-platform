import { api } from "./client";

export type LiveTestStatus = "SCHEDULED" | "LIVE" | "ENDED";
export type ParticipantStatus = "NOT_STARTED" | "IN_PROGRESS" | "SUBMITTED";

export interface LiveTest {
  id: number;
  testId: number;
  testKind: string;
  durationMinutes: number;
  title: string;
  startTime: string;
  endTime: string;
  status: LiveTestStatus;
  invitedStudentCount: number;
}

export interface LiveTestInput {
  testId: number;
  title: string;
  startTime: string;
  endTime: string;
}

export interface Participant {
  studentId: number;
  displayName: string;
  status: ParticipantStatus;
}

export const liveTestsApi = {
  list: () => api.get<LiveTest[]>("/admin/live-tests"),
  schedule: (input: LiveTestInput) => api.post<LiveTest>("/admin/live-tests", input),
  update: (id: number, input: LiveTestInput) => api.put<LiveTest>(`/admin/live-tests/${id}`, input),
  remove: (id: number) => api.delete<void>(`/admin/live-tests/${id}`),
  participants: (id: number) => api.get<Participant[]>(`/admin/live-tests/${id}/participants`),
};
