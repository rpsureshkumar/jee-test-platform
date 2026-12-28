import { useCallback, useState } from "react";
import { CalendarClock, TriangleAlert } from "lucide-react";
import { ApiError } from "../api/client";
import { liveTestsApi } from "../api/liveTests";
import type { UpcomingLiveTest } from "../api/liveTests";
import { Badge } from "../components/Badge";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { Countdown } from "../components/Countdown";
import { EmptyState } from "../components/EmptyState";
import { Skeleton } from "../components/Skeleton";
import { useToast } from "../components/Toast";
import { useUpcomingLiveTests } from "./useUpcomingLiveTests";

const CONSENT_MESSAGE = "Your parent's consent is needed before your first test";

const formatStart = (iso: string) =>
  new Date(iso).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" });

function LiveTestRow({ test, offsetMs }: { test: UpcomingLiveTest; offsetMs: number }) {
  const toast = useToast();
  const startMs = Date.parse(test.startTime);
  const [reached, setReached] = useState(() => Date.now() + offsetMs >= startMs);
  const [starting, setStarting] = useState(false);
  const onExpire = useCallback(() => setReached(true), []);
  const ended = test.status === "ENDED" || Date.now() + offsetMs >= Date.parse(test.endTime);

  async function start() {
    setStarting(true);
    try {
      const attempt = await liveTestsApi.start(test.id);
      window.location.hash = `#/student/tests/${attempt.testId}/attempt/${attempt.id}`;
      toast("Your test has started");
    } catch (error) {
      const noConsent = error instanceof ApiError && error.status === 403;
      toast(noConsent ? CONSENT_MESSAGE : "Could not start the test. Try again", "error");
    } finally {
      setStarting(false);
    }
  }

  return (
    <li className="live-test">
      <div>
        <h3>{test.title}</h3>
        <p>
          {formatStart(test.startTime)} · {test.durationMinutes} min
        </p>
      </div>
      {ended ? (
        test.joined ? (
          <div className="live-test-actions">
            <Badge>Test ended</Badge>
            <a href={`#/student/leaderboard/${test.id}`}>View leaderboard</a>
          </div>
        ) : (
          <p role="status">You missed this test</p>
        )
      ) : (
        <div className="live-test-actions">
          {!reached && <Countdown endsAt={startMs - offsetMs} onExpire={onExpire} padHours />}
          <Button variant="primary" disabled={!reached} loading={starting} onClick={start}>
            Start test
          </Button>
        </div>
      )}
    </li>
  );
}

export function LiveTestsCard() {
  const { state, reload } = useUpcomingLiveTests();

  return (
    <Card title="Live tests">
      {state.status === "loading" && <Skeleton />}
      {state.status === "error" && (
        <EmptyState
          icon={<TriangleAlert size={24} />}
          title="Could not load the live tests"
          description="Check your connection and try again."
          action={<Button onClick={reload}>Try again</Button>}
        />
      )}
      {state.status === "ready" && state.liveTests.length === 0 && (
        <EmptyState
          icon={<CalendarClock size={24} />}
          title="No live tests scheduled"
          description="Live tests you are invited to appear here."
        />
      )}
      {state.status === "ready" && state.liveTests.length > 0 && (
        <ul className="live-test-list">
          {state.liveTests.map((t) => (
            <LiveTestRow key={t.id} test={t} offsetMs={state.offsetMs} />
          ))}
        </ul>
      )}
    </Card>
  );
}
