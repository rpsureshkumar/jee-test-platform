import { expect, test, type Page } from "@playwright/test";

const names = ["Asha Rao", "Vikram Nair", "Isha Menon", "Rohan Das", "Kavya Iyer", "Arjun Mehta"];
const students = names.map((displayName, i) => ({
  id: i + 1,
  displayName,
  email: `${displayName.split(" ")[0].toLowerCase()}@example.com`,
  targetExam: (["MAIN", "ADVANCED", "BOTH"] as const)[i % 3],
  targetYear: 2027 + (i % 2),
  parentName: "Meera " + displayName.split(" ")[1],
  parentEmail: `parent${i + 1}@example.com`,
  parentPhone: null,
  status: i === 5 ? "DISABLED" : "ACTIVE",
  plan: "FREE",
  mustChangePassword: i < 2,
  consented: i === 2 || i === 3,
  consentStatus: (["WAITING", "WAITING", "GIVEN", "GIVEN", "WITHDRAWN", "WAITING"] as const)[i],
  consentedAt: i === 2 || i === 3 || i === 4 ? "2026-03-05T10:00:00Z" : null,
}));

const sizes = [
  { suffix: "desktop", width: 1440, height: 900 },
  { suffix: "mobile", width: 375, height: 812 },
];

const person = (role: "ADMIN" | "STUDENT") => ({
  id: 1,
  role,
  displayName: role === "ADMIN" ? "Meera Iyer" : "Aarav Sharma",
  email: "person@example.com",
});

async function answerAuth(page: Page, role: "ADMIN" | "STUDENT" | null) {
  await page.route("**/api/auth/me", (route) =>
    role
      ? route.fulfill({ json: person(role) })
      : route.fulfill({ status: 401, json: { status: 401, message: "Not signed in" } }),
  );
}

