// Kerangka area kerja (docs/07 §3): breadcrumb kecil → judul + deskripsi satu baris → aksi utama di kanan.
import { Breadcrumb, Space, Typography } from 'antd';
import type { ReactNode } from 'react';
import { Link } from 'react-router';

export interface Jejak {
  title: string;
  to?: string;
}

interface Props {
  judul: ReactNode;
  deskripsi?: ReactNode;
  /** Bagian menu, mis. [{ title: 'Penjaminan' }]; halaman ini otomatis ditambahkan di akhir bila judul berupa teks. */
  jejak?: Jejak[];
  /** Aksi utama (kanan atas). */
  aksi?: ReactNode;
  /** Tag/status di samping judul. */
  tag?: ReactNode;
  children?: ReactNode;
}

export default function Halaman({ judul, deskripsi, jejak, aksi, tag, children }: Props) {
  const items = [
    ...(jejak ?? []).map((j) => ({ title: j.to ? <Link to={j.to}>{j.title}</Link> : j.title })),
    // Judul teks otomatis jadi remah terakhir, kecuali sudah ditulis di jejak.
    ...(jejak && typeof judul === 'string' && jejak[jejak.length - 1]?.title !== judul ? [{ title: judul }] : []),
  ];
  return (
    <div className="okp-halaman">
      <div className="okp-halaman__kepala">
        <div style={{ minWidth: 0 }}>
          {items.length > 0 && <Breadcrumb items={items} className="okp-halaman__jejak" />}
          <Space wrap size={[12, 4]} align="center">
            <Typography.Title level={2} className="okp-halaman__judul">{judul}</Typography.Title>
            {tag}
          </Space>
          {deskripsi && <div className="okp-halaman__deskripsi">{deskripsi}</div>}
        </div>
        {aksi && <div className="okp-halaman__aksi">{aksi}</div>}
      </div>
      {children}
    </div>
  );
}
