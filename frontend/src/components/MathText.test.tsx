import { render, screen } from "@testing-library/react";
import { expect, it } from "vitest";
import { MathText } from "./MathText";

it("renders a formula with KaTeX markup", () => {
  const { container } = render(<MathText tex="x^2 + y^2 = r^2" />);
  expect(container.querySelector(".katex")).not.toBeNull();
});

it("shows the raw text and a message when the formula is invalid", () => {
  const { container } = render(<MathText tex={"\\frac{1}{"} />);
  expect(container.querySelector(".katex")).toBeNull();
  expect(screen.getByText("\\frac{1}{")).toBeInTheDocument();
  expect(screen.getByText("Could not show this formula")).toBeInTheDocument();
});
