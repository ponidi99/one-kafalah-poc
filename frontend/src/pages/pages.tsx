// Halaman kerangka C1: setiap menu sudah memanggil API lewat TanStack Query (MSW atau backend asli).
import { Button, Card, Col, Result, Row, Space, Statistic, Tag, Typography } from 'antd';
import { useQuery } from '@tanstack/react-query';
import { Link, useNavigate } from 'react-router';
import { klaim, originasi, sertifikat } from '../api/client';
import type {
  AuditTrail, IntegrationLog, Klaim, Koneksi, MatriksBaris, OutboxEvent, Permohonan, Pks, TagihanIjk,
} from '../api/types';
import { formatPersen, formatRupiah, formatTanggal, formatWaktu, StatusTag } from '../utils/format';
import DataTablePage from './DataTablePage';

export function DashboardPage() {
  const permohonan = useQuery({ queryKey: ['permohonan'], queryFn: () => originasi.get<Permohonan[]>('/permohonan') });
  const tagihan = useQuery({ queryKey: ['tagihan-ijk'], queryFn: () => sertifikat.get<TagihanIjk[]>('/tagihan-ijk') });
  const klaimQ = useQuery({ queryKey: ['klaim'], queryFn: () => klaim.get<Klaim[]>('/klaim') });
  const list = permohonan.data ?? [];
  const totalNilai = list.filter((p) => p.status === 'DISETUJUI').reduce((s, p) => s + p.nilaiPenjaminan, 0);
  return (
    <Space orientation="vertical" size="large" style={{ width: '100%' }}>
      <Typography.Title level={3} style={{ margin: 0 }}>Dashboard</Typography.Title>
      <Row gutter={[16, 16]}>
        <Col xs={24} md={6}><Card><Statistic title="Permohonan" value={list.length} loading={permohonan.isLoading} /></Card></Col>
        <Col xs={24} md={6}><Card><Statistic title="Menunggu Persetujuan" value={list.filter((p) => p.status === 'MENUNGGU_PERSETUJUAN').length} /></Card></Col>
        <Col xs={24} md={6}><Card><Statistic title="Tagihan IJK Belum Bayar" value={(tagihan.data ?? []).filter((t) => t.status === 'BELUM_BAYAR').length} loading={tagihan.isLoading} /></Card></Col>
        <Col xs={24} md={6}><Card><Statistic title="Klaim" value={(klaimQ.data ?? []).length} loading={klaimQ.isLoading} /></Card></Col>
      </Row>
      <Card><Statistic title="Total Nilai Penjaminan Disetujui" value={totalNilai} formatter={(v) => formatRupiah(Number(v))} /></Card>
    </Space>
  );
}

