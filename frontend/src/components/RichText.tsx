import { Fragment } from "react";
import { MathText } from "./MathText";

// $$...$$ display formulas, $...$ inline formulas, **bold** and *italic*, as used in the question files.
const TOKEN = /(\$\$[\s\S]+?\$\$|\$[^$\n]+?\$|\*\*[^*]+?\*\*|\*[^*\n]+?\*)/g;

function renderLine(line: string) {
  return line.split(TOKEN).map((part, index) => {
    if (part.startsWith("$$")) return <MathText key={index} tex={part.slice(2, -2)} display />;
    if (part.startsWith("$") && part.length > 1) return <MathText key={index} tex={part.slice(1, -1)} />;
    if (part.startsWith("**")) return <strong key={index}>{part.slice(2, -2)}</strong>;
    if (part.startsWith("*") && part.length > 2) return <em key={index}>{part.slice(1, -1)}</em>;
    return <Fragment key={index}>{part}</Fragment>;
  });
}

export function RichText({ text }: { text: string }) {
  const lines = text.trim().split("\n");
  return (
    <div className="rich-text">
      {lines.map((line, index) => (
        <p key={index}>{renderLine(line)}</p>
      ))}
    </div>
  );
}
