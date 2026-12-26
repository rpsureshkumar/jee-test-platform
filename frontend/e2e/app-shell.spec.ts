import { expect, test } from "@playwright/test";

test.use({ viewport: { width: 360, height: 740 } });

test("at 360 px the navigation is behind a menu and nothing scrolls sideways", async ({ page }) => {
  await page.goto("/");
  await expect(page.getByRole("link", { name: "Results" })).toBeHidden();

  await page.getByRole("button", { name: "Open menu" }).click();
  await expect(page.getByRole("link", { name: "Results" })).toBeVisible();

  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow).toBeLessThanOrEqual(0);
});

test("admin navigation lists the four admin sections", async ({ page }) => {
  await page.goto("/#/admin/students");
  await page.getByRole("button", { name: "Open menu" }).click();
  for (const name of ["Students", "Questions", "Tests", "Live tests"]) {
    await expect(page.getByRole("navigation", { name: "Admin" }).getByRole("link", { name, exact: true })).toBeVisible();
  }
});
