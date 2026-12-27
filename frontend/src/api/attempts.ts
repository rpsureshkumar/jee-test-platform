import { api } from "./client";

export interface Attempt {
  id: number;
  testId: number;
  testTitle: string;
  status: string;
  endsAt: string;
  serverNow: string;
  secondsRemaining: number;
}

export const attemptsApi = {
  start: (testId: number) => api.post<Attempt>(`/tests/${testId}/attempts`),
};
