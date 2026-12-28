import { defineConfig } from "@playwright/test";

// Several checkouts can run this on one machine, so the port can be moved with VISUAL_PORT.
const port = Number(process.env.VISUAL_PORT ?? 5199);

// Screenshots of every screen, served from the built app with the API answered from fixtures (visual.spec.ts).
export default defineConfig({
  testDir: ".",
  testMatch: "visual.spec.ts",
  outputDir: "../../.screenshots/test-results",
  reporter: "line",
  workers: 1,
  use: { baseURL: `http://localhost:${port}`, colorScheme: "light" },
  webServer: {
    // The built app is served because the dev server's inline refresh script is blocked by the page's CSP.
    command: `npm run build && npm run preview -- --port ${port} --strictPort`,
    url: `http://localhost:${port}`,
    // A server already on the port may be another checkout's build, so screenshots always use a fresh one.
    reuseExistingServer: false,
    timeout: 120_000,
  },
});
