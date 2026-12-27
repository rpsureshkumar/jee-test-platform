import { useCallback, useEffect, useState } from "react";
import { questionsApi } from "../api/questions";
import type { QuestionFilters, QuestionPage } from "../api/questions";

export function useQuestions(filters: QuestionFilters, page: number) {
  const [data, setData] = useState<QuestionPage | null>(null);
  const [failed, setFailed] = useState(false);
  const [reloads, setReloads] = useState(0);
  const { subject, chapter, type, difficulty, exam } = filters;

  useEffect(() => {
    let active = true;
    setFailed(false);
    setData(null);
    questionsApi.list({ subject, chapter, type, difficulty, exam }, page).then(
      (result) => active && setData(result),
      () => active && setFailed(true),
    );
    return () => {
      active = false;
    };
  }, [subject, chapter, type, difficulty, exam, page, reloads]);

  const reload = useCallback(() => setReloads((n) => n + 1), []);
  return { data, failed, reload };
}
