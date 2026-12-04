import { PlusOutlined } from '@ant-design/icons';
import { Alert, Button, Card, Table } from 'antd';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { pesanError } from '../../api/client';
import { usePermohonanList } from '../../api/penjaminan';
import type { Permohonan } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import FilterStatus, { cocok } from '../../layout/FilterStatus';
import Halaman from '../../layout/Halaman';
import { formatRupiah, formatWaktu, JenisTag, labelStatus, StatusTag } from '../../utils/format';

const STATUS = ['MENUNGGU_PERSETUJUAN', 'DISETUJUI', 'DITOLAK', 'DITOLAK_SISTEM'];

export default function PermohonanListPage() {
  const [status, setStatus] = useState<string | undefined>();
  const [cari, setCari] = useState('');
  const q = usePermohonanList(status);
  const nav = useNavigate();
  const mitra = useAuth().hasRole('MITRA');
  const data = (q.data ?? []).filter((p) => cocok(cari, p.nomor, p.namaTerjamin, p.nik, p.cif));

  return (
    <Halaman
      judul="Daftar Permohonan"
      deskripsi="Semua permohonan penjaminan beserta status persetujuannya; klik baris untuk melihat detail."
      jejak={mitra ? undefined : [{ title: 'Penjaminan' }]}
      aksi={<Link to="/penjaminan/baru"><Button type="primary" icon={<PlusOutlined />}>Permohonan Baru</Button></Link>}
    >
      <Card>
        <FilterStatus
          pilihan={STATUS.map((s) => ({ value: s, label: labelStatus(s) }))}
          value={status}
          onChange={setStatus}
          cari={{ value: cari, onChange: setCari, placeholder: 'Cari nomor, nama, NIK, CIF' }}
        />
        {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
        <Table<Permohonan>
          rowKey="id"
          size="middle"
          sticky
          loading={q.isLoading}
          dataSource={data}
          pagination={{ pageSize: 10, hideOnSinglePage: true }}
          locale={{ emptyText: status || cari ? 'Tidak ada permohonan yang cocok' : 'Belum ada permohonan. Buat permohonan baru.' }}
          onRow={(r) => ({ onClick: () => nav(`/penjaminan/${r.id}`), className: 'okp-baris-klik' })}
          scroll={{ x: 960 }}
          columns={[
            { title: 'Nomor', dataIndex: 'nomor', render: (v, r) => <Link to={`/penjaminan/${r.id}`}>{v}</Link> },
            { title: 'Terjamin', dataIndex: 'namaTerjamin', render: (v) => v ?? '-' },
            { title: 'Jenis', dataIndex: 'jenis', render: (v) => <JenisTag jenis={v} /> },
            { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
            { title: 'Diajukan', dataIndex: 'dibuatPada', render: formatWaktu },
            { title: 'Plafond', dataIndex: 'plafond', align: 'right', render: formatRupiah },
            { title: 'Nilai Penjaminan', dataIndex: 'nilaiPenjaminan', align: 'right', render: (v) => <b>{formatRupiah(v)}</b> },
            { title: 'IJK', dataIndex: 'ijk', align: 'right', render: formatRupiah },
          ]}
        />
      </Card>
    </Halaman>
  );
}
