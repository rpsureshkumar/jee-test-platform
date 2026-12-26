import { createStudent, expect, signInThroughThePage, test } from "./support";

test("a wrong password is refused with a message, and the field is cleared", async ({ page, admin }) => {
  const student = await createStudent(admin);

  await signInThroughThePage(page, student.email, "not-the-password");

  await expect(page.getByText("Email or password is wrong")).toBeVisible();
  await expect(page.getByRole("heading", { name: "Sign in" })).toBeVisible();
  await expect(page.getByLabel("Password")).toHaveValue("");
  await expect(page.getByLabel("Email")).toHaveValue(student.email);
  await expect(page.getByRole("navigation")).toHaveCount(0);
});
