import { cookies, headers } from "next/headers";
import { ADMIN_COOKIE_MAX_AGE, ADMIN_COOKIE_NAME } from "./config";
import { resolveMediaUrl } from "./media";
import { createSupabaseServerClient, hasServiceRoleKey } from "./supabase/server";
import type { AdminUser } from "./supabase/types";

/**
 * Mengekstrak token dari header Authorization dengan skema Bearer (case-insensitive).
 */
export function extractBearerToken(
  authorizationHeader: string | null | undefined
): string | null {
  if (!authorizationHeader) return null;
  const match = authorizationHeader.trim().match(/^Bearer\s+(.+)$/i);
  if (!match) return null;
  const token = match[1].trim();
  return token || null;
}

/**
 * Mendeteksi permintaan dari klien Android melalui header X-Client-Platform: android.
 */
export function isAndroidClient(request: Request): boolean {
  return request.headers.get("x-client-platform")?.trim().toLowerCase() === "android";
}

/**
 * Mengambil token sesi admin dengan prioritas header Authorization Bearer,
 * lalu fallback ke HttpOnly cookie `warteg_admin_session`.
 */
export async function getAdminTokenFromCookie(): Promise<string | null> {
  const headerStore = await headers();
  const bearerToken = extractBearerToken(headerStore.get("authorization"));
  if (bearerToken) return bearerToken;

  const cookieStore = await cookies();
  const token = cookieStore.get(ADMIN_COOKIE_NAME)?.value?.trim();
  return token || null;
}

export async function setAdminSessionCookie(token: string): Promise<void> {
  const cookieStore = await cookies();
  cookieStore.set(ADMIN_COOKIE_NAME, token, {
    httpOnly: true,
    secure: process.env.NODE_ENV === "production",
    sameSite: "lax",
    path: "/",
    maxAge: ADMIN_COOKIE_MAX_AGE,
  });
}

export async function clearAdminSessionCookie(): Promise<void> {
  const cookieStore = await cookies();
  cookieStore.set(ADMIN_COOKIE_NAME, "", {
    httpOnly: true,
    secure: process.env.NODE_ENV === "production",
    sameSite: "lax",
    path: "/",
    maxAge: 0,
  });
}

export interface VerifiedAdminSession {
  token: string;
  admin: AdminUser;
}

/**
 * Memverifikasi sesi admin/owner dari HttpOnly cookie terhadap Supabase.
 * Mendukung baik RPC `admin_cek_sesi` (pasca migrasi) maupun query langsung
 * tabel `admin_sessions` (saat SUPABASE_SERVICE_ROLE_KEY aktif).
 */
export async function getVerifiedAdminSession(options?: {
  requireOwner?: boolean;
}): Promise<VerifiedAdminSession | null> {
  const token = await getAdminTokenFromCookie();
  if (!token) return null;

  const supabase = createSupabaseServerClient();

  // Jalur 1: RPC admin_cek_sesi (dari 20261209_vercel_hardening.sql)
  const { data: rpcData, error: rpcError } = await supabase.rpc("admin_cek_sesi", {
    p_token: token,
  });

  if (!rpcError && rpcData && typeof rpcData === "object") {
    const res = rpcData as { ok?: boolean; admin?: AdminUser };
    if (!res.ok || !res.admin) {
      return null;
    }
    if (options?.requireOwner && res.admin.role !== "owner") {
      return null;
    }
    return {
      token,
      admin: {
        ...res.admin,
        foto_url: resolveMediaUrl(res.admin.foto, "admin") || "/uploads/1.jpeg",
      },
    };
  }

  // Jalur 2: Query langsung via service_role jika migrasi RPC belum dijalankan
  if (hasServiceRoleKey()) {
    const { data: sess } = await supabase
      .from("admin_sessions")
      .select("token, admin_id, kadaluwarsa_pada")
      .eq("token", token)
      .gt("kadaluwarsa_pada", new Date().toISOString())
      .maybeSingle();

    if (!sess) return null;

    const { data: adm } = await supabase
      .from("admin")
      .select("id, username, nama, role, email, no_hp, jabatan, foto, terakhir_login, dibuat_pada")
      .eq("id", sess.admin_id)
      .maybeSingle();

    if (!adm) return null;
    if (options?.requireOwner && adm.role !== "owner") {
      return null;
    }

    const adminUser: AdminUser = {
      id: adm.id,
      username: adm.username,
      nama: adm.nama,
      role: adm.role === "owner" ? "owner" : "admin",
      email: adm.email || "",
      no_hp: adm.no_hp || "",
      jabatan: adm.jabatan || "",
      foto: adm.foto || "",
      foto_url: resolveMediaUrl(adm.foto, "admin") || "/uploads/1.jpeg",
      terakhir_login: adm.terakhir_login,
      dibuat_pada: adm.dibuat_pada,
    };

    return { token, admin: adminUser };
  }

  return null;
}
