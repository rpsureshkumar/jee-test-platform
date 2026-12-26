import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { GraduationCap } from "lucide-react";
import { consentApi } from "../api/consent";
import type { ConsentNotice } from "../api/consent";
import { ApiError } from "../api/client";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { Skeleton } from "../components/Skeleton";
import { TextField } from "../components/TextField";
import { useToast } from "../components/Toast";

const FALLBACK = "Something went wrong. Try again.";

type View =
  | { state: "loading" }
  | { state: "ready"; notice: ConsentNotice }
  | { state: "done" }
  | { state: "unavailable"; message: string };

function apiMessage(error: unknown): string {
  const message = error instanceof ApiError ? (error.body as { message?: string } | undefined)?.message : undefined;
  return message ?? FALLBACK;
}

function isLinkProblem(error: unknown): boolean {
  return error instanceof ApiError && (error.status === 410 || error.status === 404);
}

export function ConsentPage({ token }: { token: string }) {
  const toast = useToast();
  const [view, setView] = useState<View>({ state: "loading" });
  const [parentName, setParentName] = useState("");
  const [nameError, setNameError] = useState<string>();
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    consentApi.notice(token).then(
      (notice) => active && setView({ state: "ready", notice }),
      (error) => active && setView({ state: "unavailable", message: apiMessage(error) }),
    );
    return () => {
      active = false;
    };
  }, [token]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!parentName.trim()) {
      setNameError("Enter your name");
      return;
    }
    setNameError(undefined);
    setSaving(true);
    try {
      await consentApi.agree(token, parentName.trim());
      setView({ state: "done" });
      toast("Consent recorded");
    } catch (error) {
      if (isLinkProblem(error)) {
        setView({ state: "unavailable", message: apiMessage(error) });
        return;
      }
      if (error instanceof ApiError && error.status === 400) setNameError(apiMessage(error));
      else toast(apiMessage(error), "error");
      setSaving(false);
    }
  }

  return (
    <main className="auth-page">
      <div className="auth-card">
        <div className="auth-brand">
          <span className="brand-mark" aria-hidden="true"><GraduationCap size={18} /></span>
          JEE Test Platform
        </div>
        <Card>
          {view.state === "loading" && <Skeleton />}
          {view.state === "unavailable" && (
            <div role="alert">
              <h1>Link not available</h1>
              <p>{view.message}</p>
            </div>
          )}
          {view.state === "done" && (
            <div role="status">
              <h1>Consent recorded</h1>
              <p>Thank you. Your consent is recorded.</p>
            </div>
          )}
          {view.state === "ready" && (
            <form className="auth-form" onSubmit={submit} noValidate>
              <h1>Parent consent for {view.notice.studentName}</h1>
              <p>{view.notice.noticeText}</p>
              <TextField
                label="Your name"
                autoComplete="name"
                value={parentName}
                error={nameError}
                onChange={(e) => setParentName(e.target.value)}
              />
              <Button type="submit" variant="primary" loading={saving}>I agree</Button>
            </form>
          )}
        </Card>
      </div>
    </main>
  );
}
