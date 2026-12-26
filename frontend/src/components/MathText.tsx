import { useLayoutEffect, useRef, useState } from "react";
import katex from "katex";
import "katex/contrib/mhchem";
import "katex/dist/katex.min.css";

interface MathTextProps {
  tex: string;
  display?: boolean;
}

export function MathText({ tex, display = false }: MathTextProps) {
  const ref = useRef<HTMLSpanElement>(null);
  const [failed, setFailed] = useState(false);

  // katex.render builds DOM nodes, which the page's style-src 'self' policy allows; an HTML string would not be.
  useLayoutEffect(() => {
    if (!ref.current) return;
    try {
      katex.render(tex, ref.current, { displayMode: display, throwOnError: true });
      setFailed(false);
    } catch {
      setFailed(true);
    }
  }, [tex, display]);

  if (failed) {
    return (
      <span className="math-error">
        <code>{tex}</code>
        <small>Could not show this formula</small>
      </span>
    );
  }
  return <span ref={ref} className="math-text" role="math" aria-label={tex} />;
}
