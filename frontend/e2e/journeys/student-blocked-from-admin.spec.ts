import { ApiSession, createStudent, expect, expectNoAccessibilityViolations, settleStudent, signInThroughThePage, test } from "./support";

const PASSWORD = "a-password-only-asha-knows";

test("a student who opens the admin students page is told they have no access", async ({ page, admin }) => {
  const student = await createStudent(admin);
  await settleStudent(student, PASSWORD);

  const adminCalls: string[] = [];
  page.on("request", (request) => {
    if (request.url().includes("/api/admin/")) adminCalls.push(request.url());
  });

  await signInThroughThePage(page, student.email, PASSWORD);
  await expect(page.getByRole("heading", { name: "JEE Test Platform" })).toBeVisible();

  await page.goto("/#/admin/students");

  await expect(page.getByText("You do not have access to this page")).toBeVisible();
  await expect(page.getByRole("navigation", { name: "Student" })).toBeVisible();
  await expect(page.getByRole("navigation", { name: "Admin" })).toHaveCount(0);
  await expect(page.getByRole("heading", { name: "Students" })).toHaveCount(0);
  await expectNoAccessibilityViolations(page);

  await page.getByRole("link", { name: "Go to Home" }).click();
  await expect(page.getByRole("heading", { name: "JEE Test Platform" })).toBeVisible();
  expect(adminCalls).toEqual([]);
});

test("the server refuses a student's request for the student list", async ({ admin }) => {
  const student = await createStudent(admin);
  await settleStudent(student, PASSWORD);
  const session = await ApiSession.signIn(student.email, PASSWORD);

  const response = await session.request("GET", "/admin/students");

  expect(response.status).toBe(403);
});
