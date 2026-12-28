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
    // Vite locks the project to one preview at a time, and a preview left over from an earlier run would block this
    // one. The lock is bypassed because --strictPort already stops two servers sharing a port.
    command: `npm run build && npm run preview -- --port ${port} --strictPort --bypass-lock`,
    url: `http://localhost:${port}`,
    // A server already on the port may be another checkout's build, so screenshots always use a fresh one.
    reuseExistingServer: false,
    timeout: 120_000,
  },
});
