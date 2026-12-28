import { useEffect, useState } from "react";
import { ClipboardList, ShieldAlert } from "lucide-react";
import { authApi } from "./api/auth";
import type { SessionUser } from "./api/auth";
import { consentApi } from "./api/students";
import { AppShell, NAVIGATION } from "./components/AppShell";
import type { Role } from "./components/AppShell";
import { Card } from "./components/Card";
import { EmptyState } from "./components/EmptyState";
import { MathText } from "./components/MathText";
import { PageHeader } from "./components/PageHeader";
import { Skeleton } from "./components/Skeleton";
import { ToastProvider, useToast } from "./components/Toast";
import { ChangePassword } from "./pages/ChangePassword";
import { ConsentPage } from "./pages/ConsentPage";
import { SignIn } from "./pages/SignIn";
import { LiveTestsCard } from "./livetests/LiveTestsCard";
import { LeaderboardPage } from "./livetests/LeaderboardPage";
import { LiveTestsPage } from "./livetests/LiveTestsPage";
import { QuestionsPage } from "./questions/QuestionsPage";
import { StudentsPage } from "./students/StudentsPage";
import { ProgressPage } from "./progress/ProgressPage";
import { ResultPage } from "./results/ResultPage";
import { InstructionsPage } from "./tests/InstructionsPage";
import { TestScreen } from "./tests/TestScreen";
import { TestsPage } from "./tests/TestsPage";

const LANDING: Record<Role, string> = { admin: "students", student: "home" };

const DENIED = "denied";

function roleOf(user: SessionUser): Role {
  return user.role === "ADMIN" ? "admin" : "student";
}

function pageFromHash(hash: string, role: Role): string {
  const [, hashRole, page] = hash.split("/");
  if (hashRole && hashRole !== role && hashRole in LANDING) return DENIED;
  if (hashRole === role && role === "student" && page === "leaderboard") return page;
  if (hashRole === role && NAVIGATION[role].some((i) => i.key === page)) return page;
  return LANDING[role];
}

type Session = { state: "loading" } | { state: "signed-out" } | { state: "signed-in"; user: SessionUser };

function useWaitingForConsent(enabled: boolean): boolean {
  const [waiting, setWaiting] = useState(false);
  useEffect(() => {
    if (!enabled) return;
    let active = true;
    consentApi.mine().then(
      (consent) => active && setWaiting(!consent.given),
      () => undefined,
    );
    return () => {
      active = false;
    };
  }, [enabled]);
  return waiting;
}

