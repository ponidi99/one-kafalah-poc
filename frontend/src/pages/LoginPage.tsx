import { ApiOutlined, ArrowRightOutlined, CheckCircleOutlined, InfoCircleOutlined, NodeIndexOutlined, SettingOutlined } from '@ant-design/icons';
import { Segmented, Tooltip, Typography } from 'antd';
import { Fragment, useMemo, useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import { useJumlahTugas } from '../auth/useJumlahTugas';
import { bacaTerakhir, cariUser, DUMMY_USERS, halamanAwal, KELOMPOK, type DummyUser, type Kelompok } from '../auth/users';
import { IfgLogo, LangkahBadge, PeranAvatar, PgiLogo, PocBadge, TerakhirTag, TugasBadge } from '../brand/Brand';

const POIN = [
  { icon: <SettingOutlined />, teks: 'Konfigurasi produk dan PKS tanpa ubah kode' },
  { icon: <NodeIndexOutlined />, teks: 'Persetujuan berjenjang sesuai matriks kewenangan' },
  { icon: <ApiOutlined />, teks: 'Koneksi integrasi dapat dialihkan saat runtime' },
];

const ALUR: Partial<Record<Kelompok, string>> = {
  Penjaminan: 'Urutan masuk untuk alur persetujuan penjaminan',
  Klaim: 'Urutan masuk untuk alur keputusan klaim',
};

export default function LoginPage() {
  const { login } = useAuth();
  const nav = useNavigate();
  const location = useLocation();
  const terakhir = useMemo(bacaTerakhir, []);
  const [kelompok, setKelompok] = useState<Kelompok>(cariUser(terakhir)?.kelompok ?? 'Penjaminan');
  const tugas = useJumlahTugas();

  const users = DUMMY_USERS.filter((u) => u.kelompok === kelompok);
  const urutan = users.filter((u) => u.langkah).sort((a, b) => a.langkah! - b.langkah!);

  const masuk = (u: DummyUser) => {
    login({ user: u.user, roles: [u.role] });
    const from = (location.state as { from?: string } | null)?.from;
    nav(u.role !== 'MITRA' && from && from !== '/login' ? from : halamanAwal(u.role), { replace: true });
  };

  return (
    <div className="okp-login">
      <aside className="okp-login__brand">
        <div className="okp-login__logo-card">
          <IfgLogo height={64} />
        </div>
        <div>
          <PocBadge putih />
          <h1 className="okp-login__judul">One Kafalah</h1>
          <p className="okp-login__sub">Sistem Aplikasi Penjaminan Syariah</p>
        </div>
        <ul className="okp-login__poin">
          {POIN.map((p) => (
            <li key={p.teks}>
              {p.icon}
              <span>{p.teks}</span>
            </li>
          ))}
        </ul>
        <div className="okp-login__pgi">
          <span>Dikembangkan oleh</span>
          <span className="okp-login__pgi-chip">
            <PgiLogo height={26} />
          </span>
        </div>
        <div className="okp-login__footer">Prototipe untuk evaluasi – bukan sistem resmi IFG</div>
      </aside>

      <main className="okp-login__panel">
        <div className="okp-login__inner">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <Typography.Title level={2} style={{ margin: 0 }}>Masuk sebagai</Typography.Title>
            <Tooltip
              title={
                <>
                  Mode POC tanpa SSO. Pengguna dan peran dikirim ke layanan lewat header <code>X-User</code> dan{' '}
                  <code>X-Roles</code>.
                </>
              }
            >
              <InfoCircleOutlined aria-label="Mode POC tanpa SSO" tabIndex={0} style={{ fontSize: 18, color: '#5A6169', cursor: 'help' }} />
            </Tooltip>
          </div>
          <Typography.Paragraph type="secondary" style={{ margin: '4px 0 20px', fontSize: 15 }}>
            Pilih pengguna dummy – klik kartu untuk langsung masuk.
          </Typography.Paragraph>

          <Segmented<Kelompok>
            size="large"
            block
            value={kelompok}
            onChange={setKelompok}
            options={KELOMPOK.map((k) => ({
              value: k,
              label: (
                <span>
                  {k} <Typography.Text type="secondary">({DUMMY_USERS.filter((u) => u.kelompok === k).length})</Typography.Text>
                </span>
              ),
            }))}
          />

          {urutan.length > 0 && (
            <div className="okp-urutan" aria-label={ALUR[kelompok]}>
              <span className="okp-urutan__label">{ALUR[kelompok]}:</span>
              {urutan.map((u, i) => (
                <Fragment key={u.user}>
                  {i > 0 && <ArrowRightOutlined aria-hidden />}
                  <span className="okp-urutan__langkah">
                    <span className="okp-urutan__no">{u.langkah}</span>
                    {u.singkat}
                  </span>
                </Fragment>
              ))}
            </div>
          )}

          <div className="okp-users">
            {users.map((u) => (
              <button
                key={u.user}
                type="button"
                className="okp-user"
                onClick={() => masuk(u)}
                aria-label={`Masuk sebagai ${u.jabatan} (${u.user})`}
              >
                <PeranAvatar role={u.role} inisial={u.inisial} size={44} />
                <div className="okp-user__isi">
                  <div className="okp-user__jabatan">{u.jabatan}</div>
                  <div className="okp-user__username">{u.user}</div>
                  <div className="okp-user__ket">{u.keterangan}</div>
                  {(u.langkah || tugas[u.user] || u.user === terakhir) && (
                    <div className="okp-user__badges">
                      {u.langkah && <LangkahBadge n={u.langkah} />}
                      <TugasBadge n={tugas[u.user]} />
                      {u.user === terakhir && <TerakhirTag />}
                    </div>
                  )}
                </div>
                <ArrowRightOutlined className="okp-user__panah" aria-hidden />
              </button>
            ))}
          </div>

          <Typography.Paragraph type="secondary" style={{ marginTop: 24, fontSize: 13 }}>
            <CheckCircleOutlined /> Semua data adalah data dummy untuk demonstrasi.
          </Typography.Paragraph>
        </div>
      </main>
    </div>
  );
}
