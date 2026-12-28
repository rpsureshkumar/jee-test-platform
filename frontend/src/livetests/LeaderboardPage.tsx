import { useState } from "react";
import { Clock, Trophy, TriangleAlert } from "lucide-react";
import type { LeaderboardEntry } from "../api/liveTests";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { Skeleton } from "../components/Skeleton";
import { Table } from "../components/Table";
import type { Column } from "../components/Table";
import { useLeaderboard } from "./useLeaderboard";

const SUBJECTS = ["Physics", "Chemistry", "Mathematics"];

const COLUMNS: Column<LeaderboardEntry>[] = [
  { header: "Rank", cell: (e) => e.rank, numeric: true },
  {
    header: "Name",
    cell: (e) => (e.self ? <>{e.displayName} <span className="visually-hidden">(you)</span></> : e.displayName),
  },
  ...SUBJECTS.map((subject) => ({
    header: subject,
    cell: (e: LeaderboardEntry) => e.subjectMarks[subject] ?? "–",
    numeric: true,
  })),
  { header: "Total", cell: (e) => e.totalMarks, numeric: true },
];

export function LeaderboardPage({ liveTestId, backHref }: { liveTestId: number; backHref: string }) {
  const [retry, setRetry] = useState(0);
  const value = useLeaderboard(liveTestId, retry);
  const back = <a href={backHref}>Back</a>;

  if (value.state === "loading") {
    return (
      <>
        <PageHeader title="Leaderboard" />
        <Card><Skeleton lines={4} /></Card>
      </>
    );
  }
  if (value.state === "held") {
    return (
      <>
        <PageHeader title="Leaderboard" />
        <Card>
          <EmptyState icon={<Clock size={24} />} title={value.message} description="Come back when the test has ended." action={back} />
        </Card>
      </>
    );
  }
  if (value.state === "error") {
    return (
      <>
        <PageHeader title="Leaderboard" />
        <Card>
          <EmptyState
            icon={<TriangleAlert size={24} />}
            title="Could not load the leaderboard"
            description="Check your connection and try again."
            action={<Button onClick={() => setRetry(retry + 1)}>Try again</Button>}
          />
        </Card>
      </>
    );
  }

  const { leaderboard } = value;
  const mine = leaderboard.entries.find((e) => e.self);
  const description =
    leaderboard.participantCount === 0
      ? undefined
      : mine
        ? `You are ranked ${mine.rank} of ${leaderboard.participantCount}`
        : `${leaderboard.participantCount} took this test`;
  return (
    <>
      <PageHeader title={leaderboard.title} description={description} actions={back} />
      <Card title="Leaderboard">
        {leaderboard.participantCount === 0 ? (
          <EmptyState icon={<Trophy size={24} />} title="No one took this test" description="Ranks appear here once students submit." />
        ) : (
          <Table
            caption="Leaderboard"
            columns={COLUMNS}
            rows={leaderboard.entries}
            rowKey={(e) => `${e.rank}-${e.displayName}`}
            rowClass={(e) => (e.self ? "row-self" : undefined)}
            empty={{ icon: <Trophy size={24} />, title: "No ranks to show", description: "Nobody here has chosen to be listed." }}
          />
        )}
      </Card>
    </>
  );
}
