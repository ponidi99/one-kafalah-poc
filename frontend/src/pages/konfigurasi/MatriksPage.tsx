import { CloseOutlined, EditOutlined, SendOutlined } from '@ant-design/icons';
import { Alert, App, Button, Card, Col, Input, InputNumber, Row, Space, Table, Tabs, Tooltip, Typography } from 'antd';
import { useMemo, useState } from 'react';
import { pesanError } from '../../api/client';
import { ROLE_MAKER_KONFIG, useAksiDraft, useBuatDraftMatriks, useDrafts, useMatriks } from '../../api/konfigurasi';
import type { MatriksBaris } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import DraftKartu from '../../components/konfigurasi/DraftKartu';
import Halaman from '../../layout/Halaman';
import { formatRupiah, labelJabatan, NadaTag } from '../../utils/format';

type Proses = 'PENJAMINAN' | 'KLAIM';

const ribuan = (v: string | number | undefined) => String(v ?? '').replace(/\B(?=(\d{3})+(?!\d))/g, '.');
const angkaSaja = (v: string | undefined) => Number((v ?? '').replace(/[^\d]/g, '')) || 0;

export default function MatriksPage() {
  const [proses, setProses] = useState<Proses>('PENJAMINAN');
  return (
    <Halaman
      judul="Matriks Kewenangan"
      deskripsi="Level persetujuan dibutuhkan bila nilai melebihi ambang. Ubah ambang lewat draft → persetujuan; berlaku untuk permohonan/klaim berikutnya."
      jejak={[{ title: 'Konfigurasi' }]}
    >
      <Tabs
        activeKey={proses}
        onChange={(k) => setProses(k as Proses)}
        items={[
          { key: 'PENJAMINAN', label: 'Penjaminan (CBC)' },
          { key: 'KLAIM', label: 'Klaim' },
        ]}
        style={{ marginBottom: -8 }}
      />
      <MatriksProses key={proses} proses={proses} />
    </Halaman>
  );
}

