import type { AnswerValue } from "../api/results";

export function formatDuration(seconds: number): string {
  const minutes = Math.floor(seconds / 60);
  const rest = seconds % 60;
  return minutes === 0 ? `${rest}s` : `${minutes}m ${rest}s`;
}

/** Clock time in India time, for example 12:00. */
export function clockTime(iso: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    timeZone: "Asia/Kolkata",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  }).format(new Date(iso));
}

export function formatResponse(r: AnswerValue | null): string {
  if (!r) return "";
  if (r.selected) return r.selected.join(", ");
  return r.value === undefined ? "" : String(r.value);
}
