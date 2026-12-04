// Filter chip status di atas tabel (docs/07 §4): "Semua" + satu chip per status, opsional dengan kotak pencarian.
import { SearchOutlined } from '@ant-design/icons';
import { Input, Tag } from 'antd';
import type { ReactNode } from 'react';

interface Props {
  pilihan: { value: string; label: string }[];
  value?: string;
  onChange: (v?: string) => void;
  cari?: { value: string; onChange: (v: string) => void; placeholder: string };
  extra?: ReactNode;
}

export default function FilterStatus({ pilihan, value, onChange, cari, extra }: Props) {
  return (
    <div className="okp-filter" role="group" aria-label="Filter status">
      <Tag.CheckableTag checked={!value} onChange={() => onChange(undefined)}>Semua</Tag.CheckableTag>
      {pilihan.map((p) => (
        <Tag.CheckableTag key={p.value} checked={value === p.value} onChange={(c) => onChange(c ? p.value : undefined)}>
          {p.label}
        </Tag.CheckableTag>
      ))}
      <div style={{ flex: 1 }} />
      {extra}
      {cari && (
        <Input
          allowClear
          prefix={<SearchOutlined aria-hidden />}
          placeholder={cari.placeholder}
          value={cari.value}
          onChange={(e) => cari.onChange(e.target.value)}
          style={{ width: 260 }}
          aria-label={cari.placeholder}
        />
      )}
    </div>
  );
}

/** Filter sederhana di sisi klien: true bila salah satu field memuat teks pencarian. */
export function cocok(q: string, ...fields: (string | number | null | undefined)[]): boolean {
  const t = q.trim().toLowerCase();
  return !t || fields.some((f) => f != null && String(f).toLowerCase().includes(t));
}