function MatriksProses({ proses }: { proses: Proses }) {
  const { message } = App.useApp();
  const q = useMatriks(proses);
  const drafts = useDrafts({ tipe: 'MATRIKS' });
  const maker = useAuth().hasRole(ROLE_MAKER_KONFIG);
  const buat = useBuatDraftMatriks();
  const aksi = useAksiDraft();
  const [edit, setEdit] = useState<Record<number, number> | null>(null);
  const [catatan, setCatatan] = useState('');
  const [nilaiUji, setNilaiUji] = useState<number | null>(proses === 'PENJAMINAN' ? 300_000_000 : 180_000_000);

  const baris = useMemo(() => [...(q.data ?? [])].sort((a, b) => a.level - b.level), [q.data]);
  const versi = baris[0]?.versi;
  const terbuka = (drafts.data ?? []).filter((d) => d.referensi === proses && (d.status === 'DRAFT' || d.status === 'MENUNGGU_PERSETUJUAN'));
  const berubah = edit ? baris.filter((b) => edit[b.level] !== undefined && edit[b.level] !== Number(b.nilaiMin)) : [];
  const levelUji = nilaiUji ? baris.filter((b) => Number(b.nilaiMin) < nilaiUji) : [];

  const ajukan = () =>
    buat.mutate(
      { proses, baris: berubah.map((b) => ({ level: b.level, jabatan: b.jabatan, nilaiMin: edit![b.level] })), catatan: catatan.trim() || undefined },
      {
        onSuccess: (d) =>
          aksi.mutate(
            { id: d.id, aksi: 'submit' },
            {
              onSuccess: () => {
                message.success(`Draft matriks ${proses.toLowerCase()} #${d.id} diajukan – menunggu persetujuan approver`);
                setEdit(null);
                setCatatan('');
              },
              onError: (e) => message.error(`Draft #${d.id} tersimpan, tetapi gagal diajukan: ${pesanError(e)}`),
            },
          ),
        onError: (e) => message.error(pesanError(e)),
      },
    );

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      {terbuka.map((d) => <DraftKartu key={d.id} draft={d} referensi={`Matriks ${proses === 'PENJAMINAN' ? 'penjaminan' : 'klaim'}`} />)}
      <Row gutter={[16, 16]} align="top">
        <Col xs={24} xl={15}>
          <Card
            title={<Space>Matriks aktif {versi && <NadaTag nada="sukses">v{versi}</NadaTag>}</Space>}
            extra={
              edit ? (
                <Button icon={<CloseOutlined />} onClick={() => setEdit(null)}>Batal</Button>
              ) : (
                <Tooltip title={maker ? null : 'Masuk sebagai Admin Konfigurasi untuk mengubah ambang'}>
                  <Button type="primary" icon={<EditOutlined />} disabled={!maker || !baris.length} onClick={() => setEdit({})}>Ubah Ambang</Button>
                </Tooltip>
              )
            }
          >
            {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
            <Table<MatriksBaris>
              rowKey="level"
              size="middle"
              loading={q.isLoading}
              dataSource={baris}
              pagination={false}
              rowClassName={(b) => (edit && edit[b.level] !== undefined && edit[b.level] !== Number(b.nilaiMin) ? 'okp-diff-berubah' : '')}
              columns={[
                { title: 'Level', dataIndex: 'level', width: 70, align: 'center' },
                { title: 'Jabatan', dataIndex: 'jabatan', render: labelJabatan },
                {
                  title: 'Dibutuhkan bila nilai >', dataIndex: 'nilaiMin', align: 'right', width: 260,
                  render: (v: number, b) =>
                    edit ? (
                      <InputNumber<number>
                        aria-label={`Ambang level ${b.level}`}
                        style={{ width: 220 }}
                        min={0}
                        value={edit[b.level] ?? Number(v)}
                        formatter={(x) => (x != null ? `Rp ${ribuan(x)}` : '')}
                        parser={angkaSaja}
                        onChange={(x) => setEdit((e) => ({ ...e, [b.level]: Number(x ?? 0) }))}
                      />
                    ) : (
                      <b>{Number(v) === 0 ? 'Selalu (Rp 0)' : formatRupiah(v)}</b>
                    ),
                },
              ]}
            />
            {edit && (
              <Space orientation="vertical" style={{ width: '100%', marginTop: 16 }}>
                <Input maxLength={500} value={catatan} onChange={(e) => setCatatan(e.target.value)} placeholder="Catatan perubahan (opsional)" />
                <Space>
                  <Button type="primary" icon={<SendOutlined />} disabled={!berubah.length} loading={buat.isPending || aksi.isPending} onClick={ajukan}>
                    Ajukan Perubahan ({berubah.length})
                  </Button>
                  <Typography.Text type="secondary">Draft langsung diajukan ke approver.</Typography.Text>
                </Space>
              </Space>
            )}
          </Card>
        </Col>
        <Col xs={24} xl={9}>
          <Card title="Cek level untuk suatu nilai">
            <Space orientation="vertical" size={12} style={{ width: '100%' }}>
              <InputNumber<number>
                aria-label="Nilai penjaminan atau klaim"
                style={{ width: '100%' }}
                min={0}
                value={nilaiUji}
                formatter={(x) => (x != null ? `Rp ${ribuan(x)}` : '')}
                parser={angkaSaja}
                onChange={(x) => setNilaiUji(x)}
              />
              <Typography.Text>
                Nilai {formatRupiah(nilaiUji)} butuh <b>{levelUji.length} level</b> persetujuan (matriks aktif):
              </Typography.Text>
              <Space wrap>
                {levelUji.map((l) => <NadaTag key={l.level} nada="info">{l.level}. {labelJabatan(l.jabatan)}</NadaTag>)}
              </Space>
            </Space>
          </Card>
        </Col>
      </Row>
    </Space>
  );
}