export function PermohonanListPage() {
  return (
    <DataTablePage<Permohonan>
      judul="Daftar Permohonan"
      queryKey={['permohonan']}
      queryFn={() => originasi.get('/permohonan')}
      rowKey="id"
      extra={<Link to="/penjaminan/baru"><Button type="primary">Permohonan Baru</Button></Link>}
      columns={[
        { title: 'Nomor', dataIndex: 'nomor' },
        { title: 'Terjamin', dataIndex: 'namaTerjamin' },
        { title: 'Jenis', dataIndex: 'jenis', render: (v) => v ?? '-' },
        { title: 'Nilai Penjaminan', dataIndex: 'nilaiPenjaminan', align: 'right', render: formatRupiah },
        { title: 'IJK', dataIndex: 'ijk', align: 'right', render: formatRupiah },
        { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
      ]}
    />
  );
}

export function PermohonanBaruPage() {
  return (
    <Card title="Permohonan Baru">
      <Typography.Paragraph type="secondary">
        Form permohonan dengan preview IJK dibangun pada tahap C2.
      </Typography.Paragraph>
    </Card>
  );
}

export function KlaimPage() {
  return (
    <DataTablePage<Klaim>
      judul="Klaim"
      queryKey={['klaim']}
      queryFn={() => klaim.get('/klaim')}
      rowKey="id"
      columns={[
        { title: 'Nomor', dataIndex: 'nomor' },
        { title: 'Sertifikat', dataIndex: 'nomorSertifikat' },
        { title: 'Nilai Disetujui', dataIndex: 'nilaiDisetujui', align: 'right', render: formatRupiah },
        { title: 'Nomor SK', dataIndex: 'nomorSk', render: (v) => v ?? '-' },
        { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
      ]}
    />
  );
}

export function PksPage() {
  return (
    <DataTablePage<Pks>
      judul="Konfigurasi PKS"
      keterangan="Parameter PKS berversi; perubahan melalui draft → persetujuan (maker-checker)."
      queryKey={['pks']}
      queryFn={() => originasi.get('/pks')}
      rowKey="id"
      columns={[
        { title: 'Kode', dataIndex: 'kode' },
        { title: 'Mitra', dataIndex: 'mitra' },
        { title: 'Produk', dataIndex: 'produk' },
        { title: 'Versi Aktif', render: (_, r) => r.versiAktif?.versi ?? '-' },
        { title: 'Berlaku Mulai', render: (_, r) => formatTanggal(r.versiAktif?.berlakuMulai) },
        { title: 'Jenis', render: (_, r) => ((r.versiAktif?.params.jenisPengajuan as string[]) ?? []).map((j) => <Tag key={j}>{j}</Tag>) },
        { title: 'Batas CAC', align: 'right', render: (_, r) => formatRupiah(Number(r.versiAktif?.params.batasPlafonCac)) },
        { title: 'Tarif IJK', align: 'right', render: (_, r) => formatPersen(Number(r.versiAktif?.params.tarifIjkPerTahun)) },
      ]}
    />
  );
}

export function MatriksPage() {
  return (
    <DataTablePage<MatriksBaris>
      judul="Matriks Kewenangan"
      keterangan="Level dibutuhkan = semua baris dengan nilai minimum < nilai penjaminan / klaim."
      queryKey={['matriks']}
      queryFn={() => originasi.get('/matriks')}
      rowKey={(r) => `${r.proses}-${r.level}`}
      columns={[
        { title: 'Proses', dataIndex: 'proses' },
        { title: 'Level', dataIndex: 'level' },
        { title: 'Jabatan', dataIndex: 'jabatan' },
        { title: 'Nilai Minimum (>)', dataIndex: 'nilaiMin', align: 'right', render: formatRupiah },
      ]}
    />
  );
}

export function KoneksiPage() {
  return (
    <DataTablePage<Koneksi>
      judul="Connection Registry"
      keterangan="Endpoint integrasi dan koneksi basis data yang dipakai saat runtime – berubah tanpa restart."
      queryKey={['koneksi']}
      queryFn={() => originasi.get('/koneksi')}
      rowKey="kode"
      columns={[
        { title: 'Kode', dataIndex: 'kode' },
        { title: 'Nama', dataIndex: 'nama' },
        { title: 'Tipe', dataIndex: 'tipe', render: (v) => <Tag>{v}</Tag> },
        { title: 'URL / Target', dataIndex: 'url', render: (v) => <Typography.Text code>{v}</Typography.Text> },
        { title: 'Versi', dataIndex: 'versi' },
        { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
      ]}
    />
  );
}

export function AuditPage() {
  return (
    <DataTablePage<AuditTrail>
      judul="Audit Trail"
      queryKey={['audit']}
      queryFn={() => originasi.get('/audit')}
      rowKey="id"
      columns={[
        { title: 'Waktu', dataIndex: 'waktu', render: formatWaktu },
        { title: 'Entitas', dataIndex: 'entitas' },
        { title: 'ID', dataIndex: 'entitasId' },
        { title: 'Aksi', dataIndex: 'aksi' },
        { title: 'Pengguna', dataIndex: 'user' },
      ]}
    />
  );
}

export function IntegrasiPage() {
  return (
    <DataTablePage<IntegrationLog>
      judul="Log Integrasi"
      queryKey={['integration-log']}
      queryFn={() => originasi.get('/integration-log')}
      rowKey="id"
      refetchInterval={5000}
      columns={[
        { title: 'Waktu', dataIndex: 'waktu', render: formatWaktu },
        { title: 'Kode', dataIndex: 'kode' },
        { title: 'Endpoint', dataIndex: 'endpoint', render: (v) => <Typography.Text code>{v}</Typography.Text> },
        { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
        { title: 'Latensi', dataIndex: 'latencyMs', align: 'right', render: (v) => `${v} ms` },
      ]}
    />
  );
}

export function EventFahPage() {
  const fetchAll = async () => {
    const [s, k] = await Promise.allSettled([
      sertifikat.get<OutboxEvent[]>('/outbox'),
      klaim.get<OutboxEvent[]>('/outbox'),
    ]);
    const rows = [s, k].flatMap((r) => (r.status === 'fulfilled' && Array.isArray(r.value) ? r.value : []));
    if (s.status === 'rejected' && k.status === 'rejected') throw s.reason;
    return rows.sort((a, b) => b.occurredAt.localeCompare(a.occurredAt));
  };
  return (
    <DataTablePage<OutboxEvent>
      judul="Event FAH"
      keterangan="Event yang sudah dipublikasikan ke Kafka (dari tabel outbox sertifikat-ijk dan klaim)."
      queryKey={['outbox']}
      queryFn={fetchAll}
      rowKey="eventId"
      refetchInterval={5000}
      columns={[
        { title: 'Waktu', dataIndex: 'occurredAt', render: formatWaktu },
        { title: 'Topic', dataIndex: 'topic', render: (v) => <Tag color="geekblue">{v}</Tag> },
        { title: 'Event', dataIndex: 'eventType' },
        { title: 'Jenis Transaksi', render: (_, r) => String(r.data?.jenisTransaksi ?? '-') },
        { title: 'Referensi', render: (_, r) => String(r.data?.referensi ?? r.data?.nomorSertifikat ?? '-') },
        { title: 'Sumber', dataIndex: 'source' },
      ]}
    />
  );
}

export function NotFoundPage() {
  const nav = useNavigate();
  return (
    <Result status="404" title="Halaman tidak ditemukan" extra={<Button type="primary" onClick={() => nav('/')}>Kembali ke Dashboard</Button>} />
  );
}
