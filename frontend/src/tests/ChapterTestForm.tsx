import { useState } from "react";
import type { FormEvent } from "react";
import { ApiError } from "../api/client";
import { testsApi } from "../api/tests";
import type { ExamPattern } from "../api/tests";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { Select } from "../components/Select";
import { useToast } from "../components/Toast";
import { SYLLABUS, chapterLabel } from "./syllabus";

const MAX_CHAPTERS = 5;
const SUBJECTS = Object.keys(SYLLABUS).map((s) => ({ value: s, label: s }));
const COUNTS = [10, 20, 30].map((n) => ({ value: String(n), label: `${n} questions` }));
const PATTERNS = [
  { value: "MAIN", label: "JEE Main" },
  { value: "ADVANCED", label: "JEE Advanced" },
];

interface ChapterTestFormProps {
  onCreated: () => void;
}

export function ChapterTestForm({ onCreated }: ChapterTestFormProps) {
  const toast = useToast();
  const [subject, setSubject] = useState(SUBJECTS[0].value);
  const [chapters, setChapters] = useState<string[]>([]);
  const [count, setCount] = useState("10");
  const [pattern, setPattern] = useState<ExamPattern>("MAIN");
  const [saving, setSaving] = useState(false);
  const [chapterError, setChapterError] = useState<string>();
  const [countError, setCountError] = useState<string>();

  function toggle(chapter: string) {
    setChapterError(undefined);
    setChapters((current) =>
      current.includes(chapter) ? current.filter((c) => c !== chapter) : [...current, chapter],
    );
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    setCountError(undefined);
    if (chapters.length === 0) {
      setChapterError("Choose at least one chapter");
      return;
    }
    setSaving(true);
    try {
      await testsApi.createChapterTest({ subject, chapters, questionCount: Number(count), pattern });
      toast("Chapter test created");
      setChapters([]);
      onCreated();
    } catch (error) {
      const message = error instanceof ApiError ? (error.body as { message?: string } | undefined)?.message : undefined;
      if (error instanceof ApiError && error.status === 422 && message) setCountError(message);
      else if (error instanceof ApiError && error.status === 400 && message) setChapterError(message);
      else toast(message ?? "Could not create the test. Try again", "error");
    } finally {
      setSaving(false);
    }
  }

  return (
    <Card title="Chapter test" description={`Practise up to ${MAX_CHAPTERS} chapters of one subject.`}>
      <form className="form-stack" onSubmit={submit} noValidate>
        <Select
          label="Subject"
          value={subject}
          options={SUBJECTS}
          onChange={(e) => {
            setSubject(e.target.value);
            setChapters([]);
            setChapterError(undefined);
          }}
        />
        <fieldset className="chapter-picker" aria-describedby={chapterError ? "chapter-error" : undefined}>
          <legend>Chapters</legend>
          <div className="chapter-list">
            {SYLLABUS[subject].map((chapter) => (
              <label key={chapter} className="check-option">
                <input
                  type="checkbox"
                  checked={chapters.includes(chapter)}
                  disabled={!chapters.includes(chapter) && chapters.length >= MAX_CHAPTERS}
                  onChange={() => toggle(chapter)}
                />
                {chapterLabel(chapter)}
              </label>
            ))}
          </div>
          <p className="field-help">{chapters.length} of {MAX_CHAPTERS} chapters chosen</p>
          {chapterError && <p id="chapter-error" className="field-error" role="alert">{chapterError}</p>}
        </fieldset>
        <Select
          label="Number of questions"
          value={count}
          options={COUNTS}
          error={countError}
          onChange={(e) => {
            setCount(e.target.value);
            setCountError(undefined);
          }}
        />
        <Select
          label="Pattern"
          value={pattern}
          options={PATTERNS}
          onChange={(e) => setPattern(e.target.value as ExamPattern)}
        />
        <div>
          <Button type="submit" variant="primary" loading={saving}>Create test</Button>
        </div>
      </form>
    </Card>
  );
}
