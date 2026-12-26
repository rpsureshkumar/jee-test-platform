import { useEffect, useState } from "react";
import { ClipboardList } from "lucide-react";
import { AppShell, NAVIGATION } from "./components/AppShell";
import type { Role } from "./components/AppShell";
import { Card } from "./components/Card";
import { EmptyState } from "./components/EmptyState";
import { MathText } from "./components/MathText";
import { PageHeader } from "./components/PageHeader";
import { ToastProvider } from "./components/Toast";

function parseHash(hash: string): { role: Role; page: string } {
  const [, role, page] = hash.split("/");
  if ((role === "admin" || role === "student") && NAVIGATION[role].some((i) => i.key === page)) {
    return { role, page };
  }
  return { role: "student", page: "home" };
}

export function App() {
  const [route, setRoute] = useState(() => parseHash(window.location.hash));

  useEffect(() => {
    const onChange = () => setRoute(parseHash(window.location.hash));
    window.addEventListener("hashchange", onChange);
    return () => window.removeEventListener("hashchange", onChange);
  }, []);

  const { role, page } = route;
  const label = NAVIGATION[role].find((i) => i.key === page)!.label;
  const isHome = role === "student" && page === "home";

  return (
    <ToastProvider>
      <AppShell role={role} current={page}>
        <PageHeader
          title={isHome ? "JEE Test Platform" : label}
          description={isHome ? "Practice timed tests in the same format as the real exam." : undefined}
        />
        <Card>
          {isHome && (
            <p>
              Example: <MathText tex="E = mc^2" />
            </p>
          )}
          {!isHome && (
            <EmptyState
              icon={<ClipboardList size={24} />}
              title={`${label} are not available yet`}
              description="This section is being built. Check back soon."
            />
          )}
        </Card>
      </AppShell>
    </ToastProvider>
  );
}
