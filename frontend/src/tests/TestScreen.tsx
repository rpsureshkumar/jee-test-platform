import { useCallback, useEffect, useMemo, useState } from "react";
import { ListChecks, TriangleAlert } from "lucide-react";
import { attemptsApi } from "../api/attempts";
import type { AttemptDetail, AttemptQuestion } from "../api/attempts";
import { Button } from "../components/Button";
import { Countdown } from "../components/Countdown";
import { Dialog } from "../components/Dialog";
import { EmptyState } from "../components/EmptyState";
import { RichText } from "../components/RichText";
import { Skeleton } from "../components/Skeleton";
import { useToast } from "../components/Toast";
import { AnswerInput } from "./AnswerInput";
import { QuestionPalette } from "./QuestionPalette";
import * as s from "./testSession";
import type { Session } from "./testSession";

function useAttempt(attemptId: number) {
  const [attempt, setAttempt] = useState<AttemptDetail | null>(null);
  const [failed, setFailed] = useState(false);
  const [reloads, setReloads] = useState(0);

  useEffect(() => {
    let active = true;
    setFailed(false);
    attemptsApi.get(attemptId).then(
      (result) => active && setAttempt(result),
      () => active && setFailed(true),
    );
    return () => {
      active = false;
    };
  }, [attemptId, reloads]);

  return { attempt, failed, reload: () => setReloads((n) => n + 1) };
}

function SectionSummary({ questions, session }: { questions: AttemptQuestion[]; session: Session }) {
  const sections = s.sectionsOf(questions);
  return (
    <table className="summary-table">
      <caption>Your answers by section</caption>
      <thead>
        <tr>
          <th scope="col">Section</th>
          <th scope="col">Answered</th>
          <th scope="col">Not answered</th>
          <th scope="col">Marked for review</th>
          <th scope="col">Not visited</th>
        </tr>
      </thead>
      <tbody>
        {sections.map((sec) => {
          const c = s.countStatuses(questions.filter((q) => s.sectionKeyOf(q) === sec.key), session);
          return (
            <tr key={sec.key}>
              <th scope="row">{sec.subject}: {sec.section}</th>
              <td>{c.answered + c["answered-marked"]}</td>
              <td>{c["not-answered"]}</td>
              <td>{c.marked + c["answered-marked"]}</td>
              <td>{c["not-visited"]}</td>
            </tr>
          );
        })}
      </tbody>
    </table>
  );
}