for (const size of sizes) {
  test.describe(size.suffix, () => {
    test.use({ viewport: { width: size.width, height: size.height } });

    test(`sign-in ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, null);
      await page.goto("/");
      await expect(page.getByRole("heading", { name: "Sign in" })).toBeVisible();
      await page.screenshot({ path: `../.screenshots/sign-in-${size.suffix}.png`, fullPage: true });
    });

    test(`sign-in wrong password ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, null);
      await page.route("**/api/auth/sign-in", (route) =>
        route.fulfill({ status: 401, json: { status: 401, message: "Bad credentials" } }),
      );
      await page.goto("/");
      await page.getByLabel("Email").fill("aarav@example.com");
      await page.getByLabel("Password").fill("wrong-password");
      await page.getByRole("button", { name: "Sign in" }).click();
      await expect(page.getByText("Email or password is wrong")).toBeVisible();
      await expect(page.getByLabel("Password")).toHaveValue("");
      await page.screenshot({ path: `../.screenshots/sign-in-error-${size.suffix}.png`, fullPage: true });
    });

    test(`change password ${size.suffix}`, async ({ page }) => {
      await page.route("**/api/auth/me", (route) =>
        route.fulfill({ json: { ...person("STUDENT"), mustChangePassword: true } }),
      );
      await page.goto("/");
      await expect(page.getByRole("heading", { name: "Choose a new password" })).toBeVisible();
      await page.screenshot({ path: `../.screenshots/change-password-${size.suffix}.png`, fullPage: true });
    });

    test(`change password short ${size.suffix}`, async ({ page }) => {
      await page.route("**/api/auth/me", (route) =>
        route.fulfill({ json: { ...person("STUDENT"), mustChangePassword: true } }),
      );
      await page.goto("/");
      await page.getByLabel("Temporary password").fill("Temp-pass-1");
      await page.getByLabel("New password").fill("abc123");
      await page.getByRole("button", { name: "Save password" }).click();
      await expect(page.getByText("Use at least 10 characters").first()).toBeVisible();
      await page.screenshot({ path: `../.screenshots/change-password-error-${size.suffix}.png`, fullPage: true });
    });

    test(`access denied ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      await page.goto("/#/admin/students");
      await expect(page.getByText("You do not have access to this page")).toBeVisible();
      await page.screenshot({ path: `../.screenshots/access-denied-${size.suffix}.png`, fullPage: true });
    });

    test(`student home ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      await page.route("**/api/me/consent", (route) => route.fulfill({ json: { given: false } }));
      await page.goto("/#/student/home");
      await expect(page.getByText("Aarav Sharma").first()).toBeVisible();
      await expect(page.getByText("Waiting for your parent's consent")).toBeVisible();
      await page.screenshot({ path: `../.screenshots/student-home-${size.suffix}.png`, fullPage: true });
    });

    test(`progress ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      const subj = (subject: string, percentage: number) => ({ subject, marks: percentage, maxMarks: 100, percentage });
      const rows: [string, string, number, number, number, number][] = [
        ["JEE Main 2024 Paper 1", "2026-10-04", 38, 45, 30, 40],
        ["Chapter test: Kinematics", "2026-10-18", 46, 50, 41, 47],
        ["JEE Main 2023 Paper 1", "2026-11-02", 52, 60, 44, 52],
        ["JEE Main 2022 Paper 1", "2026-11-20", 49, 55, 40, 51],
        ["JEE Main 2024 Paper 2", "2026-12-10", 61, 66, 55, 62],
      ];
      const scorePoints = rows.map(([testTitle, d, ph, ch, ma, pct], i) => ({
        attemptId: i + 1, testId: i + 1, testTitle, submittedAt: `${d}T10:00:00Z`,
        marks: pct * 3, maxMarks: 300, percentage: pct,
        subjects: [subj("Physics", ph), subj("Chemistry", ch), subj("Mathematics", ma)],
      }));
      const weakChapters = [
        { subject: "Mathematics", chapter: "kinematics", questionsSeen: 12, correctCount: 3, accuracyPercentage: 25 },
        { subject: "Physics", chapter: "kinematics", questionsSeen: 12, correctCount: 4, accuracyPercentage: 33 },
        { subject: "Chemistry", chapter: "chemical-bonding", questionsSeen: 9, correctCount: 4, accuracyPercentage: 44 },
        { subject: "Physics", chapter: "thermodynamics", questionsSeen: 10, correctCount: 5, accuracyPercentage: 50 },
      ];
      await page.route("**/api/students/me/progress", (route) =>
        route.fulfill({ json: { studentId: 1, scorePoints, weakChapters, attemptsConsidered: 5 } }));
      await page.goto("/#/student/progress");
      await expect(page.getByText("Weak chapters").first()).toBeVisible();
      await page.screenshot({ path: `../.screenshots/progress-${size.suffix}.png`, fullPage: true });
    });

    test(`progress empty ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      await page.route("**/api/students/me/progress", (route) =>
        route.fulfill({ json: { studentId: 1, scorePoints: [], weakChapters: [], attemptsConsidered: 0 } }));
      await page.goto("/#/student/progress");
      await expect(page.getByText("Take a test to see your progress")).toBeVisible();
      await page.screenshot({ path: `../.screenshots/progress-empty-${size.suffix}.png`, fullPage: true });
    });

    test(`student home live tests ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      await page.route("**/api/me/consent", (route) => route.fulfill({ json: { given: true } }));
      const now = Date.now();
      const iso = (ms: number) => new Date(now + ms).toISOString();
      const base = { durationMinutes: 180, joined: false, attemptId: null };
      await page.route("**/api/live-tests/upcoming", (route) =>
        route.fulfill({
          json: {
            serverNow: iso(0),
            liveTests: [
              { ...base, id: 1, title: "Sunday mock", startTime: iso(3_725_000), endTime: iso(14_525_000), status: "SCHEDULED" },
              { ...base, id: 2, title: "Chemistry sprint", startTime: iso(-86_400_000), endTime: iso(-75_600_000), status: "ENDED" },
              { ...base, id: 3, title: "Physics sprint", startTime: iso(-172_800_000), endTime: iso(-162_000_000), status: "ENDED", joined: true, attemptId: 4 },
            ],
          },
        }),
      );
      await page.goto("/#/student/home");
      await expect(page.getByText("You missed this test")).toBeVisible();
      await expect(page.getByRole("button", { name: "Start test" })).toBeDisabled();
      await page.screenshot({ path: `../.screenshots/student-home-live-tests-${size.suffix}.png`, fullPage: true });
    });

    test(`tests page ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      const papers = [2024, 2023, 2022].flatMap((year, i) =>
        ["MAIN", "ADVANCED"].map((exam, j) => ({
          id: i * 2 + j + 1, kind: "FULL_PAPER", examPattern: exam,
          title: `JEE ${exam === "MAIN" ? "Main" : "Advanced"} ${year} Paper 1`,
          durationMinutes: 180, questionCount: exam === "MAIN" ? 75 : 54, totalMarks: exam === "MAIN" ? 300 : 180,
        })));
      await page.route("**/api/tests?kind=FULL_PAPER", (route) => route.fulfill({ json: papers }));
      await page.route("**/api/tests/chapter", (route) =>
        route.fulfill({ status: 422, json: { code: "NOT_ENOUGH_QUESTIONS", message: "Only 6 questions are available for these chapters" } }));
      await page.goto("/#/student/tests");
      await expect(page.getByText("JEE Main 2024 Paper 1", { exact: true })).toBeVisible();
      await page.screenshot({ path: `../.screenshots/tests-${size.suffix}.png`, fullPage: true });
      await page.getByRole("checkbox", { name: "Kinematics" }).check();
      await page.getByRole("button", { name: "Create test" }).click();
      await expect(page.getByText("Only 6 questions are available for these chapters")).toBeVisible();
      await page.screenshot({ path: `../.screenshots/tests-error-${size.suffix}.png`, fullPage: true });
    });

    test(`result ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      const b = { questionCount: 25, correct: 15, wrong: 6, partial: 0, unattempted: 4, accuracy: 71, timeSpentSeconds: 3000, secondsPerQuestion: 120 };
      const subjects = [["Physics", 52], ["Chemistry", 61], ["Mathematics", 47]].map(([subject, marks]) => ({ subject, marks, breakdown: b }));
      const q = (i: number, outcome: string, subject: string) => ({
        questionId: i, questionKey: `q${i}`, section: "Single correct", position: i, subject, type: "SINGLE",
        stem: "A body of mass $m$ moves with speed $v$. Find its kinetic energy.",
        myResponse: outcome === "UNATTEMPTED" ? null : { selected: ["B"] }, correctAnswer: { selected: [outcome === "WRONG" ? "C" : "B"] },
        outcome, marks: outcome === "CORRECT" ? 4 : outcome === "WRONG" ? -1 : 0, timeSpentSeconds: 95,
        solution: "Kinetic energy is $\\frac{1}{2}mv^2$.",
      });
      await page.route("**/api/attempts/7/result", (route) => route.fulfill({ json: {
        attemptId: 7, testTitle: "JEE Main 2024 Paper 1", status: "SUBMITTED", submittedAt: "2026-12-28T06:00:00Z",
        marks: 160, total: b, subjects,
        questions: [q(1, "CORRECT", "Physics"), q(2, "WRONG", "Chemistry"), q(3, "UNATTEMPTED", "Mathematics")],
      } }));
      await page.goto("/#/student/results/7");
      await expect(page.getByText("JEE Main 2024 Paper 1")).toBeVisible();
      await page.getByText("Q2 · Chemistry").click();
      await expect(page.locator("details[open]").getByText("Solution")).toBeVisible();
      await page.screenshot({ path: `../.screenshots/result-${size.suffix}.png`, fullPage: true });
      await page.getByRole("button", { name: "Wrong" }).click();
      await page.screenshot({ path: `../.screenshots/result-wrong-${size.suffix}.png`, fullPage: true });
    });

    test(`result held ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      await page.route("**/api/attempts/7/result", (route) => route.fulfill({ status: 409,
        json: { status: 409, code: "RESULT_NOT_READY", message: "The result will be shown when the live test ends" } }));
      await page.route("**/api/attempts/7", (route) => route.fulfill({ json: { id: 7, endsAt: "2026-12-28T06:30:00Z" } }));
      await page.goto("/#/student/results/7");
      await expect(page.getByText("Results open when the live test ends at 12:00")).toBeVisible();
      await page.screenshot({ path: `../.screenshots/result-held-${size.suffix}.png`, fullPage: true });
    });

    test(`instructions ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      const sections = ["Physics", "Chemistry", "Mathematics"].flatMap((subject, i) => [
        { name: "Single correct", subject, position: i * 2 + 1, questionCount: 20, maxMarks: 80,
          markingScheme: { correct: 4, wrong: -1, unattempted: 0 } },
        { name: "Numerical value", subject, position: i * 2 + 2, questionCount: 5, maxMarks: 20,
          markingScheme: { correct: 4, wrong: 0, unattempted: 0 } },
      ]);
      const paper = { id: 1, kind: "FULL_PAPER", examPattern: "MAIN", title: "JEE Main 2024 Paper 1",
        durationMinutes: 180, questionCount: 75, totalMarks: 300, sections };
      await page.route("**/api/tests?kind=FULL_PAPER", (route) => route.fulfill({ json: [paper] }));
      await page.route("**/api/tests/1/attempts", (route) =>
        route.fulfill({ status: 403, json: { status: 403, message: "Consent needed" } }));
      await page.goto("/#/student/tests/1");
      await expect(page.getByRole("heading", { name: "JEE Main 2024 Paper 1" })).toBeVisible();
      await page.screenshot({ path: `../.screenshots/instructions-${size.suffix}.png`, fullPage: true });
      await page.getByRole("checkbox").check();
      await page.getByRole("button", { name: "Start test" }).click();
      await expect(page.getByText("Your parent's consent is needed before your first test")).toBeVisible();
      await page.screenshot({ path: `../.screenshots/instructions-consent-${size.suffix}.png`, fullPage: true });
    });
  });
}

async function open(page: Page, list: unknown[], failResend = false) {
  await page.route("**/api/**", async (route) => {
    const { pathname } = new URL(route.request().url());
    const method = route.request().method();
    if (pathname.endsWith("/consent-link") && method === "POST") {
      return failResend
        ? route.fulfill({ status: 502, json: { status: 502, message: "We could not send the email. Try again later." } })
        : route.fulfill({ status: 204 });
    }
    if (pathname === "/api/auth/me") return route.fulfill({ json: person("ADMIN") });
    if (pathname === "/api/admin/students" && method === "GET") return route.fulfill({ json: list });
    if (pathname === "/api/admin/students" && method === "POST") {
      return route.fulfill({ json: { student: students[0], temporaryPassword: "Temp-Pass-123" } });
    }
    return route.fulfill({ status: 404, json: { message: "No fixture for " + pathname } });
  });
  await page.goto("/#/admin/students");
}

for (const size of sizes) {
  test(`students ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await open(page, students);
    await expect(page.getByText("Asha Rao").first()).toBeVisible();
    await page.screenshot({ path: `../.screenshots/students-${size.suffix}.png`, fullPage: true });
    await page.getByRole("button", { name: "Add student" }).first().click();
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.screenshot({ path: `../.screenshots/students-form-${size.suffix}.png` });
  });
}

