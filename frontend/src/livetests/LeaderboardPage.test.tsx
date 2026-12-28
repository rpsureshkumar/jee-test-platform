import { render, screen, within } from "@testing-library/react";
import { afterEach, expect, it, vi } from "vitest";
import { LeaderboardPage } from "./LeaderboardPage";

const entry = (rank: number, displayName: string, self = false) => ({
  rank, displayName, totalMarks: 20 - rank, wrongAnswers: 1, self,
  subjectMarks: { Physics: 8, Chemistry: 6, Mathematics: 6 - rank },
});

function reply(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status });
}

afterEach(() => vi.unstubAllGlobals());

it("highlights the student's own row with their rank", async () => {
  vi.stubGlobal("fetch", vi.fn(async () => reply({
    liveTestId: 3, title: "Mock 1", participantCount: 2,
    entries: [entry(1, "Asha"), entry(2, "Ravi", true)],
  })));
  render(<LeaderboardPage liveTestId={3} backHref="#/student/home" />);
  const table = await screen.findByRole("table", { name: "Leaderboard" });
  const mine = within(table).getAllByRole("row").filter((r) => r.getAttribute("aria-current") === "true");
  expect(mine).toHaveLength(1);
  expect(within(mine[0]).getAllByRole("cell")[0]).toHaveTextContent("2");
  expect(mine[0]).toHaveTextContent("Ravi");
  expect(screen.getByText("You are ranked 2 of 2")).toBeInTheDocument();
  expect(within(table).getAllByRole("columnheader").map((h) => h.textContent))
    .toEqual(["Rank", "Name", "Physics", "Chemistry", "Mathematics", "Total"]);
});

it("says no one took the test when nobody submitted", async () => {
  vi.stubGlobal("fetch", vi.fn(async () => reply({ liveTestId: 3, title: "Mock 1", participantCount: 0, entries: [] })));
  render(<LeaderboardPage liveTestId={3} backHref="#/student/home" />);
  expect(await screen.findByText("No one took this test")).toBeInTheDocument();
});

it("tells the student when the test has not ended", async () => {
  vi.stubGlobal("fetch", vi.fn(async () => reply({ code: "LEADERBOARD_NOT_OPEN", message: "Ranks open when the test ends" }, 409)));
  render(<LeaderboardPage liveTestId={3} backHref="#/student/home" />);
  expect(await screen.findByText("Ranks open when the test ends")).toBeInTheDocument();
});

it("offers a retry when loading fails", async () => {
  vi.stubGlobal("fetch", vi.fn(async () => reply({}, 500)));
  render(<LeaderboardPage liveTestId={3} backHref="#/student/home" />);
  expect(await screen.findByRole("button", { name: "Try again" })).toBeInTheDocument();
});
