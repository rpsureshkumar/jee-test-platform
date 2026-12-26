import { useCallback, useEffect, useState } from "react";
import { studentsApi } from "../api/students";
import type { Student } from "../api/students";

export function useStudents() {
  const [students, setStudents] = useState<Student[] | null>(null);
  const [failed, setFailed] = useState(false);

  const reload = useCallback(async () => {
    setFailed(false);
    try {
      setStudents(await studentsApi.list());
    } catch {
      setFailed(true);
    }
  }, []);

  useEffect(() => {
    void reload();
  }, [reload]);

  return { students, failed, reload };
}
