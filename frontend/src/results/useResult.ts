import { useEffect, useState } from "react";
import { attemptsApi } from "../api/attempts";
import { ApiError } from "../api/client";
import { resultsApi } from "../api/results";
import type { Result } from "../api/results";
import { clockTime } from "./format";

export type ResultState =
  | { state: "loading" }
  | { state: "ready"; result: Result }
  | { state: "held"; message: string }
  | { state: "error"; message: string };

const LIVE_HELD = "The result will be shown when the live test ends";

function errorBody(e: unknown): { code?: string; message?: string } {
  return e instanceof ApiError && typeof e.body === "object" && e.body !== null ? e.body : {};
}

export function useResult(attemptId: number, retry: number): ResultState {
  const [value, setValue] = useState<ResultState>({ state: "loading" });

  useEffect(() => {
    let active = true;
    const set = (next: ResultState) => {
      if (active) setValue(next);
    };
    setValue({ state: "loading" });
    resultsApi.get(attemptId).then(
      (result) => set({ state: "ready", result }),
      async (e: unknown) => {
        const { code, message } = errorBody(e);
        if (code !== "RESULT_NOT_READY") {
          set({ state: "error", message: "We could not load your result. Try again." });
          return;
        }
        if (message === LIVE_HELD) {
          try {
            // A live attempt ends when the live test ends.
            const attempt = await attemptsApi.get(attemptId);
            set({ state: "held", message: `Results open when the live test ends at ${clockTime(attempt.endsAt)}` });
          } catch {
            set({ state: "held", message: "Results open when the live test ends" });
          }
          return;
        }
        set({ state: "held", message: message ?? "Submit the test to see your result" });
      },
    );
    return () => {
      active = false;
    };
  }, [attemptId, retry]);

  return value;
}
