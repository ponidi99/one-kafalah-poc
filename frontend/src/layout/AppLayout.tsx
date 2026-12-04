import {
  ApiOutlined, AuditOutlined, CheckOutlined, CheckSquareOutlined, DatabaseOutlined, CreditCardOutlined, FileDoneOutlined, DashboardOutlined, DownOutlined, FileAddOutlined, FileProtectOutlined,
  FileSearchOutlined, InboxOutlined, LoginOutlined, NodeIndexOutlined, SafetyCertificateOutlined, SwapOutlined,
  UnorderedListOutlined,
} from '@ant-design/icons';
import { Dropdown, Layout, Menu, Tag, Tooltip, type MenuProps } from 'antd';
import { ROLE_APPROVER_PENJAMINAN, useTugas } from '../api/penjaminan';
import { ROLE_APPROVER_KLAIM, useTugasKlaim } from '../api/klaim';
import { ROLE_APPROVER_KONFIG, ROLE_MAKER_KONFIG, useDrafts } from '../api/konfigurasi';
import { useTagihanBelumBayar } from '../api/sertifikat';
import { useMemo, useState } from 'react';
import { Outlet, useLocation, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import { useJumlahTugas } from '../auth/useJumlahTugas';
import { cariUser, DUMMY_USERS, halamanAwal, KELOMPOK } from '../auth/users';
import { IfgLogo, LangkahBadge, PeranAvatar, PocBadge, TugasBadge } from '../brand/Brand';
import { WARNA } from '../theme';
import { mockedGroups, ringkasMock } from '../mocks/enabled';

// Build cluster tanpa mock (VITE_USE_MOCK=false) tidak menampilkan label ini.
const MOCK = import.meta.env.VITE_USE_MOCK === 'false' ? [] : ringkasMock(mockedGroups());

type Item = Required<MenuProps>['items'][number];

// Sidebar per grup (docs/07 §3): Penjaminan · Klaim · Konfigurasi · Monitor.
const MENU_INTERNAL: Item[] = [
  { key: '/', icon: <DashboardOutlined />, label: 'Dashboard' },
  {
    type: 'group', key: 'g-penjaminan', label: 'Penjaminan',
    children: [
      { key: '/penjaminan/baru', icon: <FileAddOutlined />, label: 'Permohonan Baru' },
      { key: '/penjaminan', icon: <SafetyCertificateOutlined />, label: 'Daftar Permohonan' },
      { key: '/persetujuan', icon: <InboxOutlined />, label: 'Inbox Persetujuan' },
      { key: '/tagihan-ijk', icon: <CreditCardOutlined />, label: 'Tagihan IJK' },
      { key: '/sertifikat', icon: <FileDoneOutlined />, label: 'Sertifikat' },
    ],
  },
  {
    type: 'group', key: 'g-klaim', label: 'Klaim',
    children: [
      { key: '/klaim/baru', icon: <FileAddOutlined />, label: 'Klaim Baru' },
      { key: '/klaim', icon: <FileProtectOutlined />, label: 'Daftar Klaim' },
      { key: '/klaim/inbox', icon: <InboxOutlined />, label: 'Inbox Klaim' },
    ],
  },
  {
    type: 'group', key: 'g-konfigurasi', label: 'Konfigurasi',
    children: [
      { key: '/konfigurasi/pks', icon: <FileSearchOutlined />, label: 'PKS' },
      { key: '/konfigurasi/matriks', icon: <NodeIndexOutlined />, label: 'Matriks Kewenangan' },
      { key: '/konfigurasi/koneksi', icon: <ApiOutlined />, label: 'Connection Registry' },
      { key: '/konfigurasi/persetujuan', icon: <CheckSquareOutlined />, label: 'Persetujuan Konfigurasi' },
      { key: '/konfigurasi/ods', icon: <DatabaseOutlined />, label: 'Cek Data ODS' },
    ],
  },
  {
    type: 'group', key: 'g-monitor', label: 'Monitor',
    children: [
      { key: '/monitor/audit', icon: <AuditOutlined />, label: 'Audit Trail' },
      { key: '/monitor/integrasi', icon: <SwapOutlined />, label: 'Log Integrasi' },
      { key: '/monitor/event-fah', icon: <UnorderedListOutlined />, label: 'Event FAH' },
    ],
  },
];

// Portal Mitra: hanya input permohonan dan daftar permohonan (frontend/CLAUDE.md).
const MENU_MITRA: Item[] = [
  { key: '/penjaminan/baru', icon: <FileAddOutlined />, label: 'Permohonan Baru' },
  { key: '/penjaminan', icon: <UnorderedListOutlined />, label: 'Daftar Permohonan' },
];

/** Semua key rute di menu, terpanjang dulu agar /penjaminan/baru menang atas /penjaminan. */
const ALL_KEYS = MENU_INTERNAL.flatMap((it) => (it && 'children' in it && it.children ? it.children : [it]))
  .map((it) => String(it?.key))
  .filter((k) => k.startsWith('/') && k !== '/')
  .sort((a, b) => b.length - a.length);

/** Tambahkan badge jumlah tugas ke item menu tertentu. */
function denganBadge(items: Item[], badge: Record<string, number | undefined>): Item[] {
  return items.map((it) => {
    if (!it) return it;
    if ('children' in it && it.children) return { ...it, children: denganBadge(it.children as Item[], badge) } as Item;
    const n = badge[String(it.key)];
    if (!n || !('label' in it)) return it;
    return { ...it, label: <span className="okp-menu-badge">{it.label as string} <TugasBadge n={n} /></span> } as Item;
  });
}

export default function AppLayout() {
  const { session, hasRole, login, logout } = useAuth();
  const nav = useNavigate();
  const { pathname } = useLocation();
  const mitra = hasRole('MITRA');
  const aktif = cariUser(session?.user);
  // Badge merah jumlah tugas di "Inbox Persetujuan" (docs/07 §3); error / endpoint belum ada = tanpa badge.
  const roleApprover = session?.roles.find((r) => ROLE_APPROVER_PENJAMINAN.includes(r));
  const jumlahInbox = useTugas(roleApprover).data?.length;
  const jumlahTagihan = useTagihanBelumBayar(!mitra);
  const jumlahKlaim = useTugasKlaim(session?.roles.find((r) => ROLE_APPROVER_KLAIM.includes(r))).data?.length;
  const peranKonfig = hasRole(ROLE_APPROVER_KONFIG) || hasRole(ROLE_MAKER_KONFIG);
  const jumlahKonfig = useDrafts({ status: 'MENUNGGU_PERSETUJUAN' }, peranKonfig).data?.length;
  const items = useMemo<Item[]>(
    () => (mitra ? MENU_MITRA : denganBadge(MENU_INTERNAL, { '/persetujuan': jumlahInbox, '/tagihan-ijk': jumlahTagihan, '/konfigurasi/persetujuan': jumlahKonfig, '/klaim/inbox': jumlahKlaim })),
    [mitra, jumlahInbox, jumlahTagihan, jumlahKonfig, jumlahKlaim],
  );
  const [gantiTerbuka, setGantiTerbuka] = useState(false);
  const tugas = useJumlahTugas(gantiTerbuka);

  const selected = useMemo(() => ALL_KEYS.find((k) => pathname === k || pathname.startsWith(`${k}/`)) ?? '/', [pathname]);

  // "Ganti pengguna" per alur: badge langkah/tugas, centang pengguna aktif, tautan ke halaman masuk.
  const gantiItems: MenuProps['items'] = [
    { key: '__judul', disabled: true, label: <div className="okp-switch-judul">Ganti pengguna</div>, style: { cursor: 'default' } },
    ...KELOMPOK.map((k) => ({
      type: 'group' as const,
      key: `g-${k}`,
      label: k,
      children: DUMMY_USERS.filter((u) => u.kelompok === k).map((u) => ({
        key: u.user,
        className: u.user === session?.user ? 'okp-switch-aktif' : undefined,
        label: (
          <div className="okp-switch-item">
            <PeranAvatar role={u.role} inisial={u.inisial} size={28} />
            <div className="okp-switch-item__isi">
              <div style={{ fontWeight: 600 }}>{u.jabatan}</div>
              <div style={{ fontSize: 12, color: WARNA.teksSekunder }}>{u.user}</div>
            </div>
            {u.langkah && <LangkahBadge n={u.langkah} />}
            <TugasBadge n={tugas[u.user]} />
            <CheckOutlined
              aria-label={u.user === session?.user ? 'Pengguna aktif' : undefined}
              style={{ color: WARNA.merah, visibility: u.user === session?.user ? 'visible' : 'hidden' }}
            />
          </div>
        ),
      })),
    })),
    { type: 'divider' as const },
    { key: '__login', icon: <LoginOutlined />, className: 'okp-switch-kembali', label: 'Kembali ke halaman masuk' },
  ];

  const gantiKe = (key: string) => {
    setGantiTerbuka(false);
    if (key === '__judul') return;
    if (key === '__login') {
      logout();
      nav('/login', { replace: true });
      return;
    }
    const u = cariUser(key);
    if (!u || u.user === session?.user) return;
    login({ user: u.user, roles: [u.role] });
    nav(halamanAwal(u.role), { replace: true });
  };

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Layout.Header className="okp-header">
        <IfgLogo height={40} />
        <span className="okp-header__sep" />
        <span className="okp-header__produk">One Kafalah</span>
        {mitra && <Tag style={{ marginInlineEnd: 0 }}>Portal Mitra</Tag>}
        <PocBadge />
        <div style={{ flex: 1 }} />
        {MOCK.length > 0 && (
          <Tooltip title={`Data dummy MSW (VITE_USE_MOCK), bukan backend: ${MOCK.join(', ')}`}>
            <Tag color="orange">MOCK: {MOCK.join(', ')}</Tag>
          </Tooltip>
        )}
        <Dropdown
          trigger={['click']}
          open={gantiTerbuka}
          onOpenChange={setGantiTerbuka}
          placement="bottomRight"
          classNames={{ root: 'okp-switch-dropdown' }}
          menu={{ items: gantiItems, onClick: (e) => gantiKe(e.key), style: { maxHeight: '75vh', overflowY: 'auto' } }}
        >
          <button type="button" className="okp-chip-user" aria-label="Ganti pengguna">
            <PeranAvatar role={aktif?.role ?? session?.roles[0] ?? ''} inisial={aktif?.inisial ?? '?'} size={38} />
            <span style={{ display: 'grid', textAlign: 'left' }}>
              <span className="okp-chip-user__nama">{aktif?.jabatan ?? session?.user}</span>
              <span className="okp-chip-user__sub">{session?.user}</span>
            </span>
            <DownOutlined style={{ fontSize: 11, color: WARNA.teksSekunder }} />
          </button>
        </Dropdown>
      </Layout.Header>
      <Layout>
        <Layout.Sider width={232} breakpoint="lg" collapsible theme="light" style={{ borderRight: `1px solid ${WARNA.border}` }}>
          <Menu
            mode="inline"
            items={items}
            selectedKeys={[selected]}
            onClick={(e) => nav(e.key)}
            style={{ borderInlineEnd: 0, paddingTop: 8 }}
          />
        </Layout.Sider>
        <Layout.Content style={{ padding: 24 }}>
          <div className="okp-konten">
            <Outlet />
          </div>
        </Layout.Content>
      </Layout>
    </Layout>
  );
}
