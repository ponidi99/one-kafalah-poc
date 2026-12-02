import {
  ApiOutlined, AuditOutlined, DashboardOutlined, FileAddOutlined, FileProtectOutlined, FileSearchOutlined,
  LogoutOutlined, MonitorOutlined, NodeIndexOutlined, SafetyCertificateOutlined, SettingOutlined, SwapOutlined,
  UnorderedListOutlined, UserOutlined,
} from '@ant-design/icons';
import { Button, Layout, Menu, Space, Tag, Typography, type MenuProps } from 'antd';
import { useMemo, useState } from 'react';
import { Outlet, useLocation, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';

type Item = Required<MenuProps>['items'][number];

const MENU_INTERNAL: Item[] = [
  { key: '/', icon: <DashboardOutlined />, label: 'Dashboard' },
  { key: '/penjaminan', icon: <SafetyCertificateOutlined />, label: 'Penjaminan' },
  { key: '/klaim', icon: <FileProtectOutlined />, label: 'Klaim' },
  {
    key: 'konfigurasi', icon: <SettingOutlined />, label: 'Konfigurasi',
    children: [
      { key: '/konfigurasi/pks', icon: <FileSearchOutlined />, label: 'PKS' },
      { key: '/konfigurasi/matriks', icon: <NodeIndexOutlined />, label: 'Matriks Kewenangan' },
      { key: '/konfigurasi/koneksi', icon: <ApiOutlined />, label: 'Koneksi' },
    ],
  },
  {
    key: 'monitor', icon: <MonitorOutlined />, label: 'Monitor',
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

const ALL_KEYS = [
  '/penjaminan/baru', '/penjaminan', '/klaim', '/konfigurasi/pks', '/konfigurasi/matriks', '/konfigurasi/koneksi',
  '/monitor/audit', '/monitor/integrasi', '/monitor/event-fah',
];

export default function AppLayout() {
  const { session, hasRole, logout } = useAuth();
  const nav = useNavigate();
  const { pathname } = useLocation();
  const mitra = hasRole('MITRA');
  const items = mitra ? MENU_MITRA : MENU_INTERNAL;

  const selected = useMemo(() => ALL_KEYS.find((k) => pathname === k || pathname.startsWith(`${k}/`)) ?? '/', [pathname]);
  const [openKeys, setOpenKeys] = useState<string[]>(() =>
    pathname.startsWith('/konfigurasi') ? ['konfigurasi'] : pathname.startsWith('/monitor') ? ['monitor'] : [],
  );

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Layout.Sider width={232} breakpoint="lg" collapsible theme="dark">
        <div style={{ color: '#fff', padding: '18px 20px', fontWeight: 700, fontSize: 16, whiteSpace: 'nowrap', overflow: 'hidden' }}>
          {mitra ? 'Portal Mitra' : 'One Kafalah'}
        </div>
        <Menu
          theme="dark"
          mode="inline"
          items={items}
          selectedKeys={[selected]}
          openKeys={openKeys}
          onOpenChange={setOpenKeys}
          onClick={(e) => nav(e.key)}
        />
      </Layout.Sider>
      <Layout>
        <Layout.Header style={{ background: '#fff', padding: '0 24px', display: 'flex', justifyContent: 'flex-end', alignItems: 'center' }}>
          <Space>
            <UserOutlined />
            <Typography.Text strong>{session?.user}</Typography.Text>
            {session?.roles.map((r) => <Tag color="green" key={r}>{r}</Tag>)}
            <Button
              icon={<LogoutOutlined />}
              onClick={() => {
                logout();
                nav('/login', { replace: true });
              }}
            >
              Ganti Pengguna
            </Button>
          </Space>
        </Layout.Header>
        <Layout.Content style={{ margin: 24 }}>
          <Outlet />
        </Layout.Content>
      </Layout>
    </Layout>
  );
}
