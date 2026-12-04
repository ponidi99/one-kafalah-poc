import { CheckSquareOutlined } from '@ant-design/icons';
import { Alert, Card, Empty, Segmented, Space, Table, Typography } from 'antd';
import { useState } from 'react';
import { pesanError } from '../../api/client';
import { ROLE_APPROVER_KONFIG, useDrafts } from '../../api/konfigurasi';
import { usePksList } from '../../api/penjaminan';
import type { DraftView, TipeKonfigurasi } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import { TugasBadge } from '../../brand/Brand';
import DiffKonfigurasi from '../../components/konfigurasi/DiffKonfigurasi';
import DraftKartu from '../../components/konfigurasi/DraftKartu';
import FilterStatus from '../../layout/FilterStatus';
import Halaman from '../../layout/Halaman';
import { WARNA } from '../../theme';
import { formatWaktu, labelStatus, NadaTag, StatusTag } from '../../utils/format';

const LABEL_TIPE: Record<TipeKonfigurasi, string> = { PKS: 'PKS', MATRIKS: 'Matriks', KONEKSI: 'Koneksi' };

/** Referensi draft yang mudah dibaca: pksId → nomor PKS, proses matriks, kode koneksi. */
function useNamaReferensi() {
  const pks = usePksList().data ?? [];
  return (d: Pick<DraftView, 'tipe' | 'referensi'>) =>
    d.tipe === 'PKS' ? pks.find((p) => String(p.id) === d.referensi)?.nomorPks ?? `PKS #${d.referensi}` : d.referensi;
}

export default function PersetujuanKonfigurasiPage() {
  const approver = useAuth().hasRole(ROLE_APPROVER_KONFIG);
  const [tampil, setTampil] = useState<'menunggu' | 'riwayat'>('menunggu');
  const menunggu = useDrafts({ status: 'MENUNGGU_PERSETUJUAN' });
  const nama = useNamaReferensi();

  return (
    <Halaman
      judul="Persetujuan Konfigurasi"
      deskripsi="Draft PKS, matriks dan koneksi yang menunggu keputusan. Bandingkan sebelum/sesudah lalu setujui atau tolak (maker-checker)."
      jejak={[{ title: 'Konfigurasi' }]}
      tag={<TugasBadge n={menunggu.data?.length} />}
      aksi={
        <Segmented
          value={tampil}
          onChange={(v) => setTampil(v as typeof tampil)}
          options={[{ value: 'menunggu', label: `Menunggu (${menunggu.data?.length ?? 0})` }, { value: 'riwayat', label: 'Semua draft' }]}
        />
      }
    >
      {!approver && tampil === 'menunggu' && (
        <Alert type="info" showIcon title="Hanya Approver Konfigurasi yang dapat memutus draft." description="Ganti pengguna ke approver.konfig untuk menyetujui; pembuat draft tidak dapat menyetujui draftnya sendiri." />
      )}
      {tampil === 'menunggu' ? (
        <>
          {menunggu.isError && <Alert type="error" showIcon title={pesanError(menunggu.error)} />}
          {menunggu.data?.length === 0 && (
            <Card>
              <Empty image={<CheckSquareOutlined style={{ fontSize: 40, color: WARNA.ikonRedup }} />} description="Tidak ada draft yang menunggu persetujuan." />
            </Card>
          )}
          {(menunggu.data ?? []).map((d) => <DraftKartu key={d.id} draft={d} referensi={nama(d)} tampilTipe />)}
        </>
      ) : (
        <RiwayatDraft nama={nama} />
      )}
    </Halaman>
  );
}

function RiwayatDraft({ nama }: { nama: (d: DraftView) => string }) {
  const [status, setStatus] = useState<string | undefined>();
  const q = useDrafts();
  const data = (q.data ?? []).filter((d) => !status || d.status === status);
  return (
    <Card>
      <FilterStatus
        pilihan={['DRAFT', 'MENUNGGU_PERSETUJUAN', 'DISETUJUI', 'DITOLAK'].map((s) => ({ value: s, label: labelStatus(s) }))}
        value={status}
        onChange={setStatus}
      />
      {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
      <Table<DraftView>
        rowKey="id"
        size="middle"
        sticky
        loading={q.isLoading}
        dataSource={data}
        pagination={{ pageSize: 10, hideOnSinglePage: true }}
        locale={{ emptyText: 'Belum ada draft konfigurasi' }}
        expandable={{ expandedRowRender: (d) => <DiffKonfigurasi draft={d} />, expandRowByClick: true }}
        columns={[
          { title: 'Draft', dataIndex: 'id', width: 80, render: (v) => `#${v}` },
          { title: 'Jenis', dataIndex: 'tipe', render: (t: TipeKonfigurasi) => <NadaTag nada="netral">{LABEL_TIPE[t] ?? t}</NadaTag> },
          { title: 'Referensi', key: 'ref', render: (_, d) => <b>{nama(d)}</b> },
          { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
          { title: 'Dibuat', key: 'dibuat', render: (_, d) => <Space orientation="vertical" size={0}><span>{d.dibuatOleh}</span><Typography.Text type="secondary">{formatWaktu(d.dibuatPada)}</Typography.Text></Space> },
          { title: 'Diputus', key: 'diputus', render: (_, d) => (d.diputusOleh ? <Space orientation="vertical" size={0}><span>{d.diputusOleh}</span><Typography.Text type="secondary">{formatWaktu(d.diputusPada)}</Typography.Text></Space> : '-') },
          { title: 'Catatan', dataIndex: 'catatan', ellipsis: true, render: (v) => v ?? '-' },
        ]}
      />
    </Card>
  );
}
