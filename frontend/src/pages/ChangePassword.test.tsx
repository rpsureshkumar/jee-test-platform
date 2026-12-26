import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { App } from "../App";

const temporary = { id: 1, role: "STUDENT", displayName: "Asha Rao", email: "asha@example.com", mustChangePassword: true };
const changed = { ...temporary, mustChangePassword: false };

function reply(status: number, body?: unknown) {
  return new Response(body === undefined ? null : JSON.stringify(body), { status });
}

function mockApi(changeResponse?: Response) {
  const fetchMock = vi.fn(async (url: string) => {
    if (url.endsWith("/auth/me")) return reply(401, { code: "UNAUTHENTICATED", message: "Not signed in" });
    if (url.endsWith("/auth/sign-in")) return reply(200, temporary);
    if (url.endsWith("/auth/change-password")) return changeResponse ?? reply(200, changed);
    return reply(404, { message: "Not found" });
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

async function signInWithTemporaryPassword() {
  await userEvent.type(await screen.findByLabelText("Email"), "asha@example.com");
  await userEvent.type(screen.getByLabelText("Password"), "temp-pass-123");
  await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
}

beforeEach(() => {
  window.location.hash = "";
});

afterEach(() => {
  vi.unstubAllGlobals();
});

it("opens the change-password page first and nothing else while the password is temporary", async () => {
  mockApi();
  render(<App />);
  await signInWithTemporaryPassword();
  expect(await screen.findByRole("heading", { name: "Choose a new password" })).toBeInTheDocument();
  expect(screen.queryByRole("navigation")).not.toBeInTheDocument();
});

it("tells the student to use at least 10 characters for a 6-character password", async () => {
  const fetchMock = mockApi();
  render(<App />);
  await signInWithTemporaryPassword();
  await userEvent.type(await screen.findByLabelText("Temporary password"), "temp-pass-123");
  await userEvent.type(screen.getByLabelText("New password"), "abc123");
  await userEvent.click(screen.getByRole("button", { name: "Save password" }));
  expect(await screen.findByText("Use at least 10 characters", { selector: ".field-error" })).toBeInTheDocument();
  expect(fetchMock.mock.calls.some(([url]) => String(url).endsWith("/auth/change-password"))).toBe(false);
});

it("rejects a new password equal to the temporary one", async () => {
  mockApi();
  render(<App />);
  await signInWithTemporaryPassword();
  await userEvent.type(await screen.findByLabelText("Temporary password"), "temp-pass-123");
  await userEvent.type(screen.getByLabelText("New password"), "temp-pass-123");
  await userEvent.click(screen.getByRole("button", { name: "Save password" }));
  expect(await screen.findByText("Choose a password different from the temporary one")).toBeInTheDocument();
});

it("opens the student's Home after a successful change", async () => {
  mockApi();
  render(<App />);
  await signInWithTemporaryPassword();
  await userEvent.type(await screen.findByLabelText("Temporary password"), "temp-pass-123");
  await userEvent.type(screen.getByLabelText("New password"), "a-brand-new-secret");
  await userEvent.click(screen.getByRole("button", { name: "Save password" }));
  expect(await screen.findByRole("navigation", { name: "Student" })).toBeInTheDocument();
  expect(screen.getByText("Password changed")).toBeInTheDocument();
  expect(window.location.hash).toBe("#/student/home");
});

it("shows a wrong temporary password next to its field and lets the student retry", async () => {
  mockApi(reply(400, { code: "CURRENT_PASSWORD_WRONG", message: "Current password is wrong" }));
  render(<App />);
  await signInWithTemporaryPassword();
  await userEvent.type(await screen.findByLabelText("Temporary password"), "wrong-one");
  await userEvent.type(screen.getByLabelText("New password"), "a-brand-new-secret");
  await userEvent.click(screen.getByRole("button", { name: "Save password" }));
  expect(await screen.findByText("Current password is wrong")).toBeInTheDocument();
  await waitFor(() => expect(screen.getByRole("button", { name: "Save password" })).toBeEnabled());
});