for (const size of sizes) {
  for (const failed of [false, true]) {
    const kind = failed ? "error" : "sent";
    test(`students resend ${kind} ${size.suffix}`, async ({ page }) => {
      await page.setViewportSize({ width: size.width, height: size.height });
      await open(page, students, failed);
      await page.getByRole("button", { name: /Resend/ }).first().click();
      await expect(
        page.getByText(failed ? "Could not send the email. Try again later." : "Consent link sent to parent1@example.com"),
      ).toBeVisible();
      await page.screenshot({ path: `../.screenshots/students-resend-${kind}-${size.suffix}.png`, fullPage: true });
    });
  }
}

test("students empty", async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await open(page, []);
  await expect(page.getByText("No students yet")).toBeVisible();
  await page.screenshot({ path: "../.screenshots/students-empty-desktop.png", fullPage: true });
});

const consentNotice = {
  studentName: "Asha Rao",
  noticeVersion: "1",
  noticeText:
    "We store your child's test answers, scores and time spent so that we can show progress. We do not track or show advertising to students. You can withdraw consent at any time by writing to us.",
  expiresAt: "2027-01-01T00:00:00Z",
};

for (const size of sizes) {
  test(`consent ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await page.route("**/api/consent/good", (route) =>
      route.request().method() === "POST"
        ? route.fulfill({ json: { noticeVersion: "1" } })
        : route.fulfill({ json: consentNotice }),
    );
    await page.goto("/consent/good");
    await expect(page.getByRole("button", { name: "I agree" })).toBeVisible();
    await page.screenshot({ path: `../.screenshots/consent-${size.suffix}.png`, fullPage: true });
    await page.getByLabel("Your name").fill("Meera Rao");
    await page.getByRole("button", { name: "I agree" }).click();
    await expect(page.getByText("Thank you. Your consent is recorded.")).toBeVisible();
    await page.screenshot({ path: `../.screenshots/consent-done-${size.suffix}.png`, fullPage: true });
  });

  test(`consent expired ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await page.route("**/api/consent/old", (route) =>
      route.fulfill({ status: 410, json: { status: 410, code: "GONE", message: "This link has expired. Ask for a new one." } }),
    );
    await page.goto("/consent/old");
    await expect(page.getByText("This link has expired. Ask for a new one.")).toBeVisible();
    await expect(page.getByRole("button", { name: "I agree" })).toHaveCount(0);
    await page.screenshot({ path: `../.screenshots/consent-expired-${size.suffix}.png`, fullPage: true });
  });
}

