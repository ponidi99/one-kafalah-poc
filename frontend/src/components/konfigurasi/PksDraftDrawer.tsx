// Form draft perubahan parameter PKS: semua parameter docs/01 §5.1 + berlaku mulai + catatan; hanya nilai berubah dikirim.
import { SaveOutlined, SendOutlined } from '@ant-design/icons';
import { App, Button, Checkbox, Col, DatePicker, Divider, Drawer, Form, Input, InputNumber, Row, Select, Space, Typography } from 'antd';
import dayjs, { type Dayjs } from 'dayjs';
import { useMemo } from 'react';
import { pesanError } from '../../api/client';
import { useAksiDraft, useBuatDraftPks } from '../../api/konfigurasi';
import type { PksParams } from '../../api/types';
import { NadaTag } from '../../utils/format';
import { GRUP_PARAM, PARAM_PKS, samaNilai, type MetaParam } from './paramPks';

/** Dipasang hanya saat dibuka (parent merender bersyarat) agar initialValues selalu dari versi aktif terbaru. */
interface Props {
  open: boolean;
  onClose: () => void;
  pksId: number;
  nomorPks: string;
  aktif: PksParams;
}

type Nilai = Record<string, unknown> & { berlakuMulai?: Dayjs; catatan?: string };

const ribuan = (v: string | number | undefined) => String(v ?? '').replace(/\B(?=(\d{3})+(?!\d))/g, '.');
const angkaSaja = (v: string | undefined) => Number((v ?? '').replace(/[^\d]/g, '')) || 0;

// Persen ditampilkan ×100 di form (0,0125 → 1,25).
const keForm = (m: MetaParam, v: unknown) => (m.jenis === 'persen' ? Number((Number(v) * 100).toFixed(4)) : v);
const dariForm = (m: MetaParam, v: unknown) => (m.jenis === 'persen' ? Number((Number(v) / 100).toFixed(6)) : v);

/** Isian per jenis; meneruskan id/value/onChange dari Form.Item ke kontrol sebenarnya. */
// eslint-disable-next-line @typescript-eslint/no-explicit-any
function Isian({ m, ...kontrol }: { m: MetaParam } & Record<string, any>) {
  switch (m.jenis) {
    case 'uang':
      return <InputNumber<number> {...kontrol} style={{ width: '100%' }} min={0} formatter={(v) => (v != null ? `Rp ${ribuan(v)}` : '')} parser={angkaSaja} />;
    case 'persen':
      return <InputNumber {...kontrol} style={{ width: '100%' }} min={0} max={100} step={0.05} precision={4} suffix="%" />;
    case 'angka':
      return <InputNumber {...kontrol} style={{ width: '100%' }} min={0} precision={0} suffix={m.satuan} />;
    case 'enum':
      return <Select {...kontrol} options={m.opsi!.map((o) => ({ value: o, label: o }))} />;
    case 'multi':
      return <Checkbox.Group {...kontrol} options={m.opsi!} />;
    default:
      return <Input {...kontrol} maxLength={60} />;
  }
}

