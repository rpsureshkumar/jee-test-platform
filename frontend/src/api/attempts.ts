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

export interface AttemptOption {
  key: string;
  text: string;
}

export interface AttemptQuestion {
  id: number;
  questionId: string;
  section: string;
  position: number;
  subject: string;
  type: string;
  stem: string;
  options: AttemptOption[] | null;
}

export interface SavedResponse {
  questionId: number;
  response: { selected?: string[]; value?: string | number } | null;
  state: string;
  timeSpentSeconds: number;
  savedAt: string;
}

export interface AttemptDetail extends Attempt {
  questions: AttemptQuestion[];
  responses: SavedResponse[];
}

export interface AnswerBody {
  response: { selected: string[] } | { value: string } | null;
  state: string;
  timeSpentSeconds: number;
}

export interface SubmitResult {
  attemptId: number;
  status: string;
  submittedAt: string;
  totalQuestions: number;
  counts: Record<string, number>;
}

export const attemptsApi = {
  get: (attemptId: number) => api.get<AttemptDetail>(`/attempts/${attemptId}`),
  saveAnswer: (attemptId: number, questionId: number, body: AnswerBody) =>
    api.put<SavedResponse>(`/attempts/${attemptId}/answers/${questionId}`, body),
  submit: (attemptId: number) => api.post<SubmitResult>(`/attempts/${attemptId}/submit`),
  start: (testId: number) => api.post<Attempt>(`/tests/${testId}/attempts`),
};
