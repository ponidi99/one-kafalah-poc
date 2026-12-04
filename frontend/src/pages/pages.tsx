// Dashboard ringkas dan halaman 404.
import { Button, Card, Col, Result, Row, Statistic } from 'antd';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router';
import { klaim, originasi, sertifikat } from '../api/client';
import type { Klaim, Permohonan, TagihanIjk } from '../api/types';
import { formatRupiah } from '../utils/format';
import Halaman from '../layout/Halaman';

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

export function NotFoundPage() {
  const nav = useNavigate();
  return (
    <Result status="404" title="Halaman tidak ditemukan" extra={<Button type="primary" onClick={() => nav('/')}>Kembali ke Dashboard</Button>} />
  );
}
