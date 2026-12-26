import { expect, test, type Page } from "@playwright/test";

import { ADMIN_EMAIL, required, sql, waitForLinks } from "./stack";

const NEW_PASSWORD = "a-new-long-password";

interface Family {
  studentName: string;
  studentEmail: string;
  parentEmail: string;
}

let sequence = 0;
function newFamily(): Family {
  sequence += 1;
  const tag = `${Date.now()}-${sequence}`;
  return {
    studentName: `Asha ${tag}`,
    studentEmail: `asha-${tag}@e2e-students.test`,
    parentEmail: `meena-${tag}@e2e-parents.test`,
  };
}

async function signIn(page: Page, email: string, password: string) {
  await page.goto("/");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(password);
  await page.getByRole("button", { name: "Sign in" }).click();
}

async function openStudentsAsAdmin(page: Page) {
  await signIn(page, ADMIN_EMAIL, required("E2E_ADMIN_PASSWORD"));
  await expect(page.getByRole("heading", { name: "Students", exact: true })).toBeVisible();
}

/** Adds the student through the dialog and returns the temporary password the admin is shown. */
async function addStudent(page: Page, family: Family): Promise<string> {
  await page.getByRole("button", { name: "Add student" }).first().click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("Name", { exact: true }).fill(family.studentName);
  await dialog.getByLabel("Email", { exact: true }).fill(family.studentEmail);
  await dialog.getByLabel("Parent name").fill("Meena Rao");
  await dialog.getByLabel("Parent email").fill(family.parentEmail);
  await dialog.getByRole("button", { name: "Add student" }).click();
  const password = (await page.locator("code.secret").textContent()) ?? "";
  await page.getByRole("button", { name: "Done" }).click();
  return password;
}

async function agreeThroughLink(page: Page, link: string, parentName = "Meena Rao") {
  await page.goto(link);
  await page.getByLabel("Your name").fill(parentName);
  await page.getByRole("button", { name: "I agree" }).click();
  await expect(page.getByRole("heading", { name: "Consent recorded" })).toBeVisible();
}

function studentRow(page: Page, family: Family) {
  return page.getByRole("row").filter({ hasText: family.studentName });
}

test.afterEach(() => {
  sql("delete from accounts where email like '%@e2e-students.test'");
});

test("adding a student emails the parent a consent link", async ({ page }) => {
  const family = newFamily();
  await openStudentsAsAdmin(page);
  await addStudent(page, family);

  const [link] = await waitForLinks(family.parentEmail, 1);
  await page.goto(link);
  await expect(page.getByRole("heading", { name: `Parent consent for ${family.studentName}` })).toBeVisible();
});

test("when the parent agrees through the emailed link the admin sees Given on the students screen", async ({
  page,
  browser,
}) => {
  const family = newFamily();
  await openStudentsAsAdmin(page);
  await addStudent(page, family);
  await expect(studentRow(page, family)).toContainText("Waiting");

  const [link] = await waitForLinks(family.parentEmail, 1);
  const parentPage = await (await browser.newContext()).newPage();
  await agreeThroughLink(parentPage, link);

  await page.reload();
  await expect(studentRow(page, family)).toContainText("Given");
});

test("an expired consent link tells the parent to ask for a new one", async ({ page, browser }) => {
  const family = newFamily();
  await openStudentsAsAdmin(page);
  await addStudent(page, family);
  const [link] = await waitForLinks(family.parentEmail, 1);
  sql(
    `update consent_requests set sent_at = now() - interval '9 days', expires_at = now() - interval '2 days' ` +
      `where sent_to = '${family.parentEmail}'`,
  );

  const parentPage = await (await browser.newContext()).newPage();
  await parentPage.goto(link);

  await expect(parentPage.getByRole("heading", { name: "Link not available" })).toBeVisible();
  await expect(parentPage.getByText("This link has expired")).toBeVisible();
});

test("resending emails a new link and the old link stops working", async ({ page, browser }) => {
  const family = newFamily();
  await openStudentsAsAdmin(page);
  await addStudent(page, family);
  const [oldLink] = await waitForLinks(family.parentEmail, 1);

  await page.getByRole("button", { name: `Resend consent link for ${family.studentName}` }).click();
  await expect(page.getByText(`Consent link sent to ${family.parentEmail}`)).toBeVisible();

  const links = await waitForLinks(family.parentEmail, 2);
  const newLink = links.find((link) => link !== oldLink)!;
  const parentPage = await (await browser.newContext()).newPage();
  await parentPage.goto(oldLink);
  await expect(parentPage.getByRole("heading", { name: "Link not available" })).toBeVisible();
  await agreeThroughLink(parentPage, newLink);
});

test("when consent is withdrawn the student's Home says Waiting for your parent's consent", async ({
  page,
  browser,
}) => {
  const family = newFamily();
  await openStudentsAsAdmin(page);
  const temporaryPassword = await addStudent(page, family);
  const [link] = await waitForLinks(family.parentEmail, 1);
  await agreeThroughLink(await (await browser.newContext()).newPage(), link);

  const studentPage = await (await browser.newContext()).newPage();
  await signIn(studentPage, family.studentEmail, temporaryPassword);
  await studentPage.getByLabel("Temporary password").fill(temporaryPassword);
  await studentPage.getByLabel("New password").fill(NEW_PASSWORD);
  await studentPage.getByRole("button", { name: "Save password" }).click();
  await expect(studentPage.getByRole("heading", { name: "JEE Test Platform" })).toBeVisible();
  await expect(studentPage.getByText("Waiting for your parent's consent")).toHaveCount(0);

  await page.reload();
  await page.getByRole("button", { name: `Withdraw consent for ${family.studentName}` }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Withdraw" }).click();
  await expect(page.getByText(`Consent withdrawn for ${family.studentName}`)).toBeVisible();

  await studentPage.reload();
  await expect(studentPage.getByText("Waiting for your parent's consent")).toBeVisible();
});

test("deleting a student removes them and their consent link stops working", async ({ page, browser }) => {
  const family = newFamily();
  await openStudentsAsAdmin(page);
  await addStudent(page, family);
  const [link] = await waitForLinks(family.parentEmail, 1);

  const studentId = await page.evaluate(async (email) => {
    const students = (await (await fetch("/api/admin/students")).json()) as { id: number; email: string }[];
    return students.find((student) => student.email === email)!.id;
  }, family.studentEmail);
  const deletion = await page.evaluate(
    async ({ id, email }) => {
      const response = await fetch(`/api/admin/students/${id}`, {
        method: "DELETE",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email }),
      });
      return response.status;
    },
    { id: studentId, email: family.studentEmail },
  );
  expect(deletion).toBe(204);

  await page.reload();
  await expect(studentRow(page, family)).toHaveCount(0);
  const parentPage = await (await browser.newContext()).newPage();
  await parentPage.goto(link);
  await expect(parentPage.getByRole("heading", { name: "Link not available" })).toBeVisible();
});
