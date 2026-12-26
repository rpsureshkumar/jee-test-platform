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
}));

const sizes = [
  { suffix: "desktop", width: 1440, height: 900 },
  { suffix: "mobile", width: 375, height: 812 },
];

async function open(page: Page, list: unknown[]) {
  await page.route("**/api/**", async (route) => {
    const { pathname } = new URL(route.request().url());
    const method = route.request().method();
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

test("students empty", async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await open(page, []);
  await expect(page.getByText("No students yet")).toBeVisible();
  await page.screenshot({ path: "../.screenshots/students-empty-desktop.png", fullPage: true });
});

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
