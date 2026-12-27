import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { ToastProvider } from "../components/Toast";
import { TestsPage } from "./TestsPage";

const paper = {
  id: 1, kind: "FULL_PAPER", examPattern: "MAIN", title: "JEE Main 2024 Paper 1",
  durationMinutes: 180, questionCount: 75, totalMarks: 300,
};

function reply(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status });
}

function mockApi(routes: Record<string, () => Response>) {
  vi.stubGlobal("fetch", vi.fn(async (url: string, init?: RequestInit) => {
    const route = routes[`${init?.method ?? "GET"} ${url}`];
    if (!route) throw new Error(`Unexpected request ${init?.method} ${url}`);
    return route();
  }));
}

function renderPage() {
  render(<ToastProvider><TestsPage /></ToastProvider>);
}

afterEach(() => vi.unstubAllGlobals());

it("shows each approved paper with its title, duration and total marks", async () => {
  mockApi({ "GET /api/tests?kind=FULL_PAPER": () => reply([paper]) });
  renderPage();
  expect(await screen.findByText("JEE Main 2024 Paper 1")).toBeInTheDocument();
  expect(screen.getByText("180 min")).toBeInTheDocument();
  expect(screen.getByText("300")).toBeInTheDocument();
});

it("shows an empty state when there are no papers", async () => {
  mockApi({ "GET /api/tests?kind=FULL_PAPER": () => reply([]) });
  renderPage();
  expect(await screen.findByText("No papers yet")).toBeInTheDocument();
});

it("tells the student how many questions are available when there are too few", async () => {
  mockApi({
    "GET /api/tests?kind=FULL_PAPER": () => reply([]),
    "POST /api/tests/chapter": () =>
      reply({ code: "NOT_ENOUGH_QUESTIONS", message: "Only 6 questions are available for these chapters" }, 422),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("checkbox", { name: "Kinematics" }));
  await userEvent.click(screen.getByRole("button", { name: "Create test" }));
  expect(await screen.findByText("Only 6 questions are available for these chapters")).toBeInTheDocument();
});

it("asks for a chapter before sending the form", async () => {
  mockApi({ "GET /api/tests?kind=FULL_PAPER": () => reply([]) });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "Create test" }));
  expect(screen.getByText("Choose at least one chapter")).toBeInTheDocument();
});
