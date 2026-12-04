import { CalculatorOutlined, SendOutlined } from '@ant-design/icons';
import {
  Alert, App, Button, Card, Col, Collapse, DatePicker, Descriptions, Divider, Empty, Form, Input, InputNumber, Row, Select,
  Space, Spin, Statistic, Table, Tag, Typography,
} from 'antd';
import dayjs, { type Dayjs } from 'dayjs';
import { useEffect, useMemo, useState, type ReactNode } from 'react';
import { useNavigate } from 'react-router';
import { pesanError } from '../../api/client';
import { usePksAktif, usePksList, usePreview, useSubmitPermohonan } from '../../api/penjaminan';
import type { AsalData, PermohonanPreview, PermohonanRequest, PksParams } from '../../api/types';
import { WARNA } from '../../theme';
import Halaman from '../../layout/Halaman';
import { formatPersen, formatRupiah, JenisTag, labelStatus } from '../../utils/format';
import { useDebounced } from '../../utils/useDebounced';

interface FormValues {
  pksId?: number;
  nik?: string;
  namaTerjamin?: string;
  plafond?: number | null;
  tenorBulan?: number | null;
  marginPersen?: number | null;
  tanggalAkad?: Dayjs;
  asalData?: AsalData;
  kodeCabang?: string;
}

const ASAL_DATA: { value: AsalData; label: string }[] = [
  { value: 'BARU', label: 'Baru' },
  { value: 'EX_JPAS', label: 'Ex-JPAS' },
  { value: 'EX_JSR', label: 'Ex-JSR' },
];

const ribuan = (v: string | number | undefined) => String(v ?? '').replace(/\B(?=(\d{3})+(?!\d))/g, '.');
const angkaSaja = (v: string | undefined) => Number((v ?? '').replace(/[^\d]/g, '')) || 0;

const butuhMargin = (p?: PksParams) => p?.metodeIjk === 'OUTSTANDING' && p.skemaAngsuran === 'ANUITAS';

/** Ubah nilai form ke request API; `lengkap` = juga butuh data terjamin (untuk submit). */
function keRequest(v: FormValues, params: PksParams | undefined, lengkap: boolean): PermohonanRequest | null {
  if (!v.pksId || !params || !v.plafond || v.plafond <= 0 || !v.tenorBulan || v.tenorBulan <= 0) return null;
  const margin = butuhMargin(params) ? v.marginPersen : undefined;
  if (butuhMargin(params) && (margin === undefined || margin === null)) return null;
  if (lengkap && (!v.nik || !v.namaTerjamin)) return null;
  return {
    pksId: v.pksId,
    nik: v.nik ?? '',
    namaTerjamin: v.namaTerjamin ?? '',
    plafond: v.plafond,
    tenorBulan: v.tenorBulan,
    marginPerTahun: margin === undefined || margin === null ? undefined : Number((margin / 100).toFixed(6)),
    tanggalAkad: (v.tanggalAkad ?? dayjs()).format('YYYY-MM-DD'),
    asalData: v.asalData ?? 'BARU',
    kodeCabang: (v.kodeCabang ?? 'JKT').toUpperCase(),
  };
}