test("students temporary password", async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await open(page, students);
  await page.getByRole("button", { name: "Add student" }).first().click();
  await page.getByLabel("Name", { exact: true }).fill("New Student");
  await page.getByLabel("Email", { exact: true }).fill("new@example.com");
  await page.getByLabel("Parent name").fill("Parent");
  await page.getByLabel("Parent email").fill("parent@example.com");
  await page.getByRole("button", { name: "Add student" }).last().click();
  await expect(page.getByText("Temp-Pass-123")).toBeVisible();
  await page.screenshot({ path: "../.screenshots/students-password-mobile.png" });
});

const subjects = ["Physics", "Chemistry", "Mathematics"];
const questionRows = Array.from({ length: 20 }, (_, i) => ({
  id: i + 1,
  questionId: `adv-2024-p1-${subjects[i % 3].slice(0, 3).toLowerCase()}-${String(i + 1).padStart(2, "0")}`,
  exam: "JEE Advanced",
  year: 2024,
  subject: subjects[i % 3],
  chapter: ["ray-optics", "phenols", "calculus"][i % 3],
  topic: "topic",
  difficulty: (["easy", "medium", "hard"] as const)[i % 3],
  type: (["single", "multiple", "numerical"] as const)[i % 3],
  status: "approved",
  stem: "A particle of mass $m$ moves along a line with velocity $v$ and the ratio $\\frac{a}{b}$ is measured at each step of the experiment",
}));
const questionPage = {
  questions: questionRows, page: 1, pageSize: 20, total: 46,
  chapterCounts: [
    { subject: "Physics", chapter: "ray-optics", count: 16 },
    { subject: "Chemistry", chapter: "phenols", count: 15 },
    { subject: "Mathematics", chapter: "calculus", count: 15 },
  ],
};
const questionDetail = {
  ...questionRows[0], paper: 1, number: 7,
  stem: "A ray enters a prism as shown. Find $\\frac{\\sin i}{\\sin r}$ for the list shown, given $$n = \\sqrt{2}$$ and $\\ce{H2SO4}$.",
  options: [{ key: "A", text: "$\\sqrt{2}$" }, { key: "B", text: "$\\frac{3}{2}$" }, { key: "C", text: "2" }, { key: "D", text: "1" }],
  answer: { accepted: [["B"]], range: null, integer: false, keyText: "(B)" },
  solution: "By Snell's law, $n=\\frac{\\sin i}{\\sin r}$, so the answer is (B).",
  media: [{ url: "/question-media/prism.svg", altText: "Ray passing through a prism" }],
};
const importSummary = {
  imported: 3, unchanged: 40, skipped: 1, failed: 2,
  skippedFiles: [{ file: "physics/old.yaml", reason: "draft status" }],
  failures: [
    { file: "physics/ray-optics/adv-2024-p1-phy-07.yaml", reason: "chapter foo is not in the chapter list for Physics" },
    { file: "maths/calculus/adv-2024-p1-mat-08.yaml", reason: "answer does not match type single" },
  ],
};

