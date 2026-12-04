// Diff sebelum vs sesudah berdampingan (docs/07 §4): nilai yang berubah disorot; bukan JSON mentah.
import { ArrowRightOutlined } from '@ant-design/icons';
import { Space, Switch, Table, Typography } from 'antd';
import { useState } from 'react';
import type { DraftView, LevelKewenangan } from '../../api/types';
import { WARNA } from '../../theme';
import { formatRupiah, labelJabatan, NadaTag } from '../../utils/format';
import { formatParam, formatTanggal, PARAM_PKS, samaNilai } from './paramPks';

interface Baris {
  key: string;
  label: string;
  sebelum: string;
  sesudah: string;
  berubah: boolean;
}

type Obj = Record<string, unknown>;
const obj = (v: unknown): Obj => (v && typeof v === 'object' ? (v as Obj) : {});

function barisPks(sebelum: Obj, sesudah: Obj): Baris[] {
  const pa = obj(sebelum.params);
  const pb = obj(sesudah.params);
  return [
    {
      key: 'berlakuMulai', label: 'Berlaku mulai', sebelum: formatTanggal(sebelum.berlakuMulai as string),
      sesudah: formatTanggal(sesudah.berlakuMulai as string), berubah: !samaNilai(sebelum.berlakuMulai, sesudah.berlakuMulai),
    },
    ...PARAM_PKS.map((m) => ({
      key: m.key, label: m.label, sebelum: formatParam(m, pa[m.key]), sesudah: formatParam(m, pb[m.key]),
      berubah: !samaNilai(pa[m.key], pb[m.key]),
    })),
  ];
}

function barisMatriks(sebelum: Obj, sesudah: Obj): Baris[] {
  const a = (sebelum.baris as LevelKewenangan[] | undefined) ?? [];
  const b = (sesudah.baris as LevelKewenangan[] | undefined) ?? [];
  const levels = [...new Set([...a, ...b].map((x) => x.level))].sort((x, y) => x - y);
  const teks = (x?: LevelKewenangan) => (x ? `${labelJabatan(x.jabatan)} · > ${formatRupiah(x.nilaiMin)}` : '— (tidak ada)');
  return levels.map((l) => {
    const x = a.find((r) => r.level === l);
    const y = b.find((r) => r.level === l);
    return {
      key: `L${l}`, label: `Level ${l}`, sebelum: teks(x), sesudah: teks(y),
      berubah: x?.jabatan !== y?.jabatan || Number(x?.nilaiMin) !== Number(y?.nilaiMin),
    };
  });
}

const FIELD_KONEKSI: [string, string][] = [
  ['url', 'URL / target'], ['username', 'Username'], ['secretRef', 'Secret (env var)'], ['timeoutMs', 'Timeout (ms)'], ['retry', 'Retry'],
];

function barisKoneksi(sebelum: Obj, sesudah: Obj): Baris[] {
  const t = (v: unknown) => (v === null || v === undefined || v === '' ? '-' : String(v));
  return FIELD_KONEKSI.map(([k, label]) => ({
    key: k, label, sebelum: t(sebelum[k]), sesudah: t(sesudah[k]), berubah: !samaNilai(sebelum[k] ?? null, sesudah[k] ?? null),
  }));
}

export function barisDiff(d: Pick<DraftView, 'tipe' | 'sebelum' | 'payload'>): Baris[] {
  const a = obj(d.sebelum);
  const b = obj(d.payload);
  if (d.tipe === 'PKS') return barisPks(a, b);
  if (d.tipe === 'MATRIKS') return barisMatriks(a, b);
  return barisKoneksi(a, b);
}

export default function DiffKonfigurasi({ draft, ringkas = true }: { draft: Pick<DraftView, 'tipe' | 'sebelum' | 'payload'>; ringkas?: boolean }) {
  const semua = barisDiff(draft);
  const jumlahBerubah = semua.filter((b) => b.berubah).length;
  // PKS punya 18 baris: default hanya yang berubah; matriks/koneksi pendek, tampil semua.
  const [hanyaBerubah, setHanyaBerubah] = useState(ringkas && draft.tipe === 'PKS' && jumlahBerubah > 0);
  const data = hanyaBerubah ? semua.filter((b) => b.berubah) : semua;

  return (
    <Space orientation="vertical" size={8} style={{ width: '100%' }}>
      <Space wrap size={12}>
        <NadaTag nada={jumlahBerubah ? 'merek' : 'netral'}>{jumlahBerubah} nilai berubah</NadaTag>
        {draft.tipe === 'PKS' && (
          <Space size={6}>
            <Switch size="small" checked={hanyaBerubah} onChange={setHanyaBerubah} aria-label="Hanya tampilkan yang berubah" />
            <Typography.Text type="secondary">Hanya yang berubah</Typography.Text>
          </Space>
        )}
      </Space>
      <Table<Baris>
        size="small"
        rowKey="key"
        pagination={false}
        dataSource={data}
        rowClassName={(r) => (r.berubah ? 'okp-diff-berubah' : '')}
        columns={[
          { title: 'Parameter', dataIndex: 'label', width: '30%' },
          { title: 'Sebelum', dataIndex: 'sebelum', width: '33%', render: (v, r) => <span style={r.berubah ? { color: WARNA.teksSekunder, textDecoration: 'line-through' } : undefined}>{v}</span> },
          { title: '', key: 'panah', width: 32, render: (_, r) => (r.berubah ? <ArrowRightOutlined aria-label="berubah menjadi" style={{ color: WARNA.merahTua }} /> : null) },
          { title: 'Sesudah', dataIndex: 'sesudah', render: (v, r) => (r.berubah ? <b style={{ color: WARNA.merahTua }}>{v}</b> : v) },
        ]}
      />
    </Space>
  );
}
