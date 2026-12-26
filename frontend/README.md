# Frontend

Commands are in the root `CONTRIBUTING.md`.

## UI conventions

- **Tokens** live in `src/styles/tokens.css`: brand and grey colours, semantic colours, the NTA palette
  (`--nta-*`), type scale, spacing, radius, shadows. Change `--brand-*` to re-colour the app.
  Components and pages use tokens only: no hex colours, pixel paddings or font sizes of their own.
- **Component styles** live in `src/styles/components.css`, built from tokens. Both files are imported once in `main.tsx`.
- **Components** in `src/components/`: AppShell, PageHeader, Card, Button, TextField, Select, Table, Badge,
  Dialog, Toast (`ToastProvider`, `useToast`), EmptyState, Skeleton, Spinner, Countdown, MathText.
  Screens use these and do not style raw elements. To add one, create `Name.tsx` and a test, put its
  classes in `components.css`, and list it here.
- **Layout**: mobile first, usable from 360 px wide. Below 1024 px the sidebar becomes a menu opened from the top bar.
  Tables scroll inside their own wrapper, so the page never scrolls sideways.
- **Navigation**: AppShell takes `role` (`admin` or `student`) and the current page key. Links are `#/<role>/<page>`
  until a router is added.
- **Content Security Policy**: `style-src 'self'` blocks inline styles written as HTML strings. Do not inject
  HTML; MathText renders through KaTeX's DOM output for this reason. Fonts (Inter) come from npm, not a CDN.
- **Accessibility**: every field has a label, icon-only buttons have an `aria-label`, colour is never the only
  signal (NTA palette states also differ by shape or a mark), focus ring is always visible.
