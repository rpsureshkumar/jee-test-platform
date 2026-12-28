const OFFSET_MINUTES = 330;

/** Turns a datetime-local value, read as India time, into an ISO string with the offset. */
export function toApiTime(local: string): string {
  return `${local}:00+05:30`;
}

/** Shows an API time as a datetime-local value in India time. */
export function toLocalInput(iso: string): string {
  const shifted = new Date(new Date(iso).getTime() + OFFSET_MINUTES * 60_000);
  return shifted.toISOString().slice(0, 16);
}

export function formatTime(iso: string): string {
  return new Intl.DateTimeFormat("en-IN", {
    timeZone: "Asia/Kolkata",
    day: "numeric",
    month: "short",
    hour: "numeric",
    minute: "2-digit",
  }).format(new Date(iso));
}
