-- =====================================================================
-- MIGRASI PERBAIKAN GRANT SERVICE_ROLE UNTUK TABEL FAST POS
-- Mengatasi error PostgreSQL 42501: "permission denied for table transaksi_pos"
-- pada project dengan default ACL service_role terbatas di schema public.
-- Idempoten — aman dijalankan ulang di Supabase SQL Editor.
-- =====================================================================

REVOKE ALL ON TABLE public.transaksi_pos, public.detail_transaksi_pos FROM PUBLIC, anon, authenticated;
GRANT ALL ON TABLE public.transaksi_pos, public.detail_transaksi_pos TO service_role;
GRANT ALL ON SEQUENCE public.transaksi_pos_id_seq, public.detail_transaksi_pos_id_seq TO service_role;

NOTIFY pgrst, 'reload schema';
