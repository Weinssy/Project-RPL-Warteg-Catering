-- =====================================================================
-- MIGRASI KEAMANAN & STORAGE UNTUK DEPLOYMENT VERCEL + NEXT.JS
-- Jalankan skrip ini SEKALI di Supabase SQL Editor setelah supabase_setup.sql
-- =====================================================================

-- 1. TUTUP AKSES BACA PUBLIK PADA TABEL PESANAN & DETAIL PESANAN
--    (Next.js Route Handlers menggunakan SUPABASE_SERVICE_ROLE_KEY di server
--     dan memvalidasi token_nota / No. WA / sesi admin HttpOnly cookie.)
DO $$
DECLARE
    pol RECORD;
BEGIN
    FOR pol IN
        SELECT policyname, tablename
        FROM pg_policies
        WHERE schemaname = 'public'
          AND tablename IN ('pesanan', 'detail_pesanan')
    LOOP
        EXECUTE format('DROP POLICY IF EXISTS %I ON public.%I', pol.policyname, pol.tablename);
    END LOOP;
END $$;

ALTER TABLE public.pesanan ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.detail_pesanan ENABLE ROW LEVEL SECURITY;

CREATE POLICY "deny_all_pesanan"
    ON public.pesanan
    FOR ALL
    USING (false)
    WITH CHECK (false);

CREATE POLICY "deny_all_detail_pesanan"
    ON public.detail_pesanan
    FOR ALL
    USING (false)
    WITH CHECK (false);

-- 2. RPC BANTU VERIFIKASI SESI ADMIN (UNTUK SERVER-SIDE COOKIE AUTH)
CREATE OR REPLACE FUNCTION public.admin_cek_sesi(p_token TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_adm public.admin%ROWTYPE;
BEGIN
    v_adm := public._verify_admin_session(p_token, FALSE);
    IF v_adm.id IS NULL THEN
        RETURN jsonb_build_object('ok', false, 'auth_expired', true);
    END IF;

    RETURN jsonb_build_object(
        'ok', true,
        'admin', jsonb_build_object(
            'id', v_adm.id,
            'username', v_adm.username,
            'nama', v_adm.nama,
            'role', v_adm.role,
            'email', COALESCE(v_adm.email, ''),
            'no_hp', COALESCE(v_adm.no_hp, ''),
            'jabatan', COALESCE(v_adm.jabatan, ''),
            'foto', COALESCE(v_adm.foto, ''),
            'terakhir_login', v_adm.terakhir_login,
            'dibuat_pada', v_adm.dibuat_pada
        )
    );
END;
$$;

GRANT EXECUTE ON FUNCTION public.admin_cek_sesi(TEXT) TO anon, authenticated, service_role;

-- 3. RPC AUTO-EXPIRE MASSAL UNTUK VERCEL CRON (/api/cron/expire-orders)
--    Menandai pesanan belum_bayar yang melewati bayar_kedaluwarsa_pada
--    dan membebaskan kuota harian 120 box secara otomatis.
CREATE OR REPLACE FUNCTION public.kedaluwarsa_pesanan_otomatis()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_count INTEGER := 0;
BEGIN
    UPDATE public.pesanan
    SET status_bayar = 'kedaluwarsa',
        status = 'Dibatalkan',
        diubah_pada = NOW()
    WHERE status_bayar IN ('belum_bayar', 'menunggu')
      AND status <> 'Dibatalkan'
      AND bayar_kedaluwarsa_pada IS NOT NULL
      AND bayar_kedaluwarsa_pada < NOW();

    GET DIAGNOSTICS v_count = ROW_COUNT;

    -- Sinkronkan ulang kuota_harian agar selalu akurat
    UPDATE public.kuota_harian k
    SET terpakai = COALESCE((
            SELECT SUM(p.total_box)
            FROM public.pesanan p
            WHERE p.tanggal_ambil = k.tanggal
              AND p.status <> 'Dibatalkan'
              AND p.status_bayar NOT IN ('kedaluwarsa', 'dibatalkan', 'gagal')
        ), 0),
        diperbarui_pada = NOW()
    WHERE k.tanggal IS NOT NULL;

    RETURN jsonb_build_object('ok', true, 'expired_count', v_count);
END;
$$;

REVOKE ALL ON FUNCTION public.kedaluwarsa_pesanan_otomatis() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.kedaluwarsa_pesanan_otomatis() TO service_role;

-- 4. BUAT BUCKET SUPABASE STORAGE UNTUK UPLOAD MEDIA
--    - bukti-bayar  : PRIVAT (hanya diakses lewat Signed URL oleh server Next.js)
--    - menu-images  : PUBLIK (foto katalog menu)
--    - qris         : PUBLIK (gambar QRIS statis merchant)
--    - admin-avatars: PUBLIK (foto profil staf admin)
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES
    ('bukti-bayar', 'bukti-bayar', FALSE, 5242880, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('menu-images', 'menu-images', TRUE, 5242880, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('qris', 'qris', TRUE, 5242880, ARRAY['image/jpeg', 'image/png', 'image/webp', 'image/svg+xml']),
    ('admin-avatars', 'admin-avatars', TRUE, 3145728, ARRAY['image/jpeg', 'image/png', 'image/webp'])
ON CONFLICT (id) DO UPDATE SET
    public = EXCLUDED.public,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

NOTIFY pgrst, 'reload schema';
