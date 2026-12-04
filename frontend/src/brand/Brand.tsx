// Elemen merek bersama: logo (berkas asli, tidak digambar ulang), lencana POC, avatar peran, badge langkah/tugas.
import { Avatar } from 'antd';
import { useState, type CSSProperties } from 'react';
import { AVATAR_PERAN, NADA, WARNA } from '../theme';
import './brand.css';

function LogoGambar({ src, alt, teks, height, style }: { src: string; alt: string; teks: string; height: number; style?: CSSProperties }) {
  const [gagal, setGagal] = useState(false);
  if (gagal)
    return (
      <span className="okp-logo-teks" style={{ fontSize: Math.max(12, Math.round(height * 0.38)), ...style }}>
        {teks}
      </span>
    );
  return <img src={src} alt={alt} height={height} style={{ display: 'block', height, width: 'auto', ...style }} onError={() => setGagal(true)} />;
}

/** Logo IFG – selalu ditempatkan di atas latar putih. */
export const IfgLogo = ({ height = 40, style }: { height?: number; style?: CSSProperties }) => (
  <LogoGambar src="/brand/ifg-logo.png" alt="Indonesia Financial Group" teks="Indonesia Financial Group" height={height} style={style} />
);

/** Logo PGI (opsional) – bila berkas tidak ada tampil teks "PGI". */
export const PgiLogo = ({ height = 28, style }: { height?: number; style?: CSSProperties }) => (
  <LogoGambar src="/brand/pgi-logo.png" alt="PGI" teks="PGI" height={height} style={style} />
);

/** Lencana "POC · data dummy"; varian putih untuk panel merah. */
export function PocBadge({ putih }: { putih?: boolean }) {
  return <span className={putih ? 'okp-poc okp-poc--putih' : 'okp-poc'}>POC · data dummy</span>;
}

export function PeranAvatar({ role, inisial, size = 40 }: { role: string; inisial: string; size?: number }) {
  const w = AVATAR_PERAN[role] ?? { bg: WARNA.netral, fg: '#3B424A' };
  return (
    <Avatar size={size} style={{ background: w.bg, color: w.fg, fontWeight: 700, fontSize: Math.round(size * 0.36), flex: 'none' }}>
      {inisial}
    </Avatar>
  );
}

export const LangkahBadge = ({ n }: { n: number }) => <span className="okp-chip okp-chip--abu">Langkah {n}</span>;

/** "n tugas" merah; tidak tampil bila jumlah tidak diketahui atau 0. */
export const TugasBadge = ({ n }: { n?: number }) =>
  n ? <span className="okp-chip okp-chip--merah">{n} tugas</span> : null;

export const TerakhirTag = () => (
  <span className="okp-chip" style={{ background: NADA.merek.bg, color: NADA.merek.fg, borderColor: NADA.merek.border }}>
    Terakhir dipakai
  </span>
);
