import { execFileSync } from "node:child_process";

export const FRONTEND_URL = "http://localhost:5175";
export const BACKEND_PORT = 8080;
export const ADMIN_EMAIL = "admin@e2e.test";

/** Values the global setup publishes to the spec workers through the environment. */
export function required(name: string): string {
  const value = process.env[name];
  if (!value) throw new Error(`${name} is not set; the consent setup did not run`);
  return value;
}

export function sql(statement: string): void {
  execFileSync(
    "docker",
    ["exec", required("E2E_POSTGRES_ID"), "psql", "-U", "jee", "-d", "jee", "-v", "ON_ERROR_STOP=1", "-c", statement],
    { stdio: "pipe" },
  );
}

interface CapturedMessage {
  uid: number;
  mimeMessage?: string;
}

/** Reads the parent's mailbox through the test mail server's REST API; no real inbox is involved. */
export async function consentLinksFor(parentEmail: string): Promise<string[]> {
  const base = required("E2E_MAIL_API");
  const response = await fetch(`${base}/api/user/${encodeURIComponent(parentEmail)}/messages/`);
  if (!response.ok) return [];
  const messages = (await response.json()) as CapturedMessage[];
  return messages.flatMap((message) => {
    const match = /https?:\/\/\S+\/consent\/[A-Za-z0-9_-]+/.exec(message.mimeMessage ?? "");
    return match ? [match[0]] : [];
  });
}

export async function waitForLinks(parentEmail: string, count: number): Promise<string[]> {
  const deadline = Date.now() + 15_000;
  for (;;) {
    const links = await consentLinksFor(parentEmail);
    if (links.length >= count) return links;
    if (Date.now() > deadline) throw new Error(`Expected ${count} email(s) for ${parentEmail}, got ${links.length}`);
    await new Promise((resolve) => setTimeout(resolve, 250));
  }
}
