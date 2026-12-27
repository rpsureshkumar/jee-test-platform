import { ClipboardList, TriangleAlert } from "lucide-react";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { Skeleton } from "../components/Skeleton";
import { Table } from "../components/Table";
import type { Column } from "../components/Table";
import type { TestSummary } from "../api/tests";
import { ChapterTestForm } from "./ChapterTestForm";
import { usePapers } from "./usePapers";

const columns: Column<TestSummary>[] = [
  { header: "Paper", cell: (p) => p.title },
  { header: "Exam", cell: (p) => (p.examPattern === "ADVANCED" ? "JEE Advanced" : "JEE Main") },
  { header: "Duration", cell: (p) => `${p.durationMinutes} min`, numeric: true },
  { header: "Total marks", cell: (p) => String(p.totalMarks), numeric: true },
  { header: "Instructions", cell: (p) => <a href={`#/student/tests/${p.id}`}>Open {p.title}</a>, actions: true },
];

// Newest papers first: titles carry the exam and year, so a reverse title sort groups by exam then year.
function ordered(papers: TestSummary[]): TestSummary[] {
  return [...papers].sort(
    (a, b) => a.examPattern.localeCompare(b.examPattern) || b.title.localeCompare(a.title, undefined, { numeric: true }),
  );
}

export function TestsPage() {
  const { state, reload } = usePapers();

  return (
    <>
      <PageHeader title="Tests" description="Take a full paper or build a test from the chapters you choose." />
      <Card title="Full papers">
        {state.status === "loading" && <Skeleton />}
        {state.status === "error" && (
          <EmptyState
            icon={<TriangleAlert size={24} />}
            title="Could not load the papers"
            description="Check your connection and try again."
            action={<Button onClick={reload}>Try again</Button>}
          />
        )}
        {state.status === "ready" && (
          <Table
            caption="Full papers"
            columns={columns}
            rows={ordered(state.papers)}
            rowKey={(p) => String(p.id)}
            empty={{
              icon: <ClipboardList size={24} />,
              title: "No papers yet",
              description: "Full papers appear here once they are approved.",
            }}
          />
        )}
      </Card>
      <ChapterTestForm onCreated={() => undefined} />
    </>
  );
}
