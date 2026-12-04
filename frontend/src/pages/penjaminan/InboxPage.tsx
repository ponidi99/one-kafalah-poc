import { InboxOutlined } from '@ant-design/icons';
import { Alert, Card, Empty, Table } from 'antd';
import { Link } from 'react-router';
import { pesanError } from '../../api/client';
import { ROLE_APPROVER_PENJAMINAN, useTugas } from '../../api/penjaminan';
import type { TugasPenjaminan } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import { TugasBadge } from '../../brand/Brand';
import Halaman from '../../layout/Halaman';
import { WARNA } from '../../theme';
import { formatRupiah, formatWaktu, labelJabatan, NadaTag } from '../../utils/format';
import KeputusanTugas from './KeputusanTugas';

/** Inbox tugas persetujuan penjaminan untuk role user yang login (refetch 5 detik). */
export default function InboxPage() {
  const { session } = useAuth();
  const role = session?.roles.find((r) => ROLE_APPROVER_PENJAMINAN.includes(r));
  const q = useTugas(role);

  return (
    <Halaman
      judul="Inbox Persetujuan"
      deskripsi="Permohonan CBC yang menunggu keputusan Anda. Setujui atau tolak (alasan wajib); daftar diperbarui tiap 5 detik."
      jejak={[{ title: 'Penjaminan' }]}
      tag={role && <><NadaTag nada="merek">{labelJabatan(role)}</NadaTag><TugasBadge n={q.data?.length} /></>}
    >
      <Card>
        {!role ? (
          <Alert type="info" showIcon title="Peran Anda tidak memutus persetujuan penjaminan." description="Ganti pengguna ke Checker, Kepala Cabang, Kepala Wilayah atau Direksi." />
        ) : (
          <>
            {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
            <Table<TugasPenjaminan>
              rowKey="taskId"
              size="middle"
              sticky
              loading={q.isLoading}
              dataSource={q.data ?? []}
              pagination={{ pageSize: 10, hideOnSinglePage: true }}
              locale={{ emptyText: <Empty image={<InboxOutlined style={{ fontSize: 40, color: WARNA.ikonRedup }} />} description="Tidak ada tugas menunggu. Semua permohonan sudah diputus." /> }}
              columns={[
                { title: 'Nomor Permohonan', dataIndex: 'nomorPermohonan', render: (v, r) => <Link to={`/penjaminan/${r.permohonanId}`}><b>{v}</b></Link> },
                { title: 'Level', dataIndex: 'level', width: 70, align: 'center' },
                { title: 'Jabatan', dataIndex: 'jabatan', render: labelJabatan },
                { title: 'Masuk', dataIndex: 'dibuatPada', render: formatWaktu },
                { title: 'Nilai Penjaminan', dataIndex: 'nilaiPenjaminan', align: 'right', render: (v) => <span className="okp-uang-besar" style={{ fontSize: 16 }}>{formatRupiah(v)}</span> },
                { title: 'Keputusan', key: 'aksi', align: 'right', render: (_, t) => <KeputusanTugas tugas={t} /> },
              ]}
            />
          </>
        )}
      </Card>
    </Halaman>
  );
}
