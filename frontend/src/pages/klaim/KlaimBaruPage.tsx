import { CheckCircleFilled, CloseCircleFilled, SafetyOutlined, SendOutlined } from '@ant-design/icons';
import { Alert, App, Button, Card, Col, DatePicker, Descriptions, Divider, Empty, Form, InputNumber, Row, Select, Space, Statistic, Typography } from 'antd';
import dayjs, { type Dayjs } from 'dayjs';
import { useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router';
import { pesanError } from '../../api/client';
import { useAjukanKlaim, useSertifikatRef, useValidasiKlaim } from '../../api/klaim';
import type { HasilRule, KlaimRequest, ValidasiKlaim } from '../../api/types';
import Halaman from '../../layout/Halaman';
import { NADA } from '../../theme';
import { formatPersen, formatRupiah, formatTanggal, labelStatus, StatusTag } from '../../utils/format';

interface Nilai {
  nomorSertifikat?: string;
  kolektibilitas?: number;
  hariTunggakan?: number | null;
  tanggalWanprestasi?: Dayjs;
  outstandingPokok?: number | null;
  nilaiDiajukan?: number | null;
}

const KOLEK = [
  { value: 1, label: '1 – Lancar' },
  { value: 2, label: '2 – Dalam perhatian khusus' },
  { value: 3, label: '3 – Kurang lancar' },
  { value: 4, label: '4 – Diragukan' },
  { value: 5, label: '5 – Macet' },
];

const ribuan = (v: string | number | undefined) => String(v ?? '').replace(/\B(?=(\d{3})+(?!\d))/g, '.');
const angkaSaja = (v: string | undefined) => Number((v ?? '').replace(/[^\d]/g, '')) || 0;

function keRequest(v: Nilai | undefined): KlaimRequest | null {
  if (!v?.nomorSertifikat || !v.kolektibilitas || v.hariTunggakan == null || !v.tanggalWanprestasi || !v.outstandingPokok || !v.nilaiDiajukan)
    return null;
  return {
    nomorSertifikat: v.nomorSertifikat,
    kolektibilitas: v.kolektibilitas,
    hariTunggakan: v.hariTunggakan,
    tanggalWanprestasi: v.tanggalWanprestasi.format('YYYY-MM-DD'),
    outstandingPokok: v.outstandingPokok,
    nilaiDiajukan: v.nilaiDiajukan,
  };
}

export default function KlaimBaruPage() {
  const [form] = Form.useForm<Nilai>();
  const { message } = App.useApp();
  const nav = useNavigate();
  const [cari] = useSearchParams();
  const ref = useSertifikatRef();
  const validasi = useValidasiKlaim();
  const ajukan = useAjukanKlaim();
  const nilai = Form.useWatch([], form) as Nilai | undefined;
  const req = useMemo(() => keRequest(nilai), [nilai]);
  // Hasil validasi hanya berlaku untuk input yang sama persis (ubah input → validasi ulang).
  const [hasil, setHasil] = useState<{ untuk: string; v: ValidasiKlaim } | null>(null);
  const hasilBerlaku = hasil && req && hasil.untuk === JSON.stringify(req) ? hasil.v : null;
  const sertifikat = (ref.data ?? []).find((s) => s.nomor === nilai?.nomorSertifikat);

  const jalankanValidasi = async () => {
    const v = keRequest(await form.validateFields());
    if (!v) return;
    validasi.mutate(v, {
      onSuccess: (r) => setHasil({ untuk: JSON.stringify(v), v: r }),
      onError: (e) => message.error(pesanError(e)),
    });
  };

  const kirim = () => {
    if (!req || !hasilBerlaku?.lulus) return;
    ajukan.mutate(req, {
      onSuccess: (k) => {
        message.success(`Klaim ${k.nomor} diajukan – ${labelStatus(k.status)}`);
        nav(`/klaim/${k.id}`);
      },
      onError: (e) => message.error(pesanError(e)),
    });
  };

  return (
    <Halaman
      judul="Klaim Baru"
      deskripsi="Pilih sertifikat, isi data wanprestasi, lalu Validasi: checklist K01–K06 dihitung dari parameter PKS sertifikat. Ajukan aktif bila semua lulus."
      jejak={[{ title: 'Klaim' }]}
    >
      <Row gutter={[16, 16]} align="top">
        <Col xs={24} lg={14}>
          <Card>
            <Form<Nilai>
              form={form}
              layout="vertical"
              requiredMark="optional"
              initialValues={{ nomorSertifikat: cari.get('nomor') ?? undefined, tanggalWanprestasi: dayjs().subtract(1, 'day') }}
            >
              <Form.Item name="nomorSertifikat" label="Sertifikat" rules={[{ required: true, message: 'Pilih sertifikat' }]}>
                <Select
                  showSearch={{ optionFilterProp: 'cari' }}
                  placeholder="Cari nomor sertifikat, nama atau NIK"
                  loading={ref.isLoading}
                  options={(ref.data ?? []).map((s) => ({
                    value: s.nomor,
                    cari: `${s.nomor} ${s.nama} ${s.nik}`,
                    label: `${s.nomor} – ${s.nama}${s.status !== 'AKTIF' ? ` (${labelStatus(s.status)})` : ''}`,
                  }))}
                />
              </Form.Item>
              {ref.isError && <Alert type="error" showIcon title={pesanError(ref.error)} style={{ marginBottom: 16 }} />}
              {sertifikat && (
                <Descriptions size="small" bordered column={{ xs: 1, md: 2 }} style={{ marginBottom: 16 }}>
                  <Descriptions.Item label="Terjamin">{sertifikat.nama}</Descriptions.Item>
                  <Descriptions.Item label="Status"><Space size={4}><StatusTag status={sertifikat.status} /><StatusTag status={sertifikat.statusIjk} /></Space></Descriptions.Item>
                  <Descriptions.Item label="Nilai penjaminan"><b>{formatRupiah(sertifikat.nilaiPenjaminan)}</b></Descriptions.Item>
                  <Descriptions.Item label="Coverage">{formatPersen(sertifikat.coverage)}</Descriptions.Item>
                  <Descriptions.Item label="Masa">{formatTanggal(sertifikat.tanggalMulai)} – {formatTanggal(sertifikat.tanggalAkhir)}</Descriptions.Item>
                  <Descriptions.Item label="Syarat klaim (PKS)">
                    kolek ≥ {sertifikat.klaimParams?.minKolektibilitasKlaim ?? '-'} · tunggakan ≥ {sertifikat.klaimParams?.minHariTunggakanKlaim ?? '-'} hari ·
                    ≤ {sertifikat.klaimParams?.daluwarsaKlaimHari ?? '-'} hari sejak wanprestasi
                  </Descriptions.Item>
                </Descriptions>
              )}
              <Row gutter={16}>
                <Col xs={24} md={12}>
                  <Form.Item name="kolektibilitas" label="Kolektibilitas" rules={[{ required: true, message: 'Pilih kolektibilitas' }]}>
                    <Select options={KOLEK} placeholder="Pilih" />
                  </Form.Item>
                </Col>
                <Col xs={24} md={12}>
                  <Form.Item name="hariTunggakan" label="Hari tunggakan" rules={[{ required: true, message: 'Wajib diisi' }]}>
                    <InputNumber style={{ width: '100%' }} min={0} max={3650} precision={0} suffix="hari" />
                  </Form.Item>
                </Col>
                <Col xs={24} md={12}>
                  <Form.Item name="tanggalWanprestasi" label="Tanggal wanprestasi" rules={[{ required: true, message: 'Wajib diisi' }]}>
                    <DatePicker style={{ width: '100%' }} format="DD MMM YYYY" allowClear={false} disabledDate={(d) => d.isAfter(dayjs(), 'day')} />
                  </Form.Item>
                </Col>
                <Col xs={24} md={12}>
                  <Form.Item name="outstandingPokok" label="Outstanding pokok" rules={[{ required: true, message: 'Wajib diisi' }]}>
                    <InputNumber<number> style={{ width: '100%' }} min={1} formatter={(v) => (v ? `Rp ${ribuan(v)}` : '')} parser={angkaSaja} />
                  </Form.Item>
                </Col>
                <Col xs={24} md={12}>
                  <Form.Item name="nilaiDiajukan" label="Nilai klaim diajukan" rules={[{ required: true, message: 'Wajib diisi' }]}>
                    <InputNumber<number> style={{ width: '100%' }} min={1} formatter={(v) => (v ? `Rp ${ribuan(v)}` : '')} parser={angkaSaja} />
                  </Form.Item>
                </Col>
              </Row>
              <Space wrap>
                <Button size="large" icon={<SafetyOutlined />} loading={validasi.isPending} onClick={() => void jalankanValidasi()}>
                  Validasi
                </Button>
                <Button type="primary" size="large" icon={<SendOutlined />} disabled={!hasilBerlaku?.lulus} loading={ajukan.isPending} onClick={kirim}>
                  Ajukan Klaim
                </Button>
                {hasil && !hasilBerlaku && <Typography.Text type="warning">Input berubah – validasi ulang sebelum mengajukan.</Typography.Text>}
              </Space>
            </Form>
          </Card>
        </Col>
        <Col xs={24} lg={10}>
          <div className="okp-sticky">
            <Card title={<Space><SafetyOutlined />Hasil Validasi K01–K06</Space>}>
              {!hasil ? (
                <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Isi data lalu klik Validasi untuk melihat checklist." />
              ) : (
                <div style={{ opacity: hasilBerlaku ? 1 : 0.5 }}>
                  <Alert
                    showIcon
                    type={hasil.v.lulus ? 'success' : 'error'}
                    title={hasil.v.lulus ? 'Semua syarat klaim terpenuhi' : `${hasil.v.checklist.filter((c) => !c.lulus).length} syarat belum terpenuhi`}
                    style={{ marginBottom: 12 }}
                  />
                  <ChecklistKlaim checklist={hasil.v.checklist} />
                  {hasil.v.nilaiDisetujui != null && (
                    <>
                      <Divider style={{ margin: '12px 0' }} />
                      <Statistic title="Nilai klaim disetujui sistem" value={hasil.v.nilaiDisetujui} formatter={(v) => <span className="okp-uang-besar">{formatRupiah(Number(v))}</span>} />
                    </>
                  )}
                </div>
              )}
            </Card>
          </div>
        </Col>
      </Row>
    </Halaman>
  );
}

/** Checklist hijau/merah dengan ikon + kode + pesan (status tidak hanya warna). */
export function ChecklistKlaim({ checklist }: { checklist: HasilRule[] }) {
  const urut = [...checklist].sort((a, b) => a.kode.localeCompare(b.kode));
  if (!urut.length) return <Typography.Text type="secondary">Belum ada hasil validasi</Typography.Text>;
  return (
    <Space orientation="vertical" size={8} style={{ width: '100%' }}>
      {urut.map((c) => (
        <Space key={c.kode} align="start" size={8}>
          {c.lulus
            ? <CheckCircleFilled aria-label="lulus" style={{ color: NADA.sukses.fg, fontSize: 18 }} />
            : <CloseCircleFilled aria-label="gagal" style={{ color: NADA.gagal.fg, fontSize: 18 }} />}
          <Typography.Text strong>{c.kode}</Typography.Text>
          <Typography.Text type={c.lulus ? undefined : 'danger'}>{c.pesan}</Typography.Text>
        </Space>
      ))}
    </Space>
  );
}
