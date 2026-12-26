import { render, screen } from "@testing-library/react";
import { expect, it } from "vitest";
import { App } from "./App";

it("shows the platform heading", () => {
  render(<App />);
  expect(screen.getByRole("heading", { name: "JEE Test Platform" })).toBeInTheDocument();
});
