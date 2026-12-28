import { useState } from "react";
import { Pencil, Plus, Radio, Trophy, Trash2, Users } from "lucide-react";
import { Badge } from "../components/Badge";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { Dialog } from "../components/Dialog";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { Skeleton } from "../components/Skeleton";
import { Table } from "../components/Table";
import { useToast } from "../components/Toast";
import { liveTestsApi } from "../api/liveTests";
import type { LiveTest, LiveTestStatus } from "../api/liveTests";
import { LiveTestDialog } from "./LiveTestDialog";
import { ParticipantsDialog } from "./ParticipantsDialog";
import { formatTime } from "./times";
import { useLiveTests } from "./useLiveTests";

const GROUPS: { status: LiveTestStatus; title: string; empty: string }[] = [
  { status: "LIVE", title: "Running", empty: "No test is running right now" },
  { status: "SCHEDULED", title: "Upcoming", empty: "No upcoming live tests" },
  { status: "ENDED", title: "Finished", empty: "No finished live tests" },
];

const TONE = { LIVE: "success", SCHEDULED: "info", ENDED: "neutral" } as const;
const LABEL = { LIVE: "Running", SCHEDULED: "Upcoming", ENDED: "Finished" } as const;

export function LiveTestsPage() {
  const { liveTests, failed, reload } = useLiveTests();
  const toast = useToast();
  const [editing, setEditing] = useState<LiveTest | "new" | null>(null);
  const [viewing, setViewing] = useState<LiveTest | null>(null);
  const [deleting, setDeleting] = useState<LiveTest | null>(null);
  const [busy, setBusy] = useState(false);

  async function confirmDelete() {
    if (!deleting) return;
    setBusy(true);
    try {
      await liveTestsApi.remove(deleting.id);
      toast(`${deleting.title} is removed`);
      setDeleting(null);
      await reload();
    } catch {
      toast("Could not remove the live test. Try again.", "error");
    } finally {
      setBusy(false);
    }
  }

  const scheduleButton = (
    <Button variant="primary" icon={<Plus size={16} aria-hidden="true" />} onClick={() => setEditing("new")}>
      Schedule live test
    </Button>
  );

  let body;
  if (failed) {
    body = (
      <Card>
        <EmptyState
          icon={<Radio size={24} />}
          title="Live tests could not be loaded"
          description="Check your connection and try again."
          action={<Button onClick={() => void reload()}>Try again</Button>}
        />
      </Card>
    );
  } else if (liveTests === null) {
    body = <Card><Skeleton lines={4} /></Card>;
  } else if (liveTests.length === 0) {
    body = (
      <Card>
        <EmptyState icon={<Radio size={24} />} title="No live tests yet" description="Schedule a test for your students to take at the same time." action={scheduleButton} />
      </Card>
    );
  } else {
    body = GROUPS.map((group) => {
      const direction = group.status === "ENDED" ? -1 : 1;
      const rows = liveTests
        .filter((t) => t.status === group.status)
        .sort((a, b) => a.startTime.localeCompare(b.startTime) * direction);
      return (
        <section key={group.status} aria-labelledby={`live-${group.status}`}>
          <h2 id={`live-${group.status}`}>{group.title}</h2>
          <Card>
            <Table
              caption={`${group.title} live tests`}
              rows={rows}
              rowKey={(t) => String(t.id)}
              empty={{ icon: <Radio size={24} />, title: group.empty, description: "Nothing to show here yet." }}
              columns={[
                { header: "Title", cell: (t) => t.title },
                { header: "Starts", cell: (t) => formatTime(t.startTime) },
                { header: "Ends", cell: (t) => formatTime(t.endTime) },
                { header: "Students", numeric: true, cell: (t) => t.invitedStudentCount },
                { header: "Status", cell: (t) => <Badge tone={TONE[t.status]}>{LABEL[t.status]}</Badge> },
                {
                  header: "Actions",
                  actions: true,
                  cell: (t) => (
                    <div className="row-actions">
                      {t.status !== "SCHEDULED" && (
                        <Button variant="ghost" aria-label={`View students for ${t.title}`} title="View students" icon={<Users size={16} aria-hidden="true" />} onClick={() => setViewing(t)} />
                      )}
                      {t.status === "ENDED" && (
                        <a className="btn btn-ghost" href={`#/admin/live-tests/${t.id}/leaderboard`} aria-label={`View leaderboard for ${t.title}`} title="View leaderboard"><Trophy size={16} aria-hidden="true" /></a>
                      )}
                      {t.status === "SCHEDULED" && (
                        <>
                          <Button variant="ghost" aria-label={`Edit ${t.title}`} title="Edit" icon={<Pencil size={16} aria-hidden="true" />} onClick={() => setEditing(t)} />
                          <Button variant="ghost" aria-label={`Remove ${t.title}`} title="Remove" icon={<Trash2 size={16} aria-hidden="true" />} onClick={() => setDeleting(t)} />
                        </>
                      )}
                    </div>
                  ),
                },
              ]}
            />
          </Card>
        </section>
      );
    });
  }

  return (
    <>
      <PageHeader title="Live tests" description="Schedule tests and follow who has started and submitted." actions={liveTests && liveTests.length > 0 ? scheduleButton : undefined} />
      {body}
      {editing && (
        <LiveTestDialog
          liveTest={editing === "new" ? null : editing}
          onClose={() => setEditing(null)}
          onSaved={(saved) => {
            toast(editing === "new" ? `${saved.title} scheduled` : "Changes saved");
            setEditing(null);
            void reload();
          }}
        />
      )}
      {viewing && <ParticipantsDialog liveTest={viewing} onClose={() => setViewing(null)} />}
      {deleting && (
        <Dialog
          open
          title="Remove live test"
          onClose={() => setDeleting(null)}
          actions={
            <>
              <Button onClick={() => setDeleting(null)} disabled={busy}>Cancel</Button>
              <Button variant="danger" loading={busy} onClick={() => void confirmDelete()}>Remove</Button>
            </>
          }
        >
          <p>{deleting.title} will no longer be scheduled.</p>
        </Dialog>
      )}
    </>
  );
}
