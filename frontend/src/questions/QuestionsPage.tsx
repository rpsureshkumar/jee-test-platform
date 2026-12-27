import { useEffect, useRef, useState } from "react";
import { BookOpen, Download, Eye } from "lucide-react";
import { Badge } from "../components/Badge";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { Select } from "../components/Select";
import { Skeleton } from "../components/Skeleton";
import { Table } from "../components/Table";
import { useToast } from "../components/Toast";
import { questionsApi } from "../api/questions";
import type { ImportSummary, QuestionFilters } from "../api/questions";
import { ImportDialog } from "./ImportDialog";
import { QuestionPreview } from "./QuestionPreview";
import { useQuestions } from "./useQuestions";

const ANY = (label: string) => ({ value: "", label });

const SUBJECTS = [ANY("All subjects"), ...["Physics", "Chemistry", "Mathematics"].map((s) => ({ value: s, label: s }))];
const TYPES = [
  ANY("All types"),
  { value: "single", label: "Single correct" },
  { value: "multiple", label: "Multiple correct" },
  { value: "numerical", label: "Numerical" },
];
const DIFFICULTIES = [
  ANY("All difficulties"),
  { value: "easy", label: "Easy" },
  { value: "medium", label: "Medium" },
  { value: "hard", label: "Hard" },
];
const EXAMS = [ANY("All exams"), { value: "JEE Main", label: "JEE Main" }, { value: "JEE Advanced", label: "JEE Advanced" }];

const NO_FILTERS: QuestionFilters = { subject: "", chapter: "", type: "", difficulty: "", exam: "" };

const TYPE_LABELS: Record<string, string> = { single: "Single correct", multiple: "Multiple correct", numerical: "Numerical" };

// Turns simple LaTeX into readable plain text for the list excerpt.
function excerpt(stem: string): string {
  let t = stem;
  for (let i = 0; i < 3; i++) {
    t = t
      .replace(/\\[dt]?frac\{([^{}]*)\}\{([^{}]*)\}/g, "($1)/($2)")
      .replace(/\\sqrt\{([^{}]*)\}/g, "√($1)")
      .replace(/\\(?:ce|text|mathrm|mathbf|vec|hat|bar)\{([^{}]*)\}/g, "$1");
  }
  const plain = t
    .replace(/\\(?:cdot|times)/g, "×")
    .replace(/\\(?:left|right|,|;|!)/g, "")
    .replace(/\\([a-zA-Z]+)/g, "$1")
    .replace(/[$*{}\\]/g, "")
    .replace(/\s+/g, " ")
    .trim();
  return plain.length > 140 ? `${plain.slice(0, 140)}…` : plain;
}

