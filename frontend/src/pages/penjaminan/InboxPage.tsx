import { Alert, Badge, Card, Space, Table, Typography } from 'antd';
import { Link } from 'react-router';
import { pesanError } from '../../api/client';
import { ROLE_APPROVER_PENJAMINAN, useTugas } from '../../api/penjaminan';
import type { TugasPenjaminan } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import { WARNA } from '../../theme';
import { formatRupiah, formatWaktu, NadaTag } from '../../utils/format';
import KeputusanTugas from './KeputusanTugas';

/** Inbox tugas persetujuan penjaminan untuk role user yang login (refetch 5 detik). */
export default function InboxPage() {
  const { session } = useAuth();
  const role = session?.roles.find((r) => ROLE_APPROVER_PENJAMINAN.includes(r));
  const q = useTugas(role);

  return (
    <Card
      title={
        <Space>
          <Typography.Title level={4} style={{ margin: 0 }}>Inbox Persetujuan</Typography.Title>
          {role && <NadaTag nada="merek">{role.replaceAll('_', ' ')}</NadaTag>}
          {!!q.data?.length && <Badge count={q.data.length} color={WARNA.merah} />}
        </Space>
      }
    >
      {!role ? (
        <Alert type="info" showIcon title="Role Anda tidak memutus persetujuan penjaminan." description="Masuk sebagai checker.jkt, kacab.jkt, kawil.jabar atau direksi." />
      ) : (
        <>
          {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
          <Table<TugasPenjaminan>
            rowKey="taskId"
            size="middle"
            loading={q.isLoading}
            dataSource={q.data ?? []}
            pagination={{ pageSize: 10, hideOnSinglePage: true }}
            locale={{ emptyText: 'Tidak ada tugas menunggu' }}
            columns={[
              { title: 'Nomor Permohonan', dataIndex: 'nomorPermohonan', render: (v, r) => <Link to={`/penjaminan/${r.permohonanId}`}>{v}</Link> },
              { title: 'Level', dataIndex: 'level', width: 70, align: 'center' },
              { title: 'Jabatan', dataIndex: 'jabatan', render: (v: string) => v.replaceAll('_', ' ') },
              { title: 'Nilai Penjaminan', dataIndex: 'nilaiPenjaminan', align: 'right', render: formatRupiah },
              { title: 'Masuk', dataIndex: 'dibuatPada', render: formatWaktu },
              { title: 'Keputusan', key: 'aksi', render: (_, t) => <KeputusanTugas tugas={t} size="small" /> },
            ]}
          />
        </>
      )}
    </Card>
  );
}
