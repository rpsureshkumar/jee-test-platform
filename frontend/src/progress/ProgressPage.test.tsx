import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ToastProvider } from "../components/Toast";
import { ProgressPage } from "./ProgressPage";

function point(id: number, day: number, percentage: number) {
  return {
    attemptId: id, testId: id, testTitle: `Mock ${id}`, submittedAt: `2026-12-${String(day).padStart(2, "0")}T10:00:00Z`,
    marks: percentage, maxMarks: 100, percentage,
    subjects: [
      { subject: "Physics", marks: 10, maxMarks: 20, percentage: 50 },
      ...(id === 1 ? [] : [{ subject: "Chemistry", marks: 5, maxMarks: 20, percentage: 25 }]),
    ],
  };
}

const weak = { subject: "Physics", chapter: "kinematics", questionsSeen: 8, correctCount: 2, accuracyPercentage: 25 };

function respond(routes: Record<string, unknown>) {
  vi.stubGlobal("fetch", vi.fn(async (url: string, init?: { method?: string }) => {
    const key = `${init?.method ?? "GET"} ${url}`;
    if (!(key in routes)) return new Response("{}", { status: 500 });
    return new Response(JSON.stringify(routes[key]), { status: 200 });
  }));
}

function show(studentId?: number) {
  render(<ToastProvider><ProgressPage studentId={studentId} /></ToastProvider>);
}

afterEach(() => {
  vi.unstubAllGlobals();
  window.location.hash = "";
});

describe("ProgressPage", () => {
  it("shows three dated points for three tests", async () => {
    respond({ "GET /api/students/me/progress": { studentId: 1, scorePoints: [point(1, 1, 40), point(2, 8, 55), point(3, 15, 70)], weakChapters: [weak], attemptsConsidered: 3 } });
    show();
    const points = await screen.findAllByRole("img", { name: /Mock \d, .*2026: \d+%/ });
    expect(points).toHaveLength(3);
    expect(points[0]).toHaveAccessibleName("Mock 1, 1 Dec 2026: 40%");
  });

  it("asks the student to take a test when none is submitted", async () => {
    respond({ "GET /api/students/me/progress": { studentId: 1, scorePoints: [], weakChapters: [], attemptsConsidered: 0 } });
    show();
    expect(await screen.findByText("Take a test to see your progress")).toBeInTheDocument();
  });

  it("filters the chart by subject", async () => {
    respond({ "GET /api/students/me/progress": { studentId: 1, scorePoints: [point(1, 1, 40), point(2, 8, 55), point(3, 15, 70)], weakChapters: [], attemptsConsidered: 3 } });
    show();
    await screen.findAllByRole("img", { name: /Mock/ });
    await userEvent.selectOptions(screen.getByLabelText("Subject"), "Chemistry");
    expect(screen.getAllByRole("img", { name: /Mock/ })).toHaveLength(2);
  });

  it("opens a chapter test from a weak chapter", async () => {
    respond({
      "GET /api/students/me/progress": { studentId: 1, scorePoints: [point(1, 1, 40)], weakChapters: [weak], attemptsConsidered: 1 },
      "POST /api/tests/chapter": { id: 9, title: "Kinematics", durationMinutes: 20, questionCount: 10 },
    });
    show();
    expect(await screen.findByText("Kinematics")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Practise Kinematics" }));
    await waitFor(() => expect(window.location.hash).toBe("#/student/tests/9"));
  });

  it("shows a student's progress to the admin without practise buttons", async () => {
    respond({ "GET /api/admin/students/7/progress": { studentId: 7, scorePoints: [point(1, 1, 40)], weakChapters: [weak], attemptsConsidered: 1 } });
    show(7);
    expect(await screen.findByText("Kinematics")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Practise/ })).not.toBeInTheDocument();
  });

  it("offers a retry when loading fails", async () => {
    respond({});
    show();
    expect(await screen.findByText("Progress could not be loaded")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Try again" })).toBeInTheDocument();
  });
});
