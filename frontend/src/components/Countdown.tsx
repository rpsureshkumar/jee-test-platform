import { useEffect, useState } from "react";
import { Clock } from "lucide-react";

interface CountdownProps {
  /** Moment the countdown ends, in milliseconds since the epoch. */
  endsAt: number;
  onExpire?: () => void;
  /** Seconds left at which the timer turns red. */
  warnAtSeconds?: number;
  /** Seconds left at which the timer turns amber. */
  cautionAtSeconds?: number;
}

export function formatRemaining(totalSeconds: number): string {
  const s = Math.max(0, totalSeconds);
  const two = (n: number) => String(n).padStart(2, "0");
  return `${Math.floor(s / 3600)}:${two(Math.floor((s % 3600) / 60))}:${two(s % 60)}`;
}

const secondsLeft = (endsAt: number) => Math.max(0, Math.ceil((endsAt - Date.now()) / 1000));

export function Countdown({ endsAt, onExpire, warnAtSeconds = 300, cautionAtSeconds = 600 }: CountdownProps) {
  const [seconds, setSeconds] = useState(() => secondsLeft(endsAt));

  useEffect(() => {
    setSeconds(secondsLeft(endsAt));
    const id = setInterval(() => {
      const next = secondsLeft(endsAt);
      setSeconds(next);
      if (next === 0) {
        clearInterval(id);
        onExpire?.();
      }
    }, 1000);
    return () => clearInterval(id);
  }, [endsAt, onExpire]);

  return (
    <span className={`countdown${seconds <= warnAtSeconds ? " low" : seconds <= cautionAtSeconds ? " caution" : ""}`} role="timer" aria-label="Time left">
      <Clock size={18} aria-hidden="true" />
      {formatRemaining(seconds)}
    </span>
  );
}
