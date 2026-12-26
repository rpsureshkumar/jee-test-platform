# Contributing

## Layout
- `frontend/` web app (React, TypeScript strict, Vite). Source in `src/`, browser tests in `e2e/`.
- `question-bank/` source papers.

## Frontend commands (run from the repository root)
- `npm --prefix frontend ci` install
- `npm --prefix frontend run dev` dev server, `/api` proxied to `localhost:8080`
- `npm --prefix frontend test` unit and component tests (Vitest, Testing Library)
- `npm --prefix frontend run build` type check and production build
- `npm --prefix frontend run test:e2e` Playwright; builds and serves the app itself.
  First run on a machine: `npm --prefix frontend exec playwright install chromium`

## Rules
- Node 22 LTS. React function components; one component per file, named like the file.
- All API calls go through `src/api/client.ts`, base path `/api`.
- No third-party scripts, fonts, styles or analytics. The Content-Security-Policy allows `self` only
  (set in `index.html` and in `vite.config.ts` headers). Maths uses KaTeX bundled from npm.
- Commit subjects: `JEE-4 Add department endpoints` (ticket key, imperative, under 72 characters, no full stop).
