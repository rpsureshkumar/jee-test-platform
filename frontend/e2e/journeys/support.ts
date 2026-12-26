import { randomUUID } from "node:crypto";
import AxeBuilder from "@axe-core/playwright";
import { expect, test as base, type Locator, type Page } from "@playwright/test";

export const BACKEND_URL = "http://localhost:8080";
export const MAX_ACTIVE_STUDENTS = 5;

// Test-only values for a throw-away database; they protect nothing.
export const ADMIN_EMAIL = "admin@journeys.test";
export const ADMIN_PASSWORD = "journeys-admin-password";

export interface CreatedStudent {
  id: number;
  email: string;
  name: string;
  temporaryPassword: string;
}

/** Calls the API with a session cookie sent by hand; the browser's rules for Secure cookies do not apply. */
export class ApiSession {
  private constructor(private readonly cookie: string) {}

  static async signIn(email: string, password: string): Promise<ApiSession> {
    const response = await fetch(`${BACKEND_URL}/api/auth/sign-in`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password }),
    });
    if (!response.ok) throw new Error(`Sign-in as ${email} failed with ${response.status}`);
    const cookie = response.headers.getSetCookie().map((line) => line.split(";")[0]).join("; ");
    return new ApiSession(cookie);
  }

  request(method: string, path: string, body?: unknown): Promise<Response> {
    return fetch(`${BACKEND_URL}/api${path}`, {
      method,
      headers: { "Content-Type": "application/json", Cookie: this.cookie },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  }
}

export async function createStudent(admin: ApiSession, name = "Asha Rao"): Promise<CreatedStudent> {
  const email = `student-${randomUUID().slice(0, 8)}@journeys.test`;
  const response = await admin.request("POST", "/admin/students", {
    displayName: name,
    email,
    targetExam: "MAIN",
    targetYear: new Date().getFullYear() + 1,
    parentName: "Meera Rao",
    parentEmail: "parent@journeys.test",
  });
  if (!response.ok) throw new Error(`Adding a student failed with ${response.status}: ${await response.text()}`);
  const created = (await response.json()) as { student: { id: number }; temporaryPassword: string };
  return { id: created.student.id, email, name, temporaryPassword: created.temporaryPassword };
}

/** Gives the student a password of their own, so that signing in goes straight to their home page. */
export async function settleStudent(student: CreatedStudent, password: string): Promise<void> {
  const session = await ApiSession.signIn(student.email, student.temporaryPassword);
  const response = await session.request("POST", "/auth/change-password", {
    currentPassword: student.temporaryPassword,
    newPassword: password,
  });
  if (!response.ok) throw new Error(`Changing the password failed with ${response.status}`);
}

async function disableAllActiveStudents(admin: ApiSession): Promise<void> {
  const list = await admin.request("GET", "/admin/students");
  const students = (await list.json()) as { id: number; status: string }[];
  for (const student of students.filter((s) => s.status === "ACTIVE")) {
    await admin.request("POST", `/admin/students/${student.id}/disable`);
  }
}

export async function signInThroughThePage(page: Page, email: string, password: string): Promise<void> {
  await page.goto("/");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(password);
  await page.getByRole("button", { name: "Sign in" }).click();
}

/** Fills the open "Add student" dialog and submits it. */
export async function submitAddStudentForm(page: Page, name: string, email: string): Promise<Locator> {
  const form = page.getByRole("dialog", { name: "Add student" });
  await form.getByLabel("Name", { exact: true }).fill(name);
  await form.getByLabel("Email", { exact: true }).fill(email);
  await form.getByLabel("Parent name").fill("Meera Rao");
  await form.getByLabel("Parent email").fill("meera.rao@journeys.test");
  await form.getByRole("button", { name: "Add student" }).click();
  return form;
}

/** A short tag that keeps names and emails apart from those of earlier tests; disabled students stay listed. */
export function uniqueTag(): string {
  return randomUUID().slice(0, 8);
}

export async function expectNoAccessibilityViolations(page: Page): Promise<void> {
  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze();
  expect(results.violations).toEqual([]);
}

/**
 * The student limit is global, so every test starts and ends with no active students. The suite runs on a single
 * worker for the same reason.
 */
export const test = base.extend<{ admin: ApiSession }>({
  admin: async ({}, use) => {
    const admin = await ApiSession.signIn(ADMIN_EMAIL, ADMIN_PASSWORD);
    await disableAllActiveStudents(admin);
    await use(admin);
    await disableAllActiveStudents(admin);
  },
});

export { expect };
