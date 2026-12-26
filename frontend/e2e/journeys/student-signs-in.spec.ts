import { createStudent, expect, expectNoAccessibilityViolations, signInThroughThePage, test } from "./support";

const NEW_PASSWORD = "a-password-only-asha-knows";

test("a student signs in with the temporary password, chooses a new one and signs in again with it", async ({ page, admin }) => {
  const student = await createStudent(admin);

  await page.goto("/");
  await expectNoAccessibilityViolations(page);
  await signInThroughThePage(page, student.email, student.temporaryPassword);

  await expect(page.getByRole("heading", { name: "Choose a new password" })).toBeVisible();
  await expectNoAccessibilityViolations(page);
  await page.getByLabel("Temporary password").fill(student.temporaryPassword);
  await page.getByLabel("New password").fill(NEW_PASSWORD);
  await page.getByRole("button", { name: "Save password" }).click();

  await expect(page.getByRole("heading", { name: "JEE Test Platform" })).toBeVisible();
  await expect(page).toHaveURL(/#\/student\/home$/);

  await page.getByRole("button", { name: "Sign out" }).click();
  await expect(page.getByRole("heading", { name: "Sign in" })).toBeVisible();

  // The temporary password no longer works; the new one does.
  await signInThroughThePage(page, student.email, student.temporaryPassword);
  await expect(page.getByText("Email or password is wrong")).toBeVisible();
  await page.getByLabel("Password").fill(NEW_PASSWORD);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page.getByRole("heading", { name: "JEE Test Platform" })).toBeVisible();
});

test("a student who reloads the page stays signed in", async ({ page, admin }) => {
  const student = await createStudent(admin);
  await signInThroughThePage(page, student.email, student.temporaryPassword);
  await expect(page.getByRole("heading", { name: "Choose a new password" })).toBeVisible();
  await page.reload();
  await expect(page.getByRole("heading", { name: "Choose a new password" })).toBeVisible();
});