export default function PermohonanBaruPage() {
  const [form] = Form.useForm<FormValues>();
  const { message } = App.useApp();
  const nav = useNavigate();
  const pksList = usePksList();
  const values = Form.useWatch([], form) as FormValues | undefined;
  const pksAktif = usePksAktif(values?.pksId);
  const params = pksAktif.data?.params;
  const submit = useSubmitPermohonan();
  // Tombol Ajukan hanya aktif bila semua field valid (docs/07 §4).
  const [valid, setValid] = useState(false);
  const cekValid = () =>
    form.validateFields({ validateOnly: true }).then(() => setValid(true), () => setValid(false));
  // Aturan margin bergantung pada params PKS yang dimuat setelah PKS dipilih.
  useEffect(() => {
    void form.validateFields({ validateOnly: true }).then(() => setValid(true), () => setValid(false));
  }, [params, form]);

  // Hanya field perhitungan yang memicu preview (mengetik nama/NIK tidak menghitung ulang).
  const previewReq = useMemo(() => {
    const r = values ? keRequest(values, params, false) : null;
    return r && { ...r, nik: '', namaTerjamin: '' };
  }, [values, params]);
  const preview = usePreview(useDebounced(previewReq, 400));

  const kirim = async () => {
    const v = await form.validateFields();
    const req = keRequest(v, params, true);
    if (!req) return;
    submit.mutate(req, {
      onSuccess: (pm) => {
        message.success(`Permohonan ${pm.nomor} diajukan – ${labelStatus(pm.status)}`);
        nav(`/penjaminan/${pm.id}`);
      },
      onError: (e) => message.error(pesanError(e)),
    });
  };

  const pksField = (
    <Form.Item name="pksId" label="PKS" rules={[{ required: true, message: 'Pilih PKS' }]}>
      <Select
        placeholder="Pilih PKS"
        loading={pksList.isLoading}
        options={(pksList.data ?? []).map((p) => ({
          value: p.id,
          label: `${p.nomorPks} – ${p.namaMitra} (${p.kodeProduk})`,
          disabled: !p.aktif,
        }))}
      />
    </Form.Item>
  );

  return (
    <Halaman
      judul="Permohonan Baru"
      deskripsi="Isi data terjamin, fasilitas dan PKS; perhitungan IJK dan jenis CAC/CBC tampil langsung di kanan."
      jejak={[{ title: 'Penjaminan' }]}
    >
      <Row gutter={[16, 16]} align="top">
        <Col xs={24} lg={14}>
          <Card>
            <Form<FormValues>
              form={form}
              layout="vertical"
              requiredMark="optional"
              initialValues={{ tanggalAkad: dayjs(), asalData: 'BARU', kodeCabang: 'JKT' }}
              onFinish={kirim}
              onValuesChange={() => void cekValid()}
            >
              <Bagian no={1} judul="Data Terjamin">
                <Row gutter={16}>
                  <Col xs={24} md={10}>
                    <Form.Item
                      name="nik"
                      label="NIK Terjamin"
                      rules={[{ required: true, message: 'NIK wajib diisi' }, { pattern: /^\d{16}$/, message: 'NIK harus 16 digit angka' }]}
                    >
                      <Input maxLength={16} placeholder="16 digit" inputMode="numeric" />
                    </Form.Item>
                  </Col>
                  <Col xs={24} md={14}>
                    <Form.Item name="namaTerjamin" label="Nama Terjamin" rules={[{ required: true, whitespace: true, message: 'Nama wajib diisi' }]}>
                      <Input maxLength={120} />
                    </Form.Item>
                  </Col>
                  <Col xs={12} md={10}>
                    <Form.Item name="asalData" label="Asal Data" rules={[{ required: true }]}>
                      <Select options={ASAL_DATA} />
                    </Form.Item>
                  </Col>
                  <Col xs={12} md={14}>
                    <Form.Item name="kodeCabang" label="Kode Cabang" rules={[{ required: true, whitespace: true, message: 'Kode cabang wajib diisi' }]}>
                      <Input maxLength={10} style={{ textTransform: 'uppercase' }} />
                    </Form.Item>
                  </Col>
                </Row>
              </Bagian>
              <Bagian no={2} judul="Fasilitas">
                <Row gutter={16}>
                  <Col xs={24} md={10}>
                    <Form.Item name="plafond" label="Plafond" rules={[{ required: true, message: 'Plafond wajib diisi' }]}>
                      <InputNumber<number>
                        style={{ width: '100%' }}
                        min={1}
                        formatter={(v) => (v ? `Rp ${ribuan(v)}` : '')}
                        parser={angkaSaja}
                      />
                    </Form.Item>
                  </Col>
                  <Col xs={12} md={7}>
                    <Form.Item name="tenorBulan" label="Tenor" rules={[{ required: true, message: 'Tenor wajib diisi' }]}>
                      <InputNumber style={{ width: '100%' }} min={1} max={360} precision={0} suffix="bulan" />
                    </Form.Item>
                  </Col>
                  <Col xs={12} md={7}>
                    <Form.Item
                      name="marginPersen"
                      label="Margin"
                      tooltip="Untuk metode IJK OUTSTANDING skema ANUITAS"
                      rules={[{ required: butuhMargin(params), message: 'Margin wajib untuk skema anuitas' }]}
                    >
                      <InputNumber
                        style={{ width: '100%' }}
                        min={0}
                        max={100}
                        step={0.25}
                        precision={2}
                        suffix="% p.a."
                        disabled={!!params && !butuhMargin(params)}
                        placeholder={params && !butuhMargin(params) ? 'tidak dipakai' : undefined}
                      />
                    </Form.Item>
                  </Col>
                  <Col xs={24} md={10}>
                    <Form.Item name="tanggalAkad" label="Tanggal Akad" rules={[{ required: true, message: 'Tanggal akad wajib diisi' }]}>
                      <DatePicker style={{ width: '100%' }} format="DD MMM YYYY" allowClear={false} />
                    </Form.Item>
                  </Col>
                </Row>
              </Bagian>
              <Bagian no={3} judul="PKS">
                {pksField}
                {pksList.isError && <Alert type="error" showIcon title={pesanError(pksList.error)} style={{ marginBottom: 16 }} />}
                {params && (
                  <Alert
                    type="info"
                    style={{ marginBottom: 16 }}
                    title={
                      <Space wrap size={[12, 4]}>
                        <span>Versi aktif <b>v{pksAktif.data?.versi}</b></span>
                        <span>Jenis: {params.jenisPengajuan.map((j) => <Tag key={j}>{j}</Tag>)}</span>
                        <span>Batas CAC: <b>{formatRupiah(params.batasPlafonCac)}</b></span>
                        <span>Coverage: <b>{formatPersen(params.coverage)}</b></span>
                        <span>Metode: <b>{params.metodeIjk}{params.metodeIjk === 'OUTSTANDING' ? ` / ${params.skemaAngsuran}` : ''}</b></span>
                        <span>Tarif IJK: <b>{formatPersen(params.tarifIjkPerTahun)}</b> p.a.</span>
                        <span>Tenor maks: <b>{params.maxTenorBulan} bln</b></span>
                      </Space>
                    }
                  />
                )}
              </Bagian>
              <Space>
                <Button type="primary" htmlType="submit" size="large" icon={<SendOutlined />} loading={submit.isPending} disabled={!valid}>
                  Ajukan Permohonan
                </Button>
                <Button size="large" onClick={() => { form.resetFields(); setValid(false); }} disabled={submit.isPending}>
                  Kosongkan
                </Button>
              </Space>
            </Form>
          </Card>
        </Col>
        <Col xs={24} lg={10}>
          <div className="okp-sticky">
            <PreviewCard
              aktif={!!previewReq}
              data={preview.data}
              memuat={preview.isFetching}
              error={preview.isError ? pesanError(preview.error) : null}
            />
          </div>
        </Col>
      </Row>
    </Halaman>
  );
}

