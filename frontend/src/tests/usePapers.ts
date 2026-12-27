import { useCallback, useEffect, useState } from "react";
import { testsApi } from "../api/tests";
import type { TestSummary } from "../api/tests";

export type PapersState =
  | { status: "loading" }
  | { status: "error" }
  | { status: "ready"; papers: TestSummary[] };

export function usePapers(): { state: PapersState; reload: () => void } {
  const [state, setState] = useState<PapersState>({ status: "loading" });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    testsApi.fullPapers().then(
      (papers) => active && setState({ status: "ready", papers }),
      () => active && setState({ status: "error" }),
    );
    return () => {
      active = false;
    };
  }, [attempt]);

  const reload = useCallback(() => {
    setState({ status: "loading" });
    setAttempt((n) => n + 1);
  }, []);

  return { state, reload };
}
