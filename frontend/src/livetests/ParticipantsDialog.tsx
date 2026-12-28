import { useEffect, useState } from "react";
import { Users } from "lucide-react";
import { Badge } from "../components/Badge";
import { Button } from "../components/Button";
import { Dialog } from "../components/Dialog";
import { EmptyState } from "../components/EmptyState";
import { Skeleton } from "../components/Skeleton";
import { Table } from "../components/Table";
import { liveTestsApi } from "../api/liveTests";
import type { LiveTest, Participant, ParticipantStatus } from "../api/liveTests";

const REFRESH_MS = 15_000;

const STATUS: Record<ParticipantStatus, { label: string; tone: "neutral" | "info" | "success" }> = {
  NOT_STARTED: { label: "Not started", tone: "neutral" },
  IN_PROGRESS: { label: "In progress", tone: "info" },
  SUBMITTED: { label: "Submitted", tone: "success" },
};

interface Props {
  liveTest: LiveTest;
  onClose: () => void;
}

/** Shows each student's progress; a running test refreshes itself. */
export function ParticipantsDialog({ liveTest, onClose }: Props) {
  const [participants, setParticipants] = useState<Participant[] | null>(null);
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    function load() {
      liveTestsApi.participants(liveTest.id).then(
        (rows) => {
          if (!active) return;
          setParticipants(rows);
          setFailed(false);
        },
        () => active && setFailed(true),
      );
    }
    load();
    const timer = liveTest.status === "LIVE" ? window.setInterval(load, REFRESH_MS) : undefined;
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [liveTest.id, liveTest.status, attempt]);

  let body;
  if (failed && participants === null) {
    body = (
      <EmptyState
        icon={<Users size={24} />}
        title="Students could not be loaded"
        description="Check your connection and try again."
        action={<Button onClick={() => setAttempt((n) => n + 1)}>Try again</Button>}
      />
    );
  } else if (participants === null) {
    body = <Skeleton lines={3} />;
  } else {
    const count = (s: ParticipantStatus) => participants.filter((p) => p.status === s).length;
    body = (
      <>
        <p role="status">
          {count("SUBMITTED")} submitted, {count("IN_PROGRESS")} in progress, {count("NOT_STARTED")} not started
        </p>
        <Table
          caption={`Students in ${liveTest.title}`}
          rows={participants}
          rowKey={(p) => String(p.studentId)}
          compact
          empty={{ icon: <Users size={24} />, title: "No students invited", description: "Students appear here once they are invited." }}
          columns={[
            { header: "Student", cell: (p) => p.displayName },
            { header: "Status", cell: (p) => <Badge tone={STATUS[p.status].tone}>{STATUS[p.status].label}</Badge> },
          ]}
        />
      </>
    );
  }

  return (
    <Dialog open title={liveTest.title} onClose={onClose} actions={<Button onClick={onClose}>Close</Button>}>
      {body}
    </Dialog>
  );
}
