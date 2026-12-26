import { useRef, useState } from "react";
import type { FormEvent } from "react";
import { GraduationCap } from "lucide-react";
import { authApi, errorMessage } from "../api/auth";
import type { SessionUser } from "../api/auth";
import { ApiError } from "../api/client";
import { Button } from "../components/Button";
import { Card } from "../components/Card";
import { TextField } from "../components/TextField";
import { useToast } from "../components/Toast";

interface SignInProps {
  onSignedIn: (user: SessionUser) => void;
}

export function SignIn({ onSignedIn }: SignInProps) {
  const toast = useToast();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [errors, setErrors] = useState<{ email?: string; password?: string }>({});
  const [saving, setSaving] = useState(false);
  const passwordRef = useRef<HTMLInputElement>(null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    const found = {
      email: email.trim() ? undefined : "Enter your email",
      password: password ? undefined : "Enter your password",
    };
    setErrors(found);
    if (found.email || found.password) return;

    setSaving(true);
    try {
      onSignedIn(await authApi.signIn(email.trim(), password));
    } catch (error) {
      setPassword("");
      toast(
        error instanceof ApiError && error.status === 401 ? "Email or password is wrong" : errorMessage(error),
        "error",
      );
      setSaving(false);
      passwordRef.current?.focus();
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
          <form className="auth-form" onSubmit={submit} noValidate>
            <h1>Sign in</h1>
            <TextField
              label="Email"
              type="email"
              autoComplete="username"
              inputMode="email"
              value={email}
              error={errors.email}
              onChange={(e) => setEmail(e.target.value)}
            />
            <TextField
              ref={passwordRef}
              label="Password"
              type="password"
              autoComplete="current-password"
              value={password}
              error={errors.password}
              onChange={(e) => setPassword(e.target.value)}
            />
            <Button type="submit" variant="primary" loading={saving}>Sign in</Button>
          </form>
        </Card>
      </div>
    </main>
  );
}
