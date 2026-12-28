import type { Attempt } from "./attempts";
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

export interface UpcomingLiveTest {
  id: number;
  title: string;
  durationMinutes: number;
  startTime: string;
  endTime: string;
  status: LiveTestStatus;
  joined: boolean;
  attemptId: number | null;
}

export interface UpcomingLiveTests {
  serverNow: string;
  liveTests: UpcomingLiveTest[];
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

export interface LeaderboardEntry {
  rank: number;
  displayName: string;
  totalMarks: number;
  wrongAnswers: number;
  subjectMarks: Record<string, number>;
  self: boolean;
}

export interface Leaderboard {
  liveTestId: number;
  title: string;
  participantCount: number;
  entries: LeaderboardEntry[];
}

export const liveTestsApi = {
  leaderboard: (id: number) => api.get<Leaderboard>(`/live-tests/${id}/leaderboard`),
  upcoming: () => api.get<UpcomingLiveTests>("/live-tests/upcoming"),
  start: (id: number) => api.post<Attempt>(`/live-tests/${id}/attempts`),
  list: () => api.get<LiveTest[]>("/admin/live-tests"),
  schedule: (input: LiveTestInput) => api.post<LiveTest>("/admin/live-tests", input),
  update: (id: number, input: LiveTestInput) => api.put<LiveTest>(`/admin/live-tests/${id}`, input),
  remove: (id: number) => api.delete<void>(`/admin/live-tests/${id}`),
  participants: (id: number) => api.get<Participant[]>(`/admin/live-tests/${id}/participants`),
};
