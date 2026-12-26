import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "./e2e",
  // The journeys and consent journeys need Docker and the real backend; they run with test:journeys and
  // test:e2e:consent.
  testIgnore: ["journeys/**", "consent/**"],
  webServer: {
    command: "npm run build && npm run preview -- --port 4173 --strictPort",
    url: "http://localhost:4173",
    reuseExistingServer: false,
    timeout: 120_000,
  },
  use: { baseURL: "http://localhost:4173" },
});
