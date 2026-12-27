import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { ToastProvider } from "../components/Toast";
import { TestScreen } from "./TestScreen";

const LONG = "$$" + "x_{1} + ".repeat(40) + "x_{2}$$";

const question = (id: number, over: object = {}) => ({
  id, questionId: `Q${id}`, section: "A", position: id, subject: "Physics", type: "single", stem: `Stem ${id}`,
  options: [{ key: "A", text: "one" }, { key: "B", text: "two" }], ...over,
});

const attempt = {
  id: 9, testId: 1, testTitle: "JEE Main 2024 Paper 1", status: "IN_PROGRESS",
  endsAt: new Date(Date.now() + 3600_000).toISOString(), serverNow: new Date().toISOString(), secondsRemaining: 3600,
  questions: [
    question(1), question(2), question(3), question(4, { stem: LONG }),
    question(5, { section: "B", type: "numerical", options: null }),
    question(6, { subject: "Chemistry" }),
  ],
  responses: [],
};

function renderScreen() {
  vi.stubGlobal("fetch", vi.fn(async () => new Response(JSON.stringify(attempt), { status: 200 })));
  render(<ToastProvider><TestScreen attemptId={9} candidateName="Asha Rao" /></ToastProvider>);
}

const chip = (n: number) => screen.getByRole("button", { name: new RegExp(`^Question ${n},`) });

afterEach(() => vi.unstubAllGlobals());

it("shows the test name, the candidate and the time left", async () => {
  renderScreen();
  expect(await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" })).toBeInTheDocument();
  expect(screen.getByText("Asha Rao")).toBeInTheDocument();
  expect(screen.getByRole("timer")).toBeInTheDocument();
});

it("shows question 3 in the answered-and-marked colour once it is answered and marked", async () => {
  renderScreen();
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(chip(3));
  await userEvent.click(screen.getByRole("radio", { name: /A\s*one/ }));
  await userEvent.click(screen.getByRole("button", { name: "Save & Mark for Review" }));
  expect(chip(3)).toHaveClass("answered-marked");
  expect(chip(3)).toHaveAccessibleName("Question 3, Answered and marked for review");
});

it("does not count an answer until it is saved", async () => {
  renderScreen();
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(screen.getByRole("radio", { name: /A\s*one/ }));
  expect(chip(1)).toHaveClass("not-answered");
  await userEvent.click(screen.getByRole("button", { name: "Save & Next" }));
  expect(chip(1)).toHaveClass("answered");
  expect(chip(2)).toHaveClass("not-answered");
  expect(chip(3)).toHaveClass("not-visited");
});

it("marks without an answer as marked for review and clears a response", async () => {
  renderScreen();
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(screen.getByRole("button", { name: "Mark for Review & Next" }));
  expect(chip(1)).toHaveClass("marked");
  await userEvent.click(chip(2));
  await userEvent.click(screen.getByRole("radio", { name: /B\s*two/ }));
  await userEvent.click(screen.getByRole("button", { name: "Save & Next" }));
  await userEvent.click(chip(2));
  await userEvent.click(screen.getByRole("button", { name: "Clear Response" }));
  expect(chip(2)).toHaveClass("not-answered");
});

it("keeps a long formula inside the scrolling question box with the buttons outside it", async () => {
  renderScreen();
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(chip(4));
  const box = document.querySelector(".question-scroll") as HTMLElement;
  expect(box.querySelector(".math-text")).not.toBeNull();
  for (const name of ["Save & Next", "Clear Response", "Back", "Next", "Submit"]) {
    const button = screen.getByRole("button", { name });
    expect(box.contains(button)).toBe(false);
    expect(button.closest(".test-actions")).not.toBeNull();
  }
});

it("takes a typed value and keypad input on a numerical question", async () => {
  renderScreen();
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(screen.getByRole("button", { name: "Section B" }));
  await userEvent.click(within(screen.getByRole("group", { name: "Number keypad" })).getByRole("button", { name: "7" }));
  await userEvent.type(screen.getByLabelText("Your answer"), "x.5");
  expect(screen.getByLabelText("Your answer")).toHaveValue("7.5");
});

it("lists the sections of the current subject and switches subject", async () => {
  renderScreen();
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  expect(screen.getByRole("button", { name: "Section B" })).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "Chemistry" }));
  expect(screen.getByRole("heading", { name: "Question 6" })).toBeInTheDocument();
});

it("shows a summary per section before submitting", async () => {
  renderScreen();
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(screen.getByRole("button", { name: "Submit" }));
  const table = await screen.findByRole("table", { name: "Your answers by section" });
  expect(within(table).getByRole("rowheader", { name: "Physics: A" })).toBeInTheDocument();
});
