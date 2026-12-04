import { ClockCircleOutlined } from '@ant-design/icons';
import { Alert, Button, Card, Col, Descriptions, Result, Row, Skeleton, Space, Statistic, Timeline, Typography } from 'antd';
import { useNavigate, useParams } from 'react-router';
import { pesanError } from '../../api/client';
import { pdfSkKlaim, ROLE_APPROVER_KLAIM, useKlaim, useTugasKlaim } from '../../api/klaim';
import type { Klaim } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import PdfViewer, { namaPdf } from '../../components/PdfViewer';
import Halaman from '../../layout/Halaman';
import { NADA } from '../../theme';
import { formatRupiah, formatTanggal, formatWaktu, labelJabatan, StatusTag } from '../../utils/format';
import { ChecklistKlaim } from './KlaimBaruPage';
import KeputusanKlaim from './KeputusanKlaim';

const KOLEK = ['', 'Lancar', 'Dalam perhatian khusus', 'Kurang lancar', 'Diragukan', 'Macet'];

export default function KlaimDetailPage() {
  const id = Number(useParams().id);
  const nav = useNavigate();
  const q = useKlaim(id);
  const { session } = useAuth();
  const role = session?.roles.find((r) => ROLE_APPROVER_KLAIM.includes(r));
  const tugas = useTugasKlaim(q.data?.status === 'MENUNGGU_PERSETUJUAN' ? role : undefined);
  const tugasSaya = tugas.data?.find((t) => t.klaimId === id);

  if (q.isLoading) return <Card><Skeleton active /></Card>;
  if (q.isError || !q.data)
    return (
      <Result
        status="warning"
        title="Klaim tidak dapat dimuat"
        subTitle={q.isError ? pesanError(q.error) : undefined}
        extra={<Button onClick={() => nav('/klaim')}>Kembali ke daftar</Button>}
      />
    );
  const k = q.data;

  return (
    <Halaman
      judul={k.nomor}
      deskripsi={`Klaim atas sertifikat ${k.nomorSertifikat}${k.dibuatOleh ? ` · diajukan ${k.dibuatOleh}, ${formatWaktu(k.dibuatPada)}` : ''}`}
      jejak={[{ title: 'Klaim' }, { title: 'Daftar Klaim', to: '/klaim' }, { title: k.nomor }]}
      tag={<StatusTag status={k.status} />}
      aksi={tugasSaya && <KeputusanKlaim tugas={tugasSaya} size="large" />}
    >
      {tugasSaya && <Alert type="info" showIcon title={`Menunggu keputusan Anda – level ${tugasSaya.level} (${labelJabatan(tugasSaya.jabatan)})`} />}
      <Card>
        <Row gutter={[16, 16]} className="okp-ringkasan-uang" style={{ marginTop: 0, marginBottom: 16 }}>
          <Col xs={12} md={8}><Statistic title="Outstanding Pokok" value={k.outstandingPokok ?? 0} formatter={(v) => formatRupiah(Number(v))} /></Col>
          <Col xs={12} md={8}><Statistic title="Nilai Diajukan" value={k.nilaiDiajukan ?? 0} formatter={(v) => formatRupiah(Number(v))} /></Col>
          <Col xs={24} md={8}><Statistic title="Nilai Disetujui" value={k.nilaiDisetujui ?? 0} formatter={(v) => <span className="okp-uang-besar">{k.nilaiDisetujui == null ? '-' : formatRupiah(Number(v))}</span>} /></Col>
        </Row>
        <Descriptions bordered size="small" column={{ xs: 1, md: 2, xl: 3 }}>
          <Descriptions.Item label="Sertifikat">{k.nomorSertifikat}</Descriptions.Item>
          <Descriptions.Item label="Kolektibilitas">{k.kolektibilitas ? `${k.kolektibilitas} – ${KOLEK[k.kolektibilitas] ?? ''}` : '-'}</Descriptions.Item>
          <Descriptions.Item label="Hari tunggakan">{k.hariTunggakan ?? '-'} hari</Descriptions.Item>
          <Descriptions.Item label="Tanggal wanprestasi">{formatTanggal(k.tanggalWanprestasi)}</Descriptions.Item>
          <Descriptions.Item label="Nomor SK Klaim">
            {k.nomorSk ? <Typography.Text copyable={{ tooltips: ['Salin nomor', 'Tersalin'] }}>{k.nomorSk}</Typography.Text> : '-'}
          </Descriptions.Item>
        </Descriptions>
      </Card>
      <Row gutter={[16, 16]}>
        <Col xs={24} lg={12}>
          <Card title="Validasi Klaim K01–K06"><ChecklistKlaim checklist={k.checklist ?? []} /></Card>
        </Col>
        <Col xs={24} lg={12}>
          <Card title="Riwayat Persetujuan"><RiwayatKlaim k={k} /></Card>
        </Col>
      </Row>
      {k.status === 'DISETUJUI' && (
        <Card title={`SK Klaim ${k.nomorSk ?? ''}`}>
          <PdfViewer queryKey={['sk-klaim', k.id]} ambil={() => pdfSkKlaim(k.id)} namaBerkas={namaPdf(k.nomorSk ?? k.nomor)} judul={`SK Klaim ${k.nomorSk ?? k.nomor}`} />
        </Card>
      )}
    </Halaman>
  );
}

function RiwayatKlaim({ k }: { k: Klaim }) {
  if (k.status === 'DITOLAK_SISTEM') return <Alert type="error" showIcon title="Ditolak sistem – ada syarat klaim yang tidak terpenuhi" />;
  const riwayat = k.riwayatPersetujuan ?? [];
  const items = [
    ...riwayat.map((r) => ({
      color: r.keputusan === 'SETUJU' ? NADA.sukses.fg : NADA.gagal.fg,
      content: (
        <>
          <Space wrap size={4}>
            <Typography.Text strong>Level {r.level} · {labelJabatan(r.jabatan)}</Typography.Text>
            <StatusTag status={r.keputusan} />
          </Space>
          <div><Typography.Text type="secondary">{r.diputusOleh} · {formatWaktu(r.diputusPada)}</Typography.Text></div>
          {r.catatan && <div>“{r.catatan}”</div>}
        </>
      ),
    })),
    ...(k.status === 'MENUNGGU_PERSETUJUAN'
      ? [{ color: NADA.info.fg, icon: <ClockCircleOutlined />, content: <Typography.Text>Level {riwayat.length + 1} – menunggu keputusan</Typography.Text> }]
      : []),
  ];
  if (!items.length) return <Typography.Text type="secondary">Belum ada keputusan.</Typography.Text>;
  return <Timeline items={items} />;
}