function Bagian({ no, judul, children }: { no: number; judul: string; children: ReactNode }) {
  return (
    <section style={{ marginBottom: 8 }}>
      <Divider titlePlacement="start" style={{ marginTop: no === 1 ? 0 : 8 }}>
        <Space size={8}><span className="okp-nomor-langkah">{no}</span>{judul}</Space>
      </Divider>
      {children}
    </section>
  );
}

function PreviewCard({ aktif, data, memuat, error }: { aktif: boolean; data?: PermohonanPreview; memuat: boolean; error: string | null }) {
  return (
    <Card
      title={<Space><CalculatorOutlined />Preview IJK</Space>}
      extra={memuat ? <Space><Spin size="small" /><Typography.Text type="secondary">menghitung…</Typography.Text></Space> : data && <Tag>PKS v{data.pksVersi}</Tag>}
    >
      {!aktif ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Isi plafond, tenor (dan margin) lalu pilih PKS untuk melihat perhitungan IJK." />
      ) : error ? (
        <Alert type="error" showIcon title="Preview gagal" description={error} />
      ) : !data ? (
        <div style={{ textAlign: 'center', padding: 24 }}><Spin /></div>
      ) : (
        <div style={{ opacity: memuat ? 0.6 : 1, transition: 'opacity .2s' }}>
          <Space align="center" style={{ marginBottom: 12 }}>
            <Typography.Text type="secondary">Jenis pengajuan</Typography.Text>
            <JenisTag jenis={data.jenis} besar />
          </Space>
          <Row gutter={[16, 16]}>
            <Col span={12}><Statistic title="Nilai Penjaminan" value={data.nilaiPenjaminan} formatter={(v) => <span className="okp-uang-besar">{formatRupiah(Number(v))}</span>} /></Col>
            <Col span={12}><Statistic title="IJK" value={data.ijk} formatter={(v) => <span className="okp-uang-besar">{formatRupiah(Number(v))}</span>} /></Col>
          </Row>
          <Divider style={{ margin: '16px 0' }} />
          <Descriptions column={1} size="small">
            <Descriptions.Item label="IJK">{formatRupiah(data.ijk)}</Descriptions.Item>
            <Descriptions.Item label="Biaya Meterai">{formatRupiah(data.biayaMeterai)}</Descriptions.Item>
            <Descriptions.Item label="Biaya Administrasi">{formatRupiah(data.biayaAdministrasi)}</Descriptions.Item>
          </Descriptions>
          <Statistic
            style={{ marginTop: 8 }}
            title="Service Charge (dibayar terjamin)"
            value={data.serviceCharge}
            formatter={(v) => formatRupiah(Number(v))}
            styles={{ content: { color: WARNA.merahTua, fontWeight: 600 } }}
          />
          {!!data.jadwal?.length && (
            <Collapse
              ghost
              size="small"
              style={{ marginTop: 12 }}
              items={[{
                key: 'jadwal',
                label: `Jadwal outstanding (${data.jadwal.length} bulan)`,
                children: (
                  <Table
                    size="small"
                    rowKey="bulan"
                    dataSource={data.jadwal}
                    pagination={{ pageSize: 12, hideOnSinglePage: true, size: 'small' }}
                    columns={[
                      { title: 'Bulan', dataIndex: 'bulan', width: 70 },
                      { title: 'Outstanding Awal', dataIndex: 'outstandingAwal', align: 'right', render: formatRupiah },
                      { title: 'IJK Bulan', dataIndex: 'ijkBulan', align: 'right', render: formatRupiah },
                    ]}
                  />
                ),
              }]}
            />
          )}
        </div>
      )}
    </Card>
  );
}
