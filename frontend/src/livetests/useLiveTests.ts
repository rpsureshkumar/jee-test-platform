import { useCallback, useEffect, useState } from "react";
import { liveTestsApi } from "../api/liveTests";
import type { LiveTest } from "../api/liveTests";

export function useLiveTests() {
  const [liveTests, setLiveTests] = useState<LiveTest[] | null>(null);
  const [failed, setFailed] = useState(false);

  const reload = useCallback(async () => {
    setFailed(false);
    try {
      setLiveTests(await liveTestsApi.list());
    } catch {
      setFailed(true);
    }
  }, []);

  useEffect(() => {
    void reload();
  }, [reload]);

  return { liveTests, failed, reload };
}
