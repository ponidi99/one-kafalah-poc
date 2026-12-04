import { InboxOutlined } from '@ant-design/icons';
import { Alert, Card, Empty, Table } from 'antd';
import { Link } from 'react-router';
import { pesanError } from '../../api/client';
import { ROLE_APPROVER_KLAIM, useTugasKlaim } from '../../api/klaim';
import type { TugasKlaim } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import { TugasBadge } from '../../brand/Brand';
import Halaman from '../../layout/Halaman';
import { WARNA } from '../../theme';
import { formatRupiah, formatWaktu, labelJabatan, NadaTag } from '../../utils/format';
import KeputusanKlaim from './KeputusanKlaim';

/** Inbox tugas klaim (pemrakarsa → pemutus) untuk role user yang login, refetch 5 detik. */
export default function InboxKlaimPage() {
  const { session } = useAuth();
  const role = session?.roles.find((r) => ROLE_APPROVER_KLAIM.includes(r));
  const q = useTugasKlaim(role);

  return (
    <Halaman
      judul="Inbox Klaim"
      deskripsi="Klaim yang menunggu keputusan Anda sesuai matriks kewenangan klaim; daftar diperbarui tiap 5 detik."
      jejak={[{ title: 'Klaim' }]}
      tag={role && <><NadaTag nada="merek">{labelJabatan(role)}</NadaTag><TugasBadge n={q.data?.length} /></>}
    >
      <Card>
        {!role ? (
          <Alert type="info" showIcon title="Peran Anda tidak memutus klaim." description="Ganti pengguna ke Pemrakarsa Klaim, Pemutus Cabang atau Pemutus Wilayah." />
        ) : (
          <>
            {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
            <Table<TugasKlaim>
              rowKey="taskId"
              size="middle"
              sticky
              loading={q.isLoading}
              dataSource={q.data ?? []}
              pagination={{ pageSize: 10, hideOnSinglePage: true }}
              locale={{ emptyText: <Empty image={<InboxOutlined style={{ fontSize: 40, color: WARNA.ikonRedup }} />} description="Tidak ada klaim menunggu keputusan Anda." /> }}
              columns={[
                { title: 'Nomor Klaim', dataIndex: 'nomorKlaim', render: (v, r) => <Link to={`/klaim/${r.klaimId}`}><b>{v}</b></Link> },
                { title: 'Level', dataIndex: 'level', width: 70, align: 'center' },
                { title: 'Jabatan', dataIndex: 'jabatan', render: labelJabatan },
                { title: 'Masuk', dataIndex: 'dibuatPada', render: formatWaktu },
                { title: 'Nilai Klaim', dataIndex: 'nilaiKlaim', align: 'right', render: (v) => <span className="okp-uang-besar" style={{ fontSize: 16 }}>{formatRupiah(v)}</span> },
                { title: 'Keputusan', key: 'aksi', align: 'right', render: (_, t) => <KeputusanKlaim tugas={t} /> },
              ]}
            />
          </>
        )}
      </Card>
    </Halaman>
  );
}
