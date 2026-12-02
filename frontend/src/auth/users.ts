// Pengguna dummy POC (docs/01 §3) – role switcher, tanpa SSO.
export type Role =
  | 'MITRA'
  | 'MAKER_CABANG'
  | 'CHECKER_CABANG'
  | 'KEPALA_CABANG'
  | 'KEPALA_WILAYAH'
  | 'DIREKSI'
  | 'PEMRAKARSA_KLAIM'
  | 'PEMUTUS_CABANG'
  | 'PEMUTUS_WILAYAH'
  | 'ADMIN_KONFIGURASI'
  | 'APPROVER_KONFIGURASI';

export interface DummyUser {
  user: string;
  role: Role;
  kelompok: 'Mitra' | 'Penjaminan' | 'Klaim' | 'Konfigurasi';
  keterangan: string;
}

export const DUMMY_USERS: DummyUser[] = [
  { user: 'mitra.bsn', role: 'MITRA', kelompok: 'Mitra', keterangan: 'Portal Mitra – Bank Syariah Nusantara (dummy)' },
  { user: 'maker.jkt', role: 'MAKER_CABANG', kelompok: 'Penjaminan', keterangan: 'Input permohonan internal & klaim' },
  { user: 'checker.jkt', role: 'CHECKER_CABANG', kelompok: 'Penjaminan', keterangan: 'Persetujuan CBC level 1' },
  { user: 'kacab.jkt', role: 'KEPALA_CABANG', kelompok: 'Penjaminan', keterangan: 'Persetujuan CBC level 2' },
  { user: 'kawil.jabar', role: 'KEPALA_WILAYAH', kelompok: 'Penjaminan', keterangan: 'Persetujuan level 3 (di atas ambang)' },
  { user: 'direksi', role: 'DIREKSI', kelompok: 'Penjaminan', keterangan: 'Persetujuan level 4 (di atas ambang)' },
  { user: 'pemrakarsa.klaim', role: 'PEMRAKARSA_KLAIM', kelompok: 'Klaim', keterangan: 'Klaim level 1' },
  { user: 'pemutus.cabang', role: 'PEMUTUS_CABANG', kelompok: 'Klaim', keterangan: 'Klaim level 2' },
  { user: 'pemutus.wilayah', role: 'PEMUTUS_WILAYAH', kelompok: 'Klaim', keterangan: 'Klaim level 3 (di atas ambang)' },
  { user: 'admin.konfig', role: 'ADMIN_KONFIGURASI', kelompok: 'Konfigurasi', keterangan: 'Maker konfigurasi (PKS, matriks, koneksi)' },
  { user: 'approver.konfig', role: 'APPROVER_KONFIGURASI', kelompok: 'Konfigurasi', keterangan: 'Checker / approver konfigurasi' },
];
