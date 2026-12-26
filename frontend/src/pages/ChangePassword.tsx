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

export const MIN_PASSWORD_LENGTH = 10;

interface ChangePasswordProps {
  onChanged: (user: SessionUser) => void;
  onSignOut: () => void;
}

type Errors = { currentPassword?: string; newPassword?: string };

export function ChangePassword({ onChanged, onSignOut }: ChangePasswordProps) {
  const toast = useToast();
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [errors, setErrors] = useState<Errors>({});
  const [saving, setSaving] = useState(false);
  const currentRef = useRef<HTMLInputElement>(null);
  const newRef = useRef<HTMLInputElement>(null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    const found: Errors = {
      currentPassword: currentPassword ? undefined : "Enter your temporary password",
      newPassword:
        newPassword.length < MIN_PASSWORD_LENGTH
          ? `Use at least ${MIN_PASSWORD_LENGTH} characters`
          : newPassword === currentPassword
            ? "Choose a password different from the temporary one"
            : undefined,
    };
    setErrors(found);
    if (found.currentPassword || found.newPassword) {
      (found.currentPassword ? currentRef : newRef).current?.focus();
      return;
    }

    setSaving(true);
    try {
      const user = await authApi.changePassword(currentPassword, newPassword);
      toast("Password changed");
      onChanged(user);
    } catch (error) {
      const code = error instanceof ApiError ? (error.body as { code?: string } | undefined)?.code : undefined;
      const message = errorMessage(error);
      if (code === "CURRENT_PASSWORD_WRONG") {
        setErrors({ currentPassword: message });
        currentRef.current?.focus();
      } else if (code === "PASSWORD_UNCHANGED" || code === "VALIDATION_ERROR") {
        setErrors({ newPassword: message });
        newRef.current?.focus();
      } else {
        toast(message, "error");
      }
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
          <form className="auth-form" onSubmit={submit} noValidate>
            <h1>Choose a new password</h1>
            <p>Your password was set by your admin. Replace it so that only you know it.</p>
            <TextField
              ref={currentRef}
              label="Temporary password"
              type="password"
              autoComplete="current-password"
              value={currentPassword}
              error={errors.currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
            />
            <TextField
              ref={newRef}
              label="New password"
              type="password"
              autoComplete="new-password"
              help={`At least ${MIN_PASSWORD_LENGTH} characters`}
              value={newPassword}
              error={errors.newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
            />
            <Button type="submit" variant="primary" loading={saving}>Save password</Button>
            <Button type="button" variant="ghost" onClick={onSignOut}>Sign out</Button>
          </form>
        </Card>
      </div>
    </main>
  );
}
