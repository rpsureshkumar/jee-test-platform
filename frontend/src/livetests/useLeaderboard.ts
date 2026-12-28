import { useEffect, useState } from "react";
import { ApiError } from "../api/client";
import { liveTestsApi } from "../api/liveTests";
import type { Leaderboard } from "../api/liveTests";

export type LeaderboardState =
  | { state: "loading" }
  | { state: "ready"; leaderboard: Leaderboard }
  | { state: "held"; message: string }
  | { state: "error" };

export function useLeaderboard(liveTestId: number, retry: number): LeaderboardState {
  const [value, setValue] = useState<LeaderboardState>({ state: "loading" });

  useEffect(() => {
    let active = true;
    const set = (next: LeaderboardState) => {
      if (active) setValue(next);
    };
    setValue({ state: "loading" });
    liveTestsApi.leaderboard(liveTestId).then(
      (leaderboard) => set({ state: "ready", leaderboard }),
      (e: unknown) => {
        const notOpen = e instanceof ApiError && e.status === 409;
        set(notOpen ? { state: "held", message: "Ranks open when the test ends" } : { state: "error" });
      },
    );
    return () => {
      active = false;
    };
  }, [liveTestId, retry]);

  return value;
}
