import { CheckCircleOutlined, ClockCircleOutlined, CloseCircleOutlined, ExclamationCircleOutlined, MinusCircleOutlined } from '@ant-design/icons';
import { Tag } from 'antd';
import type { CSSProperties, ReactNode } from 'react';
import { NADA, type Nada } from '../theme';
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

const IKON_NADA: Partial<Record<Nada, ReactNode>> = {
  sukses: <CheckCircleOutlined />,
  info: <ClockCircleOutlined />,
  peringatan: <ExclamationCircleOutlined />,
  gagal: <CloseCircleOutlined />,
  netral: <MinusCircleOutlined />,
};

// Warna status semantik (frontend/CLAUDE.md, docs/07) – selalu warna + ikon + label; DITOLAK marun, bukan merah merek.
const NADA_STATUS: Record<string, Nada> = {
  DISETUJUI: 'sukses',
  LUNAS: 'sukses',
  AKTIF: 'sukses',
  SUKSES: 'sukses',
  SETUJU: 'sukses',
  TERBIT: 'sukses',
  MENUNGGU_PERSETUJUAN: 'info',
  DIPROSES: 'info',
  BELUM_BAYAR: 'peringatan',
  DITOLAK: 'gagal',
  DITOLAK_SISTEM: 'gagal',
  TOLAK: 'gagal',
  GAGAL: 'gagal',
  KLAIM: 'ungu',
  DRAFT: 'netral',
  NONAKTIF: 'netral',
  TERKIRIM: 'sukses',
};

/** Label bisnis untuk enum status (docs/07 §1: tidak menampilkan enum mentah). */
const LABEL_STATUS: Record<string, string> = {
  MENUNGGU_PERSETUJUAN: 'Menunggu Persetujuan',
  DISETUJUI: 'Disetujui',
  DITOLAK: 'Ditolak',
  DITOLAK_SISTEM: 'Ditolak Sistem',
  BELUM_BAYAR: 'Belum Bayar',
  LUNAS: 'Lunas',
  AKTIF: 'Aktif',
  NONAKTIF: 'Nonaktif',
  DRAFT: 'Draft',
  SETUJU: 'Setuju',
  TOLAK: 'Tolak',
  SUKSES: 'Sukses',
  GAGAL: 'Gagal',
  KLAIM: 'Diklaim',
  TERBIT: 'Terbit',
  DIPROSES: 'Diproses',
  TERKIRIM: 'Terkirim',
};

export const labelStatus = (s: string) =>
  LABEL_STATUS[s] ?? s.toLowerCase().replaceAll('_', ' ').replace(/^\w/, (c) => c.toUpperCase());

/** "KEPALA_CABANG" -> "Kepala Cabang". */
export const labelJabatan = (j?: string | null) =>
  j ? j.toLowerCase().split('_').map((w) => w.charAt(0).toUpperCase() + w.slice(1)).join(' ') : '-';

/** Tag berwarna dengan latar lembut, teks dan border sewarna. */
export function NadaTag({ nada, icon, children, style }: { nada: Nada; icon?: ReactNode; children: ReactNode; style?: CSSProperties }) {
  const w = NADA[nada];
  return (
    <Tag icon={icon} style={{ color: w.fg, background: w.bg, borderColor: w.border, fontWeight: 500, ...style }}>
      {children}
    </Tag>
  );
}

export function StatusTag({ status }: { status?: string | null }) {
  if (!status) return <>-</>;
  const nada = NADA_STATUS[status] ?? 'netral';
  return (
    <NadaTag nada={nada} icon={IKON_NADA[nada]}>
      {labelStatus(status)}
    </NadaTag>
  );
}

/** CAC hijau (otomatis), CBC biru (berjenjang). */
export function JenisTag({ jenis, besar }: { jenis?: string | null; besar?: boolean }) {
  if (!jenis) return <>-</>;
  return (
    <NadaTag nada={jenis === 'CAC' ? 'sukses' : 'info'} style={besar ? { fontSize: 16, padding: '4px 12px', fontWeight: 600 } : undefined}>
      {jenis}
    </NadaTag>
  );
}
