// VITE_USE_MOCK menentukan API mana yang dimock MSW:
//   "false" / kosong        -> semua ke backend
//   "true"                  -> semua dimock
//   daftar dipisah koma     -> layanan utuh ("klaim") atau grup endpoint ("originasi:tugas"), mis.
//                              "originasi:tugas,originasi:koneksi,sertifikat:tagihan,klaim"
// Grup dipakai agar endpoint yang sudah ter-deploy langsung memakai backend asli walau layanannya belum lengkap.
export type Layanan = 'originasi' | 'sertifikat' | 'klaim';

export const GRUP_MOCK: Record<Layanan, readonly string[]> = {
  // konfigurasi = pks, matriks, konfigurasi/draft | permohonan = preview, permohonan, h2h | monitor = ods, audit, integration-log
  originasi: ['konfigurasi', 'koneksi', 'permohonan', 'tugas', 'monitor'],
  // ijk = /ijk/hitung | tagihan = tagihan-ijk + sertifikat
  sertifikat: ['ijk', 'tagihan', 'outbox'],
  klaim: ['klaim'],
};

const SEMUA = Object.entries(GRUP_MOCK).flatMap(([l, gs]) => gs.map((g) => `${l}:${g}`));

/** Daftar grup yang dimock, bentuk "layanan:grup". */
export function mockedGroups(): string[] {
  const v = (import.meta.env.VITE_USE_MOCK ?? 'true').trim().toLowerCase();
  if (v === 'false' || v === '') return [];
  if (v === 'true') return SEMUA;
  const out = new Set<string>();
  for (const token of v.split(',').map((s) => s.trim()).filter(Boolean)) {
    const cocok = token.includes(':') ? SEMUA.filter((g) => g === token) : SEMUA.filter((g) => g.startsWith(`${token}:`));
    if (!cocok.length) console.warn(`[MSW] VITE_USE_MOCK: "${token}" tidak dikenal (pilihan: ${SEMUA.join(', ')})`);
    cocok.forEach((g) => out.add(g));
  }
  return [...out];
}

/** Ringkasan untuk label di header: layanan utuh ditulis tanpa grup. */
export function ringkasMock(groups: string[]): string[] {
  return (Object.keys(GRUP_MOCK) as Layanan[]).flatMap((l) => {
    const g = groups.filter((x) => x.startsWith(`${l}:`));
    return g.length === GRUP_MOCK[l].length ? [l] : g;
  });
}
