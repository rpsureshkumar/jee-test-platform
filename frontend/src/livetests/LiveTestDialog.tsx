import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { Button } from "../components/Button";
import { Dialog } from "../components/Dialog";
import { Select } from "../components/Select";
import { TextField } from "../components/TextField";
import { ApiError } from "../api/client";
import { liveTestsApi } from "../api/liveTests";
import type { LiveTest } from "../api/liveTests";
import { testsApi } from "../api/tests";
import type { TestSummary } from "../api/tests";
import { toApiTime, toLocalInput } from "./times";

const FALLBACK = "Something went wrong. Try again.";
const PAST_START = "Start time must be in the future";

type Field = "testId" | "title" | "startTime" | "endTime";
type Errors = Partial<Record<Field | "general", string>>;

function sentence(message: string): string {
  return message.charAt(0).toUpperCase() + message.slice(1);
}

// The API sends full sentences; place each one next to the field it is about.
function placeError(error: unknown): Errors {
  const message = error instanceof ApiError ? (error.body as { message?: string } | undefined)?.message : undefined;
  if (!message) return { general: FALLBACK };
  const text = message.replace(/^The /, "");
  if (/start time must be in the future/i.test(text)) return { startTime: PAST_START };
  if (/^start time/i.test(text)) return { startTime: sentence(text) };
  if (/^end time|^window/i.test(text)) return { endTime: sentence(text) };
  if (/^title/i.test(text)) return { title: sentence(text) };
  if (/^test/i.test(text)) return { testId: sentence(text) };
  return { general: message };
}

interface Props {
  liveTest: LiveTest | null;
  onClose: () => void;
  onSaved: (liveTest: LiveTest) => void;
}

/** Schedule form when `liveTest` is null, edit form otherwise. Mount it only while open so the fields start fresh. */
export function LiveTestDialog({ liveTest, onClose, onSaved }: Props) {
  const [papers, setPapers] = useState<TestSummary[] | null>(null);
  const [papersFailed, setPapersFailed] = useState(false);
  const [testId, setTestId] = useState(liveTest ? String(liveTest.testId) : "");
  const [saving, setSaving] = useState(false);
  const [errors, setErrors] = useState<Errors>({});

  useEffect(() => {
    let active = true;
    testsApi.fullPapers().then(
      (rows) => active && setPapers(rows),
      () => active && setPapersFailed(true),
    );
    return () => {
      active = false;
    };
  }, []);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) return;
    const data = new FormData(event.currentTarget);
    const text = (name: string) => String(data.get(name) ?? "").trim();
    const found: Errors = {};
    if (!testId) found.testId = "Choose a test";
    if (!text("title")) found.title = "Title is required";
    if (!text("startTime")) found.startTime = "Start time is required";
    else if (new Date(toApiTime(text("startTime"))).getTime() <= Date.now()) found.startTime = PAST_START;
    if (!text("endTime")) found.endTime = "End time is required";
    else if (text("startTime") && text("endTime") <= text("startTime")) found.endTime = "End time must be after the start time";
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    const input = {
      testId: Number(testId),
      title: text("title"),
      startTime: toApiTime(text("startTime")),
      endTime: toApiTime(text("endTime")),
    };
    setSaving(true);
    try {
      onSaved(liveTest ? await liveTestsApi.update(liveTest.id, input) : await liveTestsApi.schedule(input));
    } catch (error) {
      setErrors(placeError(error));
      setSaving(false);
    }
  }

  const options = [
    { value: "", label: papers === null && !papersFailed ? "Loading tests" : "Choose a test" },
    ...(papers ?? []).map((p) => ({ value: String(p.id), label: `${p.title} (${p.durationMinutes} min)` })),
  ];
  if (liveTest && !options.some((o) => o.value === String(liveTest.testId))) {
    options.push({ value: String(liveTest.testId), label: liveTest.title });
  }

  return (
    <Dialog
      open
      title={liveTest ? "Edit live test" : "Schedule live test"}
      onClose={onClose}
      actions={
        <>
          <Button onClick={onClose} disabled={saving}>Cancel</Button>
          <Button variant="primary" type="submit" form="live-test-form" loading={saving}>
            {liveTest ? "Save changes" : "Schedule"}
          </Button>
        </>
      }
    >
      <form id="live-test-form" onSubmit={submit} noValidate className="form-stack">
        {errors.general && <p role="alert" className="field-error">{errors.general}</p>}
        {papersFailed && <p role="alert" className="field-error">Tests could not be loaded. Close this form and try again.</p>}
        <Select label="Test" name="testId" value={testId} onChange={(e) => setTestId(e.target.value)} options={options} error={errors.testId} required />
        <TextField label="Title" name="title" defaultValue={liveTest?.title} error={errors.title} maxLength={200} required />
        <TextField label="Start time" name="startTime" type="datetime-local" defaultValue={liveTest ? toLocalInput(liveTest.startTime) : undefined} help="India time" error={errors.startTime} required />
        <TextField label="End time" name="endTime" type="datetime-local" defaultValue={liveTest ? toLocalInput(liveTest.endTime) : undefined} help="India time" error={errors.endTime} required />
      </form>
    </Dialog>
  );
}