async function openQuestions(page: Page, list: unknown) {
  await page.route("**/question-media/**", (route) =>
    route.fulfill({
      contentType: "image/svg+xml",
      body: '<svg xmlns="http://www.w3.org/2000/svg" width="320" height="180"><rect width="320" height="180" fill="#eef"/><polygon points="110,150 160,30 210,150" fill="none" stroke="#223" stroke-width="3"/><line x1="20" y1="90" x2="135" y2="90" stroke="#c33" stroke-width="3"/></svg>',
    }),
  );
  await page.route("**/api/**", (route) => {
    const { pathname } = new URL(route.request().url());
    const method = route.request().method();
    if (pathname === "/api/auth/me") return route.fulfill({ json: person("ADMIN") });
    if (pathname === "/api/admin/questions" && method === "GET") return route.fulfill({ json: list });
    if (pathname === "/api/admin/questions/1") return route.fulfill({ json: questionDetail });
    if (pathname === "/api/admin/questions/import") return route.fulfill({ json: importSummary });
    return route.fulfill({ status: 404, json: { message: "No fixture for " + pathname } });
  });
  await page.goto("/#/admin/questions");
}

for (const size of sizes) {
  test(`questions ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await openQuestions(page, questionPage);
    await expect(page.getByText(questionRows[0].questionId).first()).toBeVisible();
    await page.screenshot({ path: `../.screenshots/questions-${size.suffix}.png`, fullPage: true });
    const noScroll = await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth);
    expect(noScroll).toBe(true);
    const eye = await page.getByRole("button", { name: `Preview ${questionRows[0].questionId}` }).boundingBox();
    expect(eye!.x + eye!.width).toBeLessThanOrEqual(size.width);
    const tops = await page.locator(".filter-grid > *").evaluateAll((els) => els.map((e) => Math.round(e.getBoundingClientRect().top)));
    if (size.width >= 1024) expect(new Set(tops).size).toBe(1);
    await page.getByRole("button", { name: `Preview ${questionRows[0].questionId}` }).click();
    const preview = page.getByRole("article", { name: `Question ${questionRows[0].questionId}` });
    await expect(preview.locator(".katex").first()).toBeVisible();
    await expect(preview.getByRole("img", { name: "Ray passing through a prism" })).toBeVisible();
    await page.screenshot({ path: `../.screenshots/questions-preview-${size.suffix}.png`, fullPage: true });
    await page.getByRole("button", { name: "Import questions" }).click();
    await expect(page.getByRole("dialog", { name: "Import finished" })).toBeVisible();
    await page.screenshot({ path: `../.screenshots/questions-import-${size.suffix}.png` });
  });
}

test("questions empty", async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await openQuestions(page, { ...questionPage, questions: [], total: 0, chapterCounts: [] });
  await expect(page.getByText("No questions found")).toBeVisible();
  await page.screenshot({ path: "../.screenshots/questions-empty-desktop.png", fullPage: true });
});

const liveBase = { testId: 7, testKind: "FULL_PAPER", durationMinutes: 180, invitedStudentCount: 6 };
const liveTests = [
  { ...liveBase, id: 1, title: "Sunday mock", startTime: "2026-12-27T09:00:00+05:30", endTime: "2026-12-27T13:00:00+05:30", status: "LIVE" },
  { ...liveBase, id: 2, title: "Next week mock", startTime: "2027-01-03T09:00:00+05:30", endTime: "2027-01-03T13:00:00+05:30", status: "SCHEDULED" },
  { ...liveBase, id: 3, title: "Last week mock", startTime: "2026-12-20T09:00:00+05:30", endTime: "2026-12-20T13:00:00+05:30", status: "ENDED" },
];
const participants = names.map((displayName, i) => ({
  studentId: i + 1,
  displayName,
  status: (["SUBMITTED", "SUBMITTED", "IN_PROGRESS", "IN_PROGRESS", "NOT_STARTED", "NOT_STARTED"] as const)[i],
}));

async function openLiveTests(page: Page, list: unknown) {
  await page.route("**/api/**", (route) => {
    const { pathname, search } = new URL(route.request().url());
    if (pathname === "/api/auth/me") return route.fulfill({ json: person("ADMIN") });
    if (pathname === "/api/admin/live-tests") return route.fulfill({ json: list });
    if (pathname === "/api/admin/live-tests/1/participants") return route.fulfill({ json: participants });
    if (pathname === "/api/tests" && search.includes("FULL_PAPER"))
      return route.fulfill({ json: [{ id: 7, kind: "FULL_PAPER", examPattern: "MAIN", title: "JEE Main Paper", durationMinutes: 180, questionCount: 75, totalMarks: 300 }] });
    return route.fulfill({ status: 404, json: { message: "No fixture for " + pathname } });
  });
  await page.goto("/#/admin/live-tests");
}

for (const size of sizes) {
  test(`live tests ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await openLiveTests(page, liveTests);
    await expect(page.getByText("Sunday mock")).toBeVisible();
    await page.screenshot({ path: `../.screenshots/live-tests-${size.suffix}.png`, fullPage: true });
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    await page.getByRole("button", { name: "View students for Sunday mock" }).click();
    const dialog = page.getByRole("dialog");
    await expect(dialog.getByText("Asha Rao")).toBeVisible();
    await expect(dialog.getByText("Submitted").first()).toBeVisible();
    await expect(dialog.getByText("In progress").first()).toBeVisible();
    await expect(dialog.getByText("Not started").first()).toBeVisible();
    await page.screenshot({ path: `../.screenshots/live-tests-students-${size.suffix}.png` });
    await page.keyboard.press("Escape");
    await page.getByRole("button", { name: /Schedule/ }).first().click();
    const form = page.getByRole("dialog");
    await form.getByLabel("Title").fill("Past mock");
    await form.getByLabel("Start time").fill("2020-01-01T09:00");
    await form.getByLabel("End time").fill("2020-01-01T12:00");
    await form.getByRole("button", { name: "Schedule" }).click();
    await expect(form.getByText("Start time must be in the future")).toBeVisible();
    await page.screenshot({ path: `../.screenshots/live-tests-form-error-${size.suffix}.png` });
  });
}

