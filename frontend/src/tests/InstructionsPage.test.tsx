import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { ToastProvider } from "../components/Toast";
import { InstructionsPage } from "./InstructionsPage";

const paper = {
  id: 1, kind: "FULL_PAPER", examPattern: "MAIN", title: "JEE Main 2024 Paper 1",
  durationMinutes: 180, questionCount: 75, totalMarks: 300,
  sections: [
    { name: "Single correct", subject: "Physics", position: 1, questionCount: 20, maxMarks: 80,
      markingScheme: { correct: 4, wrong: -1, unattempted: 0 } },
    { name: "Numerical value", subject: "Physics", position: 2, questionCount: 5, maxMarks: 20,
      markingScheme: { correct: 4, wrong: 0, unattempted: 0 } },
  ],
};

function reply(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status });
}

function mockApi(attempt: () => Response) {
  vi.stubGlobal("fetch", vi.fn(async (url: string, init?: RequestInit) => {
    if (url === "/api/tests?kind=FULL_PAPER") return reply([paper]);
    if (init?.method === "POST" && url === "/api/tests/1/attempts") return attempt();
    throw new Error(`Unexpected request ${init?.method} ${url}`);
  }));
}

function renderPage() {
  render(<ToastProvider><InstructionsPage testId={1} /></ToastProvider>);
}

afterEach(() => vi.unstubAllGlobals());

it("shows each section with its marks for correct and wrong answers", async () => {
  mockApi(() => reply({}));
  renderPage();
  expect(await screen.findByText("JEE Main 2024 Paper 1")).toBeInTheDocument();
  expect(screen.getByText("180 minutes")).toBeInTheDocument();
  const rows = screen.getAllByRole("row");
  expect(rows[1]).toHaveTextContent("Physics: Single correct");
  expect(rows[1]).toHaveTextContent("+4");
  expect(rows[1]).toHaveTextContent("−1");
  expect(rows[2]).toHaveTextContent("Physics: Numerical value");
  expect(screen.getByText("Not visited")).toBeInTheDocument();
});

it("keeps Start disabled until the declaration is ticked", async () => {
  mockApi(() => reply({}));
  renderPage();
  const start = await screen.findByRole("button", { name: "Start test" });
  expect(start).toBeDisabled();
  await userEvent.click(screen.getByRole("checkbox"));
  expect(start).toBeEnabled();
});

it("tells the student a parent's consent is needed when the server refuses", async () => {
  mockApi(() => reply({ code: "CONSENT_REQUIRED" }, 403));
  renderPage();
  await userEvent.click(await screen.findByRole("checkbox"));
  await userEvent.click(screen.getByRole("button", { name: "Start test" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("Your parent's consent is needed before your first test");
});

it("shows the time left once the test has started", async () => {
  mockApi(() => reply({ id: 9, testId: 1, endsAt: new Date(Date.now() + 3600_000).toISOString() }, 201));
  renderPage();
  await userEvent.click(await screen.findByRole("checkbox"));
  await userEvent.click(screen.getByRole("button", { name: "Start test" }));
  expect(await screen.findByRole("timer")).toBeInTheDocument();
});
