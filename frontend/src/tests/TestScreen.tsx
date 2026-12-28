import { useCallback, useEffect, useMemo, useRef, useState } from "react";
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
import { useSaveQueue } from "./useSaveQueue";

const TIME_SAVE_MS = 30_000;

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
          <th scope="col">Answered and marked</th>
          <th scope="col">Not visited</th>
        </tr>
      </thead>
      <tbody>
        {sections.map((sec) => {
          const c = s.countStatuses(questions.filter((q) => s.sectionKeyOf(q) === sec.key), session);
          return (
            <tr key={sec.key}>
              <th scope="row">{sec.subject}: {sec.section}</th>
              <td data-label="Answered">{c.answered}</td>
              <td data-label="Not answered">{c["not-answered"]}</td>
              <td data-label="Marked for review">{c.marked}</td>
              <td data-label="Answered and marked">{c["answered-marked"]}</td>
              <td data-label="Not visited">{c["not-visited"]}</td>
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
  const [currentId, setCurrentId] = useState(() => {
    const last = s.lastSavedQuestion(attempt.responses);
    return questions.find((q) => q.id === last)?.id ?? questions[0]?.id ?? 0;
  });
  const [paletteOpen, setPaletteOpen] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [submitted, setSubmitted] = useState<"manual" | "expired" | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  // The deadline is the server's end time shifted by how far the device clock is from the server clock when the test
  // was loaded, so a wrong clock on the device does not change the time left.
  const endsAtLocal = useMemo(() => Date.now() + (Date.parse(attempt.endsAt) - Date.parse(attempt.serverNow)), [attempt.endsAt, attempt.serverNow]);
  const { offline, enqueue, flush } = useSaveQueue(attempt.id);

  const current = questions.find((q) => q.id === currentId);
  const subjects = [...new Set(sections.map((x) => x.subject))];

  const sessionRef = useRef(session);
  sessionRef.current = session;
  const currentRef = useRef(currentId);
  currentRef.current = currentId;
  const spent = useRef<Record<number, number>>(Object.fromEntries(attempt.responses.map((r) => [r.questionId, r.timeSpentSeconds])));

  const persist = useCallback((questionId: number, from: Session) => {
    const question = attempt.questions.find((q) => q.id === questionId);
    if (question) enqueue(questionId, s.toAnswerBody(question, s.stateOf(from, questionId), spent.current[questionId] ?? 0));
  }, [attempt.questions, enqueue]);

  useEffect(() => {
    if (current) setSession((prev) => s.visit(prev, current.id));
  }, [current]);

  // Time spent on the open question is counted here and sent every 30 seconds.
  useEffect(() => {
    if (submitted) return;
    const tick = setInterval(() => {
      spent.current[currentRef.current] = (spent.current[currentRef.current] ?? 0) + 1;
    }, 1000);
    const send = setInterval(() => persist(currentRef.current, sessionRef.current), TIME_SAVE_MS);
    return () => {
      clearInterval(tick);
      clearInterval(send);
    };
  }, [persist, submitted]);

  const finishOnExpiry = useCallback(async () => {
    persist(currentRef.current, sessionRef.current);
    await flush();
    try {
      await attemptsApi.submit(attempt.id);
    } catch {
      // The server also submits an attempt at its end time, so the student is not blocked here.
    }
    setConfirming(false);
    setSubmitted("expired");
  }, [attempt.id, flush, persist]);

  const onExpire = useCallback(() => void finishOnExpiry(), [finishOnExpiry]);

  function closeSummary() {
    setConfirming(false);
    setSubmitError(null);
  }

  // A manual submit waits until every queued answer has reached the server, and keeps the test open if anything fails.
  async function confirmSubmit() {
    setSubmitting(true);
    setSubmitError(null);
    persist(currentRef.current, sessionRef.current);
    try {
      if (!(await flush())) throw new Error("answers not saved");
      await attemptsApi.submit(attempt.id);
    } catch {
      setSubmitError("Could not submit. Check your connection and try again.");
      setSubmitting(false);
      return;
    }
    setSubmitting(false);
    setConfirming(false);
    setSubmitted("manual");
    window.location.hash = `#/student/results/${attempt.id}`;
  }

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
  // Applies a change and queues it for saving in the same step.
  const apply = (fn: (prev: Session) => Session) => {
    const nextSession = fn(session);
    setSession(nextSession);
    persist(current.id, nextSession);
  };

  if (submitted) {
    return (
      <main className="test-done">
        <EmptyState
          icon={<ListChecks size={24} />}
          title={submitted === "expired" ? "Time is up. Your test has been submitted." : "Your test is submitted"}
          description="You have finished this test."
          action={
            <>
              <a href={`#/student/results/${attempt.id}`}>View result</a>
              <a href="#/student/tests">Back to tests</a>
            </>
          }
        />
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
      {offline && (
        <p className="offline-banner" role="status">
          <TriangleAlert size={16} aria-hidden="true" />
          Offline. Your answers will be saved when you are back online.
        </p>
      )}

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
          <Button variant="primary" onClick={() => { apply((p) => s.save(p, current.id)); next(false); }}>Save &amp; Next</Button>
          <Button onClick={() => apply((p) => s.save(p, current.id, true))}>Save &amp; Mark for Review</Button>
          <Button onClick={() => apply((p) => s.clear(p, current.id))}>Clear Response</Button>
          <Button onClick={() => { apply((p) => s.markOnly(p, current.id)); next(); }}>Mark for Review &amp; Next</Button>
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
        wide
        onClose={closeSummary}
        actions={
          <>
            <Button disabled={submitting} onClick={closeSummary}>Go back to the test</Button>
            <Button variant="danger" disabled={submitting} onClick={() => void confirmSubmit()}>{submitting ? "Submitting…" : "Submit test"}</Button>
          </>
        }
      >
        <SectionSummary questions={questions} session={session} />
        {submitError && <p role="alert" className="submit-error">{submitError}</p>}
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
