import { defineConfig } from "@playwright/test";

import { FRONTEND_URL } from "./stack";

// Consent journeys against the real backend, PostgreSQL and a local test mail server.
// Needs Docker; started by global-setup.ts. Run: npm --prefix frontend run test:e2e:consent
export default defineConfig({
  testDir: ".",
  testMatch: "*.spec.ts",
  outputDir: "../../test-results/consent",
  reporter: "line",
  workers: 1,
  timeout: 60_000,
  globalSetup: "./global-setup.ts",
  use: { baseURL: FRONTEND_URL },
  webServer: {
    command: "npm run build && npm run preview -- --port 5175 --strictPort",
    url: FRONTEND_URL,
    reuseExistingServer: false,
    timeout: 120_000,
  },
});
