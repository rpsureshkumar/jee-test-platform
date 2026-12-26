import { api, ApiError } from "./client";

export interface SessionUser {
  id: number;
  role: "ADMIN" | "STUDENT";
  displayName: string;
  email: string;
  mustChangePassword?: boolean;
}

export const authApi = {
  me: () => api.get<SessionUser>("/auth/me"),
  signIn: (email: string, password: string) => api.post<SessionUser>("/auth/sign-in", { email, password }),
  changePassword: (currentPassword: string, newPassword: string) =>
    api.post<SessionUser>("/auth/change-password", { currentPassword, newPassword }),
  signOut: () => api.post<void>("/auth/sign-out"),
};

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    const body = error.body as { message?: string } | undefined;
    if (body?.message && error.status !== 500) return body.message;
  }
  return "Something went wrong. Try again";
}
