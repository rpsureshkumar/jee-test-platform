import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { ToastProvider } from "../components/Toast";
import { QuestionsPage } from "./QuestionsPage";

const summaryRow = {
  id: 7, questionId: "adv-2024-p1-che-17", exam: "JEE Advanced", year: 2024, subject: "Chemistry",
  chapter: "phenols", topic: "phenols", difficulty: "hard", type: "single", status: "approved",
  stem: "Match $x^2$ with the list",
};

const page = {
  questions: [summaryRow], page: 1, pageSize: 20, total: 1,
  chapterCounts: [{ subject: "Chemistry", chapter: "phenols", count: 1 }],
};

const detail = {
  ...summaryRow, paper: 1, number: 17,
  stem: "Find $\\frac{a}{b}$ for the list shown.",
  options: [{ key: "A", text: "P-2" }, { key: "B", text: "P-3" }],
  answer: { accepted: [["B"]], range: null, integer: false, keyText: "(B)" },
  solution: "The answer is (B).",
  media: [{ url: "/question-media/lists.png", altText: "List-I and List-II" }],
};

function reply(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status });
}

function mockApi(routes: Record<string, () => Response>) {
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const route = routes[`${init?.method ?? "GET"} ${url}`];
    if (!route) throw new Error(`Unexpected request ${init?.method} ${url}`);
    return route();
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

function renderPage() {
  render(<ToastProvider><QuestionsPage /></ToastProvider>);
}

afterEach(() => vi.unstubAllGlobals());

it("shows the formula and the diagram with its alt text when a question is opened", async () => {
  mockApi({
    "GET /api/admin/questions?page=1": () => reply(page),
    "GET /api/admin/questions/7": () => reply(detail),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "Preview adv-2024-p1-che-17" }));
  const preview = await screen.findByRole("article", { name: "Question adv-2024-p1-che-17" });
  expect(preview.querySelector(".katex")).not.toBeNull();
  expect(within(preview).getByRole("img", { name: "List-I and List-II" })).toHaveAttribute("src", "/question-media/lists.png");
  expect(within(preview).getByText("P-3")).toBeInTheDocument();
  expect(within(preview).getByText("The answer is (B).")).toBeInTheDocument();
});

it("lists both failed files with their reasons when the import finishes", async () => {
  mockApi({
    "GET /api/admin/questions?page=1": () => reply(page),
    "POST /api/admin/questions/import": () =>
      reply({
        imported: 3, unchanged: 0, skipped: 0, failed: 2, skippedFiles: [],
        failures: [
          { file: "physics/a.yaml", reason: "chapter foo is not in the chapter list for Physics" },
          { file: "maths/b.yaml", reason: "answer does not match type single" },
        ],
      }),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "Import questions" }));
  const dialog = await screen.findByRole("dialog", { name: "Import finished" });
  expect(within(dialog).getByText("physics/a.yaml")).toBeInTheDocument();
  expect(within(dialog).getByText("chapter foo is not in the chapter list for Physics")).toBeInTheDocument();
  expect(within(dialog).getByText("maths/b.yaml")).toBeInTheDocument();
  expect(within(dialog).getByText("answer does not match type single")).toBeInTheDocument();
});

it("asks the server for the chosen subject from page one", async () => {
  const fetchMock = mockApi({
    "GET /api/admin/questions?page=1": () => reply(page),
    "GET /api/admin/questions?page=1&subject=Physics": () => reply({ ...page, questions: [] }),
  });
  renderPage();
  await userEvent.selectOptions(await screen.findByLabelText("Subject"), "Physics");
  expect(await screen.findByText("No questions found")).toBeInTheDocument();
  expect(fetchMock).toHaveBeenCalledWith("/api/admin/questions?page=1&subject=Physics", expect.anything());
});

it("offers to try again when the list cannot be loaded", async () => {
  mockApi({ "GET /api/admin/questions?page=1": () => reply({ message: "down" }, 500) });
  renderPage();
  expect(await screen.findByText("Questions could not be loaded")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Try again" })).toBeInTheDocument();
});
