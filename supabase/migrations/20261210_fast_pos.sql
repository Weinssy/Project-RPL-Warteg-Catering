-- =====================================================================
-- MIGRASI SKEMA & RPC MODUL KASIR HARIAN (FAST POS) TERISOLASI
-- Jalankan skrip ini di Supabase SQL Editor setelah supabase_setup.sql
-- =====================================================================

-- 1. TABEL TRANSAKSI KASIR HARIAN (FAST POS)
CREATE TABLE IF NOT EXISTS public.transaksi_pos (
    id BIGSERIAL PRIMARY KEY,
    kode_struk TEXT NOT NULL UNIQUE,
    admin_id BIGINT REFERENCES public.admin(id) ON DELETE SET NULL,
    tipe_pesanan TEXT NOT NULL CHECK (tipe_pesanan IN ('dine_in', 'bungkus')),
    metode_bayar TEXT NOT NULL CHECK (metode_bayar IN ('tunai', 'qris')),
    total_item INTEGER NOT NULL CHECK (total_item > 0),
    total_harga INTEGER NOT NULL CHECK (total_harga > 0),
    uang_diterima INTEGER NOT NULL CHECK (uang_diterima >= 0),
    kembalian INTEGER NOT NULL CHECK (kembalian >= 0),
    catatan TEXT,
    dibuat_pada TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
ALTER TABLE public.transaksi_pos ALTER COLUMN admin_id DROP NOT NULL;
ALTER TABLE public.transaksi_pos DROP CONSTRAINT IF EXISTS transaksi_pos_admin_id_fkey;
ALTER TABLE public.transaksi_pos
    ADD CONSTRAINT transaksi_pos_admin_id_fkey
    FOREIGN KEY (admin_id) REFERENCES public.admin(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_transaksi_pos_dibuat_pada
    ON public.transaksi_pos (dibuat_pada DESC);
CREATE INDEX IF NOT EXISTS idx_transaksi_pos_admin_id
    ON public.transaksi_pos (admin_id);

-- 2. TABEL DETAIL ITEM TRANSAKSI FAST POS
CREATE TABLE IF NOT EXISTS public.detail_transaksi_pos (
    id BIGSERIAL PRIMARY KEY,
    transaksi_id BIGINT NOT NULL REFERENCES public.transaksi_pos(id) ON DELETE CASCADE,
    menu_id BIGINT NOT NULL REFERENCES public.menu(id),
    nama_menu TEXT NOT NULL,
    unit TEXT NOT NULL DEFAULT 'porsi',
    harga_satuan INTEGER NOT NULL CHECK (harga_satuan > 0),
    jumlah INTEGER NOT NULL CHECK (jumlah > 0),
    subtotal INTEGER NOT NULL CHECK (subtotal > 0)
);

CREATE INDEX IF NOT EXISTS idx_detail_transaksi_pos_transaksi_id
    ON public.detail_transaksi_pos (transaksi_id);

-- 3. AKTIFKAN RLS KETAT (DENY ALL UNTUK ANON/AUTHENTICATED; AKSES VIA SERVICE ROLE & RPC)
DO $$
DECLARE
    pol RECORD;
BEGIN
    FOR pol IN
        SELECT policyname, tablename
        FROM pg_policies
        WHERE schemaname = 'public'
          AND tablename IN ('transaksi_pos', 'detail_transaksi_pos')
    LOOP
        EXECUTE format('DROP POLICY IF EXISTS %I ON public.%I', pol.policyname, pol.tablename);
    END LOOP;
END $$;

ALTER TABLE public.transaksi_pos ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.detail_transaksi_pos ENABLE ROW LEVEL SECURITY;

CREATE POLICY "deny_all_transaksi_pos"
    ON public.transaksi_pos
    FOR ALL
    USING (false)
    WITH CHECK (false);

CREATE POLICY "deny_all_detail_transaksi_pos"
    ON public.detail_transaksi_pos
    FOR ALL
    USING (false)
    WITH CHECK (false);

-- 4. RPC ATOMIK TRANSAKSI FAST POS (TERISOLASI PENUH DARI PESANAN & KUOTA KATERING)
CREATE OR REPLACE FUNCTION public.buat_transaksi_pos(
    p_token TEXT,
    p_tipe_pesanan TEXT,
    p_metode_bayar TEXT,
    p_uang_diterima INTEGER,
    p_catatan TEXT,
    p_items JSONB
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_adm public.admin%ROWTYPE;
    v_tipe TEXT := lower(trim(COALESCE(p_tipe_pesanan, '')));
    v_metode TEXT := lower(trim(COALESCE(p_metode_bayar, '')));
    v_catatan TEXT := NULLIF(trim(COALESCE(p_catatan, '')), '');
    v_today DATE := (NOW() AT TIME ZONE 'Asia/Jakarta')::date;
    v_item RECORD;
    v_menu public.menu%ROWTYPE;
    v_mh_tersedia BOOLEAN;
    v_total_item_big BIGINT := 0;
    v_total_harga_big BIGINT := 0;
    v_line_subtotal_big BIGINT := 0;
    v_total_item INTEGER := 0;
    v_total_harga INTEGER := 0;
    v_uang_diterima INTEGER := 0;
    v_kembalian INTEGER := 0;
    v_date_prefix TEXT;
    v_seq INTEGER := 1;
    v_kode_struk TEXT;
    v_tx public.transaksi_pos%ROWTYPE;
    v_unit TEXT;
    v_items_json JSONB;
BEGIN
    -- 1. Validasi sesi admin/owner
    v_adm := public._verify_admin_session(p_token, FALSE);
    IF v_adm.id IS NULL THEN
        RETURN jsonb_build_object('ok', false, 'auth_expired', true, 'pesan', 'Sesi login telah berakhir.');
    END IF;

    -- 2. Validasi tipe pesanan dan metode pembayaran
    IF v_tipe NOT IN ('dine_in', 'bungkus') THEN
        RETURN jsonb_build_object('ok', false, 'pesan', 'Tipe pesanan POS tidak valid.');
    END IF;

    IF v_metode NOT IN ('tunai', 'qris') THEN
        RETURN jsonb_build_object('ok', false, 'pesan', 'Metode pembayaran POS tidak valid.');
    END IF;

    IF p_items IS NULL OR jsonb_typeof(p_items) <> 'array' OR jsonb_array_length(p_items) = 0 THEN
        RETURN jsonb_build_object('ok', false, 'pesan', 'Pilih minimal satu item menu POS.');
    END IF;

    IF EXISTS (
        SELECT 1
        FROM jsonb_array_elements(p_items) AS elem
        WHERE jsonb_typeof(elem) <> 'object'
           OR NULLIF(trim(COALESCE(elem->>'menu_id', '')), '') IS NULL
           OR NULLIF(trim(COALESCE(elem->>'jumlah', '')), '') IS NULL
           OR NOT ((elem->>'menu_id') ~ '^\d{1,18}$')
           OR NOT ((elem->>'jumlah') ~ '^\d{1,10}$')
           OR CASE
                  WHEN (elem->>'menu_id') ~ '^\d{1,18}$'
                  THEN (elem->>'menu_id')::BIGINT NOT BETWEEN 1 AND 2147483647
                  ELSE TRUE
              END
           OR CASE
                  WHEN (elem->>'jumlah') ~ '^\d{1,10}$'
                  THEN (elem->>'jumlah')::BIGINT NOT BETWEEN 1 AND 2147483647
                  ELSE TRUE
              END
    ) THEN
        RETURN jsonb_build_object('ok', false, 'pesan', 'Format item menu POS tidak valid.');
    END IF;

    -- 3. Validasi menu aktif, ketersediaan hari ini (Asia/Jakarta), dan hitung total dari master menu.harga
    --    Catatan: Fast POS sengaja mengabaikan sisa_stok_hari_ini, pesanan, dan kuota_harian katering.
    FOR v_item IN
        SELECT (elem->>'menu_id')::BIGINT AS menu_id,
               SUM((elem->>'jumlah')::BIGINT)::BIGINT AS jumlah
        FROM jsonb_array_elements(p_items) AS elem
        GROUP BY (elem->>'menu_id')::BIGINT
        HAVING SUM((elem->>'jumlah')::BIGINT) > 0
    LOOP
        IF v_item.jumlah > 2147483647 THEN
            RETURN jsonb_build_object('ok', false, 'pesan', 'Jumlah item melebihi batas maksimum transaksi.');
        END IF;

        SELECT * INTO v_menu
        FROM public.menu
        WHERE id = v_item.menu_id AND aktif = TRUE
        FOR SHARE;

        IF NOT FOUND THEN
            RETURN jsonb_build_object('ok', false, 'pesan', 'Salah satu menu tidak ditemukan atau sedang nonaktif.');
        END IF;

        IF v_menu.harga <= 0 THEN
            RETURN jsonb_build_object('ok', false, 'pesan', 'Harga menu "' || v_menu.nama || '" tidak valid.');
        END IF;

        SELECT mh.tersedia INTO v_mh_tersedia
        FROM public.menu_harian mh
        WHERE mh.tanggal = v_today AND mh.menu_id = v_menu.id;

        IF FOUND AND v_mh_tersedia = FALSE THEN
            RETURN jsonb_build_object('ok', false, 'pesan', 'Menu "' || v_menu.nama || '" sedang habis untuk hari ini.');
        END IF;

        v_line_subtotal_big := v_item.jumlah * v_menu.harga::BIGINT;
        IF v_line_subtotal_big > 2147483647
           OR (v_total_item_big + v_item.jumlah) > 2147483647
           OR (v_total_harga_big + v_line_subtotal_big) > 2147483647 THEN
            RETURN jsonb_build_object('ok', false, 'pesan', 'Total transaksi POS melebihi batas maksimum.');
        END IF;

        v_total_item_big := v_total_item_big + v_item.jumlah;
        v_total_harga_big := v_total_harga_big + v_line_subtotal_big;
    END LOOP;

    IF v_total_item_big <= 0 OR v_total_harga_big <= 0 THEN
        RETURN jsonb_build_object('ok', false, 'pesan', 'Pilih minimal satu item menu POS yang valid.');
    END IF;

    v_total_item := v_total_item_big::INTEGER;
    v_total_harga := v_total_harga_big::INTEGER;

    -- 4. Validasi pembayaran Tunai vs QRIS
    IF v_metode = 'tunai' THEN
        IF p_uang_diterima IS NULL OR p_uang_diterima < 0 OR p_uang_diterima < v_total_harga THEN
            RETURN jsonb_build_object(
                'ok', false,
                'pesan', 'Uang diterima kurang dari total tagihan (Rp ' || v_total_harga || ').'
            );
        END IF;
        v_uang_diterima := p_uang_diterima;
        v_kembalian := p_uang_diterima - v_total_harga;
    ELSE
        v_uang_diterima := v_total_harga;
        v_kembalian := 0;
    END IF;

    -- 5. Buat kode struk unik format POS-YYYYMMDD-XXX (tanggal Asia/Jakarta; otomatis 4+ digit bila >= 1000)
    v_date_prefix := 'POS-' || to_char(v_today, 'YYYYMMDD') || '-';
    PERFORM pg_advisory_xact_lock(hashtext('buat_transaksi_pos_' || to_char(v_today, 'YYYYMMDD')));

    SELECT COUNT(*) + 1 INTO v_seq
    FROM public.transaksi_pos
    WHERE kode_struk LIKE v_date_prefix || '%';

    LOOP
        v_kode_struk := v_date_prefix || lpad(v_seq::TEXT, GREATEST(3, length(v_seq::TEXT)), '0');
        EXIT WHEN NOT EXISTS (SELECT 1 FROM public.transaksi_pos WHERE kode_struk = v_kode_struk);
        v_seq := v_seq + 1;
    END LOOP;

    -- 6. Simpan header transaksi_pos
    INSERT INTO public.transaksi_pos (
        kode_struk, admin_id, tipe_pesanan, metode_bayar,
        total_item, total_harga, uang_diterima, kembalian, catatan
    ) VALUES (
        v_kode_struk, v_adm.id, v_tipe, v_metode,
        v_total_item, v_total_harga, v_uang_diterima, v_kembalian, v_catatan
    )
    RETURNING * INTO v_tx;

    -- 7. Simpan detail_transaksi_pos teragregasi per menu_id
    FOR v_item IN
        SELECT (elem->>'menu_id')::BIGINT AS menu_id,
               SUM((elem->>'jumlah')::BIGINT)::INTEGER AS jumlah
        FROM jsonb_array_elements(p_items) AS elem
        GROUP BY (elem->>'menu_id')::BIGINT
        HAVING SUM((elem->>'jumlah')::BIGINT) > 0
    LOOP
        SELECT * INTO v_menu FROM public.menu WHERE id = v_item.menu_id;
        v_unit := CASE
            WHEN v_menu.kategori IN ('paket a', 'paket b', 'paket c', 'nasi') OR v_menu.kategori LIKE 'paket%' THEN 'box'
            ELSE 'porsi'
        END;

        INSERT INTO public.detail_transaksi_pos (
            transaksi_id, menu_id, nama_menu, unit, harga_satuan, jumlah, subtotal
        ) VALUES (
            v_tx.id,
            v_menu.id,
            v_menu.nama,
            v_unit,
            v_menu.harga,
            v_item.jumlah,
            v_item.jumlah * v_menu.harga
        );
    END LOOP;

    -- 8. Catat log aktivitas admin
    INSERT INTO public.aktivitas_admin (admin_id, aksi, keterangan)
    VALUES (
        v_adm.id,
        'transaksi_pos',
        'Mencatat transaksi kasir POS ' || v_kode_struk || ' (' || v_metode || ', Rp ' || v_total_harga || ')'
    );

    -- 9. Kembalikan struk transaksi lengkap dengan array items
    SELECT COALESCE(
        jsonb_agg(
            jsonb_build_object(
                'id', d.id,
                'transaksi_id', d.transaksi_id,
                'menu_id', d.menu_id,
                'nama_menu', d.nama_menu,
                'unit', d.unit,
                'harga_satuan', d.harga_satuan,
                'jumlah', d.jumlah,
                'subtotal', d.subtotal
            )
            ORDER BY d.id ASC
        ),
        '[]'::jsonb
    )
    INTO v_items_json
    FROM public.detail_transaksi_pos d
    WHERE d.transaksi_id = v_tx.id;

    RETURN jsonb_build_object(
        'ok', true,
        'transaction', jsonb_build_object(
            'id', v_tx.id,
            'kode_struk', v_tx.kode_struk,
            'admin_id', v_tx.admin_id,
            'tipe_pesanan', v_tx.tipe_pesanan,
            'metode_bayar', v_tx.metode_bayar,
            'total_item', v_tx.total_item,
            'total_harga', v_tx.total_harga,
            'uang_diterima', v_tx.uang_diterima,
            'kembalian', v_tx.kembalian,
            'catatan', v_tx.catatan,
            'dibuat_pada', v_tx.dibuat_pada,
            'items', v_items_json
        )
    );
END;
$$;

REVOKE ALL ON TABLE public.transaksi_pos, public.detail_transaksi_pos FROM PUBLIC, anon, authenticated;
GRANT ALL ON TABLE public.transaksi_pos, public.detail_transaksi_pos TO service_role;
GRANT ALL ON SEQUENCE public.transaksi_pos_id_seq, public.detail_transaksi_pos_id_seq TO service_role;

GRANT EXECUTE ON FUNCTION public.buat_transaksi_pos(TEXT, TEXT, TEXT, INTEGER, TEXT, JSONB) TO anon, authenticated, service_role;

NOTIFY pgrst, 'reload schema';
