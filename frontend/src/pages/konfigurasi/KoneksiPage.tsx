import { ApiOutlined, CloudServerOutlined, DatabaseOutlined, EditOutlined, NodeExpandOutlined } from '@ant-design/icons';
import { Alert, App, Button, Card, Col, Collapse, Descriptions, Empty, Form, Input, InputNumber, Modal, Row, Skeleton, Space, Tooltip, Typography } from 'antd';
import { useState } from 'react';
import { pesanError } from '../../api/client';
import { ROLE_MAKER_KONFIG, useBuatDraftKoneksi, useKoneksiList } from '../../api/konfigurasi';
import type { DraftKoneksiRequest, Koneksi, TipeKoneksi } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import DraftKartu from '../../components/konfigurasi/DraftKartu';
import Halaman from '../../layout/Halaman';
import { WARNA } from '../../theme';
import { formatWaktu, NadaTag, StatusTag } from '../../utils/format';

const TIPE: Record<TipeKoneksi, { label: string; ikon: React.ReactNode; contoh: string }> = {
  REST: { label: 'REST API', ikon: <CloudServerOutlined />, contoh: 'http://wiremock-ifgid:8080/b' },
  DATABASE: { label: 'Basis data', ikon: <DatabaseOutlined />, contoh: 'jdbc:postgresql://postgres:5432/ods_jamsyar' },
  KAFKA_TOPIC: { label: 'Topic Kafka', ikon: <NodeExpandOutlined />, contoh: 'fah.jurnal.v2' },
};

export default function KoneksiPage() {
  const q = useKoneksiList();
  const [ubah, setUbah] = useState<Koneksi | null>(null);
  return (
    <Halaman
      judul="Connection Registry"
      deskripsi="Endpoint integrasi dan koneksi basis data yang dibaca saat runtime. Ubah → Uji Koneksi → Ajukan → Setujui; berlaku tanpa restart."
      jejak={[{ title: 'Konfigurasi' }]}
    >
      {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} />}
      {q.isLoading && <Card><Skeleton active /></Card>}
      {(q.data ?? []).map((k) => <KartuKoneksi key={k.kode} k={k} onUbah={() => setUbah(k)} />)}
      {ubah && <FormDraftKoneksi k={ubah} onClose={() => setUbah(null)} />}
    </Halaman>
  );
}

function KartuKoneksi({ k, onUbah }: { k: Koneksi; onUbah: () => void }) {
  const maker = useAuth().hasRole(ROLE_MAKER_KONFIG);
  const t = TIPE[k.tipe] ?? TIPE.REST;
  const [terbaru, ...lama] = k.draft ?? [];
  return (
    <Card
      title={
        <Space wrap size={8}>
          <span style={{ color: WARNA.merahTua }}>{t.ikon}</span>
          <span>{k.nama}</span>
          <NadaTag nada="netral">{k.kode}</NadaTag>
          <NadaTag nada="netral">{t.label}</NadaTag>
        </Space>
      }
      extra={
        <Tooltip title={maker ? null : 'Masuk sebagai Admin Konfigurasi untuk mengubah koneksi'}>
          <Button type="primary" icon={<EditOutlined />} disabled={!maker} onClick={onUbah}>Ubah</Button>
        </Tooltip>
      }
    >
      <Row gutter={[24, 16]}>
        <Col xs={24} xl={9}>
          <Typography.Text type="secondary">Aktif sekarang</Typography.Text>
          <div style={{ margin: '4px 0 12px' }}>
            <Typography.Text code copyable style={{ fontSize: 14 }}>{k.url}</Typography.Text>
          </div>
          <Descriptions size="small" column={1}>
            <Descriptions.Item label="Status"><Space size={6}><StatusTag status={k.status} />versi {k.versi}</Space></Descriptions.Item>
            {k.tipe === 'DATABASE' && <Descriptions.Item label="Username / secret">{k.username ?? '-'} · {k.secretRef ?? '-'}</Descriptions.Item>}
            <Descriptions.Item label="Timeout / retry">{k.timeoutMs} ms · {k.retry}×</Descriptions.Item>
            <Descriptions.Item label="Diubah">{k.diubahOleh ?? '-'} · {formatWaktu(k.diubahPada)}</Descriptions.Item>
          </Descriptions>
        </Col>
        <Col xs={24} xl={15}>
          {terbaru ? (
            <Space orientation="vertical" size={8} style={{ width: '100%' }}>
              <DraftKartu draft={terbaru} referensi={`Draft ${k.kode}`} />
              {lama.length > 0 && (
                <Collapse
                  ghost
                  size="small"
                  items={[{
                    key: 'lama', label: `${lama.length} draft terbuka lainnya`,
                    children: <Space orientation="vertical" style={{ width: '100%' }}>{lama.map((d) => <DraftKartu key={d.id} draft={d} referensi={`Draft ${k.kode}`} />)}</Space>,
                  }]}
                />
              )}
            </Space>
          ) : (
            <Empty image={<ApiOutlined style={{ fontSize: 36, color: WARNA.ikonRedup }} />} description="Tidak ada draft perubahan. Klik Ubah untuk membuat draft." />
          )}
        </Col>
      </Row>
    </Card>
  );
}

