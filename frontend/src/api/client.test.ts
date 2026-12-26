import { afterEach, expect, it, vi } from "vitest";
import { api, ApiError } from "./client";

afterEach(() => vi.unstubAllGlobals());

it("sends requests under the /api base path", async () => {
  const fetchMock = vi.fn().mockResolvedValue(new Response('{"ok":true}', { status: 200 }));
  vi.stubGlobal("fetch", fetchMock);

  const result = await api.get<{ ok: boolean }>("/health");

  expect(fetchMock.mock.calls[0][0]).toBe("/api/health");
  expect(result).toEqual({ ok: true });
});

it("throws an ApiError carrying the status and body on failure", async () => {
  vi.stubGlobal(
    "fetch",
    vi.fn().mockImplementation(async () => new Response('{"code":"X"}', { status: 400 })),
  );

  await expect(api.post("/things", {})).rejects.toMatchObject({
    status: 400,
    body: { code: "X" },
  });
  await expect(api.post("/things", {})).rejects.toBeInstanceOf(ApiError);
});
