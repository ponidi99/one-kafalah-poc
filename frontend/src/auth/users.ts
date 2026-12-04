// Pengguna dummy POC (docs/01 §3) – role switcher, tanpa SSO.
import { ROLE_APPROVER_PENJAMINAN } from '../api/penjaminan';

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

export type Kelompok = 'Mitra' | 'Penjaminan' | 'Klaim' | 'Konfigurasi';
export const KELOMPOK: Kelompok[] = ['Mitra', 'Penjaminan', 'Klaim', 'Konfigurasi'];

export interface DummyUser {
  user: string;
  role: Role;
  kelompok: Kelompok;
  /** Jabatan yang mudah dibaca, mis. "Kepala Cabang Jakarta". */
  jabatan: string;
  /** Label singkat di urutan login. */
  singkat: string;
  inisial: string;
  keterangan: string;
  /** Urutan login dalam alur demo (Penjaminan / Klaim). */
  langkah?: number;
  /** Layanan yang menyimpan inbox tugas peran ini (badge "n tugas"). */
  sumberTugas?: 'originasi' | 'klaim';
}

export const DUMMY_USERS: DummyUser[] = [
  { user: 'mitra.bsn', role: 'MITRA', kelompok: 'Mitra', jabatan: 'Mitra – Bank Syariah Nusantara', singkat: 'Mitra', inisial: 'BS',
    keterangan: 'Ajukan dan pantau permohonan penjaminan' },
  { user: 'maker.jkt', role: 'MAKER_CABANG', kelompok: 'Penjaminan', jabatan: 'Maker Cabang Jakarta', singkat: 'Maker', inisial: 'MJ',
    keterangan: 'Input permohonan internal dan klaim', langkah: 1 },
  { user: 'checker.jkt', role: 'CHECKER_CABANG', kelompok: 'Penjaminan', jabatan: 'Checker Cabang Jakarta', singkat: 'Checker', inisial: 'CJ',
    keterangan: 'Persetujuan CBC level 1', langkah: 2, sumberTugas: 'originasi' },
  { user: 'kacab.jkt', role: 'KEPALA_CABANG', kelompok: 'Penjaminan', jabatan: 'Kepala Cabang Jakarta', singkat: 'Kepala Cabang', inisial: 'KC',
    keterangan: 'Persetujuan CBC level 2', langkah: 3, sumberTugas: 'originasi' },
  { user: 'kawil.jabar', role: 'KEPALA_WILAYAH', kelompok: 'Penjaminan', jabatan: 'Kepala Wilayah Jawa Barat', singkat: 'Kepala Wilayah', inisial: 'KW',
    keterangan: 'Persetujuan level 3, di atas ambang', langkah: 4, sumberTugas: 'originasi' },
  { user: 'direksi', role: 'DIREKSI', kelompok: 'Penjaminan', jabatan: 'Direksi', singkat: 'Direksi', inisial: 'DR',
    keterangan: 'Persetujuan level 4, di atas ambang', langkah: 5, sumberTugas: 'originasi' },
  { user: 'pemrakarsa.klaim', role: 'PEMRAKARSA_KLAIM', kelompok: 'Klaim', jabatan: 'Pemrakarsa Klaim', singkat: 'Pemrakarsa', inisial: 'PK',
    keterangan: 'Klaim level 1', langkah: 1, sumberTugas: 'klaim' },
  { user: 'pemutus.cabang', role: 'PEMUTUS_CABANG', kelompok: 'Klaim', jabatan: 'Pemutus Klaim Cabang', singkat: 'Pemutus Cabang', inisial: 'PC',
    keterangan: 'Klaim level 2', langkah: 2, sumberTugas: 'klaim' },
  { user: 'pemutus.wilayah', role: 'PEMUTUS_WILAYAH', kelompok: 'Klaim', jabatan: 'Pemutus Klaim Wilayah', singkat: 'Pemutus Wilayah', inisial: 'PW',
    keterangan: 'Klaim level 3, di atas ambang', langkah: 3, sumberTugas: 'klaim' },
  { user: 'admin.konfig', role: 'ADMIN_KONFIGURASI', kelompok: 'Konfigurasi', jabatan: 'Admin Konfigurasi', singkat: 'Admin', inisial: 'AK',
    keterangan: 'Membuat draft PKS, matriks, dan koneksi (maker)' },
  { user: 'approver.konfig', role: 'APPROVER_KONFIGURASI', kelompok: 'Konfigurasi', jabatan: 'Approver Konfigurasi', singkat: 'Approver', inisial: 'AP',
    keterangan: 'Menyetujui perubahan konfigurasi (checker)' },
];

export const cariUser = (user?: string | null) => DUMMY_USERS.find((u) => u.user === user);

/** Halaman pertama setelah masuk. */
export function halamanAwal(role: Role): string {
  if (role === 'MITRA') return '/penjaminan/baru';
  if (ROLE_APPROVER_PENJAMINAN.includes(role)) return '/persetujuan';
  if (['PEMRAKARSA_KLAIM', 'PEMUTUS_CABANG', 'PEMUTUS_WILAYAH'].includes(role)) return '/klaim/inbox';
  if (role === 'APPROVER_KONFIGURASI') return '/konfigurasi/persetujuan';
  return '/';
}

// Pengguna terakhir dipakai (tetap tersimpan setelah keluar) – tag "Terakhir dipakai" di halaman masuk.
const KEY_TERAKHIR = 'okp.lastUser';
export const bacaTerakhir = () => {
  try {
    return localStorage.getItem(KEY_TERAKHIR);
  } catch {
    return null;
  }
};
export const simpanTerakhir = (user: string) => {
  try {
    localStorage.setItem(KEY_TERAKHIR, user);
  } catch {
    /* abaikan */
  }
};