function Workspace({ user, onSignOut }: { user: SessionUser; onSignOut: () => void }) {
  const role = roleOf(user);
  // The whole hash is kept, not only the page, so a move within a page renders: a test's instructions to its
  // attempt, or Students to a student's progress.
  const [hash, setHash] = useState(() => window.location.hash);
  const page = pageFromHash(hash, role);

  useEffect(() => {
    const onChange = () => setHash(window.location.hash);
    window.addEventListener("hashchange", onChange);
    return () => window.removeEventListener("hashchange", onChange);
  }, []);

  const isHome = role === "student" && page === "home";
  // Called before the access-denied return so the hook order stays the same on every render.
  const waitingForConsent = useWaitingForConsent(isHome);

  if (page === DENIED) {
    const landing = NAVIGATION[role].find((i) => i.key === LANDING[role])!;
    return (
      <AppShell role={role} current={landing.key} userName={user.displayName} onSignOut={onSignOut}>
        <PageHeader title="Access denied" />
        <Card>
          <EmptyState
            icon={<ShieldAlert size={24} />}
            title="You do not have access to this page"
            description="This page is for another kind of account."
            action={<a href={`#/${role}/${landing.key}`}>Go to {landing.label}</a>}
          />
        </Card>
      </AppShell>
    );
  }

  const parts = window.location.hash.split("/");
  const boardId = Number(parts[3]);
  const hasBoardId = Number.isInteger(boardId) && boardId > 0;
  if (role === "student" && page === "leaderboard" && hasBoardId) {
    return (
      <AppShell role={role} current="results" userName={user.displayName} onSignOut={onSignOut}>
        <LeaderboardPage liveTestId={boardId} backHref="#/student/home" />
      </AppShell>
    );
  }
  if (role === "admin" && page === "live-tests" && parts[4] === "leaderboard" && hasBoardId) {
    return (
      <AppShell role={role} current={page} userName={user.displayName} onSignOut={onSignOut}>
        <LeaderboardPage liveTestId={boardId} backHref="#/admin/live-tests" />
      </AppShell>
    );
  }

  const label = NAVIGATION[role].find((i) => i.key === page)?.label ?? "Home";

  if (role === "admin" && page === "students") {
    const [, , , studentPart, view] = hash.split("/");
    const studentId = Number(studentPart);
    if (view === "progress" && Number.isInteger(studentId) && studentId > 0) {
      return (
        <AppShell role={role} current={page} userName={user.displayName} onSignOut={onSignOut}>
          <ProgressPage studentId={studentId} />
        </AppShell>
      );
    }
    return (
      <AppShell role={role} current={page} userName={user.displayName} onSignOut={onSignOut}>
        <StudentsPage />
      </AppShell>
    );
  }

  if (role === "student" && page === "tests") {
    const [, , , testPart, kind, attemptPart] = hash.split("/");
    const attemptId = Number(attemptPart);
    if (kind === "attempt" && Number.isInteger(attemptId) && attemptId > 0) {
      return <TestScreen attemptId={attemptId} candidateName={user.displayName} />;
    }
    const testId = Number(testPart);
    return (
      <AppShell role={role} current={page} userName={user.displayName} onSignOut={onSignOut}>
        {Number.isInteger(testId) && testId > 0 ? <InstructionsPage testId={testId} /> : <TestsPage />}
      </AppShell>
    );
  }

  if (role === "student" && page === "results") {
    const resultId = Number(hash.split("/")[3]);
    if (Number.isInteger(resultId) && resultId > 0) {
      return (
        <AppShell role={role} current={page} userName={user.displayName} onSignOut={onSignOut}>
          <ResultPage attemptId={resultId} />
        </AppShell>
      );
    }
  }

  if (role === "student" && page === "progress") {
    return (
      <AppShell role={role} current={page} userName={user.displayName} onSignOut={onSignOut}>
        <ProgressPage />
      </AppShell>
    );
  }

  if (role === "admin" && page === "live-tests") {
    return (
      <AppShell role={role} current={page} userName={user.displayName} onSignOut={onSignOut}>
        <LiveTestsPage />
      </AppShell>
    );
  }

  if (role === "admin" && page === "questions") {
    return (
      <AppShell role={role} current={page} userName={user.displayName} onSignOut={onSignOut}>
        <QuestionsPage />
      </AppShell>
    );
  }

  return (
    <AppShell role={role} current={page} userName={user.displayName} onSignOut={onSignOut}>
      <PageHeader
        title={isHome ? "JEE Test Platform" : label}
        description={isHome ? "Practice timed tests in the same format as the real exam." : undefined}
      />
      {isHome && waitingForConsent && (
        <Card>
          <p role="status">Waiting for your parent's consent</p>
        </Card>
      )}
      {isHome && <LiveTestsCard />}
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
  );
}

function Routes() {
  const toast = useToast();
  const [session, setSession] = useState<Session>({ state: "loading" });

  useEffect(() => {
    let active = true;
    authApi.me().then(
      (user) => active && setSession({ state: "signed-in", user }),
      () => active && setSession({ state: "signed-out" }),
    );
    return () => {
      active = false;
    };
  }, []);

  function signedIn(user: SessionUser) {
    window.location.hash = user.mustChangePassword ? "" : `#/${roleOf(user)}/${LANDING[roleOf(user)]}`;
    setSession({ state: "signed-in", user });
  }

  async function signOut() {
    try {
      await authApi.signOut();
    } catch {
      toast("Could not sign out. Try again", "error");
      return;
    }
    window.location.hash = "";
    setSession({ state: "signed-out" });
  }

  if (session.state === "loading") {
    return (
      <main className="auth-page">
        <div className="auth-card"><Skeleton /></div>
      </main>
    );
  }
  if (session.state === "signed-out") return <SignIn onSignedIn={signedIn} />;
  if (session.user.mustChangePassword) {
    return <ChangePassword onChanged={signedIn} onSignOut={signOut} />;
  }
  return <Workspace user={session.user} onSignOut={signOut} />;
}

const CONSENT_PATH = /^\/consent\/([^/]+)\/?$/;

export function App() {
  const consentToken = CONSENT_PATH.exec(window.location.pathname)?.[1];
  return (
    <ToastProvider>
      {consentToken ? <ConsentPage token={decodeURIComponent(consentToken)} /> : <Routes />}
    </ToastProvider>
  );
}
