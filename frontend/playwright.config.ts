import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "./e2e",
  // The consent journeys need Docker and the real backend; they run with test:e2e:consent.
  testIgnore: "consent/**",
  webServer: {
    command: "npm run build && npm run preview -- --port 4173 --strictPort",
    url: "http://localhost:4173",
    reuseExistingServer: false,
    timeout: 120_000,
  },
  use: { baseURL: "http://localhost:4173" },
});
