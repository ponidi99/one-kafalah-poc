import { PlusOutlined } from '@ant-design/icons';
import { Alert, Button, Card, Select, Space, Table, Typography } from 'antd';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { pesanError } from '../../api/client';
import { usePermohonanList } from '../../api/penjaminan';
import type { Permohonan } from '../../api/types';
import { formatRupiah, formatWaktu, JenisTag, StatusTag } from '../../utils/format';

const STATUS = ['MENUNGGU_PERSETUJUAN', 'DISETUJUI', 'DITOLAK', 'DITOLAK_SISTEM'];

export default function PermohonanListPage() {
  const [status, setStatus] = useState<string | undefined>();
  const q = usePermohonanList(status);
  const nav = useNavigate();

  return (
    <Card
      title={<Typography.Title level={4} style={{ margin: 0 }}>Daftar Permohonan</Typography.Title>}
      extra={
        <Space wrap>
          <Select
            allowClear
            placeholder="Semua status"
            style={{ width: 230 }}
            value={status}
            onChange={setStatus}
            options={STATUS.map((s) => ({ value: s, label: <StatusTag status={s} /> }))}
          />
          <Link to="/penjaminan/baru"><Button type="primary" icon={<PlusOutlined />}>Permohonan Baru</Button></Link>
        </Space>
      }
    >
      {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
      <Table<Permohonan>
        rowKey="id"
        size="middle"
        loading={q.isLoading}
        dataSource={q.data ?? []}
        pagination={{ pageSize: 10, hideOnSinglePage: true }}
        locale={{ emptyText: 'Belum ada permohonan' }}
        onRow={(r) => ({ onClick: () => nav(`/penjaminan/${r.id}`), style: { cursor: 'pointer' } })}
        scroll={{ x: 900 }}
        columns={[
          { title: 'Nomor', dataIndex: 'nomor', render: (v, r) => <Link to={`/penjaminan/${r.id}`}>{v}</Link> },
          { title: 'Diajukan', dataIndex: 'dibuatPada', render: formatWaktu },
          { title: 'Terjamin', dataIndex: 'namaTerjamin', render: (v) => v ?? '-' },
          { title: 'Jenis', dataIndex: 'jenis', render: (v) => <JenisTag jenis={v} /> },
          { title: 'Plafond', dataIndex: 'plafond', align: 'right', render: formatRupiah },
          { title: 'Nilai Penjaminan', dataIndex: 'nilaiPenjaminan', align: 'right', render: formatRupiah },
          { title: 'IJK', dataIndex: 'ijk', align: 'right', render: formatRupiah },
          { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
        ]}
      />
    </Card>
  );
}
