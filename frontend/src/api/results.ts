import { api } from "./client";

export interface Breakdown {
  questionCount: number;
  correct: number;
  wrong: number;
  partial: number;
  unattempted: number;
  accuracy: number;
  timeSpentSeconds: number;
  secondsPerQuestion: number;
}

export interface SubjectResult {
  subject: string;
  marks: number;
  breakdown: Breakdown;
}

export type Outcome = "CORRECT" | "WRONG" | "PARTIAL" | "UNATTEMPTED";

export interface AnswerValue {
  selected?: string[];
  value?: string | number;
}

export interface QuestionResult {
  questionId: number;
  questionKey: string;
  section: string;
  position: number;
  subject: string;
  type: string;
  stem: string;
  myResponse: AnswerValue | null;
  correctAnswer: AnswerValue | null;
  outcome: Outcome;
  marks: number;
  timeSpentSeconds: number;
  solution: string | null;
}

export interface Result {
  attemptId: number;
  testTitle: string;
  status: string;
  submittedAt: string | null;
  liveTestId: number | null;
  marks: number;
  total: Breakdown;
  subjects: SubjectResult[];
  questions: QuestionResult[];
}

export const resultsApi = {
  get: (attemptId: number) => api.get<Result>(`/attempts/${attemptId}/result`),
};
