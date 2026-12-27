import type { ReactNode } from "react";
import { EmptyState } from "./EmptyState";

export interface Column<T> {
  header: string;
  cell: (row: T) => ReactNode;
  numeric?: boolean;
}

interface TableProps<T> {
  caption: string;
  columns: Column<T>[];
  rows: T[];
  rowKey: (row: T) => string;
  compact?: boolean;
  empty: { icon: ReactNode; title: string; description: string; action?: ReactNode };
}

export function Table<T>({ caption, columns, rows, rowKey, empty, compact }: TableProps<T>) {
  if (rows.length === 0) return <EmptyState {...empty} />;
  return (
    <div className="table-wrap">
      <table className={compact ? "table table-compact" : "table table-stacked"}>
        <caption className="visually-hidden-caption">{caption}</caption>
        <thead>
          <tr>
            {columns.map((c) => (
              <th key={c.header} scope="col" className={c.numeric ? "num" : undefined}>{c.header}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={rowKey(row)}>
              {columns.map((c) => (
                <td key={c.header} data-label={c.header} className={c.numeric ? "num" : undefined}>{c.cell(row)}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