export default function PksDraftDrawer({ open, onClose, pksId, nomorPks, aktif }: Props) {
  const { message } = App.useApp();
  const [form] = Form.useForm<Nilai>();
  const buat = useBuatDraftPks();
  const aksi = useAksiDraft();
  const nilai = Form.useWatch([], form) as Nilai | undefined;

  const awal = useMemo<Nilai>(
    () => ({ ...Object.fromEntries(PARAM_PKS.map((m) => [m.key, keForm(m, aktif[m.key])])), berlakuMulai: dayjs(), catatan: '' }),
    [aktif],
  );

  const berubah = useMemo(() => {
    if (!nilai) return {} as Partial<PksParams>;
    const out: Record<string, unknown> = {};
    for (const m of PARAM_PKS) {
      const v = dariForm(m, nilai[m.key]);
      if (nilai[m.key] !== undefined && !samaNilai(v, aktif[m.key])) out[m.key] = v;
    }
    return out as Partial<PksParams>;
  }, [nilai, aktif]);
  const jumlah = Object.keys(berubah).length;

  const simpan = async (ajukan: boolean) => {
    const v = await form.validateFields();
    buat.mutate(
      { pksId, params: berubah, berlakuMulai: (v.berlakuMulai ?? dayjs()).format('YYYY-MM-DD'), catatan: v.catatan?.trim() || undefined },
      {
        onSuccess: (d) => {
          if (!ajukan) {
            message.success(`Draft #${d.id} ${nomorPks} tersimpan – belum diajukan`);
            onClose();
            return;
          }
          aksi.mutate(
            { id: d.id, aksi: 'submit' },
            {
              onSuccess: () => {
                message.success(`Draft #${d.id} ${nomorPks} diajukan – menunggu persetujuan approver`);
                onClose();
              },
              onError: (e) => message.error(`Draft #${d.id} tersimpan, tetapi gagal diajukan: ${pesanError(e)}`),
            },
          );
        },
        onError: (e) => message.error(pesanError(e)),
      },
    );
  };

  return (
    <Drawer
      open={open}
      onClose={onClose}
      size={720}
      title={`Ubah parameter ${nomorPks}`}
      destroyOnHidden
      extra={<NadaTag nada={jumlah ? 'merek' : 'netral'}>{jumlah} parameter berubah</NadaTag>}
      footer={
        <Space style={{ display: 'flex', justifyContent: 'flex-end' }}>
          <Button onClick={onClose}>Batal</Button>
          <Button icon={<SaveOutlined />} disabled={!jumlah} loading={buat.isPending && !aksi.isPending} onClick={() => void simpan(false)}>
            Simpan Draft
          </Button>
          <Button type="primary" icon={<SendOutlined />} disabled={!jumlah} loading={buat.isPending || aksi.isPending} onClick={() => void simpan(true)}>
            Simpan & Ajukan
          </Button>
        </Space>
      }
    >
      <Typography.Paragraph type="secondary">
        Nilai awal = versi aktif. Ubah yang perlu saja; versi baru berlaku setelah disetujui approver dan versi lama tetap tersimpan.
      </Typography.Paragraph>
      <Form<Nilai> form={form} layout="vertical" requiredMark="optional" initialValues={awal}>
        <Row gutter={16}>
          <Col xs={24} md={10}>
            <Form.Item name="berlakuMulai" label="Berlaku mulai" rules={[{ required: true, message: 'Tanggal berlaku wajib diisi' }]}>
              <DatePicker style={{ width: '100%' }} format="DD MMM YYYY" allowClear={false} />
            </Form.Item>
          </Col>
          <Col xs={24} md={14}>
            <Form.Item name="catatan" label="Catatan perubahan">
              <Input maxLength={500} placeholder="mis. Penyesuaian tarif dan batas CAC Q1 2027" />
            </Form.Item>
          </Col>
        </Row>
        {GRUP_PARAM.map((g) => (
          <div key={g}>
            <Divider titlePlacement="start" style={{ marginTop: 4 }}>{g}</Divider>
            <Row gutter={16}>
              {PARAM_PKS.filter((m) => m.grup === g).map((m) => {
                const diubah = m.key in berubah;
                return (
                  <Col xs={24} md={12} key={m.key}>
                    <Form.Item
                      name={m.key}
                      label={<Space size={6}>{m.label}{diubah && <NadaTag nada="merek" style={{ marginInlineEnd: 0 }}>diubah</NadaTag>}</Space>}
                      tooltip={m.bantuan}
                      rules={[{ required: true, message: `${m.label} wajib diisi` }]}
                    >
                      <Isian m={m} />
                    </Form.Item>
                  </Col>
                );
              })}
            </Row>
          </div>
        ))}
      </Form>
    </Drawer>
  );
}
