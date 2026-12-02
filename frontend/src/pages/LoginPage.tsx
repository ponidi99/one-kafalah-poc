import { Button, Card, Radio, Space, Tag, Typography } from 'antd';
import { LoginOutlined } from '@ant-design/icons';
import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import { DUMMY_USERS, type DummyUser } from '../auth/users';
import { ROLE_APPROVER_PENJAMINAN } from '../api/penjaminan';

const KELOMPOK: DummyUser['kelompok'][] = ['Mitra', 'Penjaminan', 'Klaim', 'Konfigurasi'];

export default function LoginPage() {
  const { session, login } = useAuth();
  const nav = useNavigate();
  const location = useLocation();
  const [pilih, setPilih] = useState<string>(session?.user ?? 'maker.jkt');

  const masuk = () => {
    const u = DUMMY_USERS.find((x) => x.user === pilih)!;
    login({ user: u.user, roles: [u.role] });
    const from = (location.state as { from?: string } | null)?.from;
    const awal = u.role === 'MITRA' ? '/penjaminan/baru' : ROLE_APPROVER_PENJAMINAN.includes(u.role) ? '/persetujuan' : '/';
    nav(u.role !== 'MITRA' && from && from !== '/login' ? from : awal, { replace: true });
  };

  return (
    <div style={{ minHeight: '100vh', display: 'grid', placeItems: 'center', background: '#f0f5f3', padding: 24 }}>
      <Card style={{ width: 720, maxWidth: '100%' }}>
        <Typography.Title level={3} style={{ marginTop: 0 }}>One Kafalah – Portal</Typography.Title>
        <Typography.Paragraph type="secondary">
          POC: pilih pengguna dummy (tanpa SSO). Peran dikirim ke layanan lewat header <code>X-User</code> dan <code>X-Roles</code>.
        </Typography.Paragraph>
        <Radio.Group value={pilih} onChange={(e) => setPilih(e.target.value)} style={{ width: '100%' }}>
          <Space orientation="vertical" size="middle" style={{ width: '100%' }}>
            {KELOMPOK.map((k) => (
              <div key={k}>
                <Typography.Text strong>{k}</Typography.Text>
                <Space orientation="vertical" style={{ width: '100%', marginTop: 4 }}>
                  {DUMMY_USERS.filter((u) => u.kelompok === k).map((u) => (
                    <Radio key={u.user} value={u.user}>
                      <Typography.Text code>{u.user}</Typography.Text> <Tag>{u.role}</Tag>
                      <Typography.Text type="secondary">{u.keterangan}</Typography.Text>
                    </Radio>
                  ))}
                </Space>
              </div>
            ))}
          </Space>
        </Radio.Group>
        <Button type="primary" size="large" icon={<LoginOutlined />} block style={{ marginTop: 24 }} onClick={masuk}>
          Masuk
        </Button>
      </Card>
    </div>
  );
}