test("live tests empty", async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await openLiveTests(page, []);
  await page.waitForTimeout(500);
  await page.screenshot({ path: "../.screenshots/live-tests-empty-desktop.png", fullPage: true });
});

const longFormula = "$$" + Array.from({ length: 14 }, (_, i) => `\\frac{x_{${i}}^{2}+y_{${i}}}{z_{${i}}}`).join("+") + "$$";
const attemptQuestions = Array.from({ length: 6 }, (_, i) => ({
  id: i + 1,
  questionId: `main-2024-q-${i + 1}`,
  section: i < 4 ? "Single correct" : "Numerical value",
  position: i + 1,
  subject: "Physics",
  type: i < 4 ? "single" : "numerical",
  stem: i === 0 ? `Evaluate ${longFormula} for the values given.` : `Question ${i + 1}: find $\\frac{a}{b}$.`,
  options: i < 4 ? [{ key: "A", text: "$1$" }, { key: "B", text: "$2$" }, { key: "C", text: "$3$" }, { key: "D", text: "$4$" }] : null,
}));
const attemptDetail = {
  id: 7, testId: 1, testTitle: "JEE Main 2024 Paper 1", status: "IN_PROGRESS",
  endsAt: new Date(Date.now() + 10_800_000).toISOString(), serverNow: new Date().toISOString(), secondsRemaining: 10800,
  questions: attemptQuestions,
  responses: [{ questionId: 3, response: { selected: ["B"] }, state: "ANSWERED_MARKED", timeSpentSeconds: 20, savedAt: "2026-12-27T00:00:00Z" }],
};

