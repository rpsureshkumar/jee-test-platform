import { useLayoutEffect, useRef, useState } from "react";
import type { ScorePoint } from "../api/progress";

export interface ChartPoint {
  key: number;
  title: string;
  date: string;
  axisDate: string;
  percentage: number;
}

const DEFAULT_WIDTH = 640;
const HEIGHT = 260;
const LEFT = 44;
const RIGHT = 32;
const TOP = 16;
const BOTTOM = 36;
const LABEL_WIDTH = 56;
const GRID = [0, 25, 50, 75, 100];

export function shortDate(iso: string): string {
  return new Date(iso).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" });
}

function axisDate(iso: string): string {
  return new Date(iso).toLocaleDateString("en-IN", { day: "numeric", month: "short" });
}

/** An empty subject means the total score of each test. */
export function chartPoints(points: ScorePoint[], subject: string): ChartPoint[] {
  const result: ChartPoint[] = [];
  for (const p of points) {
    const percentage = subject === "" ? p.percentage : p.subjects.find((s) => s.subject === subject)?.percentage;
    if (percentage !== undefined) {
      result.push({
        key: p.attemptId,
        title: p.testTitle,
        date: shortDate(p.submittedAt),
        axisDate: axisDate(p.submittedAt),
        percentage,
      });
    }
  }
  return result;
}

/** Measures the container so the SVG is drawn 1:1 and its text keeps a fixed pixel size. */
function useWidth() {
  const ref = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(DEFAULT_WIDTH);
  useLayoutEffect(() => {
    const el = ref.current;
    if (!el) return;
    const measure = () => {
      if (el.clientWidth > 0) setWidth(el.clientWidth);
    };
    measure();
    if (typeof ResizeObserver === "undefined") return;
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    return () => observer.disconnect();
  }, []);
  return { ref, width };
}

export function ScoreChart({ points, label }: { points: ChartPoint[]; label: string }) {
  const { ref, width } = useWidth();
  const plotW = width - LEFT - RIGHT;
  const plotH = HEIGHT - TOP - BOTTOM;
  const x = (i: number) => (points.length === 1 ? LEFT + plotW / 2 : LEFT + (plotW * i) / (points.length - 1));
  const y = (v: number) => TOP + plotH * (1 - v / 100);
  const labelEvery = Math.max(1, Math.ceil((points.length * LABEL_WIDTH) / plotW));
  const path = points.map((p, i) => `${i === 0 ? "M" : "L"}${x(i)},${y(p.percentage)}`).join(" ");

  return (
    <div ref={ref} className="score-chart-wrap">
      <svg className="score-chart" width={width} height={HEIGHT} viewBox={`0 0 ${width} ${HEIGHT}`} role="group" aria-label={label}>
        {GRID.map((g) => (
          <g key={g}>
            <line className="chart-grid" x1={LEFT} x2={width - RIGHT} y1={y(g)} y2={y(g)} />
            <text className="chart-axis" x={LEFT - 8} y={y(g)} textAnchor="end" dominantBaseline="middle">{g}%</text>
          </g>
        ))}
        {points.length > 1 && <path className="chart-line" d={path} fill="none" />}
        {points.map((p, i) => (
          <g key={p.key}>
            <circle
              className="chart-point"
              cx={x(i)}
              cy={y(p.percentage)}
              r={5}
              role="img"
              aria-label={`${p.title}, ${p.date}: ${p.percentage}%`}
            >
              <title>{`${p.title}, ${p.date}: ${p.percentage}%`}</title>
            </circle>
            {i % labelEvery === 0 && (
              <text className="chart-axis" x={x(i)} y={HEIGHT - 12} textAnchor="middle">{p.axisDate}</text>
            )}
          </g>
        ))}
      </svg>
    </div>
  );
}
