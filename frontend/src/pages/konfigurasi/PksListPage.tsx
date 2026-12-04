import { Alert, Card, Table } from 'antd';
import { Link, useNavigate } from 'react-router';
import { pesanError } from '../../api/client';
import { useDrafts } from '../../api/konfigurasi';
import { usePksList } from '../../api/penjaminan';
import type { PksRingkas } from '../../api/types';
import Halaman from '../../layout/Halaman';
import { formatTanggal, NadaTag } from '../../utils/format';

export default function PksListPage() {
  const nav = useNavigate();
  const q = usePksList();
  const drafts = useDrafts({ tipe: 'PKS' });
  const terbuka = (id: number) =>
    (drafts.data ?? []).filter((d) => d.referensi === String(id) && (d.status === 'DRAFT' || d.status === 'MENUNGGU_PERSETUJUAN'));

  return (
    <Halaman
      judul="Parameter PKS"
      deskripsi="Parameter PKS berversi. Perubahan dibuat sebagai draft lalu disetujui approver (maker-checker) – berlaku tanpa ubah kode."
      jejak={[{ title: 'Konfigurasi' }]}
    >
      <Card>
        {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
        <Table<PksRingkas>
          rowKey="id"
          size="middle"
          sticky
          loading={q.isLoading}
          dataSource={q.data ?? []}
          pagination={false}
          onRow={(r) => ({ onClick: () => nav(`/konfigurasi/pks/${r.id}`), className: 'okp-baris-klik' })}
          locale={{ emptyText: 'Belum ada PKS' }}
          columns={[
            { title: 'Nomor PKS', dataIndex: 'nomorPks', render: (v, r) => <Link to={`/konfigurasi/pks/${r.id}`}><b>{v}</b></Link> },
            { title: 'Mitra', dataIndex: 'namaMitra' },
            { title: 'Produk', render: (_, r) => `${r.kodeProduk} – ${r.namaProduk}` },
            { title: 'Masa Berlaku', render: (_, r) => `${formatTanggal(r.tanggalAwal)} – ${formatTanggal(r.tanggalAkhir)}` },
            { title: 'Versi Aktif', dataIndex: 'versiAktif', render: (v, r) => (v ? <NadaTag nada="sukses">v{v} · sejak {formatTanggal(r.berlakuMulai)}</NadaTag> : '-') },
            {
              title: 'Draft', key: 'draft',
              render: (_, r) => {
                const t = terbuka(r.id);
                if (!t.length) return '-';
                const menunggu = t.filter((d) => d.status === 'MENUNGGU_PERSETUJUAN').length;
                return <NadaTag nada={menunggu ? 'info' : 'netral'}>{menunggu ? `${menunggu} menunggu persetujuan` : `${t.length} draft`}</NadaTag>;
              },
            },
          ]}
        />
      </Card>
    </Halaman>
  );
}
