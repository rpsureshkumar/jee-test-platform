import {
  ADMIN_EMAIL,
  ADMIN_PASSWORD,
  expect,
  expectNoAccessibilityViolations,
  signInThroughThePage,
  submitAddStudentForm,
  test,
  uniqueTag,
} from "./support";

test("an admin adds a student and sees the temporary password once", async ({ page, admin }) => {
  void admin;
  const tag = uniqueTag();
  await signInThroughThePage(page, ADMIN_EMAIL, ADMIN_PASSWORD);
  await expect(page.getByRole("heading", { name: "Students", exact: true })).toBeVisible();
  await expectNoAccessibilityViolations(page);

  await page.getByRole("button", { name: "Add student" }).first().click();
  await submitAddStudentForm(page, `Asha ${tag}`, `asha-${tag}@journeys.test`);

  const password = page.getByRole("dialog", { name: "Temporary password" });
  await expect(password.getByText(`Give this password to Asha ${tag}.`, { exact: false })).toBeVisible();
  await expect(password.locator("code")).not.toBeEmpty();
  await password.getByRole("button", { name: "Done" }).click();

  const row = page.getByRole("row", { name: new RegExp(`Asha ${tag}`) });
  await expect(row).toContainText(`asha-${tag}@journeys.test`);
  await expect(row).toContainText("Active");
  await expectNoAccessibilityViolations(page);
});

test("an admin cannot add a student with an email that is already used", async ({ page, admin }) => {
  void admin;
  const email = `same-${uniqueTag()}@journeys.test`;
  await signInThroughThePage(page, ADMIN_EMAIL, ADMIN_PASSWORD);
  await expect(page.getByRole("heading", { name: "Students", exact: true })).toBeVisible();

  await page.getByRole("button", { name: "Add student" }).first().click();
  await submitAddStudentForm(page, "Asha Rao", email);
  await page.getByRole("dialog", { name: "Temporary password" }).getByRole("button", { name: "Done" }).click();

  await page.getByRole("button", { name: "Add student" }).first().click();
  const form = await submitAddStudentForm(page, "Asha Again", email);
  await expect(form.getByText("That email is already used by another account")).toBeVisible();
});