export function QuestionsPage() {
  const toast = useToast();
  const [filters, setFilters] = useState<QuestionFilters>(NO_FILTERS);
  const [page, setPage] = useState(1);
  const [selected, setSelected] = useState<number | null>(null);
  const [importing, setImporting] = useState(false);
  const [summary, setSummary] = useState<ImportSummary | null>(null);
  const { data, failed, reload } = useQuestions(filters, page);
  const previewRef = useRef<HTMLDivElement>(null);

  // On narrow screens the preview sits below the list, so bring it into view.
  useEffect(() => {
    if (selected === null) return;
    previewRef.current?.scrollIntoView?.({ block: "start" });
    previewRef.current?.focus({ preventScroll: true });
  }, [selected]);

  function change(name: keyof QuestionFilters, value: string) {
    setFilters((current) => ({ ...current, [name]: value, ...(name === "subject" ? { chapter: "" } : {}) }));
    setPage(1);
  }

  async function runImport() {
    setImporting(true);
    try {
      const result = await questionsApi.importAll();
      setSummary(result);
      toast(result.failed > 0 ? `Import finished with ${result.failed} failed` : "Import finished");
      reload();
    } catch {
      toast("Could not import the questions. Try again.", "error");
    } finally {
      setImporting(false);
    }
  }

  const chapters = (data?.chapterCounts ?? []).filter((c) => !filters.subject || c.subject === filters.subject);
  const chapterOptions = [
    ANY("All chapters"),
    ...chapters.map((c) => ({ value: c.chapter, label: `${c.chapter} (${c.count})` })),
  ];
  const pages = data ? Math.max(1, Math.ceil(data.total / data.pageSize)) : 1;

  let body;
  if (failed) {
    body = (
      <EmptyState
        icon={<BookOpen size={24} />}
        title="Questions could not be loaded"
        description="Check your connection and try again."
        action={<Button onClick={reload}>Try again</Button>}
      />
    );
  } else if (data === null) {
    body = <Skeleton lines={6} />;
  } else {
    body = (
      <>
        <Table
          caption="Questions"
          compact
          rows={data.questions}
          rowKey={(q) => String(q.id)}
          empty={{
            icon: <BookOpen size={24} />,
            title: "No questions found",
            description: "Change the filters, or import the question files.",
          }}
          columns={[
            {
              header: "Question",
              cell: (q) => (
                <div className="question-cell">
                  <span className="question-id">{q.questionId}</span>
                  <span className="question-excerpt">{excerpt(q.stem)}</span>
                  <small>{q.subject} · {q.chapter} · {TYPE_LABELS[q.type] ?? q.type}</small>
                </div>
              ),
            },
            { header: "Difficulty", cell: (q) => <Badge tone={q.difficulty === "hard" ? "danger" : q.difficulty === "medium" ? "warning" : "success"}>{q.difficulty}</Badge> },
            {
              header: "Actions",
              actions: true,
              cell: (q) => (
                <Button variant="ghost" aria-label={`Preview ${q.questionId}`} title="Preview" icon={<Eye size={16} aria-hidden="true" />} onClick={() => setSelected(q.id)} />
              ),
            },
          ]}
        />
        <nav className="pagination" aria-label="Pages">
          <span>Page {data.page} of {pages} · {data.total} questions</span>
          <div className="row-actions">
            <Button disabled={page <= 1} onClick={() => setPage(page - 1)}>Previous</Button>
            <Button disabled={page >= pages} onClick={() => setPage(page + 1)}>Next</Button>
          </div>
        </nav>
      </>
    );
  }

  return (
    <>
      <PageHeader
        title="Questions"
        description="Browse the question bank and check how each question reads."
        actions={<Button variant="primary" loading={importing} icon={<Download size={16} aria-hidden="true" />} onClick={() => void runImport()}>Import questions</Button>}
      />
      <Card>
        <div className="filter-grid">
          <Select label="Subject" options={SUBJECTS} value={filters.subject} onChange={(e) => change("subject", e.target.value)} />
          <Select label="Chapter" options={chapterOptions} value={filters.chapter} onChange={(e) => change("chapter", e.target.value)} />
          <Select label="Type" options={TYPES} value={filters.type} onChange={(e) => change("type", e.target.value)} />
          <Select label="Difficulty" options={DIFFICULTIES} value={filters.difficulty} onChange={(e) => change("difficulty", e.target.value)} />
          <Select label="Exam" options={EXAMS} value={filters.exam} onChange={(e) => change("exam", e.target.value)} />
        </div>
      </Card>
      <div className="questions-layout">
        <Card>
          {body}
        </Card>
        <div className="question-preview-pane" ref={previewRef} tabIndex={-1} aria-label="Question preview">
          <Card title="Preview">
            {selected === null ? (
              <EmptyState icon={<Eye size={24} />} title="No question selected" description="Choose Preview on a question to read it here." />
            ) : (
              <QuestionPreview id={selected} />
            )}
          </Card>
        </div>
      </div>
      {summary && <ImportDialog summary={summary} onClose={() => setSummary(null)} />}
    </>
  );
}
