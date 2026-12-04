// Halaman kerangka C1: setiap menu sudah memanggil API lewat TanStack Query (MSW atau backend asli).
import { Button, Card, Col, Result, Row, Statistic, Tag, Typography } from 'antd';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router';
import { klaim, originasi, sertifikat } from '../api/client';
import type {
  AuditTrail, IntegrationLog, Klaim, Koneksi, MatriksBaris, OutboxEvent, Permohonan, PksRingkas, TagihanIjk,
} from '../api/types';
import { formatRupiah, formatTanggal, formatWaktu, NadaTag, StatusTag } from '../utils/format';
import Halaman from '../layout/Halaman';
import DataTablePage from './DataTablePage';

export function DashboardPage() {
  const permohonan = useQuery({ queryKey: ['permohonan', 'list', ''], queryFn: () => originasi.get<Permohonan[]>('/permohonan') });
  const tagihan = useQuery({ queryKey: ['tagihan-ijk'], queryFn: () => sertifikat.get<TagihanIjk[]>('/tagihan-ijk') });
  const klaimQ = useQuery({ queryKey: ['klaim'], queryFn: () => klaim.get<Klaim[]>('/klaim') });
  const list = permohonan.data ?? [];
  const totalNilai = list.filter((p) => p.status === 'DISETUJUI').reduce((s, p) => s + p.nilaiPenjaminan, 0);
  return (
    <Halaman judul="Dashboard" deskripsi="Ringkasan permohonan, tagihan IJK dan klaim (data dummy POC).">
      <Row gutter={[16, 16]}>
        <Col xs={24} md={6}><Card><Statistic title="Permohonan" value={list.length} loading={permohonan.isLoading} /></Card></Col>
        <Col xs={24} md={6}><Card><Statistic title="Menunggu Persetujuan" value={list.filter((p) => p.status === 'MENUNGGU_PERSETUJUAN').length} /></Card></Col>
        <Col xs={24} md={6}><Card><Statistic title="Tagihan IJK Belum Bayar" value={(tagihan.data ?? []).filter((t) => t.status === 'BELUM_BAYAR').length} loading={tagihan.isLoading} /></Card></Col>
        <Col xs={24} md={6}><Card><Statistic title="Klaim" value={(klaimQ.data ?? []).length} loading={klaimQ.isLoading} /></Card></Col>
      </Row>
      <Card><Statistic title="Total Nilai Penjaminan Disetujui" value={totalNilai} formatter={(v) => <span className="okp-uang-besar">{formatRupiah(Number(v))}</span>} /></Card>
    </Halaman>
  );
}

export function KlaimPage() {
  return (
    <DataTablePage<Klaim>
      judul="Daftar Klaim"
      grup="Klaim"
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
    <DataTablePage<PksRingkas>
      judul="Konfigurasi PKS"
      grup="Konfigurasi"
      keterangan="Parameter PKS berversi; perubahan melalui draft → persetujuan (maker-checker)."
      queryKey={['pks']}
      queryFn={() => originasi.get('/pks')}
      rowKey="id"
      columns={[
        { title: 'Nomor PKS', dataIndex: 'nomorPks' },
        { title: 'Mitra', dataIndex: 'namaMitra' },
        { title: 'Produk', render: (_, r) => `${r.kodeProduk} – ${r.namaProduk}` },
        { title: 'Masa Berlaku', render: (_, r) => `${formatTanggal(r.tanggalAwal)} s.d. ${formatTanggal(r.tanggalAkhir)}` },
        { title: 'Versi Aktif', dataIndex: 'versiAktif', render: (v) => (v ? <NadaTag nada="sukses">v{v}</NadaTag> : '-') },
        { title: 'Berlaku Mulai', dataIndex: 'berlakuMulai', render: formatTanggal },
      ]}
    />
  );
}

export function MatriksPage() {
  const fetchAll = async () => {
    const [a, b] = await Promise.all([
      originasi.get<MatriksBaris[]>('/matriks', { proses: 'PENJAMINAN' }),
      originasi.get<MatriksBaris[]>('/matriks', { proses: 'KLAIM' }),
    ]);
    return [...a, ...b];
  };
  return (
    <DataTablePage<MatriksBaris>
      judul="Matriks Kewenangan"
      grup="Konfigurasi"
      keterangan="Level dibutuhkan = semua baris dengan nilai minimum < nilai penjaminan / klaim."
      queryKey={['matriks']}
      queryFn={fetchAll}
      rowKey={(r) => `${r.proses}-${r.level}`}
      columns={[
        { title: 'Proses', dataIndex: 'proses' },
        { title: 'Versi', dataIndex: 'versi' },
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
      grup="Konfigurasi"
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
      grup="Monitor"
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
      grup="Monitor"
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
      grup="Monitor"
      keterangan="Event yang sudah dipublikasikan ke Kafka (dari tabel outbox sertifikat-ijk dan klaim)."
      queryKey={['outbox']}
      queryFn={fetchAll}
      rowKey="eventId"
      refetchInterval={5000}
      columns={[
        { title: 'Waktu', dataIndex: 'occurredAt', render: formatWaktu },
        { title: 'Topic', dataIndex: 'topic', render: (v) => <NadaTag nada="netral">{v}</NadaTag> },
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
