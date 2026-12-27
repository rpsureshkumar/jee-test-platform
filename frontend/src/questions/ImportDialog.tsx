import { Button } from "../components/Button";
import { Dialog } from "../components/Dialog";
import type { ImportIssue, ImportSummary } from "../api/questions";

function IssueList({ title, issues }: { title: string; issues: ImportIssue[] }) {
  if (issues.length === 0) return null;
  return (
    <section className="import-issues">
      <h3>{title}</h3>
      <ul>
        {issues.map((issue) => (
          <li key={issue.file}>
            <code>{issue.file}</code>
            <span>{issue.reason}</span>
          </li>
        ))}
      </ul>
    </section>
  );
}

export function ImportDialog({ summary, onClose }: { summary: ImportSummary; onClose: () => void }) {
  return (
    <Dialog open title="Import finished" onClose={onClose} actions={<Button variant="primary" onClick={onClose}>Close</Button>}>
      <p>
        {summary.imported} imported, {summary.unchanged} unchanged, {summary.skipped} skipped, {summary.failed} failed.
      </p>
      <IssueList title="Files that failed" issues={summary.failures} />
      <IssueList title="Files skipped until approved" issues={summary.skippedFiles} />
    </Dialog>
  );
}
