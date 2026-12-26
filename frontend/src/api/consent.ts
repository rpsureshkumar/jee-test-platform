import { api } from "./client";

export interface ConsentNotice {
  studentName: string;
  noticeVersion: string;
  noticeText: string;
  expiresAt: string;
}

export const consentApi = {
  notice: (token: string) => api.get<ConsentNotice>(`/consent/${encodeURIComponent(token)}`),
  agree: (token: string, parentName: string) =>
    api.post<{ noticeVersion: string }>(`/consent/${encodeURIComponent(token)}`, { parentName }),
};
