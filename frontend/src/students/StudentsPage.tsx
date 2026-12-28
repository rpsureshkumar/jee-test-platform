import { useState } from "react";
import { KeyRound, Mail, Pencil, Plus, ShieldOff, TrendingUp, UserX, Users } from "lucide-react";
import { Badge } from "../components/Badge";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { Dialog } from "../components/Dialog";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { Skeleton } from "../components/Skeleton";
import { Table } from "../components/Table";
import { useToast } from "../components/Toast";
import { studentsApi } from "../api/students";
import type { Student } from "../api/students";
import { ConsentBadge } from "./ConsentBadge";
import { StudentDialog } from "./StudentDialog";
import { TemporaryPasswordDialog } from "./TemporaryPasswordDialog";
import { useStudents } from "./useStudents";

const EXAM_LABEL = { MAIN: "JEE Main", ADVANCED: "JEE Advanced", BOTH: "Main and Advanced" };

export function StudentsPage() {
  const { students, failed, reload } = useStudents();
  const toast = useToast();
  const [editing, setEditing] = useState<Student | "new" | null>(null);
  const [password, setPassword] = useState<{ name: string; value: string } | null>(null);
  const [disabling, setDisabling] = useState<Student | null>(null);
  const [withdrawing, setWithdrawing] = useState<Student | null>(null);
  const [resending, setResending] = useState<number | null>(null);
  const [busy, setBusy] = useState(false);

  async function resetPassword(student: Student) {
    try {
      const { temporaryPassword } = await studentsApi.resetPassword(student.id);
      setPassword({ name: student.displayName, value: temporaryPassword });
    } catch {
      toast("Could not reset the password. Try again.", "error");
    }
  }

  async function confirmDisable() {
    if (!disabling) return;
    setBusy(true);
    try {
      await studentsApi.disable(disabling.id);
      toast(`${disabling.displayName} is disabled`);
      setDisabling(null);
      await reload();
    } catch {
      toast("Could not disable the student. Try again.", "error");
    } finally {
      setBusy(false);
    }
  }

  async function resendLink(student: Student) {
    setResending(student.id);
    try {
      await studentsApi.resendConsentLink(student.id);
      toast(`Consent link sent to ${student.parentEmail}`);
    } catch {
      toast("Could not send the email. Try again later.", "error");
    } finally {
      setResending(null);
    }
  }

  async function confirmWithdraw() {
    if (!withdrawing) return;
    setBusy(true);
    try {
      await studentsApi.withdrawConsent(withdrawing.id);
      toast(`Consent withdrawn for ${withdrawing.displayName}`);
      setWithdrawing(null);
      await reload();
    } catch {
      toast("Could not withdraw consent. Try again.", "error");
    } finally {
      setBusy(false);
    }
  }

  const addButton = (
    <Button variant="primary" icon={<Plus size={16} aria-hidden="true" />} onClick={() => setEditing("new")}>
      Add student
    </Button>
  );

  let body;
  if (failed) {
    body = (
      <EmptyState
        icon={<Users size={24} />}
        title="Students could not be loaded"
        description="Check your connection and try again."
        action={<Button onClick={() => void reload()}>Try again</Button>}
      />
    );
  } else if (students === null) {
    body = <Skeleton lines={4} />;
  } else {
    body = (
      <Table
        caption="Students"
        rows={students}
        rowKey={(s) => String(s.id)}
        empty={{ icon: <Users size={24} />, title: "No students yet", description: "Add your first student to get started.", action: addButton }}
        columns={[
          { header: "Name", cell: (s) => s.displayName },
          { header: "Email", cell: (s) => s.email },
          { header: "Target exam", cell: (s) => `${EXAM_LABEL[s.targetExam]} ${s.targetYear}` },
          { header: "Status", cell: (s) => <Badge tone={s.status === "ACTIVE" ? "success" : "neutral"}>{s.status === "ACTIVE" ? "Active" : "Disabled"}</Badge> },
          { header: "Consent", cell: (s) => <ConsentBadge student={s} /> },
          {
            header: "Actions",
            actions: true,
            cell: (s) => (
              <div className="row-actions">
                <a className="btn btn-ghost icon-btn" href={`#/admin/students/${s.id}/progress`} aria-label={`View progress of ${s.displayName}`} title="Progress">
                  <TrendingUp size={16} aria-hidden="true" />
                </a>
                {s.consentStatus !== "GIVEN" && (
                  <Button variant="ghost" aria-label={`Resend consent link for ${s.displayName}`} title="Resend link" disabled={resending === s.id} icon={<Mail size={16} aria-hidden="true" />} onClick={() => void resendLink(s)} />
                )}
                {s.consentStatus === "GIVEN" && (
                  <Button variant="ghost" aria-label={`Withdraw consent for ${s.displayName}`} title="Withdraw consent" icon={<ShieldOff size={16} aria-hidden="true" />} onClick={() => setWithdrawing(s)} />
                )}
                <Button variant="ghost" aria-label={`Edit ${s.displayName}`} title="Edit" icon={<Pencil size={16} aria-hidden="true" />} onClick={() => setEditing(s)} />
                {s.status === "ACTIVE" && (
                  <>
                    <Button variant="ghost" aria-label={`Reset password for ${s.displayName}`} title="Reset password" icon={<KeyRound size={16} aria-hidden="true" />} onClick={() => void resetPassword(s)} />
                    <Button variant="ghost" aria-label={`Disable ${s.displayName}`} title="Disable" icon={<UserX size={16} aria-hidden="true" />} onClick={() => setDisabling(s)} />
                  </>
                )}
              </div>
            ),
          },
        ]}
      />
    );
  }

  return (
    <>
      <PageHeader title="Students" description="Add students, edit their details and reset passwords." actions={students && students.length > 0 ? addButton : undefined} />
      <Card>{body}</Card>
      {editing && (
        <StudentDialog
          student={editing === "new" ? null : editing}
          onClose={() => setEditing(null)}
          onSaved={(saved, temporaryPassword) => {
            setEditing(null);
            toast(temporaryPassword ? `${saved.displayName} added` : "Changes saved");
            if (temporaryPassword) setPassword({ name: saved.displayName, value: temporaryPassword });
            void reload();
          }}
        />
      )}
      {password && <TemporaryPasswordDialog studentName={password.name} password={password.value} onClose={() => setPassword(null)} />}
      {withdrawing && (
        <Dialog
          open
          title="Withdraw consent"
          onClose={() => setWithdrawing(null)}
          actions={
            <>
              <Button onClick={() => setWithdrawing(null)} disabled={busy}>Cancel</Button>
              <Button variant="danger" loading={busy} onClick={() => void confirmWithdraw()}>Withdraw</Button>
            </>
          }
        >
          <p>{withdrawing.displayName} will be waiting for consent again until the parent agrees through a new link.</p>
        </Dialog>
      )}
      {disabling && (
        <Dialog
          open
          title="Disable student"
          onClose={() => setDisabling(null)}
          actions={
            <>
              <Button onClick={() => setDisabling(null)} disabled={busy}>Cancel</Button>
              <Button variant="danger" loading={busy} onClick={() => void confirmDisable()}>Disable</Button>
            </>
          }
        >
          <p>{disabling.displayName} will no longer be able to sign in.</p>
        </Dialog>
      )}
    </>
  );
}
