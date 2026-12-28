import type { Page } from "@playwright/test";
import {
  ApiSession,
  createStudent,
  expect,
  expectNoAccessibilityViolations,
  giveConsent,
  moveClock,
  scheduleLiveTest,
  seedPaper,
  settleStudent,
  signInThroughThePage,
  test,
  uniqueTag,
} from "./support";

const PASSWORD = "a-password-only-asha-knows";
const MINUTE = 60_000;

interface LiveAttempt {
  id: number;
  status: string;
  startedAt: string;
  endsAt: string;
}

async function consentingStudent(admin: ApiSession, name: string) {
  const student = await createStudent(admin, name);
  await settleStudent(student, PASSWORD);
  giveConsent(student);
  return { student, api: await ApiSession.signIn(student.email, PASSWORD) };
}

/** A paper of 30 minutes, put into a window from `start` to `end` minutes after a base far from the real time. */
async function liveTestIn(admin: ApiSession, base: Date, start: number, end: number) {
  const tag = uniqueTag();
  const testId = await seedPaper(tag, 30);
  const title = `Live mock ${tag}`;
  // Other journeys leave their own live tests behind, so a journey finds its test by this unique title.
  return { ...(await scheduleLiveTest(admin, testId, title, base, start, end)), title };
}

function baseTime(): Date {
  // A distinct day for every journey, so leftover live tests of earlier journeys never overlap this one.
  return new Date(Date.now() + (30 + Math.floor(Math.random() * 300)) * 24 * 60 * MINUTE);
}

async function startFromApi(api: ApiSession, liveTestId: number): Promise<Response> {
  return api.request("POST", `/live-tests/${liveTestId}/attempts`);
}

async function openHome(page: Page, email: string) {
  await signInThroughThePage(page, email, PASSWORD);
  await expect(page.getByRole("heading", { name: "Live tests" })).toBeVisible();
}

test.describe("live tests", () => {
  test("a scheduled test is listed for the student with a countdown and cannot be started too early", async ({ page, admin }) => {
    const base = baseTime();
    await moveClock(admin, base);
    const { student, api } = await consentingStudent(admin, "Asha Rao");
    const liveTest = await liveTestIn(admin, base, 10, 70);

    await openHome(page, student.email);
    const row = page.getByRole("listitem").filter({ hasText: liveTest.title });
    await expect(row).toBeVisible();
    await expect(row.getByRole("button", { name: "Start test" })).toBeDisabled();
    await expect(row.getByRole("timer")).toBeVisible();
    await expectNoAccessibilityViolations(page);

    const early = await startFromApi(api, liveTest.id);
    expect(early.status).toBe(409);
    expect(((await early.json()) as { code: string }).code).toBe("LIVE_TEST_WINDOW");
  });

  test("the start button opens when the clock reaches the start time", async ({ page, admin }) => {
    const base = baseTime();
    await moveClock(admin, base);
    const { student } = await consentingStudent(admin, "Asha Rao");
    const liveTest = await liveTestIn(admin, base, 10, 70);
    await moveClock(admin, new Date(base.getTime() + 11 * MINUTE));
    await openHome(page, student.email);
    const row = page.getByRole("listitem").filter({ hasText: liveTest.title });
    await expect(row.getByRole("button", { name: "Start test" })).toBeEnabled();
    await row.getByRole("button", { name: "Start test" }).click();
    await expect(page.getByRole("heading", { name: "Question 1" })).toBeVisible();
  });

  test("a late start ends at the common end time, and the job submits both attempts when the window ends", async ({ admin }) => {
    const base = baseTime();
    await moveClock(admin, base);
    const first = await consentingStudent(admin, "Asha Rao");
    const second = await consentingStudent(admin, "Vikram Nair");
    const liveTest = await liveTestIn(admin, base, 5, 65);

    await moveClock(admin, new Date(base.getTime() + 6 * MINUTE));
    const firstAttempt = (await (await startFromApi(first.api, liveTest.id)).json()) as LiveAttempt;
    await moveClock(admin, new Date(base.getTime() + 26 * MINUTE));
    const secondResponse = await startFromApi(second.api, liveTest.id);
    expect(secondResponse.ok).toBe(true);
    const secondAttempt = (await secondResponse.json()) as LiveAttempt;

    // Twenty minutes apart, yet both end when the window does, not 30 minutes after their own start.
    expect(new Date(secondAttempt.startedAt).getTime() - new Date(firstAttempt.startedAt).getTime()).toBeGreaterThan(
      19 * MINUTE,
    );
    expect(new Date(firstAttempt.endsAt).getTime()).toBe(new Date(liveTest.endTime).getTime());
    expect(secondAttempt.endsAt).toBe(firstAttempt.endsAt);

    await moveClock(admin, new Date(base.getTime() + 66 * MINUTE));
    for (const [student, attempt] of [[first, firstAttempt], [second, secondAttempt]] as const) {
      await expect
        .poll(async () => ((await (await student.api.request("GET", `/attempts/${attempt.id}`)).json()) as LiveAttempt).status, {
          timeout: 30_000,
        })
        .toBe("AUTO_SUBMITTED");
    }
  });

  test("a student cannot start once the window has ended", async ({ admin }) => {
    const base = baseTime();
    await moveClock(admin, base);
    const { api } = await consentingStudent(admin, "Asha Rao");
    const liveTest = await liveTestIn(admin, base, 5, 65);

    await moveClock(admin, new Date(base.getTime() + 66 * MINUTE));
    const late = await startFromApi(api, liveTest.id);
    expect(late.status).toBe(409);
  });

  test("the leaderboard waits for the end and then lists the students who took the test", async ({ page, admin }) => {
    const base = baseTime();
    await moveClock(admin, base);
    const first = await consentingStudent(admin, "Asha Rao");
    const second = await consentingStudent(admin, "Vikram Nair");
    const liveTest = await liveTestIn(admin, base, 5, 65);

    await moveClock(admin, new Date(base.getTime() + 6 * MINUTE));
    expect((await startFromApi(first.api, liveTest.id)).ok).toBe(true);
    expect((await startFromApi(second.api, liveTest.id)).ok).toBe(true);

    await signInThroughThePage(page, first.student.email, PASSWORD);
    await expect(page.getByRole("heading", { name: "Live tests" })).toBeVisible();
    await page.goto(`/#/student/leaderboard/${liveTest.id}`);
    await expect(page.getByText("Ranks open when the test ends")).toBeVisible();
    await expectNoAccessibilityViolations(page);

    await moveClock(admin, new Date(base.getTime() + 66 * MINUTE));
    await expect
      .poll(
        async () => {
          const response = await first.api.request("GET", `/live-tests/${liveTest.id}/leaderboard`);
          return response.ok ? ((await response.json()) as { participantCount: number }).participantCount : -1;
        },
        { timeout: 30_000 },
      )
      .toBe(2);
    await page.reload();
    await expect(page.getByText("Ranks open when the test ends")).toBeHidden();
    await expect(page.getByRole("heading", { name: /Live mock/ })).toBeVisible();
    await expect(page.getByText(/of 2$|2 took this test/)).toBeVisible();
    await expectNoAccessibilityViolations(page);
  });
});
