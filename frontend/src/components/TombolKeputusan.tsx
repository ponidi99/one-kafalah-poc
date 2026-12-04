// Tombol Setuju (utama) / Tolak (outline) + modal konfirmasi; catatan wajib saat Tolak (docs/07 §4). Dipakai penjaminan & klaim.
import { CheckOutlined, CloseOutlined } from '@ant-design/icons';
import { Button, Input, Modal, Space, Typography } from 'antd';
import { useState, type ReactNode } from 'react';
import type { KeputusanTugas } from '../api/types';

interface Props {
  /** Judul objek, mis. "permohonan PRM/JKT/2026/000002". */
  objek: string;
  ringkasan: ReactNode;
  size?: 'small' | 'middle' | 'large';
  memuat: boolean;
  /** Kirim keputusan; resolve = sukses (modal ditutup). */
  kirim: (k: KeputusanTugas) => Promise<unknown>;
}

export default function TombolKeputusan({ objek, ringkasan, size, memuat, kirim }: Props) {
  const [keputusan, setKeputusan] = useState<KeputusanTugas['keputusan'] | null>(null);
  const [catatan, setCatatan] = useState('');
  const tolak = keputusan === 'TOLAK';
  const tutup = () => {
    setKeputusan(null);
    setCatatan('');
  };
  const ok = () => {
    if (!keputusan) return;
    kirim({ keputusan, catatan: catatan.trim() || undefined }).then(tutup, () => undefined);
  };
  return (
    <>
      <Space>
        <Button type="primary" size={size} icon={<CheckOutlined />} onClick={() => setKeputusan('SETUJU')}>Setuju</Button>
        <Button danger variant="outlined" size={size} icon={<CloseOutlined />} onClick={() => setKeputusan('TOLAK')}>Tolak</Button>
      </Space>
      <Modal
        open={!!keputusan}
        title={`${tolak ? 'Tolak' : 'Setujui'} ${objek}`}
        okText={tolak ? 'Tolak' : 'Setuju'}
        okButtonProps={{ danger: tolak, disabled: tolak && !catatan.trim(), loading: memuat }}
        cancelText="Batal"
        onOk={ok}
        onCancel={tutup}
        destroyOnHidden
      >
        <Typography.Paragraph>{ringkasan}</Typography.Paragraph>
        <Input.TextArea
          autoFocus
          rows={3}
          maxLength={500}
          showCount
          value={catatan}
          onChange={(e) => setCatatan(e.target.value)}
          placeholder={tolak ? 'Alasan penolakan (wajib)' : 'Catatan (opsional)'}
        />
      </Modal>
    </>
  );
}
