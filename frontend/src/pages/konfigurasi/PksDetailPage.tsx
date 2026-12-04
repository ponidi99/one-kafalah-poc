import { EditOutlined } from '@ant-design/icons';
import { Button, Card, Col, Collapse, Descriptions, Empty, Result, Row, Skeleton, Space, Timeline, Tooltip, Typography } from 'antd';
import { useState } from 'react';
import { useNavigate, useParams } from 'react-router';
import { pesanError } from '../../api/client';
import { ROLE_MAKER_KONFIG, usePksDetail } from '../../api/konfigurasi';
import type { PksParams, PksVersiView } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import DiffKonfigurasi from '../../components/konfigurasi/DiffKonfigurasi';
import DraftKartu from '../../components/konfigurasi/DraftKartu';
import { formatParam, GRUP_PARAM, PARAM_PKS } from '../../components/konfigurasi/paramPks';
import PksDraftDrawer from '../../components/konfigurasi/PksDraftDrawer';
import Halaman from '../../layout/Halaman';
import { NADA, WARNA } from '../../theme';
import { formatTanggal, formatWaktu, NadaTag, StatusTag } from '../../utils/format';

export default function PksDetailPage() {
  const id = Number(useParams().id);
  const nav = useNavigate();
  const q = usePksDetail(id);
  const maker = useAuth().hasRole(ROLE_MAKER_KONFIG);
  const [ubah, setUbah] = useState(false);

  if (q.isLoading) return <Card><Skeleton active /></Card>;
  if (q.isError || !q.data)
    return (
      <Result
        status="warning"
        title="PKS tidak dapat dimuat"
        subTitle={q.isError ? pesanError(q.error) : undefined}
        extra={<Button onClick={() => nav('/konfigurasi/pks')}>Kembali ke daftar</Button>}
      />
    );
  const { pks, riwayatVersi, draft } = q.data;
  const versi = [...riwayatVersi].sort((a, b) => b.versi - a.versi);
  const aktif = versi.find((v) => v.status === 'AKTIF');
  const terbuka = draft.filter((d) => d.status === 'DRAFT' || d.status === 'MENUNGGU_PERSETUJUAN');
  const selesai = draft.filter((d) => d.status === 'DITOLAK');

  return (
    <Halaman
      judul={pks.nomorPks}
      deskripsi={`${pks.namaMitra} · ${pks.kodeProduk} – ${pks.namaProduk} · berlaku ${formatTanggal(pks.tanggalAwal)} – ${formatTanggal(pks.tanggalAkhir)}`}
      jejak={[{ title: 'Konfigurasi' }, { title: 'Parameter PKS', to: '/konfigurasi/pks' }, { title: pks.nomorPks }]}
      tag={aktif && <NadaTag nada="sukses">Versi aktif v{aktif.versi}</NadaTag>}
      aksi={
        <Tooltip title={maker ? null : 'Masuk sebagai Admin Konfigurasi untuk membuat draft'}>
          <Button type="primary" icon={<EditOutlined />} disabled={!maker || !aktif} onClick={() => setUbah(true)}>
            Ubah Parameter
          </Button>
        </Tooltip>
      }
    >
      {terbuka.map((d) => <DraftKartu key={d.id} draft={d} referensi={`${pks.nomorPks} · draft versi baru`} />)}
      <Row gutter={[16, 16]} align="top">
        <Col xs={24} xl={14}>
          <Card title={`Parameter versi aktif${aktif ? ` (v${aktif.versi}, sejak ${formatTanggal(aktif.berlakuMulai)})` : ''}`}>
            {aktif ? <ParamAktif params={aktif.params} /> : <Empty description="Belum ada versi aktif" />}
          </Card>
        </Col>
        <Col xs={24} xl={10}>
          <Card title="Riwayat Versi">
            <RiwayatVersi versi={versi} />
            {selesai.length > 0 && (
              <Collapse
                ghost
                size="small"
                items={[{
                  key: 'ditolak', label: `${selesai.length} draft ditolak`,
                  children: <Space orientation="vertical" style={{ width: '100%' }}>{selesai.map((d) => <DraftKartu key={d.id} draft={d} />)}</Space>,
                }]}
              />
            )}
          </Card>
        </Col>
      </Row>
      {aktif && ubah && <PksDraftDrawer open onClose={() => setUbah(false)} pksId={pks.id} nomorPks={pks.nomorPks} aktif={aktif.params} />}
    </Halaman>
  );
}

function ParamAktif({ params }: { params: PksParams }) {
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      {GRUP_PARAM.map((g) => (
        <Descriptions key={g} title={g} size="small" bordered column={{ xs: 1, xxl: 2 }}>
          {PARAM_PKS.filter((m) => m.grup === g).map((m) => (
            <Descriptions.Item key={m.key} label={m.label}>
              {m.jenis === 'uang' || m.jenis === 'persen' ? <b>{formatParam(m, params[m.key])}</b> : formatParam(m, params[m.key])}
            </Descriptions.Item>
          ))}
        </Descriptions>
      ))}
    </Space>
  );
}

function RiwayatVersi({ versi }: { versi: PksVersiView[] }) {
  return (
    <Timeline
      items={versi.map((v, i) => {
        const lama = versi[i + 1];
        return {
          color: v.status === 'AKTIF' ? NADA.sukses.fg : WARNA.ikonRedup,
          content: (
            <Space orientation="vertical" size={2} style={{ width: '100%' }}>
              <Space wrap size={6}>
                <Typography.Text strong>Versi {v.versi}</Typography.Text>
                <StatusTag status={v.status} />
                <Typography.Text type="secondary">berlaku {formatTanggal(v.berlakuMulai)}</Typography.Text>
              </Space>
              <Typography.Text type="secondary">
                {v.dibuatOleh ?? '-'} → disetujui {v.disetujuiOleh ?? '-'} · {formatWaktu(v.disetujuiPada)}
              </Typography.Text>
              {v.catatan && <Typography.Text>“{v.catatan}”</Typography.Text>}
              {lama && (
                <Collapse
                  ghost
                  size="small"
                  items={[{
                    key: 'diff', label: `Perubahan dari v${lama.versi}`,
                    children: <DiffKonfigurasi draft={{ tipe: 'PKS', sebelum: { berlakuMulai: lama.berlakuMulai, params: lama.params }, payload: { berlakuMulai: v.berlakuMulai, params: v.params } }} />,
                  }]}
                />
              )}
            </Space>
          ),
        };
      })}
    />
  );
}
