import { act, render, screen } from "@testing-library/react";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { ToastProvider } from "../components/Toast";
import { LiveTestsCard } from "./LiveTestsCard";

const NINE = "2026-12-28T09:00:00Z";

const liveTest = {
  id: 7, title: "Sunday mock", durationMinutes: 180, startTime: NINE, endTime: "2026-12-28T12:00:00Z",
  status: "SCHEDULED", joined: false, attemptId: null,
};

function mockUpcoming(serverNow: string, liveTests: unknown[]) {
  vi.stubGlobal("fetch", vi.fn(async (url: string) => {
    if (url !== "/api/live-tests/upcoming") throw new Error(`Unexpected request ${url}`);
    return new Response(JSON.stringify({ serverNow, liveTests }), { status: 200 });
  }));
}

async function renderCard() {
  render(<ToastProvider><LiveTestsCard /></ToastProvider>);
  await act(async () => {
    await vi.advanceTimersByTimeAsync(0);
  });
}

beforeEach(() => vi.useFakeTimers({ shouldAdvanceTime: false }));
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

it("shows 00:00:10 and a disabled Start button ten seconds before the start", async () => {
  vi.setSystemTime(new Date("2026-12-28T08:59:50Z"));
  mockUpcoming("2026-12-28T08:59:50Z", [liveTest]);
  await renderCard();
  expect(screen.getByRole("timer")).toHaveTextContent("00:00:10");
  expect(screen.getByRole("button", { name: "Start test" })).toBeDisabled();
});

it("enables Start when the countdown reaches zero", async () => {
  vi.setSystemTime(new Date("2026-12-28T08:59:50Z"));
  mockUpcoming("2026-12-28T08:59:50Z", [liveTest]);
  await renderCard();
  await act(async () => {
    await vi.advanceTimersByTimeAsync(10_000);
  });
  expect(screen.getByRole("button", { name: "Start test" })).toBeEnabled();
});

it("counts down from the server clock when the browser clock is wrong", async () => {
  vi.setSystemTime(new Date("2026-12-28T08:00:00Z"));
  mockUpcoming("2026-12-28T08:59:50Z", [liveTest]);
  await renderCard();
  expect(screen.getByRole("timer")).toHaveTextContent("00:00:10");
});

it("says the test was missed when it ended and the student did not join", async () => {
  vi.setSystemTime(new Date("2026-12-28T13:00:00Z"));
  mockUpcoming("2026-12-28T13:00:00Z", [{ ...liveTest, status: "ENDED" }]);
  await renderCard();
  expect(screen.getByText("You missed this test")).toBeInTheDocument();
  expect(screen.queryByRole("button", { name: "Start test" })).not.toBeInTheDocument();
});

it("shows a plain ended state when the student took part", async () => {
  vi.setSystemTime(new Date("2026-12-28T13:00:00Z"));
  mockUpcoming("2026-12-28T13:00:00Z", [{ ...liveTest, status: "ENDED", joined: true, attemptId: 3 }]);
  await renderCard();
  expect(screen.getByText("Test ended")).toBeInTheDocument();
  expect(screen.queryByText("You missed this test")).not.toBeInTheDocument();
});

it("starts the attempt when Start is pressed after the start time", async () => {
  vi.setSystemTime(new Date("2026-12-28T09:00:05Z"));
  const calls: string[] = [];
  vi.stubGlobal("fetch", vi.fn(async (url: string, init?: RequestInit) => {
    calls.push(`${init?.method ?? "GET"} ${url}`);
    if (url === "/api/live-tests/upcoming") {
      return new Response(JSON.stringify({ serverNow: "2026-12-28T09:00:05Z", liveTests: [liveTest] }), { status: 200 });
    }
    return new Response(JSON.stringify({ id: 3, testId: 7 }), { status: 200 });
  }));
  await renderCard();
  await act(async () => {
    screen.getByRole("button", { name: "Start test" }).click();
    await vi.advanceTimersByTimeAsync(0);
  });
  expect(calls).toContain("POST /api/live-tests/7/attempts");
});

it("shows an empty state when no live tests are scheduled", async () => {
  vi.setSystemTime(new Date("2026-12-28T08:00:00Z"));
  mockUpcoming("2026-12-28T08:00:00Z", []);
  await renderCard();
  expect(screen.getByText("No live tests scheduled")).toBeInTheDocument();
});

it("offers a retry when the live tests cannot be loaded", async () => {
  vi.stubGlobal("fetch", vi.fn(async () => new Response("{}", { status: 500 })));
  await renderCard();
  expect(screen.getByText("Could not load the live tests")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Try again" })).toBeInTheDocument();
});
