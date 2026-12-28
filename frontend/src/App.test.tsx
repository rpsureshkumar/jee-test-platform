import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { App } from "./App";

const student = { id: 1, role: "STUDENT", displayName: "Asha Rao", email: "asha@example.com" };
const admin = { id: 2, role: "ADMIN", displayName: "Admin User", email: "admin@example.com" };

function reply(status: number, body?: unknown) {
  return new Response(body === undefined ? null : JSON.stringify(body), { status });
}

/** Fake backend: `me` is the answer to the session check, `signIn` to a sign-in attempt. */
function mockApi(me: Response, signIn?: Response, consentGiven = true) {
  const fetchMock = vi.fn(async (url: string) => {
    if (url.endsWith("/auth/me")) return me;
    if (url.endsWith("/me/consent")) return reply(200, { given: consentGiven });
    if (url.endsWith("/auth/sign-in") && signIn) return signIn;
    if (url.endsWith("/auth/sign-out")) return reply(204);
    return reply(404, { message: "Not found" });
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

const signedOut = () => reply(401, { code: "UNAUTHENTICATED", message: "Not signed in" });

async function fillAndSubmit(password: string) {
  await userEvent.type(await screen.findByLabelText("Email"), "asha@example.com");
  await userEvent.type(screen.getByLabelText("Password"), password);
  await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
}

beforeEach(() => {
  window.location.hash = "";
});

afterEach(() => {
  vi.unstubAllGlobals();
});

it("sends a signed-out visitor to the sign-in page, whatever page they asked for", async () => {
  window.location.hash = "#/student/results";
  mockApi(signedOut());
  render(<App />);
  expect(await screen.findByRole("heading", { name: "Sign in" })).toBeInTheDocument();
  expect(screen.queryByRole("navigation")).not.toBeInTheDocument();
});

it("lands a student on Home with their name in the top bar", async () => {
  mockApi(signedOut(), reply(200, student));
  render(<App />);
  await fillAndSubmit("correct-password");
  expect(await screen.findByRole("heading", { name: "JEE Test Platform" })).toBeInTheDocument();
  expect(screen.getByRole("navigation", { name: "Student" })).toBeInTheDocument();
  expect(document.querySelector(".topbar")).toHaveTextContent("Asha Rao");
  expect(window.location.hash).toBe("#/student/home");
});

it("tells a student on Home that their parent's consent is pending", async () => {
  mockApi(signedOut(), reply(200, student), false);
  render(<App />);
  await fillAndSubmit("correct-password");
  expect(await screen.findByText("Waiting for your parent's consent")).toBeInTheDocument();
});

it("shows no consent notice on Home once consent is given", async () => {
  mockApi(signedOut(), reply(200, student), true);
  render(<App />);
  await fillAndSubmit("correct-password");
  await screen.findByRole("heading", { name: "JEE Test Platform" });
  expect(screen.queryByText("Waiting for your parent's consent")).not.toBeInTheDocument();
});

it("lands the admin on Students", async () => {
  mockApi(signedOut(), reply(200, admin));
  render(<App />);
  await fillAndSubmit("correct-password");
  expect(await screen.findByRole("heading", { name: "Students" })).toBeInTheDocument();
  expect(screen.getByRole("navigation", { name: "Admin" })).toBeInTheDocument();
  expect(window.location.hash).toBe("#/admin/students");
});

it("shows a wrong password message and clears the password field", async () => {
  mockApi(signedOut(), reply(401, { code: "INVALID_CREDENTIALS", message: "Email or password is wrong" }));
  render(<App />);
  await fillAndSubmit("wrong-password");
  expect(await screen.findByText("Email or password is wrong")).toBeInTheDocument();
  await waitFor(() => expect(screen.getByLabelText("Password")).toHaveValue(""));
  expect(screen.getByLabelText("Email")).toHaveValue("asha@example.com");
  expect(screen.getByRole("button", { name: "Sign in" })).toBeEnabled();
});

it("asks for both fields before calling the server", async () => {
  const fetchMock = mockApi(signedOut());
  render(<App />);
  await userEvent.click(await screen.findByRole("button", { name: "Sign in" }));
  expect(screen.getByText("Enter your email")).toBeInTheDocument();
  expect(screen.getByText("Enter your password")).toBeInTheDocument();
  expect(fetchMock).toHaveBeenCalledTimes(1);
});

it("keeps a signed-in person on their page after a reload", async () => {
  window.location.hash = "#/student/results";
  mockApi(reply(200, student));
  render(<App />);
  expect(await screen.findByRole("heading", { name: "Results" })).toBeInTheDocument();
});

it("returns to sign-in after signing out", async () => {
  mockApi(reply(200, student));
  render(<App />);
  await userEvent.click(await screen.findByRole("button", { name: "Sign out" }));
  expect(await screen.findByRole("heading", { name: "Sign in" })).toBeInTheDocument();
});

it("tells a student who opens an admin page that they have no access, without loading admin data", async () => {
  window.location.hash = "#/admin/students";
  const fetchMock = mockApi(reply(200, student));
  render(<App />);
  expect(await screen.findByText("You do not have access to this page")).toBeInTheDocument();
  expect(screen.getByRole("navigation", { name: "Student" })).toBeInTheDocument();
  expect(screen.getByRole("link", { name: "Go to Home" })).toHaveAttribute("href", "#/student/home");
  expect(fetchMock.mock.calls.some(([url]) => String(url).includes("/admin/"))).toBe(false);
});

it("tells a student who goes from Home to an admin page that they have no access", async () => {
  window.location.hash = "#/student/home";
  mockApi(reply(200, student));
  render(<App />);
  await screen.findByRole("heading", { name: "JEE Test Platform" });
  window.location.hash = "#/admin/students";
  window.dispatchEvent(new HashChangeEvent("hashchange"));
  expect(await screen.findByText("You do not have access to this page")).toBeInTheDocument();
});

it("opens the test screen when a started test moves from its instructions to its attempt", async () => {
  window.location.hash = "#/student/tests/7";
  mockApi(reply(200, student));
  render(<App />);
  expect(await screen.findByText("Could not load the instructions")).toBeInTheDocument();
  window.location.hash = "#/student/tests/7/attempt/12";
  window.dispatchEvent(new HashChangeEvent("hashchange"));
  expect(await screen.findByText("Could not open your test")).toBeInTheDocument();
});

it("takes an admin from Students to a student's progress and back without a reload", async () => {
  window.location.hash = "#/admin/students";
  mockApi(reply(200, admin));
  render(<App />);
  await screen.findByRole("heading", { name: "Students" });
  window.location.hash = "#/admin/students/5/progress";
  window.dispatchEvent(new HashChangeEvent("hashchange"));
  // The fake backend has no progress for this student, so the progress page shows its load error.
  expect(await screen.findByText("Progress could not be loaded")).toBeInTheDocument();
  window.location.hash = "#/admin/students";
  window.dispatchEvent(new HashChangeEvent("hashchange"));
  expect(await screen.findByRole("heading", { name: "Students" })).toBeInTheDocument();
});

it("opens the test screen when a started attempt is added to the tests address", async () => {
  window.location.hash = "#/student/tests";
  mockApi(reply(200, student));
  render(<App />);
  await screen.findByRole("heading", { name: "Tests" });
  window.location.hash = "#/student/tests/7/attempt/9";
  window.dispatchEvent(new HashChangeEvent("hashchange"));
  expect(await screen.findByText("Could not open your test")).toBeInTheDocument();
  expect(screen.queryByRole("heading", { name: "Tests" })).not.toBeInTheDocument();
});

it("tells an admin who opens a student page that they have no access", async () => {
  window.location.hash = "#/student/home";
  mockApi(reply(200, admin));
  render(<App />);
  expect(await screen.findByText("You do not have access to this page")).toBeInTheDocument();
});

it("opens and closes the menu with its button", async () => {
  mockApi(reply(200, student));
  render(<App />);
  const button = await screen.findByRole("button", { name: "Open menu" });
  expect(button).toHaveAttribute("aria-expanded", "false");
  await userEvent.click(button);
  expect(screen.getByRole("button", { name: "Close menu" })).toHaveAttribute("aria-expanded", "true");
  await userEvent.keyboard("{Escape}");
  expect(screen.getByRole("button", { name: "Open menu" })).toBeInTheDocument();
});
