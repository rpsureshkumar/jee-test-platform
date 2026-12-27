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

async function openNumerical() {
  renderScreen();
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(screen.getByRole("button", { name: "Section B" }));
  const keypad = within(screen.getByRole("group", { name: "Number keypad" }));
  return (key: string) => userEvent.click(keypad.getByRole("button", { name: key }));
}

it("saves 2.5 typed on the keypad of a numerical question", async () => {
  const press = await openNumerical();
  await press("2");
  await press(".");
  await press("5");
  expect(screen.getByLabelText("Your answer")).toHaveValue("2.5");
  await userEvent.click(screen.getByRole("button", { name: "Save & Next" }));
  await userEvent.click(screen.getByRole("button", { name: "Physics" }));
  await userEvent.click(screen.getByRole("button", { name: "Section B" }));
  expect(chip(5)).toHaveClass("answered");
  await userEvent.click(chip(5));
  expect(screen.getByLabelText("Your answer")).toHaveValue("2.5");
});

it("ignores a second decimal point on the keypad", async () => {
  const press = await openNumerical();
  await press("2");
  await press(".");
  await press(".");
  await press("5");
  expect(screen.getByLabelText("Your answer")).toHaveValue("2.5");
});

it("empties a numerical answer with Clear Response", async () => {
  const press = await openNumerical();
  await press("7");
  await userEvent.click(screen.getByRole("button", { name: "Clear Response" }));
  expect(screen.getByLabelText("Your answer")).toHaveValue("");
});

it("shows check boxes for a multiple-correct question", async () => {
  const body = { ...attempt, questions: [question(1, { type: "multiple" })] };
  vi.stubGlobal("fetch", vi.fn(async () => new Response(JSON.stringify(body), { status: 200 })));
  render(<ToastProvider><TestScreen attemptId={9} candidateName="Asha Rao" /></ToastProvider>);
  await userEvent.click(await screen.findByRole("checkbox", { name: /A\s*one/ }));
  await userEvent.click(screen.getByRole("checkbox", { name: /B\s*two/ }));
  expect(screen.getByRole("checkbox", { name: /A\s*one/ })).toBeChecked();
  expect(screen.getByRole("checkbox", { name: /B\s*two/ })).toBeChecked();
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

function renderWithSubmit(submit: () => Response) {
  vi.stubGlobal("fetch", vi.fn(async (url: string) =>
    String(url).endsWith("/submit") ? submit() : new Response(JSON.stringify(attempt), { status: 200 })));
  render(<ToastProvider><TestScreen attemptId={9} candidateName="Asha Rao" /></ToastProvider>);
}

it("shows the answered and marked counts in the summary", async () => {
  renderScreen();
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(screen.getByRole("radio", { name: /A\s*one/ }));
  await userEvent.click(screen.getByRole("button", { name: "Save & Next" }));
  await userEvent.click(screen.getByRole("radio", { name: /A\s*one/ }));
  await userEvent.click(screen.getByRole("button", { name: "Save & Mark for Review" }));
  await userEvent.click(screen.getByRole("button", { name: "Submit" }));
  const row = within(await screen.findByRole("table", { name: "Your answers by section" }))
    .getByRole("rowheader", { name: "Physics: A" }).closest("tr") as HTMLElement;
  const cells = within(row).getAllByRole("cell").map((c) => c.textContent);
  expect(cells).toEqual(["2", "0", "1", "2"]);
});

it("keeps the test open and shows an error when the submit request fails", async () => {
  renderWithSubmit(() => new Response("{}", { status: 500 }));
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(screen.getByRole("button", { name: "Submit" }));
  await userEvent.click(await screen.findByRole("button", { name: "Submit test" }));
  expect(await screen.findByText("Could not submit. Check your connection and try again.")).toBeInTheDocument();
  expect(screen.getByRole("timer")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Submit test" })).toBeEnabled();
});

it("goes to the result page after a successful submit", async () => {
  renderWithSubmit(() => new Response(JSON.stringify({ attemptId: 9, status: "SUBMITTED" }), { status: 200 }));
  await screen.findByRole("heading", { name: "JEE Main 2024 Paper 1" });
  await userEvent.click(screen.getByRole("button", { name: "Submit" }));
  await userEvent.click(await screen.findByRole("button", { name: "Submit test" }));
  await screen.findByText("Your test is submitted");
  expect(window.location.hash).toBe("#/student/results/9");
});
