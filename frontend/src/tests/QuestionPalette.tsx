import type { AttemptQuestion } from "../api/attempts";
import { countStatuses, paletteStatus, stateOf } from "./testSession";
import type { PaletteStatus, Session } from "./testSession";

export const LEGEND: { status: PaletteStatus; label: string }[] = [
  { status: "not-visited", label: "Not visited" },
  { status: "not-answered", label: "Not answered" },
  { status: "answered", label: "Answered" },
  { status: "marked", label: "Marked for review" },
  { status: "answered-marked", label: "Answered and marked for review" },
];

interface QuestionPaletteProps {
  /** Every question of the test, for the legend counts. */
  all: AttemptQuestion[];
  /** The questions of the current section, shown as buttons. */
  shown: AttemptQuestion[];
  session: Session;
  currentId: number;
  onSelect: (question: AttemptQuestion) => void;
}

export function QuestionPalette({ all, shown, session, currentId, onSelect }: QuestionPaletteProps) {
  const counts = countStatuses(all, session);
  return (
    <div className="palette">
      <ul className="palette-grid" aria-label="Questions in this section">
        {shown.map((q) => {
          const status = paletteStatus(stateOf(session, q.id));
          const label = LEGEND.find((l) => l.status === status)!.label;
          return (
            <li key={q.id}>
              <button
                type="button"
                className={`nta-chip ${status}${q.id === currentId ? " current" : ""}`}
                aria-label={`Question ${q.position}, ${label}`}
                aria-current={q.id === currentId ? "true" : undefined}
                onClick={() => onSelect(q)}
              >
                {q.position}
              </button>
            </li>
          );
        })}
      </ul>
      <ul className="palette-legend" aria-label="Legend">
        {LEGEND.map((item) => (
          <li key={item.status}>
            <span className={`nta-chip ${item.status}`} aria-hidden="true" />
            <span>{item.label}</span>
            <strong>{counts[item.status]}</strong>
          </li>
        ))}
      </ul>
    </div>
  );
}
