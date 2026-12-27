import { api } from "./client";

export type ExamPattern = "MAIN" | "ADVANCED";

export interface TestSummary {
  id: number;
  kind: "FULL_PAPER" | "CHAPTER";
  examPattern: ExamPattern;
  title: string;
  durationMinutes: number;
  questionCount: number;
  totalMarks: number;
}

export interface ChapterTestRequest {
  subject: string;
  chapters: string[];
  questionCount: number;
  pattern: ExamPattern;
}

export interface ChapterTest {
  id: number;
  title: string;
  durationMinutes: number;
  questionCount: number;
}

export const testsApi = {
  fullPapers: () => api.get<TestSummary[]>("/tests?kind=FULL_PAPER"),
  createChapterTest: (request: ChapterTestRequest) => api.post<ChapterTest>("/tests/chapter", request),
};
