import { CheckCircleFilled, ClockCircleOutlined, CloseCircleFilled } from '@ant-design/icons';
import { Alert, Button, Card, Col, Descriptions, List, Result, Row, Skeleton, Space, Statistic, Timeline, Typography } from 'antd';
import { Link, useNavigate, useParams } from 'react-router';
import { pesanError } from '../../api/client';
import { ROLE_APPROVER_PENJAMINAN, usePermohonan, useTugas } from '../../api/penjaminan';
import type { Permohonan } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import { NADA, WARNA } from '../../theme';
import { useSertifikatList, useTagihanList } from '../../api/sertifikat';
import Halaman from '../../layout/Halaman';
import { formatPersen, formatRupiah, formatTanggal, formatWaktu, JenisTag, labelJabatan, NadaTag, StatusTag } from '../../utils/format';
import KeputusanTugas from './KeputusanTugas';

const ASAL: Record<string, string> = { BARU: 'Baru', EX_JPAS: 'Ex-JPAS', EX_JSR: 'Ex-JSR' };
const jabatan = labelJabatan;

export default function PermohonanDetailPage() {
  const id = Number(useParams().id);
  const nav = useNavigate();
  const q = usePermohonan(id);
  const { session } = useAuth();
  const roleApprover = session?.roles.find((r) => ROLE_APPROVER_PENJAMINAN.includes(r));
  const tugas = useTugas(q.data?.status === 'MENUNGGU_PERSETUJUAN' ? roleApprover : undefined);
  const tugasSaya = tugas.data?.find((t) => t.permohonanId === id);

  if (q.isLoading) return <Card><Skeleton active /></Card>;
  if (q.isError || !q.data)
    return (
      <Result
        status="warning"
        title="Permohonan tidak dapat dimuat"
        subTitle={q.isError ? pesanError(q.error) : undefined}
        extra={<Button onClick={() => nav('/penjaminan')}>Kembali ke daftar</Button>}
      />
    );
  const p = q.data;

  return (
    <Halaman
      judul={p.nomor}
      deskripsi={`${p.namaTerjamin ?? '-'} · ${p.nomorPks ?? 'PKS'} versi ${p.pksVersi}`}
      jejak={[{ title: 'Penjaminan' }, { title: 'Daftar Permohonan', to: '/penjaminan' }]}
      tag={<><StatusTag status={p.status} /><JenisTag jenis={p.jenis} /></>}
      aksi={tugasSaya && <KeputusanTugas tugas={tugasSaya} size="large" />}
    >
      <Card>
        {p.status === 'DISETUJUI' && !session?.roles.includes('MITRA') && <TagihanSertifikat permohonanId={p.id} />}
        {tugasSaya && (
          <Alert
            type="info"
            showIcon
            style={{ marginBottom: 16 }}
            title={`Menunggu keputusan Anda – level ${tugasSaya.level} (${jabatan(tugasSaya.jabatan)})`}
          />
        )}
        <Descriptions bordered size="small" column={{ xs: 1, md: 2, xl: 3 }}>
          <Descriptions.Item label="Nama Terjamin">{p.namaTerjamin ?? '-'}</Descriptions.Item>
          <Descriptions.Item label="NIK">{p.nik ?? '-'}</Descriptions.Item>
          <Descriptions.Item label="CIF">
            {p.cif ? (
              <Space size={4} wrap>
                <Typography.Text code copyable>{p.cif}</Typography.Text>
                {p.cifSumber && <NadaTag nada="netral">{p.cifSumber}</NadaTag>}
              </Space>
            ) : '-'}
          </Descriptions.Item>
          <Descriptions.Item label="PKS">{p.nomorPks ?? (p.pksId ? `PKS #${p.pksId}` : '-')} · versi {p.pksVersi}</Descriptions.Item>
          <Descriptions.Item label="Cabang / Kanal">{[p.kodeCabang, p.kanal].filter(Boolean).join(' · ') || '-'}</Descriptions.Item>
          <Descriptions.Item label="Asal Data">{p.asalData ? ASAL[p.asalData] ?? p.asalData : '-'}</Descriptions.Item>
          <Descriptions.Item label="Plafond">{formatRupiah(p.plafond)}</Descriptions.Item>
          <Descriptions.Item label="Tenor">{p.tenorBulan ? `${p.tenorBulan} bulan` : '-'}</Descriptions.Item>
          <Descriptions.Item label="Margin">{p.marginPerTahun != null ? `${formatPersen(p.marginPerTahun)} p.a.` : '-'}</Descriptions.Item>
          <Descriptions.Item label="Tanggal Akad">{formatTanggal(p.tanggalAkad)}</Descriptions.Item>
          <Descriptions.Item label="Diajukan">{formatWaktu(p.dibuatPada)}{p.dibuatOleh ? ` oleh ${p.dibuatOleh}` : ''}</Descriptions.Item>
        </Descriptions>
        <Row gutter={[16, 16]} className="okp-ringkasan-uang">
          <Col xs={12} md={6}><Statistic title="Nilai Penjaminan" value={p.nilaiPenjaminan} formatter={(v) => <span className="okp-uang-besar">{formatRupiah(Number(v))}</span>} /></Col>
          <Col xs={12} md={6}><Statistic title="IJK" value={p.ijk} formatter={(v) => <span className="okp-uang-besar">{formatRupiah(Number(v))}</span>} /></Col>
          <Col xs={12} md={6}><Statistic title="Meterai + Administrasi" value={(p.biayaMeterai ?? 0) + (p.biayaAdministrasi ?? 0)} formatter={(v) => formatRupiah(Number(v))} /></Col>
          <Col xs={12} md={6}><Statistic title="Service Charge" value={p.serviceCharge} formatter={(v) => <b>{formatRupiah(Number(v))}</b>} /></Col>
        </Row>
      </Card>

      <Row gutter={[16, 16]}>
        <Col xs={24} lg={12}>
          <Card title="Hasil Validasi Rules">
            <RulesChecklist p={p} />
          </Card>
        </Col>
        <Col xs={24} lg={12}>
          <Card title="Riwayat Persetujuan">
            <RiwayatPersetujuan p={p} />
          </Card>
        </Col>
      </Row>
    </Halaman>
  );
}

