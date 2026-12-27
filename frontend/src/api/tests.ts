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
  sections?: TestSection[];
}

export interface PartialMark {
  when: string;
  marks: number;
}

export interface MarkingScheme {
  correct: number;
  wrong: number;
  unattempted?: number;
  partial?: PartialMark[];
}

export interface TestSection {
  name: string;
  subject: string;
  position: number;
  questionCount: number;
  maxMarks: number;
  markingScheme: MarkingScheme;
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
