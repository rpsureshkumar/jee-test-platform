import { render } from "@testing-library/react";
import { expect, it } from "vitest";
import { MathText } from "./MathText";

it("renders a formula with KaTeX markup", () => {
  const { container } = render(<MathText tex="x^2 + y^2 = r^2" />);
  expect(container.querySelector(".katex")).not.toBeNull();
});
