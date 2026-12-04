import { Button, Card, Col, Descriptions, Result, Row, Skeleton, Typography } from 'antd';
import { Link, useNavigate, useParams } from 'react-router';
import { pesanError } from '../../api/client';
import { pdfSertifikat, useSertifikat } from '../../api/sertifikat';
import PdfViewer, { namaPdf } from '../../components/PdfViewer';
import Halaman from '../../layout/Halaman';
import { formatPersen, formatRupiah, formatTanggal, formatWaktu, NadaTag, StatusTag } from '../../utils/format';

const ASAL: Record<string, string> = { BARU: 'Baru', EX_JPAS: 'Ex-JPAS', EX_JSR: 'Ex-JSR' };

export default function SertifikatDetailPage() {
  const id = Number(useParams().id);
  const nav = useNavigate();
  const q = useSertifikat(id);

  if (q.isLoading) return <Card><Skeleton active /></Card>;
  if (q.isError || !q.data)
    return (
      <Result
        status="warning"
        title="Sertifikat tidak dapat dimuat"
        subTitle={q.isError ? pesanError(q.error) : undefined}
        extra={<Button onClick={() => nav('/sertifikat')}>Kembali ke daftar</Button>}
      />
    );
  const s = q.data;

  return (
    <Halaman
      judul={<Typography.Text copyable={{ text: s.nomor, tooltips: ['Salin nomor', 'Tersalin'] }} style={{ font: 'inherit' }}>{s.nomor}</Typography.Text>}
      deskripsi={`Sertifikat Kafalah · ${s.nama}${s.namaMitra ? ` · ${s.namaMitra}` : ''}`}
      jejak={[{ title: 'Penjaminan' }, { title: 'Sertifikat Kafalah', to: '/sertifikat' }, { title: s.nomor }]}
      aksi={s.status === 'AKTIF' && <Link to={`/klaim/baru?nomor=${encodeURIComponent(s.nomor)}`}><Button>Ajukan Klaim</Button></Link>}
      tag={<><StatusTag status={s.status} /><NadaTag nada={s.statusIjk === 'LUNAS' ? 'sukses' : 'peringatan'}>IJK {s.statusIjk === 'LUNAS' ? 'lunas' : s.statusIjk}</NadaTag></>}
    >
      <Row gutter={[16, 16]} align="top">
        <Col xs={24} xl={9}>
          <Card title="Data Sertifikat">
            <Descriptions column={1} size="small">
              <Descriptions.Item label="Nilai Penjaminan"><span className="okp-uang-besar" style={{ fontSize: 18 }}>{formatRupiah(s.nilaiPenjaminan)}</span></Descriptions.Item>
              <Descriptions.Item label="Terjamin">{s.nama}</Descriptions.Item>
              <Descriptions.Item label="NIK">{s.nik}</Descriptions.Item>
              <Descriptions.Item label="CIF">{s.cif ?? '-'}</Descriptions.Item>
              <Descriptions.Item label="Permohonan">
                {s.permohonanId ? <Link to={`/penjaminan/${s.permohonanId}`}>{s.nomorPermohonan ?? `#${s.permohonanId}`}</Link> : 'Migrasi (tanpa permohonan)'}
              </Descriptions.Item>
              <Descriptions.Item label="PKS">{s.nomorPks ? `${s.nomorPks}${s.pksVersi ? ` · versi ${s.pksVersi}` : ''}` : '-'}</Descriptions.Item>
              <Descriptions.Item label="Cabang / Asal">{[s.kodeCabang, s.asalData ? ASAL[s.asalData] ?? s.asalData : null].filter(Boolean).join(' · ') || '-'}</Descriptions.Item>
              <Descriptions.Item label="Plafond">{formatRupiah(s.plafond)}</Descriptions.Item>
              <Descriptions.Item label="Coverage">{formatPersen(s.coverage)}</Descriptions.Item>
              <Descriptions.Item label="IJK">{formatRupiah(s.ijk)}</Descriptions.Item>
              <Descriptions.Item label="Masa Penjaminan">{formatTanggal(s.tanggalMulai)} – {formatTanggal(s.tanggalAkhir)}{s.tenorBulan ? ` (${s.tenorBulan} bulan)` : ''}</Descriptions.Item>
              <Descriptions.Item label="Diterbitkan">{formatWaktu(s.diterbitkanPada)}</Descriptions.Item>
            </Descriptions>
          </Card>
        </Col>
        <Col xs={24} xl={15}>
          <Card title="Dokumen Sertifikat Kafalah (PDF)">
            <PdfViewer queryKey={['sertifikat', s.id]} ambil={() => pdfSertifikat(s.id)} namaBerkas={namaPdf(s.nomor)} judul={`PDF ${s.nomor}`} />
          </Card>
        </Col>
      </Row>
    </Halaman>
  );
}
