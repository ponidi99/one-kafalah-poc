import { Tag } from 'antd';
import dayjs from 'dayjs';
import 'dayjs/locale/id';

dayjs.locale('id');

const angka = new Intl.NumberFormat('id-ID', { maximumFractionDigits: 0 });

/** 1234567 -> "Rp 1.234.567" (dibulatkan ke rupiah, tanpa desimal). */
export function formatRupiah(n: number | null | undefined): string {
  if (n === null || n === undefined || Number.isNaN(n)) return '-';
  return `Rp ${angka.format(Math.round(n))}`;
}

export function formatAngka(n: number | null | undefined): string {
  return n === null || n === undefined ? '-' : angka.format(n);
}

/** 0.015 -> "1,5%" */
export function formatPersen(n: number | null | undefined): string {
  if (n === null || n === undefined) return '-';
  return `${new Intl.NumberFormat('id-ID', { maximumFractionDigits: 4 }).format(n * 100)}%`;
}

/** "2026-12-08" -> "08 Des 2026" */
export function formatTanggal(v: string | null | undefined): string {
  return v ? dayjs(v).format('DD MMM YYYY') : '-';
}

export function formatWaktu(v: string | null | undefined): string {
  return v ? dayjs(v).format('DD MMM YYYY HH:mm:ss') : '-';
}

const WARNA_STATUS: Record<string, string> = {
  DISETUJUI: 'green',
  LUNAS: 'green',
  AKTIF: 'green',
  SUKSES: 'green',
  MENUNGGU_PERSETUJUAN: 'blue',
  SETUJU: 'green',
  TOLAK: 'red',
  DIPROSES: 'blue',
  DRAFT: 'default',
  NONAKTIF: 'default',
  DITOLAK: 'red',
  DITOLAK_SISTEM: 'red',
  GAGAL: 'red',
  BELUM_BAYAR: 'orange',
  KLAIM: 'purple',
};

export function StatusTag({ status }: { status?: string | null }) {
  if (!status) return <>-</>;
  return <Tag color={WARNA_STATUS[status] ?? 'default'}>{status.replaceAll('_', ' ')}</Tag>;
}

/** CAC hijau, CBC biru. */
export function JenisTag({ jenis, besar }: { jenis?: string | null; besar?: boolean }) {
  if (!jenis) return <>-</>;
  return (
    <Tag color={jenis === 'CAC' ? 'green' : 'blue'} style={besar ? { fontSize: 16, padding: '4px 12px', fontWeight: 600 } : undefined}>
      {jenis}
    </Tag>
  );
}
