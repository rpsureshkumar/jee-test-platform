import { useState } from "react";
import { ClipboardCheck, Clock, TriangleAlert } from "lucide-react";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { Skeleton } from "../components/Skeleton";
import { Table } from "../components/Table";
import type { Column } from "../components/Table";
import type { Outcome, SubjectResult } from "../api/results";
import { OUTCOME_LABEL, QuestionItem } from "./QuestionItem";
import { formatDuration } from "./format";
import { useResult } from "./useResult";

type Filter = "ALL" | Outcome;
const FILTERS: Filter[] = ["ALL", "CORRECT", "WRONG", "UNATTEMPTED"];

const COLUMNS: Column<SubjectResult>[] = [
  { header: "Subject", cell: (s) => s.subject },
  { header: "Score", cell: (s) => s.marks, numeric: true },
  { header: "Correct", cell: (s) => s.breakdown.correct, numeric: true },
  { header: "Wrong", cell: (s) => s.breakdown.wrong, numeric: true },
  { header: "Not attempted", cell: (s) => s.breakdown.unattempted, numeric: true },
  { header: "Accuracy", cell: (s) => `${s.breakdown.accuracy}%`, numeric: true },
  { header: "Time spent", cell: (s) => formatDuration(s.breakdown.timeSpentSeconds), numeric: true },
];

export function ResultPage({ attemptId }: { attemptId: number }) {
  const [retry, setRetry] = useState(0);
  const [filter, setFilter] = useState<Filter>("ALL");
  const value = useResult(attemptId, retry);

  if (value.state === "loading") {
    return (
      <>
        <PageHeader title="Result" />
        <Card><Skeleton /></Card>
      </>
    );
  }
  if (value.state === "held") {
    return (
      <>
        <PageHeader title="Result" />
        <Card>
          <EmptyState
            icon={<Clock size={24} />}
            title={value.message}
            description="Come back then to see your score and solutions."
            action={<a href="#/student/tests">Back to tests</a>}
          />
        </Card>
      </>
    );
  }
  if (value.state === "error") {
    return (
      <>
        <PageHeader title="Result" />
        <Card>
          <EmptyState
            icon={<TriangleAlert size={24} />}
            title="Result not available"
            description={value.message}
            action={<Button onClick={() => setRetry(retry + 1)}>Try again</Button>}
          />
        </Card>
      </>
    );
  }

  const { result } = value;
  const shown = result.questions.filter((q) => filter === "ALL" || q.outcome === filter);
  const t = result.total;
  return (
    <>
      <PageHeader
        title={result.testTitle}
        description="Your result"
        actions={
          result.liveTestId != null ? (
            <a className="btn btn-secondary" href={`#/student/leaderboard/${result.liveTestId}`}>View leaderboard</a>
          ) : undefined
        }
      />
      <Card title="Total score">
        <p className="stat-value">
          <span className="visually-hidden">Total score </span>
          {result.marks}
        </p>
        <p className="stat-note">
          {t.correct} correct · {t.wrong} wrong · {t.unattempted} not attempted · accuracy {t.accuracy}% · time
          spent {formatDuration(t.timeSpentSeconds)}
        </p>
      </Card>
      <Card title="Score by subject">
        <Table
          caption="Score by subject"
          columns={COLUMNS}
          rows={result.subjects}
          rowKey={(s) => s.subject}
          empty={{ icon: <ClipboardCheck size={24} />, title: "No subjects", description: "This test has no questions." }}
        />
      </Card>
      <Card title="Questions">
        <div className="result-filters" role="group" aria-label="Filter questions">
          {FILTERS.map((f) => (
            <Button
              key={f}
              variant={filter === f ? "primary" : "secondary"}
              aria-pressed={filter === f}
              onClick={() => setFilter(f)}
            >
              {f === "ALL" ? "All" : OUTCOME_LABEL[f]}
            </Button>
          ))}
        </div>
        {shown.length === 0 ? (
          <EmptyState icon={<ClipboardCheck size={24} />} title="No questions here" description="No questions match this filter." />
        ) : (
          shown.map((q) => <QuestionItem key={q.questionId} q={q} />)
        )}
      </Card>
    </>
  );
}
