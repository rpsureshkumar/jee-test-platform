import { useState } from "react";
import { BookOpenCheck, TrendingUp, TriangleAlert } from "lucide-react";
import { ApiError } from "../api/client";
import type { WeakChapter } from "../api/progress";
import { testsApi } from "../api/tests";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { Select } from "../components/Select";
import { Skeleton } from "../components/Skeleton";
import { Table } from "../components/Table";
import type { Column } from "../components/Table";
import { useToast } from "../components/Toast";
import { chapterLabel } from "../tests/syllabus";
import { ScoreChart, chartPoints } from "./ScoreChart";
import { useProgress } from "./useProgress";

const PRACTISE_QUESTIONS = 10;

interface ProgressPageProps {
  /** Set when an admin views a student; the student's own page leaves it out. */
  studentId?: number;
}

export function ProgressPage({ studentId }: ProgressPageProps) {
  const toast = useToast();
  const [retry, setRetry] = useState(0);
  const [subject, setSubject] = useState("");
  const [practising, setPractising] = useState<string | null>(null);
  const value = useProgress(studentId, retry);
  const ownPage = studentId === undefined;
  const title = ownPage ? "Progress" : "Student progress";

  async function practise(weak: WeakChapter) {
    setPractising(weak.chapter);
    try {
      const test = await testsApi.createChapterTest({
        subject: weak.subject,
        chapters: [weak.chapter],
        questionCount: PRACTISE_QUESTIONS,
        pattern: "MAIN",
      });
      window.location.hash = `#/student/tests/${test.id}`;
    } catch (error) {
      const message = error instanceof ApiError ? (error.body as { message?: string } | undefined)?.message : undefined;
      toast(message ?? "Could not create the practice test. Try again", "error");
    } finally {
      setPractising(null);
    }
  }

  if (value.state === "loading") {
    return (
      <>
        <PageHeader title={title} />
        <Card><Skeleton lines={4} /></Card>
      </>
    );
  }
  if (value.state === "error") {
    return (
      <>
        <PageHeader title={title} />
        <Card>
          <EmptyState
            icon={<TriangleAlert size={24} />}
            title="Progress could not be loaded"
            description="Check your connection and try again."
            action={<Button onClick={() => setRetry(retry + 1)}>Try again</Button>}
          />
        </Card>
      </>
    );
  }

  const { scorePoints, weakChapters, attemptsConsidered } = value.progress;
  if (scorePoints.length === 0) {
    return (
      <>
        <PageHeader title={title} />
        <Card>
          <EmptyState
            icon={<TrendingUp size={24} />}
            title={ownPage ? "Take a test to see your progress" : "No submitted tests yet"}
            description={
              ownPage
                ? "Your scores and weak chapters will appear here after your first test."
                : "Scores and weak chapters appear after the student submits a test."
            }
            action={ownPage ? <a href="#/student/tests">Go to tests</a> : undefined}
          />
        </Card>
      </>
    );
  }

  const subjects = [...new Set(scorePoints.flatMap((p) => p.subjects.map((s) => s.subject)))];
  const options = [{ value: "", label: "All subjects" }, ...subjects.map((s) => ({ value: s, label: s }))];
  const points = chartPoints(scorePoints, subject);

  const columns: Column<WeakChapter>[] = [
    { header: "Chapter", cell: (w) => chapterLabel(w.chapter) },
    { header: "Subject", cell: (w) => w.subject },
    { header: "Accuracy", cell: (w) => `${w.accuracyPercentage}%`, numeric: true },
    { header: "Questions seen", cell: (w) => w.questionsSeen, numeric: true },
  ];
  if (ownPage) {
    columns.push({
      header: "Practise",
      actions: true,
      cell: (w) => (
        <Button
          variant="secondary"
          loading={practising === w.chapter}
          disabled={practising !== null}
          aria-label={`Practise ${chapterLabel(w.chapter)}`}
          onClick={() => void practise(w)}
        >
          Practise
        </Button>
      ),
    });
  }

  return (
    <>
      <PageHeader title={title} description="Your score in each test and the chapters that need work." />
      <Card title="Score per test">
        <div className="chart-filter">
          <Select label="Subject" value={subject} options={options} onChange={(e) => setSubject(e.target.value)} />
        </div>
        {points.length === 0 ? (
          <EmptyState icon={<TrendingUp size={24} />} title="No scores for this subject" description="Choose another subject." />
        ) : (
          <ScoreChart points={points} label={`Score percentage per test${subject ? `, ${subject}` : ""}`} />
        )}
      </Card>
      <Card
        title="Weak chapters"
        description={`Based on your latest ${attemptsConsidered} ${attemptsConsidered === 1 ? "test" : "tests"}.`}
      >
        <Table
          caption="Weak chapters"
          rows={weakChapters}
          rowKey={(w) => `${w.subject}/${w.chapter}`}
          columns={columns}
          empty={{ icon: <BookOpenCheck size={24} />, title: "No weak chapters", description: "Every chapter you have tried is going well." }}
        />
      </Card>
    </>
  );
}
