import { useCallback, useEffect, useState } from "react";
import { liveTestsApi } from "../api/liveTests";
import type { UpcomingLiveTest } from "../api/liveTests";

export type UpcomingState =
  | { status: "loading" }
  | { status: "error" }
  | { status: "ready"; liveTests: UpcomingLiveTest[]; offsetMs: number };

/** offsetMs is the server clock minus the browser clock, measured once per fetch. */
export function useUpcomingLiveTests(): { state: UpcomingState; reload: () => void } {
  const [state, setState] = useState<UpcomingState>({ status: "loading" });
  const [round, setRound] = useState(0);

  useEffect(() => {
    let active = true;
    liveTestsApi.upcoming().then(
      (res) =>
        active && setState({ status: "ready", liveTests: res.liveTests, offsetMs: Date.parse(res.serverNow) - Date.now() }),
      () => active && setState({ status: "error" }),
    );
    return () => {
      active = false;
    };
  }, [round]);

  const reload = useCallback(() => {
    setState({ status: "loading" });
    setRound((n) => n + 1);
  }, []);

  return { state, reload };
}
