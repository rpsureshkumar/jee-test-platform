import { useState } from "react";
import { ListChecks, TriangleAlert } from "lucide-react";
import { ApiError } from "../api/client";
import { attemptsApi } from "../api/attempts";
import type { Attempt } from "../api/attempts";
import type { TestSection } from "../api/tests";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { Countdown } from "../components/Countdown";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { Skeleton } from "../components/Skeleton";
import { Table } from "../components/Table";
import type { Column } from "../components/Table";
import { useToast } from "../components/Toast";
import { usePapers } from "./usePapers";

const CONSENT_MESSAGE = "Your parent's consent is needed before your first test";

const LEGEND = [
  { className: "not-visited", label: "Not visited" },
  { className: "not-answered", label: "Not answered" },
  { className: "answered", label: "Answered" },
  { className: "marked", label: "Marked for review, not answered" },
  { className: "answered-marked", label: "Answered and marked for review (counted in the score)" },
];

const signed = (n: number) => (n > 0 ? `+${n}` : n < 0 ? `−${Math.abs(n)}` : "0");

const columns: Column<TestSection>[] = [
  { header: "Section", cell: (s) => (s.subject ? `${s.subject}: ${s.name}` : s.name) },
  { header: "Questions", cell: (s) => String(s.questionCount), numeric: true },
  { header: "Marks for a correct answer", cell: (s) => signed(s.markingScheme.correct), numeric: true },
  { header: "Marks for a wrong answer", cell: (s) => signed(s.markingScheme.wrong), numeric: true },
  {
    header: "Partial marks",
    cell: (s) =>
      s.markingScheme.partial?.length
        ? s.markingScheme.partial.map((p) => `${signed(p.marks)} when ${p.when}`).join("; ")
        : "None",
  },
];

function isConsentError(error: unknown): boolean {
  return error instanceof ApiError && error.status === 403;
}

export function InstructionsPage({ testId }: { testId: number }) {
  const { state, reload } = usePapers();
  const toast = useToast();
  const [agreed, setAgreed] = useState(false);
  const [starting, setStarting] = useState(false);
  const [consentError, setConsentError] = useState(false);
  const [attempt, setAttempt] = useState<Attempt | null>(null);

  async function start() {
    setStarting(true);
    setConsentError(false);
    try {
      const started = await attemptsApi.start(testId);
      setAttempt(started);
      window.location.hash = `#/student/tests/${testId}/attempt/${started.id}`;
      toast("Your test has started");
    } catch (error) {
      if (isConsentError(error)) setConsentError(true);
      else toast("Could not start the test. Try again", "error");
    } finally {
      setStarting(false);
    }
  }

  if (state.status === "loading") return <Skeleton />;
  const paper = state.status === "ready" ? state.papers.find((p) => p.id === testId) : undefined;
  if (!paper) {
    const failed = state.status === "error";
    return (
      <Card>
        <EmptyState
          icon={<TriangleAlert size={24} />}
          title={failed ? "Could not load the instructions" : "This paper was not found"}
          description={failed ? "Check your connection and try again." : "Choose a paper from the list."}
          action={failed ? <Button onClick={reload}>Try again</Button> : <a href="#/student/tests">Back to tests</a>}
        />
      </Card>
    );
  }

  return (
    <>
      <PageHeader title={paper.title} description="Read the instructions before you start." />
      <Card title="Before you begin">
        <p>
          Duration: <strong>{paper.durationMinutes} minutes</strong>. Questions: <strong>{paper.questionCount}</strong>.
          Total marks: <strong>{paper.totalMarks}</strong>.
        </p>
      </Card>
      <Card title="Sections and marking">
        <Table
          caption="Sections and marking scheme"
          columns={columns}
          rows={paper.sections ?? []}
          rowKey={(s) => String(s.position)}
          empty={{ icon: <ListChecks size={24} />, title: "No sections yet", description: "This paper has no sections." }}
        />
        <p>An unanswered question scores 0.</p>
      </Card>
      <Card title="Question palette">
        <ul className="palette-legend">
          {LEGEND.map((item) => (
            <li key={item.className}>
              <span className={`nta-chip ${item.className}`} aria-hidden="true" />
              {item.label}
            </li>
          ))}
        </ul>
      </Card>
      <Card title="Declaration">
        {attempt ? (
          <p>
            Your test is running. Time left: <Countdown endsAt={Date.parse(attempt.endsAt)} />
          </p>
        ) : (
          <div className="declaration">
            <label className="check-row">
              <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} />
              I have read the instructions and I will take this test on my own, without help.
            </label>
            {consentError && <p role="alert" className="field-error">{CONSENT_MESSAGE}</p>}
            <Button variant="primary" disabled={!agreed} loading={starting} onClick={start}>
              Start test
            </Button>
          </div>
        )}
      </Card>
    </>
  );
}
