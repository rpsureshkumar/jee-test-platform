import {
  ADMIN_EMAIL,
  ADMIN_PASSWORD,
  MAX_ACTIVE_STUDENTS,
  createStudent,
  expect,
  signInThroughThePage,
  submitAddStudentForm,
  test,
  uniqueTag,
} from "./support";
import type { ApiSession } from "./support";

async function fillToTheLimit(admin: ApiSession, tag: string): Promise<void> {
  for (let n = 1; n <= MAX_ACTIVE_STUDENTS; n++) await createStudent(admin, `Student ${tag} ${n}`);
}

test("an admin who already has five active students cannot add a sixth", async ({ page, admin }) => {
  const tag = uniqueTag();
  await fillToTheLimit(admin, tag);

  await signInThroughThePage(page, ADMIN_EMAIL, ADMIN_PASSWORD);
  const activeRows = page.getByRole("row").filter({ hasText: "Active" });
  await expect(activeRows).toHaveCount(MAX_ACTIVE_STUDENTS);

  await page.getByRole("button", { name: "Add student" }).first().click();
  const form = await submitAddStudentForm(page, `Student ${tag} 6`, `six-${tag}@journeys.test`);

  await expect(form.getByRole("alert")).toHaveText("You already have 5 active students");
  await form.getByRole("button", { name: "Cancel" }).click();
  await expect(activeRows).toHaveCount(MAX_ACTIVE_STUDENTS);
  await expect(page.getByText(`Student ${tag} 6`)).toHaveCount(0);
});

test("disabling a student frees a place for another", async ({ page, admin }) => {
  const tag = uniqueTag();
  await fillToTheLimit(admin, tag);

  await signInThroughThePage(page, ADMIN_EMAIL, ADMIN_PASSWORD);
  await page.getByRole("button", { name: `Disable Student ${tag} 1` }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Disable" }).click();
  await expect(page.getByRole("row", { name: new RegExp(`Student ${tag} 1`) })).toContainText("Disabled");

  await page.getByRole("button", { name: "Add student" }).first().click();
  await submitAddStudentForm(page, `Student ${tag} 6`, `six-${tag}@journeys.test`);
  await expect(page.getByRole("dialog", { name: "Temporary password" })).toBeVisible();
});
