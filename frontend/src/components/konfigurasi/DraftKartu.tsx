// Satu draft konfigurasi: banner status, diff sebelum/sesudah, dan aksi maker-checker (docs/07 §4).
import { ApiOutlined, CheckOutlined, CloseOutlined, SendOutlined } from '@ant-design/icons';
import { Alert, App, Button, Card, Input, Modal, Space, Tooltip, Typography } from 'antd';
import { useState, type ReactNode } from 'react';
import { pesanError } from '../../api/client';
import {
  ROLE_APPROVER_KONFIG, ROLE_MAKER_KONFIG, ujiMasihBerlaku, useAksiDraft, useUjiKoneksi, type AksiDraft,
} from '../../api/konfigurasi';
import type { DraftView, TestKoneksi } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import { NADA } from '../../theme';
import { formatWaktu, StatusTag } from '../../utils/format';
import { useSekarang } from '../../utils/useSekarang';
import DiffKonfigurasi from './DiffKonfigurasi';

const JUDUL_TIPE: Record<string, string> = { PKS: 'Parameter PKS', MATRIKS: 'Matriks kewenangan', KONEKSI: 'Koneksi' };

/** "✓ OK · 42 ms" / "✗ pesan" – hasil uji koneksi inline. */
export function HasilUji({ hasil, sekarang }: { hasil?: TestKoneksi | null; sekarang?: number }) {
  if (!hasil) return <Typography.Text type="secondary">Belum diuji</Typography.Text>;
  const kedaluwarsa = hasil.sukses && sekarang !== undefined && !ujiMasihBerlaku(hasil, sekarang);
  return (
    <Space size={8} wrap>
      <span className="okp-hasil-uji" style={{ color: hasil.sukses ? NADA.sukses.fg : NADA.gagal.fg }}>
        {hasil.sukses ? '✓' : '✗'} {hasil.sukses ? `Sukses · ${hasil.latencyMs} ms` : 'Gagal'}
      </span>
      {!hasil.sukses && <Typography.Text type="danger">{hasil.pesan}</Typography.Text>}
      <Typography.Text type="secondary">diuji {formatWaktu(hasil.diujiPada)}</Typography.Text>
      {kedaluwarsa && <Typography.Text type="warning">lebih dari 10 menit – ulangi uji</Typography.Text>}
    </Space>
  );
}

interface Props {
  draft: DraftView;
  /** Judul referensi yang mudah dibaca, mis. "PKS-001" atau "IFG_ID". */
  referensi?: ReactNode;
  /** Tampilkan judul tipe (untuk inbox gabungan). */
  tampilTipe?: boolean;
}

