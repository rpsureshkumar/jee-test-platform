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
  /** Show hours with two digits, for example 00:00:10. */
  padHours?: boolean;
}

export function formatRemaining(totalSeconds: number, padHours = false): string {
  const s = Math.max(0, totalSeconds);
  const two = (n: number) => String(n).padStart(2, "0");
  const hours = Math.floor(s / 3600);
  return `${padHours ? two(hours) : hours}:${two(Math.floor((s % 3600) / 60))}:${two(s % 60)}`;
}

const secondsLeft = (endsAt: number) => Math.max(0, Math.ceil((endsAt - Date.now()) / 1000));

export function Countdown({ endsAt, onExpire, warnAtSeconds = 300, cautionAtSeconds = 600, padHours = false }: CountdownProps) {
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
      {formatRemaining(seconds, padHours)}
    </span>
  );
}
