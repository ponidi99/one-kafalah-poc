import { Alert, Card, Table, Typography } from 'antd';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { pesanError } from '../../api/client';
import { useSertifikatList } from '../../api/sertifikat';
import type { Sertifikat } from '../../api/types';
import FilterStatus, { cocok } from '../../layout/FilterStatus';
import Halaman from '../../layout/Halaman';
import { formatRupiah, formatTanggal, labelStatus, StatusTag } from '../../utils/format';

const STATUS = ['AKTIF', 'KLAIM'];

export default function SertifikatListPage() {
  const nav = useNavigate();
  const [status, setStatus] = useState<string | undefined>();
  const [cari, setCari] = useState('');
  const q = useSertifikatList();
  const data = (q.data ?? []).filter((s) => (!status || s.status === status) && cocok(cari, s.nomor, s.nama, s.nik, s.nomorPermohonan));

  return (
    <Halaman
      judul="Sertifikat Kafalah"
      deskripsi="Sertifikat yang terbit setelah IJK lunas, termasuk sertifikat migrasi. Klik baris untuk melihat detail dan PDF."
      jejak={[{ title: 'Penjaminan' }]}
    >
      <Card>
        <FilterStatus
          pilihan={STATUS.map((s) => ({ value: s, label: labelStatus(s) }))}
          value={status}
          onChange={setStatus}
          cari={{ value: cari, onChange: setCari, placeholder: 'Cari nomor, nama, NIK' }}
        />
        {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
        <Table<Sertifikat>
          rowKey="id"
          size="middle"
          sticky
          loading={q.isLoading}
          dataSource={data}
          pagination={{ pageSize: 10, hideOnSinglePage: true }}
          scroll={{ x: 'max-content' }}
          onRow={(r) => ({ onClick: () => nav(`/sertifikat/${r.id}`), className: 'okp-baris-klik' })}
          locale={{ emptyText: status || cari ? 'Tidak ada sertifikat yang cocok' : 'Belum ada sertifikat. Sertifikat terbit setelah tagihan IJK dibayar.' }}
          columns={[
            {
              title: 'Nomor Sertifikat', dataIndex: 'nomor',
              render: (v, r) => (
                <span onClick={(e) => e.stopPropagation()}>
                  <Typography.Text copyable={{ text: v, tooltips: ['Salin nomor', 'Tersalin'] }}>
                    <Link to={`/sertifikat/${r.id}`}>{v}</Link>
                  </Typography.Text>
                </span>
              ),
            },
            { title: 'Terjamin', dataIndex: 'nama' },
            { title: 'Mitra', dataIndex: 'namaMitra', render: (v) => v ?? '-' },
            { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
            { title: 'IJK', dataIndex: 'statusIjk', render: (s) => <StatusTag status={s} /> },
            { title: 'Masa Penjaminan', key: 'masa', render: (_, r) => `${formatTanggal(r.tanggalMulai)} – ${formatTanggal(r.tanggalAkhir)}` },
            { title: 'Nilai Penjaminan', dataIndex: 'nilaiPenjaminan', align: 'right', render: (v) => <b>{formatRupiah(v)}</b> },
          ]}
        />
      </Card>
    </Halaman>
  );
}