export default function DraftKartu({ draft: d, referensi, tampilTipe }: Props) {
  const { message } = App.useApp();
  const { session, hasRole } = useAuth();
  const aksi = useAksiDraft();
  const uji = useUjiKoneksi();
  const sekarang = useSekarang();
  const [konfirmasi, setKonfirmasi] = useState<AksiDraft | null>(null);
  const [catatan, setCatatan] = useState('');

  const maker = hasRole(ROLE_MAKER_KONFIG);
  const approver = hasRole(ROLE_APPROVER_KONFIG);
  const pembuat = session?.user?.toLowerCase() === d.dibuatOleh?.toLowerCase();
  const terbuka = d.status === 'DRAFT' || d.status === 'MENUNGGU_PERSETUJUAN';
  const koneksi = d.tipe === 'KONEKSI';
  const ujiOk = !koneksi || ujiMasihBerlaku(d.hasilUji, sekarang);

  const alasanApprove = !approver
    ? 'Butuh peran Approver Konfigurasi'
    : pembuat
      ? 'Maker-checker: pembuat draft tidak boleh menyetujui draftnya sendiri'
      : !ujiOk
        ? 'Uji koneksi harus sukses dalam 10 menit terakhir sebelum disetujui'
        : null;

  const jalankan = (a: AksiDraft) =>
    aksi.mutate(
      { id: d.id, aksi: a, catatan: catatan.trim() || undefined },
      {
        onSuccess: () => {
          message.success(
            a === 'submit' ? 'Draft diajukan – menunggu persetujuan approver' : a === 'approve' ? 'Perubahan disetujui dan langsung berlaku' : 'Draft ditolak',
          );
          setKonfirmasi(null);
          setCatatan('');
        },
        onError: (e) => message.error(pesanError(e)),
      },
    );

  const jalankanUji = () =>
    uji.mutate(d.id, {
      onSuccess: (h) => (h.sukses ? message.success(`Uji koneksi sukses · ${h.latencyMs} ms`) : message.error(`Uji koneksi gagal: ${h.pesan}`)),
      onError: (e) => message.error(pesanError(e)),
    });

  const banner =
    d.status === 'DRAFT'
      ? { type: 'info' as const, title: 'Draft – belum diajukan. Ajukan agar approver dapat memutus.' }
      : d.status === 'MENUNGGU_PERSETUJUAN'
        ? { type: 'warning' as const, title: 'Menunggu persetujuan oleh approver' }
        : d.status === 'DISETUJUI'
          ? { type: 'success' as const, title: `Disetujui oleh ${d.diputusOleh ?? '-'} · ${formatWaktu(d.diputusPada)}` }
          : { type: 'error' as const, title: `Ditolak oleh ${d.diputusOleh ?? '-'} · ${formatWaktu(d.diputusPada)}` };

  return (
    <Card
      size="small"
      title={
        <Space wrap size={8}>
          <span>{tampilTipe ? `${JUDUL_TIPE[d.tipe] ?? d.tipe} · ` : ''}{referensi ?? d.referensi}</span>
          <StatusTag status={d.status} />
          <Typography.Text type="secondary" style={{ fontWeight: 400 }}>Draft #{d.id} oleh {d.dibuatOleh} · {formatWaktu(d.dibuatPada)}</Typography.Text>
        </Space>
      }
    >
      <Space orientation="vertical" size={12} style={{ width: '100%' }}>
        <Alert showIcon type={banner.type} title={banner.title} description={d.catatan ? `Catatan: ${d.catatan}` : undefined} />
        <DiffKonfigurasi draft={d} />
        {koneksi && (
          <Space wrap size={12}>
            <Typography.Text strong>Hasil uji:</Typography.Text>
            <HasilUji hasil={d.hasilUji} sekarang={sekarang} />
          </Space>
        )}
        {terbuka && (
          <Space wrap>
            {koneksi && (maker || approver) && (
              <Button icon={<ApiOutlined />} loading={uji.isPending} onClick={jalankanUji}>Uji Koneksi</Button>
            )}
            {d.status === 'DRAFT' && maker && (
              <Button type="primary" icon={<SendOutlined />} loading={aksi.isPending} onClick={() => jalankan('submit')}>
                Ajukan untuk Persetujuan
              </Button>
            )}
            {d.status === 'MENUNGGU_PERSETUJUAN' && (
              <>
                <Tooltip title={alasanApprove}>
                  <Button type="primary" icon={<CheckOutlined />} disabled={!!alasanApprove} onClick={() => setKonfirmasi('approve')}>
                    Setujui
                  </Button>
                </Tooltip>
                <Tooltip title={!approver ? 'Butuh peran Approver Konfigurasi' : pembuat ? 'Maker-checker: pembuat draft tidak boleh memutus' : null}>
                  <Button danger variant="outlined" icon={<CloseOutlined />} disabled={!approver || pembuat} onClick={() => setKonfirmasi('reject')}>
                    Tolak
                  </Button>
                </Tooltip>
              </>
            )}
          </Space>
        )}
      </Space>
      <Modal
        open={!!konfirmasi}
        title={konfirmasi === 'approve' ? 'Setujui perubahan konfigurasi?' : 'Tolak draft konfigurasi'}
        okText={konfirmasi === 'approve' ? 'Setujui' : 'Tolak'}
        cancelText="Batal"
        okButtonProps={{ danger: konfirmasi === 'reject', loading: aksi.isPending, disabled: konfirmasi === 'reject' && !catatan.trim() }}
        onOk={() => konfirmasi && jalankan(konfirmasi)}
        onCancel={() => { setKonfirmasi(null); setCatatan(''); }}
        destroyOnHidden
      >
        {konfirmasi === 'approve' ? (
          <Typography.Paragraph>
            {JUDUL_TIPE[d.tipe]} <b>{referensi ?? d.referensi}</b> langsung berlaku tanpa restart. Versi lama tetap tersimpan dan
            perubahan dicatat di audit trail.
          </Typography.Paragraph>
        ) : (
          <Input.TextArea autoFocus rows={3} maxLength={500} showCount value={catatan} onChange={(e) => setCatatan(e.target.value)} placeholder="Alasan penolakan (wajib)" />
        )}
      </Modal>
    </Card>
  );
}
