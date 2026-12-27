import type { AnswerBody, AttemptQuestion, SavedResponse } from "../api/attempts";

export type Answer = string | string[];
export type PaletteStatus = "not-visited" | "not-answered" | "answered" | "marked" | "answered-marked";

export interface QuestionState {
  visited: boolean;
  /** The answer kept with a Save button; only this counts. */
  saved: Answer | null;
  /** What is on screen but not saved yet. */
  draft: Answer | null;
  marked: boolean;
}

export type Session = Record<number, QuestionState>;

const blank: QuestionState = { visited: false, saved: null, draft: null, marked: false };

export const stateOf = (session: Session, id: number): QuestionState => session[id] ?? blank;

export const isEmpty = (answer: Answer | null): boolean =>
  answer === null || (Array.isArray(answer) ? answer.length === 0 : answer.trim() === "");

export function paletteStatus(state: QuestionState): PaletteStatus {
  const answered = !isEmpty(state.saved);
  if (answered && state.marked) return "answered-marked";
  if (state.marked) return "marked";
  if (answered) return "answered";
  return state.visited ? "not-answered" : "not-visited";
}

export const hasUnsavedChange = (state: QuestionState): boolean =>
  JSON.stringify(state.draft ?? null) !== JSON.stringify(state.saved ?? null);

export function sessionFromResponses(responses: SavedResponse[]): Session {
  const session: Session = {};
  for (const r of responses) {
    const saved: Answer | null = r.response?.selected ?? (r.response?.value !== undefined ? String(r.response.value) : null);
    session[r.questionId] = {
      visited: true,
      saved,
      draft: saved,
      marked: r.state.toUpperCase().includes("MARK"),
    };
  }
  return session;
}

export function toAnswerBody(question: AttemptQuestion, state: QuestionState, timeSpentSeconds: number): AnswerBody {
  const answered = !isEmpty(state.saved);
  const status = !state.visited ? "NOT_VISITED"
    : answered && state.marked ? "ANSWERED_MARKED"
    : state.marked ? "MARKED"
    : answered ? "ANSWERED" : "NOT_ANSWERED";
  let response: AnswerBody["response"] = null;
  if (answered) {
    response = question.type.toLowerCase().startsWith("num")
      ? { value: String(state.saved) }
      : { selected: Array.isArray(state.saved) ? state.saved : [String(state.saved)] };
  }
  return { response, state: status, timeSpentSeconds };
}

/** The question the student saved last, so reopening the test lands where they left off. */
export function lastSavedQuestion(responses: SavedResponse[]): number | undefined {
  return [...responses].sort((a, b) => Date.parse(b.savedAt) - Date.parse(a.savedAt))[0]?.questionId;
}

export function visit(session: Session, id: number): Session {
  const state = stateOf(session, id);
  return state.visited ? session : { ...session, [id]: { ...state, visited: true } };
}

export function setDraft(session: Session, id: number, draft: Answer | null): Session {
  return { ...session, [id]: { ...stateOf(session, id), visited: true, draft } };
}

export function save(session: Session, id: number, mark?: boolean): Session {
  const state = stateOf(session, id);
  const saved = isEmpty(state.draft) ? null : state.draft;
  return { ...session, [id]: { ...state, visited: true, saved, draft: saved, marked: mark ?? state.marked } };
}

export function markOnly(session: Session, id: number): Session {
  const state = stateOf(session, id);
  return { ...session, [id]: { ...state, visited: true, marked: true } };
}

export function clear(session: Session, id: number): Session {
  const state = stateOf(session, id);
  return { ...session, [id]: { ...state, visited: true, saved: null, draft: null } };
}

export interface SectionKey {
  key: string;
  subject: string;
  section: string;
}

export const sectionKeyOf = (q: AttemptQuestion) => `${q.subject}|${q.section}`;

export function sectionsOf(questions: AttemptQuestion[]): SectionKey[] {
  const seen = new Map<string, SectionKey>();
  for (const q of questions) {
    const key = sectionKeyOf(q);
    if (!seen.has(key)) seen.set(key, { key, subject: q.subject, section: q.section });
  }
  return [...seen.values()];
}

export type Counts = Record<PaletteStatus, number>;

export function countStatuses(questions: AttemptQuestion[], session: Session): Counts {
  const counts: Counts = { "not-visited": 0, "not-answered": 0, answered: 0, marked: 0, "answered-marked": 0 };
  for (const q of questions) counts[paletteStatus(stateOf(session, q.id))] += 1;
  return counts;
}
