import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { ResultPage } from "./ResultPage";

const breakdown = { questionCount: 2, correct: 1, wrong: 1, partial: 0, unattempted: 0, accuracy: 50,
  timeSpentSeconds: 90, secondsPerQuestion: 45 };

const result = {
  attemptId: 7, testTitle: "JEE Main Mock", status: "SUBMITTED", submittedAt: null, marks: 7,
  total: breakdown,
  subjects: [
    { subject: "Physics", marks: 4, breakdown: { ...breakdown, questionCount: 1, wrong: 0, correct: 1 } },
    { subject: "Maths", marks: 3, breakdown: { ...breakdown, questionCount: 1, correct: 0, wrong: 1 } },
  ],
  questions: [
    { questionId: 1, questionKey: "a", section: "S", position: 1, subject: "Physics", type: "SINGLE",
      stem: "Energy is $E = mc^2$", myResponse: { selected: ["A"] }, correctAnswer: { selected: ["A"] },
      outcome: "CORRECT", marks: 4, timeSpentSeconds: 30, solution: "Use $E = mc^2$" },
    { questionId: 2, questionKey: "b", section: "S", position: 2, subject: "Maths", type: "SINGLE",
      stem: "Second question", myResponse: { selected: ["B"] }, correctAnswer: { selected: ["C"] },
      outcome: "WRONG", marks: -1, timeSpentSeconds: 60, solution: "Pick C" },
  ],
};

function reply(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status });
}

afterEach(() => vi.unstubAllGlobals());

it("shows a total equal to the sum of the subject scores", async () => {
  vi.stubGlobal("fetch", vi.fn(async () => reply({ ...result, marks: 7 })));
  render(<ResultPage attemptId={7} />);
  const table = await screen.findByRole("table", { name: "Score by subject" });
  const scores = within(table).getAllByRole("row").slice(1)
    .map((row) => Number(within(row).getAllByRole("cell")[1].textContent));
  const total = Number(document.querySelector(".stat-value")!.textContent!.replace("Total score", ""));
  expect(scores.reduce((a, b) => a + b, 0)).toBe(total);
});

it("tells the student when a live test has not ended", async () => {
  vi.stubGlobal("fetch", vi.fn(async (url: string) => {
    if (url === "/api/attempts/7/result") {
      return reply({ code: "RESULT_NOT_READY", message: "The result will be shown when the live test ends" }, 409);
    }
    return reply({ id: 7, endsAt: "2026-12-28T06:30:00Z" });
  }));
  render(<ResultPage attemptId={7} />);
  expect(await screen.findByText("Results open when the live test ends at 12:00")).toBeInTheDocument();
});

it("filters questions by outcome and opens the solution", async () => {
  vi.stubGlobal("fetch", vi.fn(async () => reply(result)));
  render(<ResultPage attemptId={7} />);
  await screen.findByText("JEE Main Mock");
  await userEvent.click(screen.getByRole("button", { name: "Wrong" }));
  expect(screen.getAllByText(/^Q\d/)).toHaveLength(1);
  expect(screen.getByText(/Q2/)).toBeInTheDocument();
  expect(screen.getByText("Pick C")).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "Not attempted" }));
  expect(screen.getByText("No questions match this filter.")).toBeInTheDocument();
});

it("offers a retry when the result cannot be loaded", async () => {
  vi.stubGlobal("fetch", vi.fn(async () => reply({ code: "ERROR", message: "x" }, 500)));
  render(<ResultPage attemptId={7} />);
  expect(await screen.findByRole("button", { name: "Try again" })).toBeInTheDocument();
});
