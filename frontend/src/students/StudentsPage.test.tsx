import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { ToastProvider } from "../components/Toast";
import { StudentsPage } from "./StudentsPage";

const student = {
  id: 1, displayName: "Asha Rao", email: "asha@example.com", targetExam: "MAIN", targetYear: 2027,
  parentName: "Meera Rao", parentEmail: "meera@example.com", parentPhone: null, status: "ACTIVE",
  plan: "FREE", mustChangePassword: true, consentStatus: "WAITING", consentedAt: null,
};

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
  render(<ToastProvider><StudentsPage /></ToastProvider>);
}

afterEach(() => vi.unstubAllGlobals());

it("shows 'No students yet' and an Add student button when there are no students", async () => {
  mockApi({ "GET /api/admin/students": () => reply(200, []) });
  renderPage();
  expect(await screen.findByText("No students yet")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Add student" })).toBeInTheDocument();
});

it("shows the limit message in the form when 5 students are already active", async () => {
  mockApi({
    "GET /api/admin/students": () => reply(200, [student]),
    "POST /api/admin/students": () => reply(409, { code: "CONFLICT", message: "You already have 5 active students" }),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "Add student" }));
  await userEvent.type(screen.getByLabelText("Name"), "New Student");
  await userEvent.type(screen.getByLabelText("Email"), "new@example.com");
  await userEvent.type(screen.getByLabelText("Parent name"), "Parent");
  await userEvent.type(screen.getByLabelText("Parent email"), "parent@example.com");
  await userEvent.click(screen.getAllByRole("button", { name: "Add student" }).at(-1)!);
  expect(await screen.findByRole("alert")).toHaveTextContent("You already have 5 active students");
});

it("lists students with name, email, exam, status and consent", async () => {
  mockApi({ "GET /api/admin/students": () => reply(200, [student]) });
  renderPage();
  expect(await screen.findByText("Asha Rao")).toBeInTheDocument();
  expect(screen.getByText("asha@example.com")).toBeInTheDocument();
  expect(screen.getByText("JEE Main 2027")).toBeInTheDocument();
  expect(screen.getByText("Active")).toBeInTheDocument();
  expect(screen.getByRole("columnheader", { name: "Consent" })).toBeInTheDocument();
});

it("shows a field error next to its field", async () => {
  mockApi({
    "GET /api/admin/students": () => reply(200, []),
    "POST /api/admin/students": () => reply(400, { code: "VALIDATION_ERROR", message: "Email is not valid" }),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "Add student" }));
  await userEvent.click(screen.getAllByRole("button", { name: "Add student" }).at(-1)!);
  expect(await screen.findByText("Email is not valid")).toBeInTheDocument();
  expect(screen.getByLabelText("Email")).toHaveAccessibleDescription("Email is not valid");
});

it("shows an error state with a retry when the list cannot load", async () => {
  mockApi({ "GET /api/admin/students": () => reply(500, { code: "INTERNAL_ERROR", message: "Something went wrong" }) });
  renderPage();
  expect(await screen.findByText("Students could not be loaded")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Try again" })).toBeInTheDocument();
});

it("shows Waiting, Given with a date and Withdrawn in the consent column", async () => {
  mockApi({
    "GET /api/admin/students": () => reply(200, [
      student,
      { ...student, id: 2, displayName: "Ravi Iyer", consentStatus: "GIVEN", consentedAt: "2026-03-05T10:00:00Z" },
      { ...student, id: 3, displayName: "Sana Khan", consentStatus: "WITHDRAWN", consentedAt: "2026-03-05T10:00:00Z" },
    ]),
  });
  renderPage();
  expect(await screen.findByText("Waiting")).toBeInTheDocument();
  expect(screen.getByText(/^Given \(.*2026\)$/)).toBeInTheDocument();
  expect(screen.getByText("Withdrawn")).toBeInTheDocument();
});

it("confirms with a toast when the consent link is resent", async () => {
  mockApi({
    "GET /api/admin/students": () => reply(200, [{ ...student, parentEmail: "parent@example.com" }]),
    "POST /api/admin/students/1/consent-link": () => new Response(null, { status: 204 }),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "Resend consent link for Asha Rao" }));
  expect(await screen.findByText("Consent link sent to parent@example.com")).toBeInTheDocument();
});

it("shows an error toast when the email service fails", async () => {
  mockApi({
    "GET /api/admin/students": () => reply(200, [student]),
    "POST /api/admin/students/1/consent-link": () => reply(500, { code: "INTERNAL_ERROR", message: "Something went wrong" }),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "Resend consent link for Asha Rao" }));
  expect(await screen.findByText("Could not send the email. Try again later.")).toBeInTheDocument();
});

it("withdraws consent after confirmation", async () => {
  const given = { ...student, consentStatus: "GIVEN", consentedAt: "2026-03-05T10:00:00Z" };
  const fetchMock = mockApi({
    "GET /api/admin/students": () => reply(200, [given]),
    "POST /api/admin/students/1/consent/withdraw": () => new Response(null, { status: 204 }),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "Withdraw consent for Asha Rao" }));
  await userEvent.click(screen.getByRole("button", { name: "Withdraw" }));
  expect(await screen.findByText("Consent withdrawn for Asha Rao")).toBeInTheDocument();
  expect(fetchMock).toHaveBeenCalledWith("/api/admin/students/1/consent/withdraw", expect.anything());
});

it("shows the temporary password once after a reset", async () => {
  mockApi({
    "GET /api/admin/students": () => reply(200, [student]),
    "POST /api/admin/students/1/reset-password": () => reply(200, { temporaryPassword: "Temp-Pass-123" }),
  });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "Reset password for Asha Rao" }));
  expect(await screen.findByText("Temp-Pass-123")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Copy password" })).toBeInTheDocument();
});
