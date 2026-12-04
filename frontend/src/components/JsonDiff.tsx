// Diff JSON terformat (audit trail): objek diratakan ke jalur "params.tarifIjkPerTahun", baris berubah disorot.
import { ArrowRightOutlined } from '@ant-design/icons';
import { Table, Typography } from 'antd';
import { WARNA } from '../theme';

type Datar = Record<string, string>;

function ratakan(v: unknown, awalan = '', out: Datar = {}): Datar {
  if (v === null || v === undefined) {
    if (awalan) out[awalan] = '-';
    return out;
  }
  if (Array.isArray(v)) {
    if (v.every((x) => x === null || typeof x !== 'object')) out[awalan || '(nilai)'] = v.join(', ');
    else v.forEach((x, i) => ratakan(x, `${awalan}[${i}]`, out));
    return out;
  }
  if (typeof v === 'object') {
    const e = Object.entries(v as Record<string, unknown>);
    if (!e.length && awalan) out[awalan] = '{}';
    e.forEach(([k, x]) => ratakan(x, awalan ? `${awalan}.${k}` : k, out));
    return out;
  }
  out[awalan || '(nilai)'] = String(v);
  return out;
}

/** Nilai audit bisa berupa string JSON. */
function parse(v: unknown): unknown {
  if (typeof v !== 'string') return v;
  try {
    return JSON.parse(v);
  } catch {
    return v;
  }
}

export default function JsonDiff({ sebelum, sesudah }: { sebelum: unknown; sesudah: unknown }) {
  const a = ratakan(parse(sebelum));
  const b = ratakan(parse(sesudah));
  const kunci = [...new Set([...Object.keys(a), ...Object.keys(b)])];
  if (!kunci.length) return <Typography.Text type="secondary">Tidak ada data sebelum/sesudah.</Typography.Text>;
  const baris = kunci.map((k) => ({ k, x: a[k] ?? '—', y: b[k] ?? '—', berubah: a[k] !== b[k] }));
  // Berubah dulu agar langsung terlihat.
  baris.sort((p, q) => Number(q.berubah) - Number(p.berubah));
  return (
    <Table
      size="small"
      rowKey="k"
      pagination={false}
      dataSource={baris}
      rowClassName={(r) => (r.berubah ? 'okp-diff-berubah' : '')}
      columns={[
        { title: 'Field', dataIndex: 'k', width: '30%', render: (v) => <Typography.Text code>{v}</Typography.Text> },
        { title: 'Sebelum', dataIndex: 'x', width: '33%', render: (v, r) => <span style={r.berubah ? { color: WARNA.teksSekunder, textDecoration: 'line-through' } : undefined}>{v}</span> },
        { title: '', key: 'p', width: 32, render: (_, r) => (r.berubah ? <ArrowRightOutlined aria-label="berubah menjadi" style={{ color: WARNA.merahTua }} /> : null) },
        { title: 'Sesudah', dataIndex: 'y', render: (v, r) => (r.berubah ? <b style={{ color: WARNA.merahTua }}>{v}</b> : v) },
      ]}
    />
  );
}

/** JSON mentah terformat untuk bagian "Detail teknis". */
export function JsonBlok({ nilai }: { nilai: unknown }) {
  const v = parse(nilai);
  if (v === null || v === undefined || v === '') return <Typography.Text type="secondary">-</Typography.Text>;
  return (
    <pre style={{ margin: 0, maxHeight: 260, overflow: 'auto', fontSize: 12, background: WARNA.latar, padding: 8, borderRadius: 8 }}>
      {typeof v === 'string' ? v : JSON.stringify(v, null, 2)}
    </pre>
  );
}
