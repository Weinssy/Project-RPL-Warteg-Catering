import { NextRequest } from "next/server";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ADMIN_COOKIE_NAME } from "@/lib/config";

const mockHeadersMap = new Map<string, string>();
const mockCookiesMap = new Map<string, string>();
const mockCookieSet = vi.fn();
const mockRpc = vi.fn();

vi.mock("next/headers", () => ({
  headers: async () => ({
    get: (name: string) => mockHeadersMap.get(name.toLowerCase()) ?? null,
  }),
  cookies: async () => ({
    get: (name: string) => {
      const value = mockCookiesMap.get(name);
      return value !== undefined ? { value } : undefined;
    },
    set: mockCookieSet,
  }),
}));

vi.mock("@/lib/supabase/server", () => ({
  createSupabaseServerClient: () => ({
    rpc: mockRpc,
  }),
  hasServiceRoleKey: () => false,
}));

import {
  extractBearerToken,
  getAdminTokenFromCookie,
  isAndroidClient,
} from "@/lib/auth";
import { POST as loginPost } from "@/app/api/admin/auth/login/route";
import { POST as logoutPost } from "@/app/api/admin/auth/logout/route";

describe("Bearer token & client platform detection", () => {
  beforeEach(() => {
    mockHeadersMap.clear();
    mockCookiesMap.clear();
    mockCookieSet.mockClear();
    mockRpc.mockReset();
  });

  it("mengekstrak token dari header Authorization Bearer secara case-insensitive", () => {
    expect(extractBearerToken("Bearer abc123")).toBe("abc123");
    expect(extractBearerToken("bearer  tok_xyz  ")).toBe("tok_xyz");
    expect(extractBearerToken("Basic abc")).toBeNull();
    expect(extractBearerToken("Bearer   ")).toBeNull();
    expect(extractBearerToken(null)).toBeNull();
  });

  it("mengenali header X-Client-Platform android tanpa membocorkan untuk browser biasa", () => {
    const androidReq = new Request("http://localhost/api/admin/auth/login", {
      headers: { "X-Client-Platform": "android" },
    });
    const webReq = new Request("http://localhost/api/admin/auth/login");
    expect(isAndroidClient(androidReq)).toBe(true);
    expect(isAndroidClient(webReq)).toBe(false);
  });

  it("memprioritaskan Authorization Bearer di getAdminTokenFromCookie sebelum fallback cookie", async () => {
    mockHeadersMap.set("authorization", "Bearer bearer_token_1");
    mockCookiesMap.set(ADMIN_COOKIE_NAME, "cookie_token_1");

    expect(await getAdminTokenFromCookie()).toBe("bearer_token_1");

    mockHeadersMap.delete("authorization");
    expect(await getAdminTokenFromCookie()).toBe("cookie_token_1");

    mockHeadersMap.set("authorization", "Basic invalid");
    expect(await getAdminTokenFromCookie()).toBe("cookie_token_1");
  });

  it("mengembalikan token pada login hanya jika X-Client-Platform: android", async () => {
    const fakeAdmin = {
      id: 1,
      username: "admin",
      nama: "Admin Warteg",
      role: "owner",
      email: "",
      no_hp: "",
      jabatan: "",
      foto: "",
      terakhir_login: null,
      dibuat_pada: "2026-12-10T00:00:00Z",
    };

    mockRpc.mockResolvedValue({
      data: { ok: true, token: "tok_secret_123", admin: fakeAdmin },
      error: null,
    });

    const androidReq = new NextRequest("http://localhost/api/admin/auth/login", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-Client-Platform": "android",
      },
      body: JSON.stringify({ username: "admin", password: "pw" }),
    });
    const androidRes = await loginPost(androidReq);
    const androidJson = await androidRes.json();
    expect(androidRes.status).toBe(200);
    expect(androidJson.ok).toBe(true);
    expect(androidJson.token).toBe("tok_secret_123");
    expect(mockCookieSet).toHaveBeenCalledTimes(1);

    mockCookieSet.mockClear();

    const webReq = new NextRequest("http://localhost/api/admin/auth/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ username: "admin", password: "pw" }),
    });
    const webRes = await loginPost(webReq);
    const webJson = await webRes.json();
    expect(webRes.status).toBe(200);
    expect(webJson.ok).toBe(true);
    expect("token" in webJson).toBe(false);
    expect(mockCookieSet).toHaveBeenCalledTimes(1);
  });

  it("mencabut Bearer token pada logout melalui logout_admin_session", async () => {
    mockHeadersMap.set("authorization", "Bearer tok_logout_99");
    mockRpc.mockResolvedValue({ data: { ok: true }, error: null });

    const res = await logoutPost();
    const json = await res.json();

    expect(res.status).toBe(200);
    expect(json.ok).toBe(true);
    expect(mockRpc).toHaveBeenCalledWith("logout_admin_session", {
      p_token: "tok_logout_99",
    });
    expect(mockCookieSet).toHaveBeenCalledTimes(1);
  });
});
