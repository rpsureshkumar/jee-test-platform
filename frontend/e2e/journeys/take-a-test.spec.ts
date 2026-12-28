import type { Page } from "@playwright/test";
import {
  ApiSession,
  createStudent,
  expect,
  expectNoAccessibilityViolations,
  giveConsent,
  QUESTION_STEMS,
  seedPaper,
  settleStudent,
  signInThroughThePage,
  test,
  uniqueTag,
} from "./support";

const PASSWORD = "a-password-only-asha-knows";
const SIZES = [
  { name: "desktop 1280", width: 1280, height: 800 },
  { name: "phone 360", width: 360, height: 740 },
];

interface SavedAttempt {
  status: string;
  secondsRemaining: number;
  responses: { questionId: number; state: string; response: { selected?: string[]; value?: string } | null }[];
}

/** A signed-in student with consent, and a paper of the given length to take. */
async function studentWithPaper(admin: ApiSession, page: Page, durationMinutes: number) {
  const student = await createStudent(admin);
  await settleStudent(student, PASSWORD);
  giveConsent(student);
  const testId = await seedPaper(uniqueTag(), durationMinutes);
  await signInThroughThePage(page, student.email, PASSWORD);
  await expect(page.getByRole("heading", { name: "JEE Test Platform" })).toBeVisible();
  return { student, testId, api: await ApiSession.signIn(student.email, PASSWORD) };
}

async function startTest(page: Page, testId: number): Promise<number> {
  await page.goto(`/#/student/tests/${testId}`);
  await page.getByLabel(/I have read the instructions/).check();
  await page.getByRole("button", { name: "Start test" }).click();
  await expect(page.getByRole("heading", { name: "Question 1" })).toBeVisible();
  const attemptId = Number(/attempt\/(\d+)/.exec(page.url())?.[1]);
  expect(attemptId).toBeGreaterThan(0);
  return attemptId;
}

async function loadAttempt(api: ApiSession, attemptId: number): Promise<SavedAttempt> {
  return (await (await api.request("GET", `/attempts/${attemptId}`)).json()) as SavedAttempt;
}

/** The palette is a side panel on a desktop and a drawer on a phone. */
async function chip(page: Page, position: number, label: string) {
  const target = page.getByRole("button", { name: `Question ${position}, ${label}`, exact: true });
  const toggle = page.getByRole("button", { name: "Question palette", exact: true });
  if (!(await target.isVisible()) && (await toggle.isVisible())) await toggle.click();
  return target;
}

async function closePalette(page: Page) {
  const close = page.getByRole("button", { name: "Close", exact: true });
  if (await close.isVisible()) await close.click();
}

async function openQuestion(page: Page, position: number, label: string) {
  await (await chip(page, position, label)).click();
  await expect(page.getByRole("heading", { name: `Question ${position}` })).toBeVisible();
}

async function expectNoSideScroll(page: Page) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow).toBeLessThanOrEqual(0);
}

async function secondsLeft(page: Page): Promise<number> {
  const [h, m, s] = (await page.getByRole("timer", { name: "Time left" }).innerText()).trim().split(":").map(Number);
  return h * 3600 + m * 60 + s;
}

