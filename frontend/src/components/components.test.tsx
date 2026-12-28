import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { Button } from "./Button";
import { Countdown, formatRemaining } from "./Countdown";
import { Dialog } from "./Dialog";
import { Select } from "./Select";
import { Table } from "./Table";
import { TextField } from "./TextField";
import { ToastProvider, useToast } from "./Toast";

afterEach(() => vi.useRealTimers());

it("disables a loading button so it cannot be pressed twice", () => {
  render(<Button loading>Save</Button>);
  expect(screen.getByRole("button", { name: "Save" })).toBeDisabled();
});

it("links a text field to its label and error", () => {
  render(<TextField label="Email" error="Enter an email like name@example.com" />);
  const input = screen.getByLabelText("Email");
  expect(input).toHaveAccessibleDescription("Enter an email like name@example.com");
  expect(input).toBeInvalid();
});

it("labels a select", () => {
  render(<Select label="Subject" options={[{ value: "p", label: "Physics" }]} />);
  expect(screen.getByRole("combobox", { name: "Subject" })).toBeInTheDocument();
});

it("shows the empty state when a table has no rows", () => {
  render(
    <Table
      caption="Students"
      columns={[{ header: "Name", cell: (r: { n: string }) => r.n }]}
      rows={[]}
      rowKey={(r) => r.n}
      empty={{ icon: null, title: "No students yet", description: "Add a student to begin." }}
    />,
  );
  expect(screen.getByText("No students yet")).toBeInTheDocument();
});

it("renders table rows with column headers", () => {
  render(
    <Table
      caption="Students"
      columns={[{ header: "Name", cell: (r: { n: string }) => r.n }]}
      rows={[{ n: "Asha" }]}
      rowKey={(r) => r.n}
      empty={{ icon: null, title: "", description: "" }}
    />,
  );
  expect(screen.getByRole("columnheader", { name: "Name" })).toBeInTheDocument();
  expect(screen.getByRole("cell", { name: "Asha" })).toBeInTheDocument();
});

it("shows a dialog title and its actions", () => {
  render(
    <Dialog open title="Delete test?" onClose={() => {}} actions={<Button>Cancel</Button>}>
      This cannot be undone.
    </Dialog>,
  );
  expect(screen.getByRole("dialog", { name: "Delete test?" })).toBeInTheDocument();
});

it("announces a toast", async () => {
  function Trigger() {
    const toast = useToast();
    return <button onClick={() => toast("Saved")}>Go</button>;
  }
  render(
    <ToastProvider>
      <Trigger />
    </ToastProvider>,
  );
  await userEvent.click(screen.getByText("Go"));
  expect(screen.getByText("Saved")).toBeInTheDocument();
});

it("formats remaining time", () => {
  expect(formatRemaining(3725)).toBe("1:02:05");
});

it("pads hours to two digits when asked", () => {
  expect(formatRemaining(10, true)).toBe("00:00:10");
  expect(formatRemaining(3725, true)).toBe("01:02:05");
});

it("counts down and calls onExpire at zero", () => {
  vi.useFakeTimers();
  const onExpire = vi.fn();
  render(<Countdown endsAt={Date.now() + 2000} onExpire={onExpire} />);
  expect(screen.getByRole("timer")).toHaveTextContent("0:00:02");
  act(() => {
    vi.advanceTimersByTime(2000);
  });
  expect(screen.getByRole("timer")).toHaveTextContent("0:00:00");
  expect(onExpire).toHaveBeenCalledTimes(1);
});
