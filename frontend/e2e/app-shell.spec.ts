import { expect, test } from "@playwright/test";
import type { Page } from "@playwright/test";

test.use({ viewport: { width: 360, height: 740 } });

async function signInAs(page: Page, role: "ADMIN" | "STUDENT") {
  await page.route("**/api/auth/me", (route) =>
    route.fulfill({ json: { id: 1, role, displayName: "Test Person", email: "person@example.com" } }),
  );
}

test("at 360 px the navigation is behind a menu and nothing scrolls sideways", async ({ page }) => {
  await signInAs(page, "STUDENT");
  await page.goto("/");
  await expect(page.getByRole("link", { name: "Results" })).toBeHidden();

  await page.getByRole("button", { name: "Open menu" }).click();
  await expect(page.getByRole("link", { name: "Results" })).toBeVisible();

  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow).toBeLessThanOrEqual(0);
});

test("admin navigation lists the four admin sections", async ({ page }) => {
  await signInAs(page, "ADMIN");
  await page.goto("/#/admin/students");
  await page.getByRole("button", { name: "Open menu" }).click();
  for (const name of ["Students", "Questions", "Tests", "Live tests"]) {
    await expect(page.getByRole("navigation", { name: "Admin" }).getByRole("link", { name, exact: true })).toBeVisible();
  }
});

test("the sign-in page fits at 360 px", async ({ page }) => {
  await page.route("**/api/auth/me", (route) => route.fulfill({ status: 401, json: { message: "Not signed in" } }));
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Sign in" })).toBeVisible();
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow).toBeLessThanOrEqual(0);
});