for (const size of SIZES) {
  test.describe(`take a test at ${size.name} px`, () => {
    test.use({ viewport: { width: size.width, height: size.height } });

    test("a student answers every type, marks questions for review and submits", async ({ page, admin }) => {
      const { testId, api } = await studentWithPaper(admin, page, 30);
      const attemptId = await startTest(page, testId);
      await expect(page.getByRole("timer", { name: "Time left" })).toBeVisible();
      await expect(page.getByText(QUESTION_STEMS.single)).toBeVisible();
      await expectNoAccessibilityViolations(page);
      await expectNoSideScroll(page);

      await page.getByRole("radio", { name: /Newton/ }).check();
      await page.getByRole("button", { name: "Save & Next", exact: true }).click();

      await expect(page.getByText(QUESTION_STEMS.multiple)).toBeVisible();
      await page.getByRole("checkbox", { name: /Velocity/ }).check();
      await page.getByRole("checkbox", { name: /Force/ }).check();
      await page.getByRole("button", { name: "Save & Mark for Review", exact: true }).click();
      await page.getByRole("button", { name: "Next", exact: true }).click();

      await expect(page.getByText(QUESTION_STEMS.numerical)).toBeVisible();
      await page.getByRole("button", { name: "4", exact: true }).click();
      await page.getByRole("button", { name: "2", exact: true }).click();
      await page.getByRole("button", { name: "0", exact: true }).click();
      await expect(page.getByLabel("Your answer")).toHaveValue("420");
      await page.getByRole("button", { name: "Save & Next", exact: true }).click();

      await page.getByRole("button", { name: "Mark for Review & Next", exact: true }).click();
      await expect(page.getByRole("heading", { name: "Question 4" })).toBeVisible();

      await expect(await chip(page, 1, "Answered")).toBeVisible();
      await expect(await chip(page, 2, "Answered and marked for review")).toBeVisible();
      await expect(await chip(page, 3, "Answered")).toBeVisible();
      await closePalette(page);

      await page.getByRole("button", { name: "Submit", exact: true }).click();
      const summary = page.getByRole("dialog", { name: "Submit your test?" });
      // On a phone each cell shows its column label through CSS, which joins the row's name, so check the cells.
      const physicsA = summary.getByRole("row", { name: /^Physics: A\b/ });
      await expect(physicsA).toBeVisible();
      await expect(physicsA.getByRole("cell")).toHaveText(["2", "0", "1", "1", "0"]);
      await expectNoAccessibilityViolations(page);
      await summary.getByRole("button", { name: "Submit test" }).click();

      await expect(page).toHaveURL(new RegExp(`#/student/results/${attemptId}$`));
      expect((await loadAttempt(api, attemptId)).status).toBe("SUBMITTED");
    });

    test("answers given while offline are kept and sent when the connection returns", async ({ page, context, admin }) => {
      const { testId, api } = await studentWithPaper(admin, page, 30);
      const attemptId = await startTest(page, testId);

      await context.setOffline(true);
      await page.getByRole("radio", { name: /Newton/ }).check();
      await page.getByRole("button", { name: "Save & Next", exact: true }).click();
      // The toast region is a status region too, so pick the offline banner by its text.
      await expect(page.getByRole("status").filter({ hasText: "Offline" })).toContainText("Offline. Your answers will be saved when you are back online.");
      await expectNoSideScroll(page);

      await context.setOffline(false);
      await expect(page.getByText("Offline. Your answers will be saved")).toBeHidden({ timeout: 15_000 });
      await expect
        .poll(async () => (await loadAttempt(api, attemptId)).responses.some((r) => r.response?.selected?.[0] === "A"))
        .toBe(true);
    });

    test("after a reload the saved answers and the remaining time come back", async ({ page, admin }) => {
      const { testId, api } = await studentWithPaper(admin, page, 30);
      const attemptId = await startTest(page, testId);

      await page.getByRole("radio", { name: /Newton/ }).check();
      await page.getByRole("button", { name: "Save & Next", exact: true }).click();
      await page.getByRole("button", { name: "Mark for Review & Next", exact: true }).click();
      await page.getByRole("button", { name: "4", exact: true }).click();
      await page.getByRole("button", { name: "2", exact: true }).click();
      await page.getByRole("button", { name: "Save & Next", exact: true }).click();
      await expect
        .poll(async () => (await loadAttempt(api, attemptId)).responses.filter((r) => r.state !== "NOT_VISITED").length)
        .toBeGreaterThanOrEqual(3);

      await page.waitForTimeout(3_000); // lets the clock move so that a reset to the full 30 minutes would show
      const before = await secondsLeft(page);
      await page.reload();

      await expect(page.getByRole("timer", { name: "Time left" })).toBeVisible();
      const after = await secondsLeft(page);
      expect(after).toBeLessThanOrEqual(before);
      expect(after).toBeGreaterThan(before - 30);
      expect(after).toBeLessThan(30 * 60 - 2);

      await expect(await chip(page, 1, "Answered")).toBeVisible();
      await expect(await chip(page, 2, "Marked for review")).toBeVisible();
      await expect(await chip(page, 3, "Answered")).toBeVisible();
      await openQuestion(page, 1, "Answered");
      await expect(page.getByRole("radio", { name: /Newton/ })).toBeChecked();
      await openQuestion(page, 3, "Answered");
      await expect(page.getByLabel("Your answer")).toHaveValue("42");
    });

    test("when the time runs out the attempt is submitted automatically", async ({ page, admin }) => {
      test.setTimeout(150_000);
      const { testId, api } = await studentWithPaper(admin, page, 1);
      const attemptId = await startTest(page, testId);
      await page.getByRole("radio", { name: /Newton/ }).check();
      await page.getByRole("button", { name: "Save & Next", exact: true }).click();

      await expect(page.getByText("Time is up. Your test has been submitted.")).toBeVisible({ timeout: 90_000 });
      await expectNoAccessibilityViolations(page);
      await expectNoSideScroll(page);
      const attempt = await loadAttempt(api, attemptId);
      expect(attempt.status).toBe("AUTO_SUBMITTED");
      expect(attempt.responses.some((r) => r.response?.selected?.[0] === "A")).toBe(true);
    });
  });
}
