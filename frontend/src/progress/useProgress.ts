import { useEffect, useState } from "react";
import { progressApi } from "../api/progress";
import type { Progress } from "../api/progress";

export type ProgressState =
  | { state: "loading" }
  | { state: "ready"; progress: Progress }
  | { state: "error" };

/** Loads the signed-in student's progress, or a given student's when an admin passes studentId. */
export function useProgress(studentId: number | undefined, retry: number): ProgressState {
  const [value, setValue] = useState<ProgressState>({ state: "loading" });

  useEffect(() => {
    let active = true;
    setValue({ state: "loading" });
    const request = studentId === undefined ? progressApi.mine() : progressApi.forStudent(studentId);
    request.then(
      (progress) => active && setValue({ state: "ready", progress }),
      () => active && setValue({ state: "error" }),
    );
    return () => {
      active = false;
    };
  }, [studentId, retry]);

  return value;
}
