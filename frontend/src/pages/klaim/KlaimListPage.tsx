import { PlusOutlined } from '@ant-design/icons';
import { Alert, Button, Card, Table } from 'antd';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { pesanError } from '../../api/client';
import { useKlaimList } from '../../api/klaim';
import type { Klaim } from '../../api/types';
import FilterStatus, { cocok } from '../../layout/FilterStatus';
import Halaman from '../../layout/Halaman';
import { formatRupiah, formatWaktu, labelStatus, StatusTag } from '../../utils/format';

const STATUS = ['MENUNGGU_PERSETUJUAN', 'DISETUJUI', 'DITOLAK', 'DITOLAK_SISTEM'];

export default function KlaimListPage() {
  const nav = useNavigate();
  const [status, setStatus] = useState<string | undefined>();
  const [cari, setCari] = useState('');
  const q = useKlaimList();
  const data = (q.data ?? []).filter((k) => (!status || k.status === status) && cocok(cari, k.nomor, k.nomorSertifikat, k.nomorSk));

  return (
    <Halaman
      judul="Daftar Klaim"
      deskripsi="Klaim atas sertifikat Kafalah beserta hasil validasi dan keputusan pemrakarsa–pemutus; klik baris untuk detail dan SK Klaim."
      jejak={[{ title: 'Klaim' }]}
      aksi={<Link to="/klaim/baru"><Button type="primary" icon={<PlusOutlined />}>Klaim Baru</Button></Link>}
    >
      <Card>
        <FilterStatus
          pilihan={STATUS.map((s) => ({ value: s, label: labelStatus(s) }))}
          value={status}
          onChange={setStatus}
          cari={{ value: cari, onChange: setCari, placeholder: 'Cari nomor klaim, sertifikat, SK' }}
        />
        {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
        <Table<Klaim>
          rowKey="id"
          size="middle"
          sticky
          loading={q.isLoading}
          dataSource={data}
          pagination={{ pageSize: 10, hideOnSinglePage: true }}
          scroll={{ x: 'max-content' }}
          onRow={(r) => ({ onClick: () => nav(`/klaim/${r.id}`), className: 'okp-baris-klik' })}
          locale={{ emptyText: status || cari ? 'Tidak ada klaim yang cocok' : 'Belum ada klaim. Ajukan klaim baru.' }}
          columns={[
            { title: 'Nomor Klaim', dataIndex: 'nomor', render: (v, r) => <Link to={`/klaim/${r.id}`}>{v}</Link> },
            { title: 'Sertifikat', dataIndex: 'nomorSertifikat' },
            { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
            { title: 'Nomor SK', dataIndex: 'nomorSk', render: (v) => v ?? '-' },
            { title: 'Diajukan', dataIndex: 'dibuatPada', render: formatWaktu },
            { title: 'Nilai Diajukan', dataIndex: 'nilaiDiajukan', align: 'right', render: formatRupiah },
            { title: 'Nilai Disetujui', dataIndex: 'nilaiDisetujui', align: 'right', render: (v) => <b>{formatRupiah(v)}</b> },
          ]}
        />
      </Card>
    </Halaman>
  );
}
