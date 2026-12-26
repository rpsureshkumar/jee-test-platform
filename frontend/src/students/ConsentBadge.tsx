import { Badge } from "../components/Badge";
import type { Student } from "../api/students";

function formatDate(iso: string): string {
  return new Date(iso).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" });
}

export function ConsentBadge({ student }: { student: Student }) {
  if (student.consentStatus === "GIVEN") {
    const date = student.consentedAt ? ` (${formatDate(student.consentedAt)})` : "";
    return <Badge tone="success">{`Given${date}`}</Badge>;
  }
  if (student.consentStatus === "WITHDRAWN") return <Badge tone="danger">Withdrawn</Badge>;
  return <Badge tone="warning">Waiting</Badge>;
}
