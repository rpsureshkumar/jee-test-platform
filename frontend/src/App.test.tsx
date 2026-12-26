import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { expect, it } from "vitest";
import { App } from "./App";

it("shows the platform heading", () => {
  render(<App />);
  expect(screen.getByRole("heading", { name: "JEE Test Platform" })).toBeInTheDocument();
});

it("lists the student navigation by default", () => {
  render(<App />);
  const nav = screen.getByRole("navigation", { name: "Student" });
  for (const name of ["Home", "Tests", "Results", "Progress"]) {
    expect(nav).toHaveTextContent(name);
  }
});

it("opens and closes the menu with its button", async () => {
  render(<App />);
  const button = screen.getByRole("button", { name: "Open menu" });
  expect(button).toHaveAttribute("aria-expanded", "false");
  await userEvent.click(button);
  expect(screen.getByRole("button", { name: "Close menu" })).toHaveAttribute("aria-expanded", "true");
  await userEvent.keyboard("{Escape}");
  expect(screen.getByRole("button", { name: "Open menu" })).toBeInTheDocument();
});
