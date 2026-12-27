import { useCallback, useEffect, useRef, useState } from "react";
import { attemptsApi } from "../api/attempts";
import type { AnswerBody } from "../api/attempts";
import { ApiError } from "../api/client";

const RETRY_MS = 5000;

/**
 * Sends answers to the server one question at a time. A save that fails because of the network stays queued
 * (the newest one per question wins) and is retried until it goes through.
 */
export function useSaveQueue(attemptId: number) {
  const pending = useRef(new Map<number, AnswerBody>());
  const running = useRef(false);
  const [offline, setOffline] = useState(false);

  const flush = useCallback(async () => {
    if (running.current) return;
    running.current = true;
    try {
      for (const [questionId, body] of [...pending.current]) {
        try {
          await attemptsApi.saveAnswer(attemptId, questionId, body);
        } catch (error) {
          // The server refused this save (for example after the end time); retrying cannot help.
          if (error instanceof ApiError && error.status >= 400 && error.status < 500) {
            if (pending.current.get(questionId) === body) pending.current.delete(questionId);
            continue;
          }
          setOffline(true);
          return;
        }
        if (pending.current.get(questionId) === body) pending.current.delete(questionId);
      }
      setOffline(false);
    } finally {
      running.current = false;
    }
  }, [attemptId]);

  const enqueue = useCallback((questionId: number, body: AnswerBody) => {
    pending.current.set(questionId, body);
    void flush();
  }, [flush]);

  useEffect(() => {
    if (!offline) return;
    const id = setInterval(() => void flush(), RETRY_MS);
    const onOnline = () => void flush();
    window.addEventListener("online", onOnline);
    return () => {
      clearInterval(id);
      window.removeEventListener("online", onOnline);
    };
  }, [offline, flush]);

  return { offline, enqueue, flush };
}
