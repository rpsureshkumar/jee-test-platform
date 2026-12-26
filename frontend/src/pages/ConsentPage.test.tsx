import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { ToastProvider } from "../components/Toast";
import { ConsentPage } from "./ConsentPage";

const notice = { studentName: "Asha Rao", noticeVersion: "1", noticeText: "We store test answers.", expiresAt: "2027-01-01T00:00:00Z" };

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
  render(<ToastProvider><ConsentPage token="abc" /></ToastProvider>);
}

afterEach(() => vi.unstubAllGlobals());

it("records consent and thanks the parent after they type their name and agree", async () => {
  const fetchMock = mockApi({
    "GET /api/consent/abc": () => reply(200, notice),
    "POST /api/consent/abc": () => reply(200, { noticeVersion: "1" }),
  });
  renderPage();
  expect(await screen.findByText("We store test answers.")).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: /Asha Rao/ })).toBeInTheDocument();
  await userEvent.type(screen.getByLabelText("Your name"), "Meera Rao");
  await userEvent.click(screen.getByRole("button", { name: "I agree" }));
  expect(await screen.findByText("Thank you. Your consent is recorded.")).toBeInTheDocument();
  const post = fetchMock.mock.calls.find(([, init]) => init?.method === "POST");
  expect(JSON.parse(post![1]!.body as string)).toEqual({ parentName: "Meera Rao" });
});

it("shows the expired message when the link has expired", async () => {
  mockApi({
    "GET /api/consent/abc": () => reply(410, { code: "GONE", message: "This link has expired. Ask for a new one." }),
  });
  renderPage();
  expect(await screen.findByText("This link has expired. Ask for a new one.")).toBeInTheDocument();
  expect(screen.queryByRole("button", { name: "I agree" })).not.toBeInTheDocument();
});

it("asks for a name before sending anything", async () => {
  const fetchMock = mockApi({ "GET /api/consent/abc": () => reply(200, notice) });
  renderPage();
  await userEvent.click(await screen.findByRole("button", { name: "I agree" }));
  expect(screen.getByText("Enter your name")).toBeInTheDocument();
  expect(fetchMock).toHaveBeenCalledTimes(1);
});
