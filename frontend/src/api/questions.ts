import { api } from "./client";

export interface QuestionSummary {
  id: number;
  questionId: string;
  exam: string;
  year: number | null;
  subject: string;
  chapter: string;
  topic: string;
  difficulty: string;
  type: string;
  status: string;
  stem: string;
}

export interface ChapterCount {
  subject: string;
  chapter: string;
  count: number;
}

export interface QuestionPage {
  questions: QuestionSummary[];
  page: number;
  pageSize: number;
  total: number;
  chapterCounts: ChapterCount[];
}

export interface QuestionOption {
  key: string;
  text: string;
}

export interface QuestionAnswer {
  accepted: (string[] | number)[];
  range: { min: number; max: number } | null;
  integer: boolean;
  keyText: string | null;
}

export interface QuestionMedia {
  url: string;
  altText: string;
}

export interface QuestionDetail extends QuestionSummary {
  paper: number | null;
  number: number | null;
  options: QuestionOption[] | null;
  answer: QuestionAnswer;
  solution: string;
  media: QuestionMedia[];
}

export interface ImportIssue {
  file: string;
  reason: string;
}

export interface ImportSummary {
  imported: number;
  unchanged: number;
  skipped: number;
  failed: number;
  skippedFiles: ImportIssue[];
  failures: ImportIssue[];
}

export interface QuestionFilters {
  subject: string;
  chapter: string;
  type: string;
  difficulty: string;
  exam: string;
}

export const questionsApi = {
  list: (filters: QuestionFilters, page: number) => {
    const params = new URLSearchParams({ page: String(page) });
    for (const [name, value] of Object.entries(filters)) if (value) params.set(name, value);
    return api.get<QuestionPage>(`/admin/questions?${params}`);
  },
  detail: (id: number) => api.get<QuestionDetail>(`/admin/questions/${id}`),
  importAll: () => api.post<ImportSummary>("/admin/questions/import"),
};
