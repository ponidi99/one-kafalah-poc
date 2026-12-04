import { CheckCircleOutlined, CreditCardOutlined, FileProtectOutlined } from '@ant-design/icons';
import { Alert, App, Button, Card, Descriptions, Modal, Table, Tooltip, Typography } from 'antd';
import { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { pesanError } from '../../api/client';
import { cariSertifikatNomor, useBayarTagihan, useSertifikatList, useTagihanList } from '../../api/sertifikat';
import type { HasilBayar, TagihanIjk } from '../../api/types';
import FilterStatus, { cocok } from '../../layout/FilterStatus';
import Halaman from '../../layout/Halaman';
import { formatRupiah, formatWaktu, labelStatus, StatusTag } from '../../utils/format';

const STATUS = ['BELUM_BAYAR', 'LUNAS'];

export default function TagihanPage() {
  const { message } = App.useApp();
  const nav = useNavigate();
  const [status, setStatus] = useState<string | undefined>();
  const [cari, setCari] = useState('');
  const q = useTagihanList(status);
  const sertifikat = useSertifikatList();
  const bayar = useBayarTagihan();
  const [konfirmasi, setKonfirmasi] = useState<TagihanIjk | null>(null);
  const [hasil, setHasil] = useState<(HasilBayar & { nomorPermohonan: string }) | null>(null);

  // Sertifikat per permohonan, untuk tautan "Lihat sertifikat" di tagihan LUNAS.
  const sertifikatPer = useMemo(
    () => new Map((sertifikat.data ?? []).filter((s) => s.permohonanId != null).map((s) => [s.permohonanId!, s])),
    [sertifikat.data],
  );
  const data = (q.data ?? []).filter((t) => cocok(cari, t.nomorPermohonan, t.namaTerjamin, t.nik));

  const kirimBayar = () => {
    if (!konfirmasi) return;
    const t = konfirmasi;
    bayar.mutate(t.id, {
      onSuccess: (r) => {
        message.success(`Tagihan ${t.nomorPermohonan} lunas – Sertifikat ${r.nomorSertifikat} terbit`);
        setHasil({ ...r, nomorPermohonan: t.nomorPermohonan });
        setKonfirmasi(null);
      },
      onError: (e) => message.error(pesanError(e)),
    });
  };

  const bukaSertifikat = async (nomor: string) => {
    try {
      const s = await cariSertifikatNomor(nomor);
      nav(`/sertifikat/${s.id}`);
    } catch (e) {
      message.error(pesanError(e));
    }
  };

  return (
    <Halaman
      judul="Tagihan IJK"
      deskripsi="Tagihan terbentuk otomatis setelah permohonan disetujui. Konfirmasi bayar (simulasi IFG Pay) langsung menerbitkan Sertifikat Kafalah."
      jejak={[{ title: 'Penjaminan' }]}
    >
      {hasil && (
        <Alert
          type="success"
          showIcon
          icon={<CheckCircleOutlined />}
          closable={{ onClose: () => setHasil(null) }}
          title={<>Pembayaran {hasil.nomorPermohonan} berhasil – Sertifikat <b>{hasil.nomorSertifikat}</b> terbit</>}
          description={hasil.referensiBayar ? `Referensi IFG Pay: ${hasil.referensiBayar}` : undefined}
          action={
            <Button type="primary" icon={<FileProtectOutlined />} onClick={() => void bukaSertifikat(hasil.nomorSertifikat)}>
              Lihat Sertifikat & PDF
            </Button>
          }
        />
      )}
      <Card>
        <FilterStatus
          pilihan={STATUS.map((s) => ({ value: s, label: labelStatus(s) }))}
          value={status}
          onChange={setStatus}
          cari={{ value: cari, onChange: setCari, placeholder: 'Cari nomor permohonan, nama, NIK' }}
        />
        {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
        <Table<TagihanIjk>
          rowKey="id"
          size="middle"
          sticky
          loading={q.isLoading}
          dataSource={data}
          pagination={{ pageSize: 10, hideOnSinglePage: true }}
          scroll={{ x: 'max-content' }}
          locale={{ emptyText: status || cari ? 'Tidak ada tagihan yang cocok' : 'Belum ada tagihan. Tagihan muncul setelah permohonan disetujui.' }}
          columns={[
            { title: 'Nomor Permohonan', dataIndex: 'nomorPermohonan', width: 210, render: (v, r) => <Link to={`/penjaminan/${r.permohonanId}`} style={{ whiteSpace: 'nowrap' }}>{v}</Link> },
            { title: 'Terjamin', dataIndex: 'namaTerjamin', ellipsis: true },
            { title: 'Status', dataIndex: 'status', width: 140, render: (s) => <StatusTag status={s} /> },
            { title: 'IJK', dataIndex: 'jumlahIjk', align: 'right', render: formatRupiah },
            { title: 'Meterai + Admin', key: 'biaya', align: 'right', render: (_, r) => formatRupiah((r.biayaMeterai ?? 0) + (r.biayaAdministrasi ?? 0)) },
            { title: 'Total Tagihan', dataIndex: 'totalTagihan', align: 'right', render: (v) => <b>{formatRupiah(v)}</b> },
            {
              title: 'Aksi', key: 'aksi', align: 'right', width: 200,
              render: (_, r) => {
                if (r.status === 'BELUM_BAYAR')
                  return <Button type="primary" icon={<CreditCardOutlined />} onClick={() => setKonfirmasi(r)}>Konfirmasi Bayar</Button>;
                const s = sertifikatPer.get(r.permohonanId);
                return s ? (
                  <Tooltip title={s.nomor}>
                    <Link to={`/sertifikat/${s.id}`}><Button icon={<FileProtectOutlined />}>Lihat Sertifikat</Button></Link>
                  </Tooltip>
                ) : (
                  <Typography.Text type="secondary">{r.dibayarPada ? `Dibayar ${formatWaktu(r.dibayarPada)}` : '-'}</Typography.Text>
                );
              },
            },
          ]}
        />
      </Card>
      <Modal
        open={!!konfirmasi}
        title="Konfirmasi Bayar (simulasi IFG Pay)"
        okText="Bayar Sekarang"
        cancelText="Batal"
        okButtonProps={{ icon: <CreditCardOutlined />, loading: bayar.isPending }}
        onOk={kirimBayar}
        onCancel={() => setKonfirmasi(null)}
        destroyOnHidden
      >
        {konfirmasi && (
          <>
            <Typography.Paragraph>
              Pembayaran disimulasikan (tanpa dana nyata). Setelah lunas, Sertifikat Kafalah langsung terbit dan jurnal
              <b> PENERIMAAN_IJK</b> dikirim ke FAH.
            </Typography.Paragraph>
            <Descriptions column={1} size="small" bordered>
              <Descriptions.Item label="Permohonan">{konfirmasi.nomorPermohonan}</Descriptions.Item>
              <Descriptions.Item label="Terjamin">{konfirmasi.namaTerjamin}</Descriptions.Item>
              <Descriptions.Item label="IJK">{formatRupiah(konfirmasi.jumlahIjk)}</Descriptions.Item>
              <Descriptions.Item label="Meterai">{formatRupiah(konfirmasi.biayaMeterai)}</Descriptions.Item>
              <Descriptions.Item label="Administrasi">{formatRupiah(konfirmasi.biayaAdministrasi)}</Descriptions.Item>
              <Descriptions.Item label="Total Tagihan"><span className="okp-uang-besar">{formatRupiah(konfirmasi.totalTagihan)}</span></Descriptions.Item>
            </Descriptions>
          </>
        )}
      </Modal>
    </Halaman>
  );
}