for (const size of [{ suffix: "desktop", width: 1440, height: 900 }, { suffix: "phone", width: 360, height: 740 }]) {
  test(`test screen ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await answerAuth(page, "STUDENT");
    await page.route("**/api/attempts/7", (route) => route.fulfill({ json: attemptDetail }));
    await page.goto("/#/student/tests/1/attempt/7");
    await expect(page.locator(".question-scroll .katex").first()).toBeVisible();
    await page.screenshot({ path: `../.screenshots/test-screen-${size.suffix}.png` });

    const box = await page.getByRole("button", { name: /Save & Next/ }).boundingBox();
    expect(box!.y + box!.height).toBeLessThanOrEqual(size.height);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);

    if (size.width < 900) {
      await page.getByRole("button", { name: "Question palette" }).click();
      await expect(page.getByRole("complementary", { name: "Question palette" })).toBeVisible();
      await page.screenshot({ path: `../.screenshots/test-screen-palette-${size.suffix}.png` });
    }
  });

  test(`test screen offline ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await answerAuth(page, "STUDENT");
    await page.route("**/api/attempts/7", (route) => route.fulfill({ json: attemptDetail }));
    await page.route("**/api/attempts/7/answers/*", (route) => route.abort("internetdisconnected"));
    await page.goto("/#/student/tests/1/attempt/7");
    await page.getByRole("radio", { name: /A/ }).first().click();
    await page.getByRole("button", { name: /Save & Next/ }).click();
    await expect(page.getByRole("status").filter({ hasText: "Offline. Your answers will be saved when you are back online." })).toBeVisible();
    await page.screenshot({ path: `../.screenshots/test-screen-offline-${size.suffix}.png` });
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  });

  test(`test screen submit dialog ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await answerAuth(page, "STUDENT");
    await page.route("**/api/attempts/7", (route) => route.fulfill({ json: attemptDetail }));
    await page.route("**/api/attempts/7/submit", (route) => route.abort("internetdisconnected"));
    await page.goto("/#/student/tests/1/attempt/7");
    await page.getByRole("button", { name: "Submit", exact: true }).click();
    const dialog = page.getByRole("dialog");
    await expect(dialog).toBeVisible();
    await page.screenshot({ path: `../.screenshots/test-screen-submit-${size.suffix}.png` });
    await dialog.getByRole("button", { name: "Submit test" }).click();
    await expect(dialog.getByText("Could not submit. Check your connection and try again.")).toBeVisible();
    await page.screenshot({ path: `../.screenshots/test-screen-submit-error-${size.suffix}.png` });
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  });
}

for (const size of [{ suffix: "desktop", width: 1440, height: 900 }, { suffix: "mobile", width: 375, height: 812 }]) {
  test(`numerical keypad ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await answerAuth(page, "STUDENT");
    await page.route("**/api/attempts/7", (route) => route.fulfill({ json: attemptDetail }));
    await page.goto("/#/student/tests/1/attempt/7");
    await expect(page.locator(".question-scroll .katex").first()).toBeVisible();
    await page.getByRole("button", { name: "Section Numerical value" }).click();
    await expect(page.getByLabel("Your answer")).toBeVisible();
    const keypad = page.getByRole("group", { name: "Number keypad" });
    for (const key of ["2", ".", ".", "5"]) await keypad.getByRole("button", { name: key, exact: true }).click();
    await expect(page.getByLabel("Your answer")).toHaveValue("2.5");
    await page.screenshot({ path: `../.screenshots/numerical-keypad-${size.suffix}.png` });
  });
}

