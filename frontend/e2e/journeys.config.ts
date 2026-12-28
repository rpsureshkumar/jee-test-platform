import { fileURLToPath } from "node:url";
import { defineConfig } from "@playwright/test";

// Journeys against the real backend and a PostgreSQL started by global-setup.ts. The base URL stays on localhost:
// the session cookie is Secure, and Chromium accepts it over http only there.
// Build the backend jar first: mvn -f backend/pom.xml package -DskipTests
export default defineConfig({
  testDir: "./journeys",
  globalSetup: "./journeys/global-setup.ts",
  // The five-student limit is shared by the whole database, so the journeys run one at a time.
  workers: 1,
  fullyParallel: false,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  // In CI the github reporter turns each failure, with its error, into an annotation on the job, so the failing
  // journey and its cause are the main failure lines even when the log is long.
  reporter: process.env.CI ? [["list"], ["github"], ["html", { open: "never" }]] : "list",
  outputDir: "../test-results",
  use: {
    baseURL: "http://localhost:4174",
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
  },
  webServer: {
    command: "npm run build && npm run preview -- --port 4174 --strictPort",
    cwd: fileURLToPath(new URL("..", import.meta.url)),
    url: "http://localhost:4174",
    reuseExistingServer: false,
    timeout: 180_000,
  },
});
