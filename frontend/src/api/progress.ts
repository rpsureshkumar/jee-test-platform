import { api } from "./client";

export interface SubjectScorePoint {
  subject: string;
  marks: number;
  maxMarks: number;
  percentage: number;
}

export interface ScorePoint {
  attemptId: number;
  testId: number;
  testTitle: string;
  submittedAt: string;
  marks: number;
  maxMarks: number;
  percentage: number;
  subjects: SubjectScorePoint[];
}

export interface WeakChapter {
  subject: string;
  chapter: string;
  questionsSeen: number;
  correctCount: number;
  accuracyPercentage: number;
}

export interface Progress {
  studentId: number;
  scorePoints: ScorePoint[];
  weakChapters: WeakChapter[];
  attemptsConsidered: number;
}

export const progressApi = {
  mine: () => api.get<Progress>("/students/me/progress"),
  forStudent: (studentId: number) => api.get<Progress>(`/admin/students/${studentId}/progress`),
};
