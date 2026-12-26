import { ApiError } from "../api/client";

export type FieldName = "displayName" | "email" | "targetExam" | "targetYear" | "parentName" | "parentEmail" | "parentPhone";

// The API sends full sentences that start with the field's label; match on that to place each one.
const PREFIXES: [string, FieldName][] = [
  ["Display name", "displayName"],
  ["Parent name", "parentName"],
  ["Parent email", "parentEmail"],
  ["Parent phone", "parentPhone"],
  ["Target exam", "targetExam"],
  ["Target year", "targetYear"],
  ["Email", "email"],
];

export interface FormErrors {
  fields: Partial<Record<FieldName, string>>;
  general?: string;
}

const FALLBACK = "Something went wrong. Try again.";

export function toFormErrors(error: unknown): FormErrors {
  if (!(error instanceof ApiError)) return { fields: {}, general: FALLBACK };
  const message = (error.body as { message?: string } | undefined)?.message;
  if (!message) return { fields: {}, general: FALLBACK };
  if (error.status === 409 && /email/i.test(message)) return { fields: { email: message } };
  if (error.status !== 400) return { fields: {}, general: message };
  const fields: FormErrors["fields"] = {};
  const rest: string[] = [];
  for (const part of message.split("; ")) {
    const hit = PREFIXES.find(([prefix]) => part.startsWith(prefix));
    if (hit) fields[hit[1]] = part;
    else rest.push(part);
  }
  return { fields, general: rest.join(" ") || undefined };
}