function RulesChecklist({ p }: { p: Permohonan }) {
  const rules = [...(p.hasilRules ?? [])].sort((a, b) => a.kode.localeCompare(b.kode));
  return (
    <List
      size="small"
      dataSource={rules}
      locale={{ emptyText: 'Belum ada hasil rules' }}
      renderItem={(r) => (
        <List.Item>
          <Space align="start">
            {r.lulus
              ? <CheckCircleFilled style={{ color: NADA.sukses.fg, fontSize: 18 }} />
              : <CloseCircleFilled style={{ color: NADA.gagal.fg, fontSize: 18 }} />}
            <Typography.Text strong>{r.kode}</Typography.Text>
            <Typography.Text type={r.lulus ? undefined : 'danger'}>{r.pesan}</Typography.Text>
          </Space>
        </List.Item>
      )}
    />
  );
}

function RiwayatPersetujuan({ p }: { p: Permohonan }) {
  const riwayat = p.riwayatPersetujuan ?? [];
  const sudah = new Set(riwayat.map((r) => r.level));
  const menunggu = p.status === 'MENUNGGU_PERSETUJUAN' ? (p.levelDibutuhkan ?? []).filter((l) => !sudah.has(l.level)) : [];

  if (p.jenis === 'CAC' && !riwayat.length)
    return <Alert type="success" showIcon title="CAC – disetujui otomatis oleh sistem (tanpa persetujuan berjenjang)" />;
  if (p.status === 'DITOLAK_SISTEM')
    return <Alert type="error" showIcon title="Ditolak sistem – lihat rules yang gagal" />;

  const items = [
    ...riwayat.map((r) => ({
      color: r.keputusan === 'SETUJU' ? NADA.sukses.fg : NADA.gagal.fg,
      content: (
        <>
          <Space wrap size={4}>
            <Typography.Text strong>Level {r.level} · {jabatan(r.jabatan)}</Typography.Text>
            <StatusTag status={r.keputusan} />
          </Space>
          <div><Typography.Text type="secondary">{r.diputusOleh} · {formatWaktu(r.diputusPada)}</Typography.Text></div>
          {r.catatan && <div>“{r.catatan}”</div>}
        </>
      ),
    })),
    ...menunggu.map((l, i) => ({
      color: i === 0 ? NADA.info.fg : WARNA.ikonRedup,
      icon: i === 0 ? <ClockCircleOutlined /> : undefined,
      content: (
        <Typography.Text type={i === 0 ? undefined : 'secondary'}>
          Level {l.level} · {jabatan(l.jabatan)} – {i === 0 ? 'menunggu keputusan' : 'antre'}
        </Typography.Text>
      ),
    })),
  ];
  if (!items.length)
    return <Typography.Text type="secondary">{p.status === 'MENUNGGU_PERSETUJUAN' ? 'Menunggu persetujuan berjenjang.' : 'Belum ada keputusan.'}</Typography.Text>;
  return <Timeline items={items} />;
}

/** Langkah berikutnya setelah disetujui: tagihan IJK → bayar → sertifikat (alur demo UC1). */
function TagihanSertifikat({ permohonanId }: { permohonanId: number }) {
  const tagihan = useTagihanList().data?.find((t) => t.permohonanId === permohonanId);
  const sertifikat = useSertifikatList().data?.find((x) => x.permohonanId === permohonanId);
  if (sertifikat)
    return (
      <Alert
        type="success"
        showIcon
        style={{ marginBottom: 16 }}
        title={<>Sertifikat Kafalah <b>{sertifikat.nomor}</b> sudah terbit</>}
        action={<Link to={`/sertifikat/${sertifikat.id}`}><Button type="primary">Lihat Sertifikat & PDF</Button></Link>}
      />
    );
  if (tagihan)
    return (
      <Alert
        type="warning"
        showIcon
        style={{ marginBottom: 16 }}
        title={<>Tagihan IJK {formatRupiah(tagihan.totalTagihan)} – <StatusTag status={tagihan.status} /></>}
        description="Sertifikat terbit setelah tagihan dibayar."
        action={<Link to="/tagihan-ijk"><Button type="primary">Ke Tagihan IJK</Button></Link>}
      />
    );
  return null;
}