function Test({ attempt, candidateName }: { attempt: AttemptDetail; candidateName: string }) {
  const toast = useToast();
  const questions = [...attempt.questions].sort((a, b) => a.position - b.position);
  const sections = s.sectionsOf(questions);
  const [session, setSession] = useState<Session>(() => s.sessionFromResponses(attempt.responses));
  const [currentId, setCurrentId] = useState(() => questions[0]?.id ?? 0);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  // The deadline is measured against the server clock, so a wrong clock on the device does not change the time left.
  const endsAtLocal = useMemo(() => Date.now() + (Date.parse(attempt.endsAt) - Date.parse(attempt.serverNow)), [attempt.endsAt, attempt.serverNow]);

  const current = questions.find((q) => q.id === currentId);
  const subjects = [...new Set(sections.map((x) => x.subject))];

  useEffect(() => {
    if (current) setSession((prev) => s.visit(prev, current.id));
  }, [current]);

  function closeSummary() {
    setConfirming(false);
    setSubmitError(null);
  }

  function confirmSubmit() {
    setSubmitting(true);
    setSubmitError(null);
    attemptsApi.submit(attempt.id).then(
      () => {
        setConfirming(false);
        setSubmitted(true);
        window.location.hash = `#/student/results/${attempt.id}`;
      },
      () => setSubmitError("Could not submit. Check your connection and try again."),
    ).finally(() => setSubmitting(false));
  }

  const onExpire = useCallback(() => setSubmitted(true), []);

  if (!current) {
    return <EmptyState icon={<ListChecks size={24} />} title="This test has no questions" description="Ask your teacher to check the paper." />;
  }

  const state = s.stateOf(session, current.id);
  const currentSection = s.sectionKeyOf(current);
  const inSection = questions.filter((q) => s.sectionKeyOf(q) === currentSection);
  const index = questions.indexOf(current);

  function go(target: AttemptQuestion | undefined, warn = true) {
    if (!target) return;
    if (warn && s.hasUnsavedChange(state)) toast(`Question ${current!.position} has a change that is not saved`, "error");
    setCurrentId(target.id);
    setPaletteOpen(false);
  }
  const next = (warn = true) => go(questions[index + 1], warn);
  const update = (fn: (prev: Session) => Session) => setSession(fn);

  if (submitted) {
    return (
      <main className="test-done">
        <EmptyState icon={<ListChecks size={24} />} title="Your test is submitted" description="You have finished this test." action={<a href="#/student/tests">Back to tests</a>} />
      </main>
    );
  }

  return (
    <div className="test-screen">
      <header className="test-header">
        <div>
          <h1>{attempt.testTitle}</h1>
          <p>{candidateName}</p>
        </div>
        <Countdown endsAt={endsAtLocal} onExpire={onExpire} />
      </header>

      <nav className="test-tabs" aria-label="Subjects">
        {subjects.map((subject) => (
          <button
            key={subject}
            type="button"
            className="tab"
            aria-current={subject === current.subject ? "true" : undefined}
            onClick={() => go(questions.find((q) => q.subject === subject))}
          >
            {subject}
          </button>
        ))}
      </nav>
      <nav className="test-tabs section-tabs" aria-label="Sections">
        {sections.filter((x) => x.subject === current.subject).map((sec) => (
          <button
            key={sec.key}
            type="button"
            className="tab"
            aria-current={sec.key === currentSection ? "true" : undefined}
            onClick={() => go(questions.find((q) => s.sectionKeyOf(q) === sec.key))}
          >
            Section {sec.section}
          </button>
        ))}
        <Button className="palette-toggle" onClick={() => setPaletteOpen(true)}>Question palette</Button>
      </nav>

      <div className="test-body">
        <section className="question-area" aria-label={`Question ${current.position}`}>
          <h2>Question {current.position}</h2>
          <div className="question-scroll">
            <RichText text={current.stem} />
            <AnswerInput
              key={current.id}
              question={current}
              value={state.draft}
              onChange={(draft) => update((prev) => s.setDraft(prev, current.id, draft))}
            />
          </div>
        </section>

        <aside className={`palette-panel${paletteOpen ? " open" : ""}`} aria-label="Question palette">
          <div className="palette-head">
            <h2>Question palette</h2>
            <Button variant="ghost" className="palette-close" onClick={() => setPaletteOpen(false)}>Close</Button>
          </div>
          <QuestionPalette all={questions} shown={inSection} session={session} currentId={current.id} onSelect={go} />
        </aside>
      </div>

      <footer className="test-actions">
        <div className="action-group">
          <Button variant="primary" onClick={() => { update((p) => s.save(p, current.id)); next(false); }}>Save &amp; Next</Button>
          <Button onClick={() => update((p) => s.save(p, current.id, true))}>Save &amp; Mark for Review</Button>
          <Button onClick={() => update((p) => s.clear(p, current.id))}>Clear Response</Button>
          <Button onClick={() => { update((p) => s.markOnly(p, current.id)); next(); }}>Mark for Review &amp; Next</Button>
        </div>
        <div className="action-group">
          <Button disabled={index === 0} onClick={() => go(questions[index - 1])}>Back</Button>
          <Button disabled={index === questions.length - 1} onClick={() => next()}>Next</Button>
          <Button variant="danger" onClick={() => setConfirming(true)}>Submit</Button>
        </div>
      </footer>

      <Dialog
        open={confirming}
        title="Submit your test?"
        onClose={closeSummary}
        actions={
          <>
            <Button disabled={submitting} onClick={closeSummary}>Go back to the test</Button>
            <Button variant="danger" disabled={submitting} onClick={confirmSubmit}>{submitting ? "Submitting…" : "Submit test"}</Button>
          </>
        }
      >
        <SectionSummary questions={questions} session={session} />
        {submitError && <p role="alert" className="field-error">{submitError}</p>}
      </Dialog>
    </div>
  );
}

export function TestScreen({ attemptId, candidateName }: { attemptId: number; candidateName: string }) {
  const { attempt, failed, reload } = useAttempt(attemptId);
  if (failed) {
    return (
      <main className="test-done">
        <EmptyState
          icon={<TriangleAlert size={24} />}
          title="Could not open your test"
          description="Check your connection and try again."
          action={<Button onClick={reload}>Try again</Button>}
        />
      </main>
    );
  }
  if (!attempt) return <main className="test-done"><Skeleton lines={6} /></main>;
  return <Test attempt={attempt} candidateName={candidateName} />;
}
