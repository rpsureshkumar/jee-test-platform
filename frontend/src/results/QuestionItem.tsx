import { Badge } from "../components/Badge";
import { RichText } from "../components/RichText";
import type { Outcome, QuestionResult } from "../api/results";
import { formatDuration, formatResponse } from "./format";

const TONE = { CORRECT: "success", WRONG: "danger", PARTIAL: "warning", UNATTEMPTED: "neutral" } as const;

export const OUTCOME_LABEL: Record<Outcome, string> = {
  CORRECT: "Correct",
  WRONG: "Wrong",
  PARTIAL: "Partly correct",
  UNATTEMPTED: "Not attempted",
};

function Answer({ label, value }: { label: string; value: string }) {
  return (
    <div className="result-answer">
      <strong>{label}</strong>
      {value ? <RichText text={value} /> : <p>None</p>}
    </div>
  );
}

export function QuestionItem({ q }: { q: QuestionResult }) {
  return (
    <details className="result-question">
      <summary>
        <span>
          Q{q.position} · {q.subject}
        </span>
        <Badge tone={TONE[q.outcome]}>{OUTCOME_LABEL[q.outcome]}</Badge>
        <span>{q.marks > 0 ? `+${q.marks}` : q.marks}</span>
      </summary>
      <div className="result-question-body">
        <RichText text={q.stem} />
        <Answer label="Your answer" value={formatResponse(q.myResponse)} />
        <Answer label="Correct answer" value={formatResponse(q.correctAnswer)} />
        <p>Time spent: {formatDuration(q.timeSpentSeconds)}</p>
        <h4>Solution</h4>
        {q.solution ? <RichText text={q.solution} /> : <p>No solution is available for this question.</p>}
      </div>
    </details>
  );
}
