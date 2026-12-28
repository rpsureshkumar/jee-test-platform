import { execFileSync } from "node:child_process";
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

/** Runs one statement in the journeys' database and returns the first line it prints. */
function sql(statement: string): string {
  const id = process.env.JOURNEYS_POSTGRES_ID;
  if (!id) throw new Error("JOURNEYS_POSTGRES_ID is not set; the journeys global setup did not run");
  const output = execFileSync(
    "docker",
    [
      "exec", id, "psql",
      "-U", process.env.JOURNEYS_POSTGRES_USER ?? "test",
      "-d", process.env.JOURNEYS_POSTGRES_DB ?? "test",
      "-v", "ON_ERROR_STOP=1", "-At", "-c", statement,
    ],
    { encoding: "utf8" },
  );
  return output.split("\n")[0].trim();
}

export const QUESTION_STEMS = {
  single: "Which of these is the SI unit of force?",
  multiple: "Which of these are vector quantities?",
  numerical: "A 2 kg mass is lifted 21 m with g taken as 10 metres per second squared. Give the work done in joules.",
  second: "Which of these is the SI unit of energy?",
};

/** A paper with one section of four questions: single choice, multiple choice, numerical and single choice. */
export async function seedPaper(tag: string, durationMinutes: number): Promise<number> {
  const questions = [
    ["single", QUESTION_STEMS.single, `'[{"key":"A","text":"Newton"},{"key":"B","text":"Joule"}]'::jsonb`, `'{"accepted":[["A"]]}'`],
    ["multiple", QUESTION_STEMS.multiple, `'[{"key":"A","text":"Velocity"},{"key":"B","text":"Speed"},{"key":"C","text":"Force"}]'::jsonb`, `'{"accepted":[["A","C"]]}'`],
    ["numerical", QUESTION_STEMS.numerical, "null", `'{"accepted":[420]}'`],
    ["single", QUESTION_STEMS.second, `'[{"key":"A","text":"Watt"},{"key":"B","text":"Joule"}]'::jsonb`, `'{"accepted":[["B"]]}'`],
  ];
  const testId = sql(
    `insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
     values ('FULL_PAPER', 'MAIN', 'Journey paper ${tag}', ${durationMinutes},
             (select id from accounts where email = '${ADMIN_EMAIL}')) returning id`,
  );
  const sectionId = sql(
    `insert into test_sections (test_id, subject, name, position, marking_scheme)
     values (${testId}, 'Physics', 'A', 1, '{"correct": 4, "wrong": -1, "unattempted": 0}') returning id`,
  );
  questions.forEach(([type, stem, options, answer], index) => {
    const rowId = sql(
      `insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem, options,
                              answer, solution, status)
       values ('journey-${tag}-${index + 1}', 'v1', 'JEE Main', 'Physics', 'Units', 'Units', 'easy', '${type}',
               '${stem}', ${options}, ${answer}::jsonb, 'Solution', 'approved') returning id`,
    );
    sql(`insert into test_questions (test_section_id, position, question_row_id) values (${sectionId}, ${index + 1}, ${rowId})`);
  });
  return Number(testId);
}

/** Records the parent's consent, which a student needs before starting a test. */
export function giveConsent(student: CreatedStudent): void {
  sql(
    `insert into consents (student_id, parent_name, notice_version, method)
     select ${student.id}, 'Meera Rao', version, 'EMAIL_LINK' from consent_notices order by published_at desc limit 1`,
  );
}

/** A short tag that keeps names and emails apart from those of earlier tests; disabled students stay listed. */
export function uniqueTag(): string {
  return randomUUID().slice(0, 8);
}

/** Moves the backend's test clock; it keeps running from the given instant. */
export async function moveClock(admin: ApiSession, instant: Date): Promise<void> {
  const response = await admin.request("POST", "/admin/test-clock", { instant: instant.toISOString() });
  if (!response.ok) throw new Error(`Moving the test clock failed with ${response.status}`);
}

/** Schedules a live test for every consenting student; the times are minutes from the given base. */
export async function scheduleLiveTest(
  admin: ApiSession,
  testId: number,
  title: string,
  base: Date,
  startAfterMinutes: number,
  endAfterMinutes: number,
): Promise<{ id: number; startTime: string; endTime: string }> {
  const at = (minutes: number) => new Date(base.getTime() + minutes * 60_000).toISOString();
  const response = await admin.request("POST", "/admin/live-tests", {
    testId,
    title,
    startTime: at(startAfterMinutes),
    endTime: at(endAfterMinutes),
  });
  if (!response.ok) throw new Error(`Scheduling the live test failed with ${response.status}: ${await response.text()}`);
  return (await response.json()) as { id: number; startTime: string; endTime: string };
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
    await moveClock(admin, new Date());
    await disableAllActiveStudents(admin);
    await use(admin);
    await disableAllActiveStudents(admin);
    // Later journeys expect the clock to match the real time, whatever a journey did with it.
    await moveClock(admin, new Date());
  },
});

export { expect };
