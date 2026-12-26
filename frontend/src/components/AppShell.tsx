import { useEffect, useId, useState } from "react";
import type { ReactNode } from "react";
import { BarChart3, BookOpen, ClipboardList, GraduationCap, Home, LogOut, Menu, Radio, TrendingUp, Users, X } from "lucide-react";
import type { LucideIcon } from "lucide-react";

export type Role = "admin" | "student";

interface NavItem {
  key: string;
  label: string;
  icon: LucideIcon;
}

export const NAVIGATION: Record<Role, NavItem[]> = {
  admin: [
    { key: "students", label: "Students", icon: Users },
    { key: "questions", label: "Questions", icon: BookOpen },
    { key: "tests", label: "Tests", icon: ClipboardList },
    { key: "live-tests", label: "Live tests", icon: Radio },
  ],
  student: [
    { key: "home", label: "Home", icon: Home },
    { key: "tests", label: "Tests", icon: ClipboardList },
    { key: "results", label: "Results", icon: BarChart3 },
    { key: "progress", label: "Progress", icon: TrendingUp },
  ],
};

interface AppShellProps {
  role: Role;
  current: string;
  userName: string;
  onSignOut: () => void;
  children: ReactNode;
}

export function AppShell({ role, current, userName, onSignOut, children }: AppShellProps) {
  const [open, setOpen] = useState(false);
  const navId = useId();
  const items = NAVIGATION[role];
  const currentLabel = items.find((i) => i.key === current)?.label ?? "";

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [open]);

  return (
    <div className="app-shell">
      <aside id={navId} className={`sidebar${open ? " open" : ""}`}>
        <div className="sidebar-brand">
          <span className="brand-mark" aria-hidden="true"><GraduationCap size={18} /></span>
          JEE Test Platform
        </div>
        <nav aria-label={role === "admin" ? "Admin" : "Student"}>
          {items.map(({ key, label, icon: Icon }) => (
            <a
              key={key}
              className="nav-link"
              href={`#/${role}/${key}`}
              aria-current={key === current ? "page" : undefined}
              onClick={() => setOpen(false)}
            >
              <Icon size={18} aria-hidden="true" />
              {label}
            </a>
          ))}
        </nav>
        <div className="sidebar-footer">
          <button type="button" className="nav-link nav-button" onClick={onSignOut}>
            <LogOut size={18} aria-hidden="true" />
            Sign out
          </button>
        </div>
      </aside>
      {open && <div className="sidebar-backdrop" onClick={() => setOpen(false)} aria-hidden="true" />}
      <div className="app-main">
        <header className="topbar">
          <button
            type="button"
            className="btn btn-ghost icon-btn menu-btn"
            aria-label={open ? "Close menu" : "Open menu"}
            aria-expanded={open}
            aria-controls={navId}
            onClick={() => setOpen((o) => !o)}
          >
            {open ? <X size={20} aria-hidden="true" /> : <Menu size={20} aria-hidden="true" />}
          </button>
          <span className="topbar-title">{currentLabel}</span>
          <div className="topbar-user"><span>{userName}</span></div>
        </header>
        <main className="page">{children}</main>
      </div>
    </div>
  );
}
