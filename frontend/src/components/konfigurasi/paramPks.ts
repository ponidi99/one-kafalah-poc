// Metadata parameter PKS (docs/01 §5.1): label bisnis, jenis nilai, grup tampilan.
import type { PksParams } from '../../api/types';
import { formatAngka, formatPersen, formatRupiah, formatTanggal } from '../../utils/format';

export type JenisParam = 'uang' | 'persen' | 'angka' | 'enum' | 'multi' | 'teks';

export interface MetaParam {
  key: keyof PksParams;
  label: string;
  jenis: JenisParam;
  grup: 'Penjaminan' | 'IJK & Biaya' | 'Klaim' | 'Penomoran';
  satuan?: string;
  opsi?: string[];
  bantuan?: string;
}

export const PARAM_PKS: MetaParam[] = [
  { key: 'jenisPengajuan', label: 'Jenis pengajuan diizinkan', jenis: 'multi', grup: 'Penjaminan', opsi: ['CAC', 'CBC'] },
  { key: 'batasPlafonCac', label: 'Batas plafond CAC', jenis: 'uang', grup: 'Penjaminan', bantuan: 'Plafond ≤ nilai ini → CAC (bila CAC diizinkan)' },
  { key: 'coverage', label: 'Coverage', jenis: 'persen', grup: 'Penjaminan', bantuan: 'Nilai penjaminan = plafond × coverage' },
  { key: 'minPlafond', label: 'Plafond minimum', jenis: 'uang', grup: 'Penjaminan' },
  { key: 'maxPlafond', label: 'Plafond maksimum', jenis: 'uang', grup: 'Penjaminan' },
  { key: 'maxTenorBulan', label: 'Tenor maksimum', jenis: 'angka', grup: 'Penjaminan', satuan: 'bulan' },
  { key: 'uclKuota', label: 'Kuota UCL', jenis: 'uang', grup: 'Penjaminan', bantuan: 'Total nilai penjaminan aktif PKS' },
  { key: 'metodeIjk', label: 'Metode IJK', jenis: 'enum', grup: 'IJK & Biaya', opsi: ['PLAFOND', 'OUTSTANDING'] },
  { key: 'skemaAngsuran', label: 'Skema angsuran', jenis: 'enum', grup: 'IJK & Biaya', opsi: ['FLAT', 'EFEKTIF', 'ANUITAS'], bantuan: 'Dipakai untuk metode OUTSTANDING' },
  { key: 'tarifIjkPerTahun', label: 'Tarif IJK per tahun', jenis: 'persen', grup: 'IJK & Biaya' },
  { key: 'biayaMeterai', label: 'Biaya meterai', jenis: 'uang', grup: 'IJK & Biaya' },
  { key: 'biayaAdministrasi', label: 'Biaya administrasi', jenis: 'uang', grup: 'IJK & Biaya' },
  { key: 'minKolektibilitasKlaim', label: 'Kolektibilitas minimal klaim', jenis: 'angka', grup: 'Klaim' },
  { key: 'minHariTunggakanKlaim', label: 'Hari tunggakan minimal klaim', jenis: 'angka', grup: 'Klaim', satuan: 'hari' },
  { key: 'daluwarsaKlaimHari', label: 'Daluwarsa klaim sejak wanprestasi', jenis: 'angka', grup: 'Klaim', satuan: 'hari' },
  { key: 'formatNomorSertifikat', label: 'Format nomor sertifikat', jenis: 'teks', grup: 'Penomoran' },
  { key: 'formatNomorSkKlaim', label: 'Format nomor SK klaim', jenis: 'teks', grup: 'Penomoran' },
];

export const GRUP_PARAM = ['Penjaminan', 'IJK & Biaya', 'Klaim', 'Penomoran'] as const;

export function formatParam(m: MetaParam | undefined, v: unknown): string {
  if (v === undefined || v === null || v === '') return '-';
  if (!m) return typeof v === 'object' ? JSON.stringify(v) : String(v);
  switch (m.jenis) {
    case 'uang':
      return formatRupiah(Number(v));
    case 'persen':
      return formatPersen(Number(v));
    case 'angka':
      return `${formatAngka(Number(v))}${m.satuan ? ` ${m.satuan}` : ''}`;
    case 'multi':
      return Array.isArray(v) ? v.join(', ') : String(v);
    default:
      return String(v);
  }
}

export const metaParam = (key: string) => PARAM_PKS.find((m) => m.key === key);

/** Bandingkan dua nilai (array dibandingkan isinya). */
export const samaNilai = (a: unknown, b: unknown) => JSON.stringify(a ?? null) === JSON.stringify(b ?? null);

export { formatTanggal };