const boardNames = ["Isha Menon", "Asha Rao", "Aarav Sharma", "Vikram Nair", "Rohan Das", "Kavya Iyer", "Arjun Mehta", "Neha Kulkarni"];
const board = {
  liveTestId: 3, title: "Last week mock", participantCount: 8,
  entries: boardNames.map((displayName, i) => ({
    rank: i + 1, displayName, totalMarks: 210 - i * 17, wrongAnswers: i,
    subjectMarks: { Physics: 70 - i * 5, Chemistry: 72 - i * 6, Mathematics: 68 - i * 6 }, self: displayName === "Aarav Sharma",
  })),
};

for (const size of sizes) {
  test(`leaderboard ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await answerAuth(page, "STUDENT");
    await page.route("**/api/live-tests/3/leaderboard", (route) => route.fulfill({ json: board }));
    await page.goto("/#/student/leaderboard/3");
    await expect(page.getByText("You are ranked 3 of 8")).toBeVisible();
    await expect(page.locator("tr[aria-current]")).toContainText("Aarav Sharma");
    await page.screenshot({ path: `../.screenshots/leaderboard-${size.suffix}.png`, fullPage: true });
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  });

  test(`leaderboard empty ${size.suffix}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await answerAuth(page, "STUDENT");
    await page.route("**/api/live-tests/3/leaderboard", (route) =>
      route.fulfill({ json: { ...board, participantCount: 0, entries: [] } }));
    await page.goto("/#/student/leaderboard/3");
    await expect(page.getByText("No one took this test")).toBeVisible();
    await page.screenshot({ path: `../.screenshots/leaderboard-empty-${size.suffix}.png`, fullPage: true });
  });
}
