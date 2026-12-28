import type { ReactNode } from "react";
import { EmptyState } from "./EmptyState";

export interface Column<T> {
  header: string;
  cell: (row: T) => ReactNode;
  numeric?: boolean;
  /** Row buttons: on narrow screens the cell shows no caption. */
  actions?: boolean;
}

function cellClass(c: { numeric?: boolean; actions?: boolean }) {
  return [c.numeric && "num", c.actions && "cell-actions"].filter(Boolean).join(" ") || undefined;
}

interface TableProps<T> {
  caption: string;
  columns: Column<T>[];
  rows: T[];
  rowKey: (row: T) => string;
  compact?: boolean;
  /** Extra class for a row, for example to mark the signed-in student. */
  rowClass?: (row: T) => string | undefined;
  empty: { icon: ReactNode; title: string; description: string; action?: ReactNode };
}

export function Table<T>({ caption, columns, rows, rowKey, empty, compact, rowClass }: TableProps<T>) {
  if (rows.length === 0) return <EmptyState {...empty} />;
  return (
    <div className="table-wrap">
      <table className={compact ? "table table-compact" : "table table-stacked"}>
        <caption className="visually-hidden-caption">{caption}</caption>
        <thead>
          <tr>
            {columns.map((c) => (
              <th key={c.header} scope="col" className={cellClass(c)}>{c.header}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={rowKey(row)} className={rowClass?.(row)} aria-current={rowClass?.(row) ? "true" : undefined}>
              {columns.map((c) => (
                <td key={c.header} data-label={c.header} className={cellClass(c)}>{c.cell(row)}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
