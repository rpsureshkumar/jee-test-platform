import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { ToastProvider } from "../components/Toast";
import { LiveTestsPage } from "./LiveTestsPage";

const running = {
  id: 1, testId: 7, testKind: "FULL_PAPER", durationMinutes: 180, title: "Sunday mock",
  startTime: "2026-12-27T09:00:00+05:30", endTime: "2026-12-27T13:00:00+05:30", status: "LIVE", invitedStudentCount: 3,
};
const upcoming = { ...running, id: 2, title: "Next week mock", status: "SCHEDULED" };
const finished = { ...running, id: 3, title: "Last week mock", status: "ENDED" };
const paper = { id: 7, kind: "FULL_PAPER", examPattern: "MAIN", title: "JEE Main Paper", durationMinutes: 180, questionCount: 75, totalMarks: 300 };

function reply(status: number, body: unknown) {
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
  render(<ToastProvider><LiveTestsPage /></ToastProvider>);
}

afterEach(() => vi.unstubAllGlobals());

it("groups live tests into running, upcoming and finished", async () => {
  mockApi({ "GET /api/admin/live-tests": () => reply(200, [running, upcoming, finished]) });
  renderPage();
  expect(await screen.findByRole("heading", { name: "Running" })).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Upcoming" })).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Finished" })).toBeInTheDocument();
  expect(screen.getByText("Sunday mock")).toBeInTheDocument();
});

it("shows each student as not started, in progress or submitted for a running test", async () => {
  mockApi({
    "GET /api/admin/live-tests": () => reply(200, [running]),
    "GET /api/admin/live-tests/1/participants": () =>
      reply(200, [
        { studentId: 1, displayName: "Asha Rao", status: "SUBMITTED" },
        { studentId: 2, displayName: "Ravi Iyer", status: "IN_PROGRESS" },
        { studentId: 3, displayName: "Meena Das", status: "NOT_STARTED" },
      ]),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "View students for Sunday mock" }));
  const dialog = await screen.findByRole("dialog");
  expect(await within(dialog).findByText("Asha Rao")).toBeInTheDocument();
  expect(within(dialog).getByText("Submitted")).toBeInTheDocument();
  expect(within(dialog).getByText("In progress")).toBeInTheDocument();
  expect(within(dialog).getByText("Not started")).toBeInTheDocument();
});

it("shows 'Start time must be in the future' when the start time is in the past", async () => {
  const fetchMock = mockApi({
    "GET /api/admin/live-tests": () => reply(200, []),
    "GET /api/tests?kind=FULL_PAPER": () => reply(200, [paper]),
  });
  renderPage();
  await userEvent.click((await screen.findAllByRole("button", { name: "Schedule live test" }))[0]);
  await userEvent.selectOptions(await screen.findByLabelText("Test"), "7");
  await userEvent.type(screen.getByLabelText("Title"), "Sunday mock");
  await userEvent.type(screen.getByLabelText("Start time"), "2020-01-01T09:00");
  await userEvent.type(screen.getByLabelText("End time"), "2020-01-01T13:00");
  await userEvent.click(screen.getByRole("button", { name: "Schedule" }));
  expect(await screen.findByText("Start time must be in the future")).toBeInTheDocument();
  expect(fetchMock).not.toHaveBeenCalledWith("/api/admin/live-tests", expect.objectContaining({ method: "POST" }));
});

it("shows the server's start time error next to the field", async () => {
  mockApi({
    "GET /api/admin/live-tests": () => reply(200, []),
    "GET /api/tests?kind=FULL_PAPER": () => reply(200, [paper]),
    "POST /api/admin/live-tests": () => reply(400, { code: "VALIDATION_ERROR", message: "The start time must be in the future" }),
  });
  renderPage();
  await userEvent.click((await screen.findAllByRole("button", { name: "Schedule live test" }))[0]);
  await userEvent.selectOptions(await screen.findByLabelText("Test"), "7");
  await userEvent.type(screen.getByLabelText("Title"), "Sunday mock");
  await userEvent.type(screen.getByLabelText("Start time"), "2999-01-01T09:00");
  await userEvent.type(screen.getByLabelText("End time"), "2999-01-01T13:00");
  await userEvent.click(screen.getByRole("button", { name: "Schedule" }));
  expect(await screen.findByText("Start time must be in the future")).toBeInTheDocument();
});

it("shows an error with a retry when the list cannot be loaded", async () => {
  mockApi({ "GET /api/admin/live-tests": () => reply(500, {}) });
  renderPage();
  expect(await screen.findByText("Live tests could not be loaded")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Try again" })).toBeInTheDocument();
});
