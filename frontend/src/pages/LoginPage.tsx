import { CheckOutlined, InfoCircleOutlined } from '@ant-design/icons';
import { Segmented, Tooltip, Typography } from 'antd';
import { useMemo, useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import { useJumlahTugas } from '../auth/useJumlahTugas';
import { bacaTerakhir, cariUser, DUMMY_USERS, halamanAwal, KELOMPOK, type DummyUser, type Kelompok } from '../auth/users';
import { IfgLogo, LangkahBadge, PeranAvatar, PgiLogo, PocBadge, TerakhirTag, TugasBadge } from '../brand/Brand';

// Halaman masuk sesuai mockup docs/07 §3 (panel merah + kartu pengguna sekali klik + urutan login bernomor).
const POIN = [
  'Konfigurasi produk dan PKS tanpa ubah kode',
  'Persetujuan berjenjang sesuai matriks kewenangan',
  'Koneksi integrasi dapat dialihkan saat runtime',
];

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
        <div className="okp-login__hero">
          <PocBadge putih />
          <h1 className="okp-login__judul">One Kafalah</h1>
          <p className="okp-login__sub">Sistem Aplikasi Penjaminan Syariah</p>
        </div>
        <ul className="okp-login__poin">
          {POIN.map((p) => (
            <li key={p}>
              <CheckOutlined aria-hidden />
              <span>{p}</span>
            </li>
          ))}
        </ul>
        <div className="okp-login__kaki">
          <div className="okp-login__pgi">
            <span>Dikembangkan oleh</span>
            <span className="okp-login__pgi-chip">
              <PgiLogo height={24} />
            </span>
          </div>
          <p className="okp-login__footer">Prototipe untuk evaluasi – bukan sistem resmi IFG</p>
        </div>
      </aside>

      <main className="okp-login__panel">
        <div className="okp-login__inner">
          <div className="okp-login__kepala">
            <div>
              <h2 className="okp-login__h2">Masuk sebagai</h2>
              <Typography.Paragraph type="secondary" style={{ margin: '8px 0 0', fontSize: 15 }}>
                Pilih peran untuk menjalankan alur demo. Satu klik langsung masuk.
              </Typography.Paragraph>
            </div>
            <Tooltip
              placement="left"
              title={
                <>
                  Mode POC tanpa SSO: pengguna dan peran dikirim ke layanan lewat header <code>X-User</code> dan{' '}
                  <code>X-Roles</code>.
                </>
              }
            >
              <button type="button" className="okp-info" aria-label="Info mode POC tanpa SSO">
                <InfoCircleOutlined aria-hidden />
              </button>
            </Tooltip>
          </div>

          <Segmented<Kelompok>
            size="large"
            value={kelompok}
            onChange={setKelompok}
            aria-label="Kelompok peran"
            options={KELOMPOK.map((k) => ({
              value: k,
              label: (
                <span className="okp-seg">
                  {k}
                  <span className="okp-seg__jumlah">{DUMMY_USERS.filter((u) => u.kelompok === k).length}</span>
                </span>
              ),
            }))}
          />

          {urutan.length > 0 && (
            <div className="okp-urutan">
              <span className="okp-urutan__label">Urutan login saat demo</span>
              {urutan.map((u, i) => (
                <span key={u.user} className="okp-urutan__langkah">
                  <span className="okp-urutan__no">{u.langkah}</span>
                  {u.singkat}
                  {i < urutan.length - 1 && <span className="okp-urutan__panah" aria-hidden>→</span>}
                </span>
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
                aria-label={`Masuk sebagai ${u.jabatan} (${u.user})${tugas[u.user] ? `, ${tugas[u.user]} tugas` : ''}`}
              >
                <PeranAvatar role={u.role} inisial={u.inisial} size={48} />
                <span className="okp-user__isi">
                  <span className="okp-user__judul">
                    <span className="okp-user__jabatan">{u.jabatan}</span>
                    {u.user === terakhir && <TerakhirTag />}
                  </span>
                  <span className="okp-user__username">{u.user}</span>
                  <span className="okp-user__ket">{u.keterangan}</span>
                </span>
                <span className="okp-user__badges">
                  {u.langkah && <LangkahBadge n={u.langkah} />}
                  <TugasBadge n={tugas[u.user]} />
                </span>
              </button>
            ))}
          </div>

          <p className="okp-login__catatan">Semua pengguna dan data adalah dummy fiktif. Badge tugas diambil dari inbox tiap peran.</p>
        </div>
      </main>
    </div>
  );
}