function FormDraftKoneksi({ k, onClose }: { k: Koneksi; onClose: () => void }) {
  const { message } = App.useApp();
  const [form] = Form.useForm<DraftKoneksiRequest>();
  const buat = useBuatDraftKoneksi();
  const t = TIPE[k.tipe] ?? TIPE.REST;

  const simpan = async () => {
    const v = await form.validateFields();
    buat.mutate(
      { kode: k.kode, ...v, url: v.url?.trim(), catatan: v.catatan?.trim() || undefined },
      {
        onSuccess: (d) => {
          message.success(`Draft #${d.id} ${k.kode} dibuat – lakukan Uji Koneksi`);
          onClose();
        },
        onError: (e) => message.error(pesanError(e)),
      },
    );
  };

  return (
    <Modal
      open
      title={`Ubah koneksi ${k.kode}`}
      okText="Buat Draft"
      cancelText="Batal"
      onOk={() => void simpan()}
      onCancel={onClose}
      okButtonProps={{ loading: buat.isPending }}
      destroyOnHidden
      width={620}
    >
      <Typography.Paragraph type="secondary">
        Draft belum berlaku. Setelah dibuat: Uji Koneksi → Ajukan → disetujui approver (uji sukses ≤ 10 menit).
      </Typography.Paragraph>
      <Form<DraftKoneksiRequest>
        form={form}
        layout="vertical"
        requiredMark="optional"
        initialValues={{ url: k.url, username: k.username ?? undefined, secretRef: k.secretRef ?? undefined, timeoutMs: k.timeoutMs, retry: k.retry }}
      >
        <Form.Item
          name="url"
          label={k.tipe === 'KAFKA_TOPIC' ? 'Nama topic' : 'URL'}
          extra={`Contoh: ${t.contoh}`}
          rules={[{ required: true, whitespace: true, message: 'URL wajib diisi' }]}
        >
          <Input autoFocus style={{ fontFamily: 'monospace' }} />
        </Form.Item>
        {k.tipe === 'DATABASE' && (
          <Row gutter={16}>
            <Col span={12}><Form.Item name="username" label="Username" rules={[{ required: true, message: 'Username wajib' }]}><Input /></Form.Item></Col>
            <Col span={12}><Form.Item name="secretRef" label="Secret (nama env var)" tooltip="Password tidak disimpan di registry; hanya nama env var, mis. ODS_PASSWORD"><Input /></Form.Item></Col>
          </Row>
        )}
        <Row gutter={16}>
          <Col span={12}><Form.Item name="timeoutMs" label="Timeout"><InputNumber style={{ width: '100%' }} min={100} max={60000} step={500} suffix="ms" /></Form.Item></Col>
          <Col span={12}><Form.Item name="retry" label="Retry"><InputNumber style={{ width: '100%' }} min={0} max={5} suffix="kali" /></Form.Item></Col>
        </Row>
        <Form.Item name="catatan" label="Catatan"><Input maxLength={500} placeholder="mis. Pindah ke endpoint IFG ID B" /></Form.Item>
      </Form>
    </Modal>
  );
}
