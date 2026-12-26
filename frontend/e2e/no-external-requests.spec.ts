import { expect, test } from "@playwright/test";

test("the built app makes no request to another origin", async ({ page, baseURL }) => {
  const origin = new URL(baseURL!).origin;
  const foreign: string[] = [];
  const violations: string[] = [];

  page.on("request", (request) => {
    const url = request.url();
    if (/^https?:/.test(url) && new URL(url).origin !== origin) foreign.push(url);
  });
  page.on("console", (message) => {
    if (message.text().includes("Content Security Policy")) violations.push(message.text());
  });

  await page.goto("/");
  await expect(page.getByRole("heading", { name: "JEE Test Platform" })).toBeVisible();
  await expect(page.locator(".katex").first()).toBeVisible();
  await page.waitForLoadState("networkidle");

  expect(foreign).toEqual([]);
  expect(violations).toEqual([]);
});
