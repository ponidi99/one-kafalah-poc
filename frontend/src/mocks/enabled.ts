// VITE_USE_MOCK: "false" = semua ke backend; "true"/kosong = semua dimock;
// atau daftar layanan yang masih dimock, mis. "sertifikat,klaim".
export type Layanan = 'originasi' | 'sertifikat' | 'klaim';
const SEMUA: Layanan[] = ['originasi', 'sertifikat', 'klaim'];

export function mockedServices(): Layanan[] {
  const v = (import.meta.env.VITE_USE_MOCK ?? 'true').trim().toLowerCase();
  if (v === 'false' || v === '') return [];
  if (v === 'true') return SEMUA;
  return v.split(',').map((s) => s.trim()).filter((s): s is Layanan => (SEMUA as string[]).includes(s));
}
