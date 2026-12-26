import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "./e2e",
  // The journeys need the real backend and run through e2e/journeys.config.ts.
  testIgnore: "journeys/**",
  webServer: {
    command: "npm run build && npm run preview -- --port 4173 --strictPort",
    url: "http://localhost:4173",
    reuseExistingServer: false,
    timeout: 120_000,
  },
  use: { baseURL: "http://localhost:4173" },
});
