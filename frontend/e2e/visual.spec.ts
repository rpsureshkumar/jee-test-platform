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
