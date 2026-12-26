import { expect, test, type Page } from "@playwright/test";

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

    test(`student home ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "STUDENT");
      await page.goto("/#/student/home");
      await expect(page.getByText("Aarav Sharma").first()).toBeVisible();
      await page.screenshot({ path: `../.screenshots/student-home-${size.suffix}.png`, fullPage: true });
    });

    test(`admin students ${size.suffix}`, async ({ page }) => {
      await answerAuth(page, "ADMIN");
      await page.goto("/#/admin/students");
      await expect(page.getByText("Meera Iyer").first()).toBeVisible();
      await page.screenshot({ path: `../.screenshots/admin-students-${size.suffix}.png`, fullPage: true });
    });
  });
}
